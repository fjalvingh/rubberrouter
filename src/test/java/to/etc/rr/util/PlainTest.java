package to.etc.rr.util;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** Plain data written and read back ({@link Plain}). */
class PlainTest {
  record Part(int a, double[] b, List<String> c) {}

  enum Side {
    LEFT,
    RIGHT
  }

  static final class Thing {
    final int id;
    double weight = 1.0;
    Integer layer;
    int[] pieces = new int[0];
    Map<Integer, Part> parts = new LinkedHashMap<>();
    transient Object skipped = "not written";

    Thing(int id) {
      this.id = id;
    }
  }

  private static Object again(Object o) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    new Plain.Out(new DataOutputStream(bytes)).write(o);
    return new Plain.In(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))).read();
  }

  @Test
  void valuesComeBackAsTheyWere() throws IOException {
    assertEquals(null, again(null));
    assertEquals(7, again(7));
    assertEquals(-0.0, (double) again(-0.0), 0.0);
    assertEquals(Double.doubleToRawLongBits(0.1 + 0.2), Double.doubleToRawLongBits((double) again(0.1 + 0.2)));
    assertEquals("a ü", again("a ü"));
    assertEquals(Side.RIGHT, again(Side.RIGHT));
    assertArrayEquals(new int[] {3, 1, 2}, (int[]) again(new int[] {3, 1, 2}));
    double[][] dd = (double[][]) again(new double[][] {{1, 2}, {3}});
    assertArrayEquals(new double[] {3}, dd[1]);
    Part p = (Part) again(new Part(4, new double[] {0.5}, List.of("x", "y")));
    assertEquals(4, p.a());
    assertArrayEquals(new double[] {0.5}, p.b());
    assertEquals(List.of("x", "y"), p.c());
  }

  /** Maps and sets keep their kind and the order they were gone through in. */
  @Test
  void collectionsKeepTheirKindAndOrder() throws IOException {
    Map<Integer, String> linked = new LinkedHashMap<>();
    linked.put(30, "c");
    linked.put(10, "a");
    linked.put(20, "b");
    @SuppressWarnings("unchecked")
    Map<Integer, String> l2 = (Map<Integer, String>) again(linked);
    assertTrue(l2 instanceof LinkedHashMap);
    assertEquals(List.of(30, 10, 20), new ArrayList<>(l2.keySet()));
    assertTrue(again(new TreeMap<>(linked)) instanceof TreeMap);
    assertTrue(again(new HashMap<>(linked)) instanceof HashMap);
    Set<Integer> ls = new LinkedHashSet<>(List.of(5, 1, 3));
    assertEquals(List.of(5, 1, 3), new ArrayList<>((Set<?>) again(ls)));
    assertTrue(again(new TreeSet<>(ls)) instanceof TreeSet);
    Map<Integer, String> un = Collections.unmodifiableMap(linked);
    @SuppressWarnings("unchecked")
    Map<Integer, String> u2 = (Map<Integer, String>) again(un);
    assertEquals(List.of(30, 10, 20), new ArrayList<>(u2.keySet()));
    assertThrows(UnsupportedOperationException.class, () -> u2.put(1, "z"));
    assertThrows(IllegalArgumentException.class, () -> again(new TreeSet<Integer>((a, b) -> b - a)));
  }

  /** An object of another class comes back field by field, made without its constructor; transient fields are left out. */
  @Test
  void anObjectComesBackFieldByField() throws IOException {
    Thing t = new Thing(12);
    t.weight = 2.5;
    t.layer = 1;
    t.pieces = new int[] {13, 14};
    t.parts.put(2, new Part(1, new double[0], List.of()));
    Thing u = (Thing) again(t);
    assertEquals(12, u.id);
    assertEquals(2.5, u.weight, 0.0);
    assertEquals(1, u.layer);
    assertArrayEquals(new int[] {13, 14}, u.pieces);
    assertEquals(1, u.parts.get(2).a());
    assertEquals(null, u.skipped);
  }

  static class Base {
    int a;
    String b;
  }

  static final class Va extends Base {
    double gone;
  }

  static final class Vb extends Base {
    long added;
  }

  record Ra(int a, String b, double gone) {}

  record Rb(int a, String b, long added) {}

  /** {@code bytes} with each {@code from} (written as a class's name) made {@code to}, as long. */
  private static byte[] renamed(byte[] bytes, String from, String to) {
    byte[] f = from.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    byte[] t = to.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    assertEquals(f.length, t.length);
    byte[] out = bytes.clone();
    for (int i = 0; i + f.length <= out.length; i++) {
      if (java.util.Arrays.equals(out, i, i + f.length, f, 0, f.length)) {
        System.arraycopy(t, 0, out, i, t.length);
      }
    }
    return out;
  }

  /**
   * Data of another version of a class (here: written as one class, read as another of the same
   * name's length): the fields both have come back, one the data has and the class not is dropped,
   * one the class has and the data not is left at its default; {@link Plain.In#changes()} says which.
   */
  @Test
  void dataOfAnotherVersionReadsBackByName() throws IOException {
    Va va = new Va();
    va.a = 7;
    va.b = "seven";
    va.gone = 2.5;
    ByteArrayOutputStream bo = new ByteArrayOutputStream();
    Plain.Out out = new Plain.Out(new DataOutputStream(bo));
    out.write(List.of(va, va));
    out.write(new Ra(3, "three", 1.5));
    out.write(Side.RIGHT);
    byte[] bytes = renamed(renamed(bo.toByteArray(), "PlainTest$Va", "PlainTest$Vb"), "PlainTest$Ra", "PlainTest$Rb");
    Plain.In in = new Plain.In(new DataInputStream(new ByteArrayInputStream(bytes)));
    List<?> both = (List<?>) in.read();
    for (Object o : both) {
      Vb vb = (Vb) o;
      assertEquals(7, vb.a);
      assertEquals("seven", vb.b);
      assertEquals(0L, vb.added);
    }
    Rb rb = (Rb) in.read();
    assertEquals(new Rb(3, "three", 0L), rb);
    assertEquals(Side.RIGHT, in.read());
    assertEquals(4, in.changes().size(), in.changes().toString());
    assertTrue(in.changes().stream().anyMatch(c -> c.contains("Va.gone") && c.contains("dropped")), in.changes().toString());
    assertTrue(in.changes().stream().anyMatch(c -> c.contains("Vb.added") && c.contains("default")), in.changes().toString());
    assertTrue(in.changes().stream().anyMatch(c -> c.endsWith("gone in the data, not in the program: dropped")), in.changes().toString());
    assertTrue(in.changes().stream().anyMatch(c -> c.contains("added not in the data")), in.changes().toString());
  }

  /** A field of another type in the data is refused, not read as something else. */
  @Test
  void aFieldOfAnotherTypeIsRefused() throws IOException {
    ByteArrayOutputStream bo = new ByteArrayOutputStream();
    new Plain.Out(new DataOutputStream(bo)).write(new Ra(3, "three", 1.5));
    byte[] bytes = renamed(bo.toByteArray(), "PlainTest$Ra", "PlainTest$Rx");
    Plain.In in = new Plain.In(new DataInputStream(new ByteArrayInputStream(bytes)));
    assertThrows(IOException.class, in::read);
  }

  record Rx(int a, int b, double gone) {}
}
