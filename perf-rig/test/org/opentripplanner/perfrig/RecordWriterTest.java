package org.opentripplanner.perfrig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecordWriterTest {

  private static final List<String> FILES = List.of(
    "api.txt",
    "routing.txt",
    "raptor.txt",
    "timings.tsv",
    "done.txt"
  );

  @TempDir
  Path tmp;

  @Test
  void oneBlockForEachResultInEachLayer() throws Exception {
    File dir = dir("record");
    try (var writer = new RecordWriter(dir, RecordWriter.Done.NONE)) {
      writer.write("a", List.of(result("a", "api a\n", 5), result("a/next1", "api a1", 7)));
      writer.write("b", List.of(result("b", "", 0)));
    }
    assertEquals("### a\napi a\n### a/next1\napi a1\n### b\n\n", read(dir, "api.txt"));
    assertEquals("### a\nrouting\n### a/next1\nrouting\n### b\nrouting\n", read(dir, "routing.txt"));
    assertEquals("id\tmillis\na\t5\na/next1\t7\nb\t0\n", read(dir, "timings.tsv"));
    assertEquals("a\nb\n", read(dir, "done.txt"));
  }

  /** The files are there for the cases that are done, also when the writer is never closed. */
  @Test
  void aCaseIsOnDiskWhenItIsWritten() throws Exception {
    File dir = dir("record");
    var writer = new RecordWriter(dir, RecordWriter.Done.NONE);
    writer.write("a", List.of(result("a", "api a", 5)));
    assertEquals("### a\napi a\n", read(dir, "api.txt"));
    assertEquals("a\n", read(dir, "done.txt"));
    writer.close();
  }

  @Test
  void aStoppedRecordIsTakenUpAgainWhereItStopped() throws Exception {
    var a = List.of(result("a", "api æ\n", 5), result("a/next1", "api a1", 7));
    var b = List.of(result("b", "api b\nsecond line", 9));

    File whole = dir("whole");
    try (var writer = new RecordWriter(whole, RecordWriter.Done.NONE)) {
      writer.write("a", a);
      writer.write("b", b);
    }

    // Stopped while it wrote the results of b: a block that is not complete, and half a character
    File stopped = dir("stopped");
    try (var writer = new RecordWriter(stopped, RecordWriter.Done.NONE)) {
      writer.write("a", a);
    }
    append(stopped, "api.txt", "### b\napi".getBytes(StandardCharsets.UTF_8));
    append(stopped, "api.txt", new byte[] { (byte) 0xC3 });
    append(stopped, "timings.tsv", "b\t".getBytes(StandardCharsets.UTF_8));

    var done = RecordWriter.readDone(stopped);
    assertEquals(Set.of("a"), done.cases());
    assertEquals(List.of("a", "a/next1"), done.results().stream().map(CaseRunner.Result::id).toList());
    assertEquals(List.of(), RecordCommand.compare(a, done.results(), false));
    assertEquals(7_000_000, done.results().get(1).nanos());

    try (var writer = new RecordWriter(stopped, done)) {
      writer.write("b", b);
    }
    for (String file : FILES) {
      assertEquals(read(whole, file), read(stopped, file), file);
    }
  }

  /** A case that all layers have, but that done.txt does not name, may lack a result: it is run again. */
  @Test
  void aCaseCountsAsDoneOnlyWhenItIsNamed() throws Exception {
    File dir = dir("record");
    try (var writer = new RecordWriter(dir, RecordWriter.Done.NONE)) {
      writer.write("a", List.of(result("a", "api a", 5)));
      writer.write("b", List.of(result("b", "api b", 5)));
    }
    Files.writeString(new File(dir, "done.txt").toPath(), "a\n");
    assertEquals(Set.of("a"), RecordWriter.readDone(dir).cases());
  }

  @Test
  void nothingIsDoneWhereNoRecordWasStarted() throws Exception {
    assertEquals(RecordWriter.Done.NONE, RecordWriter.readDone(dir("empty")));
  }

  @Test
  void aRecordIsTakenUpAgainWithTheSameCases() {
    var cases = List.of(rigCase("a"), rigCase("b"), rigCase("c"));
    RecordCommand.requireSelected(RecordWriter.Done.NONE, cases);
    RecordCommand.requireSelected(done("a", "b"), cases);
    assertThrows(IllegalArgumentException.class, () -> RecordCommand.requireSelected(done("b"), cases));
    assertThrows(IllegalArgumentException.class, () -> RecordCommand.requireSelected(done("a", "x"), cases));
  }

  @Test
  void theCaseOfAPage() {
    assertEquals("paging-1", RecordWriter.caseOf("paging-1/next2"));
    assertEquals("transit-1", RecordWriter.caseOf("transit-1"));
  }

  private static RecordWriter.Done done(String... cases) {
    return new RecordWriter.Done(new java.util.LinkedHashSet<>(List.of(cases)), List.of());
  }

  private static RigCase rigCase(String id) {
    return new RigCase(id, "x", 0, 0, Map.of());
  }

  private static CaseRunner.Result result(String id, String api, long millis) {
    return new CaseRunner.Result(
      id,
      Map.of(),
      api,
      "routing",
      "raptor\n",
      List.of(),
      List.of(),
      millis * 1_000_000,
      null,
      null
    );
  }

  private File dir(String name) {
    File dir = tmp.resolve(name).toFile();
    dir.mkdirs();
    return dir;
  }

  private static String read(File dir, String name) throws IOException {
    return Files.readString(new File(dir, name).toPath(), StandardCharsets.UTF_8);
  }

  private static void append(File dir, String name, byte[] bytes) throws IOException {
    Files.write(new File(dir, name).toPath(), bytes, StandardOpenOption.APPEND);
  }
}
