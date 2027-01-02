package to.etc.rr;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import to.etc.rr.board.BadInput;

/**
 * The names of the {@code -Dwe.*} switches. Each switch is read where it acts, and a name nothing
 * reads would be ignored without a word: a run with a typing error in it would compare a baseline
 * with itself. So every program of the router refuses a name that is not here ({@link #check}).
 * {@code SwitchesTest} holds the list against the code and against {@code docs/switches/index.md}.
 */
public final class Switches {
  private Switches() {}

  /** Every switch the code reads. */
  public static final Set<String> NAMES =
      Set.of(
          "we.areaEdge", "we.arrayMarks", "we.asDrawn", "we.atRule", "we.atRule.exits", "we.atRule.open", "we.boneOffMiddle", "we.branches.viaEnd", "we.bridge",
          "we.bridge.merged", "we.capEmpty", "we.capOwnNet", "we.openAgain", "we.capPiece", "we.check", "we.check.local", "we.check.locate", "we.check.viaRoom", "we.check.vias",
          "we.cornerCut", "we.cutBones", "we.cutBones.whole", "we.cutLine", "we.customHeld", "we.cutWiden", "we.edgeAnchor", "we.edgeArcs", "we.ends.onMiddle", "we.ends.rowBeside", "we.ends.rowFits",
          "we.ends.shared", "we.ends.toNeck", "we.endsAlways",
          "we.drawnStroke", "we.endsBeside", "we.endsLeast", "we.exact", "we.exact.chain", "we.exact.debug", "we.exact.early",
          "we.exact.earlyMost", "we.exact.live", "we.exact.local", "we.exact.most", "we.exitEdge",
          "we.gateOnce", "we.giveBack.drawn", "we.giveBack.rest", "we.grownBase", "we.grownSites", "we.holesApart",
          "we.holesMoved", "we.inPadVias", "we.inflateOutside", "we.inflateRound", "we.inflateRoundAll", "we.inflateRoundMap",
          "we.inflateRoundOther", "we.inflateTangent", "we.keepEach", "we.keepFits", "we.keepParted", "we.lastTry", "we.layerDir", "we.layerDir.layers", "we.mendPlaces", "we.mitreLimit",
          "we.neckShut", "we.neg.longFirst", "we.neg.onePlan", "we.neg.stall", "we.negLog", "we.oldText", "we.ownClearance", "we.ownClearance.vias", "we.padArcs", "we.padArcs.sides",
          "we.pairs", "we.pairs.again", "we.pairs.again.passes", "we.pairs.alone", "we.pairs.boneFirst",
          "we.outerPower", "we.pairs.channel", "we.pairs.channelVias", "we.pairs.check", "we.pairs.cleanup", "we.pairs.cleanup.slack", "we.pairs.debug", "we.pairs.fan", "we.pairs.fanExit", "we.pairs.fanTurn", "we.pairs.rowsTwoByTwo",
          "we.pairs.first", "we.pairs.joinNear", "we.pairs.keepExits", "we.pairs.leadsFree", "we.pairs.leadsWide", "we.pairs.leaveWays", "we.pairs.leaveWays.slack", "we.pairs.leaveWide", "we.pairs.leaveWide.loose",
          "we.pairs.locals", "we.pairs.loose", "we.pairs.moveVias", "we.pairs.neck", "we.pairs.neckNeeded", "we.pairs.neckPitch",
          "we.pairs.noTurnBack", "we.pairs.only", "we.pairs.others", "we.pairs.outward", "we.pairs.portLeads",
          "we.pairs.portReach", "we.pairs.ports", "we.pairs.short", "we.pairs.shorten", "we.pairs.startTurn", "we.pairs.stop",
          "we.pairs.swap", "we.pairs.takeBack", "we.pairs.trimVia", "we.pairs.tune", "we.pairs.tune.high",
          "we.pairs.tune.low", "we.pairs.tune.round", "we.pairs.turn", "we.pairs.turnNeeded", "we.pairs.turnSide",
          "we.pairs.viaAhead", "we.pairs.viaEnd", "we.pairs.wayOn", "we.pairs.wrap", "we.peephole.say", "we.placeLog",
          "we.planes.arraySites", "we.planes.stubFits", "we.planes.rowExits", "we.planes.rowExits.vias", "we.planes.count", "we.planes.dear", "we.planes.debug", "we.planes.inPad", "we.planes.join", "we.planes.joinBeside", "we.planes.joinNear", "we.planes.keptOut",
          "we.planes.joinRescue", "we.planes.joinRounds", "we.planes.mainVias", "we.planes.offPads", "we.planes.spokeTraces", "we.pours.join", "we.pours.overlap",
          "we.planes.stubs", "we.planes.stubs.debug", "we.planes.stubs.first", "we.planes.stubs.near",
          "we.planes.stubs.reach", "we.planes.stubs.rounds", "we.planes.stubs.tries", "we.repair.floor", "we.repair.holds", "we.repair.negotiate", "we.repair.replan", "we.repair.tightest", "we.replan.more",
          "we.replan.worth", "we.ringApart", "we.ripup.viaOwners", "we.roundPads", "we.ses.arcs", "we.severity", "we.stageTimes",
          "we.stopAt", "we.t1.apex", "we.t1.bestRepair", "we.t1.blockers", "we.t1.cap", "we.t1.corridor",
          "we.t1.corridorDebug", "we.t1.corridorEmpty", "we.t1.cutCap", "we.t1.cutRoom", "we.t1.drawDump",
          "we.t1.drawDumpMost", "we.t1.drcRounds", "we.t1.dump", "we.t1.gentle", "we.t1.hist", "we.t1.judge",
          "we.t1.judgeStall", "we.t1.kinds", "we.t1.near", "we.t1.nearExits", "we.t1.penLoad", "we.t1.portal",
          "we.t1.relaxRounds", "we.t1.relaxWhy", "we.t1.repairOrder", "we.t1.ripExcess", "we.t1.split",
          "we.t1.splitAll", "we.t1.splitList", "we.t1.splitPairs", "we.t1.splitStuck", "we.t1.squeeze",
          "we.t1.viaBlame", "we.t1.viaRoom", "we.t1.withdraw", "we.t1.withdrawLast", "we.t9.cutBeyond",
          "we.t9.cutCopper", "we.t9.cutOpposite", "we.t9.discs", "we.t9.guardOnward", "we.t9.newOpen",
          "we.t9.ownVias", "we.t9.redraw", "we.t9.redraw.net", "we.t9.redraw.out", "we.t9.repBlk",
          "we.t9.repLegal", "we.t9.repOld", "we.t9.repOrder", "we.t9.repRip", "we.t9.repSettle",
          "we.t9.replay", "we.t9.settleLegal", "we.tidy", "we.tidy.pass", "we.tieDeclared", "we.tieHoles", "we.unvia.limit",
          "we.slotBare", "we.viaInPad", "we.viaOffPads", "we.viaPitches", "we.viaPoints.exact", "we.viaRoom", "we.viaWideEnd", "we.widen", "we.wideNarrow", "we.widthBeside", "we.x.catchUp", "we.x.hist", "we.x.hold",
          "we.x.paths", "we.x.restore", "we.x.viaApart", "we.x.viaKeeps");

  /** Those that were taken out: still in the documentation, read by nothing. */
  public static final Set<String> OUT =
      Set.of(
          "we.keptNoBone",
          "we.pairs.faceApart",
          "we.pairs.leavePads",
          "we.pairs.leftLoose",
          "we.pairs.waysFirst",
          "we.viaPitches.late",
          "we.x.readable");

  /** The {@code -Dwe.*} properties this program was given, by name. */
  public static Map<String, String> given() {
    Map<String, String> we = new TreeMap<>();
    for (String name : System.getProperties().stringPropertyNames()) {
      if (name.startsWith("we.")) {
        we.put(name, System.getProperty(name));
      }
    }
    return we;
  }

  /** Throws {@link BadInput}, naming them, if a switch was given that the router does not have. */
  public static void check() {
    String wrong = wrong(given().keySet());
    if (!wrong.isEmpty()) {
      throw new BadInput(wrong);
    }
  }

  /** What is wrong with these names of switches, or "". */
  static String wrong(Collection<String> names) {
    List<String> said = new ArrayList<>();
    for (String n : names) {
      if (OUT.contains(n)) {
        said.add("the switch -D" + n + " was taken out of the router");
      } else if (!NAMES.contains(n)) {
        String near = nearest(n);
        said.add("there is no switch -D" + n + (near == null ? "" : " (is -D" + near + " meant?)"));
      }
    }
    return String.join("; ", said);
  }

  /** The switch whose name is written most like {@code name}, or null if none is much like it. */
  private static String nearest(String name) {
    String best = null;
    int least = Math.max(2, (name.length() - 3) / 3) + 1;
    for (String n : new TreeSet<>(NAMES)) {
      int d = distance(name.toLowerCase(java.util.Locale.ROOT), n.toLowerCase(java.util.Locale.ROOT));
      if (d < least) {
        least = d;
        best = n;
      }
    }
    return best;
  }

  /** Characters to put in, take out or change to make {@code a} into {@code b}. */
  private static int distance(String a, String b) {
    int[] row = new int[b.length() + 1];
    for (int j = 0; j <= b.length(); j++) {
      row[j] = j;
    }
    for (int i = 1; i <= a.length(); i++) {
      int diagonal = row[0];
      row[0] = i;
      for (int j = 1; j <= b.length(); j++) {
        int up = row[j];
        row[j] = Math.min(Math.min(up, row[j - 1]) + 1, diagonal + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
        diagonal = up;
      }
    }
    return row[b.length()];
  }
}
