package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Diagnosis;
import to.etc.weaveengine.plan.Dogbone;
import to.etc.weaveengine.plan.Fanout;

/** Scratch: why each plane pad with no place on the empty board has none, as the router says it. */
public final class Why5 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    List<Diagnosis.Open> why = new ArrayList<>();
    Board board = Fanout.before(Dogbone.place(Router.neck(p.design().board).board(), 3).board(), why).board();
    Map<Integer, Pad> pads = new HashMap<>();
    for (Pad q : board.pads) {
      pads.put(q.padId, q);
    }
    for (Diagnosis.Open o : why) {
      System.out.println(pads.get(o.src()).name + " (" + board.netNames.get(o.net()) + "): " + Cli.whyNote(o, board) + "   " + o.blockers().size() + " kinds of thing refuse a place");
    }
    System.out.println("by part:");
    for (String s : Cli.whyNotes(why, board)) {
      System.out.println("  " + s);
    }
  }
}
