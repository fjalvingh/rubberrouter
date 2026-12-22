package to.etc.rr.plan;
import to.etc.rr.Router; import to.etc.rr.board.*; import to.etc.rr.io.Dsn;
/** BonesOut DSN...: every dog-bone's ball and the exact place of its via (scratch, 2026-12-17). */
public class BonesOut {
  public static void main(String[] a) throws Exception {
    for (String f : a) {
      Board b = Dsn.readDsn(f).board; b = Router.neck(b).board(); b = Router.ends(b).board();
      Dogbone.Result r = Dogbone.place(Breakout.place(b, Dogbone.DEPTH).board(), Dogbone.DEPTH);
      System.out.println("## " + f + " " + r.said());
      for (Dogbone.Bone x : r.bones()) { double[] p = x.line().get(1); System.out.println(x.ball() + " " + x.stub() + " " + x.via() + " " + x.net() + " " + p[0] + " " + p[1]); }
    }
  }
}
