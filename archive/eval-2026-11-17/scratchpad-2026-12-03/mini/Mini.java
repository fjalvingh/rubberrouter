package to.etc.weaveengine.geom;

import java.util.*;

public final class Mini {
  public static void main(String[] a) {
    double[][] ring = {
      {181.695003, -103.370561}, {181.525939, -103.201497}, {181.305046, -103.110000}, {181.065954, -103.110000},
      {180.845061, -103.201497}, {180.675997, -103.370561}, {180.584500, -103.591454}, {180.584500, -103.830546},
      {180.675997, -104.051439}, {180.845061, -104.220503}, {181.065954, -104.312000}, {181.305046, -104.312000},
      {181.525939, -104.220503}, {181.695003, -104.051439}, {181.786500, -103.830546}, {181.786500, -103.591454}};
    double[][][] extras = {
      {{180.634, -103.454678}},
      {{180.457678, -103.631}, {180.634, -103.454678}, {180.634, -102.735527}},
      {{179.842285, -103.631}, {180.457678, -103.631}, {180.634, -103.454678}, {180.634, -102.735527}, {180.634, -102.016377}, {183.0, -102.0}, {183.0, -105.5}, {179.0, -105.5}}};
    for (double[][] ex : extras) {
      double[][] v = new double[16 + ex.length][];
      int[] ids = new int[16];
      for (int i = 0; i < 16; i++) { v[i] = ring[i]; ids[i] = i; }
      for (int i = 0; i < ex.length; i++) v[16 + i] = ex[i];
      Triangulate.Pslg p = new Triangulate.Pslg(v, new int[v.length], new HashMap<>(), new HashMap<>(), List.of(ids));
      String r;
      try { r = "ends, " + Triangulate.cdt(p, 0.0).size() + " triangles"; } catch (StackOverflowError e) { r = "does not end"; }
      System.out.println(ex.length + " extra: exact " + r + "; with the fallback " + Triangulate.cdt(p).size() + " triangles");
    }
  }
}
