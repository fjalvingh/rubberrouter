package to.etc.rr.place;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.KicadParts;
import to.etc.rr.io.KicadParts.Part;

/** Where the placer puts parts, on small boards. */
class PlacerTest {
  @TempDir Path tmp;

  private static String edge(double w, double h) {
    return "(gr_rect (start 0 0) (end " + w + " " + h + ") (layer \"Edge.Cuts\"))\n";
  }

  /** A part of w x h with a pad left and right of its middle, 1 mm wide. */
  private static String part(String ref, double x, double y, double turned, double w, double h, String a, String b, String side) {
    String s = side + ".Cu";
    return "(footprint \"P\" (layer \"" + s + "\") (at " + x + " " + y + " " + turned + ")"
        + " (property \"Reference\" \"" + ref + "\")"
        + " (fp_rect (start " + -w / 2 + " " + -h / 2 + ") (end " + w / 2 + " " + h / 2 + ") (layer \"" + side + ".CrtYd\"))"
        + pad(1, -w / 2 + 0.6, turned, a, s) + pad(2, w / 2 - 0.6, turned, b, s) + ")\n";
  }

  private static String pad(int n, double u, double turned, String net, String layer) {
    return " (pad \"" + n + "\" smd rect (at " + u + " 0 " + turned + ") (size 1 1) (layers \"" + layer + "\")"
        + (net.isEmpty() ? "" : " (net \"" + net + "\")") + ")";
  }

  /** A chip of 10 x 10 on the front: 32 pads in two rows on the nets N0 to N15, and four pads of its supply. */
  private static String chip(String ref, double x, double y) {
    return chip(ref, x, y, 3.5);
  }

  /** The same with the row of its supply's pads at {@code supply} mm below its middle. */
  private static String chip(String ref, double x, double y, double supply) {
    StringBuilder s = new StringBuilder("(footprint \"Q\" (layer \"F.Cu\") (at " + x + " " + y + ") (property \"Reference\" \"" + ref + "\")"
        + " (fp_rect (start -5 -5) (end 5 5) (layer \"F.CrtYd\"))");
    for (int i = 0; i < 36; i++) {
      double u = i < 32 ? -3.75 + 0.5 * (i % 16) : -3.0 + 2.0 * (i - 32);
      double v = i < 16 ? -1.0 : i < 32 ? 1.0 : supply;
      s.append(" (pad \"" + (i + 1) + "\" smd rect (at " + u + " " + v + ") (size 0.25 0.25) (layers \"F.Cu\") (net \"" + (i < 32 ? "N" + i % 16 : "+3V3") + "\"))");
    }
    return s + ")\n";
  }

  private Placer.Result place(String... items) throws Exception {
    KicadParts b = read(items);
    return Placer.place(b, InitialSet.of(b, List.of()));
  }

  private KicadParts read(String... items) throws Exception {
    Path p = tmp.resolve("b.kicad_pcb");
    Files.writeString(p, "(kicad_pcb (version 20241229)\n" + String.join("", items) + ")\n");
    return KicadParts.read(p);
  }

  private static Geometry body(Placer.Placed p) {
    return moved(p, p.part().body());
  }

  /** Something of a part, where the part is placed. */
  private static Geometry moved(Placer.Placed p, Geometry g) {
    Part q = p.part();
    return Geo.translate(Geo.rotate(g, p.rotation() - q.rotation(), q.x(), q.y()), p.x() - q.x(), p.y() - q.y());
  }

  @Test
  void aPartGoesToTheOneItIsJoinedTo() throws Exception {
    Placer.Result r =
        place(
            edge(100, 60),
            part("J1", 90, 50, 0, 6, 4, "A", "B", "F"),
            part("J2", 10, 10, 0, 6, 4, "C", "D", "F"),
            part("R1", 200, 10, 0, 4, 2, "A", "B", "F"),
            part("R2", 210, 10, 0, 4, 2, "C", "D", "F"));
    assertEquals(2, r.placed().size());
    for (Placer.Placed p : r.placed()) {
      boolean first = p.part().reference().equals("R1");
      assertTrue(Geo.hypot(p.x() - (first ? 90 : 10), p.y() + (first ? 50 : 10)) < 8, p.part().reference() + " at " + p.x() + ", " + p.y());
    }
  }

  @Test
  void partsLieOnTheBoardFreeOfEachOther() throws Exception {
    List<String> items = new ArrayList<>(List.of(edge(40, 30), part("J1", 20, 15, 30, 10, 6, "N0", "N1", "F")));
    for (int i = 0; i < 14; i++) {
      // (some stand askew where they wait, some on the back)
      items.add(part("U" + i, 100 + 10 * i, 0, i % 3 == 0 ? 45 : 0, 5 + i % 3, 3, "N" + i, "N" + (i + 1), i % 5 == 0 ? "B" : "F"));
    }
    KicadParts b = read(items.toArray(new String[0]));
    Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
    assertEquals(14, r.placed().size());
    for (int i = 0; i < 14; i++) {
      Placer.Placed p = r.placed().get(i);
      Geometry g = body(p);
      assertTrue(b.outline.covers(g), p.part().reference());
      assertEquals(0.0, Math.abs(p.rotation() % 90.0), 1e-9);
      if (!p.part().back()) {
        assertFalse(g.intersects(b.parts.get(0).body()), p.part().reference() + " on J1");
      }
      for (Placer.Placed q : r.placed().subList(i + 1, 14)) {
        assertFalse(p.part().back() == q.part().back() && g.intersects(body(q)), p.part().reference() + " on " + q.part().reference());
      }
    }
    // the same again
    assertEquals(r.placed(), Placer.place(b, InitialSet.of(b, List.of())).placed());
  }

  @Test
  void aPartWithoutRoomPushesOthersAside() throws Exception {
    // (one after the other, each at its nearest place, they do not all fit)
    KicadParts b =
        read(
            edge(30, 24.6),
            part("J1", 15, 12, 0, 3, 2, "N0", "N1", "F"),
            part("U0", 100, 0, 0, 15, 6, "N1", "N2", "F"),
            part("U1", 140, 0, 0, 18, 6, "N1", "N2", "F"),
            part("U2", 180, 0, 0, 24, 10, "N1", "N1", "F"));
    Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
    assertEquals(List.of(), r.noRoom());
    for (Placer.Placed p : r.placed()) {
      assertTrue(b.outline.buffer(1e-6).covers(body(p)), p.part().reference());
      for (Placer.Placed q : r.placed()) {
        assertTrue(p == q || body(p).intersection(body(q)).getArea() < 1e-6, p.part().reference() + " on " + q.part().reference());
      }
    }
  }

  @Test
  void aPartFitsByItsOwnShapeNotByItsBox() throws Exception {
    // U1 is an L that fits round J1 in the corner, and nowhere else
    String s = "F.CrtYd";
    double[][] at = {{0, 0}, {19, 0}, {19, 9}, {9, 9}, {9, 19}, {0, 19}};
    StringBuilder l = new StringBuilder();
    for (int i = 0; i < 6; i++) {
      double[] e = at[(i + 1) % 6];
      l.append(" (fp_line (start " + at[i][0] + " " + at[i][1] + ") (end " + e[0] + " " + e[1] + ") (layer \"" + s + "\"))");
    }
    String u =
        "(footprint \"L\" (layer \"F.Cu\") (at 100 0 0) (property \"Reference\" \"U1\")" + l
            + pad(1, 2, 0, "A", "F.Cu") + pad(2, 5, 0, "B", "F.Cu") + ")\n";
    KicadParts b = read(edge(20, 20), part("J1", 15, 15, 0, 9, 9, "A", "B", "F"), u);
    Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
    assertEquals(1, r.placed().size());
    Geometry g = body(r.placed().get(0));
    assertTrue(b.outline.buffer(0.02).covers(g));
    assertEquals(0.0, g.intersection(b.parts.get(0).body()).getArea(), 0.05);
  }

  /** The box round a placed part's pads. */
  private static List<Geometry> pads(Placer.Placed p) {
    Part q = p.part();
    return q.at().stream()
        .map(a -> Geo.translate(Geo.rotate(a.box(), p.rotation() - q.rotation(), q.x(), q.y()), p.x() - q.x(), p.y() - q.y()))
        .toList();
  }

  @Test
  void padsKeepClearOfCopperTextAndOfWhatAsksMore() throws Exception {
    // text over the middle, and a fiducial that asks 2 mm, beside the part R1 is drawn to
    String fiducial =
        "(footprint \"F\" (layer \"F.Cu\") (at 14 6 0) (property \"Reference\" \"FID1\")"
            + " (pad \"\" smd circle (at 0 0) (size 1 1) (layers \"F.Cu\") (clearance 2)))\n";
    KicadParts b =
        read(
            edge(24, 12),
            part("J1", 5, 6, 0, 6, 4, "A", "B", "F"),
            "(gr_text \"RUBBER\" (at 5 10.5 0) (layer \"F.Cu\") (effects (font (size 1 1) (thickness 0.15))))\n",
            fiducial,
            part("R1", 200, 10, 0, 4, 2, "A", "B", "F"));
    assertEquals(1, b.copper.get(0).size());
    assertEquals(0, b.copper.get(1).size());
    Placer.Placed p = Placer.place(b, InitialSet.of(b, List.of())).placed().get(0);
    for (Geometry pad : pads(p)) {
      assertTrue(pad.distance(b.copper.get(0).get(0)) >= 0.25 - 1e-6);
      assertTrue(pad.distance(b.parts.get(1).at().get(0).box()) >= 2 - 1e-6);
    }
  }

  @Test
  void padsKeepTheProjectsClearance() throws Exception {
    // (courtyards no larger than the pads: only the clearance keeps them apart)
    Files.writeString(
        tmp.resolve("b.kicad_pro"),
        "{\"board\": {\"design_settings\": {\"rules\": {\"min_copper_edge_clearance\": 0.9}}},"
            + " \"net_settings\": {\"classes\": [{\"name\": \"Default\", \"clearance\": 0.8}]}}");
    List<String> items = new ArrayList<>(List.of(edge(13, 9)));
    for (int i = 0; i < 6; i++) {
      items.add(part("R" + i, 100 + 10 * i, 0, 0, 3.2, 1, "N" + i, "N" + (i + 1) % 6, "F"));
    }
    KicadParts b = read(items.toArray(new String[0]));
    assertEquals(0.8, b.clearance);
    Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
    assertEquals(6, r.placed().size());
    for (Placer.Placed p : r.placed()) {
      for (Geometry pad : pads(p)) {
        assertTrue(b.outline.buffer(-0.9 + 0.01).covers(pad), p.part().reference() + " at the edge");
        for (Placer.Placed q : r.placed()) {
          for (Geometry other : p == q ? List.<Geometry>of() : pads(q)) {
            assertTrue(pad.distance(other) >= 0.8 - 0.01, p.part().reference() + ", " + q.part().reference() + ": " + pad.distance(other));
          }
        }
      }
    }
  }

  /** A part of 6 x 6 that stays, with these nets on pads down its right side, 1.2 mm apart. */
  private static String side(String ref, double x, double y, double turned, String... nets) {
    StringBuilder s =
        new StringBuilder(
            "(footprint \"S\" (layer \"F.Cu\") (at " + x + " " + y + " " + turned + ") (property \"Reference\" \"" + ref + "\")"
                + " (fp_rect (start -3 -3) (end 3 3) (layer \"F.CrtYd\"))");
    for (int i = 0; i < nets.length; i++) {
      s.append(" (pad \"" + (i + 1) + "\" smd rect (at 2.4 " + 1.2 * (i - (nets.length - 1) / 2.0) + " " + turned + ") (size 0.8 0.8) (layers \"F.Cu\") (net \"" + nets[i] + "\"))");
    }
    return s + ")\n";
  }

  /** The middle of a placed part's pad on a net. */
  private static double[] on(Placer.Placed p, String net) {
    for (int i = 0; i < p.part().at().size(); i++) {
      if (p.part().at().get(i).net().equals(net)) {
        var c = pads(p).get(i).getCentroid();
        return new double[] {c.getX(), c.getY()};
      }
    }
    throw new IllegalArgumentException(net);
  }

  @Test
  void theTwoPartsOfAPairLieSideBySide() throws Exception {
    // (R2 has its pads the other way round, and waits turned; the pair comes to J2 with P and N as J1 has them)
    KicadParts b =
        read(
            edge(60, 40),
            side("J1", 8, 20, 0, "D_P", "D_N"),
            side("J2", 52, 20, 180, "E_N", "E_P"),
            part("R1", 200, 10, 0, 4, 2, "D_P", "E_P", "F"),
            part("R2", 230, 30, 90, 4, 2, "E_N", "D_N", "F"));
    Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
    assertEquals(List.of("R1", "R2"), r.placed().stream().map(p -> p.part().reference()).sorted().toList());
    Placer.Placed one = r.placed().stream().filter(p -> p.part().reference().equals("R1")).findFirst().orElseThrow();
    Placer.Placed two = r.placed().stream().filter(p -> p.part().reference().equals("R2")).findFirst().orElseThrow();
    assertTrue(body(one).intersection(body(two)).getArea() < 1e-6);
    for (String s : List.of("D", "E")) {
      double[] p = on(one, s + "_P");
      double[] n = on(two, s + "_N");
      assertEquals(2.1, Geo.hypot(p[0] - n[0], p[1] - n[1]), 0.01, s);
      // J1 has P above N, and so has J2, turned half round: so do the two between them, and across the way
      assertEquals(p[0], n[0], 1e-6, s);
      assertEquals(b.parts.get(0).at().get(0).y() < b.parts.get(0).at().get(1).y(), p[1] < n[1], s);
    }
  }

  /** The nets that only KiCad takes for a pair are one when they are named, and told of when not. */
  @Test
  void pairsByKicadsNamesAreTakenWhenNamed() throws Exception {
    KicadParts b =
        read(
            edge(60, 40),
            side("J1", 8, 20, 0, "DP0", "S", "DN0"),
            side("J2", 52, 20, 180, "EN0", "T", "EP0"),
            part("R1", 200, 10, 0, 4, 2, "DP0", "EP0", "F"),
            part("R2", 230, 30, 90, 4, 2, "EN0", "DN0", "F"));
    InitialSet set = InitialSet.of(b, List.of());
    double gap = Math.max(Placer.GAP, b.clearance);
    Pairs none = Pairs.of(b, "");
    assertEquals(0, Twins.of(b, set.toPlace(), gap, none).size());
    assertEquals(
        List.of("2 pairs of nets are differential pairs to KiCad by the names alone, and not placed as such: DP0 and DN0, EP0 and EN0"
                + " (--pair-names names those that are)"),
        none.told(false));
    Pairs some = Pairs.of(b, "dn?, CLK*");
    assertEquals(1, Twins.of(b, set.toPlace(), gap, some).size());
    assertEquals(
        List.of(
            "pairs, named: 1 (DP0 and DN0)",
            "note: no two signal nets that KiCad pairs by name, and the router does not already, are named CLK*",
            "1 pair of nets is a differential pair to KiCad by the names alone, and not placed as one: EP0 and EN0 (--pair-names names those that are)"),
        some.told(false));
    Placer.Result r = Placer.place(b, set, Pairs.of(b, "DP0,E*"));
    double[] p = null;
    double[] n = null;
    for (Placer.Placed q : r.placed()) {
      if (q.part().reference().equals("R1")) {
        p = on(q, "DP0");
      } else {
        n = on(q, "DN0");
      }
    }
    assertEquals(2.1, Geo.hypot(p[0] - n[0], p[1] - n[1]), 0.01);
  }

  @Test
  void noPartLiesInTheWayOutOfAPair() throws Exception {
    // R1 is drawn to the pad between P and N of J1
    KicadParts b =
        read(
            edge(60, 40),
            side("J1", 8, 20, 0, "D_P", "S", "D_N"),
            side("J2", 40, 20, 180, "D_N", "D_P"),
            part("R1", 200, 10, 0, 4, 2, "S", "T", "F"));
    Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
    Placer.Placed p = r.placed().get(0);
    assertTrue(body(p).intersection(Geo.box(11.0, -21.2, 13.5, -18.8)).getArea() < 0.05, p.x() + ", " + p.y());
    assertTrue(Geo.hypot(p.x() - 11, p.y() + 20) < 8, p.x() + ", " + p.y());
  }

  @Test
  void theLengthToldIsThatOfTheNewPlaces() throws Exception {
    Placer.Result r =
        place(edge(50, 50), part("J1", 10, 10, 0, 6, 4, "A", "GND", "F"), part("R1", 200, 10, 45, 4, 2, "A", "GND", "F"));
    Placer.Placed p = r.placed().get(0);
    double a = Math.toRadians(p.rotation());
    double x = p.x() - 1.4 * Math.cos(a);
    double y = p.y() - 1.4 * Math.sin(a);
    // (J1's pad 1 is at 7.6, -10; the ground does not count)
    assertEquals(Math.abs(x - 7.6) + Math.abs(y + 10), r.length(), 1e-6);
  }

  @Test
  void aSignalPartKeepsOutFromUnderAChip() throws Exception {
    // R1 and C1 are on the back; R1 is drawn to pads in the middle of U1, C1 goes to a pin of U1's supply
    for (boolean stays : new boolean[] {true, false}) {
      KicadParts b =
          read(
              edge(40, 40),
              chip("U1", stays ? 20 : 300, 20),
              part("J1", 20, 36, 0, 6, 3, "N0", "N1", "F"),
              part("R1", 210, 10, 0, 2, 1, "N5", "N6", "B"),
              part("C1", 220, 10, 0, 2, 1, "+3V3", "GND", "B"));
      Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
      assertEquals(stays ? 2 : 3, r.placed().size(), "stays " + stays);
      Geometry chip = null;
      Geometry signal = null;
      Geometry capacitor = null;
      for (Part p : b.parts) {
        chip = p.reference().equals("U1") ? p.body() : chip;
      }
      for (Placer.Placed p : r.placed()) {
        switch (p.part().reference()) {
          case "U1" -> chip = body(p);
          case "R1" -> signal = body(p);
          default -> capacitor = body(p);
        }
      }
      assertFalse(signal.intersects(chip), "stays " + stays + ": R1 at " + signal.getCentroid() + ", U1 at " + chip.getCentroid());
      assertTrue(signal.distance(chip) < 8, "stays " + stays + ": R1 at " + signal.getCentroid());
      assertTrue(capacitor.intersects(chip), "stays " + stays + ": C1 at " + capacitor.getCentroid() + ", U1 at " + chip.getCentroid());
    }
  }

  @Test
  void aCapacitorKeepsOffTheViasOfAChip() throws Exception {
    // U1's supply pins are between its two rows of signal pins, 1 mm from each: C1, on the back, is drawn to one of
    // them, and lies under U1 with its pads clear of where the vias of the signal pins come (0.725 mm, to a cell)
    for (boolean stays : new boolean[] {true, false}) {
      KicadParts b =
          read(
              edge(40, 40),
              chip("U1", stays ? 20 : 300, 20, 0.0),
              part("J1", 20, 36, 0, 6, 3, "N0", "N1", "F"),
              part("C1", 220, 10, 0, 2, 1, "+3V3", "GND", "B"));
      Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
      assertEquals(stays ? 1 : 2, r.placed().size(), "stays " + stays);
      Part u = b.parts.get(0);
      Placer.Placed chip = r.placed().stream().filter(p -> p.part() == u).findFirst().orElse(new Placer.Placed(u, u.x(), u.y(), u.rotation()));
      Placer.Placed c = r.placed().stream().filter(p -> p.part().reference().equals("C1")).findFirst().orElseThrow();
      assertTrue(body(c).intersects(body(chip)), "stays " + stays + ": C1 at " + body(c).getCentroid());
      double least = Double.POSITIVE_INFINITY;
      for (KicadParts.PadAt q : u.at()) {
        if (q.net().startsWith("N")) {
          Geometry at = moved(chip, Geo.point(q.x(), q.y()));
          for (KicadParts.PadAt own : c.part().at()) {
            least = Math.min(least, moved(c, own.box()).distance(at));
          }
        }
      }
      assertTrue(least > 0.54, "stays " + stays + ": a pad of C1 " + least + " mm from the middle of a signal pad");
    }
  }

  @Test
  void aChipKeepsRoomOnAFullBoard() throws Exception {
    // the ten parts on the back leave no room for traces to share out (by its pins U1 would get a quarter of a mm):
    // it keeps 3 mm from R0, which is drawn to it, to a cell of the map
    List<String> items = new ArrayList<>(List.of(edge(32, 16), chip("U1", 8, 8), part("R0", 200, 10, 0, 6, 4, "N0", "N8", "F")));
    for (int i = 0; i < 10; i++) {
      items.add(part("R" + (i + 1), 200 + 10 * i, 30, 0, 6, 4, "M" + i, "M" + (i + 1) % 10, "B"));
    }
    KicadParts b = read(items.toArray(String[]::new));
    Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
    Placer.Placed p = r.placed().stream().filter(q -> q.part().reference().equals("R0")).findFirst().orElseThrow();
    double d = body(p).distance(b.parts.get(0).body());
    assertTrue(d > 2.5 && d < 5, "R0 at " + d + " mm");
  }

  /**
   * A chip with two rows of pins, 10.4 mm wide over its courtyard, pin 1 top left at 0 degrees and the pins numbered against the clock;
   * on the back as KiCad writes it, mirrored. {@code nets}: of its pins in turn.
   */
  private static String rows(String ref, double x, double y, double turned, String side, String... nets) {
    int n = nets.length / 2;
    double tall = 1.27 * n + 1;
    StringBuilder s =
        new StringBuilder("(footprint \"Package_SO:SOIC-" + 2 * n + "\" (layer \"" + side + ".Cu\") (at " + x + " " + y + " " + turned + ") (property \"Reference\" \"" + ref + "\")"
            + " (fp_rect (start -5.2 " + -tall / 2 + ") (end 5.2 " + tall / 2 + ") (layer \"" + side + ".CrtYd\"))");
    for (int i = 0; i < 2 * n; i++) {
      double v = 1.27 * ((i < n ? i : 2 * n - 1 - i) - (n - 1) / 2.0);
      s.append(" (pad \"" + (i + 1) + "\" smd rect (at " + (i < n ? -4.2 : 4.2) + " " + (side.equals("B") ? -v : v) + " " + turned + ") (size 1.5 0.6) (layers \"" + side + ".Cu\") (net \"" + nets[i] + "\"))");
    }
    return s + ")\n";
  }

  /** The corner a placed chip's pin 1 is in, as one sees it who looks at the chip. */
  private static String corner(Placer.Placed p) {
    var one = pads(p).get(0).getCentroid();
    var mid = body(p).getCentroid();
    boolean left = one.getX() < mid.getX() != p.part().back();
    return (one.getY() > mid.getY() ? "top " : "bottom ") + (left ? "left" : "right");
  }

  @Test
  void theChipsLieWithPinOneInTheSameCorner() throws Exception {
    // seven chips in a chain, waiting at any angle, two of them on the back
    List<String> items = new ArrayList<>(List.of(edge(80, 60), part("J1", 5, 30, 90, 6, 4, "N0", "N1", "F")));
    double[] turned = {0, 90, 180, 270, 45, 90, 0};
    for (int i = 0; i < 7; i++) {
      String[] nets = new String[8];
      for (int k = 0; k < 8; k++) {
        nets[k] = "N" + (4 * i + k * (i + 2) % 9);
      }
      items.add(rows("U" + (i + 1), 200 + 20 * i, 10, turned[i], i % 4 == 1 ? "B" : "F", nets));
    }
    Placer.Result r = place(items.toArray(String[]::new));
    assertEquals(7, r.placed().size());
    for (Placer.Placed p : r.placed()) {
      assertEquals(r.chips().corner(), corner(p), p.part().reference());
    }
    assertEquals(7, r.chips().so());
    assertEquals(List.of(), r.chips().placed());
  }

  @Test
  void theChipsThatStayGiveTheDirection() throws Exception {
    for (double turned : new double[] {0, 90, 180, 270}) {
      Placer.Result r =
          place(
              edge(80, 60),
              rows("U1", 12, 12, turned, "F", "A", "B", "C", "D", "E", "F", "G", "H"),
              rows("U2", 12, 45, turned, "F", "A", "B", "C", "D", "I", "K", "L", "M"),
              rows("U3", 70, 12, turned, "F", "P", "Q", "R", "S", "I", "K", "L", "M"),
              rows("U4", 200, 0, 90, "F", "A", "B", "C", "D", "P", "Q", "R", "S"),
              rows("U5", 230, 0, 180, "B", "P", "G", "R", "E", "H", "Q", "F", "S"));
      assertEquals(2, r.placed().size());
      String to = List.of("top left", "bottom left", "bottom right", "top right").get((int) turned / 90);
      for (Placer.Placed p : r.placed()) {
        assertEquals(to, corner(p), p.part().reference() + " beside chips at " + turned);
      }
      assertEquals(new Placer.Chips(to, 5, List.of(), List.of()), r.chips());
    }
  }

  @Test
  void aChipWithAllItsNetsOnTheWrongSidesMayLieOtherwise() throws Exception {
    // U9 stands between two connectors: with pin 1 top left, as the three chips that stay, each of its 20 nets would go round it
    String[] left = new String[10];
    String[] right = new String[10];
    String[] nets = new String[20];
    for (int i = 0; i < 10; i++) {
      nets[i] = right[9 - i] = "R" + i;
      nets[10 + i] = left[i] = "L" + i;
    }
    List<String> items = new ArrayList<>(List.of(edge(70, 60), side("J1", 5, 45, 0, left), side("J2", 65, 45, 180, right)));
    for (int i = 0; i < 3; i++) {
      items.add(rows("U" + i, 12 + 22 * i, 8, 0, "F", "A", "B", "C", "D", "E", "F", "G", "H"));
    }
    items.add(rows("U9", 200, 0, 0, "F", nets));
    Placer.Result r = place(items.toArray(String[]::new));
    assertEquals("bottom right", corner(r.placed().get(0)));
    assertEquals("top left", r.chips().corner());
    assertEquals(3, r.chips().so());
    assertEquals(List.of("U9"), r.chips().placed().stream().map(Part::reference).toList());
  }

  @Test
  void whichPartsAreLaidInOneDirection() throws Exception {
    KicadParts b =
        read(
            edge(80, 60),
            rows("U1", 10, 10, 90, "F", "A", "B", "C", "D", "E", "F", "G", "H"),
            rows("X7", 10, 30, 0, "F", "A", "B", "C", "D", "E", "F", "G", "H"),
            rows("J1", 30, 10, 0, "F", "A", "B", "C", "D", "E", "F", "G", "H").replace("Package_SO:SOIC-8", "Connector:Pins_2x04"),
            part("U2", 40, 30, 0, 6, 4, "A", "B", "F"),
            // (its pins in one row, pin 1 in no corner)
            side("U3", 60, 30, 90, "A", "B", "C"),
            side("Q1", 60, 45, 0, "A", "B", "C"));
    assertEquals(List.of("U1", "X7", "U3"), b.parts.stream().filter(PinOne::is).map(Part::reference).toList());
    // (at 90 degrees pin 1 is bottom left: three quarters bring it top left)
    assertEquals(List.of(3, 0, 3), b.parts.stream().filter(PinOne::is).map(p -> PinOne.first(p, 0.0)).toList());
  }

  @Test
  void aBoardTooFullForRoomIsTold() throws Exception {
    // two parts of 6 x 4 with their least room on 30 x 30, and then on 9 x 11 beside a connector
    Placer.Result wide = place(edge(30, 30), part("J1", 4, 15, 90, 6, 4, "A", "B", "F"), part("R1", 200, 10, 0, 6, 4, "A", "C", "F"), part("R2", 210, 10, 0, 6, 4, "B", "C", "F"));
    assertEquals(2, wide.placed().size());
    assertFalse(wide.crowded(), "full " + wide.full());
    assertTrue(wide.full() > 0.05 && wide.full() < 0.2, "full " + wide.full());
    Placer.Result tight = place(edge(9, 11), part("J1", 2, 5.5, 90, 6, 3, "A", "B", "F"), part("R1", 200, 10, 0, 6, 4, "A", "C", "F"), part("R2", 210, 10, 0, 6, 4, "B", "C", "F"));
    assertTrue(tight.crowded() && tight.full() < 1.0, "full " + tight.full());
    // (told by whole per cents: "70 %" is never said to be more than the 70 % aimed at)
    assertFalse(new Placer.Result(List.of(), List.of(), List.of(), 0, 0.704, null, List.of(), List.of()).crowded());
    assertTrue(new Placer.Result(List.of(), List.of(), List.of(), 0, 0.706, null, List.of(), List.of()).crowded());
    assertTrue(PlaceCli.crowded(0.934).startsWith("note: the board is full: with little room for their traces the parts need 93 % of the free area, and the placing aims at 70 %."));
  }

  @Test
  void whatCannotBePlacedIsTold() throws Exception {
    Placer.Result r =
        place(
            edge(20, 20),
            part("J1", 10, 10, 0, 6, 4, "A", "GND", "F"),
            part("U1", 200, 10, 0, 30, 4, "A", "GND", "F"),
            part("U2", 250, 10, 0, 4, 2, "", "", "F"),
            part("C1", 260, 10, 0, 4, 2, "GND", "GND", "F"));
    assertEquals(List.of("U1"), r.noRoom().stream().map(Part::reference).toList());
    // (U2 has no net; no part with a supply to feed is on the board for C1)
    assertEquals(List.of("U2", "C1"), r.noNets().stream().map(Part::reference).toList());
    assertTrue(r.placed().isEmpty());
  }

  @Test
  void aCapacitorOfASupplyGoesBesideAChipOnIt() throws Exception {
    String chip = part("U1", 30, 30, 0, 6, 4, "A", "GND", "F");
    chip = chip.substring(0, chip.lastIndexOf(')')) + pad(3, 0, 0, "+3V3", "F.Cu") + ")\n";
    // (five pads and more of a supply's name make a supply)
    String[] more = new String[4];
    for (int i = 0; i < 4; i++) {
      more[i] = part("C" + (i + 2), 5 + 6 * i, 5, 0, 4, 2, "+3V3", "GND", "F");
    }
    Placer.Result r = place(edge(60, 60), chip, String.join("", more), part("C1", 200, 10, 0, 4, 2, "+3V3", "GND", "F"));
    Placer.Placed p = r.placed().get(0);
    assertTrue(Geo.hypot(p.x() - 30, p.y() + 30) < 6, p.x() + ", " + p.y());
  }

  /** A capacitor of 2 x 1 between the supply and the ground of {@link #chip}. */
  private static String capacitor(String ref, String value, double x, double y, String side) {
    String s = part(ref, x, y, 0, 4, 1.4, "+3V3", "GND", side);
    return s.replace(" (property \"Reference\"", " (property \"Value\" \"" + value + "\") (property \"Reference\"");
  }

  /** mm between the pad of a capacitor on the supply and the nearest pin of a chip on it. */
  private static double toPin(Geometry pad, Part chip, Placer.Placed at) {
    return chip.at().stream().filter(a -> a.net().equals("+3V3"))
        .mapToDouble(a -> (at == null ? a.box() : moved(at, a.box())).distance(pad)).min().orElseThrow();
  }

  @Test
  void aSmallCapacitorGoesBesideEachChip() throws Exception {
    String caps = capacitor("C1", "10uF", 200, 10, "F") + capacitor("C2", "1uF", 200, 20, "F") + capacitor("C3", "100nF", 200, 30, "F")
        + capacitor("C4", "0.1u", 200, 40, "F");
    KicadParts b = read(edge(60, 60), chip("U1", 200, 50), chip("U2", 200, 70), caps);
    Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
    assertEquals(6, r.placed().size());
    assertEquals(List.of("C2", "C3", "C4"), r.beside().stream().map(Part::reference).sorted().toList());
    assertTrue(r.further().isEmpty());
    List<Placer.Placed> chips = r.placed().stream().filter(p -> p.part().reference().startsWith("U")).toList();
    for (Placer.Placed u : chips) {
      long near = r.placed().stream().filter(p -> List.of("C3", "C4").contains(p.part().reference()))
          .filter(p -> toPin(moved(p, p.part().at().get(0).box()), u.part(), u) < 3.0).count();
      assertEquals(1, near, "of 100 nF beside " + u);
    }
    for (Placer.Placed p : r.placed()) {
      for (Placer.Placed q : r.placed()) {
        assertTrue(p == q || !body(p).buffer(-0.01).intersects(body(q)), p + " on " + q);
      }
    }
  }

  @Test
  void aSmallCapacitorGoesBesideAChipThatStaysAndUnderOneFromTheOtherSide() throws Exception {
    for (String side : List.of("F", "B")) {
      KicadParts b = read(edge(60, 60), chip("U1", 30, 30), chip("U2", 200, 70), capacitor("C1", "100n", 200, 10, side), capacitor("C2", "100n", 200, 20, side));
      Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
      assertEquals(3, r.placed().size());
      Placer.Placed u = r.placed().stream().filter(p -> p.part().reference().equals("U2")).findFirst().orElseThrow();
      Part stays = b.parts.get(0);
      List<Geometry> pads = r.placed().stream().filter(p -> p != u).map(p -> moved(p, p.part().at().get(0).box())).toList();
      assertEquals(1, pads.stream().filter(p -> toPin(p, stays, null) < 3.0).count(), side + ": beside the one that stays");
      assertEquals(1, pads.stream().filter(p -> toPin(p, u.part(), u) < 3.0).count(), side + ": beside the one that is placed");
    }
  }

  @Test
  void aBoardTooFullForAChipWithItsCapacitorsIsPlacedAllTheSame() throws Exception {
    // (no room for 10 x 10 and a capacitor in one box, but for each by itself)
    String l = "(gr_poly (pts (xy 0 0) (xy 11.4 0) (xy 11.4 9) (xy 18 9) (xy 18 12) (xy 0 12)) (layer \"Edge.Cuts\"))";
    KicadParts b = read(l, chip("U1", 200, 50), capacitor("C1", "100nF", 200, 10, "F"), part("R1", 200, 30, 0, 3, 1.4, "N0", "N1", "B"));
    Placer.Result r = Placer.place(b, InitialSet.of(b, List.of()));
    assertTrue(r.noRoom().isEmpty(), r.noRoom().toString());
    assertEquals(3, r.placed().size());
  }

  @Test
  void aFiducialKeepsTheClearanceItAsksFor() throws Exception {
    // (wherever it lies between the cells of the map; R1 is drawn to J1, right under it, and its courtyard is smaller than its pads)
    for (int i = 0; i < 25; i++) {
      double x = 20.0 + 0.05 * (i % 5);
      double y = 20.0 + 0.05 * (i / 5);
      String fiducial = "(footprint \"FID\" (layer \"F.Cu\") (at " + x + " " + y + ") (property \"Reference\" \"FID1\")"
          + " (pad \"1\" smd circle (at 0 0) (size 1 1) (layers \"F.Cu\") (clearance 1.016)))\n";
      Placer.Result r = place(edge(40, 40), fiducial, part("J1", x, y, 0, 4, 0.6, "A", "B", "B"), part("R1", 200, 10, 0, 4, 0.6, "A", "B", "F"));
      Placer.Placed p = r.placed().get(0);
      Geometry dot = Geo.point(x, -y).buffer(0.5);
      // (of the box round both pads, as there is room enough: the dot is before the gap between them)
      double near = Geo.union(p.part().at().stream().map(q -> moved(p, q.box())).toList()).getEnvelope().distance(dot);
      assertTrue(near >= 1.015, "fiducial at " + x + ", " + y + ": " + near);
    }
  }

  @Test
  void aCapacitorsValueIsRead() {
    Object[][] all = {{"100nF", 1e-7}, {"0.1uF", 1e-7}, {"0,1u", 1e-7}, {"4n7", 4.7e-9}, {"C_100n_0402", 1e-7}, {"1u", 1e-6}, {"10uF/16V", 1e-5}, {"22p", 2.2e-11}, {"100 nF X7R", 1e-7}};
    for (Object[] v : all) {
      assertEquals((double) v[1], Decoupling.farad((String) v[0]), 1e-3 * (double) v[1], (String) v[0]);
    }
    assertTrue(Double.isNaN(Decoupling.farad("DNP")));
    assertTrue(Double.isNaN(Decoupling.farad("")));
  }

  @Test
  void theSessionNamesOnlyThePlacedParts() throws Exception {
    Placer.Result r =
        place(edge(50, 50), part("J1", 10, 10, 0, 6, 4, "A", "B", "F"), part("R1", 200, 10, 0, 4, 2, "A", "B", "B"));
    Path to = tmp.resolve("p.ses");
    PlacementSes.write(to, "b", r.placed());
    String ses = Files.readString(to);
    assertTrue(ses.contains("(place \"R1\" "), ses);
    assertTrue(ses.contains(" back "), ses);
    assertFalse(ses.contains("J1"), ses);
  }
}
