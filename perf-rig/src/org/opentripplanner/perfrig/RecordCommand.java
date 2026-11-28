package org.opentripplanner.perfrig;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Runs all cases and writes every layer of the results to text files, one block per result, as
 * each case is done. A record that was stopped is taken up again with {@code --resume}: the cases
 * it had done are not run again. Optionally runs the cases again in the same JVM, and
 * concurrently, and checks that the results are the same as the first time.
 */
final class RecordCommand {

  private RecordCommand() {}

  static int run(Args args) throws Exception {
    var server = RigServer.load(args.file("dataset"), args.fileOrNull("graph"));
    var cases = selectCases(args);
    var outDir = args.file("out");
    outDir.mkdirs();
    var runner = new CaseRunner(server);
    var done = args.flag("resume") ? RecordWriter.readDone(outDir) : RecordWriter.Done.NONE;
    requireSelected(done, cases);
    int left = cases.size() - done.cases().size();
    log(
      "Graph loaded in " +
        server.loadMillis() +
        " ms. Running " +
        left +
        " cases" +
        (done.cases().isEmpty()
          ? "."
          : ": " + done.cases().size() + " were done when the record was stopped.")
    );
    long edgesBefore = edgesOfGraph(server);

    long start = System.currentTimeMillis();
    List<CaseRunner.Result> first;
    try (var writer = new RecordWriter(outDir, done)) {
      first = runAndWrite(runner, cases, done, writer);
    }
    long millis = System.currentTimeMillis() - start;

    var summary = new LinkedHashMap<String, Object>();
    summary.put("cases", cases.size());
    summary.put("results", first.size());
    summary.put("loadMillis", server.loadMillis());
    summary.put("runMillis", millis);
    if (!done.cases().isEmpty()) {
      summary.put("casesDoneWhenItWasStopped", done.cases().size());
    }
    summary.put("graphqlErrors", countGraphqlErrors(first));
    int problems = 0;

    if (args.flag("repeat")) {
      log("Running the cases again in the same JVM");
      var diffs = compare(first, runSequential(runner, cases), false);
      summary.put("repeatDiffs", diffs);
      problems += diffs.size();
    }
    int threads = args.getInt("threads", 0);
    if (threads > 1) {
      log("Running the cases on " + threads + " threads");
      var diffs = compare(first, runConcurrent(runner, cases, threads), true);
      summary.put("concurrentThreads", threads);
      summary.put("concurrentDiffs", diffs);
      problems += diffs.size();
    }
    // A request links temporary vertices and edges to the graph, and must remove all of them
    long edgesLeft = edgesOfGraph(server) - edgesBefore;
    summary.put("edgesLeftInGraph", edgesLeft);
    if (edgesLeft != 0) {
      log("DIFF the requests changed the graph: " + edgesLeft + " edges more than before");
      problems++;
    }
    Json.write(new File(outDir, "summary.json"), summary);
    log("Done in " + (System.currentTimeMillis() - start) / 1000 + " s, problems: " + problems);
    return problems == 0 ? 0 : 3;
  }

  /** The incoming and outgoing edges of all vertices of the graph. */
  private static long edgesOfGraph(RigServer server) {
    long edges = 0;
    for (var vertex : server.factory().graph().getVertices()) {
      edges += vertex.getDegreeIn() + vertex.getDegreeOut();
    }
    return edges;
  }

  /** The cases selected by --only (regex on id or category) and --every (Nth of each category). */
  static List<RigCase> selectCases(Args args) {
    var all = RigCase.read(args.file("cases"));
    String only = args.get("only", null);
    int every = args.getInt("every", 1);
    var indexInCategory = new LinkedHashMap<String, Integer>();
    var result = new ArrayList<RigCase>();
    for (var c : all) {
      int index = indexInCategory.merge(c.category(), 1, Integer::sum) - 1;
      if (index % every != 0) {
        continue;
      }
      if (only != null && !c.id().matches(only) && !c.category().matches(only)) {
        continue;
      }
      result.add(c);
    }
    return result;
  }

  /**
   * Run the cases that are not done, one after the other, and write the results of each when it
   * is done. Returns the results of all cases, those that were done first.
   */
  private static List<CaseRunner.Result> runAndWrite(
    CaseRunner runner,
    List<RigCase> cases,
    RecordWriter.Done done,
    RecordWriter writer
  ) throws Exception {
    var results = new ArrayList<>(done.results());
    for (int i = 0; i < cases.size(); i++) {
      var c = cases.get(i);
      if (!done.cases().contains(c.id())) {
        var caseResults = runner.run(c, false);
        writer.write(c.id(), caseResults);
        results.addAll(caseResults);
      }
      if ((i + 1) % 50 == 0) {
        log((i + 1) + "/" + cases.size());
      }
    }
    return results;
  }

  /**
   * A record is taken up again with the cases it was started with: the cases that are done are
   * then the first of the selected ones, and the results stay in the order of the cases.
   */
  static void requireSelected(RecordWriter.Done done, List<RigCase> cases) {
    var first = cases.stream().limit(done.cases().size()).map(RigCase::id).toList();
    if (!first.equals(List.copyOf(done.cases()))) {
      throw new IllegalArgumentException(
        "The record that was stopped ran other cases than the selected ones; record it from the start"
      );
    }
  }

  static List<CaseRunner.Result> runSequential(CaseRunner runner, List<RigCase> cases) {
    var results = new ArrayList<CaseRunner.Result>();
    for (int i = 0; i < cases.size(); i++) {
      results.addAll(runner.run(cases.get(i), false));
      if ((i + 1) % 50 == 0) {
        log((i + 1) + "/" + cases.size());
      }
    }
    return results;
  }

  /** Run the cases in random order on many threads, as a server under load does. */
  private static List<CaseRunner.Result> runConcurrent(
    CaseRunner runner,
    List<RigCase> cases,
    int threads
  ) throws Exception {
    var shuffled = new ArrayList<>(cases);
    Collections.shuffle(shuffled, new Random(threads));
    Map<String, List<CaseRunner.Result>> byCase = new ConcurrentHashMap<>();
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    try {
      var futures = new ArrayList<Future<?>>();
      for (var c : shuffled) {
        futures.add(pool.submit(() -> byCase.put(c.id(), runner.run(c, false))));
      }
      for (var f : futures) {
        f.get();
      }
    } finally {
      pool.shutdown();
    }
    var results = new ArrayList<CaseRunner.Result>();
    for (var c : cases) {
      results.addAll(byCase.get(c.id()));
    }
    return results;
  }

  /**
   * The results that differ: case id, layer and the first line that differs.
   *
   * @param concurrent ignore the order of access/egress paths with the same cost. Concurrent
   *                   requests link their temporary edges to the same street vertices, which
   *                   changes the order of the edges of the vertices, and so the order in which
   *                   the street search finds stops at the same cost. The paths themselves must
   *                   be the same.
   */
  static List<String> compare(
    List<CaseRunner.Result> expected,
    List<CaseRunner.Result> actual,
    boolean concurrent
  ) {
    var diffs = new ArrayList<String>();
    Map<String, CaseRunner.Result> actualById = new LinkedHashMap<>();
    actual.forEach(r -> actualById.put(r.id(), r));
    for (var e : expected) {
      var a = actualById.remove(e.id());
      if (a == null) {
        diffs.add(e.id() + ": missing");
        continue;
      }
      for (String layer : CaseRunner.LAYERS) {
        // As blocks: the results of a record that was taken up again are read from its files
        var expectedText = RecordWriter.block(e.layer(layer));
        var actualText = RecordWriter.block(a.layer(layer));
        var d = concurrent
          ? firstDifference(withoutOrder(expectedText), withoutOrder(actualText))
          : firstDifference(expectedText, actualText);
        if (d != null) {
          diffs.add(e.id() + " " + layer + ": " + d);
        }
      }
    }
    actualById.keySet().forEach(id -> diffs.add(id + ": unexpected"));
    diffs.forEach(d -> log("DIFF " + d));
    return diffs;
  }

  private static String withoutOrder(String text) {
    return text.replaceAll(RaptorCapture.ORDER + "[0-9a-f]+", RaptorCapture.ORDER);
  }

  private static String firstDifference(String expected, String actual) {
    if (expected.equals(actual)) {
      return null;
    }
    var e = expected.split("\n", -1);
    var a = actual.split("\n", -1);
    for (int i = 0; i < Math.min(e.length, a.length); i++) {
      if (!e[i].equals(a[i])) {
        return "line " + (i + 1) + ": '" + e[i].strip() + "' != '" + a[i].strip() + "'";
      }
    }
    return "length " + e.length + " != " + a.length;
  }

  private static int countGraphqlErrors(List<CaseRunner.Result> results) {
    int count = 0;
    for (var r : results) {
      if (r.api().contains("\"errors\"")) {
        count++;
      }
    }
    return count;
  }

  static void log(String message) {
    System.err.println("[rig] " + message);
  }
}
