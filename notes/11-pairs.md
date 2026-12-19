# Differential pairs: the phase (from 2026-12-03)

The user, 2026-12-03, late evening: "I think I would actually like better to start working on the differential
pairs. A lot of board already route pretty well, and routing differential pairs by hand is actually hard. It
would be a good addition that adds real value to the existing router."

This file is the plan of the phase and, below it, its journal. What was there before it: T8 in `todo.md`, the
first write-up in `06-todo.md` (T8), the recognition (0946b42), the first coupled stage that was not merged
(`06-todo.md`, "Pairs routed coupled, first stage"; `tried.md`), the distance measured
(`09-stock-taking.md`, "How far our routing is from routing pairs as pairs").

## What is there

- **Recognition and report** (0946b42, in the tree): `board.Pair` (two nets that differ only in a trailing
  `_P`/`_N` or `+`/`-`), the gap, width and skew limit from the `.kicad_pro` and `.kicad_dru` (also a gap inside
  rule areas, the mainboard's neck-downs), `plan.Pairs.report` after the routing, `pairs` in `DumpRoute`'s JSON.
  Nothing in the routing reads them.
- **The measure** (`build/eval-2026-11-17/tools/pairs.py RUN.json tools/names/BOARD.txt BOARD.kicad_pcb`): the
  share of a pair's length at the gap (coupled, within 1.5 gaps) and side by side (within 5), the skew, the
  layers and vias. Ours 5 to 19 % coupled, the designers' 44 to 78 %.
- **The first coupled stage** (`build/eval-2026-11-17/pairs2/pairs2.patch`, 2026-11-21, against 0946b42; not
  merged): `plan.Coupling` finds the mates (one connection each, pads close at both ends); the second net rides
  the first through the same gates (`TopoState.rider`, `Connection.mate/carries/rides`, a corridor search with
  a per-gate mask, `Kernel.Query.only`); a pair goes in as one only on one layer and if no longer than 1.25
  times the own way plus two pitches; `realize.Coupled` draws the rider as the other's offset where the check
  passes; `--no-pairs`. On the mainboard's 19-net subset 6 of 9 pairs laid as one, 5 of them 70 to 90 %
  coupled; skews shrank (CLK 7.06 to 0.63 mm) but none within its limit; on a 135-net subset only 3 of 9, and a
  third more time.
- **The patch against today's tree (checked 2026-12-03):** 101 commits and the rename later, `git apply -3`
  (with the package path rewritten) fails on 7 of its 29 files (`Diagnosis`, `Pairs`, `Relax`, `TopoState`, three
  tests) and conflicts in 6 (`Cli`, `Connection`, `Options`, `Paths`, `Drc`, README). Its new files (`Coupling`,
  `Coupled`, `CouplingTest`, `PairRoutingTest`) would come over nearly whole; the joins into `Paths`,
  `TopoState`, `Relax` and `Drc` have to be done again by hand against the escape, the ends, the repair and the
  exact step of the last two weeks.

## Boards to test on

| Board | Pairs | Size | Use |
|---|---|---|---|
| Synthetic (`CouplingTest`, `PairRoutingTest` of the patch, and new ones) | 1 to 3 | seconds | each step, as a unit test |
| PCBWorld 0316 (kicad-workshop fancyboard) | 1 (USB_D, gap 0.25) | 54 connections | the one PCBWorld board with a pair; seconds |
| The mainboard's 19-net subset (`RouteSome`, `pairs2/f19-*`) | 9 | 19 nets | the stage's first figures, with the patch's as reference |
| ulx3s (`boards/`, the bench) | 13 (USB, GPDI) | bench board | the bench and the perturbed set |
| Glasgow (`boards-large/`) | 29 | large, 5 min | the designers have 78 % coupled, 22 pairs over 80 % |
| CPArti | 2 | 54 min | late |
| The mainboard | 9 (PCIe, Ethernet; neck-downs at the pins, skew 0.13 and 0.15 mm) | 3:45 | the phase's end |

Every other board has no pair: with pairs routed as pairs they stay byte-identical, which is the first check of
any step.

## The steps, as proposed

1. **The measure in the router itself.** `plan.Pairs.report` gets what `pairs.py` measures: the coupled share
   of each pair at its gap (on the drawn lines), the side-by-side share, the skew against the limit, the vias of
   each net. `io.Check` checks the gap (no closer than the gap minus the margin where coupled) and, where a
   custom rule gives them, the uncoupled length and the skew. Then the routing can be judged on every run
   without KiCad and without `pairs.py`.
2. **The coupled route on one layer, ported.** The first stage onto today's tree, read again line by line (the
   agent's doubts of 2026-11-21: nothing proven between the two except on shared gates; a held mate moved by the
   re-laying in `commit`; `Ripup.total` not counting the rider's copper; `Slide` and `Terminals.straighten` not
   looked at). The pair is one wire in the map that weighs what both take, drawn as two.
3. **The ends: fan-in at the pads.** The two pads of a pair are seldom at the gap: each net leaves its pad by
   itself and meets the other within a short, symmetric stretch, the same at both ends. At a ball-grid part this
   is the escape (T6) for two balls at once. The mainboard's neck-downs (gap 0.1 inside `NECK_*`) belong here, as
   the narrow ends of T7 do for single traces.
4. **A change of layer as a pair of vias**, side by side at the pair's pitch (`diff_pair_via_gap` where a rule
   gives it), both nets through the same two-via site. Without it a pair that needs a via falls apart (the first
   stage's "one layer only" is why 3 of 9 coupled on the 135-net subset).
5. **The skew.** The shorter net lengthened to within the limit: a meander (serpentine) near the end where the
   mismatch arises, inside the room the pair has. The limits are in the `.kicad_dru` (`skew` with
   `within_diff_pairs`); without one, the default is to be asked.
6. **Judged** as every routing change: the boards without pairs byte-identical, the pair boards over perturbed
   runs, the mainboard over seeds; the coupled share, the skews and KiCad's errors per pair beside routed/open.

Steps 1 and 2 can start at once; 3 and 4 decide how many pairs couple on full boards; 5 is a stage of its own.

What the answers below change in the steps: the first stage's fallback (a pair that does not fit routed as two
loose nets) goes; a pair that cannot be laid as one stays open where it does not fit, keeps what was laid, and
is reported (step 2). In the negotiation a pair outranks a single net (step 2, and the repair). Step 5 takes the
default limit with a warning where the board gives none. An option `--pair-swap` (name to be settled) lets P and
N change places at a connector.

## The user's answers (2026-12-03, late evening)

The questions asked, then the answers, in the user's words where quoted (also in `decisions.md`):

1. **A pair that cannot be laid as a pair** is "not routed but reported. Partial routing could remain": no
   fallback to two loose nets; what was laid as a pair may stay, the rest of the pair is left open and reported.
2. **A pair before a single net**: "Yes, keeping a pair routed is more important than having a net routed." A
   pair may take room a single net then lacks.
3. **Which nets are pairs**: "For now use the names. Later we'll add some flexible way to make them be
   recognized."
4. **Skew without a rule**: "Take the skew limit for mainboard as default. Routing should give a warning when the
   default must be used because of absence of a real spec." The mainboard has two, 0.13 mm (PCIe) and 0.15 mm
   (Ethernet): the default is the stricter, 0.13 mm (my reading; to be confirmed).
5. **P and N swapped at a connector**: "By default no, but add an option that allows it; it is quite commonly
   possible."

## Journal

### 2026-12-03, late evening: preparation

The plan above. The patch checked against today's tree (above). The test boards found: of the bench only ulx3s
has pairs (13), of PCBWorld's 109 only 0316 (one); no other board of `boards/` has any (`perturb/Z3-def` JSON).

### 2026-12-03, night: steps 1 and 2 (the measure; pairs routed as one wide net)

**Step 1, the measure in the router** (`plan.Pairs`): each pair's report has the coupled share (sampled every
0.05 mm, within 1.5 gaps of the other net's copper on the layer) and the together share (within 5 gaps), as
`pairs.py`; `Pair.skewLimit()` gives the board's limit or the default 0.13 mm, and the summary warns when the
default is taken. On 0316 (each net by itself) identical to `pairs.py`: 7 % coupled, 52 % together, skew 2.48.
`DumpRoute`'s JSON has `skew_limit`, `skew_default`, `coupled`, `together`.

**Step 2, not the port of the first stage but a different way** (`plan.PairNets`, `-Dwe.pairs=true`, off): the
pair is made one net before the routing and split after it. Why not the port: the first stage's rider needed
joins into `Paths`, `TopoState`, `Relax` and `Drc` (above), each to be redone against two weeks of changes; a
wide net needs none, since every stage already handles nets of their own width and clearance and vias of their
own size. What it costs: the wide trace takes the room of the pair everywhere, also where the two could part
round an obstacle; that is what a pair should do anyway.

- `join`: a pair qualifies when each net has two pads and the pads of P and N at each end share a trace layer,
  are at most 1.5 mm apart and nothing lies between. Its end pads: the hull of the two pads and of the way out
  ("launch": each trace straight out past the front of both pads by half a trace and the clearance, then to the
  pair's pitch, then half a pitch on), the anchor at its front. Each end faces the side that keeps P on the left
  (`Pad.facing`; `PlanarMap.build` makes the terminal edges behind it walls). Width 2 x half + w (half = (w +
  gap) / 2), clearance the pair's, via 2 x viaHalf + D (viaHalf large enough that a stub at a 45-degree turn
  stays clear of the other via).
- `split`: the wide trace's pieces are chained from end to end; each side is the line moved half a pitch
  (an exact offset written for it: JTS's `OffsetCurve` put a join 1.9 um off, a trace 0.7 um inside the
  clearance on 0316), with the launch at each end and the via pair at each change of layer. Then checked: the
  two sides apart by the clearance, each inside the wide trace's copper (1 um slack), else the pair is left
  open with why (a route that turns round its own end, tighter than half the pitch).

**0316 with `-Dwe.pairs=true`**: 54/54, KiCad (zones filled) no error and nothing open; USB_D "routed as a
pair", 33.851 and 33.850 mm (skew 0.001, against 2.48), 97 % coupled, 100 % together. On the way there KiCad
showed what the first split did wrong: a trace cutting the other pad's corner where the route left the end at
a slant (0.0408 mm), then the offset's 0.7 um; hence the launch and the own offset.

Tests: `PairsTest` (2), `PairRoutingTest` (4: routed as a pair; a change of layer as two vias; swapped ends
left open and said why; pads not side by side left out and reported). With pairs off nothing changes (the
switch is read in `Options`; `Pad.facing` is null on every other board).

Not done: P/N swap at a connector (the user wants it as an option; it changes the netlist, which a SES cannot
say: the KiCad plugin's work, or a report of the swap to make by hand); skew tuning (step 5); fan-in at BGA
(step 3); priority of a pair in the negotiation (the wide net is now one net among others).

### 2026-12-04, night: step 3 begun, fanned-in ends

ulx3s from its KiCad source with `pairs` (whole board, b0d93bb, `-Xmx5g`, 2 workers, 37 min): 346/463, only 3
pairs qualified and 2 laid. The pairs' own subset (`RouteSome` with the 26 pair nets, now in
`tools/src/to/etc/rr/bench/`, 8 to 70 s) shows why: the HDMI pins have a ground pin between P and N, the
FTDI end has a series resistor's other pad ahead, the FPGA balls have balls ahead, two USB nets have 3 and 6
pads. (The whole-board loss is being compared with a run of the same jar without pairs.)

**Fanned-in ends** (`PairNets.fanIn`, `-Dwe.pairs.fan`, on): where the straight way out fails, the pair meets
at a free place up to 4 mm from the pads (16 directions, 0.25 mm steps, past the front of both pads), at its
pitch, each net reaching it by a lead of its own (straight, or along then across, or across then along); the
end pad is the pads, the leads and the start of the pair (a union, not the hull). The cheapest place: the
leads short and alike, facing the other end. Which side P is on is now chosen for the whole pair over both
orientations, the one with fewer fanned ends. Bugs on the way: a meeting place inside the two pads' own
footprint ("buried", no edge a trace reaches); a route leaving the meeting place by its side (now only the
front edge, at the anchor, is open in the map); the side line's start exactly at `settled` missed by rounding;
the leads not counted as the pair's room.

ulx3s pairs alone: **7 of 13 laid** (FPDI_D2, the four HDMI pairs at 46 to 58 % coupled, skew at most 0.004 mm,
USB_FTDI_D 97 % coupled but skew 1.485 mm), KiCad no error from any of their traces. Left: FPDI_D1, D0, CLK
(balls A14/C14 and the like: a ball ahead, no place within reach: the BGA escape, a layer change at the
ball); USB_FPGA_D and USB_FPGA_PULL_D (3 and 6 pads); /usb/FTD and /usb/FPD (the wide route goes down a via
and straight back: at a U-turn P and N would swap, no two vias let them; left open as it should).

Test `PairRoutingTest.aPairWithAPinBetweenItsPadsIsFannedIn` (a ground pin between, pitch 0.5).

**Later the same night.** (1) The pair's traces were written at the nets' own width (ulx3s 0.127 mm) though
laid for the pair's (0.2 mm): the gap came out 0.32 where 0.25 is asked. Now each wire can carry its own
width (`RoutingResult.wireWidth`, `Ses.Routed.wireWidth`), and the coupled measure takes it. (2) An end
whose way out runs into copper 0.15 mm ahead (the AC capacitors, their other pads) passed the clearance
check but left the wide trace no room to start: the end was "buried" (no edge of the map reaches it). Each
end now needs room for the wide trace ahead of its anchor (`exitOf`). (3) The FPGA balls: 0.4 mm balls at 0.8
mm leave 0.4 mm, the pair's 0.2 mm trace needs 0.454: the leads may neck down to the nets' own width (0.127
needs 0.381), and run across to a lane between two columns, out along it, and across to their place; the
lane nearest the place's own side first (else N's lead crossed P's). ulx3s pairs alone: **9 of 13 laid**,
KiCad no error from our traces. FPDI_D1 and D0 come out at skew 2.1 and 1.3 mm (N's ball two rows deeper:
the escape itself; step 5). Left: FPDI_CLK (A17/B18, no place), the two multi-pad USB pairs, the two USB pairs
whose route turns back at a via.

**Too short to be laid.** /usb/FTD has its connector on the front and its series resistors on the back, 2.8
mm away; the two ends' ways out overlap and leave no room for a pair of vias, so the wide route went down a
via and straight back (P and N would swap). /usb/FPD has its resistors on the back behind the connector,
facing away. `PairNets.tooShort` now refuses such a pair before routing, with why. By the user's rule ("not
routed but reported") they stay open. **For the user:** should a pair this short (a few millimetres, where
coupling means little) be routed as two loose nets instead?

**The whole board's loss.** ulx3s without pairs, the same jar and settings (`-Xmx5g`, 2 workers): 423/463 in
39:34, 511 vias. With pairs (b0d93bb): 346, 311 vias, and no dog-bone under U1 at all (221 without): the
balls of FPDI_D2 went into its end pad, and `Dogbone.fields` and `Escape` take a part's grid only if every
pad the part lists is there. The joined board's parts now list only the pads still there.

## 2026-12-04, night: ports, pairs before nets, ends apart

**Ports** (`PairNets.portIn`, `-Dwe.pairs.ports`, on with pairs). A net of the pair with more than two pads
(ulx3s USB_FPGA_D: six a net, FPGA balls, series resistors, ESD diode, pull resistors), and an end neither a
straight way out nor a fan-in serves, starts at a port: a rectangle at the pair's pitch, as deep as the wide
trace's round end (half its width; a shallower one let the end come nearer the ports than the clearance, the
exit check made its front a wall and the pad was buried), with one clearance behind it a pad of the pair's
width for P and one for N. Each net's pads of that end are a net of their own for the routing (a lead net,
the real net's rules), joined to its port; after the routing their traces and vias go back to the real net
and each side of the pair runs on to its port. The two ends of a net of more pads: the two couples (a P pad
and its nearest N pad) farthest apart; the other pads to the nearer end. An end's couple more than 8 mm
apart is not an end (USB_FPGA_PULL_D: its diodes 15 mm apart; it was laid with leads of 7 mm each and left
them open).

**Ends of different pairs overlapped**: each pair's ends were checked against the original board only. The
ends are now looked for on a copy that holds the ends already made (FPDI_D2 lost its way when PULL_D's end
was fanned in beside it). **Two passes**: first the pairs that need no port, then the others, a port kept
out of the hull (and the clearance round it) of the ends of every short pair made (< 8 mm). Without that
the FPDI_CLK port stood in FPDI_D0's way to its capacitors.

**Pairs before nets in legalising** (`Board.prized`, set by `join`): where a gate is over-full, a connection
of a net that is not a pair's is ripped first (the user, 2026-12-03, "a pair counts for more than a single
net"). Empty without pairs: nothing else changes. On the ulx3s subset it changed nothing (there the pairs
stood in each other's way).

**The joined board's parts** list only the pads still there (b9a9cc1): without it the FPGA got no dog-bones.

ulx3s, 13 pairs alone (`RouteSome`, 2 workers): **10 laid** (8 before), all connections of the laid ones
routed, KiCad no error from our copper. FPDI_CLK from a port: 71 % coupled, skew 0.589. Not laid:
USB_FPGA_D (no place for a port near U1-D15/E15, four rows in), USB_FPGA_PULL_D (ends 15 mm apart),
/usb/FTD and /usb/FPD (too short, `tooShort`). Tests: 274, all passing (new: `aPairWithMorePadsStartsAtAPort`;
the not-side-by-side test now 9 mm apart, as 6 mm is laid from a port).

**Ports farther out** (`PORT_REACH`, `-Dwe.pairs.portReach`, 8 mm): with the FPDI pairs' room reserved, a
port for USB_FPGA_D (U1-D15/E15, four rows in) found no place within 4 mm; at 8 mm it stands beside the
ball grid (147.08, -83.0) and the pair is laid from ports at both ends, 74 % coupled, skew 1.299, one via
pair. ulx3s pairs alone: **11 of 13 laid**, 28/36 connections.

**Whole ulx3s, b9a9cc1 (the parts fix, before ports)**, `-Xmx5g`, 2 workers: 411/464 in 38:28, 497 vias,
215 dog-bones under U1 (the run without pairs: 423/463, 221). 8 pairs laid, 5 left out (their ~20
connections open by the rule); FPDI_D0 open, USB_FTDI_D refused by the side check (laid on the subset).
KiCad: no error from a pair's copper. Both runs have the `<no net>` footprint-polygon errors of RP1-3, D9,
D51 (old); new in this one is GPDI_UTIL against GPDI_SCL, two single nets, 0.1261 where 0.127 is asked
(0.9 um; the router's own, not the pairs').

## 2026-12-04, night: the skew (step 5)

`plan.PairTune` (`-Dwe.pairs.tune`, on with pairs), run at the end of `PairNets.split`: a laid pair of two
pads a net (its lead traces to a port counted) whose two lengths differ by more than its limit gets, on a
straight stretch of the shorter trace, n square bumps outward (away from the partner), legs a trace and its
clearance apart, each 2h longer with h = skew / 2n: the fewest bumps whose height is at most 1 mm
(`pairs.tune.high`) and at least 0.1 mm (lower is noise: at 0.02 a test pad 0.1 mm off took twelve bumps 0.04
high), at the first place (stretches in order, 0.05 mm steps) where the copper, 0.5 um thinner, touches none
of the other copper grown by its clearance: traces (the own net's other wires by 0), teardrops, pads of the
given board, vias, keepouts, inside the edge clearance.

ulx3s pairs alone: FPDI_D1 2.121 -> 0.000 (coupled 62 -> 51 %), FPDI_D0 1.378 -> 0.000 (72 -> 64 %), FPDI_CLK
0.589 -> 0.000 (71 -> 69 %), USB_FTDI_D 1.485 -> 0.000 (97 -> 96 %); KiCad no error from our copper, its pairs
measure skew median 0.00, most 0.50 (USB_FPGA_D, six pads a net, not tuned). Tests: `PairTuneTest` (2).

## 2026-12-04, night: the mainboard's nine pairs

The 18 pair nets alone (`RouteSome`, `mb18.nets`: the nine pairs of `pairs2/f19`; the 19th net of that set is
not known any more), 2 workers, `-Xmx5g`. Without ports: **no pair laid**, every end refused ("a pin lies in
the way out, and no place near to meet"). With ports (3af955b): 3 laid and tuned, each with a pad not
reached, and those were tuned with incomplete lengths (now not: a pair with a pad not reached is not tuned).

What was wrong, in order:

- **A lead's copper on its own pad counted as a trace beside it.** The CM connector's pins are 0.2 x 0.7 mm
  at 0.4 mm, ground pins 0.2 mm beside P and N: a lead along its pin was refused against the neighbours and
  the other pad of the end. The check now takes the lead's copper less its own pad.
- **The leads were as wide as the pair (0.205 on a 0.2 pin).** New third try: no wider than the narrower
  pad less twice the margin (0.198), as any trace ends on its pad.
- **The margin twice.** `between` gave a pad `apart(net, max(own, keep))` with `keep` the pair's clearance,
  which holds the margin; `apart` added it again (0.202 asked where 0.201 is the rule). Now the larger of
  `apart(net, own)` and `keep`. Every end and port check was 1 um too strict.
- **Ports in a pin field.** At the Ethernet jack four pairs' ports stood in a 2 x 2 block between its pins,
  and leads to the pins inside found no way at all. A port's rectangle (its base and front) keeps out of the
  hull of its part's pads; its corners and small ports may touch it (at a ball grid's edge).
- **A port that does not face the other end.** Placed against the other end's middle, a port stood past the
  other end's start ("too short"). A port is now made after the other end, facing that end's anchor, which
  must face it, with a wide trace's width between; "too short" is judged inside the choice, and where nothing
  serves in the port pass, once more without fan-ins.
- **Sharp turns at a via pair.** Where a side passes the other net's via, the vias are tried 1.25 to 2 times
  farther apart, kept only where they and the sides clear all copper as routed (`PairTune.clear`); a side
  outside the room the routing kept is laid where its copper outside clears everything. A route that turns
  back at a via (mainboard MPU_PCIE_CLK: down and straight back) cannot be laid: at a U-turn the two vias
  stand along the way and each side passes the other's via at half the pitch. The search has no heading at
  a via; to forbid that turn for a wide net is the router's work (not done).
- Tried and taken out: an end facing away from the other end costing more than a port (ulx3s USB_FTDI_D went
  from 97 % to 90 % coupled through a port; its turn round the end works).

Mainboard, the nine pairs alone, now: **14/23 connections**; laid: ETH_TRD1, ETH_TRD2 (96 % coupled, tuned to
0.000), ETH_TRD3 (94 %, tuned), PCIE_REFCLK (49 %, tuned); PCIE_MPU_TX (98 %) and PCIE_FPGA_TX laid with a ball
not reached (its lead from U1-B8/B4 to the port: no way); open: MPU_PCIE_CLK (U-turn at a via), ETH_TRD0
(sides at a via), MPU_PCIE_RX (its wide trace breaks a clearance with a resistor network). KiCad: no error
from the pairs' own geometry; 66 clearance errors all on PCIE_REFCLK's leads on B.Cu under U1 at 0.15-0.16
where KiCad asks 0.2 of the parts on the back (C43, FB1, R39, U7): the router takes "U1 ball field
clearance" (both items in U1's courtyard: 0.15) for parts on the other side too, which KiCad does not; to look
at on the whole board, where ordinary nets run there too. KiCad's pairs measure: 6 pairs, coupled 86 % of the
length (median 90 %, 4 of 6 at 80 % or more); 5 skew errors, all on pairs with a pad not reached or before
the tune counted the lead.

ulx3s pairs alone with all this: 9 laid in full plus USB_FPGA_D (74 %), KiCad 0 errors. FPDI_CLK, laid from a
port at one stage tonight, is not now (its port finds no place: probably FPDI_D0's reserved room, whose end
moved with the margin fix). Tests 276.

## 2026-12-04, early morning: P/N swap, no turning back, the short pairs

**P and N swapped at a connector** (`-Dwe.pairs.swap`, off; the user's answer 5). In `join`, before the ends
are made: if an end is a connector's (reference J, P, X, CN or CON and a number, the two pins within `NEAR`)
and swapping its two pins lets the two ends face each other better (the points 2 mm out of each end's middle
nearer together), that end is made with P's place on N's pin. Such an end gets no port (a port's lead nets
follow the pads' nets). The split sees an end whose P is N's pad and reports "P and N swapped at J1: swap them
there in the netlist"; the SES has P's trace on the pin that is N's until the netlist is changed, so KiCad
reports a short there until then. A first try swapped at the split, where the two ways disagreed: no use, the
ends had faced for the unswapped order and the route turned round its own end. Test:
`aPairWhoseNetsWouldCrossIsSwappedAtItsConnectorWhenAllowed`. Not yet tried on a real board.

**No turning back at a via** (`-Dwe.pairs.noTurnBack`, a candidate): `Context.commit` refuses a prized net's
plan that turns by more than 120 degrees at a new via (the ways in and out seen from gates 0.5 mm off), and
`Paths.place` plans again with that via point struck. Mainboard, nine pairs alone, one run: 12/23 against 14;
MPU_PCIE_CLK no longer turns back but its spread vias then meet other copper, ETH_TRD3 and ETH_TRD0 open. One
run says little (the order of the routing moves): left off until perturbed runs.

**FPDI_CLK (ulx3s)** is the too-short case again: its balls A17/B18 and its coupling capacitors C44/C45 stand
2 mm apart at U1's edge; with the ports now facing the other end, no place is left between the two. It joins
/usb/FTD and /usb/FPD in the question for the user (`state.md`). Tests 277.

The swap on the mainboard's nine pairs: as first written (swap wherever the ends then face each other better)
it swapped ETH_TRD3 at J1603 (laid 97 %) and, wrongly reported, three pairs "at U1" (a port end's P is its port
pad, of a lead net: the report now looks for N's net on an end's P), 10/23. A swap is a netlist change the
user has to make, so now only where without it an end faces away from the other end (the points 2 mm out no
nearer than the two middles) and with it neither does: on these nine pairs never, the SES byte-identical to the
run without the switch. That run, the code as it stands (the ports facing the other end): **13/23**, laid
MPU_PCIE_RX (96 % coupled, 2 via pairs, skew 0.080 untuned), ETH_TRD1, ETH_TRD2 (96 %, tuned), PCIE_REFCLK
(42 %, tuned), PCIE_FPGA_TX with a ball not reached; open PCIE_MPU_TX, ETH_TRD3, ETH_TRD0 ("routed as a pair,
open": a connection of the wide net left open), MPU_PCIE_CLK (its spread vias meet other copper).

**The whole ulx3s with pairs** (jar of 12f0cd8 plus the tree of the morning, `-Xmx5g`, 2 workers, 59 min):
**413/464** (412 with the ports jar, 423/463 without pairs), 507 vias, SES measure OK. Laid: FPDI_D2, D1, D0,
the four GPDI pairs (skew 0.000 to 0.035 but FPDI_D1, 2.124 and not tuned); USB_FPGA_D laid with 4 pads not
reached; open: FPDI_CLK (no port place, too short), USB_FPGA_PULL_D (ends 15 mm apart), /usb/FTD and /usb/FPD
(too short), USB_FTDI_D ("its vias, set apart where it turns, come too near other copper", laid and tuned in
the subset). KiCad: 25 clearance and 7 shorting errors, every one a no-net polygon of a footprint (RP1-RP3,
D9, D51, D52: the board's own, as before) against a power trace or its own pad: none from a pair. KiCad's
pairs measure: 8 pairs, coupled 67 % of the length, together 93 %, skew median 0.01, most 2.12 (FPDI_D1).

**Open at the Ethernet jack J1601** (mainboard pairs alone). J1601's pins are 1.524 mm round (pin 1 square) in
three rows 2.54 mm apart, at 2.032 mm in a row: between rows 1 and 2 there is 1.016 mm, exactly a wide pair
trace (0.616) and its clearance on both sides; between rows 2 and 3 (1.8 mm pins) 0.88, too little. ETH_TRD2
and TRD1 (pins 2/3, 4/5 in row 1) start direct, facing out of the jack, and are laid. ETH_TRD3 (8/9, row 2)
is fanned in to a place between rows 2 and 3, facing down through the wide gap of row 3: its wide connection is
open, "it has room by the count of the gaps, but its trace broke a rule there: clearance (0.458 mm where 0.508
is asked), with pad J1601-1"; PCIE_MPU_TX the same 0.458/0.508 against RN1405-1. ETH_TRD0 (10/11) faces into
the gap between pins 15 and 16 of row 3 (0.74 mm): "no room in 6 gaps". Not `wideNarrow` (with it the same).
The end's pad holds both pins, the leads and the meeting rectangle, but its edges behind the anchor are walls
(`PlanarMap`), so the trace cannot leave from the pins. What breaks at pin 1, 0.05 mm short in both places, is
not found yet (the wide net's copper is gone once it is open: a picture needs a tool that keeps it). A fan-in
place should also be judged by whether the wide trace can get out from it (TRD0).

The 0.05 is the difference of the mainboard's two clearances (kicad_default 0.15, DiffPair-100 0.2). Two
things looked at: (1) a test board with those two clearances and a gap that takes the wide trace only at 0.15
(`aPairKeepsItsClassClearanceNotTheBoards`): the pair is left open, nothing laid too near; (2) the nets the
join makes were of no class and nameless to the custom rules (`Locals` keeps its own class and name maps; the
mainboard's rules name DiffPair-100 in the U1 escape area and at the pins): now of their pair's class and name
(`pairs.locals`, on with pairs). Mainboard pairs alone with it: byte-identical SES. So neither is the cause.

**The fan-in's way out** (`pairs.fanExit`, 1.0): a fan-in place must have the way free a wide trace's width
ahead (was half): ETH_TRD0's place faced pin 16 of the jack's third row 0.85 mm ahead. Mainboard pairs alone:
14/23 (13); MPU_PCIE_RX now tuned (skew 0.000), ETH_TRD0 past the row but open at the next obstacle.

**The 0.05 short is not the pairs'.** The violation's point (a debug print in `Diagnosis`; `Router.whole`
copies a violation without its pad, so the note names the nearest copper) is 0.23 mm from J1601-1's corner:
the pad is right. Routed from the DSN alone (no KiCad files) the nine pairs: no rule broken, 15/25, ETH_TRD3
and TRD0 laid (97, 98 %). With the board and project files but no `.kicad_dru`: 9/23 and the same 0.05 short
for ordinary nets of the 0.2 classes too (/power/EXT_IN against R41-2, C52-2, U10-1; a ball's lead against
U6-5; 0.2935 where 0.3435). Every pad met belongs to a net `RouteSome` takes off (its pads become net -1), so it
may be the subset tool's: to see on the whole board (`mainboard-pairs0`). Tests for both clearances
(`aPairKeepsItsClassClearanceNotTheBoards`, `aPairKeepsAHolesClearance`): left open as they should be.

## 2026-12-04, morning: the whole mainboard with pairs, and copper laid outside the rules

`mainboard-pairs0` (01d6bbe, `-Dwe.pairs=true`, `--heat 4`, `-Xmx8g`, 4:17, 9.6 GB resident): **1207/1253**
connections (the controls `mainboard-d30..d32` without pairs: 1217, 1217, 1214 of 1243; the join changes the
count). Laid: PCIE_REFCLK (port at one end, tuned 0.000, 39 % coupled), ETH_TRD2 (tuned, 97 %), ETH_TRD1 (97 %,
skew 0.144 of 0.15), PCIE_FPGA_TX (a ball not reached). Open: MPU_PCIE_CLK and MPU_PCIE_RX (spread vias too
near other copper), PCIE_MPU_TX and ETH_TRD0 (open), ETH_TRD3 (its sides 0.1525 apart). 16 connections "broke a
rule" (the controls 14, 22, 23): the 0.05 short of the subset is not seen on the whole board as such.

**KiCad: 52 clearance errors** (the controls: none), every one on PCIE_REFCLK and PCIE_FPGA_TX, the two laid from
a port: P to N of REFCLK 0.151 where the class asks 0.2 (B.Cu, at the U1 end), REFCLK_P to PCIE_FPGA_TX_P
0.15-0.19, REFCLK_P to the GND pads of C1555 and C1539 under U1 at 0.131 where "U1 ball field clearance" asks
0.15, REFCLK_N to C40/C41 (GND, on the back) at 0.16. KiCad's pairs measure: 4 pairs, 86 % coupled.

A scratch check that asks the router's own local rules (`tools/src/.../bench/LocalCheck.java`: each segment of
the session against the pads and the other traces, `Rules.pair` at its place) finds the same gaps short: the
router laid copper its own rules forbid. Two causes:

- **A lead routed narrow, drawn wide.** `Router.neck` narrows inside U1 (to 0.165) the nets with a pad there;
  after the join those are the lead nets of a port, not P and N. The lead was routed at 0.165, handed back to
  P and written at P's width, 0.205: 0.02 a side short, exactly the 0.131 against 0.151. Now the result keeps
  for each lead's wire the net it was routed as (`RoutingResult.widthNet`, `Ses.Routed.widthNet`), and the
  session writes it at that net's widths, place by place (necked, or narrowed by `Router.reach`, as routed).
- **P and N measured at the lead's width.** `laidBadly` held the two sides of a piece apart by the narrowest
  lead's width plus the clearance over the whole piece, but only the leads are drawn that narrow: the rest is
  at the pair's width. Now each side as it is drawn (`drawn`: the leads at theirs, the rest at the pair's).
- Also: no local rule changes a wide net's width any more (`Rules.fixedWidth`, honoured by `Locals.width` and
  its signature, and skipped by `Router.reach`). Since `pairs.locals` the "Diff pairs at full width" rule had
  made the wide net 0.2 inside U1 (the neck 0.165, raised to the rule's minimum) where it is 0.614 of copper.
  The wide traces of the subset run kept every clearance either way (a debug print): a fault waiting, not the
  one seen.

The pairs alone with all three (`RouteSome`, `mb18.nets`): 14/23; the 0.15-rule shorts gone (PCIE_MPU_TX's port
lead through the ball field, 63 segments at 0.131 against U1-A13 and the like). What `LocalCheck` still finds
there is against pads the subset tool takes off (net -1, held at 0.15): C40, C43. Tests: 279, all passing. The
whole board again: `mainboard-pairs1`.

**The custom rules did not know a pair's nets.** `PairCheck` (below) caught on the pairs alone what the two
fixes left: PCIE_REFCLK_P's port lead on B.Cu 0.151 from C40 (GND, on the back, in the U1 escape area) where
the rules ask 0.2. The rules' own answer for P there is 0.201 (`RuleProbe`, a scratch tool beside
`LocalCheck`), for its lead net 0.151: the conditions of the custom rules are compiled once, when the board is
read, and read classes and names from that `Locals`; the join gives a pair's nets their class in the copy the
routing uses. So to the rules every lead and wide net was of no class, and "U1 escape area clearance" (0.15 for
every net but DiffPair-100) held for them. That is also why `pairs.locals` changed nothing. A condition now
takes the `Locals` it is asked in (`Locals.Cond.eval(l, a, b)`). Without pairs, byte-identical: the mainboard's
18 pair nets as single nets (`RouteSome`, 19/23 either way). Test: `aNetMadeAfterTheRulesIsOfTheClassItIsGiven`.

**The last word, `PairCheck`** (`pairs.check`, on): before a pair is kept, its copper as the session will draw
it (the sides by their parts, the leads at their widths, the vias, the port leads as their lead nets were
routed) against the pads, vias and every other trace by `Rules.pair` where each stretch is; a pair that breaks
one is left open and reported ("its copper comes 0.1510 mm from pad C40-1 where the rules ask 0.2000"). On the
pairs alone, before the condition fix, it left PCIE_REFCLK open (12/23); after it, nothing to catch. Tests:
`PairCheckTest` (2). A lead net's wire without a trace no longer counts as one of the pair's (it crashed the
tune once the pairs were laid differently).

The pairs alone with everything (e8027ad): **15/23**, `LocalCheck` nothing short. Laid: MPU_PCIE_CLK (2 via
pairs, tuned, 94 % coupled; before open at its spread vias), PCIE_MPU_TX (port, 2 via pairs, tuned, 94 %; before
54 % with a ball not reached), PCIE_REFCLK (44 %, tuned), ETH_TRD2 and TRD1 (96 %, tuned), PCIE_FPGA_TX (a ball
not reached). Open: MPU_PCIE_RX (open; was laid), ETH_TRD3 and TRD0 ("P and N would cross at an end"). Tests:
282, all passing. The whole board: `mainboard-pairs2` (`mainboard-pairs1`, on the jar before the condition
fix, stopped after 30 minutes).

**ETH_TRD3 and TRD0, "P and N would cross at an end"** (the pairs alone, e8027ad, with `-Dwe.pairs.debug`, which
now prints the ends and the route there): at the jack's end, fanned in, facing down (0.38, -0.92), the drawn
route goes from the anchor straight back up over the end's own pins and leads (43.11,-75.26 to 46.86,-72.71)
and round. The map walls the end pad behind its anchor (`PlanarMap`, a pad with `facing`), so the route leaves
by the front; but the drawing (`Relax`) lets a trace run over copper of its own net, and the end pad is the
wide net's: pulled tight, the trace cuts back across it. To do: in the drawing, an end of a pair is not the
wide net's to run over except at its front. Both pairs were open before as well.

The cut back is `Relax.mergePressedEnds`: a wire end pressed against a corner of its pad's keep-off ring loses
that corner and runs from the pad straight to its next vertex, "over its own pad". A pair's end pad holds its
pins and leads behind the anchor; a wire end on a pad with a facing is now left as it is. The pairs alone:
**17/23** (15), ETH_TRD0 laid (96 % coupled, tuned); ETH_TRD3 now "its two sides come 0.0799 mm apart" at a
sharp turn by its via near the module; `LocalCheck` nothing short. Only pads with a facing (a pair's ends) are
touched: without pairs nothing changes. Tests: 282, all passing.

ETH_TRD3's sides at its via by the module (a turn of about 115 degrees: in along (0.96, -0.27), out along
(-0.17, 0.98)): tried, the vias set farther apart (1.25 to 2 times, as for a side near the other net's via)
also where the two sides come too near each other: 0.0799 -> 0.1273 mm, 0.203 asked; still open. Taken out.

MPU_PCIE_RX, laid before the condition fix, is now "routed as a pair, open": its wide connection "broke a rule
there: clearance (0.4689 mm where 0.508 is asked), with pad RN1401-8" (0.307 half the wide trace + 0.201). Now
of DiffPair-100 to the rules, the wide net may come to 0.1 inside the NECK_ areas; the check after the
routing asks 0.2 of it where it is not. A planning place and a checked stretch at an area's edge that see
different rules: the same kind as the 0.05 shorts of the subset and, likely, part of the 14 to 23 connections
of the mainboard controls that "broke a rule". Not the pairs' own; to look at with T18.

The whole ulx3s with pairs, jar of be96b8a and of 0c2db66 (the custom-rules fix, `PairCheck`, the end not
pulled across): **413/464, SES byte-identical** to the run of the morning (2 workers, `-Xmx5g`, 52 to 54 min).
ulx3s has no custom rules, the check finds nothing, and no end's wire there was pressed straight.

**The whole mainboard with pairs, `mainboard-pairs2`** (e8027ad: the custom rules see a pair's nets, `PairCheck`;
`--heat 4`, `-Xmx8g`, 4:01): **1205/1243** (pairs0 1207/1253), KiCad **no clearance error** (pairs0: 52), 36 of
2358 open (44), 3 skew errors (2). Pairs: MPU_PCIE_CLK, PCIE_MPU_TX, PCIE_REFCLK, ETH_TRD1 laid and tuned;
PCIE_FPGA_TX a pad not reached; MPU_PCIE_RX and ETH_TRD3 open; ETH_TRD2 and TRD0 "no trace can leave an end of
it" (the whole board: their ends crowded). KiCad's pairs line: 5 pairs, coupled median 95 %.

The skew errors: PCIE_FPGA_TX (not reached, so not tuned: 1.26 mm) and two pairs we tuned to 0.000:
PCIE_MPU_TX 0.394 mm, ETH_TRD1 0.459 mm. KiCad's length (`LENGTH_DELAY_CALCULATION`, master, read for this):
the segments of a layer chained where exactly two ends meet; a chain that ends inside a via of its net
(anywhere in it) or at a pad's position counts from that centre straight to where it leaves the copper; a
via its height through the stackup (here F.Cu to B.Cu 1.5862: the dielectrics, the inner copper, both outer
coppers' halves); the pad-to-die length on top. Emulated in Python (`scratchpad/kl/klen.py`, pcbnew 10.0.8)
it gives KiCad's four lengths to the micrometre (71.1124, 71.5064, 75.4389, 75.8978). Where a side meets its
via it first runs about 0.18 mm inside the via, then turns: ETH_TRD1_P (95.97, 78.30) -> (95.86, 78.44) ->
(103.71, 78.25). Straightened, the outer side of the turn loses up to 0.25 mm a via end, the inner 0.02.
Pad-to-die lengths (J1604 3.71/3.72) and the in-pad parts here are nearly equal.

Now `CadLength` measures a side as KiCad does (chains, the clipping in own vias and pads; no via heights or
pad-to-die, equal or unknown), for the tuning and for the pairs report. The pairs alone again (`w13`): the same
pairs laid, 17/23; KiCad on that session: skew errors 2 -> 1 (ETH_TRD1 0.154 gone; PCIE_FPGA_TX, not
reached, stays). Tests 284.

Seen with it: PCIE_MPU_TX_P at U1-B8 has a dangling track (subset 1.5 mm, whole board 0.42; KiCad
`track_dangling`). The routed lead from the ball runs B8 -> (146,138) -> (146,136.5), the port; the side's
lead comes in from the pair and ends on its middle, (146.086, 137.568), so the piece to the port dangles. N
(A8) is joined at its port as meant. To look at.

The dangling track: the routing's own. U1-B8 (second row) gets a way out (`Breakout`) into the channel to its
left, x = 146 between A7 and A8, out to (146, 136.5); A8 (outer row) one straight out at x = 146.5. The port
put P (B8's net) on the right of N. The lead from P's port cannot cross N's, so it goes round A8, between the
rows, and joins B8's way out from the side, on its stub, at (146.086, 137.568). `Router` keeps a way out
whole when a trace ends on its stub (`used.contains(b.stub())`), so 1.07 mm of it led nowhere. Now
(`-Dwe.cutBones`, on) a way out joined on its stub and not at its end is drawn only as far as the farthest
trace meets it (a dog-bone keeps its stub: its via stays). The pairs alone (`w16`): the same 17/23;
PCIE_MPU_TX tuned, coupled 95 %; KiCad: its dangling track gone, no skew error on it; left: PCIE_FPGA_TX's
(a pad not reached).

Not to do instead: choosing the port's P/N order. It is the pair's (`sigma`, one for both ends), and the other
end, the connector's pads J1604-122/124, fixes it; at U1 the balls' ways out have it the other way, so one lead
must go round the other (or the two swap: `pairs.swap`, at a connector only).
The bench (the nine boards of `boards/`, old jar 2930652 against the new, without pairs): all nine SES
byte-identical. Tests 286.

ETH_TRD3, "its two sides come 0.0799 mm apart": a turn back at its via. The via pair's axis is the bisector of
the two ways' normals (`split`); it stands about 10 degrees off the way in on this layer (P's via at
(110.41, -89.33), N's at (110.10, -88.48), the way in along (0.17, -0.985)), so the route turns about 160
degrees there; N's side leaves its via backwards 0.31 mm and P's passes beside it. `-Dwe.pairs.noTurnBack`
on the pairs alone (f6dc22f's jar): SES byte-identical to without, 17/23: the plan's gates 0.5 mm from the
via (`Context.turnsBack`) do not show the turn the drawing makes. To look at: judge the turn by the drawn
route, or farther gates.
Tried: `noTurnBack` with the gates judged 1.0 and 1.5 mm from the via (not 0.5): the pairs alone 15/23 both
(17), MPU_PCIE_CLK open, MPU_PCIE_RX "its vias, set apart where it turns, come too near other copper", ETH_TRD3
unchanged. Taken out.

## 2026-12-04, evening: the whole mainboard with `CadLength` and `cutBones` (`mainboard-pairs3`)

`mainboard-pairs3` (f6dc22f: `CadLength` and `cutBones`; `-Dwe.pairs`, `--heat 4`, `-Xmx8g`, 3:15 beside
the night's runs, RSS 9.5 GB): **1205/1243**, as pairs2, the same connections open with the same causes.
KiCad: **skew errors 3 -> 1**, no other error; 36 of 2358 open (36). PCIE_MPU_TX and ETH_TRD1, tuned, now within
KiCad's limit (pairs2: 0.394 and 0.459 mm). The error left is PCIE_FPGA_TX's (1.28 mm): a pad not reached, so
not tuned. Pairs as in pairs2: MPU_PCIE_CLK, PCIE_MPU_TX, PCIE_REFCLK, ETH_TRD1 laid and tuned (coupled 95, 96,
43, 97 %); PCIE_FPGA_TX a pad not reached; MPU_PCIE_RX and ETH_TRD3 open; ETH_TRD2 and TRD0 "no trace can
leave an end of it".

The pairs line of `pairs.py` (skew median 0.38 mm, pairs2 0.00) sums the segments plainly; KiCad's DRC is the
measure that counts, and it now agrees with the router's report.

Dangling tracks (KiCad warnings, 11 as in pairs2): on the pairs PCIE_MPU_TX_P (146, 136.92) and PCIE_FPGA_TX_P
(143, 136.92) one of 0.4241 mm each. The same 0.4241 mm tail, at U1's outer rows, is in every run without pairs
too (d30: USB_UART_RXD, DRV_EN_S4; d31: FPGA_ALIVE, SB15, FPGA-TS2-L; j0: four): not the pairs'. Each is
the way out of a ball whose connection stayed open (d30 USB_UART_RXD: "U8-20 -> U1-B21: no room in 8 gaps"),
kept whole; KiCad flags its last piece, (160, 136.92) to (160, 136.5). A start for finishing by hand, not a fault.

## 2026-12-04, evening: a pair's vias where it turns (25a93c2)

The pairs alone (`mb18.nets`, `RouteSome`, 2.5 min a run) after `mainboard-pairs3`:

| Run | What | Result |
|---|---|---|
| w16 (f6dc22f) | as committed | 17/23; ETH_TRD3 "sides 0.0799 apart", MPU_PCIE_RX open |
| w20 | the via axis judged 0.8 mm along each piece | 17/23; ETH_TRD3 now fails at its 115 degree turn ("sides 0.1938 apart") |
| w21 | + vias spread also for sides too near | 17/23; ETH_TRD3 "vias set apart come too near other copper" (taken out again) |
| w23 | + `noTurnBack` judged by the taut string, at 90 degrees | 17/23; MPU_PCIE_RX laid (94 %), PCIE_MPU_TX lost ("vias set apart") |
| w28 | + the outer side bent round the other via (`wrap`) | **19/23**; MPU_PCIE_CLK 96 %, MPU_PCIE_RX 97 %, PCIE_MPU_TX 96 %, all tuned; ETH_TRD3 open |
| w29 | w28 without `noTurnBack` | 17/23; MPU_PCIE_RX open, ETH_TRD3 "sides 0.1912 apart" |
| s-*1, s-*2 | seeds 1 and 2, old against w28 | 17 and 19 on both seeds, the same pairs |

**The axis.** ETH_TRD3's sides came 0.0799 mm apart not from a turn back of the route: the route ran nearly
straight through the via (the plan's gates: cos 0.94). The drawn wide line ended at the via in an arc 1 um long
(Relax), and the via pair's axis, the bisector of the two pieces' normals at the via, was taken from those 1 um
segments: it came out along the way, N's via 0.31 mm ahead, N's side turning back to it. Now the normals are
taken from the point 0.8 mm along each piece (`viaHalf + viaD`).

**Turns.** With the axis right, ETH_TRD3 failed where its route really turns, 115 degrees (in from the west, out
north). The vias' spacing (`viaHalf`) is made for turns up to a quarter; past that the inner via stands behind
the turn and the outer side passes it. `noTurnBack` did not see it: it judged the way by the middle of the
first gate 0.5 mm away, and a long gate's middle lay 5 mm south of where the route crosses it. Now the way in and
out is the string pulled taut through the route's gates from the via (a funnel; a corner nearer than 0.5 mm
is passed), and the limit is a quarter (cos 0), not 120 degrees. On: ETH_TRD3 finds no route without such a
turn and is open (it was open before as well, laid badly).

**The outer side.** At PCIE_MPU_TX's 62 degree turn (the route `noTurnBack` gave it) the outer side passed the
inner via 0.013 mm too near: `viaHalf` keeps that clear only to about 53 degrees; spreading the vias put them
into other copper. Now a side that passes the other net's via of its turn is bent round it at the clearance
(`wrapped`: the tangent polygon of a circle the via's 16-gon reach plus half the width plus the clearance).
First tried against the via's circle: 0.0001 too near the 16-gon (`Pad.circlePolygon` is drawn round the
circle, 2 % out).

**Teardrops.** KiCad on w28: skew errors 2: PCIE_FPGA_TX (not reached) and PCIE_REFCLK 0.857 mm, which the
router had tuned to 0.000. The difference was teardrops: the leads of a pair from its port are routed as nets
of their own and got teardrops at their vias, which the SES carries as fans of tracks and KiCad counts in the
length (P 5 of them, N 6; `klen.py`: raw P 42.19 N 42.78). The pair's sides already got none. Now a laid pair's
leads keep none either (w30, KiCad: 1 skew error, PCIE_FPGA_TX; no other error; 8 pairs coupled median 95 %).

ulx3s, its 13 pairs alone, f6dc22f against w28's jar with `noTurnBack`: the same 26/36, the same pairs laid. Tests 288.
Without pairs nothing of this acts (`board.prized` is only filled by `PairNets`).

PCIE_FPGA_TX, "1 of its pads not reached": the pair starts at a port in front of U1-A4 (N, outer row) and B4 (P,
second row), 1.75 mm out. P's port pad is closed in: the wide end's rectangle one clearance in front of it,
N's port one clearance beside it; B4's way out runs up the channel between A4 and A5 and ends 0.3 mm from P's
port, inside the rectangle corner's clearance; the lead's search finds every gap round the port too narrow
("U1-B4' -> U1-B4: no way at all"). Tried: every port farther out (`portOut` 0.5 and 1.0 mm): PCIE_FPGA_TX laid
in full and tuned (72 and 80 %), but 14/23 against 19 (MPU_PCIE_CLK and RX open, ETH_TRD2's moved port has P and
N cross). Taken out. A port would have to leave its leads a way in from where their balls' ways out end.
The ports, by the debug line (it now names the port pads and where they stand): P's (U1-B4') at (142.70, -136.55),
N's (U1-A4') at (142.30, -136.55), right as the sides are drawn; B4's way out up the channel to the right of A4,
ending 0.3 mm from P's port; N's lead from A4 up to the left. On the drawn copper nothing lies between P's port
and B4's way out, yet the pairs alone say "U1-B4' -> U1-B4: no way but across other traces; 1 trace in the way"
(the whole board: "no way at all"). What the search sees there is still to find (the topology at the port,
not the drawing).

The whole ulx3s with pairs on 25a93c2 (`u10`, `-Xmx5g`, `--workers 2`, 48 min): **412/464** (u9, before
`CadLength` and the vias at a turn: 413), 8 pairs laid as before. FPDI_D0 not tuned this time ("no room beside
the shorter trace", 2.456 mm; u9: FPDI_D1), USB_FTDI_D "P and N would cross at an end" (u9: its vias set apart
came too near other copper). KiCad (with the board named: without it `kicad_check.sh` takes the mainboard): no
clearance, shorting or width error on a pair's net; clearance 26, shorting 5 (the night's ulx3s runs without
pairs: 20 to 27, 4 to 8); skew 1 (FPDI_D0); the solder-mask bridges are the footprints' own. Pairs line: 8 pairs,
coupled 67 % of the length.

## 2026-12-04, night: the whole mainboard on 25a93c2 (`mainboard-pairs4`)

`mainboard-pairs4` (25a93c2's tree, `-Dwe.pairs`, `--heat 4`, `-Xmx8g`, 3:12, RSS 9.4 GB): **1206/1243**
(pairs3: 1205). KiCad: 1 skew error (PCIE_FPGA_TX, a pad not reached, 1.24 mm), no other error; 36 of 2358
open (36). Pairs laid and tuned: MPU_PCIE_CLK (95 %), PCIE_REFCLK (40 %), ETH_TRD1 (96 %, now on F.Cu alone,
pairs3 with a via pair); PCIE_FPGA_TX a pad not reached as before; ETH_TRD2/TRD0 "no trace can leave an end";
MPU_PCIE_RX and ETH_TRD3 open as before. **PCIE_MPU_TX open** (pairs3: laid with 2 via pairs, 96 %): its wide
net "J1604-122/J1604-124 -> U1-B8/U1-A8: no way but across other traces; no room in 1 gap (F.Cu, between the
plane via of U1-A10 and its port); 5 traces in the way", its two leads open with it. A routing loss, not a
laying one: pairs3's route through its two vias turned little (the SES: through the first nearly straight, the
second gently), so the quarter-turn limit did not forbid it; the board's other nets took the gap before the
port this time. The open single nets differ in 20 of 30 from pairs3 (the usual run-to-run motion, `mainboard
run noise`). One run each: the whole board says no more than "no worse"; the pairs alone (19/23, three seeds)
are the measure of the change.

## 2026-12-04, night: PCIE_FPGA_TX's lead, the port and the way out as one piece (`joinNear`)

The open lead "U1-B4' -> U1-B4: no way but across other traces; 1 trace in the way": the open note now names
the traces in the way (up to three; `Cli.whyNote`): "a trace of PCIE_FPGA_TX_N (to b)", N's lead. The gates
round the two ends (`RouteSome -Dround=`): P's port (142.70, -136.55) has gates only down to A4's grown
copper; B4's way-out end (143.0, -136.5, the pad `U1-B4>` that stands for the ball) only up and right, to
the open space past the rectangle's corner and to the GND balls. The two are 0.30 mm apart: their copper as
the map grows it (half a trace and the clearance) overlaps, and with A4, the way out up the channel and the
pair's rectangle it is one hole in the free space, with no gate between port and way-out end. The way from
the port into the pocket under it leads round A4's left only, across N's lead from A4 to its port. In the
drawing nothing lies between: a straight 0.3 mm piece keeps the clearance (0.236 mm from the rectangle's
corner, which the sides replace anyway).

The port is placed before the ways out are made (`portIn` sees the balls, not where B4's way out will end),
so the place cannot be judged there; tried before: every port farther out (`portOut`), which lost three
other pairs. Now (`pairs.joinNear`, on with pairs) after the routing, for a laid pair, each open lead whose
two ends lie within 1 mm is joined by a straight piece when it keeps the clearance from all other copper as it
stands (`PairTune.clear`, the class clearance, stricter than the 0.1 mm in NECK_U1) and from the other side
of the pair as it will be drawn; drawn as its lead net (necked as that one). The piece then counts in the
lengths, and the pair is tuned.

The pairs alone (`mb18.nets`): **20/23 on seeds 0, 1 and 2** (19 before): PCIE_FPGA_TX laid in full and
tuned (74 %). KiCad (w37): **no error** (w30: the one skew error, PCIE_FPGA_TX), the two dangling tracks
gone. ulx3s's 13 pairs alone: SES byte-identical (26/36). Without pairs nothing of this acts.

## 2026-12-05, night: ETH_TRD2/TRD0 with the plane vias; a side's start at a via; meanders off own pads; whole ways out

**The subset with the plane vias.** On the whole mainboard ETH_TRD2 and TRD0 are "not routed: no trace can
leave an end of it", on the pairs alone (`mb18.nets`) laid. The difference: `RouteSome` makes no vias to the
planes unless `-Dfanout=true`. With them (f1, 81ae528) the subset reproduces it in 3 minutes: 32/39, both
pairs out, their fanned ends at J1603 (J1603-11/9, J1603-12/10, a 0.4 mm connector among ground pins)
"buried": the vias placed for the ground pins (`Fanout.before`, on the empty board, after the pair ends
are made) stand in front of the ends, no gate of theirs open.

1. **The plane vias keep out of a pair end's way out** (`pairs.keepExits`, on; `Fanout.pairExits`): each
   pair end (a pad facing one way, its anchor where the wide trace starts) gives `Fanout.before` the wide
   trace's copper from the anchor on, its width long, as copper of the pair's net to keep clear of. f2:
   **34/39**, ETH_TRD2 and TRD0 laid; but ETH_TRD1 now "its two sides come 0.1887 mm apart" (seeds 1, 2 the
   same: 34 against 32). All plane pads still found a place (697 vias, 0 left, as before).
2. **A side's start at a via** (`pairs.trimVia`, on): ETH_TRD1's new route turns 70 degrees at a via;
   the piece's centre line leaves the via in a relaxed arc 3 um long heading north-east before it runs north,
   and the sides' first points are offset from that arc's direction: N's side starts rotated and comes back
   round, 0.011 mm too near P's. The same slip as the via axis (25a93c2), now in the offset itself. Now the
   points of a piece within the via's radius of a via end are dropped (`trimmed`): from the centre straight
   to the first point outside, which KiCad measures so anyway. g0/g1/g2 (seeds 0, 1, 2, plane vias):
   **36/39** each, 8 of 9 pairs laid (only ETH_TRD3 open); without plane vias 20/23 as before.
3. **Meanders off own copper**: KiCad on g0: one skew error, ETH_TRD0 0.307 mm (the router: tuned, 0.000).
   `klen.py`: at J1601-10 (a through-hole pad 1.524 mm across) N's meander starts at the pad, its first
   bump inside the pad (points 0.41 and 0.62 mm from the centre): KiCad counts the pad end straight from its
   centre, so the bump's length is lost. Now a meander's bumps may not touch the net's own pads or vias
   (`PairTune.onOwn`). h0: **KiCad no error**; w39 (no plane vias): no error.
4. **A way out its routes join only at the ball** (h0: PCIE_MPU_TX_P's U1-B8 way out, 1.5 mm up the channel,
   dangling; the lead from the port runs straight onto the ball): `cutAt` kept it whole when the farthest join
   was at its start. Now such a way out is left out (`cutBones.whole`, on). Acts on any net: the bench boards
   byte-identical.

Bench (9 boards, 81ae528 against all four): byte-identical. ulx3s's pairs alone: 26/36, the same report;
SES differs (a meander placed elsewhere: pair length 128 -> 127 mm a net), KiCad the same counts, no skew
error. Tests 290.

## 2026-12-05, early morning: the whole mainboard on 4f62b3e (`mainboard-pairs5`)

`mainboard-pairs5` (4f62b3e's tree, `-Dwe.pairs`, `--heat 4`, `-Xmx8g`, 3:49, RSS 9.5 GB): **1216/1243**
(pairs4: 1206), per variant 300 (272; the control `d30`, no pairs: 251). **KiCad 26 of 2358 open** (pairs4 36,
the control `d30` 25), one error: `skew_out_of_range`, ETH_TRD2 (the Ethernet rule, 0.15 mm), the pair the
router reports "not tuned: no room beside the shorter trace for its meander" (P 74.282, N 74.477 mm). No other
error; 12 dangling tracks and 8 dangling vias, the ways out and dog-bones of open single nets, as in every run.
KiCad's pair measure: 7 pairs, coupled 90 % of the length, together 95 %, skew median 0.06 mm, most 0.69.

**7 of 9 pairs laid** (pairs4: 4), 6 of them tuned to 0.000: MPU_PCIE_CLK (96 %), **MPU_PCIE_RX** (96 %, open
in every run before), PCIE_FPGA_TX (76 %, `joinNear`: KiCad no longer finds it short), PCIE_REFCLK (43 %),
ETH_TRD1 (97 %), **ETH_TRD0** (96 %, with its via pair: `keepExits`), **ETH_TRD2** (laid, not tuned). Open:

- PCIE_MPU_TX: "J1604-122/J1604-124 -> U1-B8/U1-A8: no way but across other traces; 12 traces in the way"
  (MPU_PCIE_WAKE, DBG3, LED3, the other pairs...): as in pairs4, a routing loss to the board's other nets.
- ETH_TRD3: "no room in 3 gaps on its way (the first on F.Cu between pad J1603-3/J1603-5 and pad J1603-2);
  a trace of ETH_TRD1 (pair) in the way". On the subset it failed for the sharp turn at its via; here the
  neighbouring pair took the gap first.

So the changes of the night carry over from the subset to the whole board: the plane vias no longer bury the
J1603 ends, and KiCad's open count comes back to the control's (25) where pairs4 cost 11. Still one run;
what is left for the pairs is the two lost to the board's other nets (an order or a cost: a pair counts more
than a net, the user's decision, and is not yet routed first) and ETH_TRD2's meander room.

## 2026-12-05, morning: pairs routed first (`pairs.first`, off), the whole mainboard (`mainboard-pairs6`)

What is left open of the pairs on the whole board is lost to its other nets, and a pair "counts more than a
single net" (the user). So far that was only the order of ripping in legalising (`Board.prized`). Now
`-Dwe.pairs.first` places a prized net's connection before the others in the first commit (`Commit`, ahead of
the regret order), in each negotiation round's reroute and in the fill (`Ripup.prizedFirst`). Without pairs
nothing changes: the bench (9 boards, against 4f62b3e) byte-identical; the pairs subset with plane vias
36/39 on three seeds as before (other SES: the leads are not prized).

`mainboard-pairs6` (4f62b3e + this, on, `--heat 4`, 3:03): **1209/1243** (pairs5 1216), KiCad **33 open**
(26), one skew error. Pairs laid: MPU_PCIE_CLK, **PCIE_MPU_TX** (laid again, 2 via pairs, tuned), PCIE_FPGA_TX,
ETH_TRD0, all tuned; PCIE_REFCLK one pad not reached (a lead); MPU_PCIE_RX and ETH_TRD3 open; **ETH_TRD1 and
ETH_TRD2 "P and N would cross at an end"** (laid in pairs5). 4 of 9 laid in full against 7. One run each, and
the board moves run to run, but no sign of a gain: left off (a candidate).

## 2026-12-05, morning: Glasgow with pairs, the first time (`night4/after.sh`: `glasgow-p0`, `-q0`, 4474f68)

Glasgow (29 pairs by name: 16 LVDS `Z0..Z15` at U8, the FPGA, `/ADC/A1..A4`, `A1raw..A4raw`, `/USB`, the four
banks' `Vin+`/`Vin-`), seed 0, `--heat 8`, 16 GB, side by side:

| Run | Routed | Per variant | KiCad open of 1959 | Wall |
|---|---|---|---|---|
| `glasgow-q0` (no pairs) | 1300 / 1330 | 314 | 31 in 27 nets | 3:01 |
| `glasgow-p0` (`-Dwe.pairs`) | **1216 / 1333** | 619 | **118 in 82 nets** | 3:28 |

(`q0` is `glasgow-d40` variant for variant: 1300, the same per-variant counts.) Pairs laid: 2 (Z12 tuned, Z6 not
tuned: no room for its meander), 3 more with a pad not reached (Z10, Z8, Z2), **17 "routed as a pair, open"**
(their wide net not routed), Z0 "no trace can leave an end", A1 and A4 not pairs (ends 9.9 mm apart), the four
`raw` nets "no two ends" (3 pads each). KiCad: 5 pairs measured, coupled 63 %.

And the pairs cost the board's other nets: 108 connections open, **53 of them at U8** (without pairs 30, 23 at
U8); the ways out laid at U8 75 of 82 (88 of 88), its dog-bones 116 of 157 (133 of 163). The first suspicion
is the ports and pair ends placed at U8 before the ways out are made (`PairNets.join`, then `Fanout`/`Breakout`):
16 LVDS pairs in one ball grid take the room the escape needs. To look at next: a subset of U8's
pairs alone, and the escape with and without the pair ends.

## 2026-12-05, morning: CPArti with pairs, and a left-out pair's pads lost their class's clearance

CPArti (two pairs by name, both `/USB/USB_D`: the USB-C connector J1 has D+/D- twice, A6/A7 and B6/B7, and
U23), seed 0, `--heat 4`, 8 GB, side by side (`night4/after.sh`, 4474f68):

| Run | Routed | Per variant | KiCad open of 1097 | KiCad errors beyond the board's own |
|---|---|---|---|---|
| `cparti-q0` (no pairs) | 424 / 488 | 469 | 78 in 61 nets | none (`skew_out_of_range` 66: its length-matched buses) |
| `cparti-p0` (`-Dwe.pairs`) | 423 / 488 | 473 | 80 in 59 nets | **clearance 6** |
| `cparti-p1` (+ the fix below, c10) | 421 / 488 | 472 | 83 in 60 nets | **none** (`skew_out_of_range` 68) |

One USB_D laid and tuned (15.4 mm, coupled 88 %); the other "not routed: U23-2 lies in the way out of U23-3 and
U23-1, and no place near them to meet". **The 6 clearance errors**: a trace of Net-(J1-CC2) 0.155 to 0.193 mm
from J1-B6 (USB_D+), whose class (USB) asks 0.2. The left-out pair's pads stayed on the joined board as
copper of no net (`netId -1`), so other nets kept only their own clearance (0.15) from them. Now such a pad
holds foreign copper at its net's clearance (`PairNets.netless`: `Pad.clearance`, which the map's growth and
the check take as the least). Without pairs nothing changes; ulx3s's pairs alone byte-identical (26/36).

## 2026-12-05, late morning: the user's answers; short pairs routed as two nets; two defaults

The user (2026-12-05, `decisions.md`): `giveBack.drawn` and `planes.join` become defaults (both on now, `=false`
to go back; tests 290 with them); the skew default stays 0.13 mm (it is the common PCIe rule, 5 mil); short
pairs that cannot be laid are routed, with a warning.

**`pairs.short` (5 mm):** a pair that cannot be laid and all of whose pads lie within 5 mm of the other pads
of their net is routed as two loose nets (`PairNets.isShort`, `Left.loose`); its report: "routed as two loose
nets, a warning: a pair this short (its pads within 5.0 mm) is not coupled; it cannot be laid as a pair: ...".
Test: `aPairTooShortToBeLaidIsRoutedAsTwoNetsWithAWarning` (291). ulx3s's pairs alone (c11, with the two
defaults): /usb/FTD and /usb/FPD routed so; FPDI_CLK not (its nets reach farther than 5 mm: left out as
before). KiCad there: 14 clearance errors against 8: the 8 of the board's own (the jumpers RP1 to RP3, D9, D51:
their pads on a polygon of no net) and 6 new, the +3V3 and +1V1 joins (`planes.join`, now on) 0.085 to 0.112 mm
from RP3's and RP1's bridging polygon: not from the pairs. T27.

## 2026-12-06: round meanders (`pairs.tune.round`, on)

The user: "the meanders in diff pairs are square. Can we make those more round?" `PairTune.bumps` now
rounds each of a bump's four corners by a quarter circle of radius r = min(s/2, h/2) (s the legs' pitch, the
width and the clearance; h the bump's height as square): with r = s/2 a bump's top and the turn between two
bumps are half circles; the first corner starts r before the first leg (inside the stretch's margin s). The
SES has no arcs: 8 straight pieces a quarter circle. The added length is measured from the drawn pieces and the
height raised by (by - added) / 2n (the added length grows 2n a mm of height with r fixed, so exact in one
step); a height over `pairs.tune.high` goes on to one bump more. `-Dwe.pairs.tune.round=false`: square as before.
Test: `theShorterTraceGetsAMeanderWhereItHasRoom` (1 mm exactly; no turn sharper than 1/8 of a quarter).

The mainboard's nine pairs alone (`RouteSome`, `mb18.nets`, `-Dwe.pairs=true -Dfanout=true`, seed 0, 2
workers, 2.5 min; `scratch-2026-12-06/round/`): round `r0` against square `q0`: both 34/39, the same 7
pairs laid and tuned (skew 0.000 by the router), ETH_TRD1 "P and N would cross at an end", ETH_TRD3 open.
KiCad (`tools/kicad_check.sh`): no clearance or skew error in either; pairs line 7 pairs, skew most 0.00,
coupled 91 % (round) and 92 % (square) of the length. The pictures (`round/pic/m*-round.svg`, `-square.svg`;
MPU_PCIE_CLK_P in `docs/switches/routing/`): the same places, the same lengths. Pairs are off by default:
the bench is not touched.

## 2026-12-06: ETH_TRD1 lost since bcd346d (a wrong crossing, then an area's edge)

On the pairs alone (`mb18.nets`, `-Dfanout=true`, seed 0) today's tree laid 7 of 9 (34/39), the journal of
12-05 8 of 9 (36/39): ETH_TRD1 "P and N would cross at an end". Runs (`scratch-2026-12-06/round/`, `sub.sh`):

| Run | Jar / switches | Result |
|---|---|---|
| o0 | 4f62b3e (`mainboard-pairs5/rr.jar`) | 36/39, 8 pairs |
| a0, t0, g0 | today, `atRule` / `tieDeclared` / `giveBack.drawn` off | 34/39, TRD1 crosses |
| c-d0b9f00, c-bcd346d, c-2dfd72e | the commits' jars | 36 / 34 / 34 |
| b-p, b-pg | bcd346d, `planes.join` off (and `giveBack.drawn`) | 36/39, 8 pairs |
| p0, pg0 | today, `planes.join` off | **25/39, 2 pairs**: "copper 0.1966 mm from a via of GND" |
| pa0 | today, `planes.join` and `atRule` off | 36/39 |

So `planes.join` (on since bcd346d) moves ETH_TRD1's route, and (B, separate) with `planes.join` off `atRule`
costs most pairs. **A, the crossing**: at J1601 (anchor 2.08 mm in front of the pads) the route now leaves
eastwards, in front of the pads, and swings south 3.7 mm beyond N's pad, behind the pad row: P on the outer
side, nothing crosses. `side` judged it by the route's point `reach` mm along (6.1 mm), behind the pads:
"arriving from behind". Now (`PairNets.round`) a route that starts forward (its heading 0.2 mm out within
120 degrees of the facing, `-Dwe.pairs.startTurn=-0.5`) and crosses the pads' line at least a pitch beyond the
outer pad counts as on its start's side; a tighter turn round the end still crosses (the test
`aPairWhoseNetsWouldCrossIsLeftOpen` holds). Then **the copper check**: "0.1012 mm from a trace of ETH_TRD2_P
where the rules ask 0.2": TRD2's P side runs just above TRD1's anchor; the first stretch of TRD1's P side,
(47.44, -68.88) to (47.52, -68.85), starts on NECK_JACK's edge (y -68.88): `PairCheck` took a stretch's areas
from its midpoint (0.02 mm outside: 0.2), KiCad's `intersectsArea` from the track's copper (0.08 mm inside:
the neck-down's 0.1). Now the pair's own stretches are judged by their copper (`maskOf` of the stretch at its
width). sv0/1/2 (seeds 0, 1, 2): **36/39, 8 of 9 pairs**, ETH_TRD1 tuned (97 %); KiCad on sv0 and sv1: no
error, 8 pairs, skew most 0.00. `endsLeast`/`endsAlways` off: no difference (not the cause). B stays open
(svp0, `planes.join` off: 27/39, 3 pairs; the GND via at 0.1966 against 0.2: to look at with `atRule`).

## 2026-12-06: B, pairs failing by 3.4 um at GND vias: the via's polygon

With `planes.join` off (and `atRule`, on) the pairs alone laid 3 of 9 (27/39 on ba46854): "copper 0.1966 mm from
a via of GND where the rules ask 0.2". `-Dwe.pairs.debug` (bd0): six misses, six places, four pairs, each
0.1966 to 0.1998, never more than 3.4 um short: systematic. A via's shape is a 16-gon round its circle
(`Pad.circlePolygon`), its corners r (1 / cos(pi / 16) - 1) out of it (4.4 um at 0.45 mm); KiCad measures
the circle, and `atRule` lays copper at the rule from the circle. `PairCheck` measured the polygon. Now a round
pad or via (`Pad.radius`) is measured as its circle there. bc0 (`planes.join` off): **35/39, 7 of 9**
(27/39, 3); bc1 (defaults): 36/39, 8 of 9, as before. KiCad on both: no clearance error; bc0 one skew error,
PCIE_FPGA_TX (a pad not reached, not tuned). Glasgow's corner (below) had three pairs fail at 0.0957 to
0.0966 of 0.1 against vias: the same kind.

## 2026-12-06: Glasgow's escape at U8 with pairs (T8's next step), reproduced

`RouteSome` (`scratch-2026-12-06/u8/sub.sh`), plane vias, seed 0, 4 GB, 2 workers, ba46854. **U8's 191 nets**
(`u8.nets`): without pairs `n0` 390/400, 10 open (9 at U8), dog-bones at U8 133 of 163, 87 min; with pairs `p0`
362/405, 52 open (45 at U8), dog-bones 116 of 157, 2 pairs laid (Z12 tuned), 115 min. Too slow for a test.
U8's map: the 16 LVDS pairs fill its corner, rows K to T, columns 1 to 6, many not side by side (Z9 M4/N3, Z8
N4/P3, Z4 P4/R3, Z1 R4/T3 diagonal; Z13 L3/M3 one above the other). With pairs 18 balls have no way out of the
array, 15 of them the pairs' own in that corner. Three pairs failed `PairCheck` by 3 to 4 um at vias (B
above). The designers (the revD1 source): the Z nets at 0.09 mm on F.Cu and In2.Cu, 32 vias on 16 of the 32
nets. **The corner** (`corner.nets`: the 32 Z nets and the signal nets of rows H to T, columns 1 to 8, 50
nets): without pairs `cn0` 186/189, dog-bones at U8 74 of 97, 6 min.
With pairs `cp0` (before bfc3be2): **156/194, 38 open at U8** (cn0: 2), dog-bones at U8 58 of 91, 16 balls
with no way out (U8-K1, K2, K3, L2, L4, M4, N3, N4, P3, P4, R3, P6, P5, R4, T3, R5), 11 of the 16 LVDS pairs
"routed as a pair, open" (the wide net not routed), Z0 "no trace can leave an end", Z10 laid and tuned, Z8
two pads not reached, Z12/Z4/Z2 failing `PairCheck` at 0.0966 of 0.1 from vias (the circle fix since). **46
min against 6**: pairs make the run eight times slower. The subset reproduces U8's loss, but over 30 minutes it
is not yet the day's test: first why pairs cost that much time (or a smaller set: the 16 Z pairs alone).

## 2026-12-06, evening: why pairs cost time: the join (mended), then the race; the wide via is not U8's loss

After the review (`improvements-2.md`, X1 and X2; all of the evening in `notes/12-review-fixes.md`).

**The join.** `PairNets.join` alone on all of Glasgow (29 pairs, 2559 pads; `fix1/tools/JoinTime.java`):
**1075 s**, the 17 minutes the whole board's pairs run spends outside its race. 92 % of it was `between`
measuring the full distance to every pad within 8 mm for every way of every lead of every place tried. With a
test of the bounding boxes first (and the own pad buffered once a lead): **111 s**, the board it makes the same.

**The corner** (`u8/sub2.sh JAR NAME PROPS`, `corner.nets`, seed 0, 4 GB, 2 workers; `rr-new4.jar` = the
evening's tree; two runs side by side beside a perturbed set, so the times are high):

| Run | Routed | Open, at U8 | Dog-bones at U8 | Pairs laid; "as a pair, open" | Time |
|---|---|---|---|---|---|
| `cn0` no pairs (ba46854) | 186/189 | 3, 2 | 74 of 97 | | 350 s |
| `cp0` pairs (before bfc3be2) | 156/194 | 45, 38 | 58 of 91 | 2; 10 | 2745 s |
| `cp1` pairs, `rr-new4.jar` | 159/194 | 37, 34 | 58 of 91 | 5; 10 | 2410 s |
| `cx1` pairs, `-Dwe.x.viaApart=true` | 158/194 | 35, 32 | 58 of 91 | 6; 9 | 2284 s |

- The corner has few of the board's pairs, so the join was a small part of its 46 minutes: **the corner is
  still 40 minutes, seven times the run without pairs, and that is the race.** Not yet the test under 30
  minutes. A profile of `cp1`'s run is `u8/cp2.jfr` (below, when read).
- **`we.x.viaApart`** (X2: a new via keeps from each via there is by that via's size, not by the largest via
  of any net, which with pairs is the wide net's, about 1.0 mm against 0.45) changes two connections in one
  run: not the cause of U8's loss. It changes nothing where all vias have one size (omnibone-bareboard and
  ALU byte-identical with it). Kept as a switch, off; to be judged on the whole board with pairs.
- What the table does show: **the dog-bones at U8 are 58 of 91 with pairs against 74 of 97 without, before
  any routing**, the same in all three pairs runs; and 9 or 10 of the 16 Z pairs are "routed as a pair, open"
  (the wide net not routed), Z0 "no trace can leave an end". The loss is made at the escape, as the entry
  above found (18 balls with no way out), not by the search's distance between vias.

**The corner's profile** (`u8/cp2.jfr`, `cp1`'s run again under the recorder: the same SES, 2706 s; 761 378
samples): 91.0 % in `Paths.find`, 71.6 % in `Kernel.astar`. Who asks for the searches: **57.7 % is
`Paths.place:673` called from the negotiation's placement** (a plan that does not fit when it is placed,
found again with its vias struck, up to `viaTries` = 8 times), 15.5 % the search of the candidates
(`Candidates.bestRoute`), 5.2 % `negotiate` itself, the rescue 2 %. The drawing is 1.4 %, the join under 1 %.
So the corner's 40 minutes are plans refused at placement and searched again, round after round: the review's
X4, measured. Next: count the refusals by reason and by connection in one run (which plans, why refused,
how many of the eight tries end in a placement), before anything is changed.

**What becomes of the plans** (`-Dwe.placeLog=true`, a new tool: counts every plan given to `Paths.place`,
all variants; `u8/cp3.log` with pairs = `cp1`'s SES, `cn3.log` without = `cn0`'s; 2486 s and 554 s side by
side):

| | Calls of `place` | Placed (at the first plan) | Given up after 8 plans | Plans refused |
|---|---|---|---|---|
| without pairs, all nets | 6810 | 5652 (4160) | 98 | 4728 |
| with pairs, the plain nets | 16 399 | 8480 (6089) | 384 | 10 773 |
| with pairs, **the 16 wide nets** | 7917 | 2188 (1369) | **1122** | **14 626** |

(The rest of the calls had no plan to begin with or ran out of plans before the eighth: 1060 without pairs,
7535 and 4607 with.) Of the wide nets' 14 626 refused plans **12 229 are refused by `pairs.noTurnBack`**
(the plan turns sharper than a quarter at a via; the one refusal that leaves no note, the review's N3), 1403
"no room beside the via", 590 "no room for a via site", 288 "no via may stand there". Each refusal is a
whole new plan with that via point struck, and the next plan turns back at a point beside it: 1122 times
all eight plans were made and none placed. **Sixteen nets take 12 229 plans that can never be placed; that is
most of the 58 % of the run spent in `place`.** The plain nets with pairs: twice the refusals of the run
without (10 773 against 4728, "no room beside the via" 6895 against 3194, "no via may stand there" 1915
against 523) and eight times the calls with no plan at all (6732 against 812): the open connections of the
corner asked for again every round.

What follows, to be decided with the user: a plan that turns back at a via should not be made, not made
and refused: the search can know the way into a via point and refuse the ways out of it that turn back
(for the nets routed as a pair only), or the points round a refused via be struck together. Either changes
only runs with `pairs`.


## 2026-12-07: the whole mainboard with pairs (night6, `mb-n6-p0`)

Seed 0, `-Dwe.pairs=true -Dwe.viaPitches=46 -Dwe.viaPitches.late=8`, jar `night6/rr-via.jar`:

| Run | Routed of 1243 | Variants' sum | KiCad open | KiCad errors | Vias | Length | Time |
|---|---|---|---|---|---|---|---|
| `mainboard-pairs5` (pairs, dear via, the earlier code) | 1216 | 300 | 26 in 25 | skew 1 | 1888 | 31939 mm | 13711 s |
| `mb-n6-p0` (pairs, 46 late 8) | 1220 | 255 | 21 in 19 | **none** | 1952 | 31190 mm | 13640 s |
| `mb-n6-l0` (no pairs, 46 late 8) | 1225 | 193 | 15 in 15 | skew 9 | 1898 | 29856 mm | 13961 s |

With pairs KiCad reports no error at all (the nine skew errors of every run without pairs are gone), for 5
connections fewer routed and 6 more open by KiCad's count than the same run without pairs: one seed, so the 5 is
inside the noise. The pairs' own lines of the log (how many laid as a pair, tuned) are still to be read.

## 2026-12-07, 09:13 to 09:42: a trial for the turn-back plans, `we.pairs.viaAhead` (not in the tree)

The corner at U8 (`corner.nets`, seed 0, pairs, `we.placeLog`), three runs side by side, jar `u8/rr-ahead.jar` =
0c584cd with `u8/via-ahead.patch` (worktree `../rr-turn`): for a joined pair's net `Paths.find` is offered no via
point at which the straight way in from the connection's own pad and the straight way on to the goal turn sharper
than COS (their cosine). The test at placing (`Context.turnsBack`) stays.

| Run | Routed | Open, at U8 | Pairs laid | Time | Plans of the wide nets: placed | refused, turning back | refused, other | given up after 8 plans |
|---|---|---|---|---|---|---|---|---|
| `ca-off` (off; = `cp3` byte for byte) | 159/194 | 37, 34 | 5 | 1717 s | 2188 | 12 229 | 2397 | 1122 |
| `ca0` (COS 0) | 158/194 | 35, 34 | 6 | 1101 s | 1541 | 2102 | 1771 | 28 |
| `ca5` (COS -0.5) | 158/193 | 36, 33 | 7 | 969 s | 1505 | 3386 | 2017 | 160 |

(Times side by side on a machine otherwise quiet; `cp3` took 2486 s beside a perturbed set.) The refused plans
fall to a sixth to a quarter and the run takes 56 to 64 % of the time, with the result where it was: one connection
fewer routed, one or two fewer open, one or two more pairs laid, all inside what one seed shows. `ca5` counts 193
connections where the others count 194: not looked into. The corner is still far from the 3 open of the run without
pairs, so the turn-back plans cost time and are not what loses U8. One seed, one corner: a trial, not a judgement.

**The switch is in the tree** (the user, 2026-12-07: agreed), `we.pairs.viaAhead`, off, a candidate
(`docs/switches/routing/`); uncommitted.

**What loses U8 with pairs: a first reading of `ca0.log`** (no run made for it). Of its 35 open connections 23 are
lead-ins or the pairs behind them: 14 are a ball to its port (`U8-P3 -> U8-P3'` and the like), every one "no way
at all, even across other traces: 5 gaps round what it reaches too narrow for its trace", and every one names the
same nearest gap, on F.Cu between pad J6-30 and a via of VIO_AUX; the log's summary puts 17 open connections "at
J6", 12 of them walled in, with the router's own vias in the way (a via of VIO_AUX 13 times, of +3V3 12 times).
Nine pairs are "routed as a pair, open", and of the seven laid five have "1 (or 2) of its pads not reached". So the
loss is not in the wide trace's way out of the array but **at the ports**: a port stands where the lead-in from its
ball cannot reach it, walled by plane vias the router itself put there. `PairNets`' port search asks for room of a
trace's width round each port (`portFree`), not for a way to it. **To look at next (needs a corner run with a
picture, 5 GB):** where the ports of U8's pairs stand against the plane vias (which is made first), and whether a
port may be taken only where its ball reaches it on the empty board.

## 2026-12-07, 09:55 to 10:13: where the ports stand at U8 (`cd5`, a picture)

`cd5` = `ca5` again with `-Dwe.pairs.debug=true` (the main tree's jar with the switch, `u8/rr-dbg.jar`): the same SES
byte for byte, 1050 s. Its `pair ... end` lines give every end's kind and place; `u8/cd5-ports.png` draws them over
the pads, the top layer's traces and all vias (window x 149.5 to 163.5, y -119 to -108).

**The reading of the morning was wrong in its cause.** The plane vias do not wall the ports in: there are four in
the window. (The gap "between pad J6-30 and a via of VIO_AUX" that fourteen lines name is only the nearest narrow
gap round a reach that covers the whole free top layer.) What the picture shows:

- Of U8's 16 pair ends, 6 are **fanned** (leads laid to a spot outside the array when the pair is made: Z12, Z13,
  Z11, Z7, Z3, Z6) and 10 are **ports** (a rectangle with two small pads outside the array, the ball joined to its
  pad by a lead-in net that the router routes: Z14, Z15, Z9, Z0, Z10, Z8, Z4, Z5, Z1, Z2). The ports stand in a
  strip 0.6 to 2.4 mm west and south of the corner, all on F.Cu.
- **The lead-ins are what is open:** 18 of the 20 at U8 (L2, L4, L5, M4, N3, M6, N6, N1, P2, N4, P3, P4, R3, P6, P5,
  R4, T3, R5); only L1 and one of Z2's arrive. Their balls are in columns 2 to 6 of the array: a lead-in has to cross
  one to five columns of balls **on the top layer**, where one trace fits between two balls, and all of them towards
  the same corner. Without pairs these balls leave by a dog-bone via to another layer (74 dog-bones under U8, 58
  with pairs: the pairs' balls get none).
- The pairs that are laid from a port (Z8, Z4, Z2, Z14, Z9) are laid in the open between U8 and J6, their wide
  traces across the array's west side, so they are complete from port to connector and open at the balls ("1, 2 or
  3 of its pads not reached"); and they close what little way the lead-ins had.

**So U8 is lost because a pair's end inside a ball array is brought out on the top layer.** A port is a device for
an end whose pads the wide trace cannot leave (a connector's row, an array's outer ring); for a ball two or more
rings in it asks a top-layer escape that does not exist. **Direction, for the user to choose:** give a pair's balls
their dog-bones as any ball gets them, and start the pair on the layer below from the two dog-bone vias (they stand
a lattice step apart: the pair's via pair, turned as the lattice has them), with the port, if one is needed, on
that layer; or keep such a pair as two loose nets up to the array's edge. Not tried.

## 2026-12-07, 10:20 to 11:16: dog-bones first for a pair's balls deep in an array (`we.pairs.boneFirst`, the user: "Try 1")

**Why the pairs' balls had no dog-bone** (scratch `BoneLook`, set-up only: the pairs joined, then `Dogbone.place`):
of the 20 balls of U8's ten port ends 4 got one (L5, M6, N6, P6); without pairs every one three rings deep has one.
The ends fanned in on the top layer (Z13 from L3/M3, Z7 from M5/N5) lay their two leads down the columns of the
array, through the gaps the others' vias need.

**The switch** (off; in the tree, uncommitted): an end whose two pads are balls of an array, one of them
`Dogbone.DEPTH` rings deep or more, is neither launched nor fanned in on the balls' layer; it gets a port on a
layer the balls are not on, and both balls get a dog-bone whatever their ring (`Pad.boneAlways`). The lead-ins then
run from the dog-bones' vias to the port. Set-up: 18 of the pairs' balls boned, 76 of 98 under U8, 13 port ends.

| Run (corner, seed 0, `viaAhead=-0.5`) | Routed | Open, at U8 | Pairs laid | of them complete | Dog-bones U8 | Time |
|---|---|---|---|---|---|---|
| `ca5`/`cd5` without | 158/193 | 36, 33 | 7 | 1 (Z12) | 58 of 91 | 969 s |
| `cb5` every such port on B.Cu (`rr-bone.jar`) | 162/190 | 42, 35 | 4 | 3 (Z12, Z14, Z15) | 74 of 98 | 1681 s |
| `cb6` the ports over B.Cu, In3.Cu, In2.Cu, the layer with the fewest first (`rr-bone2.jar`, the tree) | 163/190 | 34, 30 | 5 | 3 (Z12, Z13, Z8) | 74 of 98 | 1444 s |
| `cn3` no pairs | 186/189 | 3, 2 | | | 74 of 97 | 554 s |

Pictures (`u8/ports.py RUN LAYER INDEX OUT`): `cb5-B.png`, `cb6-F.png`. **What they show.** Where it gets through
it is the designer's shape: two dog-bones, short leads to the port below, the pair from there, a via pair up, on to
the connector on top (Z12 in `cb5`, Z13 and Z8 in `cb6`). In `cb5` thirteen ports stood in a pocket of 3 by 4 mm
on one layer and the other nets' traces on B.Cu closed it; over three layers (`cb6`) it is a little better than
without the switch (34 open against 36, three pairs whole against one) and takes half as long again. **Still
open:** ten pairs' wide nets do not get from their port to J6 ("no room in 12 gaps ... too narrow for its trace
with nothing in it"): the ports stand close together at the array's corner, a rectangle and two pads each, facing
the same way, and a wide trace needs 0.85 mm of front. Not yet looked at layer by layer. One seed, one corner.

## 2026-12-07, afternoon: a pair that stays open is routed again as two loose nets (`we.pairs.again`)

**Why.** Read `cb6` once more for what stops the ten pairs: not one cause. The pair is two traces of 0.2 mm and a
gap of 0.25 mm on a board whose single trace is 0.09 mm; under the array's west side and between the two columns of
J6 a way that wide exists for a few pairs, not for sixteen. The open wide nets name gaps at both ends: at U8 beside
the other pairs' ports and via pairs, at J6 between a pad and the lead-in vias of the ports there (Z6, Z4, Z2 and Z8
have a port at J6 too: "too short ... leave no room between their ways out"). Starting the pair at its two dog-bone
vias, which I proposed, would not help: under the array the way between two rows of vias is one trace wide. What
the router lacks is the way back: a pair that finds no way stays open and its ports, lead-ins and vias stand in the
way of the rest, though without pairs the same nets are routed (186 of 189).

**The switch** (off; `PairNets.AGAIN`, `Router.routeBoard`): when a routing leaves pairs that were joined into one
net not routed in full (`RoutingResult.lostPairs`, from `PairNets.lost`), the board is routed again with those pairs
as two loose nets each from the join on (`PairNets.join(board, loose, asTwo)`); once more if that routing loses
other pairs; a routing is kept only if it leaves fewer connections open than the best before. Not for a resumed
routing. The report: "routed as two loose nets, a warning: as a pair it stayed open in a first routing".

| Run (corner, seed 0, `viaAhead=-0.5`) | Routed | Open, at U8 | As pairs, whole | Loose | Time |
|---|---|---|---|---|---|
| `cn3` no pairs | 186/189 | 3, 2 | | | 554 s |
| `cb6` `boneFirst` | 163/190 | 34, 30 | 3 | | 1444 s |
| `cg1` `boneFirst` + `again` (`rr-again.jar`) | 185/188 | 3, 2 | 3 (Z12 83 % coupled, tuned; Z13 95 %, tuned; Z8 86 %, not tuned: no room for its meander, skew 3.09) | 13 | 1610 s |

One further routing sufficed (13 pairs loose; it lost no other pair) and took 335 s of the 1610. The three open
are the +3V3 connections open without pairs too (C67-1, C69-1, C117-1). Tests on the tree with `viaAhead`,
`boneFirst` and `again`: 298, none failing (13:54 to 14:04). **Owed:** other seeds and the corner without
`boneFirst` (`cg2` to `cg4`, running); a whole board (the mainboard with pairs, where ETH_TRD3 and ETH_TRD0 stayed
open; Glasgow); Z8's skew: a pair laid but not tuned is over its limit, which the loose nets are too.

**15:30, three more corner runs** (`rr-again2.jar`: the tree, with the report's wording mended; all `again`,
`viaAhead=-0.5`; each needed one further routing):

| Run | Seed | `boneFirst` | Open | As pairs | Loose | Time |
|---|---|---|---|---|---|---|
| `cg1` | 0 | on | 3 (the +3V3 three) | 3: Z12, Z13 tuned; Z8 not tuned, skew 3.09 | 13 | 1610 s |
| `cg2` | 0 | off | 6 (the three, and U8-K1, K2, K3 to B.DIR7, B.Q7, B.Q5) | 2: Z12 tuned; Z6 not tuned, skew 10.59 | 14 | 1222 s |
| `cg3` | 1 | on | 3 (the three) | 3: Z12, Z11, Z8, all tuned | 13 | 1474 s |
| `cg4` | 1 | off | 3 (the three) | 1: Z6 not tuned, skew 14.42 | 15 | 1476 s |

With `boneFirst` both seeds end at the three connections open without pairs and three pairs laid (five of six
tuned); without it fewer pairs, one seed three more open, and Z6 laid from a top-layer port with a skew of 10 to
14 mm. So in this corner `again` is what brings the board back and `boneFirst` what gets pairs through. Two seeds,
one corner: no verdict yet; owed a whole board and perturbed runs.

**15:31, the bench's ulx3s whole** (`boards/ulx3s.dsn`, `scratch-2026-12-06/ulx/`, `rr-again2.jar`, one run each;
the board's usual result without pairs is 206/590, `nop`, as `build/perturb/R-def`):

| Run | Routed | Laid as pairs | Time |
|---|---|---|---|
| `base` `pairs` | 208/605 | 4 (GPDI_D2, D1, D0, CLK); USB_FTDI_D and USB_FPGA_D open; FPDI_D1, D0, CLK not routed (no end) | 118 s |
| `all` + `viaAhead=-0.5`, `boneFirst`, `again` | 220/607 | 6 (those, USB_FPGA_D by two via pairs, FPDI_CLK from ports at both ends, not tuned, skew 3.03); USB_FTDI_D open; FPDI_D1, D0 not routed | 298 s |

No harm, two more pairs laid (which switch did it is not separated). `again` made one further routing (USB_FTDI_D
loose) and did not keep it: it left no fewer open. So the time was 2.5 times for nothing there; and a pair that
has no end at all ("not routed") is not `again`'s business, though it too could be two loose nets (`pairs.loose`).

**16:45, the mainboard's nine pairs alone** (`round/sub.sh`, `mb18.nets`, `rr-again2.jar`, seeds 0, 1, 2; about 2
min a run): without the three switches (`ag-b0` to `ag-b2`) 36/39 and 8 of 9 laid on each seed, ETH_TRD3 "routed as
a pair, open"; with `viaAhead=-0.5`, `boneFirst`, `again` (`ag-a0` to `ag-a2`) **38/39 and 9 of 9 laid and tuned on
each seed** (ETH_TRD3 by one via pair, coupled 97 %); the one open is a lead-in of PCIE_FPGA_TX_N at U1. Which of
the three does it is not separated (ETH_TRD3 was lost to a sharp turn at its via, which is `viaAhead`'s business).

## 2026-12-07 night to 12-08: the mainboard with the three ran out of heap; the perturbed bench with pairs

**`mb-n7-pa0` gave no result** (16:45 to 02:47, 10:02:52): `java.lang.OutOfMemoryError: Java heap space` in its
third routing (8 GB heap, `t28/mbx.sh`). `we.pairs.again` keeps the best routing's result while it routes again,
and the mainboard at 8 GB is at its heap's limit in one routing already: 9108 full collections against 1 in
`mb-n6-p0`, most of the ten hours spent collecting. What the log still tells: the second routing (ETH_TRD0, ETH_TRD3
and PCIE_MPU_TX as loose nets) left fewer open than the first, so a third was made (MPU_PCIE_CLK loose as well).
Glasgow's second routing, looked at with `jcmd GC.class_histogram` at 02:48, holds 7.2 GB live of 16: one
`RoutingResult`, one `Kept`, nine `Context`: nothing kept that should not be; it is the kept result on top of a
routing that the 8 GB did not hold. **A run with `again` needs more heap than one without** (to do: say so on the
switch's page; or let the kept result drop its `kept` state while routing again). Run again from 02:48 as
`mb-n7-pa0b`: `night7/mb8.sh`, `--heat 8`, `-Xmx20g`, `night7/rr-passes.jar` with `-Dwe.pairs.again.passes=1` (a
scratch patch, `night7/again-passes.patch`: one further routing, not two, to end within the night).

**The perturbed bench** (`night7/night.sh`, `rr-195b257.jar`, 3 jobs; control `N-def`, `12-review-fixes.md`):
`N-pairs` (`-Dwe.pairs=true`, 3024 s) and `N-pairs3` (pairs with `viaAhead=-0.5`, `boneFirst`, `again`, 3894 s).
The eight boards without pairs: every figure as `N-def` in both sets. ulx3s, median (range) of nine:

| Set | Routed | Open | Vias | Wall, s |
|---|---|---|---|---|
| `N-def` (no pairs) | 205 (204 to 206) / 590 | 384 (384 to 385) | 158 (153 to 159) | 122.5 (112.6 to 150.5) |
| `N-pairs` | 218 (216 to 218) / 605 | 387 (387 to 389) | 156 (151 to 156) | 157.2 (133.9 to 167.9) |
| `N-pairs3` | 220 (213 to 222) / 609 | 387 (386 to 387) | 159 (154 to 162) | 364.6 (299.0 to 475.9) |

`N-pairs` to `N-pairs3`: more routed in 4 runs, the same in 5, fewer in none; copper +7.55 % (0.34 to 9.83); no
violation anywhere; 2.3 times the time. (The connection count differs with pairs, so "open" against `N-def` is not
like for like.) So on the bench the three do no harm and lay a little more on the one board with pairs, at more
than twice its time, which is `again`'s further routing.

**Glasgow whole with pairs and the three** (`glasgow-n7-pa`, 23:00 to 04:52, 5:51:51 for two routings, 18 GB;
`night7/rr-passes.jar`, `--heat 8`, the via 46 with `late=8`, `again.passes=1`):

| Run | Routed | Open a variant | KiCad open | Vias | Time |
|---|---|---|---|---|---|
| `glasgow-n6-l` (no pairs, the same via) | 1308 / 1334 | 256 | 24 in 23 nets | 1069 | 3:13:46 |
| `glasgow-p0` (pairs, 2026-12-05, the dear via) | 1216 / 1333 | 619 | 118 in 82 nets | | 3:28 |
| `glasgow-n7-pa` (pairs and the three) | **1287 / 1334** | 342 | **45 in 33 nets** | 1035 | 5:51:51 |

The first routing lost 21 pairs (all sixteen of the LVDS corner, /ADC/A3, /USB, the four Vin); the second routed
them as loose nets and was kept. **Not one pair is laid as a pair** (KiCad's pair measure: coupled 20 % of the
length, 0 of 25 pairs at 80 % or more), and the board is still 21 connections behind the routing without pairs.
Part of that is the pairs `again` does not take: /ADC/A1, /ADC/A4 and /ADC/A4raw are "not routed" (no end found:
six connections open that a routing without pairs makes), and /ADC/A2 is "routed as a pair, open" in the kept
second routing, which a third (`passes` was 1) would have taken. KiCad: hole_clearance 1, starved_thermal 89, as
`glasgow-n6-l`. So on Glasgow the three bring the board most of the way back (118 open to 45) but leave it worse than
without pairs and with no pair to show for it: **pairs on Glasgow is not a gain yet**. What it asks: a pair with
no end routed as two loose nets as well (it is open by the pair logic alone), and the corner's pairs themselves
(0.65 mm wide where a trace is 0.09: `11-pairs.md` above).

**05:37, Glasgow's ADC nets alone** (`u8/adc.nets`, the 37 nets named /ADC/; `u8/sub2.sh`, `night7/rr-195b257.jar`,
seed 0), to see what the pairs with no end cost and whether `we.pairs.loose` answers it:

| Run | Routed | The eight ADC pairs | Time |
|---|---|---|---|
| `adc-n` no pairs | 192 / 193 | | 140 s |
| `adc-p` pairs and the three | 182 / 195 | A2 and A3 laid (one via pair, ports at both ends; skew 5.32 and 1.13, coupled 89 and 70 %); A1, A4, A4raw **not routed**; A1raw, A2raw, A3raw loose (short) | 172 s |
| `adc-l` those and `pairs.loose` | 192 / 193 | A2 laid (two via pairs, skew 8.63); A3 loose after a first routing; the other six loose | 323 s |

So the pairs with no end are ten or more of Glasgow's open connections with pairs on, and **`pairs.loose` brings
the count back to that without pairs** (192 / 193). It belongs with `again` on a board like this: the next Glasgow
run takes the four (a night; not run yet). A3 was laid in `adc-p` and lost in `adc-l`: one seed, not judged.

**The mainboard with pairs and the three, run again** (`mb-n7-pa0b`, 02:48 to 05:57, 3:08:08 for two routings at
`--heat 8`, 22.6 GB resident under `-Xmx20g`, 8 full collections; seed 0, the via 46 with `late=8`):

| Run | Routed | Open a variant | KiCad open | Pairs laid and tuned | Vias | Length |
|---|---|---|---|---|---|---|
| `mb-n6-l0` no pairs | 1225 / 1243 | 193 | 15 in 15 nets | | 1898 | 29856 mm |
| `mb-n6-p0` pairs | 1220 / 1243 | 255 | 21 in 19 nets | 7 of 9 (ETH_TRD3, ETH_TRD0 open) | 1952 | 31190 mm |
| `mb-n7-pa0b` pairs and the three | 1223 / 1243 | 196 | 19 in 15 nets | 5 of 9 | 1902 | 29688 mm |

The first routing lost ETH_TRD0, ETH_TRD3 and PCIE_MPU_TX (as the run that ran out of heap); the second routed
them loose and was kept. In it MPU_PCIE_RX, PCIE_FPGA_TX, PCIE_REFCLK, ETH_TRD2 and ETH_TRD1 are laid and tuned
(coupled 73 to 97 %), **MPU_PCIE_CLK is open as a pair** (a third routing would have taken it; `passes` was 1),
PCIE_MPU_TX is loose with 49 mm of skew, ETH_TRD0's N has no trace. KiCad: skew_out_of_range 3 (the loose pairs),
no other error. So against pairs alone: three more routed, the variants back at the level without pairs, but two
pairs fewer laid (PCIE_MPU_TX and MPU_PCIE_CLK were laid in `mb-n6-p0`). The pairs alone are all nine laid with the
three (16:45 above): on the whole board they are lost to the other nets, which is the open matter (a pair is not
routed first). One seed, heat 8 against heat 4: no verdict.

**05:46 to 06:20, the corner at U8 with the four** (the three and `pairs.loose`; `cg5` seed 0, `cg6` seed 1,
`night7/rr-195b257.jar`), against `cg1` and `cg3` (the three, 3 open each: the +3V3 three):

| Run | Seed | Routed | Open | Time |
|---|---|---|---|---|
| `cg5` | 0 | 184 / 189 | 5: the three, U8-K1 to B.DIR7 (its via does not fit), Z10_N J6-43 to U8-P2 | 1622 s |
| `cg6` | 1 | 184 / 188 | 4: the three, and the lead U8-P2' to U8-P2 (reported with net "null") | 2064 s |

One and two more open than without `loose`, both at Z10's ball P2, and the time up to 40 % more on seed 1. So
`loose` is not free in the corner though it gives the ADC its pairs back: two seeds, not judged; to look at before
Glasgow's next run: what `loose` changes for a pair that has ends (Z10), and the open lead's net name "null" (a
fault of the report).
Laid as pairs: `cg5` five (Z12, Z14, Z13, Z4 tuned; Z6 not tuned, skew 20.53), `cg6` three (Z15 tuned; Z10 skew
1.96; Z6 not tuned), against three each in `cg1` and `cg3`: with `loose` the corner trades a connection or two
for up to two more pairs.

## 2026-12-08, 17:30: the corner's `loose` reading was confounded; lead nets named; `again.passes` in the tree

**The corner's comparison.** `cg5`/`cg6` (the three and `pairs.loose`, `night7/rr-195b257.jar`) were set against
`cg1`/`cg3` (the three), but those ran on `rr-again.jar`, before the via at 46 pitches became the default: two
changes at once. In the corner `loose` has nothing to act on: its pairs all have ends there, and the ADC pairs it
answers have no pad in `corner.nets` (P 0, N 0). So the extra open connections at Z10's ball P2 and the longer
time are more likely the jar's, not `loose`'s. The control (`u8/ctl.sh`: `cg7` seed 0, `cg8` seed 1, the three
without `loose` on the same jar, 18:11): **`cg7` = `cg5` and `cg8` = `cg6` byte for byte** (184/189, 5 laid; 184/188,
3 laid; 1804 and 2128 s). `loose` changes nothing in the corner; the extra open connection at Z10's ball P2 and the
longer time against `cg1`/`cg3` are the newer jar's (the via at 46 pitches and what came with it), not `loose`'s.
`cg8` names its open lead: `/FPGA/RAM + LVDS/Z10_N (to a): U8-P2' -> U8-P2`.

**The open lead "null".** `cg6` reported `unrouted: null: U8-P2' -> U8-P2`. The lead from a pair's port to its
pad is a net the pairs phase makes (`PairNets`, "Z10_N (to a)"): it is named in the routed board's net names, not
in the design's. `RouteSome` printed the design's name (null); the router's own report (`Cli`) printed the net's
number. Both now fall back to the routed board's name (`Cli`; `RouteSome` in `u8/cls2`, run by `u8/sub3.sh`).

**`we.pairs.again.passes=N`** (2, the number of further routings), the night's scratch patch, is now in the tree
(`PairNets.AGAIN_PASSES`), with its row and paragraph in `docs/switches/routing/`. Unchanged at its default.

**The review's state check (its T3)**: four whole mainboard runs had `-Dwe.check.local=true` (`mb-n6-a0`,
`mb-n7-d0`, `-d1`, `mb-n7-pa0b`); it would have thrown on an inconsistency and did not. Done.

## 2026-12-08, 17:50 to 18:10: why pairs are lost on whole boards, by cause (logs only, no run)

Every open connection of a pair's nets (its wide net, its leads, its two nets when loose) in the logs of the whole
mainboard runs with pairs (`mainboard-pairs0` to `-6`, `mb-n6-p0`, `mb-n7-pa0b`), Glasgow (`glasgow-p0`), the
corner at U8 (`u8/cd5`, `cg*`) and the mainboard's pairs alone (`round/*.log`), sorted by the report's cause
(scratch `paircause.py`, in the scratchpad). In an `again` run only the kept routing is reported: why a pair stayed
open in the first routing is not in the log.

**The mainboard** (eight whole runs; net numbers as the pairs phase gives them):

| Pair | Lost in | Cause, as reported |
|---|---|---|
| ETH_TRD3 at J1603-3/5 | 6 of 8 (pairs2 to 6, `mb-n6-p0`), and every subset run (`sv0` to `sv2`, `st0`, `su0`, `t0`) | no room in the gap at the north end of J1603's channel, between pin 1 and ETH_TRD1's end (J1603-4/6); a trace of ETH_TRD1 in the way |
| MPU_PCIE_CLK, MPU_PCIE_RX, PCIE_MPU_TX near J1604 | 6 cases in 5 runs (pairs0, 2, 3, 4, 6, `mb-n7-pa0b`) | "it has room by the count of the gaps, but its trace broke a rule there": spacing to another pair's trace, drawn 0.651 to 0.799 mm where 0.715 or 0.815 is asked (two wide nets of 0.613 mm with 0.1 mm in a neck-down area or 0.2 outside: the asked figure is right; the drawing is short of it) |
| the leads at U1-A8', U1-B4' | pairs0 to 4 | no way at all from the ball to its port; gone since `keepExits` and `boneFirst` (pairs5 on) |
| ETH_TRD0, MPU_PCIE_RX | 2 cases (`mb-n6-p0`, pairs6) | "there is room for it now: the room came after it was last tried" |
| ETH_TRD0_N, loose | `mb-n7-pa0b` | the via it needs does not fit (plane vias of J1603-7, -8) |

**J1603, the one place that loses the same pair every time.** J1603 is a 100-pin connector in two columns 3.08 mm
apart (pads 0.7 by 0.2 at a 0.4 mm pitch), with a channel 2.4 mm wide between them. ETH_TRD3 is on pins 3 and 5 of
the west column, ETH_TRD1 on pins 4 and 6 of the east column, straight across. In every run (`mb-n7-pa0b`'s end
lines) ETH_TRD3's end faces east, into the channel (fan-in at x 109.17), and **ETH_TRD1's faces west, into the same
channel** (x 110.75), 1.6 mm apart, face to face; ETH_TRD2 and ETH_TRD0 face outward. The designers (the omnibone
source, read only) lead ETH_TRD3 east into the channel and north up it (y 83.5 to 81.0) out past pin 1, and
**ETH_TRD1 east, outward** (to x 114.45), then round the connector's top end. Ours puts ETH_TRD1's end in the
mouth of the only way ETH_TRD3 has. Each pair chooses its two ends' facing alone (`PairNets.join`: the sign that
keeps P on the left, the one whose ends face each other more first, the other where an end's way out is blocked);
another pair's end facing into the same space is not seen unless its copper is already in the exit.

**The drawing between two pairs (J1604).** The three PCIe pairs leave J1604 side by side, each pair's two pins
0.4 mm apart and the pairs 1.2 mm apart centre to centre (a GND pin between). The search finds room by its gaps,
and the drawing puts two wide traces closer than their spacing, after which the repair leaves one open. This is
T9's kind of fault (a drawn wire not told what its neighbour bends round), worse with wide traces. On the
mainboard without pairs the drawing's broken rules are 2 to 8 of 16 or 17 open as well (`mb-n7-d0`, `-d1`, `mb-n6-l0`,
`-l1`). The place where it happens is not in the log (the JSON's `why` has no position): it needs a run to find.

**Glasgow** (`glasgow-p0`, pairs alone, 33 open pair connections; the corner `cd5`, 23): the wide nets with no
room in gaps (16; 10) and the leads with no way at all (14; 12). The leads are what the morning of 2026-12-07
found (an end inside the array brought out on the top layer: `pairs.boneFirst`). The wide nets that stay open are
those from ports crowded at the array's corner (`cb6`: a wide trace needs 0.85 mm of front, the ports stand
together facing the same way). Its pairs with no end are the ADC's (`pairs.loose`, above). A hypothesis of this
evening was wrong and is not followed: that the leads are drawn at the pair's 0.2 mm; Glasgow has one net class
(trace 0.09 mm, a pair 0.2 mm with 0.25 gap), and the leads are 0.09. (The "nearest gap" a lead's report names,
between C14-1 and a via of /USB/CC1, is 30 mm from U8: the nearest of the narrow gaps round a reach that covers
the whole free layer, as on 2026-12-07.)

**The neck-down at the pins is not built for pairs.** The mainboard's rule areas `NECK_M1_ETH`, `NECK_M1_PCIE`,
`NECK_U1`, `NECK_JACK` let a DiffPair-100 trace be 0.1 mm with a 0.1 mm gap (`.kicad_dru`, "Diff-pair neck-down at
the pins"); the plan's step 3 put it with the fan-in. The wide net keeps its 0.613 mm there (it is asked 0.715 from
the next pair, two full widths and the area's 0.1). Not the cause of a loss by itself, but room the pairs do not use
exactly where they are lost (J1603 is in `NECK_M1_ETH`, J1604 in `NECK_M1_PCIE`).

**What to fix first.** The ends' facing at J1603: one place, lost in 6 of 8 whole runs and in every subset run,
reproduced in 2.5 minutes (`round/sub.sh`, `mb18.nets`, 4 GB), and general (two pairs' ends facing each other into
one channel, or into one space too small for both). The change: when a pair's end would face another pair's end
already made, within a few millimetres and into the same space, try the pair's other sign first. Then the drawing
between wide traces (J1604), which needs a reproduction first.

## 2026-12-08, 18:15 to 18:25: `we.pairs.faceApart=K`, no end facing another pair's end (the user: "do the J1603 change")

The change for J1603 (above). ETH_TRD1 is made before ETH_TRD3 (`mb-n7-pa0b`'s end lines), and ETH_TRD3's other
way already fails at J1601 ("J1601-1 lies in the way out of J1601-8 and J1601-9"): ETH_TRD3 alone cannot give way,
so the test cannot depend on the ends made so far. **The switch** (off; `PairNets.FACE_APART`, `nominals`,
`facingOthers`; the two ends of a pair now found by `twoEnds`, the code that was inline): before any end is made,
every pair's two ends by their pads alone (middle, normal, width across). Of a pair's two ways, the one that turns
no end towards another pair's end goes first; where both do, or neither, the order is as before. An end faces
another where the other's middle lies ahead, at most K times the wider width across ahead and at most that width
to the side, its normal within 22.5 degrees of the facing.

A first test (45 degrees each way, no limit to the side) turned the wrong pair: the magjack's ends, two rows 2.54 mm
apart and 1.01 mm to the side of each other, counted both ways, and on the mainboard ETH_TRD0 was turned, not
ETH_TRD1. With the limit to the side (scratch `FaceLook`, the pads alone, no routing; in the scratchpad), K 8:

| Board | Turned |
|---|---|
| The mainboard | ETH_TRD1 (to east at J1603, the designers' way); ETH_TRD0 (to the way it took anyway: its first fails at J1601) |
| Glasgow | 7 of the 16 at U8 (Z13, Z15, Z11, Z9, Z7, Z5, Z3, Z1: ends facing each other across rows of the ball array) |
| ulx3s | USB_FPGA_PULL_D, USB_FTDI_D |

Unit test `PairFaceTest` (4 cases, passing). The switch's paragraph in `docs/switches/routing/`. **Queued**
(`night8/face.sh`, after Glasgow): the nine pairs alone, seeds 0 to 2, with K 8 (`round/fk0` to `fk2`) and without
(`fc0` to `fc2`), on one jar (`night8/rr-face.jar`). Then (`night8/after.sh`) **a reproduction of J1604 asked**:
the pairs alone do not show it (their only broken rules are ETH_TRD3's at J1603: `round/g0`, `pa0`, `o0`, `pg0`),
so `night8/j1604.nets` takes the nine pairs, the 16 nets with a pad along the PCIe pairs' path (x 137 to 150, y 83
to 126) and the nets whose copper crossed it in `mb-n7-pa0b` or `mainboard-pairs4`: 51 nets; pairs alone
(`j1604/jp0` to `jp2`) and with the three (`j30` to `j32`); then the test suite.

## 2026-12-08, 18:30 to 18:45: `we.pairs.neck`, the pairs narrowed inside the rule areas (the user: "build the neck-down")

The mainboard's custom rule "Diff-pair neck-down at the pins" lets DiffPair-100 be 0.1 mm wide with a 0.1 mm gap
and 0.1 mm clearance inside `NECK_M1_ETH`, `NECK_M1_PCIE`, `NECK_U1`, `NECK_JACK` (track_width min 0.2 elsewhere).
The pair already carried its gap there (`Pair.areaGap`, read by `Kicad.pairs`); the wide net kept 0.614 mm
(`Rules.fixedWidth`: no local rule narrows it). The areas are not only at the pins: `NECK_M1_ETH` 6.8 by 4.8 mm,
`NECK_M1_PCIE` 4.8 by 6.0, `NECK_U1` 7.5 by 10.3, `NECK_JACK` 21.8 by 9.7.

**The switch** (off; `PairNets.NECK`, `Neck`, `necks`, `sideOf`, `runs`; `Locals.fixedNecks`):

- In the join, for each area of `areaGap` the width (`drawnIn`, the rule's opt) and the clearance (`Rules.pair`,
  or the area's gap and the margin, the larger) of P and N there: 0.1 and 0.101, half-pitch 0.1005, the wide net
  0.301. The area shrunk by the band (the side's move in, 0.104, and a trace's width: 0.309) is a local area of its
  own, the **core**, in which the wide net narrows (`Locals.fixedNecks`, honoured by `Locals.width` and the
  signature; no other local rule touches a fixed net). Why a band: outside the area the rules ask 0.2 between P and
  N and 0.2 of width, so the move from one pitch to the other must lie inside the area, where the wide trace was
  routed full: the sides cannot narrow at the area's edge without leaving the room the routing kept.
- In the split, a side's line is cut where the centre crosses a core's edge; each stretch is offset at its pitch,
  and the side leaves the wider pitch as far before the edge as it moves in (45 degrees). Each side is drawn in
  stretches cut at the area's edge, narrow inside (`runs`; one wire a stretch, only the full-width ones offered to
  the skew's meanders). `laidBadly` takes the room as routed (narrow in a core), each stretch at its width for the
  room, and the two sides apart by the neck's gap where either is inside the area. A lead keeps the neck's gap only
  if all of it lies inside the area.
- Not changed: the ends (launch, fan-in, ports) are made at the full pitch; an end in a core has its sides move in
  from past the pads to the narrow pitch. The vias keep their spacing.

Without the switch nothing changes: no necks, `sideOf` is `offset`, one stretch a side, the same wire numbers.
Unit test `PairNeckTest` (5: the move at 45 degrees in and out, the stretches cut at the area's edge, without
necks the offset itself, the wide net narrowing only in its areas), passing with `PairFaceTest`. The join alone on
the mainboard (scratch `NeckLook`, in the scratchpad, 32 s, 1.1 GB): each of the nine pairs has the four necks, the
wide net 0.301 at a core's centre and 0.614 outside. Docs: `docs/switches/routing/` (the paragraph and a picture to
scale, `sw-pairs-neck.svg`).

**Queued** (`night8/neck.sh`, after `after.sh`, jar `night8/rr-neck.jar`): `nkoff0` (the switch off, the pairs
alone, seed 0; its SES against `fc0`'s), `nk0` to `nk2` (the pairs alone with it, against `fc0` to `fc2`), `jn0`
to `jn2` (the J1604 subset with it, against `jp0` to `jp2`), and KiCad's check of `nk0` and `jn0` (the widths and
gaps inside the areas as KiCad measures them).

**18:45 to 19:05, a smoke run before the night** (the user: "do 1 and 2"). The four Ethernet pairs and
PCIE_MPU_TX (`night8/smoke/s.nets`, 10 nets; J1603 in `NECK_M1_ETH`, the magjack J1601 in `NECK_JACK`, J1604 and
U1), `-Xmx2g`, one worker, portfolio 2, seed 0, beside Glasgow (2.5 to 2.8 GB, 2 min):

| Run | Routed | Laid | Not laid |
|---|---|---|---|
| `off` (no neck) | 30/31 | 5 | |
| `on` (neck) | 26/31 | 3 | ETH_TRD2 "P and N would cross at an end"; ETH_TRD0 open in the routing ("the room came after it was last tried") |
| `on2` (neck, `round` mended) | 28/31 | 4 | ETH_TRD0, as in `on` |

ETH_TRD2's route leaves the magjack's end (pitch 2.03 mm) north, swings east and comes back south past P's pad,
crossing the pads' line 2.03 mm from the end's middle, 1.0 mm beyond P's centre: narrow there (in `NECK_JACK`'s
core), it fits where the full width never did. The split's test of a route going round its own end (`round`, of
`pairs.startTurn`) asks the crossing to be 1.5 pitches out (3.05 mm), so it took the pair for crossed. **Mended
under the switch only** (`nkoff0` must stay byte-identical with `fc0`): with `neck` the crossing need only lie
beyond the two pads (their copper along the pads' line). KiCad on `on2` (`smoke/k-on2`): **no error**; 22 stretches
drawn at 0.1 mm, 10 at 0.205; one dangling track of PCIE_MPU_TX_P at U1 (146, 138), 1.5 mm, which `off` has as well
(not the neck's). ETH_TRD0's loss is the routing's, one seed on two variants: the night's runs judge it.
`night8/rr-neck.jar` was rebuilt with the mend before `neck.sh` started. The night's report: `night8/read.py`.

### 2026-12-08, 19:10 to 19:25: a review of the day's pair code, three mends

An independent reading of the day's changes (faceApart, neck, the removal of `viaPitches.late`; code only, nothing
run) found three faults, all under `pairs.neck`; the off case it found unchanged (the same lists, the same order,
`Locals` doing nothing without necks).

1. **`round` with `neck` let a side come within clearance of the end's outer pad.** The mend of 18:45 accepted any
   crossing of the pads' line beyond the pads' copper; at the crossing the side nearer the pads lies half the
   wide trace in, and nothing else checks it (the room holds the end's pads, the last check leaves a pair's own
   pads out). Now the crossing must lie beyond the pads by half the wide trace and the clearance, both as they
   are where it crosses, on its layer (a neck's in its core, the pair's elsewhere). ETH_TRD2 at the magjack still
   passes: on `smoke/k-on2` its traces keep 0.30 and 0.42 mm from the other net's pads (rule 0.1).
2. **The 64 areas.** `necks` added areas up to the 64th, and `Router.neck`, after the join, adds its own without a
   check: a board near the limit would end in an exception. `necks` stops at 62, as the others do.
3. **A neck with a wider gap but narrower traces** (h above the pair's half) was made, and every route through it
   then refused (the band assumes the sides move in). Such a neck is not made; the pair keeps its width there
   (and breaks the area's gap rule, as without the switch).

Also left as found: the taper's cut at a core's entry is capped by the line so far, not the last wide stretch
(legal, not 45 degrees); and `laidBadly` compares `d - clearance` where it compared `d` with `clearance`, which
can differ within an ulp of the threshold (`nkoff0` against `fc0` tests that). Compiled, not yet tested
(Glasgow takes 16.8 GB): the tests run in `after.sh` before the neck runs, or at the end of `now.sh`. `night8/rr-neck.jar`
rebuilt at 19:21 (the jar of 18:48 kept as `rr-neck-1848.jar`).

### 2026-12-08, 18:12 to 22:22: Glasgow whole with the four at the plain default (`glasgow-n8-p4`)

`night8/run.sh`: `rr-685d00e.jar`, `-Dwe.pairs=true -Dwe.pairs.viaAhead=-0.5 -Dwe.pairs.boneFirst=true
-Dwe.pairs.again=true -Dwe.pairs.again.passes=1 -Dwe.pairs.loose=true`, the via at the plain default (46, no
`late`), `--heat 8`, `-Xmx15g`, seed 0. 4:09:32, 17.1 GB resident (`time.txt`). Against the default without pairs
(`glasgow-n5-v`) and the three with `late=8` (`glasgow-n7-pa`); report `night8/read.py` (its count of laid pairs
mended at 22:30: it looked for a `pair ` prefix the report lines do not have, and names hold spaces):

| Run | Routed | Open a variant | Pairs laid | KiCad open | KiCad errors | Wall |
|---|---|---|---|---|---|---|
| `glasgow-n5-v` (no pairs) | **1313 / 1334** | 247 | | **19 in 18 nets** | hole_clearance 1, starved_thermal 95 | 132 min |
| `glasgow-n7-pa` (the three, `late=8`) | 1287 / 1334 | 342 | 0 | 45 in 33 nets | hole_clearance 1, starved_thermal 89 | 352 min |
| `glasgow-n8-p4` (the four, plain via) | 1302 / 1338 | 358 | 1 (Z12, from a port) | 30 in 26 nets | hole_clearance 1, starved_thermal 93 | 250 min |

`pairs.loose` takes the ADC pairs with no end (A1, A4, the four `raw`) as loose nets, as asked, and the count
comes up from 45 to 30 KiCad open; 27 of 29 pairs end as loose nets (the sixteen LVDS but Z12, A2, A3, /USB, the
four Vin: "as a pair it stayed open in a first routing"). Still 11 open behind the routing without pairs, and one
pair laid. **Pairs on Glasgow is still not a gain**: what stands in the way is the corner's pairs, a wide net of
0.65 mm where Glasgow's traces are 0.09 mm (above).

### 2026-12-08, 22:22 to 22:27: `faceApart` on the nine pairs alone (`face.sh`)

`rr-face.jar`, `round/mb18.nets`, `--workers 2 --portfolio 8`, seeds 0 to 2, without (`fc`) and with
`-Dwe.pairs.faceApart=8` (`fk`): every run **38/39, all 9 pairs laid**, 2 min, 4.8 GB; **the SES the same with
and without** on every seed. With the switch ETH_TRD1 reports "ends facing another pair's: 1 one way, 0 the other;
first sigma -1", the facing the default order takes as well, so nothing changes. The subset no longer loses
ETH_TRD3 at J1603 (the older jar's `sv0` to `sv2` laid 8 of 9): this test cannot judge `faceApart`; only whole
runs of the mainboard can, where ETH_TRD3 was lost in 6 of 8.

### 2026-12-08, 22:27 to 23:04: the J1604 subset, and the tests (`after.sh`)

`night8/j1604.nets` (51 nets: the nine pairs and the nets along the PCIe pairs' path), `rr-face.jar`, plane vias,
4 GB, seeds 0 to 2, pairs alone (`jp`) and with the three (`j3`): `jp` **115/118**, 8 of 9 laid, 5 min; `j3`
**117/118**, 8 of 9 laid, 9 min, on every seed. The pair not laid is **ETH_TRD3 at J1603** every time: `jp` "routed
as a pair, open" ("no room in 3 gaps ... between pad J1603-1 and pad J1603-4/J1603-6; 1 trace in the way"), `j3`
routed again as two loose nets. **No pair broke a rule at J1604** (the six "spacing ... (pair)" cases of the whole
runs): the subset does not show the drawing's fault there. It does show the J1603 loss the nine pairs alone no
longer show, so `faceApart` is tried on it (`night8/face2.sh`, after the bench check: `jf0` to `jf2`). Read.py
mended: a pair routed as two loose nets was shown as "laid".

**The tests** (the tree with the three mends of 19:10): **307, no failure, no error**.

### 2026-12-08, 23:04 to 23:19: `pairs.neck` (`neck.sh`, `rr-neck.jar` of 19:21, the three mends in)

The neck's switch `-Dwe.pairs.neck=true`, plane vias, 4 GB, seeds 0 to 2:

| Test | Without | With the neck |
|---|---|---|
| Off: `nkoff0` (rr-neck.jar, no switch) against `fc0` (rr-face.jar) | | **the same SES** |
| The nine pairs alone (`fc` / `nk`) | 38/39, 9 of 9 laid, every seed | 38/39, 9 of 9 laid, every seed (the SES differs: drawn narrow in the areas); KiCad on `nk0` **no error** |
| The J1604 subset, pairs alone (`jp` / `jn`) | 115/118, 8 of 9 (ETH_TRD3 open at J1603), every seed | **117/118, 9 of 9 laid**, every seed; KiCad on `jn0` **no error**, coupled 92 % of the length (median 96 %, 7 of 9 at 80 % or more) |

**The neck lays ETH_TRD3 at J1603** where without it the pair finds no room between J1603-1 and ETH_TRD1's end:
narrowed inside `NECK_M1_ETH` (0.1 mm traces, 0.1 gap) it fits; coupled 98 %, skew 0.112 mm (not tuned, inside
Ethernet's 0.15). The routing adds 2 connections a seed (+6 over three), as the three switches do (`j3`), but
as a pair, not as two loose nets. The off case is unchanged byte for byte. **Next:** whole mainboard runs with
the neck (several seeds), where ETH_TRD3 was lost in 6 of 8, to judge it as a default candidate.

### 2026-12-08, 23:19 to 23:37: the bench check of taking `viaPitches.late` out (`bench.sh`)

`bench-cb/before.jar` (with the code, off) against `bench-cb/nolate.jar` (5deaa20, without it), the nine boards of
`boards/`, `--workers 4 --portfolio 8`: **every SES the same byte for byte**. The removal changes nothing at the default.

### 2026-12-08, 23:37 to 23:46: `faceApart` on the J1604 subset (`face2.sh`)

`rr-face.jar`, pairs alone with `-Dwe.pairs.faceApart=8` (`jf0` to `jf2`) against `jp0` to `jp2`: **the same SES
on every seed**, 115/118, ETH_TRD3 "routed as a pair, open" at J1603 as without. The switch counts ETH_TRD1's ends
facing another pair's (1 one way, 0 the other) and takes sigma -1 first, ETH_TRD3's (0, 1) sigma 1: the order the
default takes too, so nothing changes. Where ETH_TRD3 is lost, its cause is not the facing `faceApart` decides;
the neck lays it (`jn0` to `jn2`). **`faceApart` gains nothing on any test: a candidate for taking out** (the
user's decision; it stays off).

### 2026-12-08, 23:46, to 2026-12-09, 04:40: the whole mainboard, pairs alone, without and with the neck (`mbneck.sh`)

`rr-neck.jar` (19:21), `-Dwe.pairs=true -Dwe.pairs.debug=true`, `--heat 8`, `-Xmx16g`, `-Dwe.check.local=true`,
seeds 0 to 2, two at a time (1:27 to 1:40 a run, 18.0 to 18.2 GB resident); without (`mb-n8-p S`) and with
`-Dwe.pairs.neck=true` (`mb-n8-k S`). KiCad by `tools/kicad_check.sh`:

| Run | Routed | KiCad open | KiCad errors | Pairs laid | Pairs not laid |
|---|---|---|---|---|---|
| `mb-n8-p0` | 1220 / 1243 | 22 in 22 nets | skew 1 | 7 | ETH_TRD3, ETH_TRD0 |
| `mb-n8-p1` | 1221 / 1243 | 21 in 19 nets | skew 1 | 7 | ETH_TRD3, ETH_TRD0 |
| `mb-n8-p2` | 1221 / 1244 | 21 in 18 nets | 0 | 6 | MPU_PCIE_RX, ETH_TRD2, ETH_TRD3 |
| `mb-n8-k0` | 1219 / 1243 | 23 in 22 nets | skew 1 | 8 | PCIE_REFCLK (1 pad not reached) |
| `mb-n8-k1` | 1217 / 1243 | 26 in 23 nets | 0 | 7 | PCIE_MPU_TX (open), ETH_TRD2 (refused by the pair check) |
| `mb-n8-k2` | 1219 / 1243 | 23 in 22 nets | skew 1 | 8 | PCIE_REFCLK (1 pad not reached) |

(For comparison, without pairs: `mb-n7-d0`, `-d1` 1224 / 1225, KiCad 18 / 16 open.) **With the neck the four ETH
pairs are laid** (ETH_TRD3 in all three, lost in all three without; ETH_TRD0 in all three, lost in two), 23 pairs
laid over three seeds against 20, and no clearance error from KiCad. **But the board counts are worse**: routed
1218.3 against 1220.7 on average, KiCad 24.0 open against 21.3. `mb-n8-k0` and `mb-n8-k2` have **the same SES**,
byte for byte, from different seeds (their logs differ in the order of the debug lines): two seeds that end in
the same routing, so the neck has two distinct results here, not three. `mb-n8-p2` counts 1244 connections (a
lead of a pair counted once more). The skew error is a pair not tuned (no room for its meander).

**`mb-n8-k1`'s ETH_TRD2, a false refusal.** "routed as a pair, but its copper comes 0.0000 mm from a trace of ?
where the rules ask 0.1000: left open". The debug line: ETH_TRD2's P, 0.1 wide on B.Cu at (45.6, -71.3) to
(46.2, -74.0) (J1601, between pads 3 and 4, inside the jack's neck), against net 983, **short by 0.155 mm**. Net
983 has no name: it is the wide net of another ETH pair not yet split (the pairs are split one by one). The last
check (`PairCheck.breaks`) drew it at the pair's full width, 0.614 (`widths`, "a wide trace not yet split, at
its width"), where the neck routed it at 0.301: (0.614 - 0.301) / 2 = 0.157, the shortfall. **Mended (uncommitted,
2026-12-09):** the check draws a wide net not yet split as it was routed, `PairNets.wideAt` in each stretch cut at
its necks' cores (the narrow width in a core, the full width elsewhere); with the neck off a pair has no necks and
the drawing is the same as before. A test (`PairCheckTest.anotherPairsWideTraceCountsNarrowInItsNeck`). **Not
mended yet:** `PairTune.near` draws such a wide net at the same full width, for the room of a meander and in
`PairTune.clear` (copper of a pair laid outside the room its routing kept); it too can only refuse, the same way.

### 2026-12-09, 04:45 to 05:11: the mend of the pair check, tests and the neck's subsets (`neck2.sh`)

**The tests** (the tree with the mend): **308, no failure, no error**. `rr-neck2.jar` (04:52), `neck.sh`'s runs
again (`night8/neck2/`, 4 GB, beside two mainboard runs): **`nkoff0` the same SES as `fc0`** (the switch off);
**`nk0` to `nk2` and `jn0` to `jn2` the same SES as before the mend**, 38/39 and 117/118, 9 of 9 laid. The subsets
had no false refusal for the mend to lift; only a whole run can show it (`mb-n8-k1`'s ETH_TRD2).

### 2026-12-09, 04:41 to 08:04: the same, seeds 3 and 4 (`mbneck2.sh`)

The same jar and settings, seeds 3 and 4 (1:28 to 1:40 a run, 18.0 to 18.2 GB):

| Run | Routed | KiCad open | KiCad errors | Pairs laid | Pairs not laid |
|---|---|---|---|---|---|
| `mb-n8-p3` | 1224 / 1245 | 18 in 17 nets | 0 | 8 | ETH_TRD3 |
| `mb-n8-p4` | 1220 / 1244 | 22 in 18 nets | 0 | 7 | MPU_PCIE_RX, ETH_TRD3 |
| `mb-n8-k3` | 1219 / 1243 | 23 in 21 nets | 0 | 6 | MPU_PCIE_RX, PCIE_REFCLK, ETH_TRD2 (the false refusal again) |
| `mb-n8-k4` | 1218 / 1243 | 24 in 22 nets | 0 | 8 | PCIE_MPU_TX (ETH_TRD3 laid, not tuned: 0.056 mm apart) |

**Over the five seeds:** without the neck routed 1221.2 on average, KiCad 20.8 open, 35 pairs laid of 45; with
it 1218.4, **23.8**, 37. ETH_TRD3 is laid in all five with the neck and in none without. The neck moves the
loss from the ETH pairs at J1603 to the PCIe pairs (with it PCIE_MPU_TX, PCIE_REFCLK or MPU_PCIE_RX lost in every
seed) and costs about three connections of the board. ETH_TRD2's false refusal (above) struck in two of five
(`k1`, `k3`); `mbfix.sh` routes those two seeds again on `rr-neck2.jar` (`mb-n8-f1`, `-f3`, one at a time, the
user: past 09:00 at most 16 to 18 GB). No two SES of these ten are the same but `k0` and `k2`.

### 2026-12-09, 08:30: `faceApart` taken out

The user: "Yes, take it out" (no effect on any test). The code (`FACE_APART`, `Nominal`, `nominals`,
`facingOthers`, the reordering of the two ways in `join`) and `PairFaceTest` removed; the removal leaves that part
of `PairNets` as it was before 1eb2bb9; the tests: 304, no failure. Its row and explanation in `docs/switches/routing/` say "taken out", with
what it did; `tried.md` has it, and `night8/face-apart.patch` puts it back.

### 2026-12-09, 07:56 to 10:41: seeds 1 and 3 with the neck on the mended jar (`mbfix.sh`)

`rr-neck2.jar` (the pair check mended), otherwise as `mb-n8-k1`, `-k3` (1:21 and 1:22, 18.1 GB):

| Run | Routed | KiCad open | KiCad errors | Pairs laid | Pairs not laid |
|---|---|---|---|---|---|
| `mb-n8-f1` (against `k1`) | 1219 (1217) | 24 in 21 nets (26) | 0 | 8 (7) | PCIE_MPU_TX |
| `mb-n8-f3` (against `k3`) | 1221 (1219) | 21 in 19 nets (23) | skew 1 | 7 (6) | MPU_PCIE_RX, PCIE_REFCLK |

**The mend does what it should and nothing else:** ETH_TRD2 laid in both, +2 routed and -2 KiCad open each, the
other pairs as before; no "pair check" refusal left in either log, no clearance error by KiCad. In `f3` ETH_TRD2 is
laid "not tuned: no room beside the shorter trace for its meander" (KiCad's skew error): possibly the same fault
in `PairTune.near` (T30). **Five seeds with the neck, mended** (`k0`, `f1`, `k2`, `f3`, `k4`): routed 1219.2,
KiCad 23.0 open, 39 pairs laid of 45; without the neck 1221.2, 20.8, 35. The neck lays four more pairs over
five seeds and costs 2 connections and 2.2 KiCad open a seed: still not a gain for the board.

### 2026-12-09, 11:50: where the neck's loss lies, by cause (the ten runs' JSON, no run)

The `why` lists of `mb-n8-p0` to `-p4` (no neck) and `k0`, `f1`, `k2`, `f3`, `k4` (neck, mended), every open
connection by cause, a pair's (the wide net, a lead) apart from a plain net's. (`k0` and `k2` are the same SES, so
the neck's five are four results, one counted twice. The lead "PCIE_FPGA_TX_P (to b), no way at all" is left out:
it is in every run's list and is not open, see below.)

| | No neck (5 runs) | Neck (5 runs) |
|---|---|---|
| Pairs' connections open | 10: ETH_TRD3 5 (no room at J1603, ETH_TRD1's trace in the way), ETH_TRD0 2 and ETH_TRD2 1 ("the room came after it was last tried"), MPU_PCIE_RX 2 (its trace broke a rule) | 6: PCIE_MPU_TX 2 (its via does not fit), PCIE_REFCLK 3 (a lead with no room on B.Cu twice, its trace broke a rule against its own lead once), MPU_PCIE_RX 1 (no room at J1604) |
| Plain connections open, a run | 17, 16, 15, 17, 18: **83** | 21, 20, 21, 16, 21: **99** |
| ... by cause | no room in a gap 42, across traces 12, broke a rule 17, via does not fit 8, there is room now 2, walled 2 | no room in a gap **55**, across traces 13, broke a rule 11, via does not fit **18**, walled 2 |
| ... with an end at U1 | 6, 2, 3, 1, 3: **15** | 7, 8, 7, 5, 6: **33** |
| ... with a pair's copper among what is in the way | 1 | 4 |
| Balls with no way out, at the end (`stuck`) | 0, 2, 1, 1, 2: 6 | 5, 2, 5, 1, 2: 15 |
| Plane vias named in the way | 24 | 55 |
| First gap without room round U1 (x 120 to 180, y -160 to -120) | 9 | 24 |

**The neck's loss is at the FPGA and nowhere else.** The pairs themselves do better with it (6 open against 10, no
Ethernet pair open in any run). The plain nets lose 16 connections over five runs, and those with an end at U1
alone lose 18: away from U1 nothing is lost. The ways out laid before the routing are the same with and without
(92 of 93, 218 of 227 dog-bones in `p0` and `k0`), so the loss comes in the routing: more connections at U1 with
no room in a gap or no room for their via, and only 4 of the 99 name a pair's copper in the way. The nets open in
three runs or more with the neck: /mpu/MPU_3V3 (8, as without: 7), SB15 4, FPGA-INT-RQST-L, LED8 and LED12 3 each,
all at U1's balls (RN801, RN1101).

**What is not known:** how the neck does it. Not tested, by reading only: in `NECK_U1`'s core (7.5 by 10.3 mm,
over the balls of the PCIe pairs) the wide net is 0.301 mm where it was 0.614, so it passes gaps of the ball field
it could not pass before, and the routing of the plain nets round it changes from the first round on. That only 4
opens name a pair says the pairs are not what stands in the way at the end.

**The next test, when wanted** (a scratch property, no feature: the neck in every area but `NECK_U1`): it needs
whole mainboard runs to show (the loss is of the whole board's routing at U1; the pairs' subsets do not have it),
so five seeds of 1:25 at 18 GB, a night's work. If the loss goes and ETH_TRD3 stays laid, the neck is a gain
where the areas are at connectors, and U1's area is the open question.

**Found on the way, mended:** every whole run with pairs lists "PCIE_FPGA_TX_P (to b): U1-B4' -> U1-B4>: no way
at all" among the open connections, while the pair is "routed as a pair, tuned" and KiCad has the net connected.
The lead is joined after the routing by a straight 0.3 mm piece (`joinNear`, 2026-12-04), which takes the
connection out of the open list; its reason stayed in the routing's `why` list, which the split handed on
unchanged. `PairNets.split` now drops the reason of a connection the routing left open and the split has made.
`routed` was right already (the count uses the open list); the report and the JSON's `why` had one too many.

### 2026-12-09, 14:30: the neck in every area but `NECK_U1`, prepared for the night (the user: "Neck: yes to the night of runs")

The question from the reading by cause above: is the neck's loss of plain nets at U1 made by the pairs running
narrow inside `NECK_U1`? The test: the neck in `NECK_M1_ETH`, `NECK_M1_PCIE` and `NECK_JACK` as it is, the pair
at its full width in `NECK_U1`, on the five seeds of last night.

**The scratch jar** (`day9/rr-neckx.jar`, not in the tree): `day9/rr-h.jar` (the tree of 14:25: 2af6767, a
variant that fails left out, R3) with `PairNets` compiled from `day9/neckx/src` (the difference:
`day9/neckx/neckx.patch`): `PairNets.necks` passes over an area named in `-Dwe.x.neckNot=NAME[,NAME]`. `necks` is
the one place a pair's necks are made; the switch's other effect (a route narrowed in a neck may go round its end
closer, `PairNets` near line 3072) is not changed by the property.

**Tonight** (`day9/night9.sh`, after the baseline's two runs): `mb-n9-x0` to `-x4`, `-Dwe.pairs=true
-Dwe.pairs.debug=true -Dwe.pairs.neck=true -Dwe.x.neckNot=NECK_U1`, seeds 0 to 4, heat 8 under 16 GB, as last
night's; and `mb-n9-k0`, the same jar and seed 0 without the property, which should give `mb-n8-k0`'s SES byte for
byte (then last night's controls `mb-n8-p0` to `-p4` and `k0`, `f1`, `k2`, `f3`, `k4` stand for the day's jar). To
read: routed and KiCad's open against both controls, the plain connections open with an end at U1 (15 without
the neck, 33 with), and whether ETH_TRD3 is laid at J1603.

**The scratch jar checked on the subsets** (14:31 to 14:40, `day9/neckx/runs`, seed 0, 4 GB, two at a time):

| Run | Property | Result | Against |
|---|---|---|---|
| `nk0same` (the nine pairs, the neck) | none | 38 / 39, 9 pairs | the SES of `neck4/nk0`, byte for byte |
| `nk0none` | all four areas named | 38 / 39, 9 pairs | the SES of `neck4/nkoff0` (no neck), byte for byte |
| `nk0u1` | `NECK_U1` | 38 / 39, 9 pairs | differs from `nk0` |
| `jn0u1` (the J1604 subset, the neck) | `NECK_U1` | 117 / 118, 9 pairs | differs from `neck4/jn0` |

So the jar is the day's jar where the property is not given (and neither R3 nor the variant left out moves a
pairs subset), an area named has no neck, and with every area named the routing is the one without the switch.
On both subsets the count is the same with and without `NECK_U1`'s neck.

### 2026-12-09, 23:55, to 2026-12-10, 05:35: the neck in every area but `NECK_U1`, five whole mainboard seeds (`day9/night9.sh`)

`day9/rr-neckx.jar`, `-Dwe.pairs=true -Dwe.pairs.debug=true -Dwe.pairs.neck=true -Dwe.x.neckNot=NECK_U1`, seeds 0
to 4 (`mb-n9-x0` to `-x4`), `--workers 8 --heat 8`, `-Xmx16g`, the state check on, two at a time (1:43 to 1:54
a run, 18.0 to 18.2 GB resident, every measure OK). Read by `python3 -I build/eval-2026-11-17/day9/neckread.py`,
which counts every open connection that is not a pair's as plain (so its counts for last night's runs are 2 a
run higher than the reading of 2026-12-09, 11:50, which left some out; the three sets here are counted alike).

| Run | Routed | KiCad open | Pairs laid | Not laid | Plain open | ... at U1 |
|---|---|---|---|---|---|---|
| `mb-n9-x0` | 1223 / 1243 | 18 in 17 nets | 7 | PCIE_MPU_TX, PCIE_REFCLK | 16 | 6 |
| `mb-n9-x1` | 1220 / 1243 | 22 in 20 nets | 8 | PCIE_REFCLK | 19 | 3 |
| `mb-n9-x2` | 1223 / 1243 | 19 in 16 nets | 9 | none | 18 | 7 |
| `mb-n9-x3` | 1221 / 1245 | 21 in 20 nets | 8 | ETH_TRD1 | 20 | 4 |
| `mb-n9-x4` | 1220 / 1243 | 22 in 20 nets | 6 | MPU_PCIE_RX, PCIE_MPU_TX, PCIE_REFCLK | 18 | 8 |

| Over five seeds | No neck (`mb-n8-p0`..`p4`) | Neck everywhere (`k0`, `f1`, `k2`, `f3`, `k4`) | Neck but `NECK_U1` (`mb-n9-x0`..`x4`) |
|---|---|---|---|
| Routed, a run | 1221.2 | 1219.2 | **1221.4** |
| KiCad open, a run | 20.8 | 23.0 | **20.4** |
| Pairs laid, of 45 | 35 | 39 | 38 |
| ETH_TRD3 laid at J1603 | 0 of 5 | 5 of 5 | **5 of 5** |
| Plain connections open | 93 | 103 | 91 |
| ... with an end at U1 | 15 | 36 | 28 |
| ... by cause | no room in a gap 47, broke a rule 19, across traces 12, via 8, fits 5, walled 2 | gap 56, via 20, across 13, rule 12, walled 2 | gap 49, via 14, rule 13, across 12, walled 3 |
| Pairs' connections open | 0 | 2 | 5 |
| Balls with no way out at the end | 6 | 15 | 10 |
| Plane vias named in the way | 25 | 57 | 44 |

**Reading.** Without the neck in `NECK_U1` the board counts are those of no neck (routed 1221.4 against 1221.2,
KiCad 20.4 open against 20.8), and the neck's gain at the connectors stays: ETH_TRD3 is laid on all five seeds,
38 pairs against 35. The loss of 2 routed and 2.2 open that the neck everywhere showed is gone. The plain
connections open with an end at U1 are still more than without any neck (28 against 15) while the plain total
is not (91 against 93): the opens moved towards U1, they did not grow. The PCIe pairs at U1 are what is lost
now (PCIE_REFCLK 3 times, PCIE_MPU_TX 2, MPU_PCIE_RX 1; and ETH_TRD1 once, on seed 3), where the neck everywhere lost PCIE_REFCLK 3 times,
PCIE_MPU_TX 2 and MPU_PCIE_RX 1 too: the neck inside `NECK_U1` did not lay them either.

So the answer to the question of 2026-12-09 is yes: the neck's loss of plain nets comes with the pairs running
narrow inside `NECK_U1`, and the neck in the other three areas is a gain by itself. What it means for the
switch: `we.x.neckNot` is a scratch property in a scratch jar; the feature would be the neck taken only where it
helps the pair reach its pads (an area at a connector), or `NECK_U1`'s neck made to cost the plain nets nothing.
One seed set, five runs a side; the difference of 0.4 open a run to no neck is inside the noise.

**The control** `mb-n9-k0` (the neck everywhere, seed 0, the day's jar): 1219 / 1243, KiCad 23 open in 22 nets,
every variant's open count and vias as `mb-n8-k0`'s, but the SES differs in one wire: a pair's tuned trace on
B.Cu whose meander stands at another place along the same trace. The day's changes to the pairs' copper (X5)
are in the jar; the routing is the same, so last night's controls stand.

### 2026-12-10, 16:50: what the pairs phase is to be judged against: the pairs laid by hand and locked

The user (`decisions.md`): a board that has pairs needs them; with the pairs phase off they are laid by hand
before the routing, "which probably means a worse result?" So the columns "without pairs" of the tables above
(each net of a pair routed by itself: KiCad finds those coupled over a median of 8 % of their length) are no
result a board could be built from, and the pairs phase is to be measured against the board with its pairs
laid by hand, locked, and the rest routed.

**The board** (`day10/pairs_fixed.py OUT`, to `day10/mbp/`): a copy of the test board
(`boards-large/omnibone-mainboard.*`) with the tracks of the 18 pair nets read from the designer's routed
board (`ref/mainboard-designers.kicad_pcb`) and added, locked: 455 track pieces, all on F.Cu, no via; the 36
pads of those nets stand where the designer's do. By the pad census the 18 nets are whole (2300 open in 694
nets against 2318 in 712 without them). The DSN has them as 438 wires of `(type fix)`; but for its first line
the rest of the DSN is the test board's.

**A defect found on the way, mended: a kept trace joined nothing.** The router read a fixed trace as an
obstacle of its net and made the net's connections all the same: on the nine pairs' nets alone
(`day10/sub-pairs.log`) it routed 29 of 39 round the locked pairs, a second time. So a pair laid by hand and
locked was routed again beside itself. Mended: an obstacle read from a DSN's fixed wire or via is `wired`
(`board.Obstacle`), and `plan.Context.decompose` takes the pads such copper joins, through a chain of it and
across layers by a kept via, as joined already (`Context.wired`; a ball's dog-bone via stands for the ball).
The same nets with the mend (`day10/sub-pairs2.log`): 20 of 21, the 18 connections of the pairs gone (the one
open is U10-5, which no trace reaches), no copper of a pair net in the session, the measure OK. Tests:
`KeptWiringTest` (four: a kept trace, one not fixed, a chain through a kept via, two layers with no via); the
suite 328, all passing (16:47). `docs/using/`: two places say it. A first baseline run without the mend
(`mb-n10-h0`, started 16:31) was stopped after 4 minutes when the test on the pairs' nets showed the defect.
Not mended: the report on the pairs says "coupled 0 %" for a pair that is on the board (it reads the
router's own traces only).

**The run**: `day10/fixed.sh mb-n10-h0 0 4 8g` (the defaults, seed 0, `--heat 4`, `-Xmx8g`, `day10/rr-t.jar`),
started 16:47; KiCad's check with the pairs put back after the session's import (`day10/check_fixed.sh`).

### 2026-12-10, 17:15: the bench unchanged; the router's own pairs locked; Glasgow's board; the night's set

**The bench with the kept traces' mend** (`day10/bench11.sh`, `day10/rr-t.jar` against `day9/bench10/s`): the
nine boards' SES the same byte for byte (none has a kept trace). KiCad's session import keeps locked tracks
(455 before, 455 after, `day10/import_fixed.py`): lock, route, import works as `docs/using/` says.

**The user's design for pairs** (`decisions.md`, 2026-12-10): pairs first; a pair that cannot be laid on the
nearly empty board ends the run early (a switch turns that off), with the pairs that were laid going back to
KiCad; a pair once laid may be moved but never left unconnected. Measured first in its plain form, the pairs
locked after their own stage, which needs no new code:

- **The router's own pairs, laid alone, locked** (`day10/own/`): the 18 pair nets alone with `-Dwe.pairs=true
  -Dwe.pairs.neck=true` (`p0` to `p4`, seeds 0 to 4, `rr-t.jar`, 136 s each): 38 / 39 and 9 of 9 routed as a
  pair on every seed (`p0` is `day9/neck4/nk0` byte for byte). `own_fixed.py SES OUT` imports the session into
  a copy of the test board, takes off what is not of a pair net (2413 tracks and vias: plane vias, the other
  balls' dog-bones), locks the rest (1906 to 1943 track pieces, 6 vias; widths 0.205, and 0.1 in the necks)
  and exports the DSN: `own/mb0` to `mb4`. The 18 nets whole by the pad census; the router reads them as
  joined (`own/chk0`: 20 / 21 on the pair nets, the measure OK).
- **Glasgow with the designers' 29 pairs locked** (`day10/glp/`, `pairs_fixed.py OUT glasgow REF NETS`, the 58
  nets of `day10/glasgow-pairs.nets`): 752 track pieces and 68 vias on F.Cu, In2.Cu, In3.Cu, B.Cu; 1595 open
  in 503 nets against 1681 in 561 (the 58 nets whole). The designers' pairs use a via of 0.3 / 0.2 mm, which
  the export then names among the vias the router may use: the structure's via line is put back as the test
  board's (the padstack stays for the kept vias). The LVDS corner's 55 nets on it (`day10/glchk`): 153 / 165,
  no copper of a pair net in the session, the measure OK (the corner without pairs, each net by itself:
  159 / 194).

**The night's set** (`day10/night10.sh [HHMM]`, to start on the user's word; `fixed2.sh RUN SEED HEAT XMX
BOARDDIR NAME`, `check_fixed2.sh`): `mb-n10-o0` to `-o4` (the router's own pairs), `mb-n10-h1` to `-h4` (the
designer's; `-h0` is the day's run), `glasgow-n10-h`; heat 8, two at a time, about 1:55 a pair of runs, no new
pair after HHMM.

### 2026-12-10, 17:20: Glasgow was routed with a via and a pair the designers did not use

The user, on the kept pairs' smaller via: "If the designers made it work with the smaller via, why is this not
an option that worked?" Looked at (`ref/glasgow-designers.*`, `boards-large/glasgow.kicad_pro`):

| | The project's net class (what the router takes) | What the designers' board has |
|---|---|---|
| via | 0.45 / 0.3 mm | 0.3 / 0.2 mm for 1500 of 1532 vias (22 of 0.45 / 0.3, 9 of 0.4 / 0.3, 1 of 0.6 / 0.4) |
| a pair | 0.2 mm wide, gap 0.25: 0.65 mm over all | the LVDS pairs 0.09 mm wide over all their 474 mm; the project's list of pair sizes has 0.09 with gap 0.1: 0.28 mm over all |
| the board's minimums | via 0.3, hole 0.2, track 0.09, clearance 0.09 | |

The project's list of via sizes begins with 0.3 / 0.2: the designers picked it by hand and left the class as it
was. U8 is a BGA-256 at 0.8 mm with pads of 0.32 mm: 0.48 mm between two pads, which is a pair of 0.28 mm with
its clearance of 0.1 on each side, exactly; a pair of 0.65 mm cannot pass. On the copy only the class's track
width was set to the designers' (0.09, `boards.md`); the via and the pair's size were not.

**So every Glasgow figure so far** (the baseline `glasgow-n5-v`, KiCad 19 open; the pairs runs, "the pairs phase
lays almost none", "a pair is 0.65 mm wide where Glasgow's trace is 0.09") **is of a board asked for with a via
half again as large and pairs 2.3 times as wide as its designers'**. What I said of Glasgow's corner, that the
router's way of laying a pair is the cause, does not stand: with those sizes no router lays them. The command
line has `--via DIAMETER DRILL`; a pair's width and gap come from the class and the custom rules only.

The user on the two open points: 1 (the locked form measured first, the rule that a moved pair must be laid
again only if locked pairs cost connections): "Agree." 2 (the early stop on Glasgow): "Let's discuss."

### 2026-12-10, 17:55: Glasgow's pairs alone at the designers' sizes: 12 of the 16 LVDS pairs laid

The designers' LVDS pairs measured on their board: traces of 0.09 mm at 0.19 mm between centres (185 of 223 mm
of P), a gap of 0.10. A scratch copy with the class set to it (`day10/glsrc`, the project file changed as
JSON, reproduced byte for byte before the change: via 0.3 / 0.2, pair 0.09 with gap 0.1) and its DSN
(`day10/glv`, `tools/export_dsn.py`): against `boards-large/glasgow.dsn` only the via differs.
`boards-large/` is not changed.

**The 58 pair nets alone on it, the pairs phase on** (`day10/glown.sh`, `rr-u.jar`, seed 0, 8 variants, 4 GB;
`-Dwe.pairs.loose=true` in both):

| Run | More switches | LVDS pairs whole, of 16 | Time |
|---|---|---|---|
| `ga` | none | 4 | 1609 s |
| `gb` | `pairs.boneFirst`, `pairs.viaAhead=-0.5` | **12** | 393 s |

With the class's sizes the corner had 3 of 16 (2026-12-07). `gb` by pair, of 29: 17 laid as pairs (12 LVDS,
USB, ADC A2 and A3, Vin of banks B and D); 6 as two loose nets by `pairs.loose`, being no pair by their shape
(ADC A1 and A4: the ends 9.9 mm apart; the four `raw`: three pads a net and no two ends); 6 not laid:

- Z14, Z11: "too short to be laid as a pair: its ends, 9.70 (11.91) mm apart, leave no room between their
  ways out", then "no trace can leave an end of it".
- Z10: "no room in 7 gaps on its way (7 too narrow for its trace with nothing in it, the first on F.Cu
  between pad U8-G2 and pad U8-G1)". Between two pads of U8 there is 0.48 mm and the pair with its clearance
  asks 0.48: to look at, whether the pads' held arcs (grown by the chord's sag and 1 um, T18) make that gap a
  hair too narrow.
- Z6: its two ways in broke a rule beside Z3's pair (spacing 0.2734 where 0.2865 is asked; clearance 0.1075
  where 0.146).
- Vin of banks A and C: "P and N would cross at an end: left open".

And the session does not measure clean (`cli.Recheck`): trace-pad 0.0940 where 0.1 is asked, between Z9_P and
Z9_N on B.Cu at (155.926, -112.940), the pair's own two nets: at a gap equal to the clearance the laying of a
pair is 6 um short somewhere.

So with the sizes the board was designed for, the pairs phase lays three quarters of the LVDS pairs on the
empty board, and what is left is a short list of the router's own limits, each with a place. By the user's
rule the run would end here, naming the six.

**Tonight's Glasgow runs are of the corrected board** (`night10.sh` changed): `glasgow-n10-v` (`day10/glv`, no
pair locked: the board's new baseline) and `glasgow-n10-hv` (`day10/glpv`: the designers' 29 pairs locked, by
`pairs_fixed.py OUT glasgow REF NETS BASE`; 752 track pieces, 68 vias, the DSN's structure as `glv`'s). The
board with the class's via and the pairs locked (`day10/glp`) is not run.

### 2026-12-10, 18:25: the pairs that failed on Glasgow: four causes mended, 16 of 16 FPGA pairs laid

The user (18:00): "The others probably need fixes, can we start on those while it's day?"

**A correction of the entry above.** "Too short to be laid as a pair" was not why Z14 and Z11 failed: that
line of `-Dwe.pairs.debug` is of one attempt that was refused (the other side for P), printed for pairs that
were laid as well (Z3, Z1). Their ends at U8 had no way out, and the cause was Z10's (below). So the user's
rule for a pair that is too short ("route them not as a pair, but still fail the routing, allowing the
designer to check them, fix them, and re-route with them there", `decisions.md`) has no case on Glasgow; it
is to be built with the early stop.

Runs (`day10/glown/`, `glown.sh` and `glsome.sh NAME JAR NETS PROPS`, Glasgow at the designers' sizes
`day10/glv`, the 58 pair nets alone or 12 of them (`gl-six.nets`: Z14, Z11, Z10, Z6, Z3, Z9), seed 0, 8
variants, `pairs.loose`, `boneFirst`, `viaAhead=-0.5`; measured by `cli.Recheck`):

| Run | Jar | Nets | Routed | LVDS as pairs, of 16 | Measure |
|---|---|---|---|---|---|
| `gb` | `rr-u` (962f0ce) | all | 189 / 205 | 12 | trace-pad 0.0940 (Z9_P at Z9_N's via) |
| `gt` | `rr-u`, a property that does not exist | all | = `gb` byte for byte | | |
| `gp` | `rr-u`, `-Dwe.padArcs=false` | all | 193 / 205 | 12, the same four failing | |
| `s1` | `rr-v`: mend 1 | six pairs | 124 / 131 | 3 of 6 | OK (0.1003) |
| `s3` | `rr-w`, `-Dwe.pairs.wayOn=false` | six pairs | as `s1` | | (for the debug line of mend 2) |
| `s2` | `rr-w`: mends 1, 2 | six pairs | 129 / 132 | 6 of 6 (Z10, Z6 a lead open) | trace-pad 0.0950 (Z14_P at Z11_N's via) |
| `gx` | `rr-x`: mends 1 to 3 | all | 197 / 206 | **16** (Z6 a lead open) | holes 0.2434 where 0.25 is asked |
| `gy` | `rr-y`: mends 1 to 4 | all | 197 / 206 | **16** (Z6 a lead open) | **OK** (trace-pad 0.1001, holes 0.2620) |

The pad shapes are not it (`gp`: `we.padArcs=false` leaves the same four).

**1. A side of a pair and the other side's via** (`PairNets`: `Fat.viaClear`). The via of 0.3 / 0.2 has a
ring of 0.05 and the board's hole clearance is 0.16: the via asks 0.11 of foreign copper
(`Rules.viaClearance`), more than the clearance of 0.1. The pair's own geometry used the pair's clearance
there: the distance of its two vias, the turn at them, the wrap of a side round the other side's via, the
check of the laid sides. With the class's via (0.45 / 0.3, ring 0.075) the hole asks no more than the
clearance, so no board showed it. Now `viaClear` = the larger of the two, in all four places.

**2. A fan-in place shut in** (`PairNets.wayOn`, `-Dwe.pairs.wayOn`, on). Z10 (U8-N1 / U8-P2) met 4.4 mm inside
the array, between its columns 1 and 2 at row G / H, facing a gap of 0.48 mm where the pair with its
clearance asks 0.483 (0.09 + 0.101 + 0.09 and 0.101 each side: the margin of 1 um three times): "no room in
7 gaps on its way". `pairs.fanExit` saw the width ahead free. And its two lead-ins ran to that place along
the array's edge (x = 157.63 to 157.72) and between columns 2 and 3, the first of them in front of the ends
of Z14 (U8-L1 / L2) and Z11 (U8-M1 / M2), which then had no edge a trace may leave by (`-Dwe.pairs.debug` now
says so: "pair end U8-L1/U8-L2 on layer 0: ways out shut by {... pad 'U8-N1/U8-P2' of net 600 ... =462}"):
"no trace can leave an end of it". With `wayOn` the place is refused ("shut in 1"), Z10 starts at a port,
and all three are laid. **Not mended in itself: a lead-in laid in front of another end's way out** (the exit
of `exitOf` is kept from plane vias, `pairs.keepExits`, not from later ends' lead-ins); no case of it is
left on Glasgow or the mainboard.

**3. Meanders and set-apart vias** (`PairTune.near`, `PairNets` at `SPREADS`): the copper a meander keeps
from grew a via by the nets' clearance, not by what the via asks; the same for a pair's vias set apart at a
turn. Z14_P's meander stood 0.095 from Z11_N's via.

**4. Holes apart** (`Legal.holesApart`, `-Dwe.holesApart`, on; not of the pairs). Two vias of different nets
were kept apart by their copper only; the hole-to-hole rule was kept within a net. Rings of 0.05 and a
clearance of 0.1 give holes 0.2 apart where 0.25 is asked: a routed via of /ADC/A4_P 0.4434 mm from a plane
via of GND. Now the region where a via may stand leaves out a disc round each via of the board, and a plan's
new via is refused within that distance of a routed via, but only between via sizes for which the holes ask
more than the copper at the board's clearance: with the class's via (0.55 by both) and on the mainboard
(0.5 by the holes, 0.6 by the copper) nothing changes. **Every run of Glasgow with the small via before this
jar can have this fault** (none was made on the whole board yet).

What is left of the 29: Z6 laid with one lead-in to its ball open (U8-R1' to U8-R1, across its own P lead);
Vin of banks A and C, "P and N would cross at an end"; the six that are no pairs by their shape, routed as
two nets.

**The mainboard's nine pairs alone** with `rr-x` (`day10/own2/x0`, `own2.sh JAR NAME SEED`): the session of
`own/p0` byte for byte, 38 / 39, 9 of 9. **Tests**: 337 pass on the final tree (18:42, `day10/tests11.out`;
new: `PairRoutingTest.aPairsSideKeepsWhatTheOtherSidesViaAsks`, `plan.PairFanInTest` (4),
`plan.HolesApartTest` (3)). **Bench**: the nine bench boards with `rr-y` are `bench11`'s byte for byte
(`day10/bench12.sh`, 18:34). The jar of the final tree is `day10/rr-z.jar`, which the night's Glasgow runs
take (`night10.sh`, `fixed3.sh ... JAR`); the mainboard's keep `rr-t.jar`, as `mb-n10-h0`.

### 2026-12-10, 19:05: the mainboard with the designer's nine pairs locked, seed 0: KiCad 16 open

`mb-n10-h0` (`day10/mbp`, the defaults, seed 0, `--heat 4`, `-Xmx8g`, `rr-t.jar` = 83867b8; 16:47:39 to
19:04:47, 2:17:07 where 3:45 was expected, 9.5 GB):

| | Routed | KiCad, open | Pairs laid as pairs |
|---|---|---|---|
| `mb-n10-h0`, the designer's pairs locked | 1209 of 1226 | **16 in 14 nets** (all in signal nets, none in a plane net) | 9 of 9 (the designer's: coupled 91 % of the length, 7 of 9 at 80 % or more, skew at most 0.1) |
| the defaults, seed 0 (`mb-n7-d0`) | 1224 of 1243 | 18 | none (each net by itself) |
| the pairs phase, five seeds (`mb-n9-x0` to `-x4`) | 1221.4 | 20.4 | 7 to 8 of 9 |

KiCad's import kept the locked tracks (455 before, 455 after, none put back); the session measures OK (0
crossings, trace-trace 0.1500). The 17 fewer connections are the pairs' own, joined by their kept traces. The
log's pairs lines say "P no trace; N no trace" for the nine: that is the jar of 83867b8; since 962f0ce the
report says "on the board already".

One seed: with the pairs laid first and kept, the rest routes no worse than without any pair (16 against 18),
and better than with the pairs in the negotiation (20.4). The night's seeds say whether that holds.

### 2026-12-10, 19:15: said before the routing: pairs wider than the balls stand apart; `--pair WIDTH GAP`

Asked of the user at 19:08 (with the machine in use: one run and code work): `mb-n10-o0` started 19:09:47
(the mainboard with the router's own pairs of seed 0 locked, `day10/own/mb0`, heat 4, `-Xmx8g`, `rr-t.jar`,
`day10/fixed3.sh`; its end file `mb-n10-o0/fixed.end`, about 21:30) and taken out of `night10.sh`, whose
order is now `-o1` + `-h1`, the two of Glasgow, then seeds 2 to 4 of both kinds.

**`plan.PairFit`** (printed by `Cli.prepare` after the line of the pairs, pairs routed as pairs or not): for
every pad of a pair that stands among the pads of an array (a part of 9 pads or more, the pad with 5 or more
of them within 1.6 of its nearest one's distance: a ball not at a corner), the least distance to a pad of the
part that is not the pair's, against what the pair takes with its clearance on both sides (its class's size,
or a rule area's where a rule gives the pair another gap there and the pad lies in it). On the boards
(`day10/tools` `cli.Said ARGS...`, what the router says before routing):

- Glasgow with the class's sizes: "WARNING: 16 pairs start among the pads of U8, which stand 0.480 mm apart,
  and a pair with its clearance is 0.850 mm wide (traces of 0.2, a gap of 0.25, a clearance of 0.1 on each
  side): none passes between two of those pads. Such a pair leaves U8 only from its outer rows or through
  vias, and may find no way at all. If the board is to be made with narrower pairs, give that size: the net
  class's pair width and gap, or --pair WIDTH GAP".
- Glasgow with the designers' sizes (`glv`, or `boards-large/glasgow.dsn --pair 0.09 0.1 --via 0.3 0.2`):
  nothing. (0.48 by the input, 0.483 with the margin: the pads as the router has them measure a hair more
  than 0.483 apart here, so the second form of the note, "with the margin ... it does not pass", does not
  come; the map did refuse that gap. Not followed up: 3 um.)
- The mainboard: nothing (its pairs are narrowed in the rule areas at its pins). ulx3s: a warning for 6
  pairs at U1 (no size in its DSN: 0.2 / 0.2 / 0.2 against 0.4).

**`--pair WIDTH GAP`** (`Cli`): every pair's width and gap in place of the input's; a rule area's gap stays.
Tests: `plan.PairFitTest` (4). In `docs/using/`: the option's row, the warning, the callout on the sizes.

**Tests:** 341 pass (`day10/tests12.out`, 19:23; the 337 and `PairFitTest`'s 4). **Glasgow's 29 pairs alone
with this tree** (`glown/gz`, `rr-b2.jar`): `gy` byte for byte. **The bench** with `rr-c2.jar`, the jar of
this tree without the trial below (`bench13.sh`, against `bench11`, ended 19:43): all nine boards the same byte
for byte.

**Z6: a trial, taken out the same evening** (`-Dwe.pairs.portUncrossed=true`; the patch is
`day10/port-uncrossed.patch`, in `notes/tried.md`). Z6's port stands between the rows of its two balls with
its two places in the other order than the balls (P1' at y = -113.106 below R1' at -112.915; the ball P1 at
-112.61 above R1 at -113.41): at J6 P is the lower pin and the pair comes in from the right, so the pair is
twisted between its ends, the port's two lead-ins must cross, and N's finds no way round P's. The designers
laid it on the front with no via: P goes round N's ball, between the first and the second column, and comes
out below it (11.0 mm against 9.7, not matched). The picture: `day10/z6/z6-designers.png` (`dump.py` reads
the area from a copy of their routed board, `draw.py` draws it): N leaves R1 straight down, P leaves P1
inwards, runs down the channel between the first and second column and round R1's lower side, and the pair
is a pair from right under R1, between R1 and T1, where the 0.48 mm takes both because one of the two is
R1's own net. The trial put the port's places whose two lead-ins, drawn
straight, do not cross first. On the 29 pairs alone (`glown/gu` against `gy`, seed 0):

| | routed | as a pair | Z6 | Z10 | check |
|---|---|---|---|---|---|
| `gy` | 197 / 206 | 21 of 29 | a port at U8, **N's lead-in open** | whole, 2 via pairs | OK |
| `gu`, the trial | 197 / 207 | 21 of 29 | direct at U8, a port at J6, 2 via pairs, **whole** | its port elsewhere, **N's lead-in open** ("no way at all ... 4 gaps round what it reaches too narrow") | OK |

| `gw`, the second trial | 197 / 207 | 21 of 29 | as `gu` | as `gu` | OK |

The open lead-in moved from Z6 to Z10: no gain, one run each.

**A second trial, 19:45, taken out too** (`-Dwe.pairs.portWay=true`, `day10/port-way.patch`, `rr-d2.jar`): the
crossing as above, and a test that each pad has a way to its port on the port's layer (`wayIn`: the room all
other copper, the port's rectangle and the other port leave the middle of a trace within 3 mm, one part of it
touching both); places that fail come after all others. `gw`: the same as `gu`, pair for pair. The test passes
Z10's bad place, because it sees a way on the front from the ball P2 through the channels of the grid, and the
router does not come that way: P2 is a ball of the second row with a dog-bone (its stub to 158.68, -112.21 is
in both results), so its lead-in comes from the dog-bone's via on another layer and must come up beside the
port, which stands shut in between the ball N1, the other port and the rectangle (0.24 mm between N1 and the
port N1', a trace asks 0.29). So neither of the two signs says beforehand which place works: drawn straight,
Z10's working place has crossed lead-ins and Z6's failing place too. **Stopped here for today.** What would
decide it is the outcome: a lead-in left open after the routing, then the next place for that port (or the
other end's), which is the kind of second pass `pairs.again` makes; to design with the early stop, where such
a pair is at least said. Vin of banks A and C ("P and N would cross at an end") are as they were in all three.

### 2026-12-10, 21:50: the mainboard with the router's own pairs locked, seed 0

`mb-n10-o0` (`day10/own/mb0`: the mainboard with the nine pairs the router laid on seed 0, `own/p0`, locked;
seed 0, `--workers 4 --heat 4 -Xmx8g`, `rr-t.jar`, `fixed3.sh`; 19:09:47 to 21:42:47, 2:33, 9.5 GB):
**1202 of 1227 routed, KiCad 23 open in 20 nets** (22 in signal nets, 1 in a plane net, MGTAVTT); locked
tracks 1912 before and after the import; the pairs coupled 92 % of their length, same layers and vias in 9
of 9, skew 0.

| Mainboard, seed 0 | routed | KiCad open | of it in plane nets |
|---|---|---|---|
| the designer's nine pairs locked (`mb-n10-h0`) | 1209 / 1226 | 16 | 0 |
| the router's own nine pairs locked (`mb-n10-o0`) | 1202 / 1227 | 23 | 1 |
| defaults, no pair (`mb-n7-d0`) | 1224 / 1243 | 18 | 0 |
| pairs phase, five seeds (`mb-n9-x*`) | 1221.4 | 20.4 | |

One seed of each. Where the router's pairs lie leaves the rest seven connections worse than where the
designer's lie; more seeds of both decide it (`mb-n10-h1` from 21:47 at heat 4, by the user's leave before
0:00; the rest in the night, `night10.sh`, which no longer has `-h1`).

### 2026-12-10, 22:20: a pair turned at an end (`-Dwe.pairs.turn=true`, a trial, off)

The user, 21:20, on the designers' Z6 (`day10/z6/z6-designers.png`): "Is this caused by the pair routing as a
single wide trace? Because the general solution for this kind of mismatch seems to be to turn one trace
around the other." It is: the wide trace keeps P on one side from end to end; on one layer two traces change
sides only where one goes round an end of the other, so the turn belongs at an end. What failed was the end:
the fan-in's leads are straight or one bend, and a port's lead-ins are routed, the short one first.

**The trial** (`PairNets`): where `fanIn` finds no place or only one facing away from the other end, it is
called once more with `turn`: where the two leads would cross, one lead goes round the other net's pad
(`turned`: back behind it, across past its far side, on to its place; a clearance and up to 0.3 mm more, in
steps of 0.05), places also up to `pairs.turnSide` (6) steps of 0.25 mm to either side of the line out of
the middle, places facing away after all others. `lead`'s test of a way is now `firstLegal`, shared.

| Glasgow, pairs alone at the designers' sizes, seed 0 | routed | as a pair | open | time | check |
|---|---|---|---|---|---|
| `z6t`, Z6 alone, turned leads only (`rr-e2`) | 120 / 121 | Z6 at a port, as before (turned 0 of 134) | | 59 s | OK |
| `z6w`, Z6 alone, with the places to the side (`rr-h2`) | 122 / 122 | **Z6 whole, fanned with a turned lead, no via** | | 80 s | OK |
| `gy` (before, `rr-y`) | 197 / 206 | 21 of 29 | Z6's N lead-in | 324 s | OK |
| `gt3`, all 29, every fan-in with the side places (`rr-h2`) | 191 / 205 | 21 of 29 | Z11, Z9, Z8 | 740 s | OK |
| `gt4`, all 29, the turn only where the plain fan-in fails (`rr-i2`) | 191 / 205 | 21 of 29 | Z11, Z9, Z8 | 687 s | OK |

In `gt4` Z6 and Z10 are laid whole with a turned lead and no vias (Z6 had a lead-in open, Z10 two via pairs);
five ends of U8 used the turn (N1/P2, P1/R1, R2/T2 found; R4/T3, R5/T4 none). Z11, Z9 and Z8 are then open
("no room in 4 gaps on its way, the first between pad J6-31 and pad J6-MP; traces of Z13 in the way"): with
two more pairs on the front at the connector, three lose their way there. The picture of Z6 alone:
`day10/z6/z6-router.png`. One seed. The turn does what it is for; the board then needs the room it takes,
which is the pairs-first stage's to settle (a pair that cannot be laid stops the run). The trial stays in the
tree, off; the time it costs (the join with side places) is to be cut before it could be a default.
Documented on `docs/switches/routing/` with both pictures.

With the switch off (`rr-j2.jar`, 22:45): Glasgow's 29 pairs alone `goff` = `gy` byte for byte, the nine bench
boards the same byte for byte (`bench14.sh` against `bench11`), 341 tests pass. Test added:
`PairFanInTest.aLeadTurnedRoundTheOtherPad` (an end whose straight leads would cross: without the turn only
places facing away, with it a place facing the other end and one lead round the other pad).

### 2026-12-10, 23:10: what the kept pairs leave the rest, a quick measure (seed 0, the mainboard)

The user agreed (23:05) to try a measure taken right after the pairs are laid, in seconds, in place of whole
board runs: `day10/tools` `cli.PairBlock DSN` (scratch): for every other net with two pads or more (no plane net,
no pair net) the straight lines of its minimum spanning tree over its pads' centres, counted where they cross a
pair's kept copper on any layer, and where on a layer both end pads of the line are on (there it needs a via or
a way round). Output `day10/pairblock-h0.txt`, `pairblock-o0.txt`.

| The nine pairs kept | lines of the rest | crossing a pair | on a layer of both ends | the pairs' length (both nets) | KiCad open (nets) |
|---|---|---|---|---|---|
| the designer's (`mbp`, `mb-n10-h0`) | 1220 | 50 | 38 | 1168 mm | 16 (14) |
| the router's of seed 0 (`own/mb0`, `mb-n10-o0`) | 1220 | 67 | 54 | 1198 mm | 23 (20) |

Of the nets KiCad finds open, those with a line crossing a pair: with the designer's pairs 1 of 14 (MPU_3V3);
with the router's **7 of 20** (LED_nACT, MPU_FPGA_INIT, MPU_PCIE_WAKE, MPU_SPI0_MOSI, FPGA_ALIVE,
FPGA_MODE_SLAVE, MGTAVCC), all 7 among the nets open only with the router's pairs. Five of the seven cross
ETH_TRD0, MPU_PCIE_RX or MPU_PCIE_CLK on a layer of both their ends; ETH_TRD0 alone is crossed by 27 lines (12
with the designer's) and is 210 mm against 179. The open connections of the router's run lie mostly at J1603
(the MPU module's connector, where the Ethernet pairs end). One seed: the measure and the open nets agree here;
whether they do over seeds is for the night's runs to show. If they do, the measure can steer the pairs'
placement (the variants of the pairs stage judged by it).

The night's boards by the same measure (23:30; `day10/nightreport.py` keeps them in `day10/pairblock/`): the
router's own pairs of seeds 1 to 4 (`own/mb1`…`mb4`) 67 lines crossing, 54 or 55 on a layer of both ends, as
seed 0: the router lays the nine pairs nearly alike on every seed, so the gap to the designer's (50, 38) is of
the router's placement, not of a seed. Glasgow with its designers' 29 pairs kept (`glpv`): 244 of 1130 lines
cross, 21 on a layer of both ends (most of its pairs run on inner layers).


`mb-n10-h1` (`day10/mbp`, the designer's nine pairs locked, seed 1, `--heat 4`, `-Xmx8g`, `rr-t.jar`; 21:47 to
about 23:58, 2:10:32): **1207 of 1226 routed, KiCad 18 open in 16 nets (all signal, none in a plane net)**,
against `mb-n10-h0` (seed 0) 1209 and 16 in 14. The crossing measure is the board's, the same as h0's (50 lines
crossing a pair, 38 on a layer of both ends). Of the 16 open nets one crosses a kept pair, MPU_3V3 (as on seed
0). With the designer's pairs the open nets lie off the pairs on both seeds; the router's own pairs (`mb-n10-o0`:
23 open, 7 of 20 nets crossing a pair) are left to the night's seeds.

### The night of 2026-12-10/11 (`night10.sh 0730`, started 00:08:36 at the user's word, 50 GB available)

First pair of runs (both at heat 8, `-Xmx16g`, 00:08 to 01:42; `day10/nightreport.py`):

| run | routed | KiCad open (signal / plane) | time | lines crossing a pair (on a layer of both ends) | open nets crossing a kept pair |
|---|---|---|---|---|---|
| `mb-n10-o1` (the router's own pairs of seed 1, `own/mb1`) | 1192 / 1228 | **33 in 27 nets** (32 / 1) | 1:33:28 | 67 (55) | 7 of 27 |
| `glasgow-n10-hv` (the designers' 29 pairs locked, `glpv`, `rr-z.jar`) | 1234 / 1246 | **10 in 8 nets** (7 / 2) | 1:22:16 | 244 (21) | 6 of 7 |

`mb-n10-o1` against `-o0` (23 in 20): the router's own pairs move more between seeds than the designer's (h0 16,
h1 18). The seven open nets crossing a pair are again at the MPU's pairs (ETH_TRD0, MPU_PCIE_CLK, MPU_PCIE_RX,
the PCIe TX pairs): MPU_FPGA_INIT, MPU_JTAG_TCK, MPU_PCIE_WAKE, MPU_SPI0_MOSI, DBG3, FPGA_MODE_SLAVE, MGTAVCC
(four of them as on seed 0).

`glasgow-n10-hv`: 10 open is the lowest Glasgow figure yet (the old board's baseline `glasgow-n5-v` 19), but six
of the seven open signal nets (D3, D4, D6, D7, FLAGB, FPGA_DONE) cross the LVDS pairs Z0…Z15, nearly all on
another layer than the pair (their lines need a via or a way round, not a crossing). Coupling of the kept pairs
is the designers' (63 % coupled, skew median 1.32 mm).

**A defect the corrected board shows: 196 hole-clearance errors in KiCad** (every earlier Glasgow run: 1, H5's
own pads). 195 are a track of the router's within 0.1508…0.1594 mm of a via's hole, the rule 0.16 (board setup).
The vias are the locked pairs' (19 nets: USB_P 27, Z11_N 23, Z1_P 21, A1_N 20, A4_P 17, …), 0.3 / 0.2 mm: a ring
of 0.05, so a track at the copper clearance (about 0.1 from the ring) is 0.15 from the hole. With the old
0.45 / 0.3 via the ring was 0.075 and copper clearance covered the hole clearance. The router does not keep
tracks the hole clearance from a via's hole (`rr-z.jar` keeps two nets' via holes apart, not a track from a
hole). Many of the tracks are stubs 0.0001 to 0.0003 mm long (72 + 35 + 4) at a joint, others 0.117 mm.
`glasgow-n10-v` (the router's own vias of 0.3 / 0.2) will show whether its own vias have the same. To be fixed:
the hole clearance as a clearance of the via site for traces of other nets, max(copper clearance + ring, hole
clearance).

Second pair of runs (01:43 to 03:47):

| run | routed | KiCad open (signal / plane) | time | lines crossing a pair (on a layer of both ends) | open nets crossing a kept pair |
|---|---|---|---|---|---|
| `mb-n10-o2` (the router's own pairs of seed 2, `own/mb2`) | 1190 / 1227 | **35 in 29 nets** (33 / 2) | 2:02:18 | 67 (54) | 6 of 29 |
| `glasgow-n10-v` (the corrected board, no pair locked, each net by itself) | 1323 / 1326 | **3 in 3 nets** | 1:17:44 | – | – |

The router's own pairs on the mainboard: seeds 0, 1, 2 give 23, 33, 35 open; the designer's 16, 18. The open nets
crossing a pair are the same few at the MPU's pairs on every seed (MPU_FPGA_INIT, MPU_PCIE_WAKE, MPU_SPI0_MOSI,
MGTAVCC on all three; MPU_3V3, MPU_JTAG_*).

`glasgow-n10-v` is the corrected Glasgow's new baseline: **3 open** (the old board's 19), its hole clearance 1
(H5's own, as always): **the router's own 0.3 / 0.2 vias keep the hole clearance; the defect of `-hv` is with the
locked (fixed) vias of the DSN only**, whose site does not get the hole clearance against traces. The pairs, each
net by itself, are no pairs (coupled 7 %, 24 of 29 under 20 %, skew median 13 mm). So on Glasgow the designers'
29 pairs kept cost 7 open connections (3 to 10), six of the seven at the LVDS pairs.

Third pair of runs (03:47 to 05:18):

| run | routed | KiCad open (signal / plane) | time | lines crossing a pair (on a layer of both ends) | open nets crossing a kept pair |
|---|---|---|---|---|---|
| `mb-n10-o3` (the router's own pairs of seed 3) | 1199 / 1228 | **26 in 23 nets** (24 / 2) | 1:29:34 | 67 (55) | 8 of 23 |
| `mb-n10-h2` (the designer's pairs, seed 2) | 1203 / 1227 | **22 in 20 nets** (20 / 2) | 1:30:11 | 50 (38) | 3 of 20 |

So far, KiCad open: the designer's pairs 16, 18, 22 (seeds 0 to 2, mean 18.7); the router's own 23, 33, 35, 26
(seeds 0 to 3, mean 29.3). The open nets crossing a pair: designer's 1, 1, 3; router's 7, 7, 6, 8. On seed 3 the
SD card nets (SD_CLK_J, SD_CMD_J, SD_DAT0_J) are new among them, crossing ETH_TRD1…3.

Fourth pair of runs (05:18 to 06:52; `mb-n10-h4` started 06:53:15, alone, before the last start 07:30):

| run | routed | KiCad open (signal / plane) | time | lines crossing a pair (on a layer of both ends) | open nets crossing a kept pair |
|---|---|---|---|---|---|
| `mb-n10-h3` (the designer's pairs, seed 3) | 1206 / 1227 | **19 in 17 nets** (19 / 0) | 1:33:05 | 50 (38) | 1 of 17 |
| `mb-n10-o4` (the router's own pairs of seed 4) | 1193 / 1228 | **32 in 29 nets** (31 / 1) | 1:32:31 | 67 (54) | 7 of 29 |

**The router's own pairs, seeds 0 to 4: 23, 33, 35, 26, 32 open (mean 29.8); the designer's, seeds 0 to 3: 16,
18, 22, 19 (mean 18.8).** The ranges do not overlap. Open nets crossing a kept pair: router's 7, 7, 6, 8, 7;
designer's 1, 1, 3, 1. MPU_FPGA_INIT, MPU_PCIE_WAKE, MPU_SPI0_MOSI and MGTAVCC are among them on four or five of
the router's seeds: the router's MPU pairs (ETH_TRD0, MPU_PCIE_CLK, MPU_PCIE_RX, PCIE_MPU_TX) lie across them.

`mb-n10-h4` (the designer's pairs, seed 4; 06:53 to 08:10, 1:16:36): 1205 / 1226, **KiCad 20 open in 19 nets**
(all signal), 2 of 19 crossing a kept pair (MPU_3V3, MPU_JTAG_TDI). Night over 08:11:11, every run rc 0, none
skipped.

**The night's conclusion (the mainboard, the rest at the defaults, heat 4 or 8):**

| the nine pairs kept | seeds | KiCad open | mean | open nets crossing a kept pair | lines crossing a pair (on a layer of both ends) |
|---|---|---|---|---|---|
| the designer's (`mbp`) | 0…4 | 16, 18, 22, 19, 20 | **19.0** | 1, 1, 3, 1, 2 | 50 (38) |
| the router's own, laid alone by the pairs phase (`own/mbN`) | 0…4 | 23, 33, 35, 26, 32 | **29.8** | 7, 7, 6, 8, 7 | 67 (54 or 55) |

The router's placement of the nine pairs costs about 11 open connections against the designer's, on every seed
(the ranges do not overlap), and the cost lies at the MPU's pairs (ETH_TRD0, MPU_PCIE_CLK, MPU_PCIE_RX,
PCIE_MPU_TX) at J1603: the same four or five nets open across them on nearly every seed. The crossing measure
ranks the two placements as the open counts do and takes seconds, not a night: it can judge the variants of the
pairs stage (T8) before any full run. Glasgow: the corrected board's baseline 3 open (`glasgow-n10-v`), 10 with
the designers' 29 pairs locked (`-hv`); the locked vias' hole clearance is a defect to fix (above).

### 2026-12-11, 09:00 to 09:42: T32, a kept via's hole clearance; Glasgow replaced; the neck into T8

The user (morning): "Ok on replacing Glasgow" (`boards-large/glasgow.kicad_pro` and `.dsn` are now `day10/glv`'s,
the `.kicad_pcb` was the same byte for byte) and the neck as proposed (no default by an area's name; a neck
only where a pair needs it, built into T8's pairs stage).

**T32.** Why: a via of type fix in a DSN was read as an `Obstacle` with its copper outline and no drill, so it
asked of other nets' copper the clearance only; and `Kicad.apply` (which sets the hole clearance) runs before
the DSN's wiring is read. Mended: `Dsn` keeps a kept via's diameter and drill (from its padstack's name,
`Obstacle.viaDiameter`, `viaDrill`) and gives it `Rules.viaClearanceFor(diameter, drill)` as its clearance, as
the router's own vias of that size get; the line of what was taken from the KiCad files counts them ("the hole
clearance kept from N kept vias with a narrow ring"). Boards without kept vias are not touched (none of the
bench boards has wiring of type fix or protect). Test `KeptWiringTest.aKeptViaWithANarrowRingKeepsTheHoleClearance`
(fails without the mend: the trace 0.50 mm from the via's centre, 0.55 asked). 343 tests pass.

The check on Glasgow (`day11/hole.sh`, the board with the designers' 29 pairs locked, `day10/glpv`; only the 25
nets whose tracks broke the hole clearance in `glasgow-n10-hv`, `day11/hole.nets`; seed 0, 2 workers, 4 GB,
`RouteSome` compiled into `day11/cls`; KiCad's check by `check_fixed2.sh`):

| jar | routed (of the subset) | KiCad hole clearance | starved thermal | time |
|---|---|---|---|---|
| `day10/rr-z.jar` (last night's) | 398 / 401 | **143** | 62 | 520 s |
| `day11/rr-a.jar` (the mend) | 410 / 411 | **1** (H5's own, as always) | 54 | 586 s |

The router says "the hole clearance kept from 68 kept vias with a narrow ring" (the DSN's 68 locked vias).

### 2026-12-11, 10:00 to 21:40: T8 steps 1 to 3, the pairs laid first (`PairsFirst`), the stop, the pairs not laid as one

The user (10:00): "Yes" to steps 1 to 3 as proposed, the stop on by default with `-Dwe.pairs`.

Built (`to.etc.rr.PairsFirst`, `Options.pairsAlone` / `pairsStop` from `-Dwe.pairs.alone` / `-Dwe.pairs.stop`,
both on; the trial `-Dwe.pairs.only`):

- `PairNets.split` says per pair what became of it (`RoutingResult.pairLaid`, `PairNets.Outcome`): LAID (whole,
  checked), FAILED (tried: open, pieces not joined, a rule broken, P and N crossed; or open as a pair in the
  first routing of `pairs.again`), NOT_A_PAIR (a `Left`: too short, more than two ends, ends not side by side).
- Stage 1: the board with every pad of a net that is neither a pair's nor a plane's made netless (as the
  scratch `RouteSome` did), one routing (`Router.routeOnce`, no `pairs.again`). The laid pairs' traces (at the
  widths the SES writes them, `PairsFirst.runs` as `Ses.writeSes`; `Dsn.pathCopper` as a fixed DSN trace),
  teardrops and vias (T32's clearance) become wired obstacles. Stage 2: the board with them, `pairs` off, the
  rest routed; the result is stage 2's with the pairs' copper added (wire and pad numbers of its own), the
  pairs' report lines stage 1's ("..., laid alone first and kept"), the laid pairs' connections counted.
- A FAILED pair with the stop on: the run ends after stage 1, the result the laid pairs alone,
  `RoutingResult.stopped`, one line per pair (which, its pads, why, where its routing stayed open) under
  `STOPPED`; with the stop off it is routed in stage 2 as two loose nets. A NOT_A_PAIR pair is routed in
  stage 2 as two loose nets. Either way `pairsFailed` is not empty and the exit status is 4 (new; the plugin
  offers the import for it).
- Not yet: going on from such a routing (the window's "go on") is refused with a message.

Checked: the mainboard, seed 0, the neck on (as `own/pN`), stage 1 in the router (`-Dwe.pairs.only`) against
the old routing of the 18 pair nets alone (`RouteSome`, `-Dwe.pairs.alone=false`): **the pair nets' 95 wires
and vias the same**, 9 of 9 laid, 133 s against 134 (`day11/t8/s1.sh`, `sescmp.py`). Tests: `PairRoutingTest`
(four tests to the new behaviour, the old routing kept under test with `pairsAlone=false`; new: the stop and
the stop off, the rest routed round a pair laid first), 345 pass.

Glasgow (the corrected board, `boards-large/glasgow`), stage 1 alone (`-Dwe.pairs.only`, `rr-c.jar`, seed 0,
4 workers, 8 variants, 6 GB; `day11/t8/gl*.log`):

| Run | Switches beside `pairs` | Routed | Laid, of 29 | Time | Outcome |
|---|---|---|---|---|---|
| `gl` | none | 164 / 208 | 9 (13 of the 16 LVDS pairs not) | 1199 s | STOPPED, 14 tried and not laid, 6 not pairs |
| `gl2` | `pairs.loose`, `pairs.boneFirst`, `pairs.viaAhead=-0.5` (as `day10/glown/gy`) | 197 / 206 (as `gy`) | 20 (15 LVDS whole) | 199 s | STOPPED: Z6 (a lead to U8-R1 open), Vin of banks A and C (P and N would cross); the 6 ADC pairs not pairs |

The stop and its lines work on a real board; with `gy`'s switches stage 1 gives `gy`'s figures. **Without
`boneFirst` and `viaAhead` 13 of the 16 LVDS pairs are not laid and stage 1 takes six times as long**: both
are candidates, off; to be judged as defaults of the pairs stage (the mainboard's stage 1 lays 9 of 9 without
them).

### The night of 2026-12-11/12: stage 2 on the whole mainboard, two faults in it, fixed

`day11/night11.sh` (21:57, the user: "the mainboard runs are OK for the night"): the mainboard with `-Dwe.pairs`
(two stages, b1df3b8, `day11/rr-pf.jar`) and the neck, `--workers 8 --heat 8`, `-Xmx16g`, seeds 1 and 2 side by
side, against the night before's runs with the same pairs locked through KiCad (`mb-n10-o1` / `-o2`: KiCad 33
and 35 open, no error).

- `mb-n11-a1` (seed 1): **killed by the kernel's out-of-memory killer at 22:24** (27 min, 18.1 GB resident; the
  two runs together 36 GB beside the desktop). No result. Two 16 GB mainboard runs side by side are too many on
  this machine with the desktop open: one at a time.
- `mb-n11-a2` (seed 2, 1:51, 18.1 GB): 1216 / 1243 routed, 9 of 9 pairs laid alone first (114 s) and kept;
  KiCad **26 open in 22 nets, but 299 clearance errors** and 5 solder-mask bridges (the locked run: 35 open, no
  error). The errors: other nets' tracks 0.10 mm from the kept pairs where DiffPair-100 asks 0.2 (DBG1 beside
  MPU_PCIE_RX_N 145, DBG3 beside PCIE_FPGA_TX_N 85, SD_DAT1(_J) beside ETH_TRD0_N 38, ...), and 3 inside a
  pair (PCIE_MPU_TX_P's track 0.05 from U1-A8, N's ball). Its open count does not count.

Found on a subset (`day11/clr*`, `RouteSome`, the 18 pair nets and the 8 nets KiCad named, seed 2, about 6
min; `day11/pairclr.py` counts KiCad's clearance errors between a pair's copper and copper the run routed, the
pads the subset made netless left out):

1. **A kept trace was one obstacle a run; KiCad checks its tracks one by one.** The board's rule "Diff-pair
   neck-down at the pins" gives pair copper 0.1 mm where it touches one of the four NECK areas. The router
   judges a fixed item's areas from its whole shape (`Locals.placeOf`), so a run ending in a neck area was 0.1
   all along. Locked wiring from a DSN comes a track at a time, which is why the locked runs were clean. Now
   one obstacle a segment (`PairsFirst.Copper.trace`); the pairs' 1,900 segments are as many as the 1,949
   locked tracks of the night before.
2. **A pair's leads were drawn at the board's default width in the merged result.** A lead from a port to a
   pad is routed as a lead net (`widthNet`) that only stage 1's board knows (`PairNets.join` copies the rules);
   the session writer and the obstacles looked it up in stage 2's rules and drew it 0.2 where it was laid 0.1
   (PCIE_MPU_TX_P at U1-A8). Now the kept traces are taken at stage 1's rules and given to the merged result
   a trace a run, each at its own width.

| Subset run | Jar | KiCad clearance errors | Of them pair against routed copper |
|---|---|---|---|
| `clr` | b1df3b8 | 451 | 374 (326 against tracks at 0.2, 13 against pads, 35 inside a pair) |
| `clr2` | fix 1 | 128 | 52 (14 against pads, 38 inside a pair) |
| `clr4` | fixes 1 and 2 (`rr-pf4.jar`) | 75 | **0** (the 75 all against pads made netless by the subset) |
| `clr3` | stage 1 alone (`-Dwe.pairs.only`) | 0 | 0 |

Each subset also has 3 Ethernet skew errors (KiCad 0.4 to 1.3 mm), stage 1 alone too, and the whole run
`mb-n11-a2` none: from the subset, not looked into further.

Tests: `aKeptTraceKeepsItsClassClearanceOutsideANeckArea` (the mainboard's rules: a kept trace from NECK_U1 to
15 mm outside, the far segment 0.2, the near one 0.1, the whole as one obstacle 0.1) and
`aPairLaidFirstFromAPortKeepsItsWidth` (a pair of a 0.15 class with diode pads at a port: the traces to the
diodes drawn 0.15; with stage 2's rules 0.2, checked failing); 347 pass. Seen on the way, older and not
changed: a port's own lead is drawn 0.2 (`End.leadWidth`) in a pair of a 0.15 class, with or without the
pairs laid first (only wider than asked, no error; on the mainboard the class is as wide as the default).

`day11/night11b.sh` (00:14, the same agreed night, one seed at a time, `rr-pf4.jar`): `mb-n11-b2`, then
`mb-n11-b1`, about 3:45 in all; end file `day11/night11b.end`.

The rerun ended at 03:05 (both runs whole, one at a time, 50 GB available at each start, 18.1 / 18.3 GB
resident). KiCad on the board with the session imported:

| Run | Seed | Routed (router) | Pairs laid alone and kept | KiCad errors | KiCad open | The locked run, same seed (`mb-n10-o`) | Time |
|---|---|---|---|---|---|---|---|
| `mb-n11-b2` | 2 | 1213 / 1245 | 9 of 9 (108.7 s) | **none** | **30 in 26 nets** | 35 in 29 | 1:24:04 |
| `mb-n11-b1` | 1 | 1208 / 1245 | 9 of 9 (104.1 s) | **none** | **35 in 32 nets** | 33 in 27 | 1:24:00 |

The router's own measure of the sessions: smallest gaps 0.1500 trace-pad and 0.1501 trace-trace, OK (`a2`:
0.051, violations). Pairs: coupled 93 % of the length, skew 0.00 (the 0.54 "most" of `b1` is as `o1`'s).
**Stage 2 in the router gives what the locked runs gave**: 32.5 open on average against 34.0, every error
gone; two seeds, within the ±few of one run's noise. Stage 1 depends on the seed (PCIE_FPGA_TX 18.508 mm on
seed 1, 18.020 on seed 2), where the locked runs all had seed 0's pairs. With the pairs laid first the whole
run takes 1:24, against 1:33 and 2:02 for the locked runs (alone on the machine; `a2` beside `a1` took 1:51).

### 2026-12-12, 10:00 to 10:20: T8 step 4 begun: the crossing measure in the router, and a price for it in stage 1

The user (morning): "Start on T8 step 4".

Built (not committed):

- `plan.OtherLines`: the scratch `cli.PairBlock` in the router. For every net with two pads or more that is
  neither a pair's nor a plane's, the lines of the shortest tree over its pads' centres; counted after stage 1,
  the lines that cross a laid pair's copper on any layer and on a layer both their ends are on, by pair.
  Stage 1's line (`stats.paired`) now ends with it ("66 of 1220 lines of the other nets cross a laid pair, 54 on
  a layer of both their ends; by pair: ...").
- `-Dwe.pairs.others=W` (`Options.pairsOthers`, 0: off; a trial): stage 1's maps carry those lines
  (`PlanarMap.others`, `topo.Others`), and a gate costs W median pad pitches for each line that crosses it on
  its layer where both ends of the line are on that layer. The search adds it as it adds a penalty
  (`Kernel.Query.penalty`); an edge's price is worked out when first wanted and again when the edge changes
  (`edgeChanged`). Stage 2 does not have it. Test `aPairLaidFirstGoesRoundTheOtherNetsLinesWhenTheyArePriced`
  (five nets across a pair's straight way: 5 on a layer of both ends at 0, none at 10, all routed).

The mainboard, stage 1 alone (`-Dwe.pairs.only`, the neck on, seed 0, 2 workers, 8 variants, 4 GB; `day12/s4.sh`,
`day12/rr-o1.jar`, `day12/w*.log`). At 0 the SES is `day11/t8/s1.ses` byte for byte, and the measure agrees
with `cli.PairBlock` on `own/mb0` (54 on a layer of both ends; 66 crossing against 67).

| W (pitches a line) | laid | lines crossing (on a layer of both ends) | ETH_TRD0 | MPU_PCIE_RX | PCIE_MPU_TX | MPU_PCIE_CLK | skew over the limit | time |
|---|---|---|---|---|---|---|---|---|
| 0 | 9 of 9 | 66 (54) | 26 | 20 | 15 | 17 | none | 133 s |
| 1 | 9 of 9 | 57 (43) | 3 | 1 | 15 | 12 | ETH_TRD2 (0.165 mm, limit 0.15) | 128 s |
| 3 | **8 of 9**: STOPPED, PCIE_MPU_TX "the via it needs does not fit" | 57 (28) | 1 | 17 | open | 8 | ETH_TRD2, ETH_TRD3 | 209 s |
| 10 | 9 of 9 | 61 (**27**) | 1 | 1 | 5 | 16 | ETH_TRD2 (0.165), ETH_TRD3 (0.190) | 201 s |
| the designer's pairs (`mbp`) | | 50 (38) | 12 | 17 | 20 | 18 | | |

The price does what it is for: at 10 the lines across the pairs on a layer of both ends fall from 54 to 27,
below the designer's 38; ETH_TRD0, the pair crossed most (26), is crossed once, laid with a pair of vias. Two
costs: more pairs change layer (ETH_TRD0, MPU_PCIE_RX, PCIE_MPU_TX with vias at 10), and ETH_TRD2 and ETH_TRD3
are left with their skew over the limit ("no room beside the shorter trace for its meander"); at 3 PCIE_MPU_TX
was not laid at all (its via did not fit). Whether the lower count gives fewer open connections is for whole
runs to say.

Seeds 1 and 2 (`day12/s4b.sh`, the same at 0 and 10): at 0, 66 (55) and 66 (54); at 10, 61 (27) on both, all
nine laid, the pairs alike on the three seeds (stage 1 hardly depends on the seed here), ETH_TRD2 and ETH_TRD3
again over the skew limit.

**The skew left over was a fault of the meander, not of the price.** `PairTune.lengthen` starts with one bump
of height skew / 2 and stops at once when that is under `LEAST_HIGH` (0.1 mm, against many tiny bumps): a skew
between the pair's limit (0.15) and 0.2 mm was never tuned, and the pair's line said "no room beside the
shorter trace". Mended: such a skew gets one bump of 0.1 mm where what it adds too much stays within the limit
(ETH_TRD2: 0.2 added for 0.165, 0.035 left). Test `PairTuneTest.aSkewJustOverTheLimitGetsOneLowBump` (0.165 at
0.15 gets 0.2; 0.03 at 0.02 nothing). Only runs with pairs change. Jar `day12/rr-o2.jar`.

`mb-n12-o2` (`day12/whole.sh mb-n12-o2 2`, the user: "You can start one now"): the whole mainboard, seed 2,
`pairs.others=10`, the neck, heat 8, `-Xmx16g`, `rr-o2.jar`; started 10:15:27 with 38 GB available; against
`mb-n11-b2` (KiCad 30 open, no error).

### 2026-12-12, 10:45 to 10:55: the neck in stage 1: used by every pair, needed by none here

The user (10:45): the machine until 15:00 ("night-like work"), the neck only where needed to be discussed after
15:00. `day12/day.sh` runs the bench, the suite, stage-1 runs and whole runs (seed 1, then 0) until then.

How much of each pair is narrow with `pairs.neck` (stage 1 alone, seed 0; the SES's widths summed by net,
scratch `widths.py`): every one of the nine, 3 to 26 mm a net at 0.100 against 0.205 elsewhere (at price 0
ETH_TRD3 20 mm, ETH_TRD2 19, ETH_TRD1 14, REFCLK 15; at 10 ETH_TRD0 26, REFCLK 14): the wide net is narrow in
an area's whole core wherever it passes, not only where it must be to reach its pins.

Stage 1 without the neck (`day12/noneck.sh`, `rr-o3.jar`, seed 0, 4 GB):

| Run | neck | price | laid | lines crossing (on a layer of both ends) | skew over the limit |
|---|---|---|---|---|---|
| `w0` | on | 0 | 9 of 9 | 66 (54) | none |
| `n0` | off | 0 | **9 of 9** | 67 (54) | none |
| `w10` | on | 10 | 9 of 9 | 61 (27) | ETH_TRD2, ETH_TRD3 (before the meander's mend) |
| `n10` | off | 10 | **9 of 9** | 60 (26) | PCIE_REFCLK: 15.139 mm (P 43.871 against N 28.732, from a port) |

With the pairs laid alone first, ETH_TRD3 (the pair the neck was built for: not laid in whole runs without it)
is laid whole at full width; so is every other pair. The price works as well without the neck. PCIE_REFCLK's
15 mm at `n10`: P's lead from the port at its U-end runs 5.4 mm north, through a via, and 9.3 mm back south on
B.Cu (P 43.9 against N 28.7, from the SES); the same detour is in `n0` (3.4 + 7.7 mm), where N took about 10 mm
of meander to match it, and at `n10` there was no room for that. An older fault of REFCLK's port end (its
coupling has been 50 to 64 % throughout), not of the price. From a picture of the SES (`day12/refclk-n10.png`,
scratch `day12/sesbox.py`): where the pair changes layer its two vias are not side by side, P's at (143.77,
-128.71) and N's at (148.95, -135.15), 8 mm apart (`n0`: 143.31, -130.55 against the same N via); P goes down at
its own place and loops round on B.Cu to meet N. To look into (a "1 via pairs" whose vias are apart).
Both runs report U10-5 as reachable by no trace, as the runs with the neck do.

### 2026-12-12, 10:48 to 11:12: the day's first results (`day12/day.sh`, `rr-o3.jar`)

- The bench byte for byte (`bench15.sh` against `day10/bench11`): **9 of 9 the same** (pairs off: `pairs.others`,
  the meander's low bump and the via site's own refusal change nothing there; the narrowed catch never met another
  argument error on the bench).
- The whole suite with 2 forks: **349 tests, all pass** (347 and today's two).
- `boneFirst` and `viaAhead=-0.5` in stage 1 (the mainboard, seed 0, the neck on, 4 GB):

| Run | switches | price | laid | lines crossing (on a layer of both ends) | skew | time |
|---|---|---|---|---|---|---|
| `w0` | | 0 | 9 of 9 | 66 (54) | all 0 | 133 s |
| `bv0` | boneFirst, viaAhead | 0 | 9 of 9 | 56 (40) | all 0 | 119 s |
| `w10` | | 10 | 9 of 9 | 61 (27) | ETH_TRD2, ETH_TRD3 over (old jar) | 201 s |
| `bv10` | boneFirst, viaAhead | 10 | 9 of 9 | 53 (**22**) | all 0.000 | 143 s |

The two switches alone take the count from 54 to 40 (ETH_TRD0 0, laid with a pair of vias), and with the
price to 22, the lowest yet (the designer's 38); every pair tuned to 0 (ETH_TRD2 and ETH_TRD3 with the
meander's mend), PCIE_REFCLK whole and tuned with 2 crossing. Four pairs change layer at `bv10` (ETH_TRD0,
ETH_TRD2, MPU_PCIE_RX, PCIE_MPU_TX).

Glasgow, stage 1 alone (`boards-large/glasgow`, `gl2`'s switches: `loose`, `boneFirst`, `viaAhead=-0.5`; seed 0,
4 workers, 6 GB):

| Run | price | laid of 29 | lines crossing (on a layer of both ends) | not laid | time |
|---|---|---|---|---|---|
| `glp0` | 0 | 20 (as `gl2`) | 159 of 1130 (27) | Z6 (a pad not reached), Vin of banks A and C (P and N would cross at an end); 6 ADC pairs not pairs | 224 s |
| `glp10` | 10 | **21** | 183 of 1130 (**19**) | Z6, Vin of bank C; the same 6 | 255 s |
| the designers' 29 kept (`glpv`) | | | 244 of 1130 (21) | | |

The price lays bank A's Vin as well, and the lines across the pairs on a layer of both ends fall below the
designers' count; on any layer more cross (Glasgow's pairs run mostly on inner layers, where a crossing costs
little). Both stop, as they should, for Z6 and a Vin.

`day12/bv.sh` (11:20 to 11:27): `boneFirst`, `viaAhead=-0.5` and price 10 in stage 1, the mainboard: seeds 1 and 2
with the neck 53 (22), as seed 0 (`bv10`), all nine laid, no skew over the limit (138 s each); seed 0 without
the neck (`bvn10`) 57 (22), all nine laid, no skew over, 159 s. Stage 1 gives the same count on every seed, with
or without the neck.

**`mb-n12-o2`** (the whole mainboard, seed 2, price 10 in stage 1, the neck, heat 8, `-Xmx16g`, `rr-o2.jar`; 10:15
to 12:03, 1:47:53 beside the day's other runs and the user's work; 18.1 GB resident):

| Run | price | routed | KiCad errors | KiCad open | lines crossing (on a layer of both ends) |
|---|---|---|---|---|---|
| `mb-n11-b2` | 0 | 1213 / 1245 | none | 30 in 26 nets | (54) |
| `mb-n12-o2` | 10 | 1220 / 1243 | **none** | **22 in 19 nets** | 61 (27) |
| `mb-n10-h2` (the designer's pairs locked) | | | none | 22 | 50 (38) |

On seed 2 the price takes 8 connections off KiCad's open count, to the designer's pairs' figure on that seed.
One seed: the noise of one run is a few connections. KiCad: 1966 vias against 1891 (the pairs' 16 vias against
6), track_dangling 9 against 7, via_dangling 10 against 11. The pairs: coupled 92 % (93), every skew within its
limit by the router's measure and KiCad's DRC (`tools/pairs.py`'s raw track lengths give 0.60 for ETH_TRD0, 0.56
ETH_TRD2, 0.45 PCIE_MPU_TX: the pairs with vias, as `mb-n11-b1`'s 0.54; not a rule broken).
`mb-n12-o1` (seed 1) started 12:05:17 (44 GB available).

`day12/bv2.sh` (12:10 to 12:17): the price swept with `boneFirst`, `viaAhead=-0.5` and the neck, seed 0, stage 1:

| price | 0 (`bv0`) | 3 | 5 | 10 (`bv10`) | 20 |
|---|---|---|---|---|---|
| lines crossing (on a layer of both ends) | 56 (40) | 47 (20) | 54 (22) | 53 (22) | 51 (24) |
| pairs with a pair of vias | 2 | 5 | 6 | 5 | 5 |

All nine laid at every price, no skew over the limit, 119 to 143 s. Flat from 3 to 20: the price's size matters
little once it is there (without `boneFirst` and `viaAhead`, 3 stopped on PCIE_MPU_TX's via).

**`mb-n12-o1`** (the whole mainboard, seed 1, price 10 in stage 1, the neck, heat 8, `-Xmx16g`, `rr-o2.jar`;
12:05 to 13:37, 1:31:23; 18.1 GB resident):

| Run | seed | price | routed | KiCad errors | KiCad open | vias |
|---|---|---|---|---|---|---|
| `mb-n11-b1` | 1 | 0 | 1208 / 1245 | none | 35 in 32 nets | 1902 |
| `mb-n12-o1` | 1 | 10 | 1218 / 1243 | **none** | **24 in 22 nets** | 1933 |
| `mb-n11-b2` | 2 | 0 | 1213 / 1245 | none | 30 in 26 nets | 1891 |
| `mb-n12-o2` | 2 | 10 | 1220 / 1243 | none | 22 in 19 nets | 1966 |
| `mb-n10-h1` (the designer's pairs locked, heat 4) | 1 | | 1207 / 1226 | none | 18 in 16 nets | |

Two seeds, both better at 10: 35 to 24 and 30 to 22 (mean 32.5 to 23). Seed 1 stays 6 above the designer's
pairs on that seed (at heat 4). Stage 1 as on every seed: 61 lines crossing, 27 on a layer of both ends.
KiCad: track_dangling 6 (9), via_dangling 13 (13). The pairs: coupled 92 %, every skew within its limit
(ETH_TRD2 0.035, the low bump). Seed 0 not run (`day.sh` thread B: too late to end by 15:00).

### 2026-12-12, 16:00 to 16:30: the neck only where needed, discussed; tonight's two runs without the neck

Committed the day's work (e8dd211). The user asked what the neck only where needed does to the plain nets. From
the night of 2026-12-09 (before the pairs were laid first): the neck everywhere cost the plain nets at U1 (36 open
with an end at U1 over five seeds, against 15 without the neck); likeliest a narrow pair passing between U1's balls
and taking the plain nets' ways out. Laid first, a pair sees nothing of those ways out, so today's whole runs (the
neck on) may carry that loss. On the mainboard the neck only where needed is the neck off (all nine laid at full
width in stage 1). The user: "Yes" to two whole runs tonight without the neck, at price 10, seeds 1 and 2
(`day12/night12.sh`, `rr-o2.jar`, `mb-n12-k1`, `-k2`, one after the other, about 3:15), against `mb-n12-o1`, `-o2`.

### 2026-12-12, 16:35 to 16:40: the neck only where needed, built and tried on a test board: nothing for it to do

`mb-n12-k1` started 16:31 (`day12/night12.sh`, the user: "You can start one now, the other one when it finishes").
Built, not committed: `Board.pairNecks` (a pair's neck limited to a shape), `PairNets.necks(..., where)`,
`PairsFirst.neckWhereNeeded` (stage 1 at full width; a pair FAILED gets a neck at its end nearest its open
connection, inside that part's pin field grown by the pair's width and the pair's rule areas, and stage 1 again),
`-Dwe.pairs.neckNeeded` (on). Test board (`PairRoutingTest.aPairNecksDownOnlyAtTheEndWhereItCannotGetOut`, files
also in the session scratch `neck/`): pair D 0.2 / 0.2 in the middle of a pin field 1.0 mm apart, an area rule
0.1 / 0.1 over the field and over a band across the way.

- Three rows, 0.6 mm gaps: the pair is laid at full width; each side leaves by a lead of its own (0.2 at 0.2).
- 0.55 mm gaps: laid at full width from a port outside the field; the leads to the port are drawn 0.1 (the area
  rule narrows each lead as a trace of its own).
- 19 rows (wider than `pairs.portReach`, 8 mm): the pair is left out before the routing ("U1-190 lies in the way
  out of U1-1 and U1-2, and no place near them to meet, and no place near them for the pair to start") and routed
  as two loose nets; so it is with `-Dwe.pairs.neck=true` as well (scratch jar): an end is judged at the pair's
  full width before any neck is made.

So a pin field within 8 mm is left by a port with narrowed leads, and one beyond is not left as a pair at all,
neck or not: a pair FAILED for its width at an end, which the loop answers, did not come about. The neck in
stage 1 only ever narrowed pairs that had got out already (the mainboard: all nine laid at full width).

### 2026-12-12, 16:45 to 17:30: the neck where pairs crowd (the user: "I do not get it ... a real use case"; "Agreed")

Explained: at the pins a pair leaves by two leads, which the area rule narrows (so the single-pair test board needs
no pair neck); the need is crowding, as ETH_TRD1 and ETH_TRD3 at J1603 on 2026-12-08 (ETH_TRD3 "no room in 3
gaps ... a trace of ETH_TRD1 (pair) in the way"; 0 of 5 laid without the neck on 2026-12-09, 5 of 5 with).
The test replaced by `aPairNecksDownOnlyAtTheEndWhereThePairsCrowd`: pairs A, B, C (0.2 / 0.2) leave J1, a row at
0.5 mm (G P N G P N G P N G), through a channel between J1's walls; NECK_J round J1, NECK_MID a pinless band
across the way, both 0.1 / 0.1 / 0.1.

- Channel 2.0 mm, area 1.5 mm short of the design's margin: C necked, not laid (its core ended at the channel's
  mouth). The pin field now grown by twice the pair's width, the area as the design's (pins' extent + 1.5 mm).
- Then C necked and still "a trace of B (pair)" in its way: the loop now also necks a pair named in the way of a
  pair already necked at that part. B necked and laid, C broke a clearance at the wall's corner (0.1 mm slack).
- Channel 2.3 mm: without the neck the run stops; with it C at J1, then A at J1 (in C's way), all three laid,
  B at full width throughout, every pair full width across NECK_MID; the pairs laid again 2 times, 0.4 s. Picture:
  `docs/switches/routing/sw-pairs-neckneeded.png`.

The pair test classes pass (45). Owed (memory: the night run beside the user's work): the mainboard's stage 1
with `-Dwe.pairs.neckNeeded` (nothing fails there, so the same as `n10`) and the J1604 subset; the full suite.

### 2026-12-12, 17:35 to 17:50: PCIE_REFCLK's "vias 8 mm apart": the port on the wrong layer without `boneFirst`

From `day12/n10.ses` (stage 1, no neck, price 10, seed 0): the pair runs coupled on F.Cu from its far end to its
port at (144.30 / 144.70, -136.55), 5 mm north of its U1 balls (144.5, -141.5 / -142.5). The balls are deep in U1
and reached through their dog-bone vias (144, -141 / -142) on B.Cu. The port stands on F.Cu (`PairNets.portOn`:
the pads' layer, unless `boneFirst` asks for the far outer layer), so each lead (a net of its own, port to ball)
changes layer by a via of its own: P's goes 5.4 mm north on F.Cu to room for its via (143.77, -128.71) and 9.3 mm
back south on B.Cu, N's 3.8 mm east to its via (148.95, -135.15). The two "vias 8 mm apart" are the leads', not
a via pair of the pair; the "2 vias" of each side are its lead's via and its ball's dog-bone.

REFCLK by run: without `boneFirst` coupled 35 to 50 % (n0 35, w0 50, w10 36, n10 not tuned, 15.1 mm skew; the
whole runs `mb-n12-o1`, `-o2` 36 %, 2 vias a side); with `boneFirst` and `viaAhead` (bv0, bv10, bvn10) the port
is on B.Cu, the leads come from the dog-bones with no via, the pair changes layer by one via pair, coupled 79 to
80 %, together 93 to 95 %. No other pair differs between w10 and bv10 but for the meander's mend (PCIE_FPGA_TX,
also from a port, 74 / 73 %). No change of code: it is one more reason for `boneFirst` (and `viaAhead`) as stage
1's defaults, which want whole runs.

### 2026-12-12, 17:50 to 18:00: `boneFirst` and `viaAhead=-0.5` on by default with pairs (the user: "Do both")

`PairNets.BONE_FIRST` on unless `-Dwe.pairs.boneFirst=false`; `Paths.VIA_AHEAD` -0.5 unless set (NaN: off). Both
act only where pairs are routed as one (`-Dwe.pairs`, off by default), so runs without pairs and the bench are
untouched; with `pairs.alone=false` (the pairs among the rest) they now hold too. The pair test classes pass
with the new defaults (45). From the stage-1 runs: 22 crossing against 27, REFCLK 80 % against 36 %, all nine
laid, every skew within. Owed: whole mainboard runs with both (the night's `mb-n12-k*` have them off).

### 2026-12-12, 17:50: Glasgow's Z6 looked at again (the user: "Let's look at Z6 first"; the runs: "Yes")

Today's `glp10` (stage 1, rr-o3): Z6 from a port at U8, N's lead U8-R1' -> U8-R1 "no way but across other
traces ... a trace of Z6_P": the pair twisted between its ends (P1 above R1 at U8, P the lower pin at J6), the
run stops for it. `pairs.turn` (off) on the 29 pairs alone, 2026-12-10 (`gt4`): Z6 and Z10 whole without vias,
but Z11 and Z9 "no room in 4 gaps ... between pad J6-31 and pad J6-MP; traces of Z13, Z15 in the way" and Z8
(a via of Z7): pairs crowding at J6 (no neck rules on Glasgow); the join 687 s against 324. Not tried since the
pairs are laid first, nor with `boneFirst` / `viaAhead` as defaults, the price, or the check by copper.
`day12/z6.sh` (after `checks.sh`): Glasgow's stage 1 with rr-o4, `pairs.loose`, price 10, seed 0, without
(`z6/g0`) and with `pairs.turn` (`z6/gt`), 2 x 6 GB.

### 2026-12-12, 19:40: the whole mainboard without the neck (`day12/night12.sh`, rr-o2, price 10)

| Seed | Neck | Run | Routed | KiCad open (nets) | KiCad errors | Vias | Time |
|---|---|---|---|---|---|---|---|
| 1 | on | `mb-n12-o1` | 1218 / 1243 | 24 (22) | none | 1933 | 1:31 |
| 1 | off | `mb-n12-k1` | 1211 / 1243 | 31 (23) | skew_out_of_range 1 | 1890 | 1:41 |
| 2 | on | `mb-n12-o2` | 1220 / 1243 | 22 (19) | none | 1966 | 1:47 |
| 2 | off | `mb-n12-k2` | 1211 / 1243 | 30 (24) | skew_out_of_range 1 | 1933 | 1:24 |

Without the neck: 30.5 open against 23 with it, on both seeds 7 to 8 more. Stage 1 lays all nine both ways and
the crossings hardly differ (26 on a layer of both ends against 27). The open ones are not at U1 (by first item:
MGTAVCC tracks, R50, U10, J1603, MPU_3V3 ... spread out), so the 2026-12-09 pattern (the neck cost the plain nets
at U1, before the pairs were laid first) does not repeat. The KiCad skew error is PCIE_REFCLK: without the neck
(and without `boneFirst`, rr-o2) its leads take their own vias, P 43.9 mm against N 28.7, skew 15.1 mm, coupled
42 %; with the neck it was within its limit. So with the pairs laid first, narrowing the pairs in the `NECK_*`
areas *helps* the rest by about 7 open on two seeds, by a way not yet understood (narrow pairs take less room in
U1's and the connectors' fields where the plain nets come out?). Consequence: `pairs.neckNeeded` on the
mainboard is the neck off, so it may cost what this shows; the next whole runs with rr-o4 need the neck on and
off side by side.

### 2026-12-12, 19:45: why the neck helps the rest (`mb-n12-o*` against `-k*`)

The open connections ending at a part (the router's "unrouted" lines): neck on J1603 5 and 3, U1 10 and 11;
neck off J1603 7 and 10, U1 14 and 11. The gap is mostly at J1603 (the MPU module's connector, two columns of 50
pads at 0.4 mm, x 108.4 and 111.5, y 83.2 to 102.8; `NECK_M1_ETH` is only its top, 6.7 x 4.8 mm). The pair copper
by area (mm, P and N together): neck on: NECK_JACK 109 at 0.1, NECK_U1 43 at 0.1, NECK_M1_ETH 20 at 0.1,
NECK_M1_PCIE 22 at 0.1, outside 927 at 0.205; neck off: NECK_JACK 111, NECK_U1 34 at 0.1 (the lead rule) and 14 at
0.205, NECK_M1_ETH 22 and NECK_M1_PCIE 16 at 0.205, outside 859. Picture `build/eval-2026-11-17/day12/j1603-neck.png`
(left on, right off; pairs red F.Cu / blue B.Cu, plain nets pale, KiCad's open connections black): with the neck
the four Ethernet pairs reach their pins inside the area at the connector's top end, and the channel between the
two columns (where the plain nets of pins 21 to 62 come out by vias) stays free. Without it the full-width pairs
can't turn onto their pins in that space: the F.Cu pair goes down into the channel and the B.Cu pairs cross the
channel diagonally lower (y 87 to 90), taking the room the plain nets come out by: 4 to 7 more open there. Stage 1
can't see this (the plain nets are not there), nor can the price (lines between pads, not the ways out of a
pin field), so `neckNeeded` (a pair not laid) never fires for it. The designer's areas are where the designer
allowed the neck; with them a pair's end is compact.

### 2026-12-12, 20:30: the checks; the check by copper made a piece of one point; Glasgow's Z6

**Checks (`day12/checks.sh`, rr-o4):** the suite 352 tests, none failing; the bench 9 of 9 byte for byte against
`day10/bench11`. **But the mainboard's stage 1 (`chk/s1`) laid 8 of 9**: PCIE_REFCLK "no room in 1 gap (1 narrowed
after a rule was broken there, the first on B.Cu between pad C1556-1 and pad C1555-1)"; `neckNeeded` necked it at
U1, still not laid; the run stopped. The J1604 subset (`j4`) stopped the same way (`j3`, rr-o3: 111/118). Night13
was held (its waiters stopped) before it started. rr-o4 with the old `Drc.java` (`rr-o4h`, `chk/s1h`): 9 of 9
(57 crossing, 22 on a layer of both ends, REFCLK 80 %). A scratch jar printing the violations the repair sees
(`chk/s1x`): REFCLK's wide net "outline", distance 92.15 mm, required 0.608, at (147.1, 182.9) on B.Cu. The
cause: `Drc.pieces` now splits a trace where its copper's areas change; a segment of no length (a point twice
over) has a disc for copper, which can be wholly in an area its neighbours are only partly in, so it became a
piece of its own: a line of one point, which `board.outline.contains` does not hold: an "outline" violation 92 mm
inside the edge, and the gate there narrowed. (The old code could do the same where the centre-line mask changed
at such a point, rarely.) Fix: a segment of no length is skipped (it goes with its neighbours); test
`LocalRulesTest.aTracesPointTwiceOverIsNoPieceOfItsOwn` (fails without the fix: "a piece of no length"; 19 of 19
with it). rr-o5 (the fix): stage 1 9 of 9, the SES byte for byte that of the old check (`chk/s15` = `chk/s1h`).
Night13 now uses rr-o5, after the suite and the J1604 subset (`day12/prenight.sh`).

**Glasgow's Z6 (`day12/z6`, rr-o4, `pairs.loose`, price 10, seed 0; no rule areas on Glasgow, so the check fix
does not touch it):**

| | Laid | Not laid as a pair | Crossing (on a layer of both ends) | Time |
|---|---|---|---|---|
| without the turn (`g0`) | 21 of 29 | Z6 (N's lead at U8-R1 blocked by Z6_P's lead), Vin ("P and N would cross at an end") | 183 (19) | 222 s |
| with `pairs.turn` (`gt`) | 21 of 29 | Z13 (J6-31 / J6-MP, traces in the way), Z1 (J6-30, "8 too narrow") | 197 (19) | 565 s |

As on 2026-12-10: the turn lays Z6 (and Vin), and two others are lost at J6 for it, in the same place (between
J6-30/31 and J6-MP). The rest of today's code (pairs first, `boneFirst`, `viaAhead`, the price) did not change
that. The time 2.5 times.

### 2026-12-12, 20:35: Glasgow's J6, the designers' pairs against ours (the user: "Do both")

Picture `build/eval-2026-11-17/day12/z6/j6.png` (the designers from the original revD1 board, `g0`, `gt`; pairs
by layer: F.Cu red, In2 orange, In3 green, B.Cu blue; other nets pale; J6 the DF12 2 x 30 at 0.5 mm, rotated:
pins 1 to 30 the column away from U8, 31 to 60 the column facing it, an MP pad at each end). The designers' 16 Z
pairs follow one rule: **a pair whose pins are in the column facing U8 runs on F.Cu with no via (Z0, 2, ..., 14);
a pair whose pins are in the far column runs on In2, under the near column, and comes up by a via pair in the
channel between the columns, beside its pins (Z1, 3, ..., 15, two vias each)**. They leave U8 as one bus, straight
west, in the order of the pins. None goes round a connector end. Ours (`g0`): the even pairs as often on In3 or
B.Cu as on F.Cu with two vias (Z0, Z4, Z8, Z12), the odd ones spread over F.Cu, In3 and B.Cu; long diagonal ways
from U8, and some round the connector's ends (between J6-30 or J6-31 and an MP pad). That end is where `gt` loses
Z13 (pins 9, 10, far column: "between pad J6-31 and pad J6-MP") and Z1 (pins 27, 28, far column: at J6-30). So
the J6 losses are not a lack of room: the far column's pairs try to reach their pins round the end instead of
under the near column and up in the channel.

2026-12-12, 20:39 (`day12/prenight.sh`, rr-o5): the suite 353 tests, none failing; the J1604 subset (`chk/j5`)
113/118, all its pairs laid and kept, coupled 94 %, against 111/118 with rr-o3 (`j3`). Night13 started 20:38
(`mb-n13-d1` first).

### 2026-12-12, 22:40: the night's first run; the machine free till 09:00

`mb-n13-d1` (rr-o5: boneFirst, viaAhead, the copper check, neckNeeded; the neck off; price 10; seed 1; 1:27):
KiCad 18 open in 17 nets, no errors (warnings only), 1931 vias; pairs 9 of 9, coupled 94 %, skew 0. Against
seed 1 on rr-o2: neck off (`mb-n12-k1`) 31 open and a skew error, neck on (`mb-n12-o1`) 24.

The user at 22:30: "I closed all unused apps. You have the machine till 9:00." A second worker (c) started at
22:34 (`night13c.out`; night13b finds too little memory at 23:00 and stops). Seed 4 (`mb-n13-d4`, `-n4`) added
to the queue to use the window: two workers end about 06:30, before the 07:15 cut.

### 2026-12-13, 05:10: the night of 2026-12-12, seeds 0 to 3 (rr-o5, price 10)

KiCad on the whole mainboard; `d` = the neck off (`neckNeeded`), `n` = the neck on (`pairs.neck=true`):

| Seed | d: open | d: errors | d: vias | n: open | n: errors | n: vias |
|---|---|---|---|---|---|---|
| 0 | 21 in 21 nets | 0 | 1932 | 19 in 19 | 0 | 1938 |
| 1 | 18 in 17 | 0 | 1931 | 18 in 17 | 0 | 1897 |
| 2 | 15 in 15 | 0 | 1959 | 22 in 19 | 0 | 1921 |
| 3 | 19 in 16 | 1 starved_thermal | 1964 | 17 in 17 | 0 | 1920 |
| mean | 18.25 | | 1947 | 19.0 | | 1919 |

Pairs: 9 of 9 on every run; d 533 mm a net, coupled 94 %, together 98 %; n 552 mm (n3: 539), 95 %, 99 %.
Times 1:27 to 1:57 (two runs side by side from 22:34). Against rr-o2 (price 10, seeds 1, 2): neck off 31 / 30
(and REFCLK's skew error), neck on 24 / 22. **The new code (boneFirst, viaAhead, the copper check) takes about
6 to 12 open off on both settings; between the neck off and on no difference shows** (18.25 against 19.0 over
four seeds, within a seed's spread). The J1603 effect of 19:45 was on rr-o2, where REFCLK's leads and the
centre-line check were still in play.

`mb-n13-d4` crashed at 04:58 after 58 min: SIGSEGV in the JVM's G1 GC thread (`G1ParScanThreadState::
trim_queue_to_threshold`, Temurin 25.0.5; report `mb-n13-d4-crash/hs_err_pid2627927.log`; systemd kept a 3.5 GB
core dump). A JVM fault, not the router's; rerun from 05:02 (`night13d.out`). `mb-n13-n4` from 04:58.

### 2026-12-13, 06:55: seed 4, and the five seeds together

`mb-n13-d4` (rerun, 1:44): 17 open in 16 nets, no errors, 1941 vias. `mb-n13-n4` (1:51): 22 open in 20 nets, no
errors, 1915 vias. Pairs 9 of 9 on both.

| | Seeds 0..4: open | Mean | Errors | Mean vias |
|---|---|---|---|---|
| Neck off (`neckNeeded`, the default) | 21, 18, 15, 19, 17 | 18.0 | 1 (d3 starved_thermal) | 1945 |
| Neck on (`pairs.neck=true`) | 19, 18, 22, 17, 22 | 19.6 | 0 | 1918 |

By seed, on minus off: -2, 0, +7, -2, +5 (mean +1.6). No gain from the neck on the new code; it stays off, a
trial. Every run here had the price at 10; the new code at price 0 is not measured, so the price is not yet shown
to be needed on top of boneFirst / viaAhead / the copper check.

### 2026-12-13, 10:30: why the neck no longer helps

The router's open connections of the night (`unrouted:` lines; ends at J1603, at U1, elsewhere), mean of five seeds:
the neck off 3.8 / 7.4 / 6.4, on 3.4 / 9.2 / 7.0. On rr-o2 (seeds 1, 2): off 7, 10 at J1603 (14, 11 at U1), on 5, 3
(10, 11). **At J1603 the neck off no longer costs (3.8 against 3.4); at U1 the neck on still costs (9.2 against
7.4), as on 2026-12-09.**

Pair copper inside J1603's channel (x 108.6..111.3, between the two columns; stage 1 is the same on every seed):
rr-o2 neck off: ETH_TRD0 and ETH_TRD3 (each about 7 mm on B.Cu, by a via pair in the channel); rr-o2 neck on:
ETH_TRD0; rr-o5 neck off: ETH_TRD3 only; rr-o5 neck on: none. Picture `day12/j1603-new.png` (k1, d1, n1; pairs
by colour, B.Cu dashed): on rr-o5 ETH_TRD0 and ETH_TRD2 leave J1603 northward on F.Cu at full width (TRD0 79 mm
against 97 on rr-o2) instead of turning back into the channel by a via.

What moved ETH_TRD0: stage 1 on rr-o5 with `-Dwe.pairs.viaAhead=NaN` (`day12/va/off`): ETH_TRD0 not laid at all
(8 of 9, the run stops; `neckNeeded` necks PCIE_MPU_TX); with it (`va/on`) as the night. So `viaAhead` (no via
point where the pair turns back) is what keeps ETH_TRD0 out of the channel; the copper check alone does not.

So: the neck helped on rr-o2 because two full-width pairs turned back into J1603's channel and took the plain
nets' way out; `viaAhead` now keeps one of them out, one pair there costs little, and the neck's old cost at U1
(narrow pairs between the balls, NECK_U1) is left over.

### 2026-12-13, 10:37 to 10:50: Glasgow's J6, why stage 1 does not take the way under (the user: "Yes")

Glasgow's stage 1 (rr-o5, `pairs.loose`, price 10, seed 0; `build/eval-2026-11-17/day13/j6.sh`): the control
`c0` is `day12/z6/g0` byte for byte (240 s); with `-Dwe.viaPitches=10` (`v10`, 276 s) 22 of 29 laid against 21
(Bank C's Vin too; Z6 still open at U8). The J6 pairs, `c0` against `v10`: 15 of 16 laid in both, P's lengths
summed 251.6 against 251.7 mm, 29 against 26 vias, crossing 183 (19) against 184 (15). Z1 (pins 27/28) takes the
way under in `v10` (a via pair in the channel, In3 under the near column), in `c0` it dives to B.Cu only to pass
round the bottom end. Pictures `day13/j6/j6-v10.png`, `day13/j6/bottom.png`.

**Z1 alone** (`day13/one.sh`, RouteSome, the other pads without net; 32 s): at 46 and at 10 the same SES: round
the bottom end on F.Cu between pins 30/60 and the MP pad, no via (`day13/j6/z1.png`). So for one pair the way
round is its cheapest and no via price makes the way under win; the via price is not the cause. The cause is the
order: stage 1 lays one pair at a time, each the cheapest way left. The pairs near a connector's end take the room
round it first (no via); the ones after them get what is left: B.Cu round the end, or (with `pairs.turn`, which
moves leads at the ends) nothing (Z13, Z1 lost on 2026-12-12). The designers' rule (every far-column pair under the
near column by a via pair) is a plan for the group of pairs at one connector, not the cheapest way of any one.
Nothing in stage 1 now sees a group: the price of the other nets' lines does not (a pair round an end crosses few
of them; on Glasgow the J6 pairs' crossing is the same either way).

Not measured: whether our J6 costs Glasgow's other nets. Glasgow whole with the pairs stage has not been run
since the defaults of 2026-12-12 (the stage stops on Z6 and Bank C's Vin: `-Dwe.pairs.stop=false` to go on).

### 2026-12-13, 10:55: night14's queue started by day (the user: "Put Glasgow first in the queue. You can start one run")

`build/eval-2026-11-17/day13/night14.sh` (rr-o5), worker a from 10:55, one run at a time (18 GB), the rest of the
memory for the day's tests; a second worker in the afternoon's window (about 5 hours, the whole machine) and the
night. Queue: `glasgow-n14-p0` (Glasgow whole, the pairs stage at price 10, `pairs.loose`, `pairs.stop=false`,
seed 0: what the pairs as stage 1 lays them cost the rest; against `glasgow-n10-v` 3 open and `-hv` 10 open;
expected 1:25 to 1:40 as `-hv`, possibly 3.5 h as the older pairs runs), then `mb-n14-z0`…`-z4` (the mainboard at
price 0, seeds 0 to 4, against `mb-n13-d*` at price 10: 18.0 open). A file `day13/night14.stop` ends a worker
before its next run.

### 2026-12-13, 11:05 to 11:30: Glasgow's Z6, the turn only where it is needed (the user: "Let's start 1")

Z6 alone (`day13/j6/z6`, RouteSome, rr-o5): not laid, "U8-R1' -> U8-R1: ... 1 trace in the way (a trace of Z6_P)".
So Z6 fails by itself, not for the order. The pair is twisted: at J6 N (49, y 109.95) is above P (50, 110.45),
at U8 P (P1, y 112.61) above N (R1, 113.41); a pair straight from J6 east to U8 arrives with P on N's side. The
designers (all F.Cu, no via): P runs south past R1 and into P1 from inside the array, between ball columns 1 and
2; and Z10 (P N1, N P2, as twisted) the same way north: N from P2 up between the columns and west round N1.

The turn everywhere (`pairs.turn`, `day12/z6/gt` against `g0`) changes many pairs: Z10 and Z2 laid on F.Cu with no
via (Z10 11.3 mm against 19.0 with 2 via pairs), Z11 15.7 against 26.1 mm, Z6 and both Vins laid; Z13 and Z1
lost at J6 (order). A scratch switch `-Dwe.x.turnOnly=NAME,...` (the turn for the pairs whose names end so; jar
`day13/rr-x2.jar`; off it is `c0` byte for byte, `x0`), Glasgow's stage 1, seed 0, price 10, `pairs.loose`:

| Run | Turn for | Laid | Not laid (real pairs) | Time |
|---|---|---|---|---|
| `c0` | none | 21 of 29 | Z6, Bank C's Vin | 240 s |
| `t6` | Z6 | 19 | Z10 (N's way out of P2 taken by Z6's turned lead), Bank A's Vin (would cross at an end), Z8 (now too short for a via pair: its ends changed) | 273 s |
| `t3` | Z6, Z10, Bank C's Vin | **22** | Bank C's Vin (would cross at an end) | 372 s |
| `gt` (2026-12-12) | every pair | 21 | Z13, Z1 (no room at J6's ends) | 565 s |

`t3`: all 16 of the FPGA's pairs laid, Z6 (10.5 mm) and Z10 (11.3 mm) on F.Cu with no via as the designers'; Z13
34.8 mm against 16.2. **But a via hole violation**: Z3_P's via (149.171, 113.832) and Z1_N's (149.020, 114.237),
0.43 mm apart, holes 0.23 against 0.25 (the run's own measure says VIOLATIONS): two pairs' vias in J6's
channel too close; the other runs of the day are clean. Not looked at further yet.

So the turn is needed by the pairs whose ends are twisted (Z6, Z10), and given to all it costs elsewhere (the J6
ends, by the order). The rule that gives `t3`'s set: as `neckNeeded`, stage 1 at first without the turn; a pair
not laid gets the turn and stage 1 is routed again; until no pair not laid is left without it (Z6 and Bank C's
Vin, then Z10 when Z6's turn takes its way). Bank C's Vin "would cross at an end" is decided after the routing
(the wide net's route arrives at an end from the side that puts P on N's pad, `PairNets` 1966), and the turn at
the fan-in does not mend that.

### 2026-12-13, 11:30 to 11:50: the via hole violation found and mended; `pairs.turnNeeded` built (the user: "yes")

**The violation** (`t3`: Z3_P's via and Z1_N's, holes 0.23 apart): both are vias of the pairs' wide nets; the wide
vias' centres stand 0.891 mm apart, where copper asks 0.882 (the radii, the widest clearance, 0.02) and the holes
0.912 (`Legal.holesApart` of the two wide vias). A new via is placed by the hole rule (`Context` at the plan's
commit); a via **moved** (`Context.moveViaTo`) was checked by copper only. Mended: a move keeps the holes apart as a
new via does (`-Dwe.holesMoved`, on; false: as before). Test `HolesApartTest.aViaMovedKeepsItsHoleFromAnothersHole`
(two nets each from a front pad to a back pad, vias 0.3 / 0.2, clearance 0.1, hole to hole 0.25; one via stepped
towards the other 0.01 mm at a time: the last place 0.45 to 0.46 mm from it; without the mend 0.4285, as on
Glasgow). `h3` (rr-x3, the mend, the turn for Z6, Z10, Bank C's Vin): 22 of 29 as `t3`, the measure OK.

**`-Dwe.pairs.turnNeeded`** (on with `pairs.alone`, unless `pairs.turn`; `Board.pairTurns`,
`PairsFirst.turnWhereNeeded`; the scratch `we.x.turnOnly` taken out): stage 1 first without the turn; each pair
not laid (outcome FAILED) and not yet allowed it gets the turn and stage 1 is routed again, until none is left.
Test `PairRoutingTest.aTwistedPairIsLaidWithALeadTurnedOnlyWhereItNeedsIt` (one layer; J1 a column of pins at 0.5
mm behind a wall, U1 three columns of balls at 0.8; pair X twisted, Y not): without it X not laid, the run stops;
with it X laid in one more round, Y not turned, no rule broken.

Glasgow's stage 1 (`tn`, rr-x4 = both, seed 0, price 10, `pairs.loose`): **22 of 29, all 16 of the FPGA's pairs**;
turned where needed: Z6 (laid), Bank A's Vin (laid), Bank C's Vin (not laid) in round 1, Z10 (laid) in round 2;
the measure OK; 853 s against 240 (the two rounds 609 s). Z6 10.5 mm and Z10 11.3 mm on F.Cu with no via; Z13 34.8
mm (16.2 in `c0`), Z2 18.4 mm on F.Cu (13.8 with 2 via pairs in `c0`), Z11 13.8 (26.1). Bank C's Vin: not mended by
the turn ("would cross at an end" is decided after the routing).

12:00: the bench with rr-x4 (both changes; `day13/bench-x4`): 9 of 9 byte for byte against `day10/bench11`; the
suite 355 tests, none failing.

12:05: committed (f465afb). `day13/night14b.sh` (not started): a second worker, its own queue first
(`night14b.queue`: `glasgow-n14-t0`, Glasgow whole with rr-t1.jar = f465afb, the rest as `glasgow-n14-p0`), then
night14's queue; to start in the window for two runs (this afternoon's, or the night).

### 2026-12-13, 12:35 to 13:10: Glasgow's Bank C Vin (the user: "Do 1")

Alone (`day13/j6/vinc`, RouteSome, rr-t2): laid, "from a port at one end", coupled 74 %, skew 0.91 (not tuned).
In the full stage 1 (`dbg`, rr-t2, `turnNeeded` off, `-Dwe.pairs.debug`): "P and N would cross at an end". The
ends: U58-9 (N) / U58-10 (P), the end of a row of a 10-pin part (rows 2.85 mm apart), and a port by R173-2 /
R175-2 (each net has three pads: R173-2, C185-1 for P, R175-2, C185-2 for N). The U58 end faces **into** the part,
between its rows; alone the pair leaves under the part and round below it (`day13/j6/vinc.png`), in the full run
that way is taken and the route goes round the end of U58's row past pin 10 and comes in from the side: P on N's
side. The designers: out of U58 the other way (to the board's edge side) and straight left along the top to the
resistors, on B.Cu.

Why not the outward end: with the other of the two ways (scratch `-Dwe.x.flip`), the port by R173/R175 has no
place: of 528 places, 332 have the other end not ahead, 123 stand behind the other end's start, 73 are off the
board (`portOn`'s counts, scratch). The outward end at U58 faces the board's edge, and a port must stand at least
2 half-pitches plus a width ahead of that end's start along its facing: only the strip by the edge, which has no
room. Let a port stand up to 1 mm behind it (scratch `-Dwe.x.behind=-1`, with the flip; `vinb-1.0`): the outward
end is taken and the pair runs as the designers' (out of U58 and along the top, `day13/j6/vinb.png`), but the
port's leads loop round R175-2 and down to C185-2: coupled 68 %, skew 4.7 mm. At 0 (`vinb0.0`) the inward end was
chosen again. Scratch jars `day13/rr-x5.jar` (flip), `rr-x6` (counts), `rr-x7` (behind); the tree is as f465afb +
0b2673c.

### 2026-12-13, 13:51: the mainboard at price 0, seed 0 (night14, rr-o5)

`mb-n14-z0` (`-Dwe.pairs.others=0`, seed 0, heat 8, 1:41, 18.2 GB): 1212 / 1243 routed, KiCad **29 open** in 26
nets; the same seed at price 10 last night (`mb-n13-d0`) 21. One seed; z1 to z4 follow (two workers from 13:10).

### 2026-12-13, 16:10: the queue so far (night14, rr-o5; glasgow-n14-t0 on rr-t2)

| Run | What | KiCad open | Time, RSS | Pairs |
|---|---|---|---|---|
| glasgow-n14-p0 | rr-o5, pairs stage, `stop=false`, price 10; variants 3, 4, 5, 7 lost (the T3 catch) | 17 in 17 nets | 1:15 | 21 of 29 kept; coupled 55 %, together 69 %; 183 of 1130 other lines cross a pair |
| glasgow-n14-t0 | rr-t2 (turnNeeded, holesMoved, the refused plan): **no variant lost** | 18 in 17 nets | 1:35, 18.3 GB | 22 of 29; coupled 67 %, together 82 %; 139 cross |
| glasgow-n10-v | no pairs | 3 | | |
| glasgow-n10-hv | the designers' pairs locked | 10 in 8 nets | | the designers': 63 % / 81 % |
| mb-n14-z0 | mainboard, price 0, seed 0 | 29 in 26 nets | 1:41 | 9 of 9 |
| mb-n14-z1 | price 0, seed 1 | 22 in 21 nets | 1:49, 18.3 GB | 9 of 9 |

At price 10 (mb-n13-d*, rr-o5) seeds 0 and 1 had 21 and 18. Glasgow t0: stage 1 took 664 s (the turn where needed:
Z10, Z6, Bank A Vin laid, Bank C Vin not; two rounds more, 499 s). Its one `hole_clearance` error is the board's own
(H5's pad 1 against its own NPTH hole; also in glasgow-n10-v); starved_thermal 106 (92 without pairs). The pairs
now cost Glasgow 15 open against no pairs, 8 against the designers' pairs locked: J6 (T31) is where to look.

17:20: mb-n14-z2 31 open in 29 nets (1:52), mb-n14-z3 31 in 28 (1:35). Price 0, seeds 0 to 3: 29, 22, 31, 31
(mean 28.3) against price 10 on the same seeds (mb-n13-d0 to d3): 21, 18, 15, 19 (mean 18.3). Seed 4 (worker b)
runs to about 18:30. Four of five seeds already say it: the price is needed on the new code.

18:20: mb-n14-z4 31 open in 29 nets (1:38, 18.3 GB). **Price 0, five seeds: 29, 22, 31, 31, 31 (mean 28.8)
against price 10 on the same seeds (rr-o5, mb-n13-d0 to d4): 21, 18, 15, 19, 17 (mean 18.0).** Worse on every
seed: the price stays (`-Dwe.pairs.others=10`; whether it becomes the default is the user's).

### 2026-12-13, 20:40: T23 looked at (starved thermal reliefs, Glasgow `glasgow-n14-t0`)

`tools/starved.py`: 106 starved_thermal, 102 of them GND surface pads on B.Cu, "spokes 1 of 2" (no pairs,
`glasgow-n10-v`: 92, 89 of them so). Glasgow's B.Cu GND pour: thermal gap 0.4, spoke 0.4, clearance 0.11; the
project asks 2 spokes. New `tools/spokes.py RUNDIR/kicad BOARD` (scratch, slow): what stands in each of a starved
pad's four spoke ways (a corridor of the spoke's width and the clearance, out to the gap and a spoke beyond). In
the commonest cases two or three of the four ways pass pads of other nets (fine-pitch pins: U41-2, 0.35 wide,
has its package's other pins on every side; small passives beside other parts), and other nets' traces and the
pad's own trace and via take the rest. (The tool counts the pad itself as "own pad"; harmless.) So the fix is not
a keep-out of a few corridors: the router would have to leave the one or two free ways of each such pad to its
pour, its own trace and via included, which changes the fan-out of every plane pad on a pour layer: a change of
the routing, judged by perturbed runs and whole boards, some days, for KiCad's error count only (no connection is
open for it; the pad is joined by its own trace and via).

### 2026-12-13, 20:50: T8's last try: the ways out laid before the pairs (`-Dwe.pairs.waysFirst`, a trial)

Glasgow's whole run (`glasgow-n14-t0`) loses about 8 open against the designers' pairs locked, mostly at U8: 76 of
its 88 ways out laid in stage 2 against 88 without pairs (20:00 above). The trial lays the ways out and the
dog-bones on the whole board first (`Router.waysOut`, as a routing lays them) and gives stage 1 those of the other
nets (not the pairs', not the planes') as copper of no net. Stage 1 alone (`-Dwe.pairs.only`, seed 0, `day13/wf`):

| Stage 1 | Pairs laid of 29 | Not laid (FPGA) | Time |
|---|---|---|---|
| without (`glasgow-n14-t0`'s stage 1) | 22 | none | 664 s |
| `waysFirst=true` (356 pads kept clear) | 20 | Z11 (10 gaps too narrow, the first between a via of Z15 and a dog-bone via of +3V3), Z14 (N's ball U8-L2 shut in: "no way at all"), Z4 (a pad not reached) | 1331 s |

The dog-bones' vias of the other nets close the ways under the array; the stubs shut a pair's own ball in. Next:
`waysFirst=stubs`, the ways out on the balls' layer only (`day13/rr-w2.jar`).

21:00: `waysFirst=stubs` (the ways out on the balls' layer only, 198 pads kept clear): **20 of 29** again; Z14
(its ball U8-L2's way shut in) and Bank A's Vin ("P and N would cross at an end") not laid; 184 of 1130 other
nets' lines cross a laid pair (139 without); 1347 s. Neither form keeps the pairs stage whole, so no whole run was
made. The trial is taken out of the code; its source is `day13/wf/PairsFirst.java.waysFirst` and
`Router.java.waysFirst` (`tried.md`). T8's last try has failed: what the pairs cost Glasgow at U8 stays.

### 2026-12-16, 09:00 to 10:20: pairs on by default (the user: "we really cannot do without it")

The user: "I want to make routing differential pairs the default, because we really cannot do without it. It does
not mean testing around it is finished but as it is it is already rather functional." `PairNets.ON` is on unless
`-Dwe.pairs=false`; the log's line "routed as pairs; reported on after the routing" (the `-Dwe.pairs` in it
gone), "not routed as pairs (-Dwe.pairs=false)" when off. The rest of the pairs' defaults were already "with
pairs" (`pairs.alone`, `.stop`, `.boneFirst`, `.viaAhead=-0.5`, `.others=10`, `.neckNeeded`, `.turnNeeded`).

**A fault the default showed: a pair locked on the board was routed a second time.** `KeptWiringTest
.aPairThatIsOnTheBoardIsReportedAsKept` (written with pairs off) gave 3 connections with pairs on, not 1: `PairNets
.join` joined the pair into a wide net with new end pads whatever kept copper joined its pads, so the pair was laid
again over its own fixed traces (the docs say a locked pair is kept as it is). Mended: `Context.joinedByKept(board,
net)` (the pads joined by touching and by the net's kept copper, as `decompose` finds them) and `join` leaves out
a pair both of whose nets it holds whole; the test passes with pairs on (1 connection, "on the board already, its
traces kept as they are"). Boards without kept copper: unchanged (the check finds none). The day10 runs with the
designer's pairs locked (`mb-n10-h*`) had pairs off, so they are not touched by this.

Tests (366, all passing): `RouterTest.theDifferentialPairsAreReportedOn` routes with `pairs = false` (it tests the
report of pairs routed each net by itself); `IoTest`'s three log-line tests have the new line, and
`theCommandLineReportsOnThePairsOfADsn` now shows both pairs laid and CLK's 5 mm skew tuned to 0.000.

Measured (jar `day16-pairs/rr.jar`, the working tree on 0c107d7, pere, beside chatelet's `day16-ck` and the
meander runs):

| Board | Pairs | With pairs on | Before (pairs off) |
|---|---|---|---|
| The eight bench boards without pairs (`Q-pairs8`, base) | none | SES byte for byte as `P-rs` | |
| ulx3s's bench copy (`Q-pairs`, nine perturbations) | 13 | 219 of 607 routed, 388 open (388 to 389), 156 vias; 220 s; status 4 ("FAILED: 6 pairs are not as asked", short ones routed loose) | `P-rs`: 205 of 590, 384 open; 129 s. 4 more open on all nine |
| ulx3s from source (`day16-pairs/ulx3s-on`, seed 0, `--workers 4`, 6 GB) | 13 | 499 of 504, 70 a variant; KiCad **6 open**; 8 pairs laid (GPDI x4, FPDI_D2, D0, USB_FTDI_D, USB_FPGA_D with 2 via pairs), 5 loose: FPDI_D1 (deep in the balls), FPDI_CLK (U1-A18 in the way), USB_FPGA_PULL_D (14.95 mm between ends), /usb/FTD and FPD (short); FAILED (status 4); 20:57, 7.2 GB | `night16/ulx3s-on`: 498 of 499, 25 a variant, KiCad 2; 13:32 |
| Glasgow (`day16-pairs/glasgow-s1`, `-Dwe.pairs.only=true`, seed 0, `--workers 4`, 8 GB) | 29 | the pairs alone: 22 laid; **STOPPED**: Z11 open (no room in 9 gaps), the six ADC pairs loose (short, three ends, ends 9.9 mm apart); 15:59, 8.5 GB. With the default the run ends there | `night16/glasgow-on`: 1322 of 1326, KiCad 3 |
| PCBWorld 0316 (`day16-pairs/pw0316`) | 1 | 54 of 54, /USB_D coupled 97 %, lengths 0.002 apart; 3 vias, length ratio 1.418; KiCad (score.py) clean | `pw/n16-on`: 54 of 54, 1 %, 3.712 mm; 1 via, 1.187; clean |
| The mainboard | 9 | its baselines have had pairs on since 2026-12-12 (`night16`: KiCad 14.2) | |

So: on ulx3s the pairs cost 4 open by KiCad and half again the time; Glasgow by default stops after its pairs
(as the user decided on 2026-12-10, "on every board"); a board with a short pair by name ends with status 4 even
when everything is routed (the decision of 2026-12-10, 18:00). Those two told to the user.

The meander pictures' runs (`day16-meander/run.sh`) were started at 08:55 without `-Dwe.pairs.only=true` and at 46
minutes were routing the plane vias of the whole board after the pairs (nothing the pictures need): stopped, and
started again with it at 09:45.

### 2026-12-16, 11:00: a short pair is a warning, not a failure (the user: "Make short pairs just a warning, then commit")

`PairNets.Outcome.SHORT` (a `Left` with `brief`: all its pads within `pairs.short` of each other, `isShort`) in
place of `NOT_A_PAIR` for such a pair; `PairsFirst` routes it as two loose nets as before, but its line goes to
`RoutingResult.pairsShort` (not `pairsFailed`), its report says "routed as two loose nets, a warning: ...", the
stage line "N too short to need coupling, routed as two loose nets"; the CLI prints them under `WARNING: N pairs are
too short to need coupling`, the notes as a "warning" note, the JSON as `pairs_short`. The exit status: 4 only for
`pairsFailed`, as before. The routing is not changed (only what is said of it). On ulx3s from source /usb/FTD and
/usb/FPD become warnings; FPDI_D1, FPDI_CLK and USB_FPGA_PULL_D (not short) still fail it (status 4). Test:
`PairRoutingTest.aPairTooShortToBeLaidIsRoutedAsTwoNetsWithAWarning` (no failure, one warning).

### 2026-12-16, 11:15 to 12:05: why the pairs cost ulx3s 4 open; a trial `-Dwe.pairs.reserve`

KiCad's open connections of `day16-pairs/ulx3s-on` (pairs on) against `night16/ulx3s-on` (off): U1-A17
(FPDI_CLK+, a pair routed loose: "U1-A18 lies in the way out"), U1-B11 (GP0, "closer to other copper than the
clearance"), U1-E17 (GN20) and U1-E18 (SDRAM_D12) ("walled in", "no way out through gaps with room"), GP2 at J1 (its
via does not fit beside USB_FPGA_PULL_D+, GN1, GP1, GN2), a GND island; off: GP23 at J2, a +3V3 stub. The four U1
balls are the only balls with copper off and none on (`pcbnew`, scratch). Ways out at U1 103 of 105 (105), dog-bones
215 kept (221). **The cause at E17/E18**: USB_FPGA_D, laid alone in stage 1 and locked, starts deep in U1 (D15/E15),
changes layer at (143.28, 83.0) and (143.28, 83.8), two of the four gaps round E17, and runs on B.Cu (In1.Cu too)
along the gap rows y 83.0 and 83.8 to x 146 to 149 (picture: scratch `u/on-b.png`): the gaps to the right of its vias
on those rows hold no dog-bone in stage 2, and E17, E18 have none left. Stage 1 lays the pairs on a board whose other
balls are copper of no net with no ways out and no dog-bones (`Dogbone.place` bones only balls of routed nets), so
a pair may take the via sites of an array that its deep balls need. General: any pair that leaves an array's
middle through its gaps can do it (the mainboard's PCIe at U1 too, not looked at).

Trial `PairsFirst.RESERVE` (`-Dwe.pairs.reserve`, off): before stage 1, `Breakout.place` and `Dogbone.place` on the
whole board as stage 2 lays them; the stubs and end pads (vias) of balls of nets neither a pair's nor a plane's
go into stage 1 as pads of no net (the stage line says how many). Jar `day16-reserve/rr.jar`:

| Run | Result | Without it |
|---|---|---|
| ulx3s from source (`ulx3s-r`) | **STOPPED** at 93 s: USB_FPGA_D not laid (ends deep at D15/E15: "broke a rule ... clearance 0.1675 where 0.4535 is asked on In1.Cu ... with pad U1-D15/U1-E15"), FPDI_D0 now loose ("U1-A17 lies in the way out", A17's way out held) | 8 laid, 5 loose, the rest routed, KiCad 6 |
| Glasgow's pairs stage (`glasgow-s1-r`, `pairs.only`) | 23 laid (Z11 now laid), STOPPED on 4: Z14, Z4 ("1 of its pads not reached"), /ADC/A2 (no room in 1 gap), Bank A's Vin (P and N cross); 20:35 | 22 laid, stopped on Z11; 16 min |

Holding every site is too strong: a pair whose ends are deep in the array needs some of those gaps itself, and a
held way out shuts a pair's ball in (FPDI_D0 at A17). Not a default as it is. **Dropped 2026-12-16, 14:55** (the
user took T8b in its place): the patch is `day16-reserve/reserve.patch`.

### 2026-12-16, 14:55 to 16:00: T8b un-parked (the user: "Let's try that, yes"); Glasgow's J6 in stage 1

The user asked whether T8b (a laid pair may be moved where it is laid whole again) answers J6, and took it in
place of `pairs.reserve`. First where stage 1 loses its J6 pair. Stage 1 is the whole router (commit, negotiation,
settle with its rescue, drawing and repair) on the pair nets and the plane nets; the rescue already lifts what is
in an open connection's way and keeps the try only if all it lifted goes back in, which is T8b's rule among the
pairs. Scratch `build/eval-2026-11-17/day16-t8b/` (jar of a0c6617 and its trials; `s1.sh` Glasgow's stage 1 whole,
`pairs.only`, 6 GB; `sub.sh` a subset by RouteSome; `results.txt`).

| Run | Laid | Not laid | Time |
|---|---|---|---|
| the 16 J6 pairs alone (`z0`, subset, plane nets kept) | all 16 | none (Z11 with 2 via pairs) | 294 s |
| stage 1, seed 0 (`day16-pairs/glasgow-s1`) | 22 of 29 | Z11 | 16 min |
| seed 1 (`c1`) | 22 | Z9 | 855 s |
| seed 2 (`c2`) | 23 (all it lays) | none: the run would go on | 589 s |
| seed 0, `-Dwe.pairs.others=0` (`p0`) | 21 | Bank A's and C's Vin ("P and N would cross at an end"); Z11 laid | 450 s |

Z11 at seed 0: cause CHANNEL, "no room in 9 gaps on its way (9 too narrow for its trace with nothing in it, the
first on F.Cu between pad J6-36 and a via of Z15)"; every tight gap has Z15's via at one end. A first trial,
`-Dwe.rescue.walled` (a connection with no way even across wires gets a try with the vias at its walls lifted),
never fired (`w0` byte for byte the control): Z11 has a way. A trace of the rescue (`-Dwe.rescue.debug=TEXT`,
scratch; `d0`, `d1`, `e0`, `e1`, the same SES as the controls) shows what it does with the open J6 pair, variant by
variant: it lifts the pairs in the way (Z13 and Z15; Z13 and Z9; Z14, Z12, Z13 and Z9), Z11 goes in, and the lifted
pairs do not go back (each is put back by one search on what is left), so the try is undone. In one variant of
seed 0 (6) only Z13 had to move, it went back, Z11 was laid; that variant ends with Bank D's Vin open.

What each variant leaves open (`e0`, `e1`): seed 0: [Z3, Z13], **[Z11]** (taken), [Z11, Z1, Z15, Z7], [Z9, USB],
[Z15, Z9, Z5, +3V3], [Z13, Z8, Z5], [Bank D Vin], [Z15, Z7]; seed 1: [Z11], **[Z9]**... [Z9] (taken: fewest vias),
[Z13], [Z11, Z7], [Z11, Z9], [Z15, Z7, USB, Bank D Vin], [Z7]. Of 16 variants none lays every pair; 14 of the 16
lose at least one J6 pair. So the race does not throw away a full stage 1 (all that is open is a pair), and J6 is
crowded for the whole router, though the J6 pairs by themselves are all laid. What the rescue lacks: putting the
lifted pairs back together (with the newcomer in place), not one by one by the cheapest way left, which is where
the way under the near column (a via pair in the channel) would have to be found.

2026-12-16, 16:00: night17 started on chatelet (`night17/night.sh`, the jar of 45d0556, pairs on by default): Glasgow
whole with `-Dwe.pairs.stop=false` (seed 0, `--workers 8 --heat 8`, 20 GB), CPArti (12 GB; once more with the stop
off if its pairs stop it), ulx3s seeds 1 and 2 (6 GB); results in `night17/results.txt` with KiCad's check.

### 2026-12-16, 18:05: night17's results (chatelet, the jar of 45d0556, pairs on)

| Run | Routed | A variant | KiCad open | Pairs | Time |
|---|---|---|---|---|---|
| `glasgow-on` (seed 0, `pairs.stop=false`, heat 8) | 1313 / 1329 | 158 | **15** (pairs off, `night16/glasgow-on`: 3) | 22 of 29 laid, Z11 loose; coupled 59 % (off 24 %), skew median 0.29 mm (off 1.15) | 1:56 |
| `cparti-on` | 443 / 513 | 540 | 61 (off 61) | 0 of 2 laid | 1:25 |
| `ulx3s-s1` | 484 / 490 | 67 | 7 | 8 laid, as seed 0 | 55 min |
| `ulx3s-s2` | 478 / 482 | 70 | 6 | 8 laid | 38 min |

Glasgow's open by part: U8 5 (4 vias that do not fit, 1 walled in; the way out of U8-H2), the plane of +3V3 5,
C170 3 and C226 2 (walled in by the router's own vias), R55 2, D70, R13, R17, R90. ulx3s seeds 1 and 2 have 6
and 7 against seed 0's 6 (pairs off: 2, 2, 2): the cost of the pairs on ulx3s holds over seeds; the open are
elsewhere than seed 0's (U8 walled in by a via of GN17; D19 by FT2V5's).

**CPArti's two pairs have the same name** (`/USB/USB_D`, at U23-3/1 and at U23-4/6): both "routed as two loose
nets: routed as a pair, open", the stage line "laid alone first ... kept: 0 of 2", and the run neither stopped
nor failed for them (status 0). `PairsFirst` looks the outcome up by the pair's name (`first.pairLaid.get(p.name())`):
two pairs of one name share one entry. A fault to mend (pairs named by their nets, or the name made unique), small.

### 2026-12-16, 18:45 to 19:50: T8b in stage 1, the lifted pairs laid again together: no gain; the line price is what crowds J6

The user: "Yes to both" (the group negotiation; Glasgow whole seeds 1 and 2 with pairs on, chatelet). Trial
`-Dwe.rescue.regroup=N` (`Ripup.regroup`, patch `day16-t8b/regroup.patch`): where the rescue's open pair goes in
and the pairs it lifted do not go back one by one, all of them are laid again together from where they were
lifted, up to N rounds; who failed goes first in the next round, the gates without room on its priced way get
half a via a round; only when all are pairs' wide nets; kept as any rescue try (all in, nothing worse).

| Run (stage 1, `pairs.only`) | Open per variant (the J6 pairs) | Laid |
|---|---|---|
| `g0` regroup 8, seed 0 | variant 1 [Z11] (5 regroups, none in), 5 [Z15] (was 3 open), 7 [Z15] (was 2) | 22 (Z15 open in place of Z11) |
| `g1` regroup 8, seed 1 | as without (variant 1 [Z9], 3 regroups, none in) | 22 |
| `k0`, `k1` the group grows by the pairs on the gates without room of who failed (at most 12) | as `g0`, `g1`; the groups grew to 3 to 6, none went in | 22, 22 |

The trace (`h0`): Z11 with Z13 and Z15, round after round: Z11 first, Z13 and Z15 out; they first, Z11 out; the
priced gates (17 to 34) do not move any of them; with the group grown, the same. **No gain: the trial is taken out
(the patch kept).**

Without the price on the other nets' lines (`q0`, `q1`, the debug jar, `-Dwe.pairs.others=0`): seed 0 [Z9],
[Z1, Z13], [Z7], [Z7, Z5], **[]**, [Z13, Z9], [Z3, Z7], [Z7]; seed 1 [Z13, Z0], [Z5], [Z15, Z9], **[]** (the race
stopped there): on both seeds a variant routes every pair (key 0 open), against none of 16 at price 10 (`e0`,
`e1`). Laid 21 of 29 all the same: Bank A's and C's Vin "P and N would cross at an end" after the routing (as
`p0`). 450 s against 830. **So J6 is crowded by the price**: at 10 pitches a line of another net crossed, the J6
pairs take ways that cross fewer lines and leave each other no room; at 0 the router finds room for all sixteen,
as it does for them alone (`z0`). The price was chosen on the mainboard (18.0 open against 28.8 at 0, five seeds,
2026-12-13); a sweep was declined then.

### 2026-12-16, 20:45: Glasgow whole with pairs on, seeds 1 and 2 (night17's second part)

`night17/night2.sh` on chatelet (the jar of 45d0556, `-Dwe.pairs.stop=false`, `--workers 8 --heat 8`, 20 GB),
18:47 to 20:45, the two runs side by side:

| Seed | Routed | A variant | KiCad open | Pairs laid | Stage 1 | Time |
|---|---|---|---|---|---|---|
| 0 (`glasgow-on`, 16:00) | 1313 / 1329 | 158 | 15 | 22 of 29 (Z11 loose) | | 1:56 |
| 1 (`glasgow-on-s1`) | 1310 / 1333 | 209 | 22 | 22 of 29 (Z9 loose) | 697 s, turned 3 times 583 s | 1:52 |
| 2 (`glasgow-on-s2`) | 1314 / 1329 | 153 | 13 | 23 of 29, every J6 pair | 476 s, turned 2 times 314 s | 1:56 |
| pairs off, seeds 0, 1 (`night16`) | 1322 / 1326 | | 3, 4 | | | 1:30, 1:47 |

KiCad's open nets: on every seed /ADC/A1_P and /ADC/A1_N (U7.2, U7.3 from R30, R35: the pair left out as 9.88 mm
apart, routed as two loose nets, yet open; with pairs off both route), on seed 2 also /ADC/A4_P (also left out);
/D4, /FLAGB, /FPGA_DONE at U8 (pairs off: /FLAGB, /FPGA_DONE and Z14_N); the rest in the I/O banks (seed 0 and 2:
B.Q5, B.Q6, B.Q7, B.DIR7; seed 1 eleven of banks A and B and +1V1, +3V3). Seed 2 lays every J6 pair and still
has 13 open: **J6 is not where the whole board loses**; the cost is in stage 2, nets walled in by the locked
pairs (the ADC pairs A2, A3 are 85 to 99 mm and 31 to 44 mm long round U7) and the left-out ADC pairs. Mean 16.7
against 3.5.

### 2026-12-16, 21:00 to 21:35: a pair left out shuts nothing in any more (trial); CPArti's two pairs of one name

The user: "Yes" (the ADC's left-out pairs first, then CPArti's names; J6 parked again).

**Glasgow's ADC A1 open on every seed with pairs on.** Glasgow's ADC nets alone (`day16-adc/sub.sh`, RouteSome,
`scratch-2026-12-06/u8/adc.nets`, 37 nets, seed 0): pairs off 0 open (32 s); pairs on 3 open (A1_P, A1_N:
"no way at all, even across other traces"; +3V3 at U7-46), 92 s. Stage 1 alone (`pairs.only`): A1 "not routed".
A pair left out of the laying (A1: R30-1 and R35-1 9.88 mm apart) that is not short becomes in stage 1 copper of
no net (`PairNets.join`, `asLoose` false): nothing is routed for it, its line is not priced (it is a pair net, out of
`OtherLines`; and U7-2 on F.Cu to C47-1 on B.Cu share no layer). The A2 pair, laid first from U7-4/5 with a port at
both ends, turns south on F.Cu half a millimetre in front of U7-3 and U7-2, an A2_N via before U7-3: A1's two pads
(F.Cu only) are shut in between the chip, U7-1 and the locked pair (picture
`day16-adc/tool/z-on.png`; pairs off, `z-off.png`: A1 leaves east by vias).

Trial `-Dwe.pairs.leftLoose` (`Options.pairsLeftLoose`, off; `Router`: `PairNets.join(board, LOOSE ||
pairsLeftLoose, ...)`): a pair left out is routed as two loose nets in stage 1 too, as a short pair is, so the
pairs laid first must leave it a way; only the laid pairs are kept, stage 2 routes it again. The ADC nets
(`ll`): 1 open (GND U6-8 to U6-10, "room came after it was last tried"), A1 routed; 97 s.

**CPArti's pairs** (`night17/cparti-on`: neither laid nor reported failed): its nets `/USB/USB_D+`, `-` and
`/USB/USB_D_P`, `_N` make two pairs of the name `/USB/USB_D`, and PairsFirst looks a pair up by its name. Mended in
`Pair.named`: two pairs of one name are known by their endings too, `/USB/USB_D+/-` and `/USB/USB_D_P/_N` (test in
`IoTest`). Tests: 366, all passing.

Started: the bench check on pere (`day16-adc/bench.sh`: the eight and ulx3s base with the switch off against
`Q-pairs8`/`Q-pairs`, byte for byte expected; ulx3s's nine with it on against `Q-pairs`); night18 on chatelet
(21:35, `night18/night.sh`, the same jar): Glasgow seeds 0 to 2 with `leftLoose` (against 15, 22, 13), ulx3s seeds 0
to 2 with it (against 6, 7, 6), CPArti pairs on with the name fix.

21:50, the bench check (`day16-adc/bench.out`): the eight and ulx3s base with the switch off byte for byte as
`Q-pairs8`/`Q-pairs` (the name fix changes none of them); ulx3s's nine with `leftLoose` on byte for byte as
without it (its left-out pairs were routed loose there already: the bench copy's six are listed "routed as two
loose nets"). So the switch is judged on the whole boards (night18).

### 2026-12-16, 22:00 to 23:15: a price for going round the end of another row (the user: "Let's try it")

The user, on why the designers' J6 is dearer for one pair: "So one issue is that the pairs that loop around in the
end block the others, right? Can we not penalize them just for that fact?" Trial `-Dwe.pairs.rowEnd=N`
(`plan.RowEnds`, `PlanarMap.netOthers`, `Search`: a price on gates for one net; patch `day16-row/rowend.patch`): at
a part whose pads stand in two parallel rows on one layer (J6 2 x 30; on the mainboard J1603, J1604 2 x 50; ulx3s
US1, US2 and Glasgow's J7 to J10 carry no pair laid as one), each row gets a line out of each end along it, N vias'
worth halved long, and a pair's wide net (and its lead-ins) with an end at that part pays N vias for each line of
the other row it crosses on the pads' layer. Why the price is needed (the median pitch 0.5 on Glasgow's maps, a
via 23 mm of trace): Z1 alone goes round the bottom end for 3 to 4 mm against two layer changes.

Counted by `day16-adc/tool/j6count.py` (a J6 pair "round an end" when its F.Cu copper crosses one of the near
row's end lines; vias of the Z pairs in the channel x 147.8 to 149.8; the designers: none round, 16 in the channel):

| Run | Laid (J6) | Round an end | Vias, in the channel | Copper a side |
|---|---|---|---|---|
| J6 pairs alone, no price (`z0`) | 16 | 3 (Z1, Z13, Z15) | 48, 10 | 254 mm |
| alone, 2 vias (`r2-z0`) | 16 | 4 | 44, 6 | 237 mm |
| alone, 4 (`r4-z0`) | 16 | 2 (and 2 on another layer) | 44, 8 | 262 mm |
| alone, 8 (`r8-z0`) | 16 | **0** | 54, **16** | 240 mm |
| stage 1 whole, seed 0, none / 8 | 15 / 15 (Z11 / Z7 open) | 0 (Z1 on B.Cu) / 1 (Z15) | 45, 14 / 47, 12 | 226 / 223 |
| seed 1, none / 8 | 15 / 15 (Z9 / Z11) | 1 / 2 | 45, 12 / 47, 10 | 242 / 246 |
| seed 2, none / 8 | 16 / 16 | 1 / 1 | 51, 14 / 53, 14 | 260 / 252 |

Stage 1 laid 22, 22, 23 of 29 at 8 as without (770 to 840 s, 471 s). The J6 pairs alone at 8 are laid as the
designers lay them (near row on F.Cu, far row down by a via pair in the channel; picture `day16-adc/tool/j6-r8z0.png`);
2 and 4 are too little (the way under is two via pairs, at J6 and at U8). **On the whole board the price gains
nothing: there few pairs went round an end without it** (the line price makes those ways dear already), and the
J6 pair lost is lost in the channel: seed 0 at 8 (`j6-r8s0.png`), Z7 "between pad J6-19/J6-18 and a via of Z9": Z9's
via pair stands in the channel 1.5 mm past its own pins, before Z7's; seed 1, Z11 at a via of Z13 that came up to
F.Cu again before the near row (J6-42); `c1` (no price) the same with Z9. And Z15 goes round the top end even at
8 (184 mm a line) and then changes layer all the same: its way under is shut or dearer still. The long runs
(`night19/`) were not started.

### 2026-12-16, 23:15 to 23:50: a far-row pair starts in the channel (the user: "Yes, build the fixed via-pair start in the channel")

Trial `-Dwe.pairs.channel` (`PairNets.CHANNEL`, `farRow`, `channelPort`; patch `day16-row/channel.patch`, jar
`day16-row/rr-c2.jar`): an end whose two pads stand side by side in one row of a two-row part (`RowEnds.rows`) with
the pair's other end beyond the other row starts at a port on a layer its pads are not on, in the channel beside
its pads, facing across the other row; P's port on P's side. The lead-ins come down by a via each. The port is made
after the other end and goes on that end's layer where it is free (else the layer with the fewest such ports): a
first version (In2 first, `ch-z0`) laid 14 of 16, Z13 and Z15 needing a via pair between In2 and U8's port on B.Cu
("the via it needs does not fit").

| Run | J6 laid | Laid of 29 | Round an end | Vias, in the channel | Copper a side | Time |
|---|---|---|---|---|---|---|
| J6 pairs alone (`ch2-z0`) | 16 | | 0 | 52, 15 | 262 mm | 176 s (`z0` 294) |
| stage 1 whole seed 0 (`ch-s0`) | **16** (was 15) | 23 (22) | 0 | 55, 14 | 275 (226) | 605 s |
| seed 1 (`ch-s1`) | **16** (15) | 22 (22) | 0 | 55, 13 | 271 (242) | 679 s |
| seed 2 (`ch-s2`) | 16 (16) | 22 (23) | 0 | 58, 12 | 290 (260) | 625 s |

Every J6 pair laid on every seed; the pair not laid on seeds 1 and 2 is Bank C's Vin ("P and N would cross at an
end"), not at J6. The copper is longer: several far-row pairs run on B.Cu, U8's ports' layer, in wide loops
(picture `day16-adc/tool/j6-ch2.png`), and a lead-in may come down outside the far row where the channel beside its
pads is taken. Whole boards started on chatelet (`night19/`, pid 376231, after night18): Glasgow seeds 0 to 2
(`glasgow-ch-sN`, against night17 15, 22, 13) and the mainboard seeds 0 to 4 (`mb-ch-sN`, against `day16-ck` 11, 16,
15, 13, 16; J1603 and J1604, 2 x 50, have pairs in two rows).

The same evening, between: README's documentation links to the website (59f7c8a, pushed); the pair-name fix
committed (5ef3f26); release 0.1.0 (9fab54a, tag v0.1.0, a pre-release on GitHub with `rr-0.1.0-all.jar` and
`rubberrouter-kicad-0.1.0.zip`, built from a clean checkout of the tag, 366 tests passing).

### 2026-12-17, 00:15 to 00:25: the machine till 08:30 (the user: "Focus on finishing pairs as best as we can, after that we can work on what pairs broke"); the row-end price out; ports for far-apart pads: no

The row-end price taken out (`tried.md`); its two-row detection stays as `plan.PadRows` for the channel start.

The pairs still not laid: Glasgow Bank C's Vin (parked 2026-12-13), ADC A1 and A4 (an end's pads 9.9 mm apart: left
out), A1raw to A4raw (three pads a net, loose); ulx3s FPDI_D1 (deep balls, no place to start), FPDI_CLK (a ball in
the way out; its P stays open loose), USB_FPGA_PULL_D (pads 14.95 mm apart); CPArti's two (the name fix: night18).
The designers' A1 (`day16-adc/tool/adc-designers.png`, their copper drawn from the revD1 board): N alone 10 mm on B.Cu
from C52 to P by R30, the two a pair on In2 from there to U7; A4 they do not couple most of its way.

Trial `-Dwe.pairs.portApart=16` (an end's pads up to 16 mm apart may start at a port; `PORT_APART` 8): Glasgow's ADC
nets (`day16-adc/out/pa16`): A4 laid "from a port at both ends", coupled 52 %, **skew 34.4 mm**; A1 not laid, its U7
end walled in ("no trace can leave an end"); ulx3s stage 1 (`day17/out/u-pa16`): 8 of 13 as without (`u-ctl`, 27 s),
FPDI_D2 lost for USB_FPGA_PULL_D's long leads. Taken out: a pair whose end's pads are that far apart is better
routed loose with room kept for it (`pairs.leftLoose`).

### 2026-12-17, 00:20 to 00:50: Bank C's Vin, the designers' way (trials `pairs.outward`, `pairs.portLeads`)

Bank C's Vin is the one pair Glasgow's stage 1 does not lay on seeds 1 and 2 (with `pairs.channel`; "P and N would
cross at an end"). U58 (bottom, two rows of five at 0.5 mm, 2.85 mm between them): pins 9 (N) and 10 (P) at the
east end of the top row; the other end 14 mm west, the resistors R173-2 / R175-2 side by side, the capacitor C185
between them and U58 standing across (C185-1 P north, C185-2 N south). The designers (revD1 drawn,
`day16-adc/tool/vinc-designers.png`, `vinc-d2.png`): out of U58 north (outward), west along the top, the pair coupled
to C185, P on over C185-1 to R173-2, N from C185-2 under R173-2 to R175-2.

Why ours does not: (1) the two ways of the pair tie (both ends' normals north-south, the other end due west: 14.72
against 14.69 mm), the first is U58 facing south into its own part, and that way out is free (the rows 2.85 mm
apart), so it is taken; the pair leaves between the rows, goes round below and, in the full stage, round the end of
the row past pin 10, arriving crossed. (2) The outward way finds no port: a port must stand a pair's width ahead of
the other end's start along that end's facing (2026-12-04: a port past the other end's start was "too short"), which
leaves only the strip by the board's edge; and `tooShort` says the same of ends under 3 FAN_REACH apart.

`-Dwe.pairs.outward` (a trial): where the ways tie (|d1 - d2| < r/4) and one faces into its own part (the point
0.3 mm past the pads' front inside the hull of the part's pads; single ends only), that way only in the last mode;
a third mode after the two (as the second: no fan-ins) where a port may stand behind the other end's start if 6 pair
widths from it or more, no farther from it than the end's pads, within the `startTurn` cosine (-0.5) of its facing;
`tooShort` the same there. `-Dwe.pairs.portLeads` (a trial): a port place costs the straight lengths of its leads to
the end's pads (a lead of P crossing one of N 4 mm more) instead of its distance from the pads; only ends of more
pads. Vin alone (`day16-t8b/out/vin-*`, RouteSome, seed 0):

| Run | U58 faces | port | coupled | skew |
|---|---|---|---|---|
| `vin-ctl` (neither) | south (into the part) | SE of the resistors, facing SE | 74 % | 0.91 mm |
| `vin-o4` (outward) | north | north of the resistors, N's port away from N's pads: the leads loop | 68 % | 4.74 mm |
| `vin-ol4` (both) | north | east of C185, facing east | **78 %** | 1.30 mm |

(`day16-adc/tool/vin-both.png`: above `vin-ctl`, below `vin-ol`.) The first forms on ulx3s's stage 1 (8 of 13,
`day17/out/u-ctl`, 27 s): with the far port in every mode, FPDI_CLK (ends 2 mm apart, both facing east) was laid
P 22.6 mm against N 16.2 and pushed USB_FPGA_D from 39 to 51 mm; with the far port in a third mode but with
fan-ins, it was laid again (cosine -0.49) and FPDI_D0 lost (137 s). Now (`rr-o4`): ulx3s with `outward` is the
control byte for byte; `portLeads` alone moves USB_FPGA_D's ports: 41.9 mm against 39.3 (`u-l`), coupled 79 %.
The whole stage 1 (Glasgow, 3 seeds, with `channel`) and the mainboard's stage 1 follow on chatelet.

Glasgow's stage 1 whole with `channel`, `outward` and `portLeads` (`rr-o4`, chatelet, 6 GB; `day17/out/o-s*`), against
`channel` alone (`day16-t8b/out/ch-s*`: 23, 22, 22): seed 0 **21** (Z3 "1 of its pads not reached", Bank A's Vin "P
and N would cross at an end"), seed 1 22 (Z3); Bank C's Vin laid on both, 78 %, skew 1.30 mm, as alone (Bank A's on
seed 1 the same, its bank a copy). Z3's nets have two pads each (`portLeads` does nothing there): the tie rule had
held back the way its channel start needs, counting ends that start at ports (U8's balls, J6's far row). Now
(`rr-o6`) it counts only an end that leaves its pads straight (not deep balls, pads within `NEAR`, not a far row with
`channel`). Seeds 0 to 2 again (`p-s*`, with `-Dwe.pairs.debug` for Bank A's Vin), then the mainboard's stage 1 with
and without, then the bench byte for byte with both off (`day17/bench.sh`), all on chatelet. Seed 2 of `o-s*` was
stopped as no longer useful.

### 2026-12-17, 01:00 to 01:20: CPArti's USB pair (night18 `cparti-on`, the name fix)

The name fix works: CPArti's two pairs are `/USB/USB_D+/-` and `/USB/USB_D_P/_N`. The first is short (loose, a
warning); the second, U23-4/6 to U2-7/6 (10.5 mm), is not laid ("no room in 1 gap on its way, ... on F.Cu between the
plane via of C4-1 and pad C2-2"; "at C2: ... In the way: the router's own: the plane via of C4-1"), and the run stops
after its pairs (hence `cparti-on`'s 727 open in KiCad). The designers (`day16-adc/tool/cp-d.png`): east from U23,
then straight north to U2's pins 6 and 7 between C4 and C2, their ground vias in a column at x 164.0 beside it.
Ours (scratch print, `day17/rr-v.jar`, not in the tree): C4-1's plane via at (163.80, -91.58), r 0.225; C2-2 x
165.84 to 166.40, y -90.96 to -90.34: 1.91 mm between them, the wide trace 0.774 mm. A longer keep-out along the way
out of an end (`-Dwe.pairs.exitReach=3`, `6` pair widths, a scratch knob in `Fanout.pairExits`, taken out): no change, the via is
beside that way, not in it. Why the map counts that gap too narrow is not found (its room and need are not printed);
parked for now.

### 2026-12-17, 01:20: night18 done (chatelet, `day16-adc/rr-ll.jar`, `-Dwe.pairs.leftLoose=true`)

| Board | seed 0 | seed 1 | seed 2 | mean | without (night17 / `day16-pairs`) |
|---|---|---|---|---|---|
| Glasgow whole (`stop=false`, heat 8, 20 GB; 1:50, 2:37, 1:50) | 13 | 20 | 23 | 18.7 | 15, 22, 13 (16.7) |
| ulx3s (KiCad source, 34 to 45 min) | 7 | 5 | 7 | 6.3 | 6, 7, 6 (6.3) |
| CPArti (the name fix) | stopped after its pairs: USB_D_P/_N not laid (above) | | | | |

ulx3s's KiCad errors are the board's (as night17). Glasgow's open nets, seed 2: without, `/ADC/A1_N`, `A1_P`, `A4_P`,
`/D4`, `/FLAGB`, `/FPGA_DONE`, 5 `/IO`, GND; with, no ADC net but 13 `/IO` and `/A0`, `/COPI`, `/DRDY`, `/WR`, ...;
seed 0: A1 open with it too. `leftLoose` closes the ADC's A1 and A4 on one seed of three; the opens in the I/O banks
(the nets walled in by the locked pairs: "what pairs broke") swing by 8 between seeds and decide the count. No gain
on the whole boards: stays a candidate, off.

Glasgow's stage 1 with the three (`rr-o6`, `day17/out/p-s*`): seeds 0 and 1 **23 of 29**, every pair that can be laid
(`channel` alone 23, 22), "the run ends there (-Dwe.pairs.only)", no longer "stopped": the default run would go
on. Z3 laid again (tuned); the four banks' Vin laid on both seeds, A and C 78 %, skew 1.30 mm (before 75 %, 0.87 to
3.30, C lost on seed 1); Bank D's ends as before, its N lead on seed 0 by In2 (skew 10.0 mm), a lead's routing. J6:
none round an end, 13 and 15 vias in the channel, 294 and 269 mm a side (`ch-s*` 275, 271).

pere (01:30): `day17/night.sh` stopped before its seed 2 (seeds 0 and 1 of `channel` + `leftLoose` run on);
`day17/night2.sh` runs Glasgow whole with `channel` + `outward` + `portLeads` (`stop=false`, heat 8, 18 GB, `rr-o6`),
seeds 0 to 2, each when a run before it ends, against night19's `channel` seeds.

01:45: seed 2 (`p-s2`, 874 s): **23 of 29** as well (`ch-s2` 22, "stopped"); the banks' Vin as on seeds 0 and 1 (A,
C 78 %, 1.30 mm; B, D 75 %, 1.8 mm); J6 13 vias in the channel, 273 mm a side (`ch-s2` 290). The mainboard's stage 1
(`day17/out/mb-ctl`, `mb-ol`, seed 0, 154 and 141 s): 9 of 9, **byte for byte the same** with `outward` and
`portLeads`. The bench with both off (`day17/bench.sh`, `night19/rr.jar` against `rr-o6`): under way.

### 2026-12-17, 01:45 to 02:05: CPArti's USB pair, the gap by our plane via (trial `pairs.moveVias`)

The gap (scratch print of the tight gate, `day17/rr-t.jar`, not in the tree): F.Cu, from (164.28, -91.68) by
C4-1's plane via to (165.73, -91.07) by C2-2, room 4.18 base traces, the pair needs 4.29: 2.5 % short, the via
0.05 mm too far east. `-Dwe.pairs.moveVias` (a trial, `PairsFirst.viasMovedWhereNeeded`): after stage 1 (and the
neck and the turn), a pair FAILED whose open connection has a tight gate with a plane via at one side gets a disc
at that gate's middle (the pair's width and its nets' clearance, 1.05 mm here; first the width alone, 0.77, and the
via stood just outside it: no change) as copper of the pair's net, which the next round's plane vias keep clear of
(`Board.planeViaKeep`, `Fanout.pairExits`); stage 1 again, at most 3 rounds. CPArti's stage 1 (`day17/out/cp-m`,
pere, 3 GB, 2 workers, 165 s): **USB_D_P/_N laid** in one round more (60 s): 15.4 mm a side on F.Cu, tuned,
coupled 86 %, together 97 %, as the designers' way (`day16-adc/tool/cp-both.png`: ours left); "the run ends
there", not "stopped". On Glasgow (with the three), the mainboard and ulx3s no pair fails so: nothing changes there.
CPArti whole with the four (`day17/cp.sh`, chatelet, after the bench).

02:00: a test of the pieces (`plan.PairOutwardTest`: the two rows of a part, an end facing into its part, the leads'
cost); it found `PadRows.rows` missing a short part whose rows lie far apart (two rows of five at 0.5 mm, 4.3 mm
apart: the main axis of the centres runs across the rows): now the axis square to it is tried as well. The two-row
parts with pairs on Glasgow, the mainboard, ulx3s and CPArti are the same with it (scratch `day16-row/tool2/TwoRows2`
against `tool/TwoRows`): J6, J7 to J10, J1603, J1604, US1, US2. The final jar `day17/rr-f1.jar` (all four trials,
off by default): the bench byte for byte against `bench/old` after CPArti (`day17/bench2.sh`, chatelet).

02:20: J6 as laid with the three (`p-s0`) against the designers' (`day17/j6-ours-designers.png`, the pairs alone,
ours left): every pair laid, none round an end, but ours cross each other on three layers with wide loops into U8's
field (B.Cu and In3), where the designers run them as bundles in order: 56 vias (13 in the channel) against 32 (10),
294 mm a side against 236. What would make them a bundle (the pairs of one connector laid in their order, as one
group) is larger work: nothing in stage 1 sees the group (2026-12-13). Not started.

02:30: pere `day17/night.sh` (`rr-cl.jar`, `channel` + `leftLoose`, `stop=false`, heat 8, 18 GB, 2:01 and 2:03,
20.4 GB): Glasgow whole **13** (seed 0) and **15** (seed 1) open in KiCad, against 15, 22 with neither (night17)
and 13, 20 with `leftLoose` alone (night18); `channel` alone: night19. Its seed 2 not run (stopped for
`night2.sh`, which started its seeds 0 and 1 at 02:21 and 02:24).

03:50: **the bench** (chatelet): `night19/rr.jar` against `rr-o6.jar` (01:45 to 02:25) and against the final
`rr-f1.jar` (all four trials and the `PadRows` axis fix, 03:32 to 03:49), switches off: all nine boards the same
byte for byte both times. **CPArti whole with the four** (`day17/cparti-m`, chatelet, `rr-m.jar`, 12 GB, 8 workers,
seed 0, 1:06, 10.8 GB): USB_D_P/_N laid and kept (15.4 mm a side, tuned, 86 %); the other USB pair too short to
couple (two loose nets, as before); 441 of 514 routed, 478 a variant, KiCad **63 open** in 56 nets (skew 68,
hole clearance 4, as before), against `night16/cparti-on` (pairs on, neither laid, 443 of 513, 540 a variant,
KiCad 61). One run each: the comparison seeds on pere (`day17/cp2.sh`: without moveVias, stop off, seeds 0 to 2;
with, seeds 1 and 2; after `night2.sh`'s Glasgow runs, done about 07:45).

04:05: Glasgow's opens with the pairs laid (`day17/glasgow-cl-s0`, 13 in KiCad), for the work after the pairs: 12
connections "walled in", all with the same nearest gap (B.Cu, between C152-1, at (157.5, -125.2) south of U8, and
a via of Bank B's V_IO), the wall of vias of Bank B and D V_IO, VBUS, ~ALERT, +1V8 and EN and their traces: U8's
pins J1, K1, K2, K3, N7, P7, N9, P9 and N2 (GND to T1), and /ADC/A1_P from U7-2 at (201.7, -111.5), 40 mm away:
that one, with the same nearest gap, looks like the diagnosis naming one region for all (to check); then R173
(its via does not fit) and CLK1 at U8-M16 (no room by a via of DQ14). Seed 1 (15): 6 walled in at C144 (vias of
LS_3V3, SCL, +3V3, Bank D V_CLAMP), 5 at U8. Not yet compared with a run without pairs.

05:20: **night19 done** (chatelet, `night19/rr.jar`, `channel` alone): Glasgow whole (stop off, heat 8, 20 GB) KiCad
**12, 20, 19** open (seeds 0 to 2; 2:28, 1:58, 1:35); against neither 15, 22, 13 (night17), `leftLoose` alone 13,
20, 23 (night18), `channel` + `leftLoose` 13, 15 (pere, seeds 0 and 1). **The mainboard with `channel` (seeds 0 to
4, stop on): every seed stopped after its pairs, 6 of 9 laid**: ETH_TRD1 left out (J1603-4 and -6 in its far row,
no channel start found; without `channel` laid, 77.9 mm, one via pair, 97 %), ETH_TRD2 (no room between the plane
vias of J1603-7 and -13) and PCIE_FPGA_TX (1 pad not reached). The 01:44 check (`mb-ol`, 9 of 9) had `outward` and
`portLeads` without `channel`: the loss was not seen. Stage 1 again with `rr-f1.jar` (chatelet, seed 0): without
`channel` (the other three) byte for byte as the control, 9 of 9 (129 s); `channel` alone 6 of 9 (670 s); all four
**8 of 9** (871 s; `moveVias` moves J1603's plane vias and ETH_TRD2 is laid, PCIE_FPGA_TX laid as the control's;
ETH_TRD1 still left out).
The fix (`rr-f2.jar`): with `channel`, where the channel start finds no ends at all in the last pass (where the
pair would be left out), the ends are chosen once more as without it. In the first pass nothing changes (a pair
then waits for the pass with ports, as before): on Glasgow no J6 pair was left out for its far row, so Glasgow
should stay byte for byte (`p-s0`). Checks: `day17/f2.sh` (chatelet).

05:40, pere: **Glasgow whole with `channel` + `outward` + `portLeads`** (`day17/night2.sh`, `rr-o6.jar`, stop off,
heat 8, 18 GB): KiCad **19** (seed 0, 1:47) and **17** (seed 1, 2:03); seed 2 runs. Glasgow whole so far, KiCad open:

| switches | seed 0 | seed 1 | seed 2 |
|---|---|---|---|
| none (night17) | 15 | 22 | 13 |
| `leftLoose` (night18) | 13 | 20 | 23 |
| `channel` (night19) | 12 | 20 | 19 |
| `channel` + `leftLoose` (day17 night.sh) | 13 | 15 | - |
| `channel` + `outward` + `portLeads` (night2.sh) | 19 | 17 | 12 |

No switch moves the whole board's count beyond the seeds' spread (12 to 23): the opens are stage 2's at U8 and
C152/C144. What the switches give is in stage 1: all 23 pairs that can be laid, Bank C's Vin the designers' way.
**CPArti** (`day17/cp2.sh`, `rr-f1.jar`, the three, 12 GB): without `moveVias` (stop off, the USB pair left to
stage 2) seed 0 **61** open, byte for byte as `night16/cparti-on` in its figures (443 of 513, 540 a variant):
the three change nothing else on CPArti; with `moveVias` seed 0 63 (chatelet), seed 1 **60** (442 of 511, 531).

05:55: the fallback's checks (`day17/f2.sh`, chatelet, `rr-f2.jar`, stage 1, seed 0): **Glasgow** with the three
**byte for byte `p-s0`** (23 of 29, 1008 s); **the mainboard with all four 9 of 9** (1065 s), with `channel` alone
7 of 9 (ETH_TRD1 laid now; ETH_TRD2 and PCIE_FPGA_TX still not: they need `moveVias`). The mainboard's pairs
with all four against the control (`mb-ctl`): 513 mm a side in all against 530, 48 lines of other nets across a
laid pair against 57; ETH_TRD0 from ports at both ends (75.3 mm, 85 % against 80.4, 97 %), ETH_TRD1 70.1 against
77.9, MPU_PCIE_CLK 40.7 with 2 via pairs against 59.6 with none, MPU_PCIE_RX 64.4 with none against 44.3 with 2,
the rest as the control. Pair tests pass. **The mainboard whole with all four**, seeds 0 to 4 (`day17/mb4.sh`,
chatelet, heat 8, 16 GB, three at a time; against `night16/mb-on-s*`, KiCad 11, 16, 15, 13, 16, mean 14.2).

06:00: Glasgow seed 2 with `channel` + `outward` + `portLeads` (pere, 1:49): KiCad **12** (1317 of 1330, 151 a variant;
the table above). Means over three seeds: none 16.7, `leftLoose` 18.7, `channel` 17.0, the three 16.0: no whole-board
gain or loss beyond the seeds' spread.

06:55: **CPArti, three seeds** (pere `day17/cp2.sh`, `rr-f1.jar`, the three; seed 0 with `moveVias` chatelet `rr-m.jar`):

| | seed 0 | seed 1 | seed 2 | mean |
|---|---|---|---|---|
| without `moveVias` (stop off; USB pair left to stage 2) | 61 (540) | 60 (544) | 63 (557) | 61.3 |
| with `moveVias` (USB pair laid, tuned, every seed) | 63 (478, 7 variants listed) | 60 (531) | 59 (531) | 60.7 |

KiCad open (a variant's sum in brackets): the pair laid and no loss. **ulx3s's stage 1 with all four** (`rr-f2.jar`,
pere): byte for byte as with `portLeads` alone (US1 and US2 are two-row parts, but no pair's end stands in a far
row facing away); against the control only USB_FPGA_D: 41.9 / 42.4 mm, 79 % against 39.3 / 40.4, 76 % (skew 0.5
against 1.1). ulx3s whole, seeds 0 to 2 (`day17/u4.sh`, pere, 8 GB, 4 workers; against KiCad 6, 7, 6).

07:25: **ulx3s whole with all four** (pere `day17/u4.sh`, `rr-f2.jar`, 8 GB, 4 workers): KiCad **4, 3, 8** open
(seeds 0 to 2; 495 of 499, 489 of 492, 482 of 488; 56, 57, 54 a variant; 19, 18, 26 min), the board's own errors
as before (clearance 8, edge 46, courtyards 63, shorting 4, mask 199); against the pairs-on baseline (older jar:
`day16-pairs/ulx3s-on`, `night17/ulx3s-s1`, `-s2`) 6, 7, 6 (70, 67, 70 a variant). The control with `rr-f2.jar`
and no switch (`day17/u0.sh`, pere) runs, to tell the switches from the jar.

07:55: ulx3s's control (`day17/u0.sh`, `rr-f2.jar`, no switch): KiCad 6, 7, 6, 70, 67, 70 a variant, the figures of
the baseline exactly (the jar changes nothing with the switches off). **With all four 4, 3, 8 (mean 5.0, 56 a
variant) against 6, 7, 6 (6.3, 69)**: on ulx3s the four are `portLeads` alone (stage 1 byte for byte), whose only
change is USB_FPGA_D's ports (41.9 mm against 39.3).

### 2026-12-17, 08:25 to 08:40: what the pairs break on Glasgow: the balls of U8 they shut in (trials `keptNoBone`, `pairs.leaveWays`)

**The same balls stay open on every run.** Over eight whole runs with pairs (night17 `glasgow-on`, `-s1`, `-s2`; day17
`glasgow-cl-s0`, `-s1`, `glasgow-ow-s0` to `-s2`) U8's K1, K3 and P7 are open in all eight, K2 in seven; of the five
(`cl`, `ow`) T1 in four, J3 in four, J1 and N7 in three; /ADC/A1 at U7 in all eight. Without pairs (night16
`glasgow-on`, `chatelet/glasgow-s1-on`) none of these is open but J1 once. N9 and P9 are open in every run, pairs or
not (resistors' pads on B.Cu fill their gaps). The count's spread (12 to 23) had hidden it.

**The diagnosis was wrong** (04:05's question): the "nearest gap at C152" is none of these balls'. `Diagnosis.walls` took
the narrow gaps round what *either* end reaches; the far end reaches most of B.Cu, so every open connection got the
same slivers all over the board, up to 40 mm away. Where copper closes round a ball the map has no gap at all, only
outlines, so the near end gave nothing. Now the end that reaches the least is told, with what it reaches (mm2, layer)
and what stands round it, kept copper by its net (`Diagnosis.shut`).

**What shuts them in** (scratch `day17/u8/`, `WaysOut`: the ways out and dog-bones laid on the board with a run's pairs
kept, 3 s a run). Two guesses were wrong: (1) the missing ways out (73 or 74 of 88) are not these balls': 12 of the 14
are the pairs' own, which need none; only K1 and K2 lose theirs (Z14). (2) Balls whose pair is laid already got a
second dog-bone via (17 of U8's) and a second way out (3 to 5) in stage 2; leaving them out gives none of the open
balls a place by itself (it frees room on every layer, not measured whole yet). The cause: the deep ones (K3, P7,
N7, J3, on ow-s0 and -s1 also G4, H3, J5) leave by a dog-bone's via, and in all four gaps round them stands a pair's
via, or a pair's trace on In2, In3 or B.Cu passes. A pair laid alone on the empty board does not know that a ball
beside its way needs the place.

On the mainboard (night16 `mb-on-s0`, `-s1`): 2 second dog-bones and 3 second ways out at U1, next to nothing shut in.

**Two trials, off:** `-Dwe.keptNoBone` (a ball whose net the kept copper joins already gets no way out and no dog-bone;
`Context.doneByKept`), and `-Dwe.pairs.leaveWays` (`PairsFirst.waysLeftWhereNeeded`, `plan.WaysLeft`: a ball shut in by
the laid pairs has its place on the board without them kept free, and the pairs are laid again; at most three rounds,
the best that lays no fewer pairs is kept).

08:45: **Glasgow's stage 1 with both (`day17/lw/g-s0`, `rr-lw.jar`, pere, 8 workers, 671 s, seed 0, the four other
switches on): the balls shut in from 12 to 2 in one round of 160 s** (K1, K2, G4, G5, H3, H5, J3, J5, K3, P8 freed;
P7 and T1 left), for one pair: 22 laid against 23, so the round was not kept, and the rule stopped there. Changed
(`rr-lw2.jar`): up to six rounds; a pair lost so may first have a lead turned (as `pairs.turnNeeded`), and if it had
that, the kept place nearest to where it is stuck is given back; a round counts only if every pair the first laid is
laid. Runs as `h-s0`.

09:12: **`h-s0` (`rr-lw2.jar`, 1565 s, of which the six rounds 1033 s): all 23 pairs laid and 4 balls shut in (K1, K2,
P7, T1) against 12.** The rounds: 22 laid (not Z14) and 2; the same with Z14's lead turned; K2's place given back: 23
and 7; 22 (not /USB) and 4; the same turned; H2's given back: 23 and 4. The pairs 504 mm a side against 540, 70 vias
against 68, coupled 69 % against 67 (of the length), 162 lines of other nets across a laid pair against 141. One seed.
Checks: the bench with both off byte for byte `bench/old` (nine boards, pere, `day17/bench-kb.sh`, `rr-dg.jar`: the
jar before the rounds were changed, which only `leaveWays` runs); the tests 372, all passing.

**Queued, chatelet (`day17/glw.sh`, after `mb4.sh`, two at a time, 18 GB):** Glasgow whole with the four switches and
`keptNoBone`, with `leaveWays` (`glasgow-lw-s0` to `-s2`) and without (`glasgow-kb-s0` to `-s2`), against
`glasgow-ow-s0` to `-s2` (KiCad 19, 17, 12). Read: `glw.out`, `grep "glasgow-[lk][wb]" results.txt`.
At 09:12 the mainboard's first three seeds still ran (3:17; garbage collection 2 % of it; three at a time, and
stage 1 takes 18 minutes with the four): all five later than 11:30, about 12:30.

09:30: **/ADC/A1 at U7: the same thing at a row of pins** (trial `pairs.leavePads`). In the runs with the three or four
switches A2_P leaves pin 4 of U7 (a QFN, 0.5 mm) and runs down the front of pins 3, 2 (A1) and 1 (+15V); behind them
is the chip's large pad, with room for one trace between. Without pairs each pin of the row goes straight out to a via
of its own. `WaysLeft.shutPads`: a pad on one layer of no ball grid that has a place for a via at the end of a straight
stub (16 directions, within 2 mm) on the board without the pairs and none with them. On `p-s0`, `h-s0`, `ow-s1`,
`ow-s2` it names U7's pins 1, 2, 3 and 5 to 10 others (1.5 s); on `cl-s0` and `-s1` 3 and 5, not U7's (A1 open there for
another reason); the mainboard's `mb-on-s0` one, J1604-104. Their places are kept free in the rounds of `leaveWays`.
Running: Glasgow's stage 1 with both (`day17/lw/p-s0`, `rr-lp.jar`, seed 0).

09:54: **`p-s0` (1439 s, the rounds 951 s of it): all 23 pairs laid; balls of U8 shut in 12 to 3 (N2, P7, T1), pads 9 to 6
(C101-2, D70-1 and pin 8 of U46, U70, U58, U34); U7's pins 1 to 3 have their places.** The rounds (balls and pads): 21;
22 laid (not Z14) and 9; the same, 10; 23 and 17; **23 and 9, kept**; 23 and 9; 23 and 12. 506 mm a side (`h-s0` 504,
the control 540), 68 vias; A2 89 and 95 mm (84 and 88; 99 and 96). One seed. Measured clean. The tests 373, all
passing; the bench not run again (the new code is called by `leaveWays` only).
Queued, chatelet (`day17/glp.sh`, after `glw.sh`, two at a time): `glasgow-lp-s0` to `-s2`, as the `lw` runs with
`leavePads`; about 5 hours more, done about 01:00.

**The mainboard with the four switches (`mb4`), the first three of five seeds: KiCad 11, 11, 12 open** (seeds 0, 1, 2)
against 11, 16, 15; no KiCad error; 3:20 to 3:26 h, three at a time. Seeds 3 and 4 began 09:20 and 09:16, done about 12:45.

10:05: **N9 and P9 of Glasgow's U8 (/FLAGB, /FPGA_DONE), open in every run, pairs or not: a dog-bone was only tried at
the exact middle of a gap.** R55 and R56 on B.Cu lie over the middles of all four gaps round each. A scan with the
router's own clearances (`day17/u8/.../OffCentre.java`, steps of 0.02 mm): P9 has a place 0.02 mm beside a middle, N9
0.07 mm, in 4 and 3 of their gaps, all the other dog-bones standing. Trial `-Dwe.boneOffMiddle` (off): once every ball
has had its turn at the middles, a ball of a routed net without one is tried beside them, in steps of 0.025 of the
pitch, to 0.3 of it, the nearest to a middle first. Balls of plane nets are left out: a trace joins them to their
plane. On Glasgow it gives N9, P9 and J6 one (133 to 136); on the other 13 boards no dog-bone more (the large ulx3s 22
without before and after, 13 with a place, and CPArti 15 and 4: balls of planes).
Queued, chatelet (`day17/glo.sh`, `rr-om.jar`, after `glp.sh`): `glasgow-om-off-s0`, `-s1` (pairs off, against KiCad 3 and
4), `glasgow-om-s0` to `-s2` (all the switches and this, against `glasgow-lp`); done Friday about 09:00.

10:50: **Two quick runs of Glasgow with the pairs off (`day17/om-fast`, pere, `--fast --heat 2`, seed 0, 45 minutes
each): N9 and P9 routed with `boneOffMiddle`, both open without.** KiCad 7 open without it and 6 with it, no new kind
of error (5 more in each are the +3V3 bridges, no copper of the plane within reach, in the router's list only); the
variants 7 and 8 open against 6 and 9. The others open are not the same nets in the two, so beyond N9 and P9 the total
says nothing yet (one seed, the quick mode). J6 routed in both. The switch off: every dog-bone of the 14 boards where
it was, to the last digit (`bones-lp.txt`, `bones-om.txt`); the tests 374, all passing.
11:07: the bench with the day's switches off (`rr-om.jar`, the current code, `day17/bench-om.sh`, pere): all nine boards
byte for byte `bench/old`. This covers `leaveWays`' later rounds and `leavePads` too.

11:51: **The mainboard with the four switches (`channel`, `outward`, `portLeads`, `moveVias`), five seeds: KiCad 14.2 to
12.2 open, no seed worse** (`mb4-s0` to `-s4`, chatelet, `rr-f2.jar`, heat 8, 16 GB; against `night16/mb-on-s*`):

| Seed | KiCad open, before | with the four | Open over the 8 variants, before | with the four | Wall, before | with the four |
|---|---|---|---|---|---|---|
| 0 | 11 | 11 | 183 | 152 | 2:20 | 3:24 (three at a time) |
| 1 | 16 | 11 | 178 | 140 | 2:16 | 3:20 (three at a time) |
| 2 | 15 | 12 | 178 | 145 | 2:23 | 3:26 (three at a time) |
| 3 | 13 | 13 | 133 | 159 | 2:26 | 2:27 |
| 4 | 16 | 14 | 190 | 192 | 1:31 (pere, alone) | 2:33 |
| Mean | **14.2** | **12.2** | 172.4 | 157.6 | | |

All 9 pairs laid in each, the same on every seed: 513 mm a side against 530, 20 vias against 18, the largest skew 0.00 mm
against 0.08. KiCad: one starved thermal on seed 4 (the baseline had one on seed 3), no other error. The time about the
same (seed 3, two at a time in both). The `glw.sh` runs started 11:51.

**The four the default and `leftLoose` out (the user, 2026-12-17, on the table above: "Yes, please").** `channel`,
`outward`, `portLeads`, `moveVias` on, `=false` the way back; `leftLoose`'s patch `day17/leftLoose.patch`. The tests 374,
all passing. Checks running from 11:59 (pere): the bench (`day17/bench-def.sh`), ulx3s whole, seed 0, against `u4-s0`
(`def-s0`), both with `rr-def.jar`, byte for byte.
The mainboard's pairs with the four: coupled 93.0 % of their length on each seed against 94.4 before (by pair 73, 80, 85,
94 to 98 against 73, 75, 94 to 97); shorter, the skew better, a little less of it side by side.
12:19: **The checks of the new defaults (`rr-def.jar`, pere).** ulx3s whole, seed 0, byte for byte `u4-s0` (KiCad 4 open).
The bench: eight boards byte for byte `bench/old`; the bench's ulx3s differs, the one board of the nine with pairs: 219 of
607 routed against 218, 1119 open over the variants against 1122, the same pairs laid, USB_FPGA_D longer and less even
(64.5 mm, skew 0.71, against 57.7 and 0.27: `portLeads` places its port), 205 s against 170 (beside another run).
With the four `=false` it is byte for byte the old one (`bench/off4`), so they alone change it. **The reference for a
bench check is now `day17/bench/def`.**

### 2026-12-17, 14:07 on: `pairs.leaveWays` on ulx3s: E17 freed; A17 and a fault of the drawing

**The same two balls of ulx3s's U1 are open in all three whole runs with pairs** (`day17/u4-s0` to `-s2`): A17 (FPDI_CLK+)
and E17 (GN20); in none without pairs (`night16/ulx3s-on`, `chatelet/ulx3s-s1-on`, `-s2-on`). The router's open: 4, 3, 6
with pairs, 1, 0, 1 without.

**Stage 1 (pere, `rr-def.jar`, seed 0, `day17/out/ulx-lw-s0`): E17 shut in, freed in one round of 30 s**, the same 8 pairs
laid, USB_FPGA_D 41.90 / 42.41 mm as before. With `leavePads` (`ulx-lp-s0`) U6's pin 7 as well. The whole board, seeds 0
to 2, runs (`day17/ul.sh`, pere, from 14:10, two at a time) against `u4-s0` to `-s2` (KiCad 4, 3, 8).

**A17 was never named: the balls' check left out every net of a pair**, also of a pair left out of stage 1 (FPDI_CLK),
whose nets stage 2 routes as any other; the pads' check (`leavePads`) had them already. Changed in `PairsFirst.shutIn`
(one rule for both, short pairs' nets too; not committed, no test yet, the suite not run). With it (`rr-lo.jar`,
`ulx-lo-s0`, 209 s beside the two runs): A17 and E17 named; with A17's place kept FPDI_D0 is not laid, twice; A17's place given
back, 8 laid, E17 free.

**Why A17 is shut in:** FPDI_D0 turns right 0.9 mm above it. A17's straight way out (to a pitch past the outer row)
misses the clearance to it by about 0.055 mm, so it gets none; stage 2 then lays the way out of B17 (GP23) through the
channel beside A17, and A17 is closed by its neighbours' ways out and the pair, in all three runs.
**Why FPDI_D0 is not laid with A17's place kept** (a scratch copy that prints it): it is routed, and refused for a rule at
its bend round the end of A17's stub: 0.4366 mm where 0.4535 is asked, 0.017 short, with open board beyond. By the
measures both fit. So this is the drawing's small shortfall (T9's remainder) with one wire at one corner: a small
specimen for it. Why the pull leaves the 0.017 mm is not looked at yet.

15:00: **ulx3s whole with `pairs.leaveWays` (pere, `day17/ul-lw-s0` to `-s2`, `rr-def.jar`, 4 workers, two at a time): E17 (GN20)
routed on every seed; KiCad 5, 4, 5 open (mean 4.7) against 4, 3, 8 (5.0)**; over the eight variants 58, 36, 45 (mean 46.3)
against 56, 57, 54 (55.7); 27, 22, 30 min against 19, 18, 26 (those three at a time); KiCad's errors the same kinds and
counts but `starved_thermal` (44, 48, 43 against 42, 44, 37). A17 and B11 (GP0, its pad too close to other copper) open on
all six. On seeds 0 and 2 GP1 and GP2 (U1-A10, A9 to J1) are open where they were not ("the via it needs does not fit"), on 2
FTDI_TXD, OLED_DC and FPDI_UTIL routed where they were not. So E17 is certain, the board's count within the spread.

15:00: **Glasgow whole with `leaveWays` and `keptNoBone` (chatelet, `glw.sh`), the first two seeds: KiCad 10 and 10 open against
19 and 17** (`glasgow-lw-s0`, `-s1` against `glasgow-ow-s0`, `-s1`); over the variants 134 and 109 against 189 and 185; all 23
pairs laid in both; no new kind of KiCad error; 2:58 and 2:23 against 1:47 and 2:03 (the rounds 1534 and 963 s). The balls it
freed are routed (K1, K2, K3, J3, J5, H3 and others). Left on both: FLAGA at B10, FLAGB at N9, /D4 at P7 and /ADC/A1 at U7
(the last is `leavePads`', N9 `boneOffMiddle`'s, both queued). The runs have `moveVias` and `keptNoBone` besides, which `ow` had
not: `glasgow-kb-s*` (without `leaveWays`) tell them apart; seed 2 and those are running.

15:05 to 15:25: **the 0.017 mm at A17: the drawing's repair has no answer to fixed copper** (trial `-Dwe.t9.cutCopper`, off). With
FPDI_D0's discs printed (`-Dwe.t9.discs=6`): the pair is pulled taut round the corners of A17's kept way that are in its
own triangles; the one before them, (143.554, -79.178), is in none (a "missing disc", `08-drawing.md`) and passed at
0.248 where 0.2635 is needed. The check finds it, but `Relax.realize` gave a disc only for a trace beside a trace or a via
(known since 2026-11-21, `02-plans.md`: "no repair at all" for other fixed copper); no disc, so the rounds end. The trial gives one at the
copper's nearest point: mended in one round, FPDI_D0 laid with A17's place kept.
**A second hair:** A17 was then still "shut in": the laid pair stood 0.1290 from its place, but as fixed copper it is drawn up
to 0.003 fuller at its joints, 0.1262 where 0.128 is asked. A pair pulled taut round a kept place always stands at the rule, so it
can happen to any (Glasgow's rounds name balls shut in whose places were kept). Kept places are now 0.005 larger
(`WaysLeft.SPARE`, with `leaveWays`, test). The runs of `glw.sh` and `glp.sh` are without it and without the check of the left-out
pairs' balls.
**ulx3s's stage 1 with both (`rr-cc2.jar`, `ulx-cc2-s0`): A17, E17 (and D17 on the way) free, none shut in, 8 pairs laid, clean, 86 s**;
without `cutCopper` (`ulx-cc2off-s0`) A17 left, 205 s.
2000 random boards (`tools/pictures/CountMissing`, 14 pads, 4 repair rounds): 53 violations left on 40 boards without the
trial, 37 on 31 with it (clearance 30 to 18, spacing 18 to 14, outline 5 both). The tests before the trial and the spare (374): all passing.
15:26: the bench (`day17/bench-cc.sh`, `rr-cc2.jar`, pere): `cutCopper` off, all nine byte for byte `bench/def`; on, seven of nine the same, km11g-big
396 of 396 (268 vias against 283; over its four variants 7 open against 5), km11g-small complete (218 vias against 207).

16:08 to 16:55: **ulx3s whole with `leaveWays` and `cutCopper` (pere, `day17/ul-cc-s0` to `-s2`, `rr-cc2.jar`): KiCad 7, 7, 2 open
(mean 5.3) against 5, 4, 5 with `leaveWays` alone (4.7) and 4, 3, 8 with neither (5.0)**; over the eight variants 43, 56, 46
against 58, 36, 45 and 56, 57, 54; 23, 23, 27 min. Within the spread. Stage 1 says none shut in, yet **A17 is open on all three**
(with B11), reported as "cannot be reached".
Glasgow, `keptNoBone` without `leaveWays`, the first seed (`glasgow-kb-s0`): KiCad 19 open, 190 over the variants, against 10 and
134 with both and 19 and 189 with neither: the gain is `leaveWays`' (one seed).

17:05: **why A17 is still open: its way out is laid, and its end is shut in.** Stage 2 lays 104 of U1's 105 ways out (103 without the
place kept); A17's stands 0.134 from FPDI_D0 (0.128 asked). But the pair passes slantwise just in front of the ends, and B17's way
out (GP23) ends beside A17's: 0.342 mm between that end and the pair, where a trace with its clearances needs 0.383, 0.041
short; the next ends have 0.550 and 0.758. The room A17's end is left with is a pocket of 0.35 mm2. `WaysLeft.shut` asks
only whether a ball has a way out, not whether a trace gets on from its end. Glasgow's balls left open (N9, P7, P9, N7) are
another case: they have no way out at all.
Changed (under `leaveWays`, no switch of its own; `WaysLeft.onward`, test): the place kept for a way out reaches a trace and
its clearance past its end, which leaves a trace room between what passes in front and the next ball's end.
17:10: **ulx3s's stage 1 with the longer place (`rr-on.jar`, seed 0, `ulx-on-s0`, with `cutCopper`): the same 8 pairs laid, none shut in after the
same two rounds, and A17's end is open**: with B17's and A16's ways out beside it a trace reaches 63 mm2 from it (the window looked at) where it was 0.35.
FPDI_D0 stands 0.281 from A17's way out (0.134 before) and is 6.474 mm long against 6.397, skew 0, coupled 63 % as before; the other two
pairs looked at (FPDI_D2, USB_FPGA_D) are the same. 137 s beside the bench and a build. Whether stage 2 then routes A17 needs the whole board.
17:23: **the perturbed bench with `cutCopper` on (`build/perturb/P-cc`, `rr-cc2.jar`) against the stored `P-rs`: no board better or worse.** Eight
boards (ulx3s left out: its baseline is from before the pairs), nine perturbations each: every run complete on both sides, no violation. By
the median: six boards no difference in vias or copper; km11g-big 2 vias more (-15 to 19), copper -0.6 %; km11g-small 6
vias more of 213 (-2 to 11), copper -1.6 % (-4.7 to 8.4). These boards all complete, so they can show harm and no gain.
17:28: the whole test suite on the final code: 377 tests, 0 failed.
17:28 to 18:10: **ulx3s whole with the longer place (pere, `day17/ul-on-s0` to `-s2`, `rr-on2.jar`, `leaveWays` and `cutCopper`): A17 (FPDI_CLK+) routed on
every seed, and GP23 at the ball beside it, B17, open on every seed, where it was routed in all nine earlier runs with pairs.** KiCad 5, 5, 5 open
against 7, 7, 2 (`ul-cc`), 5, 4, 5 (`ul-lw`) and 4, 3, 8 (neither); over the variants 55, 49, 59; 23, 19, 33 min.
**Why: the ways out along that side all turn right, in one bundle between the ends and the pair.** Room in front of each end, and the
traces that come by from the left (A17's, B17's, A16's, ...): at B17 0.531 for one (0.383 needed), at A16 0.697 for two (0.638), at
B18 0.862 for three (0.893): 0.031 short, so one of A17, B17 and A16 stays in (GP23, "no room in 12 gaps, the first between the way out of
U1-B18 and fixed copper of FPDI_D0-"). The pair moves off by 0.17 a ball, a trace with its clearance takes 0.255. A place kept for one ball at a
time cannot say this; it takes a count of the traces that must pass in front of a row of ends. On ulx3s it is one connection.
17:27, 17:54: **Glasgow's third seed with `leaveWays` (`glasgow-lw-s2`): KiCad 11 open against 12 (`ow`)**, 142 over the variants against 151: 10, 10, 11
(mean 10.3) against 19, 17, 12 (16.0). `keptNoBone` alone, seeds 0 and 2: 19 and 14, 190 and 147 over the variants. Seed 1 of it is running.
18:14 to 18:23: **the mainboard's pairs shut in no ball: `leaveWays` changes nothing there.** Stage 1 alone with `leaveWays` (pere, `day17/mbst1.sh`,
`rr-on2.jar`, seed 0, the settings of chatelet's `mb4-s0`): 9 of 9 laid, none shut in, so no round; 553 s, 9.4 GB in all (heap 8). The 18 nets' copper is
segment for segment that of `mb4-s0`. The pairs' report is the same in `mb4-s0` to `-s4`, so it holds for the five seeds, and no whole
mainboard run is needed for `leaveWays`.


### 2026-12-18, 11:40: Glasgow's queue on chatelet read (`glw.sh`, `glp.sh`, `glo.sh`, ended 06:06)

All fourteen runs ended with status 0; each has KiCad's hole_clearance 1 and 83 to 103 starved thermals, as every Glasgow run. `chatelet:day17/results.txt`,
the runs `chatelet:day17/glasgow-*`. Each set adds its switch to the one above; 23 pairs laid and 3 left out in every run with pairs.

| set | switches | KiCad open, seeds 0, 1, 2 | mean | open over the variants | open at U8 (the router's count) |
|---|---|---|---|---|---|
| `kb` | the four pair switches, `keptNoBone`, `pairs.stop=false` | 19, 17, 14 | 16.7 | 190, 182, 147 | 14, 15, 11 |
| `lw` | + `pairs.leaveWays` | 10, 10, 11 | 10.3 | 134, 109, 142 | 2, 5, 5 |
| `lp` | + `pairs.leavePads` | 10, 17, 12 | 13.0 | 111, 201, 147 | 4, 15, 11 |
| `om` | + `boneOffMiddle` | 6, 10, 11 | 9.0 | 89, 113, 126 | 2, 2, 8 |
| `om-off` | `boneOffMiddle`, pairs off | 1, 0 (seeds 0, 1) | 0.5 | 41, 26 | 0, 0 |

Earlier, for the same seeds: the three pair switches (`ow`) 19, 17, 12; none of them 15, 22, 13; pairs off 3, 4.

- **`keptNoBone` alone gains nothing** (16.7 against `ow`'s 16.0).
- **`leaveWays` is the gain**: every seed better, U8's open from 11 to 15 down to 2 to 5.
- **`leavePads` on top of it shows none**: seed 0 the same, seeds 1 and 2 worse (17 and 12 against 10 and 11), with U8 back at 15 and 11 open. Three seeds
  do not say it harms, but nothing says it helps; /ADC/A1 at U7 stays open in every run with it (2 open at U7 in all three).
- **`boneOffMiddle`**: with pairs off Glasgow is **complete in KiCad for the first time** (seed 1: 1326 of 1326, 0 open; seed 0: 1 open, at U2; against 3
  and 4). With pairs, on top of `lp`: 6, 10, 11 against 10, 17, 12, every seed better or the same. Not run: `boneOffMiddle` with `leaveWays` and without
  `leavePads`, which by the above would be the set to propose.
- What stays open with pairs: the five plane pads of +3V3 that no copper of the plane reaches (in every run, pairs or not; KiCad does not count them),
  2 to 8 at U8 (a ball with no way out in four of the six `lw` and `om` runs: P7, K1, N7), 1 to 2 at U7, and one each at scattered parts (U2, R142, U44).
- The pairs themselves are as before: coupled 55 to 63 % of the length.

**Queued 11:38** (the user: "Sure"): `chatelet:day17/glr.sh` (pid `glr.pid`, end `glr.end`), Glasgow whole with `leaveWays`, `boneOffMiddle` and `keptNoBone`,
without `leavePads`, seeds 0 to 2 as `glasgow-or-s0..s2`, behind `day18/mbo.sh` (by its pid, about 21:30); two at a time, about 5 hours. **With today's jar**
(`rr-o1.jar`): last night's sets ran jars of 2026-12-17 08:45 (`lw`, `kb`, `lp`) and 10:03 (`om`), before the evening's change to `leaveWays` (kept ways
reach past their ends, left-out pairs' balls count, 764c9cf) and before `tidy`; a default is decided on today's code, so these three runs are the evidence
for it, at the price of not differing from `om` by `leavePads` alone. (First queued as `glq.sh` with `rr-om.jar`; stopped while it waited.)

### 2026-12-18, 17:35: Glasgow with set B on today's jar (`chatelet:day17/glr.sh`, 12:04 to 17:14), and set B's pairs on the mainboard

`glasgow-or-s0..s2`: jar `day18/rr-o1.jar` (today's code, tidy the default), the pair defaults, `pairs.leaveWays`, `boneOffMiddle`, `keptNoBone`,
`pairs.stop=false`, no `leavePads`; heat 8, 22.6 GB, 2:30 to 2:50 a run.

| seed | routed | open over the variants | KiCad open | starved thermals |
|---|---|---|---|---|
| 0 | 1321 / 1333 | 139 | 12 in 12 nets | 101 |
| 1 | 1321 / 1329 | 111 | 8 in 8 nets | 85 |
| 2 | 1325 / 1336 | 123 | 9 in 8 nets | 99 |

Mean 9.7 open: as yesterday's jars gave with `leaveWays` (10.3) and with `leavePads` and `boneOffMiddle` on top (9.0), and against 16.7 without
`leaveWays` (`kb`; the pairs' default alone, `night17/glasgow-on*`: 15, 22, 13). So set B holds its gain on today's code without `leavePads`. One
hole clearance each, as before. Running: `gls.sh` (`glasgow-os-s0..s2`, the same without `keptNoBone`), two at once from 17:15, the third after.

**Set B's pairs on the mainboard** (`chatelet:day18/st1b.sh`, the pairs alone, jar o1, 17:16 to 17:31): 9 of 9, the stages as the baseline's (necked
PCIE_FPGA_TX, ETH_TRD2, ETH_TRD1; plane vias moved: ETH_TRD2 laid). So tonight's `mbb` runs on pere do not stop at the pairs (the worry after
`planes.offPads`: `notes/16-drawing.md`, 17:15).

### 2026-12-18, 22:45: Glasgow with set B without `keptNoBone` (`chatelet:day17/gls.sh`, 17:15 to 22:35); the mainboard without it started

`glasgow-os-s0..s2`: `leaveWays` + `boneOffMiddle`, jar `day18/rr-o1.jar`, the same three seeds as `glasgow-or-s*` above.

| seed | routed | open over the variants | KiCad open | starved thermals |
|---|---|---|---|---|
| 0 | 1322 / 1331 | 107 | 9 in 9 nets | 82 |
| 1 | 1327 / 1332 | 98 | 5 in 5 nets | 100 |
| 2 | 1324 / 1332 | 98 | 7 in 7 nets | 97 |

Mean 7.0 open against 9.7 with `keptNoBone`; every seed lower (9, 5, 7 against 12, 8, 9), and the variants' sums too (107, 98, 98 against 139,
111, 123). One hole clearance each, as before. Three seeds, so the difference is not settled, but nothing on Glasgow speaks for `keptNoBone`: by
itself no gain (19, 17, 14 against 19, 17, 12), and on set B it costs. It was kept for the room it frees for `leaveWays`; the runs do not show
that room used.

**The mainboard has no run of set B without it**: pere's night queue (`mbb-s0..s4`) has all three switches. So that the choice can be made
tomorrow morning: `chatelet:day18/mbs.sh`, started 22:42 (chatelet idle, 57 GB available), `mbs-s0..s4` = `leaveWays` + `boneOffMiddle`, the same
jar, by `day18/mb.sh` (heat 8, 8 workers, 16 GB), three at a time as `day17/mb4.sh` was (3:25 for the three, 2:30 for the two then); the end
about 05:00, `day18/mbs.end`. First results of the night on pere (22:37): `mbb-s0` KiCad 12 open in 11 nets (baseline `mbt-s0`: 11), variants
155; `mbg-s0` 11 open in 11 nets, variants 128.

### 2026-12-19, 04:55: the mainboard with set B without `keptNoBone` (`chatelet:day18/mbs.sh`, 22:42 to 04:43)

`mbs-s0..s4` = `leaveWays` + `boneOffMiddle`, jar `day18/rr-o1.jar`; the baseline `mbt-s0..s4` (pere); `mbb` = the same with `keptNoBone`
(pere's night queue, three of five in so far).

| seed | baseline `mbt`: routed, variants, KiCad open | `mbs` (without `keptNoBone`) | `mbb` (with) |
|---|---|---|---|
| 0 | 1231 / 1243, 144, 11 | 1231 / 1243, 144, 11 | 1230 / 1244, 155, 12 |
| 1 | 1231 / 1243, 142, 11 | 1231 / 1243, 142, 11 | 1226 / 1243, 169, 16 |
| 2 | 1228 / 1243, 150, 14 | 1228 / 1243, 150, 14 | 1228 / 1243, 152, 14 |
| 3 | 1230 / 1244, 157, 11 | 1230 / 1244, 157, 11 | running |
| 4 | 1231 / 1243, 145, 11 | 1231 / 1243, 145, 11 | on chatelet, see below |

**`leaveWays` + `boneOffMiddle` change nothing on the mainboard**: every seed has the baseline's routed count, the same eight open counts
variant by variant and KiCad's count (the vias 1891 to 1899 against 1890 to 1905: the baseline's jar is the one before `rr-o1`). As expected for
`leaveWays` (the mainboard's pairs shut in no ball); `boneOffMiddle` finds no ball to act on there either. **`keptNoBone` is what moves the
mainboard, and for the worse** on the three seeds read: 12, 16, 14 open against 11, 11, 14, variants 155, 169, 152 against 144, 142, 150. With
Glasgow (9.7 against 7.0 open, the entry above) nothing speaks for it on either board.

**Seed 4 of pere's queue moved to chatelet** (04:53, `day18/mb4s.sh`, `mb4s.end`): pere's runs take 2:36, not the 2:15 planned, and the last two
would have ended about 09:20, past the time pere is mine. Pere skips them by `day18/mbb-s4.over`, `mbg-s4.over` (the `SKIP` that `mb.sh` reads);
chatelet, idle, has them done about 07:40. Pere's queue then ends about 06:45.

`giveBack.rest` so far (`mbg-s0..s2`): KiCad 11, 11, 12 open against 11, 11, 14; variants 128, 128, 143 against 144, 142, 150.

### 2026-12-19, 06:35: pere's night queue ended (06:29); the short checks for set B without `keptNoBone` started

Seed 3: `mbb-s3` (with `keptNoBone`) 1228 / 1244, variants 140, KiCad 13 open in 11 nets (baseline 11); `mbg-s3` (`giveBack.rest`) 1230 / 1244,
variants 151, KiCad 11 open in 9 nets (baseline 11, variants 157). Seed 4 of both: on chatelet (`mb4s.sh`).

Set B without `keptNoBone` (B2) had none of the short checks (yesterday's were with it): `day18/morn.sh` on pere, 06:31, jar `rr-o1.jar`: the
suite with B2 on and with B2 and `giveBack.rest` on (`test-b2on.out`, `test-b2g.out`), the bench against `bench/d2` (`bench-b2on.out`), ulx3s
seeds 0 to 2 (`ulc-s*`), PCBWorld (`pw/d19-b2`, `pw-b2.out`); end `day18/morn.end`, about 07:25.

### 2026-12-19, 07:20: set B without `keptNoBone` (B2), the short checks (`day18/morn.sh`, 06:31 to 07:14)

- The suite with B2 on: 400 tests, none failed (`test-b2on.out`); with B2 and `giveBack.rest` on: 400, none failed (`test-b2g.out`). (400: the
  working tree has one test more than yesterday's 399.)
- The bench with B2 on: all nine boards byte for byte `bench/d2` (`bench-b2on.out`).
- PCBWorld (`pw/d19-b2`): 98 / 99 and 10 / 10, `score.json` the same file as `pw/d18-tidy`, the 109 lines of `routes.txt` the same.
- ulx3s whole, seeds 0 to 2 (`ulc-s*`), against the baseline `ult-s*` and set B with `keptNoBone` (`ulb-s*`, yesterday):

| seed | baseline: routed, variants, KiCad open, starved | B2 | B (with `keptNoBone`) |
|---|---|---|---|
| 0 | 495 / 499, 56, 4, 43 | 493 / 498, 61, 6, 34 | 486 / 490, 44, 6, 40 |
| 1 | 489 / 492, 57, 3, 45 | 488 / 491, 58, 5, 43 | 488 / 490, 49, 3, 38 |
| 2 | 482 / 488, 54, 8, 38 | 492 / 495, 64, 5, 43 | 489 / 493, 50, 4, 37 |
| sum | 167, 15 | 183, 16 | 143, 13 |

**ulx3s is the board where `keptNoBone` gains** (the variants' sums lower on every seed, 13 open against 15) and B2 by itself does not (16 against
15; the variants a little up on every seed). So the three boards do not agree on `keptNoBone`: the mainboard worse (12, 16, 14, 13 against 11, 11,
14, 11), Glasgow worse (9.7 against 7.0), ulx3s better. Two more ulx3s seeds of each started 07:20 (`day18/ul34.sh`: `ulu-s3,4` no switch,
`ulc-s3,4`, `ulb-s3,4`; `ul34.end`, about 07:50).

### 2026-12-19, 08:00: the tables for the defaults (every run of the night in)

Jar `day18/rr-o1.jar` throughout. B2 = `pairs.leaveWays` + `boneOffMiddle`; B = B2 + `keptNoBone`; G = `giveBack.rest`.

**The mainboard, five seeds** (baseline `mbt-s*` pere; B2 `mbs-s*` chatelet; B `mbb-s*`, G `mbg-s*` pere, seed 4 of both chatelet `mb4s.sh`):

| seed | baseline: KiCad open, variants | B2 | B | G |
|---|---|---|---|---|
| 0 | 11, 144 | 11, 144 | 12, 155 | 11, 128 |
| 1 | 11, 142 | 11, 142 | 16, 169 | 11, 128 |
| 2 | 14, 150 | 14, 150 | 14, 152 | 12, 143 |
| 3 | 11, 157 | 11, 157 | 13, 140 | 11, 151 |
| 4 | 11, 145 | 11, 145 | 13, 171 | 11, 137 |
| mean, sum | 11.6, 738 | 11.6, 738 | 13.6, 787 | 11.2, 687 |

B2 is the baseline (routed and the eight variants' counts the same on every seed). `keptNoBone` on top: worse on four seeds, better on none.
G: no seed worse, one better, the variants' sum lower on every seed. No KiCad error in any run.

**ulx3s whole, five seeds** (seeds 3, 4: `day18/ul34.sh`, 07:20 to 07:53; baseline seeds 3, 4 `ulu-s*` on `rr-o1.jar` with no switch):

| seed | baseline: KiCad open, variants | B2 | B |
|---|---|---|---|
| 0 | 4, 56 | 6, 61 | 6, 44 |
| 1 | 3, 57 | 5, 58 | 3, 49 |
| 2 | 8, 54 | 5, 64 | 4, 50 |
| 3 | 5, 57 | 3, 37 | 4, 50 |
| 4 | 5, 59 | 4, 59 | 6, 62 |
| mean, sum | 5.0, 283 | 4.6, 279 | 4.6, 255 |

On five seeds B2 and B are level in KiCad's count (23 open each against 25); the variants' sum is lower with `keptNoBone` (255 against 279), which
does not show in what is kept. G on ulx3s and the bench: byte for byte the baseline (2026-12-18).

**Glasgow whole, three seeds**: B2 9, 5, 7 (7.0); B 12, 8, 9 (9.7); the pairs' default without `leaveWays`, yesterday's jars, 16.7; with
`leavePads` on `leaveWays` 13.0 against 10.3 without.

**What I propose to the user**: B2 the default (Glasgow 16.7 to 7.0, the mainboard unchanged, ulx3s level or a little better, the bench and
PCBWorld the same, the suite passes with it on); `keptNoBone` not (the mainboard two open worse a run, Glasgow worse, ulx3s level); G the default
(the mainboard 11.6 to 11.2 with no seed worse, nothing else moves; the suite passes with B2 and G on); `pairs.leavePads` out; `planes.offPads`
waits for T37. **Not run yet: B2 and G together on Glasgow**: `chatelet:day17/glt.sh`, started 07:54 (`glasgow-ot-s0..s2`, `glt.end`, about 13:15).

### 2026-12-19, 10:05: the defaults changed (the user, "yes")

In the code: `PairsFirst.LEAVE_WAYS`, `Dogbone.OFF_MIDDLE` and `Router.GIVE_BACK_REST` are on unless `=false`; `keptNoBone` is out (`Context.doneByKept`,
`allDoneByKept`, the `done` nets of `Dogbone.place` and `Breakout.place`, its test; `day19/keptNoBone.patch` brings it back), and so is
`pairs.leavePads` (`WaysLeft.shutPads` with its helpers, its test; `day19/leavePads.patch`). The suite: 398 tests (two taken out), none failed
(`day19/test-defaults.out`). The docs: the three rows and explanations as defaults with the boards' table, the two as taken out; `docs-check` OK.

Running on pere (two streams of 6 GB, `day19/chk.sh`, jar `day19/rr-d19.jar`, no switch given): the bench against `day18/bench/d2`, to be byte
for byte; ulx3s seed 0 against `day18/ulc-s0`, to be the same file. Owed after chatelet's `glt.sh`: one mainboard seed on this jar against `mbg-s0`.

### 2026-12-19, 10:23: the jar with the new defaults checked (`day19/chk.sh`, `rr-d19.jar`, no switch given)

The bench: all nine boards byte for byte `day18/bench/d2` (`day19/bench-d19.out`). ulx3s whole, seed 0: the same file as `day18/ulc-s0`
(`rr-o1.jar` with the two switches given). So the defaults in the code do what the switches did. Owed still: one mainboard seed against `mbg-s0`,
on chatelet after `glt.sh`.

### 2026-12-19, 13:25: Glasgow with all three new defaults: `giveBack.rest` changes nothing there

`chatelet:day17/glt.sh` (jar o1, `leaveWays` + `boneOffMiddle` + `giveBack.rest`, 07:54 to 13:24), `glasgow-ot-s0..s2` against `glasgow-os-s0..s2`
(without `giveBack.rest`):

| seed | routed | variants' sum | KiCad open | hole clearance | starved thermals | against `os` |
|---|---|---|---|---|---|---|
| 0 | 1322 / 1331 | 107 | 9 | 1 | 82 | the same figures, variant by variant |
| 1 | 1327 / 1332 | 98 | 5 | 1 | 100 | the same |
| 2 | 1324 / 1332 | 98 | 7 | 1 | 97 | the same |

So Glasgow's baseline with the defaults of today is 9, 5, 7 (7.0) either way; `glasgow-ot-s*` are the runs with exactly the defaults.
