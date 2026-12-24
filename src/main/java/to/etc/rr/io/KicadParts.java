package to.etc.rr.io;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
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
      boolean yard) {}

  /** The parts, in the file's order. */
  public final List<Part> parts = new ArrayList<>();

  /** The board less its cutouts; several polygons where it is drawn in pieces. */
  public Geometry outline;

  private KicadParts() {}

  /** Reads {@code path}, a {@code .kicad_pcb}; {@link BadInput} where it has no closed outline. */
  public static KicadParts read(Path path) throws IOException {
    String name = path.getFileName().toString();
    KicadParts out = new KicadParts();
    List<Geometry> edge = new ArrayList<>();
    try {
      List<Object> root = Dsn.parseSexpr(Dsn.readText(path));
      if (root.isEmpty() || !"kicad_pcb".equals(root.get(0))) {
        throw new BadInput(name + " is not a KiCad board file");
      }
      Kicad.Place board = Kicad.place(0.0, 0.0, 0.0);
      for (List<Object> item : Kicad.children(root, null)) {
        String kind = Dsn.str(item.get(0));
        if (kind.equals("footprint") || kind.equals("module")) {
          out.parts.add(part(item, edge));
        } else if (kind.startsWith("gr_") && Kicad.layers(item).contains("Edge.Cuts")) {
          add(edge, line(item, board, kind));
        }
      }
    } catch (BadInput e) {
      throw e;
    } catch (IllegalArgumentException | IndexOutOfBoundsException | ClassCastException | NullPointerException e) {
      throw new BadInput(name + " could not be read (" + Kicad.said(e) + ")");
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

  private static void add(List<Geometry> to, Geometry g) {
    if (g != null && !g.isEmpty()) {
      to.add(g);
    }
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
    for (List<Object> x1 : Kicad.children(item, null)) {
      String kind = Dsn.str(x1.get(0));
      if (kind.equals("pad")) {
        drawn.add(pad(x1, place));
        continue;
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
        closed);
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
