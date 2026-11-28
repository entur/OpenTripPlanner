package org.opentripplanner.perfrig;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Writes the results of a record as each case is done: a text file for each layer with one block
 * per result, the timings, and {@code done.txt} with the cases that are complete in all of them.
 * A record that is stopped keeps the cases it had done: {@link #readDone(File)} reads them, and a
 * writer that is given them goes on where the record stopped.
 */
final class RecordWriter implements Closeable {

  static final String DONE_FILE = "done.txt";
  private static final String TIMINGS_FILE = "timings.tsv";
  private static final String BLOCK = "### ";

  /** The cases a record had done when it was stopped, and their results in the order they ran. */
  record Done(Set<String> cases, List<CaseRunner.Result> results) {
    static final Done NONE = new Done(Set.of(), List.of());
  }

  private final Map<String, Writer> layers = new LinkedHashMap<>();
  private final Writer timings;
  private final Writer done;

  /**
   * Start the files of a record. The results of {@code done} are written first: a stopped record
   * can end in the middle of a block, so its files are written again and not appended to.
   */
  RecordWriter(File outDir, Done done) throws IOException {
    for (String layer : CaseRunner.LAYERS) {
      layers.put(layer, writer(outDir, layer + ".txt"));
    }
    this.timings = writer(outDir, TIMINGS_FILE);
    this.done = writer(outDir, DONE_FILE);
    timings.write("id\tmillis\n");
    for (var r : done.results()) {
      writeResult(r);
    }
    flush();
    for (String c : done.cases()) {
      this.done.write(c + "\n");
    }
    this.done.flush();
  }

  /** Write the results of a case. The case counts as done when this returns. */
  void write(String caseId, List<CaseRunner.Result> results) throws IOException {
    for (var r : results) {
      writeResult(r);
    }
    flush();
    done.write(caseId + "\n");
    done.flush();
  }

  @Override
  public void close() throws IOException {
    for (var w : layers.values()) {
      w.close();
    }
    timings.close();
    done.close();
  }

  /**
   * The text of a result as its block in a layer file: with a line break at the end. Two results
   * are compared as their blocks, since that is what a record keeps of them.
   */
  static String block(String text) {
    return text.endsWith("\n") ? text : text + "\n";
  }

  /**
   * The cases that the record in the directory had done when it was stopped. A case counts only
   * if {@code done.txt} names it and every layer has all its results: what was being written when
   * the record stopped is left out.
   */
  static Done readDone(File outDir) throws IOException {
    var doneFile = new File(outDir, DONE_FILE);
    if (!doneFile.exists()) {
      return Done.NONE;
    }
    var named = new LinkedHashSet<String>();
    for (String line : lines(doneFile)) {
      if (!line.isEmpty()) {
        named.add(line);
      }
    }
    var blocks = new LinkedHashMap<String, Map<String, String>>();
    for (String layer : CaseRunner.LAYERS) {
      var file = new File(outDir, layer + ".txt");
      blocks.put(layer, file.exists() ? readBlocks(file) : Map.of());
    }
    var millis = new LinkedHashMap<String, Long>();
    var timingsFile = new File(outDir, TIMINGS_FILE);
    if (timingsFile.exists()) {
      for (String line : lines(timingsFile)) {
        var cells = line.split("\t");
        if (cells.length == 2 && cells[1].matches("\\d+")) {
          millis.put(cells[0], Long.parseLong(cells[1]));
        }
      }
    }
    var cases = new LinkedHashSet<String>();
    var results = new ArrayList<CaseRunner.Result>();
    for (String id : blocks.get(CaseRunner.LAYERS.get(0)).keySet()) {
      String caseId = caseOf(id);
      boolean complete =
        named.contains(caseId) &&
        millis.containsKey(id) &&
        CaseRunner.LAYERS.stream().allMatch(layer -> blocks.get(layer).containsKey(id));
      if (!complete) {
        continue;
      }
      cases.add(caseId);
      results.add(
        new CaseRunner.Result(
          id,
          Map.of(),
          blocks.get("api").get(id),
          blocks.get("routing").get(id),
          blocks.get("raptor").get(id),
          List.of(),
          List.of(),
          millis.get(id) * 1_000_000,
          null,
          null
        )
      );
    }
    return new Done(cases, results);
  }

  /** The case of a result: a page of a case is "case/next1". */
  static String caseOf(String resultId) {
    int slash = resultId.indexOf('/');
    return slash < 0 ? resultId : resultId.substring(0, slash);
  }

  private void writeResult(CaseRunner.Result r) throws IOException {
    for (var e : layers.entrySet()) {
      e.getValue().write(BLOCK + r.id() + "\n");
      e.getValue().write(block(r.layer(e.getKey())));
    }
    timings.write(r.id() + "\t" + r.nanos() / 1_000_000 + "\n");
  }

  private void flush() throws IOException {
    for (var w : layers.values()) {
      w.flush();
    }
    timings.flush();
  }

  private static Writer writer(File outDir, String name) throws IOException {
    return Files.newBufferedWriter(new File(outDir, name).toPath(), StandardCharsets.UTF_8);
  }

  /** The blocks of a layer file by result id, each as it was written. */
  private static Map<String, String> readBlocks(File file) throws IOException {
    var blocks = new LinkedHashMap<String, String>();
    String id = null;
    var text = new StringBuilder();
    for (String line : lines(file)) {
      if (line.startsWith(BLOCK)) {
        if (id != null) {
          blocks.put(id, text.toString());
        }
        id = line.substring(BLOCK.length());
        text.setLength(0);
      } else {
        text.append(line).append('\n');
      }
    }
    if (id != null) {
      blocks.put(id, text.toString());
    }
    return blocks;
  }

  /** The lines of a file that end with a line feed, and what follows the last of them, if anything. */
  private static List<String> lines(File file) throws IOException {
    // A record that was stopped can end in the middle of a character: it is read all the same
    String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    var lines = new ArrayList<String>();
    int from = 0;
    while (from < text.length()) {
      int end = text.indexOf('\n', from);
      if (end < 0) {
        lines.add(text.substring(from));
        break;
      }
      lines.add(text.substring(from, end));
      from = end + 1;
    }
    return lines;
  }
}
