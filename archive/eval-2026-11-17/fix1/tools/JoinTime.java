import to.etc.rr.board.Board;
import to.etc.rr.io.Dsn;
import to.etc.rr.plan.PairNets;
import to.etc.rr.plan.Pours;

/** JoinTime BOARD.dsn [TIMES]: how long PairNets.join takes on the board as Router.routeBoard gives it (pours sorted), without routing. */
public class JoinTime {
  public static void main(String[] a) throws Exception {
    long t0 = System.nanoTime();
    Board board = Dsn.readDsn(a[0]).board;
    if (!board.pours.isEmpty()) {
      board = Pours.sort(board).board();
    }
    System.out.printf("read: %.1f s, %d pairs, %d pads%n", (System.nanoTime() - t0) / 1e9, board.pairs.size(), board.pads.size());
    int times = a.length > 1 ? Integer.parseInt(a[1]) : 1;
    for (int i = 0; i < times; i++) {
      long t = System.nanoTime();
      PairNets.Joined j = PairNets.join(board);
      System.out.printf("join %d: %.1f s%s%n", i, (System.nanoTime() - t) / 1e9, j == null ? " (no pair)" : "");
      if (j != null && a.length > 2) { // what it gave, to compare two jars: the line for the log, every pad and every left-out pair
        StringBuilder sb = new StringBuilder(j.said()).append('\n');
        for (to.etc.rr.board.Pad p : j.board().pads) {
          sb.append(p.padId).append(' ').append(p.netId).append(' ').append(p.name).append(' ').append(p.layers).append(' ').append(p.shape).append('\n');
        }
        sb.append(j.left()).append('\n').append(j.fats()).append('\n').append(j.board().rules.netVia.keySet()).append(j.board().rules.netWidth);
        java.nio.file.Files.writeString(java.nio.file.Path.of(a[2]), sb.toString());
      }
    }
  }
}
