# To do

What is still to be done, **in the order it will be done**: the first item is next. Agreed with the user on
2026-12-22 (review 3's order); to change the order, move the item.

- **Finished items** are in [`done.md`](done.md), with the long working notes of the open ones ("Earlier notes").
- **An item keeps its number** for good, wherever it stands. A new one takes the next free number: **T103**.
- **An item is short**: *What* it is, *Now* (where it stands), *Next* (the next step), *See* (the evidence).
  Measurements go in the journal, not here. When it is done, move it to `done.md`.
- **Next: T60**; T51 and T52 (2026-12-31), T97 and T93 are done (2026-12-30), T95 too (2026-12-30), T63, T78, T94, T96, T98 and T99 (2026-12-29).
- Codes such as C7, E2, L1 are findings of review 3 (`review-3.md`); MF1 to MF8 are those on the mainboard (`mainboard-findings-1.md`), MF9 to MF16 those of the second look (`runs/day25/findings-2/mainboard-findings-2.md`, not in git; `via_in_pad.py` and `planeres.py` are beside it); TF1 to TF6 those on the reviewer's own board (`~/rr-omnibone/day25/review/today-findings-1.md`).

| Group | Items, in order |
|---|---|
| [1. In order](#1-in-order) | **T68** (what is left of it), **T60** (the user, 2026-12-26), T67, T69, then T53, T54, T55, T56, T57, T58; **T72** rests until a baseline goes over a time limit |
| [2. After those, or in between](#2-after-those-or-in-between) | T7 (under way with the user), T9, T26, T45 |
| [3. No place set yet](#3-no-place-set-yet) | T102 (the user, 2026-12-31), T80, T81, T82 (from the reviewer's second findings, 2026-12-25), T84, T83, T2, T5, T6, T11, T18, T20, T21, T24, T25, T74, T75, T76, T79, T35, T61, T62, T86 (the comparison's finding, 2026-12-26), T88 (the comparison's, 2026-12-26), T89 (the pictures left), T90 (the search loop in Rust, measured: the user, 2026-12-27), T91 (the finder's order dependence: the performance session's finding, 2026-12-27), T92 (a pair's vias between the rows, 2026-12-27), T100 (a ground pin cut off from the fill, 2026-12-29), T101 (T93's mend in the whole search, with `rr-helper`, 2026-12-30) |
| [4. Lower](#4-lower) | T39, T41, T36, T19, T64, then T3, T12, T15, T34 |
| [5. Parked](#5-parked) | T8, T8b, T10, T23, T59, T87 |

## 1. In order

Each is judged by runs on the old boards and the new.

### T72. The time of a mainboard run, held under its limit

- **What:** the limit (the user, 2026-12-30 and 31, `decisions.md`): a run in a set of five on chatelet 2:20; a lone variant is the early warning, about 1:20 on chatelet, 50 minutes on pere. `main` with T68: 51:03 and 2:01; before it 43:37 and 1:42.
- **Now:** each step gives the same session byte for byte. Both sets are in `main` (the second since 2026-12-31): a lone variant on chatelet 1:19:05 before T72, 1:05:00 with the first, 58:43 with three of the second's four steps. On pere: 51:03, 39:43 and, with all four, 35:24. Five whole mainboards at once there: the baseline's sessions, 1:42 on average (2:01 before T72).
- **Next:** one lone variant on an idle chatelet, to make its 1:20 firm. What is left was looked at and is small (the counts of the planes in the last passes, about half a minute a run) or gave nothing (`tried.md`): then T72 rests until a baseline goes over a limit.
- **See:** `20-days-from-2026-12-26.md`, 2026-12-29, 17:15 to 18:33 and 22:36, and 2026-12-30, 11:20, 18:40 and 21:15; the earlier text in `done.md`.

### T68. The laying of the pairs: chance and detours

- **What:** small changes of the board decide which pairs are laid (MF1), and with the pairs on one layer some go far round. Nothing mends a pair later: it is locked copper for the rest of the run. And
  (the user, 2026-12-25) a pair keeps its full width and spacing up to its pads, narrower only where there is no room, both traces over the same stretch.
- **Now:** `we.pairs.cleanup`, `leadsFree`, `leadsWide` and `fanTurn` are the default (2026-12-30): no Ethernet pair is narrow anywhere on the mainboard, five mainboards level. `we.pairs.shorten` (off): one laying is one draw, to be judged on perturbed runs.
- **Next:** the pairs' stage takes 1400 s on the mainboard for 455, 820 s of it the clean-up, which lays PCIE_MPU_TX again six times for nothing. **Before a mainboard's figures are read, look whether its log says "kept: 9 of 9".**
- **Not looked into:** why a pair laid with no neck is not laid with a larger one; the thin, wide, thin sequence along an area's edge; why the detours arise; what a pair's way closes for others (TF1).
- **See:** `20-days-from-2026-12-26.md`, 2026-12-26, 15:00 to 19:15, and 2026-12-30; `mainboard-findings-1.md` MF1, D1, R5; the earlier text in `done.md`.

### T60. Pairs that shut in the pins of a plain part

- **What:** the pairs, laid first and locked, take room the other connections need. `pairs.leaveWays` looks at the balls of grids only.
- **Now:** counted anew (2026-12-30): cm5io has KiCad 12, 14, 14 open with the pairs and 2, 2, 2 without. No single pair is the cause: the three USB3 pairs together cost the most. With T68's four switches each seed has a laying of its own, all of 19 pairs, and **6, 7 and 19 open: which laying is drawn decides**, and the count of lines crossed does not tell the good from the bad.
  Tried and lost: a place kept free for each shut-in pin (`pairs.leavePads`, `tried.md`); a pair crossed by many lines laid again by itself (`archive/t60/makeWay.patch`).
- **Next:** several layings of the pairs, each scored a few times by a short routing of the rest, the best kept: that is T64. The score holds on cm5io: the mean of five puts four stored layings in the order of the whole runs, but for the two best, which lie close together (2026-12-30, 20:26). After T72, as it costs time.
- **Odds:** not known. Judge it on other boards too: cm5io is of the set never tuned on.
- **Also (the comparison session, 2026-12-26, one run each):** cm5io has 43 open with the pairs and 3 without them (`we.pairs=false`). Two pairs laid first take the lane inside the module's connector that six others need, a
  second place beside J7.
- **See:** `18-review-3.md` 2026-12-23 01:00, 01:47 and "T60 counted"; `~/git/routing/rr-1/runs/freerouting/cm5io-report/report.md` (not in git).

### T67. A way out for a pair that cannot change layer

- **What:** with its pairs kept on F.Cu by a rule, the mainboard lays eight of nine: PCIE_REFCLK, six rows inside U1, is walled in by the
  dog-bones of the plane balls beside it. The reference keeps one column between the balls free of vias.
- **Now:** two things built, neither committed. A column kept free for such a pair before the dog-bones are placed (`../rr-t67`). And `we.planes.viaGap=MM` (`../rr-gap`, branch
  `t67-gap`): a plane pad's via at least that far from its pad; at 0.1 mm it gains nothing on the bench as a general distance. On three benchmark mainboards two of three have clearly
  fewer open, but /mpu/ETH_TRD1 ends far outside its skew limit in all three: not a default as it is.
- **Next:** with `viaGap=0.1` J1603-2's plane via moves into the lane ETH_TRD1 needs and the pair is given up (found 2026-12-26): the gap together with the column kept free, or only where no pair's lane is beside the pad (kin of T79). Two traces through a lane that fits them exactly (the
  pair's leads at U1) is decided (the user, 2026-12-25: the gap counted by the rule itself, not a smaller margin) and is T18's `we.atRule.gates`: with it the width no longer shuts PCIE_REFCLK in, but its N lead finds its way crossed by
  the pair's own P and PCIE_FPGA_TX. So this waits for T18's mainboards; then which lead takes which lane.
- **See:** `18-review-3.md` 2026-12-24, "a rule that keeps nets off a layer", 19:49 to 20:45 (`viaGap`), and 2026-12-25 13:07; `20-days-from-2026-12-26.md` (the three mainboards). The same on the reviewer's own board (`today-findings-1.md` TF2, D18).

### T69. A pour on a trace layer as a target

- **What:** neighbouring pins that stick 0.06 mm over the border of U10's two pours made the router leave both out; so U10-6 of EXT_5V stayed open, and
  U10-5 was called unreachable though its pour joins it (MF5). T5 names the same place.
- **Now:** `we.pours.join` (off, in `main`): such pads are cut out of the pour with their clearance, what is left is copper to end on. On the mainboard a draw and not a default as
  it is: U10-6 is joined, but EXT_IN falls apart at C52 in two of three runs. The cause is found (a zone's edges are judged as ways out by a stub from its middle) and a trial behind
  the switch judges the edge where the trace comes in (`Pad.island`); it costs a lane at the chip. `we.pours.overlap` (MF11, **the default since 2026-12-26**): a trace that only touches a zone of
  its net gets a piece of its own width into it; verified by the reviewer.
- **Next:** the two whole mainboards with `pours.join` and the trial are in (2026-12-26, `runs/day25/isle`; seed 4 stopped, the user): EXT_IN whole, EN_EXT left open at the lane beside
  C52-1, the board level with the baseline. So the lane is next: what the island takes from the three signals there. A trace that
  ends on a zone stops at its edge instead of running on to the zone's middle.
  A pour drawn with a strip narrower than its least width counts as two pieces: mended with its test (set 1, 2026-12-28; R7).
- **See:** `mainboard-findings-1.md` D5; `18-review-3.md` 2026-12-24, 15:20, and 2026-12-25, 19:05 to 22:50.

### T53. Run time and memory

- **What:** the time and the memory of a mainboard (2026-12-30: 1:38 to 1:49 with five at once on chatelet, 10.6 GB; 2.5 hours and 16 to 20 GB at the review) decide whether the plugin is usable (L2; kin of T20).
- **Next:** find where they go, and what `--fast` and fewer variants cost in open connections. Memory is roughly a
  variant's copy of the map and its snapshots, times the variants at work.

### T54. One implementation of "is this copper clear"

- **What:** it exists about eight times (`Drc`, `Drc.Live`, `Check`, `Smooth`, `Teardrop`, `Relax`, `Peephole`),
  with different tolerances and models of a round pad (C8).
- **Now:** the gaps of the checks (K2 to K5) are closed (2026-12-31, in `main`): a via's hole against the board's own holes, two very wide traces, and KiCad's own tolerance of half a micron in place of 1.1.
- **Next:** the one implementation itself: large, and no fault known that it would mend. Each of the eight is in a loop that was made fast for itself.

### T55. Switches read once a run, not at class load

- **What:** so that the suite can run both sides of a switch, and a coupling ("`channel` never without
  `moveVias`") is checked in code (C9).
- **With it:** take out the code of the 32 switches of status "out" (about 500 of `Relax.java`'s lines).

### T56. `routeBoard` cut into stages with a seam

- **What:** (C10) done when a stage is next touched, not as a project of its own. With it: library code that prints
  and exits by itself.

### T57. The smaller hazards, as they are met

- one gate-is-over rule for `Kernel`, `TopoState.fits` and `overflow` (C11): one of the three is the search's inner loop.
- **Now:** C12, C14 and C18 are mended (2026-12-31, in `main`). C16 (the checkpoint's hand-mirrored locals): nothing is missing, ten runs gone on with ended as those left alone; to be run again when such a local is added.

### T58. A pass that spreads traces into free room

- **What:** long parallel runs are packed at the least clearance, where crosstalk comes from (E8). Kin of T2 and T41.

## 2. After those, or in between

The order from before the review. Where these fall among group 1 is not set.


### T7. Width gives way on branches, not on the trunk

- **What:** a connection to one component necked along its way where its class's width does not fit (the
  mainboard's MPU_3V3). The condition (the user): "the result needs to be electrically safe", the definition
  agreed on first.
- **Now:** the definition is agreed (`decisions.md` 2026-12-25) and `tools/narrow_check.py` judges a board by it: every fault the user named on the mainboard is found, no place they called fine is.
- **Next:** the faults go to T69 and T68 (T16 and T4 are done), each measured by the check. Then the narrowing along the way, for branches only.
- **See:** `17-necking.md`; the principles so far in `decisions.md` (2026-12-15).

### T9. The drawing

- **What:** the first drawing turns a settled state into 600 to 700 violations a run on the mainboard, most of them
  with room.
- **Now:** the whole settle after each repair round is the default (`t9.repSettle`). Cleaning the first drawing does
  not carry to the end; what is left there is the width at the ends (T7) and small shortfalls.
- **Next:** the repair: what turns a violation into an open connection is not studied. Also open: a route winding
  round its own end via; a repair that makes a loop (km11g-big wire 11083 at U3-5).
- **See:** `16-drawing.md`; the sum over the variants still moves between seeds (128 to 151, from T1).

### T26. Long ways round where a straight line with two vias would do

- **What:** Glasgow has 24 nets at 1.5 times the designers' length or more. A via costs 170 median pad pitches of
  trace in every search (110 mm on the mainboard).
- **Now:** `--cost viaCost=30` over three seeds on the mainboard: 215.7 open per variant against 244.7 (2026-12-05).
  Layer directions lose. `-Dwe.replan.more=N` (off) is a first try, not judged.
- **Next:** other prices, the price in pitches in `CostParams.forMap`; then the bench, PCBWorld, Glasgow, CPArti
  and ulx3s.
- **See:** `09-stock-taking.md` 2026-12-05.

### T45. The quick wins: what is left

- **What:** `corridorCap`'s triangles in a fixed order (C13). It changes the routing (km11g-big 276 vias for 283,
  both complete).
- **Next:** judge it over perturbed runs, or leave it. The rest of T45 is done.

## 3. No place set yet

Open, but the agreed order does not name them.

### T80. Open connections that had a way, and pins left with nothing

- **What:** on the mainboard reviewed (seed 0, 8 open) six of nine open connections had a way by the count of the gaps and lost it in the drawing, the trace 0.012 to 0.064 mm nearer its
  neighbour than asked; two of them are gates left floating, between pads 0.7 to 5.7 mm apart (MF9). Copper of a failed try stays on the board (43 mm of DBG6), and the report does not
  set apart an open connection that leaves a pin with nothing joined at all.
- **Next:** the report line first (cheap). Then why the drawing loses a hundredth where the neighbour could move (kin of T9), and the dead copper the tidying does not see.
- **Done when:** none open shorter than 6 mm on a whole mainboard (the reviewer's interim measure).
- **See:** `runs/day25/findings-2/mainboard-findings-2.md` MF9, D9. Also of the drawing and the tidying, from the reviewer's own board (`today-findings-1.md` TF5, D21): four ends that only touch a pad (under 0.1 mm of a 0.2 mm trace), two dog-bone vias left with nothing on them.

### T81. A supply's main path: few changes of layer, and its end on the pad

- **What:** the 5 V feed of the mainboard reviewed changes layer five times, the last four to pass a few thin traces, and ends in the thin inner strip 26 mm from the finger it feeds:
  117 mV at 3.4 A where the reference has 52 (MF10). No net is laid before another for its width, and a plane counts as ideal wherever it is entered.
- **Next:** not looked into. Both answers change the routing: whole runs.
- **Done when:** the feed has at most two changes of layer and ends on a finger or beside one; fingers to F1 27 mOhm or less at 2.0 mm, the strip counted as a grid (`planeres.py`).
- **See:** `mainboard-findings-2.md` MF10, D10. Also the vias into the plane (`today-findings-1.md` TF4, D20): the feed joined its strip by one via because `MainVias` passed over a pad's own plane via inside a run (mended 2026-12-25; its report now says "goes into its plane or changes layer"), and several pads of a wide net share one plane via (the fan-out's). The reviewer's second run (R2, 2026-12-26) verified the first; at the socket the one via stays, because two traces laid earlier took the room for more: when a wide net's plane vias get their places is part of this item.

### T82. Small things of the second findings

- **What:** the mark on a via's hole (0.001 um more, T73) reaches the board through `tools/import_ses.py`, which sets a hole only where the import left none: 65 holes of 0.250001 mm,
  two drill tools (MF16). For the user: whether a decoupling capacitor's branch may be long (C1510 on 10 mm of thin track: right by width).
- **Now:** the import takes the mark off (2026-12-25): on a finished mainboard the 65 holes are 0.25 mm, KiCad's result the same. Left: the question.
- **See:** `mainboard-findings-2.md` MF16, D16.

### T84. The documentation's pictures draw the zones

- **What:** a picture without its zones shows a trace or a via into a zone as ending in nothing: the nine spoke traces of rp2040-devboard on the comparison page looked like leftovers (the user, 2026-12-25).
- **Now:** `tools/pictures/BoardPicture.java --zones` (2026-12-25, committed, the user: "it will be useful even when default off"): each layer's zones under the traces, faint in the layer's colour, open round other nets' copper by the clearance, by a mask in
  the picture (nothing computed). A first picture: `runs/from-rr-t69b/t84/`; 78 kB where 43.
- **Waits for the user** (2026-12-25, on the first picture): "I'll need to think about it. It is more realistic, but visually busy, and the small traces still look wrong as they are a different color. As it still looks
  confusing it might be better to default this to off." It is an option and off unless asked for; no page is redrawn with it until they say.
- **Next, when they have decided:** the look (two zones on top of each other turn muddy: the top's only, or another shade; keepouts and holes are not cut out yet); its line in `tools/pictures/README.md`; then the comparison page's four pictures drawn
  again with it (the user: "Yes, let's do that"). Their sessions are on the laptop, Freerouting's among them: ours can be redrawn here from the same routing without teardrops, Freerouting's by the comparison session or from its files.

### T83. A plane via that closes a neighbour pad's way out

- **What:** on today's omnibone board (the reviewer's own run, not the benchmark) twelve connections are open at the module socket J1603, eleven "walled in": the plane vias of its ground
  pins stand 0.18 mm from the ends of the signal pads beside them, and a pair runs through the inside of the socket (TF1). The fan-out places a plane pad's via where the rules let it and
  does not ask what the neighbouring pad has left; the report names two of the vias, not the row.
- **Next:** not looked into. A measure first: after the fan-out, the pads of other nets with no way out left on any layer they have.
- **See:** `~/rr-omnibone/day25/review/today-findings-1.md` TF1, D17.

### T2. A cleanup pass

- **What:** straighten traces that meander, and take out vias a trace no longer needs. Kin of T26.
- **Next:** see what is left of it after T35's tidy pass, `Slide` and `redundant`.

### T5. C54 and the power FETs (EXT_5V) on the mainboard

- **What:** a copper plane there looks out of place, and the high-current line is narrow in places.
- **Now:** not looked at.

### T6. Every signal ball of a ball-grid part leaves its footprint

- **Now:** done on the mainboard (rings 1 to 3 of U1 all leave). Open for other boards: ulx3s' balls once the
  channels opened.

### T11. Bus nets

- **What:** 10 to 30 traces across their only way (SB*, DBG*), and the mainboard's long ways round (MEM-START-L,
  597 mm for 183).
- **Next:** see whether the gates' limit of 15 wires sends them round. (T50 counted it for open connections only: there it is not
  the cause.)

### T18. Exact against the rule: what is left

- **What:** gates of several wires at the rule; 0086; the perturbed bench and the mainboard for `-Dwe.atRule`.
- **Now:** `we.atRule.gates` is built (off, `../rr-t18`, not committed): alone it gains on one board of the perturbed bench and loses on four, ulx3s the most; **with `we.viaPoints.exact` the two are the best side (open 385 to 342 over the twelve boards, 2026-12-26), one board a connection a run worse (rp2040-devboard-locked).** Why, before anything is taken
  out (the user, 2026-12-25; `decisions.md`): **the larger part is found (2026-12-26).** Most of ulx3s' loss is two supply balls whose plans go to via points where no via may stand:
  the search judges a point by a grid of 0.25 mm, placing judges it exactly. That is a weakness of the search without the switch too. `we.viaPoints.exact` is built for it (off, the
  same worktree, with its tests): a point of a cell an outline passes through is told exactly, from the pieces of outline in the cell. On ulx3s, one run each way: with the gates on
  the two balls are joined and the run is no slower; with the gates off it takes twice the rounds.
- **Next:** the refusals of this kind that are left with the switch (most likely a point in no triangle of a layer, the refusal's other
  cause); the mainboard with both switches, several seeds, against the baseline at today's `main`; why rp2040-devboard-locked loses with them and why ulx3s takes twice the rounds; the switch's documentation. Three quarters of the bench's refused plans are refused for "no room beside the via": T94.
- **See:** `18-review-3.md` 2026-12-25, 13:30 to 23:46; `20-days-from-2026-12-26.md`; `runs/day26/t18`, `runs/day26/exact`, `runs/day26/placelog`.

### T20. Unexplained: ulx3s takes 30 to 45 min once its ball gaps are open

- **Next:** where the time goes (`-Dwe.stageTimes=true`, `-Dwe.negLog`). Kin of T53.

### T21. Boards that flip on any small change

- **What:** 0086 routes 10 to 12 of 13 by any sub-micrometre change; the cause is not found.
- **Now:** 0034 done; 0044's `wideNarrow` stays a knob, off (the user, 2026-12-08).

### T24. A plane that shares its layer with traces is cut by them

- **Now:** the groups are counted as KiCad does, and each cut-off group is routed as a connection (`planes.join`).
- **Next:** the count's misses (LCD1's spokes).

### T25. An area that forbids traces and not vias, taken exactly

- **Now:** done for the vias the router puts down by itself.
- **Next:** the routing's own vias still keep out of such an area, copper included.

### T74. A long way round to a plane is said

- **What:** a pad that stops short of its plane may be joined over hundreds of mm of trace, and nothing says so. A remark: how long, what resistance, how far the plane is.
- **See:** `18-review-3.md` 2026-12-24, 19:14 (a first run on another board, `runs/day24/hpbone`; T74 to T76).

### T75. More connections open in the notes than in KiCad

- **What:** the notes tell 17 open where KiCad has 14: pads of plane nets that are joined after all. Perhaps the extra joins of `planes.join`.
- **Next:** find out why the three are told; a connection KiCad sees joined is not one to tell as open. One cause is seen on cm5io (2026-12-26): the straight strips the router itself puts between two pads no trace leaves
  (`Router.java:554`, pads named "bridge") are counted as pads of the plane that are open, and the name reaches the user.

### T76. The via of a ball that stays open

- **What:** a ball walled in keeps its dog-bone's via, which joins nothing and cuts the planes. Take it out at the end, or say before the run that the ball cannot get out.

### T79. The gap between a plane via and its pad

- **What:** a pad's via to its plane stands 0.05 mm from the pad (`Fanout.GAP`), which leaves no solder mask between them (E5, left over from T4; the vias T4 adds
  keep 0.1 mm).
- **Now:** the distance is a switch, `we.planes.viaGap` (T67, `../rr-gap`, not committed): at 0.1 mm no gain on the bench; on three mainboards fewer open but a pair's skew broken (T67).
- **Next:** the gap from the board's mask rules; it moves vias before the routing, so it is judged by runs. And which stage set a +1V0 via 0.14 mm into the pad of ball U1-L11.
- **Done when:** `via_in_pad.py` (the reviewer's, `runs/day25/findings-2`) counts 2 or fewer vias over a pad's edge and none at a ball of U1; 13 on the board reviewed (MF14).

### T88. A pad called unreachable that a trace can end on beside its middle

- **What:** on cm5io the router says no trace reaches U3-11 (class clearance 1 mm). The designers reach it, and KiCad finds nothing: their trace ends 0.32 mm from the pad's middle. By the pads' places a 0.3 mm trace
  that ends in the middle is 0.90 mm from the ground pad U3-19 beside it, theirs 1.20 mm (2026-12-26).
- **Next:** where the ends of traces are set to a pad's middle, and what it takes to end elsewhere on the pad when only that keeps the clearance. U3-14 beside it may be shut in fact.
- **See:** `~/git/routing/rr-1/runs/freerouting/cm5io-report/report.md`, "Worth a look in the router".

### T35. The board tidied when drawn: what is left

- **Now:** the tidy pass is the default since 2026-12-18.
- **Next:**
  - narrowed traces and pair nets, which the pass leaves alone (80 narrowed traces on the mainboard, one with a
    0.06 mm fold: with T7);
  - a pair's lead drawn out, over and back (ulx3s B16);
  - one starved thermal more on each ulx3s run;
  - `Planes.count`'s two flaws: traces at full width, pours of one pad dropped (with T49);
  - a connection's number carried through where its trace stays one run;
  - seed 3 of the mainboard counting 1244 connections for 1243, not explained.
- **See:** `16-drawing.md` 2026-12-17 22:25 to 2026-12-18.

### T102. The notes show where a failed pair's trouble is

- **What:** (the user, 2026-12-31) when the router stops with pairs not laid, the notes should show where each pair's trouble occurs, to help the user lay them by hand.
- **Now:** such a note has its reason as text alone: no net, no pads, no place (`Notes.java`, from `RoutingResult.pairsFailed`, plain lines), so "Show on board" does nothing for it. The plugin goes round a note's places and pads already.
- **Next:** per failed pair one note with both nets, the pads of its ends, the place of the first tight gap (or of the pads that lie too far apart), what is in the way by name, and what the user can do; the second note on the same pair goes. Perhaps later: the way it wanted, drawn on a user layer.

### T61. The plugin's loose ends

Left over from finished items (T28, T29, T44), gathered here on 2026-12-23.

- what is left of the board when the session's import fails: to be looked at;
- the router options the plugin drops when it routes in the window: see whether T47 answers it;
- the window's settings when run from the plugin (`settings.json` beside the jar) are lost on a reinstall through
  the manager;
- T44's new messages are not tried inside the editor.

### T62. Two vias whose holes are nearer than the rule

- **What:** Glasgow with one variant (2026-12-23) has two pairs of vias with 0.230 and 0.239 mm between their holes
  where 0.25 is asked; KiCad warns of them too. The routing makes them, not the passes after it.
- **Now:** both causes mended (2026-12-23): a kept via's hole was not read, and a slid via was checked by its copper only.
  Glasgow's three seeds have no such hole left; no sign that it costs pairs, the open connections a draw.
- **Next:** Glasgow's seeds 3 and 4 with and without the change, with eight variants (with one, the same laying of the
  pairs ended 18 and 22 open: too noisy), to see that it costs no connections; then done.
- **See:** `notes/18-review-3.md` 2026-12-23, "T62, the two causes".

### T86. KiCad's mask-bridge errors at ulx3s' jumpers, and the kind the bench's cap hides

- **What:** KiCad counts six `solder_mask_bridge` errors against the routing of ulx3s, all at its six normally-closed jumpers, whose footprints open the mask over two pads of two
  nets: the trace that ends in such a pad's centre is counted, though none of its copper lies outside its own pad (the comparison session's finding, 2026-12-26). And the bench's
  record cannot show the kind: the routed ulx3s has 199 of it, KiCad's limit, and `tools/bench_kicad.sh` leaves a kind out at 199.
- **Now:** not looked into here. The comparison's page lists the six as KiCad gives them, with a line saying what they are.
- **Next:** decide whether `bench_kicad.sh` and `compare_table.py` leave out a track inside its own net's pad under such an opening; whether the cap can be got round (the count by
  the board's own check, or the kinds counted from the board less the bare board's places); why the bench's run has 22 such lines where the comparison's has 16 (the teardrops?).
- **See:** `~/git/routing/rr-1/runs/freerouting/mask-bridge/finding.md` (the six places measured); `runs/day26/defaults/kicad/ulx3s/kicad/drc.json`.

### T89. The documentation's pictures, all drawn again

- **What:** every picture of a routed board is replaced by a new one the next time its board is routed with the router as it then is (the user, 2026-12-31; no hurry). The present ones are of older states: pairs whose traces run past
  their vias (until 2026-12-27), high meanders (until 2026-12-31), the Ethernet pairs from before T68.
- **Next:** the mainboard's from the baseline that holds T51 and T101: `pcie-pairs.svg`, `eth-pairs.svg`, `mainboard.svg`, `mainboard-eth.svg`, `mainboard-pcie.svg`, and `sw-meander-round.svg` where the pairs' page uses it. The other boards' when they are routed whole.
  Pictures of a switch's before and after stay as they are, but for a before that is no longer named as one. Then tell the user: the site is rebuilt by them.
- **See:** the commands: `tools/pictures/README.md`; `20-days-from-2026-12-26.md`, "a pair's trace ran past its via".

### T90. The search's loop in Rust, measured against the Java

- **What:** the user, 2026-12-27: "I'd like to at least measure the Rust solution on the largest performance hog at some time." Not a rewrite: the constant factor of the one loop that takes most
  of a run (`Kernel.astar` with its heap and `Kernel.viaPoints`), so that the question of the language is answered by a figure.
- **Now:** not begun. The counters say what limits the loop in Java: on pere's fast cores a third of the capacity waits for memory and a quarter is mispredicted branches (the journal, 2026-12-27),
  which a language does not change; what it can change is the bounds checks and the code around them.
- **Why still** (the user, 2026-12-28): the reports of what Rust does for memory use, and that less memory was what made this router faster; not urgent.
- **Next:** after the layout work of T72 (it changes what the loop reads). Record the searches of a mainboard stage (the map's tables, each query, each answer); the same loop in Rust over the same
  tables; both timed on the recorded queries, alone and several at once, the answers compared to the bit.
- **Done when:** the factor is known for the mainboard's searches, alone and at 12 and 24 at once.

### T91. The finder does not note a cheaper way to a pad it started from

- **What:** `Paths.find` goes a change of layer at a time, and a pad of the net that was reached is a start of the next searches. When such a search comes to the same pad again for less, that is not noted, so the
  route found depends on the hop in which a pad first became a start (found by the performance session, 2026-12-27; one find with the trace: 87.6 where 77.1 was there).
- **Now:** **the session `rr-helper` has it** (the user, 2026-12-30). `we.x.padArrival`, off, not committed (`../rr-t91`, a worktree of `../rr-1`, branch `t91`, on 54652e4). Find by find it does what it should, but no board gained with it before. On 54652e4, with
  the search's flaw mended, it is worse on the whole perturbed bench: +0.27 open a variant (SE 0.08), stm32h7 +2.94 with two runs of nine no longer in full, ulx3s kept open 52 -> 74; rp2040-minimal is in full in 9 of 9 for 1 of 9. No violation. **It stays off.**
- **Next:** the loss is made in the negotiation, which stalls with overuse it does not get rid of: where that overuse stands.
- **See:** `~/git/routing/rr-1/runs/day30/t91-t93/findings.md`, H10, `t91-pb1` beside it; `~/git/routing/rr-1/.claude/worktrees/drifting-spinning-beaver/runs/day27/finder/findings.md` (F1; F2 is the trial `we.x.deepen`, out since 2026-12-29: `tried.md`), `trace-net28.log` beside it.

### T92. A pair's two vias between the rows of a connector

- **What:** a pair that ends between the rows had its last bits routed after the ground vias, and went outside the connector (ETH_TRD0 at J1603; the user, 2026-12-27).
- **Now:** `we.pairs.channelVias` (off): both vias and their traces to the pins are placed with the end. Pairs alone, suite and bench are good.
  The whole mainboard, seed 0: J1603-13 (GND) is joined, but 13 open for 7 and per variant 173 for 127.
- **Next:** seeds 3 and 4 with it on, against the baseline of 2026-12-30 (`state.md`); if they lose too, why, before anything is taken out. Not a default until then. (It was T90 on its branch until the merge.)
- **See:** `20-days-from-2026-12-26.md`, "a pair's two vias between the rows"; `runs/day27/trd0` (not in git).

### T101. The search mended everywhere, with one via plan a round in the negotiation

- **What:** T93's mend in the negotiation's searches too (`-Dwe.gateOnce=all`). By itself it ends a negotiation worse, so with it the rule: one plan a round, the next plan in the next round (`-Dwe.neg.onePlan=true`).
- **Now:** the session `rr-helper` has it; both off, in `../rr-t101` (a worktree of `../rr-1`, branch `t101`, on 54652e4, not committed). Five mainboards on the old base level with T93's (+0.18 a variant, SE 0.93; KiCad 18 for 22), no time cost; the rule alone level too (-0.32, SE 0.73; KiCad 16 for 22); the perturbed bench level, no violation. On 54652e4 the full mend with the rule level too: +0.77 a variant, SE 0.72, KiCad 23 for 21; ten seeds on two bases, no difference shown.
- **Next:** the whole check on 54652e4 passed (627 tests, 2026-12-31). The user's decision (`rr-helper` asks it): default, a candidate that stays off, or left on its branch. T91 on top.
- **See:** `~/git/routing/rr-1/runs/day30/t91-t93/findings.md`, H7d to H7i.

### T100. A ground pin the traces cut off from the fill, on a board the race calls complete
- **What:** km11g-small's J1-AC2 (GND; J1-BC2 at times) is cut off from the pour by traces in some runs, whatever is changed: KiCad counts it open, and the router's own report names it ("cut off")
- **Now:** seen since 2026-12-22 in many changes' bench runs; 2 of 9 shaken runs with T94 and 2 of 9 without
- **Next:** the fill is counted after the winner is chosen, so the race cannot see it: whether it can choose by it, and why the join of a cut-off group (`we.planes.join`) does not mend it
- **See:** the journal, 2026-12-29, 11:30 and 13:40; `18-review-3.md`, line 746; `19-placement.md`, the edge connector's ground pads

## 4. Lower

### T39. Two traces of one net side by side into a pad, drawn as one

- **Now:** looked at only: 43 places at pads and 71 at vias on the mainboard, about 115 mm of 31.5 m. A matter of
  looks.
- **See:** `16-drawing.md` 2026-12-19 18:00; `archive/eval-2026-11-17/tools/sidebyside.py`.

### T41. Perhaps: slack measured in the drawn traces

- **What:** the length each trace has beyond the taut way, by cause. A number for T35, T2 and T26. Not started.

### T36. Parts that stand in the way, and a better place for them, as a suggestion

- **What:** find the parts that block open connections, and suggest a place that does better ("move C51 0.6 mm to the
  left"; the user's idea, 2026-12-18 and 2026-12-23). The router moves no part itself.
- **Now:** one run's list of blockers proves nothing: rp2350-pico2-bb48 without its three most named capacitors wins about
  two connections, and other nets stay open on every seed. Worth it only where the same nets stay open whatever the
  seed: CPArti (26 nets in all three runs), perhaps Glasgow (8 in all four), not the mainboard.
- **Next:** CPArti without C51, C23, C49, C29 and C32 (the capacitors on the left of the FPGA U1), three seeds, over an
  hour a run; the runs with them are there (`cparti-c0` to `-c2`, `chatelet:rr-wide/runs-t50/cparti-c`: KiCad 60 to 63 open).
  Their own connections are counted out on both sides. If it wins clearly (55 or fewer on each seed): search places for those five, scored by the room they open in the
  blocked gaps (no overlap, the same side, a decoupling capacitor near its pin), and route the best few.
- **See:** `notes/18-review-3.md` 2026-12-23, "T36".

### T19. Unexplained: a smaller margin draws more copper

- **What:** km11g-big 6 to 9 % more with `padArcs` at 0.003 to 0.001. Find which variant is kept and why, and
  whether `padArcs` or the margin does it.

### T64. The best of several layings of the pairs

- **What:** on cm5io the laying of the pairs decides the end (9 to 51 open a variant). Lay them a few times, score each by a
  short routing of the rest, go on with the best; pairs laid count first, the score only between layings with about as many.
- **Now:** the score is found (what is open after five rounds and the settle, two to three minutes; it tells the bad layings on cm5io).
  Not built: the mainboard, ulx3s and Glasgow have one laying, or layings that end alike, and **kintex-pcie has one too** (seeds 0, 1, 2 byte for byte, 36 of 38 pairs, 2026-12-30). So cm5io is the only board known that would gain.
- **Next (the user, 2026-12-31):** first a test on every board with pairs: the short routing with the pairs and without them, side by side. If the difference tells cm5io from all the others, the layings are tried again by themselves, on such a board alone; no other board may
  pay for it. If it does not, it becomes a switch, shown in the plugin too, and advised when the router stops with pairs not laid. The same test says what T8b could win on each board.
- **See:** `notes/18-review-3.md` 2026-12-23, "can a bad laying of the pairs be told early"; the tool in `archive/eval-2026-11-17/day23/score`.

### T3. Later: `Stitch`'s count by equal copper cross-section

- **What:** trace width x thickness against pi x drill x plating, from the stackup.

### T12. Later: a trace takes the long way round a pad beside its line

- **What:** the search measures a route from the middle of one gate to the middle of the next, so a long gate in open
  space looks dear and traces are pulled towards parts. May be part of the mainboard's length ratio of 1.25.
- **Next:** cross each gate at the point nearest the line from the last crossing to the goal. It changes every
  board's routing: a full perturbed comparison.
- **See:** `done.md`, T12: the small case that shows it.

### T15. Later: junction replan

- **What:** lift every connection with a piece on a via, delete the via, plan them as a group.

### T34. Later: the router's notes shown in KiCad through the plugin

- **Now:** built 2026-12-15 (`--notes FILE`, the plugin's list with a zoom to each note); tried outside the editor.
- **Next:** the user tries it in the editor (the first try was routed in the window, which then wrote no notes; it
  does now).
- **See:** `13-kicad-plugin.md`; `decisions.md` 2026-12-15.

## 5. Parked

Not to be started without the user.

### T8. Differential pairs: what was parked

Pairs are done and the default since 2026-12-16 (`done.md`). Parked with them (the user, 2026-12-13):

- Glasgow's J6 as a group; `pairs.neck` (KiCad 19.6 open against 18.0); a sweep of the price; Bank C's Vin.
- Left out still: Glasgow's A1 and A4, whose ends lie 9.9 mm apart; ulx3s' FPDI_D1/CLK, which its designers route
  loose too.

### T8b. A negotiation in which a pair is changed only if it reconnects properly

- **Now:** the stage-1 form gave nothing (`tried.md`); the stage-2 form (balls walled in by locked pairs: ulx3s,
  Glasgow's U8) is not begun.
- **Why parked:** the mainboard about 0 and Glasgow at most about 8 to win, against about a week (2026-12-13). **Since then** cm5io: 6 to 19 open with its pairs locked and 2 without (2026-12-30), the case the user asked for on 2026-12-10 ("built only if locked pairs cost connections").
- **Next:** the user brought it up again on 2026-12-31. What it could win on each board: T64's test. Then whether to build it.

### T10. The router's own vias give way

- **Why parked** (the user, 2026-12-10): the ceiling is high, but the trial `-Dwe.planes.stubs=true` (off) leaves 56
  open in plane nets against none. The narrow form, T50, was tried and taken out (`tried.md`). Start no run for it.
- **If taken up again:** first the whole-board test of the contested pads' vias placed first.
- **See:** `14-own-vias.md`.

### T23. A via or trace in a plane pad's spokes starves its thermal relief

- **Why parked** (the user, 2026-12-13): some days of work, for KiCad's error count only. T38's traces into the fill
  have since taken part of it away.
- **See:** `11-pairs.md` 2026-12-13 20:40.

### T59. The plugin on Windows and macOS

- **Not for now** (the user, 2026-12-22: "these will be solved by the community once that exists"). Tried on Linux
  only; a report from a user on those systems is where it starts.
- **Not known there:** finding Python and Java, paths with spaces, line endings, and whether another processor gives
  the same session byte for byte (P1).

### T87. `bench.DumpRoute` leaves an empty directory in `/tmp` on every run

- **What:** it makes `/tmp/dump_route*` for the session of a run without `-o` and never removes it (3368 on pere, empty, about 13 MB). Found by another session, 2026-12-26; low priority.
- **Next:** make it only when `-o` is not given, and remove it when the run ends.
- **See:** `~/aimove/router-findings/dump-route-tmp-dirs.md` (the evidence beside it); `DumpRoute.java` line 102.
