package to.etc.rr.io;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import to.etc.rr.board.Board;

/**
 * A parsed DSN: the routable board plus what the SES writer needs.
 *
 * <p>The maps keep the order their entries were put in.
 */
public final class Design {
  public String name;

  /**
   * The character the DSN quotes its strings with (its {@code string_quote}; the standard's is the
   * double quote). The session quotes its names with the same.
   */
  public char quote = '"';
  public Board board;
  public String unit = "um";
  public int resolution = 10;
  public Map<String, Integer> netIds = new LinkedHashMap<>();

  /** Image, ref, x, y, side, rot (file units). */
  public List<Placement> placements = new ArrayList<>();

  public String viaPadstack = "";

  /** Raw shape descriptors of the via padstack (s-expressions, see {@link Dsn}). */
  public List<List<Object>> viaShapes = new ArrayList<>();

  /** Every via padstack the DSN's structure offers, by name: its raw shape descriptors. */
  public Map<String, List<List<Object>>> viaPadstacks = new LinkedHashMap<>();

  /**
   * Net -> the padstack of its class's via, for the nets whose class names one other than {@link
   * #viaPadstack} ({@code Rules.netVia} holds its size).
   */
  public Map<Integer, String> netViaPadstack = new LinkedHashMap<>();

  /**
   * Nets KiCad sees as a pair by their names and the router does not ({@link
   * to.etc.rr.board.Pair#kicads}), with what the input asks of them.
   */
  public List<to.etc.rr.board.Pair> unpaired = new ArrayList<>();

  /** What the custom rules ask of the board's edge, its holes and its vias (null: nothing). */
  public Limits limits;

  /**
   * The board's own round holes, {x, y, diameter} (mm, the router's frame), of the KiCad board beside
   * the DSN: its through-hole pads' and its mounting holes'. A slot is none of them: KiCad holds
   * only drilled holes apart.
   */
  public List<double[]> holes = new ArrayList<>();

  /** Rule the DSN did not give -> what is used instead. */
  public Map<String, String> defaulted = new LinkedHashMap<>();

  /** What was done with routing already in the file. */
  public String droppedWiring = "";

  /** What was taken from the KiCad board and project beside the DSN. */
  public String kicad = "";

  /**
   * The KiCad files beside the DSN that are there and could not be read, each with what the board
   * is routed without for it. A front end shows them as warnings.
   */
  public List<String> kicadProblems = new ArrayList<>();

  /**
   * The custom rules, by name, that ask a least angle between two joined pieces of a track ({@code track_angle}). The fan
   * of short tracks a teardrop is written as breaks such a rule at every teardrop ({@link Ses#teardrops}).
   */
  public List<String> angleRules = new ArrayList<>();

  /** Why the {@code .kicad_pcb} beside the DSN could not be read (null: it was, or there is none). */
  public String boardUnread;

  /**
   * What to warn of where the session's grid, the DSN's own, is coarser than the margin (mm) the board is
   * routed with: a point is rounded by up to half a step, and copper laid at the clearance may then stand
   * nearer than it. Null where it is not.
   */
  public String gridNote(double margin) {
    double half = Dsn.unitMm(unit.toLowerCase(java.util.Locale.ROOT)) / resolution / 2.0;
    return half <= margin + 1e-12
        ? null
        : "the DSN's resolution (" + unit + " " + resolution + ") rounds the session's points by up to "
            + to.etc.rr.util.Num.g(half) + " mm, more than the margin of " + to.etc.rr.util.Num.g(margin)
            + " mm the board is routed with: copper may stand nearer than its clearance (export with a finer"
            + " resolution, or give a larger margin)";
  }

  /** One {@code (place ...)} of the placement section, in file units. */
  public record Placement(
      String image, String ref, double x, double y, String side, double rot) {}

  public Design(String name, Board board, String unit, int resolution) {
    this.name = name;
    this.board = board;
    this.unit = unit;
    this.resolution = resolution;
  }

  /** Net id -> name (the inverse of {@link #netIds}, in its order). */
  public Map<Integer, String> netNames() {
    Map<Integer, String> out = new LinkedHashMap<>();
    for (Map.Entry<String, Integer> e : netIds.entrySet()) {
      out.put(e.getValue(), e.getKey());
    }
    return out;
  }
}
