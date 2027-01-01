package to.etc.rr.plan;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import to.etc.rr.topo.Sites;
import to.etc.rr.util.Plain;

/**
 * Checkpoints of a long run, to go on from where it stopped.
 *
 * <p>Every so many rounds of the negotiation each variant of a routing writes where it stands: the
 * maps' logs of via sites and their own tables as they stand, the states, the connections, the
 * prices, and what the negotiation carries from round to round (its best routing so far, how long it
 * has stalled). A run started again with
 * the same program, board and settings makes its routings as before up to the negotiation; a
 * variant with a checkpoint then takes it up and goes on from that round, and ends as the run that
 * was not stopped would have. The board and the settings are checked: a checkpoint of another run is
 * refused.
 *
 * <p>A run may also go on from another run's checkpoints on purpose ({@link Run#strict} false): with
 * other settings or another version of the program, to try a change from where that run stood
 * instead of from the start. Only the board must be the same, and the maps the run builds. What the
 * negotiation carries is taken from the checkpoint; the settings, the parameters of the cost (but
 * the price of congestion reached) and the experiment's own are this run's. What differs is said, in
 * the stages and on the error stream.
 *
 * <p>A run makes several routings (the pairs laid alone first, then the rest; the pairs that failed
 * laid again): they are numbered in the order the run makes them, which is the same every time.
 * Each variant of each routing has a file of its own, replaced at each checkpoint.
 *
 * <p>A run that lays its pairs alone first ({@code PairsFirst}) also writes, once, what that stage
 * left ({@link #writePairs}). A run that goes on takes it up and does not lay the pairs again; and a
 * run that starts from the beginning may be told to take another run's ({@link Run#pairsFrom}): a
 * run that tries a change which leaves the pairs as they were then begins where its routing differs.
 */
public final class Checkpoint {
  private Checkpoint() {}

  private static final String MAGIC = "rr checkpoint 6";

  private static final int IN_NEGOTIATION = 0;
  private static final int IN_REPAIR = 1;
  private static final int AFTER_NEGOTIATION = 2;

  /** The directory, under a run's checkpoints, of those kept from where the repairs begin. */
  public static final String AT_REPAIR = "at-repair";

  /** The directory, under a run's checkpoints, of those kept from where each variant's negotiation ended. */
  public static final String AT_SETTLE = "at-settle";

  /**
   * The checkpoints of a run: where they go and how often, and where it goes on from.
   */
  public static final class Run {
    /** Where the run writes its checkpoints; null: none. */
    public final Path dir;

    public final int every;

    /** Where the run takes checkpoints up from; null: it starts from the beginning. */
    public final Path from;

    /**
     * Whether only a checkpoint of the same run is taken up (the same program, settings and board),
     * as when a stopped run goes on; if not, only the board must be the same.
     */
    public final boolean strict;

    /** A digest of the program (its jar). */
    public final String program;

    /** The settings, one a line: the {@code -Dwe.*} switches and the arguments that count. */
    public final String settings;

    /** A digest of the board (and its KiCad project). */
    public final String board;

    /**
     * A directory of checkpoints to take the pairs as laid alone from ({@link #loadPairs}), though
     * the run starts from the beginning and whatever its settings or program; null: only a run that
     * goes on takes them, from {@link #from}.
     */
    public Path pairsFrom;

    /**
     * Whether each variant's first checkpoint of the repairs after the drawing (the state its
     * repairs begin from) is also kept, in {@link #AT_REPAIR} under {@link #dir}, with the pairs as
     * laid alone beside it: a run told to go on from that directory makes only the repairs and what
     * follows them, so a change of those is tried from the very state the other run had there.
     */
    public boolean keepRepair;

    /**
     * Whether each variant's state as its negotiation left it (before the settling and the drawing)
     * is kept, in {@link #AT_SETTLE} under {@link #dir}, with the pairs as laid alone beside it: a
     * run told to go on from that directory makes the settling, the drawing, the repairs and what
     * follows, so a change of those is tried from the very state the other run had there. It is not
     * one of the run's own checkpoints: a stopped run goes on from those.
     */
    public boolean keepSettle;

    private final Set<String> keptAtRepair = new LinkedHashSet<>();

    private int routings;

    /**
     * {@code args}: the arguments the routing depends on, one a line ({@code name=value}); the
     * {@code -Dwe.*} switches are added.
     */
    public Run(Path dir, int every, Path from, boolean strict, String args, String board) {
      if (every < 1) {
        throw new IllegalArgumentException("a checkpoint every " + every + " rounds");
      }
      this.dir = dir;
      this.every = every;
      this.from = from;
      this.strict = strict;
      this.program = program();
      this.settings = switches() + args;
      this.board = board;
    }

    /** A stopped run's checkpoints, to go on from: written to and taken up from {@code dir}. */
    public static Run goOn(Path dir, int every, String args, String board) {
      return new Run(dir, every, dir, true, args, board);
    }

    /**
     * Sets how many routings the run has made: of a run that took its pairs up, as many as the run
     * that laid them had made then, so that the routings that follow have the numbers they had there.
     */
    public synchronized void routings(int made) {
      routings = made;
    }

    /** The next routing of the run, on maps as printed ({@code Router.print}). */
    public synchronized At next(List<String> maps) {
      routings++;
      return new At(this, routings, digest(String.join("\n", maps)));
    }
  }

  /** One routing of a run: its number in the run and a digest of its maps as built. */
  public record At(Run run, int routing, String maps) {
    Path file(int variant) {
      return run.dir.resolve(name(variant));
    }

    Path from(int variant) {
      return run.from.resolve(name(variant));
    }

    private String name(int variant) {
      return "routing" + routing + "-variant" + variant + ".ckpt";
    }
  }

  /** What the negotiation ({@link Ripup#negotiate}) carries from one round to the next. */
  public static final class Loop {
    int iteration;
    Object bestKey;
    Context.Snapshot bestSnap;
    int stall;
    int firstViolations;
    int bestJudged;
    Object bestJudgedKey;
    Context.Snapshot bestJudgedSnap;
    int judgedStall;
    String judgedNote;
    Map<Integer, Integer> squeezing;
    int squeezedRips;

    /**
     * With one plan a round ({@code Options.onePlan}): by wire, the via points of the plans refused for a connection
     * still open, and how many plans that were. Null in a checkpoint written before these were kept.
     */
    Map<Integer, List<double[]>> struckOf;

    Map<Integer, Integer> refusedOf;
  }

  /**
   * What the repair after the drawing ({@code Router.afterDrawn}) carries from one round to the
   * next: the round, the drawing it repairs, and its own state; or, {@link #repaired}, the drawing
   * the repair left.
   */
  public static final class Repair {
    public int fix;

    /** Written after the last round: what follows the repair goes on from {@link #now}. */
    public boolean repaired;

    public to.etc.rr.realize.Relax.Realized now;
    public boolean disturbed;
    public int bestScore;
    public Context.Snapshot bestRepair;
    public int bestFix;
    public Set<Integer> openAtDrawn;

    /**
     * A negotiation of an earlier repair went back to where it began ({@code we.repair.negotiate=adapt}
     * goes by it). A checkpoint written before this was kept reads as false, which is right where
     * the repairs begin.
     */
    public boolean negotiationLost;
  }

  /** What a checkpoint written when the negotiation has ended carries of its own: nothing. */
  public static final class Negotiated {}

  /**
   * What a checkpoint gives back: where the negotiation stood, or where the repair stood, or,
   * {@code negotiated}, that the negotiation had ended; {@code other}, if not null, what was
   * another in the run that wrote it (the program, settings, classes).
   */
  public record Taken(Loop loop, Repair repair, boolean negotiated, String other) {}

  /**
   * The pairs as a run laid them alone, taken up: {@code kept} what {@link #writePairs} was given,
   * {@code routings} how many routings that run had made then, {@code file} where it was read, and
   * {@code said} what to say of it in the report ("" for the run's own, gone on from).
   */
  public record Pairs(Object kept, int routings, Path file, String said) {}

  private static final String PAIRS_MAGIC = MAGIC + ", the pairs";

  /** Where {@code run} writes what its pairs laid alone left; null if it writes no checkpoints. */
  public static Path pairsFile(Run run) {
    return run.dir == null ? null : run.dir.resolve("pairs.ckpt");
  }

  /**
   * Writes what the pairs laid alone left for the rest of the run ({@code kept}: plain data, see
   * {@link Plain}), with how many routings the run has made.
   */
  public static void writePairs(Run run, Object kept) {
    long t0 = System.nanoTime();
    Path file = pairsFile(run);
    Path part = file.resolveSibling(file.getFileName() + ".part");
    try {
      Files.createDirectories(run.dir);
      try (OutputStream os = Files.newOutputStream(part);
          DataOutputStream data = new DataOutputStream(new BufferedOutputStream(os, 1 << 20))) {
        data.writeUTF(PAIRS_MAGIC);
        data.writeUTF(run.program);
        data.writeUTF(run.settings);
        data.writeUTF(run.board);
        synchronized (run) {
          data.writeInt(run.routings);
        }
        new Plain.Out(data).write(kept);
      }
      Files.move(part, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      System.err.printf(
          java.util.Locale.ROOT, "checkpoint: the pairs as laid alone: %.1f MB in %.1f s%n", Files.size(file) / 1e6, (System.nanoTime() - t0) / 1e9);
    } catch (IOException e) {
      throw new UncheckedIOException("the checkpoint " + file + " could not be written", e);
    }
  }

  /**
   * The pairs as an earlier run laid them alone, if {@code run} takes them up: from {@link
   * Run#pairsFrom} if that is given (it must have them; only the board must be the same, and what
   * differs is said), else from the checkpoints the run goes on from, if they have them (as strict as
   * the run is: {@link Run#strict}). Null: the run lays its pairs itself.
   */
  public static Pairs loadPairs(Run run) {
    Path dir = run.pairsFrom != null ? run.pairsFrom : run.from;
    if (dir == null) {
      return null;
    }
    Path file = dir.resolve("pairs.ckpt");
    if (!Files.exists(file)) {
      if (run.pairsFrom != null) {
        throw new to.etc.rr.board.BadInput(
            file + ": no such checkpoint (a run writes it, with --checkpoints, when its pairs are laid and it goes on to the rest)");
      }
      return null;
    }
    boolean strict = run.pairsFrom == null && run.strict;
    try (InputStream is = Files.newInputStream(file);
        DataInputStream data = new DataInputStream(new BufferedInputStream(is, 1 << 20))) {
      if (!PAIRS_MAGIC.equals(data.readUTF())) {
        throw new to.etc.rr.board.BadInput(file + " is not a checkpoint of the pairs this program reads");
      }
      String program = data.readUTF();
      String settings = data.readUTF();
      String board = data.readUTF();
      if (!board.equals(run.board)) {
        throw new to.etc.rr.board.BadInput(file + " is of another board");
      }
      List<String> other = new ArrayList<>();
      if (!program.equals(run.program)) {
        other.add("another program");
      }
      other.addAll(differences(settings, run.settings));
      int routings = data.readInt();
      Plain.In in = new Plain.In(data);
      Object kept = in.read();
      for (String c : in.changes()) {
        other.add("class " + c);
      }
      if (strict && !other.isEmpty()) {
        throw new to.etc.rr.board.BadInput(file + " is of another run: " + String.join("; ", other));
      }
      System.err.println(
          "checkpoint: the pairs taken up as laid alone, from " + file
              + (other.isEmpty() ? "" : ", another run: " + String.join("; ", other)));
      String said =
          run.pairsFrom == null && other.isEmpty()
              ? ""
              : ", in " + (other.isEmpty() ? "an earlier run" : "another run") + ", whose checkpoint this one took them from";
      return new Pairs(kept, routings, file, said);
    } catch (IOException e) {
      throw new UncheckedIOException("the checkpoint " + file + " could not be read", e);
    }
  }

  /** Whether {@code ctx} writes checkpoints. */
  public static boolean writes(Context ctx) {
    return ctx.checkpoint != null && ctx.checkpoint.run().dir != null;
  }

  /** Whether {@code ctx} writes a checkpoint at the start of this round of the negotiation. */
  static boolean due(Context ctx) {
    return writes(ctx) && ctx.rounds % ctx.checkpoint.run().every == 0;
  }

  /**
   * Writes where {@code ctx} stands at the start of a round of the negotiation, with the
   * negotiation's own {@code loop}: to a file beside the last, which then replaces it.
   */
  static void write(Context ctx, Loop loop) {
    write(ctx, IN_NEGOTIATION, loop);
  }

  /** Writes where {@code ctx} stands at the start of a round of the repair after the drawing. */
  public static void write(Context ctx, Repair repair) {
    write(ctx, IN_REPAIR, repair);
  }

  /** Whether {@code ctx}'s run keeps each variant's state as its negotiation left it ({@link Run#keepSettle}). */
  public static boolean keepsNegotiated(Context ctx) {
    return writes(ctx) && ctx.checkpoint.run().keepSettle;
  }

  /**
   * Writes where {@code ctx} stands when the negotiation of its routing has ended, to {@link
   * #AT_SETTLE} under the run's checkpoints (the run's own checkpoint of the variant stays as it is).
   */
  public static void writeNegotiated(Context ctx) {
    write(ctx, AFTER_NEGOTIATION, new Negotiated());
  }

  /**
   * One variant writes at a time: a checkpoint takes a copy of the variant's states for as long as
   * it is written, and a large board's raced variants fill the heap between them already.
   */
  private static final Object WRITING = new Object();

  private static void write(Context ctx, int stage, Object own) {
    synchronized (WRITING) {
      writeOne(ctx, stage, own);
    }
  }

  private static void writeOne(Context ctx, int stage, Object own) {
    long t0 = System.nanoTime();
    At at = ctx.checkpoint;
    Path file = at.file(ctx.variant);
    if (stage == AFTER_NEGOTIATION) {
      file = at.run().dir.resolve(AT_SETTLE).resolve(file.getFileName());
    }
    Path part = file.resolveSibling(file.getFileName() + ".part");
    try {
      Files.createDirectories(file.getParent());
      try (OutputStream os = Files.newOutputStream(part);
          DataOutputStream data = new DataOutputStream(new BufferedOutputStream(os, 1 << 20))) {
        data.writeUTF(MAGIC);
        data.writeUTF(at.run().program);
        data.writeUTF(at.run().settings);
        data.writeUTF(at.run().board);
        data.writeInt(at.routing());
        data.writeUTF(at.maps());
        data.writeInt(ctx.variant);
        data.writeInt(ctx.rounds);
        data.writeInt(stage);
        Plain.Out out = new Plain.Out(data);
        List<List<Sites.LogEntry>> logs = new ArrayList<>();
        for (Layer layer : ctx.layers) {
          logs.add(Sites.done(Sites.log(layer.pmap))); // (only ever done again)
        }
        out.write(logs);
        out.write(ctx.snapshot());
        out.fields(ctx.params);
        out.write(new ArrayList<>(ctx.conns.values()));
        out.write(ctx.unrouted);
        out.write(ctx.broke);
        out.write(ctx.narrowed);
        out.write(ctx.stages);
        out.write(ctx.joined);
        out.write(ctx.repairViolators);
        out.write(ctx.repairOldOpen);
        out.write(ctx.exp);
        // what each connection takes alone, as worked out on the map as it was when first asked
        // (a run that goes on would work it out on the map as it is then, and route otherwise)
        out.write(ctx.alone == null ? null : new LinkedHashMap<>(ctx.alone));
        for (Layer layer : ctx.layers) {
          out.write(layer.demand);
          out.write(layer.airIndex);
          out.write(layer.state.net);
          out.write(layer.state.fresh);
          // (the slots a site takes next: left by changes undone, which the log does not hold)
          out.write(new ArrayList<>(Sites.freeSlots(layer.pmap)));
          out.write(tables(layer.pmap));
          out.write(new LinkedHashMap<>(layer.pmap.sites));
        }
        out.fields(own);
      }
      Files.move(part, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      if (stage == AFTER_NEGOTIATION) {
        Path pairs = at.run().dir.resolve("pairs.ckpt");
        if (Files.exists(pairs) && !Files.exists(file.resolveSibling("pairs.ckpt"))) {
          Files.copy(pairs, file.resolveSibling("pairs.ckpt"));
        }
      }
      if (stage == IN_REPAIR && at.run().keepRepair) {
        // The variant's first of the repair: before its first round, or after the repair when the
        // drawing left it nothing to do (not the first a run writes that itself went on from a
        // later round).
        Repair r = (Repair) own;
        boolean begins = r.repaired ? at.run().from == null : r.fix == 0;
        if (begins && at.run().keptAtRepair.add(file.getFileName().toString())) {
          Path keep = at.run().dir.resolve(AT_REPAIR);
          Files.createDirectories(keep);
          Files.copy(file, keep.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
          Path pairs = at.run().dir.resolve("pairs.ckpt");
          if (Files.exists(pairs) && !Files.exists(keep.resolve("pairs.ckpt"))) {
            Files.copy(pairs, keep.resolve("pairs.ckpt"));
          }
        }
      }
      { // (said on the error stream: the stages, which a run that goes on must give alike, have no times)
        System.err.printf(
            java.util.Locale.ROOT,
            "checkpoint: routing %d, variant %d, %s: %.0f MB in %.1f s%n",
            at.routing(),
            ctx.variant,
            stage == IN_NEGOTIATION
                ? "round " + ctx.rounds
                : stage == AFTER_NEGOTIATION
                    ? "after the negotiation"
                    : ((Repair) own).repaired ? "after the repair" : "repair round " + (((Repair) own).fix + 1),
            Files.size(file) / 1e6,
            (System.nanoTime() - t0) / 1e9);
      }
    } catch (IOException e) {
      throw new UncheckedIOException("the checkpoint " + file + " could not be written", e);
    }
  }

  /**
   * Takes up the checkpoint of {@code ctx}'s variant of this routing, if the run goes on from them
   * and there is one: {@code ctx} as it stood then, and the state of the negotiation or the repair
   * it stood in; null if there is none. {@code ctx} must be the variant as made again, before
   * anything was routed on it. IllegalStateException if the checkpoint is of another run, board or
   * routing.
   */
  public static Taken load(Context ctx) {
    At at = ctx.checkpoint;
    if (at == null || at.run().from == null) {
      return null;
    }
    return loadFile(ctx, at.from(ctx.variant));
  }

  private static Taken loadFile(Context ctx, Path file) {
    At at = ctx.checkpoint;
    Run run = at.run();
    if (!Files.exists(file)) {
      return null;
    }
    try (InputStream is = Files.newInputStream(file);
        DataInputStream data = new DataInputStream(new BufferedInputStream(is, 1 << 20))) {
      if (!MAGIC.equals(data.readUTF())) {
        throw new to.etc.rr.board.BadInput(file + " is not a checkpoint this program reads");
      }
      String program = data.readUTF();
      String settings = data.readUTF();
      String board = data.readUTF();
      if (!board.equals(run.board)) {
        throw new to.etc.rr.board.BadInput(file + " is of another board");
      }
      List<String> other = new ArrayList<>();
      if (!program.equals(run.program)) {
        other.add("another program");
      }
      other.addAll(differences(settings, run.settings));
      if (run.strict && !other.isEmpty()) {
        throw new to.etc.rr.board.BadInput(file + " is of another run: " + String.join("; ", other));
      }
      int routing = data.readInt();
      String maps = data.readUTF();
      int variant = data.readInt();
      if (routing != at.routing() || !maps.equals(at.maps()) || variant != ctx.variant) {
        throw new to.etc.rr.board.BadInput(file + " is of another routing of the run or of other maps");
      }
      int rounds = data.readInt();
      int stage = data.readInt();
      Plain.In in = new Plain.In(data);
      @SuppressWarnings("unchecked")
      List<List<Sites.LogEntry>> logs = (List<List<Sites.LogEntry>>) in.read();
      Context.Snapshot snap = (Context.Snapshot) in.read();
      if (run.strict) {
        in.fields(ctx.params);
      } else {
        // the parameters as this run's settings make them, the price of congestion as reached
        to.etc.rr.topo.CostParams saved = new to.etc.rr.topo.CostParams();
        in.fields(saved);
        ctx.params.presFac = saved.presFac;
      }
      @SuppressWarnings("unchecked")
      List<Connection> conns = (List<Connection>) in.read();
      // the joins it had made, as adopting a kept routing does (Router.adopt)
      @SuppressWarnings("unchecked")
      Set<Integer> unrouted = (Set<Integer>) in.read();
      @SuppressWarnings("unchecked")
      Map<Integer, to.etc.rr.realize.Drc.Violation> broke = (Map<Integer, to.etc.rr.realize.Drc.Violation>) in.read();
      @SuppressWarnings("unchecked")
      List<Context.Narrowed> narrowed = (List<Context.Narrowed>) in.read();
      @SuppressWarnings("unchecked")
      List<String> stages = (List<String>) in.read();
      @SuppressWarnings("unchecked")
      Set<Integer> joined = (Set<Integer>) in.read();
      for (int id : joined) {
        ctx.activate(id);
      }
      ctx.conns.values().removeIf(c -> c.plane && c.parent == null);
      ctx.restore(snap, logs);
      for (int id : new ArrayList<>(ctx.joined)) {
        if (!joined.contains(id)) {
          ctx.deactivate(id);
        }
      }
      Map<Integer, Connection> all = new LinkedHashMap<>();
      for (Connection c : conns) {
        all.put(c.wireId, c);
      }
      ctx.conns = all;
      ctx.unrouted = new LinkedHashSet<>(unrouted);
      ctx.broke = new LinkedHashMap<>(broke);
      ctx.narrowed = new ArrayList<>(narrowed);
      ctx.holdNarrowed();
      ctx.stages = Context.stageList(stages);
      ctx.joined = new LinkedHashSet<>(joined);
      @SuppressWarnings("unchecked")
      Set<Integer> rv = (Set<Integer>) in.read();
      ctx.repairViolators = rv;
      @SuppressWarnings("unchecked")
      Set<Integer> ro = (Set<Integer>) in.read();
      ctx.repairOldOpen = ro;
      @SuppressWarnings("unchecked")
      Map<String, String> exp = (Map<String, String>) in.read();
      if (run.strict) {
        ctx.exp = exp;
      }
      @SuppressWarnings("unchecked")
      Map<Integer, Double> alone = (Map<Integer, Double>) in.read();
      ctx.alone = alone;
      for (Layer layer : ctx.layers) {
        layer.demand = (double[]) in.read();
        @SuppressWarnings("unchecked")
        Map<Integer, Set<Integer>> air = (Map<Integer, Set<Integer>>) in.read();
        layer.airIndex = air;
        @SuppressWarnings("unchecked")
        Map<Integer, Integer> net = (Map<Integer, Integer>) in.read();
        layer.state.net = net;
        @SuppressWarnings("unchecked")
        Set<Integer> fresh = (Set<Integer>) in.read();
        layer.state.fresh = fresh;
        @SuppressWarnings("unchecked")
        List<Sites.Slot> free = (List<Sites.Slot>) in.read();
        Sites.setFreeSlots(layer.pmap, free);
        @SuppressWarnings("unchecked")
        Map<String, Object> tables = (Map<String, Object>) in.read();
        setTables(layer.pmap, tables);
        @SuppressWarnings("unchecked")
        Map<Integer, to.etc.rr.topo.Site> sites = (Map<Integer, to.etc.rr.topo.Site>) in.read();
        setSites(layer.pmap, sites);
        layer.state.resize();
        Sites.clearFree(layer.pmap, layer.state);
      }
      ctx.rebuildBarrier();
      ctx.rounds = rounds;
      Loop loop = null;
      Repair repair = null;
      boolean negotiated = stage == AFTER_NEGOTIATION;
      if (negotiated) {
        in.fields(new Negotiated());
      } else if (stage == IN_REPAIR) {
        repair = new Repair();
        in.fields(repair);
      } else {
        loop = new Loop();
        in.fields(loop);
      }
      for (String c : in.changes()) {
        other.add("class " + c);
      }
      if (run.strict && !other.isEmpty()) {
        throw new to.etc.rr.board.BadInput(file + " is of another run: " + String.join("; ", other));
      }
      String said = other.isEmpty() ? null : String.join("; ", other);
      if (said != null) {
        System.err.println("checkpoint: " + file + " taken up from another run: " + said);
      }
      return new Taken(loop, repair, negotiated, said);
    } catch (IOException e) {
      throw new UncheckedIOException("the checkpoint " + file + " could not be read", e);
    }
  }

  /**
   * What of a map the log does not give back as it was: a map with changes undone (a routing taken
   * back to its best) has its spokes in another order and some capacities, caches and marks of what
   * changed otherwise than the same changes done afresh. Its own tables are written as they stand,
   * by name; the via sites apart ({@link #setSites}), the log and the free slots apart, and what is
   * not the map's own (the free space, the view, the others' lines, what is attached to it) not.
   */
  private static final Set<String> NOT_TABLES =
      Set.of("freeSpace", "cornersOf", "outlines", "spots", "tris", "rings", "ringAt", "places", "view", "others", "attached", "siteLog", "logForgotten", "freeSlots", "sites", "siteOfVertex");

  private static List<java.lang.reflect.Field> tableFields() {
    List<java.lang.reflect.Field> out = new ArrayList<>();
    for (java.lang.reflect.Field f : to.etc.rr.topo.PlanarMap.class.getDeclaredFields()) {
      if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || NOT_TABLES.contains(f.getName())) {
        continue;
      }
      f.setAccessible(true);
      out.add(f);
    }
    return out;
  }

  private static Map<String, Object> tables(to.etc.rr.topo.PlanarMap pmap) {
    Map<String, Object> out = new LinkedHashMap<>();
    try {
      for (java.lang.reflect.Field f : tableFields()) {
        out.put(f.getName(), f.get(pmap));
      }
    } catch (IllegalAccessException e) {
      throw new IllegalStateException(e);
    }
    return out;
  }

  /**
   * Sets the map's tables to {@code tables}: into the arrays and collections the map has where they
   * can take it (another part of the program may hold them), else in their place.
   */
  @SuppressWarnings({"unchecked", "rawtypes"})
  private static void setTables(to.etc.rr.topo.PlanarMap pmap, Map<String, Object> tables) {
    try {
      for (java.lang.reflect.Field f : tableFields()) {
        if (!tables.containsKey(f.getName())) {
          continue;
        }
        Object v = tables.get(f.getName());
        Object now = f.get(pmap);
        if (v != null && now != null && v.getClass().isArray() && now.getClass() == v.getClass()
            && java.lang.reflect.Array.getLength(v) == java.lang.reflect.Array.getLength(now)) {
          System.arraycopy(v, 0, now, 0, java.lang.reflect.Array.getLength(v));
        } else if (now instanceof to.etc.rr.util.IntList il) {
          to.etc.rr.util.IntList from = (to.etc.rr.util.IntList) v;
          il.clear();
          for (int i = 0; i < from.size(); i++) {
            il.add(from.get(i));
          }
        } else if (now instanceof Map m && v instanceof Map w && inPlace(m)) {
          m.clear();
          m.putAll(w);
        } else if (now instanceof java.util.Collection c && v instanceof java.util.Collection w && inPlace(c)) {
          c.clear();
          c.addAll(w);
        } else {
          f.set(pmap, v);
        }
      }
    } catch (IllegalAccessException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Whether a collection of the map may be filled again where it is (a mutable one). */
  private static boolean inPlace(Object c) {
    String n = c.getClass().getName();
    return !n.startsWith("java.util.ImmutableCollections$") && !n.startsWith("java.util.Collections$");
  }

  /**
   * The via sites as they stood, set into the map's own (the same objects, which its other tables
   * point at): IllegalStateException if the map does not have the same sites.
   */
  private static void setSites(to.etc.rr.topo.PlanarMap pmap, Map<Integer, to.etc.rr.topo.Site> saved) {
    if (!saved.keySet().equals(pmap.sites.keySet())) {
      throw new IllegalStateException("the map's via sites are not those of the checkpoint");
    }
    try {
      for (var e : saved.entrySet()) {
        to.etc.rr.topo.Site to = pmap.sites.get(e.getKey());
        for (java.lang.reflect.Field f : to.etc.rr.topo.Site.class.getDeclaredFields()) {
          if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
            f.setAccessible(true);
            f.set(to, f.get(e.getValue()));
          }
        }
      }
    } catch (IllegalAccessException e) {
      throw new IllegalStateException(e);
    }
    // and in the checkpoint's order: the run iterates the sites (the snapshot's vias among them), and a
    // map replayed from its log does not always hold them in the order the run had (taken up at a
    // repair round on the mainboard, 2026-12-13)
    Map<Integer, to.etc.rr.topo.Site> ordered = new LinkedHashMap<>();
    for (Integer k : saved.keySet()) {
      ordered.put(k, pmap.sites.get(k));
    }
    pmap.sites.clear();
    pmap.sites.putAll(ordered);
  }

  /** The program: a digest of its jar (or where its classes are, run from a build's classes). */
  public static String program() {
    try {
      Path jar = Path.of(Checkpoint.class.getProtectionDomain().getCodeSource().getLocation().toURI());
      return Files.isRegularFile(jar) ? digest(jar) : jar.toString();
    } catch (Exception e) {
      return "unknown";
    }
  }

  /** The {@code -Dwe.*} switches, one a line, by name. */
  static String switches() {
    StringBuilder b = new StringBuilder();
    to.etc.rr.Switches.given().forEach((k, v) -> b.append("-D").append(k).append('=').append(v).append('\n'));
    return b.toString();
  }

  /** The lines of the settings {@code was} and {@code now} differ in: what was, and what is now. */
  static List<String> differences(String was, String now) {
    Map<String, String> a = byName(was);
    Map<String, String> b = byName(now);
    List<String> d = new ArrayList<>();
    Set<String> names = new java.util.TreeSet<>(a.keySet());
    names.addAll(b.keySet());
    for (String n : names) {
      String x = a.get(n);
      String y = b.get(n);
      if (!java.util.Objects.equals(x, y)) {
        d.add(n + " " + (x == null ? "not given" : x) + " -> " + (y == null ? "not given" : y));
      }
    }
    return d;
  }

  private static Map<String, String> byName(String settings) {
    Map<String, String> m = new LinkedHashMap<>();
    for (String line : settings.split("\n")) {
      if (!line.isEmpty()) {
        int eq = line.indexOf('=');
        m.put(eq < 0 ? line : line.substring(0, eq), eq < 0 ? "" : line.substring(eq + 1));
      }
    }
    return m;
  }

  private static String digest(String text) {
    return HexFormat.of().formatHex(sha().digest(text.getBytes(StandardCharsets.UTF_8)));
  }

  private static String digest(Path file) throws IOException {
    MessageDigest md = sha();
    try (InputStream is = Files.newInputStream(file)) {
      byte[] buf = new byte[1 << 16];
      for (int n; (n = is.read(buf)) > 0; ) {
        md.update(buf, 0, n);
      }
    }
    return HexFormat.of().formatHex(md.digest());
  }

  private static MessageDigest sha() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
