package to.etc.rr.io;

import com.google.gson.JsonElement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.operation.polygonize.Polygonizer;
import to.etc.rr.board.BadInput;
import to.etc.rr.geom.Geo;

/**
 * The parts of a KiCad board and its outline, for the placement mode ({@code to.etc.rr.place}).
 *
 * <p>Read from the {@code .kicad_pcb} and not from the DSN, for two things the DSN does not say:
 * which parts are locked, and that a board has no outline (KiCad then writes the box round
 * everything it has as the boundary).
 *
 * <p>Coordinates are those of the DSN: millimetres, y turned over.
 */
public final class KicadParts {
  /** mm: ends of the outline's lines this near each other are one point. */
  static final double JOIN = 0.01;

  private static final int CURVE_STEPS = 16;

  /**
   * One part. {@code body} is the room it takes: its courtyard where it has one ({@code yard}), else
   * the hull of its pads and of its drawings on the fabrication and silkscreen layers; null for a
   * part with none of these.
   */
  public record Part(
      String reference,
      String value,
      String footprint,
      String sheet,
      boolean back,
      boolean locked,
      double x,
      double y,
      double rotation,
      int pads,
      Geometry body,
      boolean yard,
      List<PadAt> at) {}

  /**
   * A pad: its net ("" for none), its middle, the box round it, whether it is on the front and on the back, and
   * the clearance it asks for itself, mm (a fiducial's; 0: none), and its number ("1", "A1"; "" for none). A
   * part's text and drawings on copper are pads here too, without a net and a number.
   */
  public record PadAt(String net, double x, double y, Geometry box, boolean front, boolean back, double clearance, String number) {
    /** Whether it is on side 0 (front) or 1 (back). */
    public boolean on(int side) {
      return side == 0 ? front : back;
    }
  }

  /** The parts, in the file's order. */
  public final List<Part> parts = new ArrayList<>();

  /** The board less its cutouts; several polygons where it is drawn in pieces. */
  public Geometry outline;

  /**
   * Nets that feed parts and do not say where they go: grounds, and those with {@link #FEW} pads or
   * more that have a copper zone, a pin that takes or gives power, or a supply's name. (A smaller
   * one, such as a regulator's switched output, does say it.)
   */
  public final Set<String> power = new LinkedHashSet<>();

  /** The grounds. */
  public final Set<String> ground = new LinkedHashSet<>();

  /** Nets that feed a part, however few pads they have: with a copper zone, a pin that takes or gives power, or a supply's name; not the grounds. */
  public final Set<String> supply = new LinkedHashSet<>();

  /** Rule areas that keep parts out, front and back. */
  public final List<List<Geometry>> closed = List.of(new ArrayList<>(), new ArrayList<>());

  /** Text and drawings on copper that are no part's, front and back. */
  public final List<List<Geometry>> copper = List.of(new ArrayList<>(), new ArrayList<>());

  /** mm: what the project beside the board asks between copper, its default net class or its minimum; 0: no project. */
  public double clearance;

  /** mm: what it asks between copper and the edge; 0: no project. */
  public double edgeClearance;

  /** The board has tracks or vias. */
  public boolean wired;

  static final int FEW = 5;

  private static final Pattern GROUND = Pattern.compile("(.*[/_])?[A-Z]*(GND|VSS)[A-Z0-9]*");

  private static final Pattern SUPPLY =
      Pattern.compile("(.*/)?([+-]\\d.*|\\d+V\\d*|VCC.*|VDD.*|VEE.*|VBUS.*|VBAT.*|VIN|VOUT|V\\d.*)");

  /** A voltage anywhere in a net's name: 2V5_3V3, ADC3V3. */
  private static final Pattern VOLTAGE = Pattern.compile("(.*\\D)?\\d+V\\d.*");

  private KicadParts() {}

  /** Reads {@code path}, a {@code .kicad_pcb}; {@link BadInput} where it has no closed outline. */
  public static KicadParts read(Path path) throws IOException {
    String name = path.getFileName().toString();
    KicadParts out = new KicadParts();
    List<Geometry> edge = new ArrayList<>();
    Map<String, Integer> count = new LinkedHashMap<>();
    Set<String> feeds = new LinkedHashSet<>();
    try {
      List<Object> root = Dsn.parseSexpr(Dsn.readText(path));
      if (root.isEmpty() || !"kicad_pcb".equals(root.get(0))) {
        throw new BadInput(name + " is not a KiCad board file");
      }
      Kicad.Place board = Kicad.place(0.0, 0.0, 0.0);
      for (List<Object> item : Kicad.children(root, null)) {
        String kind = Dsn.str(item.get(0));
        if (kind.equals("footprint") || kind.equals("module")) {
          Part part = part(item, edge);
          out.parts.add(part);
          for (PadAt p : part.at()) {
            count.merge(p.net(), 1, Integer::sum);
          }
          for (List<Object> pad : Kicad.children(item, "pad")) {
            List<Object> type = Kicad.child(pad, "pintype");
            if (type != null && Dsn.str(type.get(1)).startsWith("power_")) {
              feeds.add(net(pad));
            }
          }
        } else if (kind.equals("zone")) {
          out.zone(item, board, feeds);
        } else if (kind.equals("segment") || kind.equals("via") || kind.equals("arc")) {
          out.wired = true;
        } else if (kind.startsWith("gr_") && Kicad.layers(item).contains("Edge.Cuts")) {
          add(edge, line(item, board, kind));
        } else if (kind.startsWith("gr_")) {
          for (int side = 0; side < 2; side++) {
            out.copper.get(side).addAll(copper(item, board, 0.0, side));
          }
        }
      }
    } catch (BadInput e) {
      throw e;
    } catch (IllegalArgumentException | IndexOutOfBoundsException | ClassCastException | NullPointerException e) {
      throw new BadInput(name + " could not be read (" + Kicad.said(e) + ")");
    }
    count.remove("");
    for (Map.Entry<String, Integer> e : count.entrySet()) {
      String net = e.getKey().toUpperCase(Locale.ROOT);
      if (GROUND.matcher(net).matches()) {
        out.ground.add(e.getKey());
        out.power.add(e.getKey());
      } else if (feeds.contains(e.getKey()) || SUPPLY.matcher(net).matches()) {
        out.supply.add(e.getKey());
        if (e.getValue() >= FEW) {
          out.power.add(e.getKey());
        }
      } else if (VOLTAGE.matcher(net).matches()) {
        out.supply.add(e.getKey());
      }
    }
    Path project = path.resolveSibling(name.replaceFirst("\\.kicad_pcb$", "") + ".kicad_pro");
    if (Files.isRegularFile(project)) {
      try {
        Map<String, Double> rules = Kicad.projectRules(project.toString());
        out.clearance = Math.max(rules.get("min_clearance"), defaultClearance(project));
        out.edgeClearance = rules.get("edge_clearance");
      } catch (IOException | RuntimeException e) {
        throw new BadInput(project.getFileName() + " could not be read (" + Kicad.said(e) + ")");
      }
    }
    if (edge.isEmpty()) {
      throw new BadInput(
          name + " has no board outline: draw it on the layer Edge.Cuts. The parts are placed inside it, and those"
              + " that lie outside it are the ones to place");
    }
    out.outline = inside(edge);
    if (out.outline.isEmpty()) {
      throw new BadInput(
          name + ": the board outline (the layer Edge.Cuts) does not close; KiCad's design rules check shows where");
    }
    return out;
  }

  private static double defaultClearance(Path project) throws IOException {
    JsonElement settings = Kicad.readJson(project.toString()).getAsJsonObject().get("net_settings");
    JsonElement classes = settings != null && settings.isJsonObject() ? settings.getAsJsonObject().get("classes") : null;
    if (classes != null && classes.isJsonArray()) {
      for (JsonElement c : classes.getAsJsonArray()) {
        JsonElement asked = c.getAsJsonObject().get("clearance");
        if ("Default".equals(c.getAsJsonObject().get("name").getAsString()) && asked != null && !asked.isJsonNull()) {
          return asked.getAsDouble();
        }
      }
    }
    return 0.0;
  }

  /** A copper zone's net, or a rule area that keeps parts out. */
  private void zone(List<Object> item, Kicad.Place board, Set<String> feeds) {
    List<Object> keepout = Kicad.child(item, "keepout");
    if (keepout == null) {
      List<Object> attr = Kicad.child(item, "attr");
      List<Object> name = Kicad.child(item, "net_name");
      List<Object> net = name != null ? name : Kicad.child(item, "net");
      if ((attr == null || Kicad.child(attr, "teardrop") == null) && net != null && net.size() > 1) {
        feeds.add(Dsn.str(net.get(net.size() - 1)));
      }
      return;
    }
    List<Object> parts = Kicad.child(keepout, "footprints");
    if (parts == null || !"not_allowed".equals(parts.get(1))) {
      return;
    }
    List<String> on = Kicad.layers(item);
    for (List<Object> poly : Kicad.children(item, "polygon")) {
      Geometry g = line(poly, board, "gr_poly");
      for (int side = 0; g != null && side < 2; side++) {
        if (on.contains(side == 0 ? "F.Cu" : "B.Cu") || on.contains("*.Cu") || on.contains("F&B.Cu")) {
          closed.get(side).add(Geo.buffer(g, 0));
        }
      }
    }
  }

  /** A pad's net, {@code (net 5 "GND")} or {@code (net "GND")}; "" for none. */
  private static String net(List<Object> pad) {
    List<Object> net = Kicad.child(pad, "net");
    return net == null || net.size() < 2 ? "" : Dsn.str(net.get(net.size() - 1));
  }

  private static void add(List<Geometry> to, Geometry g) {
    if (g != null && !g.isEmpty()) {
      to.add(g);
    }
  }

  /** What a text or drawing puts on the copper of a side. */
  private static List<Geometry> copper(List<Object> item, Kicad.Place place, double angle, int side) {
    String kind = Dsn.str(item.get(0));
    Kicad.KicadBoard one = new Kicad.KicadBoard();
    if (kind.contains("text") || kind.equals("property")) {
      if (Kicad.child(item, "layer") != null) {
        Kicad.text(item, place, one, kind, angle, "");
      }
    } else {
      Kicad.drawing(item, place, one, kind, "", false);
    }
    return one.copper.stream()
        .filter(c -> List.of(side == 0 ? "F.Cu" : "B.Cu", "*.Cu", "F&B.Cu").contains(c.layer()))
        .map(Kicad.Copper::shape).toList();
  }

  private static Part part(List<Object> item, List<Geometry> edge) {
    List<Double> at = Kicad.numbers(Kicad.child(item, "at"), 3);
    double x = at.get(0);
    double y = at.get(1);
    double angle = at.size() > 2 ? at.get(2) : 0.0;
    Kicad.Place place = Kicad.place(x, y, angle);
    String ref = "";
    String value = "";
    // (KiCad 8 and later: properties; before: texts)
    for (List<Object> p : Kicad.children(item, "property")) {
      if (p.size() > 2 && "Reference".equals(p.get(1))) {
        ref = Dsn.str(p.get(2));
      } else if (p.size() > 2 && "Value".equals(p.get(1))) {
        value = Dsn.str(p.get(2));
      }
    }
    for (List<Object> t : Kicad.children(item, "fp_text")) {
      if (t.size() > 2 && "reference".equals(t.get(1))) {
        ref = Dsn.str(t.get(2));
      } else if (t.size() > 2 && "value".equals(t.get(1))) {
        value = Dsn.str(t.get(2));
      }
    }
    List<Geometry> yard = new ArrayList<>();
    List<Geometry> drawn = new ArrayList<>();
    List<PadAt> pads = new ArrayList<>();
    for (List<Object> x1 : Kicad.children(item, null)) {
      String kind = Dsn.str(x1.get(0));
      if (kind.equals("pad")) {
        Geometry box = pad(x1, place);
        drawn.add(box);
        double own = Kicad.localClearance(x1);
        boolean hole = x1.size() > 2 && Dsn.str(x1.get(2)).endsWith("thru_hole");
        List<String> on = Kicad.layers(x1);
        boolean both = hole || on.contains("*.Cu") || on.contains("F&B.Cu");
        pads.add(
            new PadAt(net(x1), box.getCentroid().getX(), box.getCentroid().getY(), box, both || on.contains("F.Cu"), both || on.contains("B.Cu"), own != 0.0 ? own : Kicad.localClearance(item), Dsn.str(x1.get(1))));
        continue;
      }
      if (kind.startsWith("fp_") || kind.equals("property")) {
        for (int side = 0; side < 2; side++) {
          for (Geometry g : copper(x1, place, angle, side)) {
            pads.add(new PadAt("", g.getCentroid().getX(), g.getCentroid().getY(), g, side == 0, side == 1, 0.0, ""));
          }
        }
      }
      if (!kind.startsWith("fp_") || kind.startsWith("fp_text")) {
        continue;
      }
      for (String layer : Kicad.layers(x1)) {
        switch (layer) {
          case "Edge.Cuts" -> add(edge, line(x1, place, kind));
          case "F.CrtYd", "B.CrtYd" -> add(yard, line(x1, place, kind));
          case "F.Fab", "B.Fab", "F.SilkS", "B.SilkS" -> add(drawn, line(x1, place, kind));
          default -> {}
        }
      }
    }
    Geometry body = yard.isEmpty() ? null : inside(yard);
    boolean closed = body != null && !body.isEmpty();
    if (!closed) {
      drawn.addAll(yard); // (a courtyard that does not close still says how far the part goes)
      body = drawn.isEmpty() ? null : Geo.F.createGeometryCollection(drawn.toArray(new Geometry[0])).convexHull();
    }
    List<Object> sheet = Kicad.child(item, "sheetname");
    return new Part(
        ref,
        value,
        Dsn.str(item.get(1)),
        sheet != null && sheet.size() > 1 ? Dsn.str(sheet.get(1)) : "",
        Kicad.layers(item).contains("B.Cu"),
        locked(item),
        x,
        -y,
        angle,
        Kicad.children(item, "pad").size(),
        body,
        closed,
        pads);
  }

  /** {@code (locked yes)}, or the bare word {@code locked} of KiCad 7 and before. */
  private static boolean locked(List<Object> item) {
    List<Object> said = Kicad.child(item, "locked");
    if (said != null) {
      return said.size() < 2 || "yes".equals(said.get(1));
    }
    return item.subList(2, item.size()).contains("locked");
  }

  /** The box round a pad's copper (a pad's angle in the file is the board's, not the part's). */
  private static Geometry pad(List<Object> item, Kicad.Place place) {
    List<Double> at = Kicad.numbers(Kicad.child(item, "at"), 3);
    List<Double> size = Kicad.numbers(Kicad.child(item, "size"), 2);
    List<Object> drill = Kicad.child(item, "drill");
    List<Double> off = drill != null ? Kicad.numbers(Kicad.child(drill, "offset"), 2) : List.of();
    double u = off.size() == 2 ? off.get(0) : 0.0;
    double v = off.size() == 2 ? off.get(1) : 0.0;
    double[] c = place.at(at.get(0), at.get(1));
    Kicad.Place own = Kicad.place(c[0], -c[1], at.size() > 2 ? at.get(2) : 0.0);
    double w = size.get(0) / 2.0;
    double h = size.get(1) / 2.0;
    return Geo.polygon(List.of(own.at(u - w, v - h), own.at(u + w, v - h), own.at(u + w, v + h), own.at(u - w, v + h)));
  }

  /** {@link Kicad#outline}, with the curves and the arcs in a polygon it leaves out. */
  private static Geometry line(List<Object> item, Kicad.Place place, String kind) {
    boolean poly = kind.endsWith("_poly");
    if (!poly && !kind.endsWith("_curve")) {
      return Kicad.outline(item, place, kind);
    }
    List<double[]> pts = new ArrayList<>();
    for (List<Object> p : Kicad.children(Kicad.child(item, "pts"), null)) {
      if ("xy".equals(p.get(0))) {
        pts.add(Kicad.pt(p, place));
      } else if ("arc".equals(p.get(0))) {
        pts.addAll(
            Kicad.arc(
                Kicad.pt(Kicad.child(p, "start"), place),
                Kicad.pt(Kicad.child(p, "mid"), place),
                Kicad.pt(Kicad.child(p, "end"), place)));
      }
    }
    if (poly) {
      return pts.size() >= 3 ? Geo.polygon(pts) : null;
    }
    return pts.size() == 4 ? Geo.line(bezier(pts)) : null;
  }

  private static List<double[]> bezier(List<double[]> p) {
    List<double[]> out = new ArrayList<>();
    for (int i = 0; i <= CURVE_STEPS; i++) {
      double t = (double) i / CURVE_STEPS;
      double s = 1.0 - t;
      double[] k = {s * s * s, 3 * s * s * t, 3 * s * t * t, t * t * t};
      double[] at = new double[2];
      for (int j = 0; j < 4; j++) {
        at[0] += k[j] * p.get(j)[0];
        at[1] += k[j] * p.get(j)[1];
      }
      out.add(at);
    }
    return out;
  }

  /**
   * What the lines and closed shapes enclose, a shape inside another a hole in it, one inside that
   * an island again; empty where nothing closes.
   */
  static Geometry inside(List<Geometry> drawn) {
    List<Geometry> rings = new ArrayList<>();
    List<Geometry> lines = new ArrayList<>();
    List<double[]> ends = new ArrayList<>();
    for (Geometry g : drawn) {
      if (g instanceof Polygon) {
        rings.add(Geo.buffer(g, 0));
      } else {
        double[][] c = Geo.coords((LineString) g);
        c[0] = joined(ends, c[0]);
        c[c.length - 1] = joined(ends, c[c.length - 1]);
        lines.add(Geo.line(c));
      }
    }
    if (!lines.isEmpty()) {
      Polygonizer poly = new Polygonizer();
      poly.add(Geo.union(lines));
      for (Object o : poly.getPolygons()) {
        rings.add(Geo.F.createPolygon(((Polygon) o).getExteriorRing().getCoordinates()).norm());
      }
    }
    // (the polygonizer gives them in no fixed order)
    Collections.sort(rings, Comparator.comparingDouble((Geometry g) -> -g.getArea()).thenComparing(g -> g));
    Geometry all = Geo.F.createPolygon();
    for (Geometry r : rings) {
      all = Geo.symDifference(all, r);
    }
    return all;
  }

  private static double[] joined(List<double[]> ends, double[] p) {
    for (double[] e : ends) {
      if (Geo.hypot(e[0] - p[0], e[1] - p[1]) <= JOIN) {
        return e;
      }
    }
    ends.add(p);
    return p;
  }
}
