package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.etc.rr.board.Board;
import to.etc.rr.io.Dsn;
import to.etc.rr.plan.Checkpoint;
import to.etc.rr.plan.Options;

/** A run stopped and gone on from its checkpoints ends as the run that was not stopped ({@link Checkpoint}). */
class CheckpointTest {
  private static Board board() throws Exception {
    return Dsn.readDsn("boards/juno-chorus.dsn").board;
  }

  private static Router.Args args(Board board) {
    Options options = new Options();
    options.portfolio = 2;
    return Router.args().options(options).workers(2);
  }

  /** The routing's traces by wire, in wire order. */
  private static Map<Integer, List<double[]>> traces(RoutingResult r) {
    return new TreeMap<>(r.polylines());
  }

  private static void assertSame(RoutingResult want, RoutingResult got) {
    Map<Integer, List<double[]>> a = traces(want);
    Map<Integer, List<double[]>> b = traces(got);
    assertEquals(a.keySet(), b.keySet());
    for (int w : a.keySet()) {
      List<double[]> pa = a.get(w);
      List<double[]> pb = b.get(w);
      assertEquals(pa.size(), pb.size(), "wire " + w);
      for (int i = 0; i < pa.size(); i++) {
        assertArrayEquals(pa.get(i), pb.get(i), 0.0, "wire " + w + " point " + i);
      }
    }
    assertEquals(want.unrouted.size(), got.unrouted.size());
  }

  @Test
  @Tag("slow")
  void aRunStoppedAndGoneOnEndsAsTheRunNotStopped(@TempDir Path tmp) throws Exception {
    Board board = board();
    RoutingResult whole = Router.routeBoard(board, args(board));
    Path dir = tmp.resolve("ck");
    // stopped once a variant has begun its fourth round
    Parallel.StopFlag stop = Parallel.stopFlag();
    List<Integer> rounds = new ArrayList<>();
    Router.Args first = args(board);
    first.checkpoints = new Checkpoint.Run(dir, 2, null, true, "portfolio=2\n", "board juno-chorus");
    first.stop(stop);
    first.events(
        e -> {
          if (e.get("round") instanceof Integer r) {
            synchronized (rounds) {
              rounds.add(r);
            }
            if (r >= 4) {
              stop.set();
            }
          }
        });
    assertThrows(RuntimeException.class, () -> Router.routeBoard(board, first));
    try (var files = Files.list(dir)) {
      assertTrue(files.anyMatch(f -> f.toString().endsWith(".ckpt")), "a checkpoint was written");
    }
    // (a copy as the stop left them, to try other settings from later)
    Path stopped = tmp.resolve("stopped");
    Files.createDirectories(stopped);
    try (var files = Files.list(dir)) {
      for (Path f : files.toList()) {
        Files.copy(f, stopped.resolve(f.getFileName()));
      }
    }
    Router.Args then = args(board);
    then.checkpoints = Checkpoint.Run.goOn(dir, 2, "portfolio=2\n", "board juno-chorus");
    RoutingResult goneOn = Router.routeBoard(board, then);
    assertTrue(
        goneOn.stats.race.stream().anyMatch(r -> r.stages().stream().anyMatch(s -> s.startsWith("went on from the checkpoint at round "))),
        "a variant went on from its checkpoint");
    assertSame(whole, goneOn);
    // another run's checkpoints are refused when a stopped run goes on
    Router.Args other = args(board);
    other.checkpoints = Checkpoint.Run.goOn(dir, 2, "portfolio=2\nseed=1\n", "board juno-chorus");
    assertThrows(to.etc.rr.board.BadInput.class, () -> Router.routeBoard(board, other));
    // and taken up on purpose with other settings, from where the run stopped: what differs is
    // said; a new directory gets the new checkpoints, the old are left as they were
    Path branch = tmp.resolve("branch");
    long before = Files.getLastModifiedTime(stopped.resolve("routing1-variant0.ckpt")).toMillis();
    Router.Args from = args(board);
    from.checkpoints = new Checkpoint.Run(branch, 2, stopped, false, "portfolio=2\nseed=1\n", "board juno-chorus");
    RoutingResult branched = Router.routeBoard(board, from);
    assertTrue(
        branched.stats.race.stream()
            .anyMatch(r -> r.stages().stream().anyMatch(s -> s.startsWith("went on from the checkpoint ") && s.contains(" of another run: seed not given -> 1"))),
        "a variant went on from the other run's checkpoint, saying what differs");
    assertEquals(before, Files.getLastModifiedTime(stopped.resolve("routing1-variant0.ckpt")).toMillis());
    try (var files = Files.list(branch)) {
      assertTrue(files.anyMatch(f -> f.toString().endsWith(".ckpt")), "the branch wrote checkpoints of its own");
    }
    // but not of another board
    Router.Args elsewhere = args(board);
    elsewhere.checkpoints = new Checkpoint.Run(null, 2, stopped, false, "portfolio=2\n", "board other");
    assertThrows(to.etc.rr.board.BadInput.class, () -> Router.routeBoard(board, elsewhere));
  }

  /**
   * With one plan a round ({@link Options#onePlan}) the negotiation carries more from round to round: for a connection
   * whose plan was refused, the via points struck, so that its next plan is another. A run stopped and gone on has them
   * from its checkpoint, and ends as the run that was not stopped.
   */
  @Test
  @Tag("slow")
  void aRunWithOnePlanARoundStoppedAndGoneOnEndsAsTheRunNotStopped(@TempDir Path tmp) throws Exception {
    Board board = Dsn.readDsn("boards/rp2040-devboard.dsn").board;
    Router.Args all = args(board);
    all.options.onePlan = true;
    RoutingResult whole = Router.routeBoard(board, all);
    Path dir = tmp.resolve("ck");
    Parallel.StopFlag stop = Parallel.stopFlag();
    Router.Args first = args(board);
    first.options.onePlan = true;
    first.checkpoints = new Checkpoint.Run(dir, 2, null, true, "portfolio=2\nonePlan\n", "board rp2040-devboard");
    first.stop(stop);
    first.events(
        e -> {
          if (e.get("round") instanceof Integer r && r >= 6) {
            stop.set();
          }
        });
    assertThrows(RuntimeException.class, () -> Router.routeBoard(board, first));
    Router.Args then = args(board);
    then.options.onePlan = true;
    then.checkpoints = Checkpoint.Run.goOn(dir, 2, "portfolio=2\nonePlan\n", "board rp2040-devboard");
    RoutingResult goneOn = Router.routeBoard(board, then);
    assertTrue(
        goneOn.stats.race.stream().anyMatch(r -> r.stages().stream().anyMatch(s -> s.startsWith("went on from the checkpoint at round "))),
        "a variant went on from its checkpoint");
    assertSame(whole, goneOn);
    // (and the rule does act on this board: without it the routing is another)
    Router.Args without = args(board);
    without.options.onePlan = false;
    RoutingResult plain = Router.routeBoard(board, without);
    assertTrue(differ(plain, whole), "the rule changes this board's routing");
  }

  private static boolean differ(RoutingResult a, RoutingResult b) {
    Map<Integer, List<double[]>> pa = traces(a);
    Map<Integer, List<double[]>> pb = traces(b);
    if (!pa.keySet().equals(pb.keySet())) {
      return true;
    }
    for (int w : pa.keySet()) {
      if (pa.get(w).size() != pb.get(w).size()) {
        return true;
      }
      for (int i = 0; i < pa.get(w).size(); i++) {
        if (!java.util.Arrays.equals(pa.get(w).get(i), pb.get(w).get(i))) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * The checkpoints kept from where the repairs begin ({@link Checkpoint.Run#keepRepair}): one a
   * variant, beside the run's own. A run that goes on from them makes only the repairs after the
   * drawing and what follows, and ends as the run that wrote them.
   */
  @Test
  @Tag("slow")
  void aRunGoneOnFromWhereTheRepairsBeginEndsAsTheWholeRun(@TempDir Path tmp) throws Exception {
    Board board = board();
    Path dir = tmp.resolve("ck");
    Router.Args first = args(board);
    first.checkpoints = new Checkpoint.Run(dir, 2, null, true, "portfolio=2\n", "board juno-chorus");
    first.checkpoints.keepRepair = true;
    RoutingResult whole = Router.routeBoard(board, first);
    Path kept = dir.resolve(Checkpoint.AT_REPAIR);
    List<String> files;
    try (var list = Files.list(kept)) {
      files = list.map(f -> f.getFileName().toString()).sorted().toList();
    }
    assertEquals(List.of("routing1-variant0.ckpt", "routing1-variant1.ckpt"), files);
    Router.Args then = args(board);
    // (as --go-on-from takes them: another run's, on purpose)
    then.checkpoints = new Checkpoint.Run(tmp.resolve("ck2"), 2, kept, false, "portfolio=2\n", "board juno-chorus");
    RoutingResult goneOn = Router.routeBoard(board, then);
    for (var r : goneOn.stats.race) {
      assertTrue(
          r.stages().stream()
              .anyMatch(
                  s ->
                      s.startsWith("went on from the checkpoint at repair round 1")
                          || s.startsWith("went on from the checkpoint after the repair")),
          () -> "a variant did not go on from where its repairs begin: " + r.stages());
    }
    assertTrue(
        goneOn.stats.race.stream().anyMatch(r -> r.stages().stream().anyMatch(s -> s.startsWith("went on from the checkpoint at repair round 1"))),
        "no variant had a repair to make: the test shows nothing");
    assertSame(whole, goneOn);
  }

  /**
   * The states kept from where each variant's negotiation ended ({@link Checkpoint.Run#keepSettle}):
   * one a variant, in a directory of their own, the run's own checkpoints as they were. A run that
   * goes on from them makes the settling, the drawing, the repairs and what follows, and ends as
   * the run that wrote them.
   */
  @Test
  @Tag("slow")
  void aRunGoneOnFromWhereTheNegotiationEndedEndsAsTheWholeRun(@TempDir Path tmp) throws Exception {
    Board board = board();
    Path dir = tmp.resolve("ck");
    Router.Args first = args(board);
    first.checkpoints = new Checkpoint.Run(dir, 2, null, true, "portfolio=2\n", "board juno-chorus");
    first.checkpoints.keepSettle = true;
    RoutingResult whole = Router.routeBoard(board, first);
    Path kept = dir.resolve(Checkpoint.AT_SETTLE);
    List<String> files;
    try (var list = Files.list(kept)) {
      files = list.map(f -> f.getFileName().toString()).sorted().toList();
    }
    assertEquals(List.of("routing1-variant0.ckpt", "routing1-variant1.ckpt"), files);
    Router.Args then = args(board);
    // (as --go-on-from takes them: another run's, on purpose)
    then.checkpoints = new Checkpoint.Run(tmp.resolve("ck2"), 2, kept, false, "portfolio=2\n", "board juno-chorus");
    RoutingResult goneOn = Router.routeBoard(board, then);
    for (var r : goneOn.stats.race) {
      List<String> stages = r.stages().stream().map(String::strip).toList();
      assertTrue(
          stages.stream().anyMatch(s -> s.startsWith("went on from the checkpoint after the negotiation")),
          () -> "a variant did not go on from where its negotiation ended: " + r.stages());
      assertEquals(1, stages.stream().filter(s -> s.startsWith("negotiated ")).count(), "the negotiation's stage is there once");
      assertTrue(stages.stream().anyMatch(s -> s.startsWith("settled ")), "the settling was made");
    }
    assertSame(whole, goneOn);
    // and the stages of the two runs are the same but for the line that says where it went on
    for (int v = 0; v < whole.stats.race.size(); v++) {
      List<String> a = whole.stats.race.get(v).stages().stream().map(s -> s.replaceAll(" @[0-9.]+s$", "")).toList();
      List<String> b =
          goneOn.stats.race.get(v).stages().stream()
              .filter(s -> !s.strip().startsWith("went on from the checkpoint"))
              .map(s -> s.replaceAll(" @[0-9.]+s$", ""))
              .toList();
      assertEquals(a, b, "variant " + v);
    }
  }

  /**
   * A run stopped inside the repairs after the drawing, at a variant's second repair round, goes on
   * with what the rounds before it left ({@link Checkpoint.Repair}: the best state, what was open
   * as drawn, whether a negotiation was lost) and ends as the run that was not stopped.
   */
  @Test
  @Tag("slow")
  void aRunStoppedInsideTheRepairsAndGoneOnEndsAsTheRunNotStopped(@TempDir Path tmp) throws Exception {
    Board board = board();
    RoutingResult whole = Router.routeBoard(board, args(board));
    Path dir = tmp.resolve("ck");
    Parallel.StopFlag stop = Parallel.stopFlag();
    Router.Args first = args(board);
    first.checkpoints = new Checkpoint.Run(dir, 2, null, true, "portfolio=2\n", "board juno-chorus");
    first.stop(stop);
    first.events(
        e -> {
          // (the report of a repair round comes after its checkpoint: done 1 is the second round)
          if ("design-rule repair".equals(e.get("phase")) && e.get("done") instanceof Double d && d >= 1) {
            stop.set();
          }
        });
    assertThrows(RuntimeException.class, () -> Router.routeBoard(board, first), "no variant made a second repair round: the test shows nothing");
    Router.Args then = args(board);
    then.checkpoints = Checkpoint.Run.goOn(dir, 2, "portfolio=2\n", "board juno-chorus");
    RoutingResult goneOn = Router.routeBoard(board, then);
    assertTrue(
        goneOn.stats.race.stream().anyMatch(r -> r.stages().stream().anyMatch(s -> s.startsWith("went on from the checkpoint at repair round 2"))),
        "no variant went on from its second repair round");
    assertSame(whole, goneOn);
  }

  /** The pair's own board of {@code PairRoutingTest}, with a net whose pads lie on either side of the pair. */
  private static Board pairBoard() {
    Board board = PairRoutingTest.pairBoard(false, false);
    board.netNames.put(3, "T");
    java.util.Set<Integer> front = java.util.Set.of(0);
    board.pads.add(to.etc.rr.board.Pad.rect(6, 15, 8, 0.6, 0.4, 3, 0.0, "J2-1", front));
    board.pads.add(to.etc.rr.board.Pad.rect(7, 15, 12, 0.6, 0.4, 3, 0.0, "J2-2", front));
    return board;
  }

  private static Router.Args pairArgs() {
    Options o = new Options();
    o.pairs = true;
    o.pairsAlone = true;
    return Router.args().options(o);
  }

  /**
   * The pairs laid alone are kept with a run's checkpoints. A run from the start that takes them from
   * there, and a run that goes on, lay none again and end as the run that laid them: the same
   * traces, the same report of the pairs, the routings numbered alike.
   */
  @Test
  void thePairsLaidAloneAreTakenUpFromACheckpoint(@TempDir Path tmp) throws Exception {
    RoutingResult whole = Router.routeBoard(pairBoard(), pairArgs());
    assertEquals("routed as a pair, laid alone first and kept", whole.pairs.get(0).how());
    Path dir = tmp.resolve("ck");
    Router.Args laid = pairArgs();
    laid.checkpoints = new Checkpoint.Run(dir, 2, null, true, "seed=0\n", "the pair's board");
    assertSame(whole, Router.routeBoard(pairBoard(), laid));
    assertTrue(Files.exists(dir.resolve("pairs.ckpt")), "the pairs as laid alone were written");
    List<String> ofLaid;
    try (var files = Files.list(dir)) {
      ofLaid = files.map(f -> f.getFileName().toString()).sorted().toList();
    }
    // from the start, with other settings, the pairs taken from the first run's checkpoints
    Path own = tmp.resolve("own");
    Router.Args taken = pairArgs();
    taken.checkpoints = new Checkpoint.Run(own, 2, null, true, "seed=1\n", "the pair's board");
    taken.checkpoints.pairsFrom = dir;
    RoutingResult second = Router.routeBoard(pairBoard(), taken);
    assertSame(whole, second);
    assertEquals(whole.pairs, second.pairs);
    assertEquals(whole.pairLaid, second.pairLaid);
    assertEquals(whole.stats.connections, second.stats.connections);
    assertEquals(whole.stats.routed, second.stats.routed);
    assertEquals(whole.stats.vias, second.stats.vias);
    assertTrue(second.stats.paired.contains("whose checkpoint this one took them from"), second.stats.paired);
    // (it lays no pairs: the only routing it makes is the rest's, numbered as in the run that laid them)
    try (var files = Files.list(own)) {
      List<String> ofTaken = files.map(f -> f.getFileName().toString()).sorted().toList();
      assertEquals(ofLaid.get(ofLaid.size() - 1), ofTaken.get(ofTaken.size() - 1));
      assertTrue(ofTaken.contains("pairs.ckpt"), "kept with its own checkpoints too");
      assertTrue(ofTaken.size() < ofLaid.size(), ofTaken + " of the run that took the pairs, " + ofLaid + " of the run that laid them");
    }
    // a run that goes on takes its own up
    Router.Args on = pairArgs();
    on.checkpoints = Checkpoint.Run.goOn(dir, 2, "seed=0\n", "the pair's board");
    RoutingResult third = Router.routeBoard(pairBoard(), on);
    assertSame(whole, third);
    assertEquals(whole.pairs, third.pairs);
    // but not another run's, nor another board's; and a directory named for the pairs must have them
    Router.Args other = pairArgs();
    other.checkpoints = Checkpoint.Run.goOn(dir, 2, "seed=1\n", "the pair's board");
    assertThrows(to.etc.rr.board.BadInput.class, () -> Router.routeBoard(pairBoard(), other));
    Router.Args elsewhere = pairArgs();
    elsewhere.checkpoints = new Checkpoint.Run(null, 2, null, true, "seed=0\n", "another board");
    elsewhere.checkpoints.pairsFrom = dir;
    assertThrows(to.etc.rr.board.BadInput.class, () -> Router.routeBoard(pairBoard(), elsewhere));
    Router.Args none = pairArgs();
    none.checkpoints = new Checkpoint.Run(null, 2, null, true, "seed=0\n", "the pair's board");
    none.checkpoints.pairsFrom = tmp.resolve("nothing");
    assertThrows(to.etc.rr.board.BadInput.class, () -> Router.routeBoard(pairBoard(), none));
  }

  /** The options: --go-on needs the directory; at least one round between checkpoints; what a checkpoint depends on leaves out the output and the threads. */
  @Test
  void theOptions() {
    to.etc.rr.cli.Cli.Args a = to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "--checkpoints", "ck", "--checkpoint-every", "3", "--go-on"));
    assertEquals("ck", a.checkpoints);
    assertEquals(3, a.checkpointEvery);
    assertTrue(a.goOn);
    assertEquals(10, to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn")).checkpointEvery);
    assertThrows(IllegalArgumentException.class, () -> to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "--go-on")));
    assertThrows(IllegalArgumentException.class, () -> to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "--checkpoints", "ck", "--checkpoint-every", "0")));
    to.etc.rr.cli.Cli.Args b = to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "--go-on-from", "old"));
    assertEquals("old", b.goOnFrom);
    assertEquals("base", to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "--pairs-from", "base")).pairsFrom);
    assertTrue(to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "--checkpoints", "ck", "--checkpoint-keep-repair")).checkpointKeepRepair);
    assertTrue(to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "--checkpoints", "ck", "--checkpoint-keep-settle")).checkpointKeepSettle);
    assertThrows(IllegalArgumentException.class, () -> to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "--checkpoint-keep-repair")));
    assertThrows(IllegalArgumentException.class, () -> to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "--checkpoints", "ck", "--go-on", "--go-on-from", "old")));
    String one = to.etc.rr.cli.Cli.settingsOf(to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "-o", "a.ses", "--workers", "2", "--seed", "1")));
    String two = to.etc.rr.cli.Cli.settingsOf(to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "-o", "b.ses", "--workers", "8", "--seed", "1", "--checkpoints", "ck", "--pairs-from", "base")));
    String other = to.etc.rr.cli.Cli.settingsOf(to.etc.rr.cli.Cli.parse(List.of("boards/juno-chorus.dsn", "--seed", "2")));
    assertEquals(one, two);
    assertTrue(!one.equals(other), "another seed is another run");
  }
}
