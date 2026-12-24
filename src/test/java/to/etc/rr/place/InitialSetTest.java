package to.etc.rr.place;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.etc.rr.board.BadInput;
import to.etc.rr.io.KicadParts;
import to.etc.rr.io.KicadParts.Part;

/** Which parts stay and which are to be placed, and the board outline they are told by. */
class InitialSetTest {
  /** 40 x 30 mm at (100, 100), its last corner 5 um short, with a 10 x 10 cutout. */
  private static final String EDGE =
      """
      (gr_line (start 100 100) (end 140 100) (layer "Edge.Cuts"))
      (gr_line (start 140 100) (end 140 130) (layer "Edge.Cuts"))
      (gr_line (start 140 130) (end 100 130) (layer "Edge.Cuts"))
      (gr_line (start 100 130) (end 100 100.005) (layer "Edge.Cuts"))
      (gr_rect (start 125 115) (end 135 125) (layer "Edge.Cuts"))
      """;

  @TempDir Path tmp;

  /** A part with a pad at each side of its middle, 4 x 2 mm with its courtyard. */
  private static String part(String ref, double x, double y, String more) {
    return "(footprint \"R\" (layer \"F.Cu\") (at " + x + " " + y + ") (property \"Reference\" \"" + ref + "\")"
        + " (fp_rect (start -2 -1) (end 2 1) (layer \"F.CrtYd\"))"
        + " (pad \"1\" smd rect (at -1 0) (size 1 1) (layers \"F.Cu\"))"
        + " (pad \"2\" smd rect (at 1 0) (size 1 1) (layers \"F.Cu\")) " + more + ")\n";
  }

  private Path file(String... items) throws Exception {
    Path p = tmp.resolve("b.kicad_pcb");
    Files.writeString(p, "(kicad_pcb (version 20241229)\n" + String.join("", items) + ")\n");
    return p;
  }

  private InitialSet set(List<String> move, String... items) throws Exception {
    return InitialSet.of(KicadParts.read(file(items)), move);
  }

  private static List<String> refs(List<Part> parts) {
    return parts.stream().map(Part::reference).toList();
  }

  @Test
  void aPartOutsideTheBoardIsPlacedAndTheOthersStay() throws Exception {
    InitialSet s =
        set(
            List.of(),
            EDGE,
            part("R1", 110, 110, ""),
            part("J1", 100, 120, ""), // (half over the edge)
            part("R2", 160, 110, ""),
            part("H1", 170, 110, "(locked yes)"),
            part("H2", 175, 110, "(locked no)"),
            "(footprint \"L\" (layer \"F.Cu\") (at 180 110) (property \"Reference\" \"G***\"))\n");
    assertEquals(List.of("R2", "H2"), refs(s.toPlace()));
    assertEquals(List.of("H1"), refs(s.of(InitialSet.Why.LOCKED)));
    assertEquals(List.of("G***"), refs(s.of(InitialSet.Why.NO_PADS)));
    assertEquals(List.of("R1", "J1"), refs(s.of(InitialSet.Why.ON_BOARD)));
    assertEquals(List.of("J1"), refs(s.overEdge));
  }

  @Test
  void onlySomeOfThePartsToPlace() throws Exception {
    InitialSet s =
        InitialSet.of(
            KicadParts.read(file(EDGE, part("R1", 110, 110, ""), part("R2", 160, 110, ""), part("U1", 170, 110, ""))),
            List.of(),
            List.of("U*"));
    assertEquals(List.of("U1"), refs(s.toPlace()));
    assertEquals(List.of("R2"), refs(s.of(InitialSet.Why.LEFT)));
  }

  @Test
  void aNamedPartIsPlacedUnlessLocked() throws Exception {
    String[] board = {
      EDGE, part("C1", 110, 110, ""), part("C2", 110, 120, "(locked yes)"), part("R.1", 120, 110, "")
    };
    InitialSet s = set(List.of("C*"), board);
    assertEquals(List.of("C1"), refs(s.toPlace()));
    assertEquals(List.of("C2"), refs(s.namedLocked));
    assertThrows(BadInput.class, () -> set(List.of("C3"), board));
    // (only the star is special)
    assertThrows(BadInput.class, () -> set(List.of("C."), board));
    assertEquals(List.of("R.1"), refs(set(List.of("R.1"), board).toPlace()));
  }

  @Test
  void theOutlineClosesOverASmallGapAndKeepsItsCutout() throws Exception {
    KicadParts b = KicadParts.read(file(EDGE));
    assertEquals(40 * 30 - 100, b.outline.getArea(), 0.2);
    // y is turned over, as in the DSN
    assertEquals(-130.0, b.outline.getEnvelopeInternal().getMinY(), 1e-9);
  }

  @Test
  void aBoardWithoutAnOutlineIsRefused() throws Exception {
    Path none = file(part("R1", 110, 110, ""));
    assertTrue(assertThrows(BadInput.class, () -> KicadParts.read(none)).getMessage().contains("no board outline"));
    Path open = file("(gr_line (start 100 100) (end 140 100) (layer \"Edge.Cuts\"))");
    assertTrue(assertThrows(BadInput.class, () -> KicadParts.read(open)).getMessage().contains("does not close"));
  }

  @Test
  void aPartToPlaceNeedsAReferenceOfItsOwn() throws Exception {
    assertThrows(BadInput.class, () -> set(List.of(), EDGE, part("R1", 110, 110, ""), part("R1", 160, 110, "")));
    assertTrue(set(List.of(), EDGE, part("R1", 110, 110, ""), part("R1", 120, 110, "")).toPlace().isEmpty());
  }

  @Test
  void aTurnedPartWithoutACourtyardIsSizedByItsPads() throws Exception {
    KicadParts b =
        KicadParts.read(
            file(
                EDGE,
                "(module \"R\" locked (layer \"B.Cu\") (at 110 110 90) (fp_text reference \"R1\" (at 0 0) (layer \"B.SilkS\"))"
                    + " (pad 1 smd rect (at -2 0 90) (size 1 3) (layers \"B.Cu\"))"
                    + " (pad 2 smd rect (at 2 0 90) (size 1 3) (layers \"B.Cu\")))"));
    Part p = b.parts.get(0);
    assertEquals("R1", p.reference());
    assertTrue(p.locked() && p.back());
    assertFalse(p.yard());
    assertEquals(3.0, p.body().getEnvelopeInternal().getWidth(), 1e-9);
    assertEquals(5.0, p.body().getEnvelopeInternal().getHeight(), 1e-9);
  }

  @Test
  void theCommandSaysWhatItCannotDo() throws Exception {
    ByteArrayOutputStream said = new ByteArrayOutputStream();
    PrintStream to = new PrintStream(said, true, StandardCharsets.UTF_8);
    String board = file(EDGE, part("R2", 160, 110, "")).toString();
    assertEquals(0, PlaceCli.main(List.of("--list", board), to, to));
    assertTrue(said.toString(StandardCharsets.UTF_8).contains("to place, outside the board: 1 (R2)"));
    assertEquals(2, PlaceCli.main(List.of("--nothing", board), to, to));
    assertEquals(2, PlaceCli.main(List.of("--list", "x.dsn"), to, to));
    assertEquals(6, PlaceCli.main(List.of("--list", tmp.resolve("no.kicad_pcb").toString()), to, to));
  }
}
