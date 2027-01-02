# Tried and not kept

What was measured and taken out, so that it is not tried again without a new reason. One line or two an idea:
what it was, what it gave, where the patch and the evidence are. The patches are in `archive/eval-2026-11-17/`
(tracked since 2026-12-22; the paths given here are under it; before that day in `build/eval-2026-11-17/`); "in the tree" means the code is there behind an experiment switch that is off. Journal files
are in `notes/`; "plan 2.x" is `improvement-plan-1.md`, removed on 2026-12-03 (git has it, e.g. at 445c0ca).

**Where an entry names the worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`:** it went when its session ended (2026-12-30, about 12:16). Its `runs/`
(day27 to day30) are back from that day's backup, without checkpoints and heap dumps, in `~/git/routing/restored-spinning-beaver/runs`, under the same names.

## Vias and the plan (2026-11-08)

- **A layer-aware spanning tree** (a penalty on pad pairs that share no layer): blinkSP1's vias are top-to-top
  connections under the board, not the tree; ulx3s 69 vias against 68. Removed; no patch (plan 2.2).
- **Room reserved for open connections** (the Python's 12.8): with vias in the key and `unvia`, nothing is left
  open that a reservation could win, even at edge clearance 1.5 mm (plan 2.6).
- **A higher `viaCost`**: outside the measured plateau worse both ways (the Python's 12.6).
- **Vias only after single-layer routing has settled**: 46 against 48 connections (the Python's 12.7).
- **The exact search** (each gate crossed once): on RAM Selector Tree one run in two doubled its vias; only as
  part of one search over all layers (plan 2.7).
- **Racing all eight variants** on a board the first heat completes: almost no gain for twice the time (plan 2.1).

## The search and its speed (2026-11-19 to 21)

- **The search held to a window round its connection** (`--cost window=1`): a fifth faster, somewhat worse on the
  mainboard (571 open per variant against 558; twice as many balls of U1 shut in). `rep/window.patch`.
- **Searches of a batch on idle cores; the search's heap in one array; batches of more than one connection**
  (`--cost batch=N`): no gain; a batch is one connection. `rep/share.patch`, `rep/grid-and-share.patch`
  (`notes/03-speed.md`).

## The repair and the drawing, before the ways out (2026-11-20 to 22)

- **A violation held against the connection instead of narrowing the gate**: fewer routed in 9 runs of the bench,
  more in none; the violation moves with the connection. `rep/shut/shut.patch`.
- **The drawing fixes B and D** (a disc for a via just beyond a side; the guard for a foreign wire's pad exit at
  the nearest corner): lose on top of the ways out (475 -> 505 open per variant). `rep/draw2.patch` with
  `rep/guard.json`.
- **The realizer's own repair of a violation** (a cut disc): measured, 109 violations left at 96, 10 drawings
  clean and 7 worse a round; a cut disc mostly asks for room that is not there.
- **Trace code for the drawing**: `rep/broke/trace.patch` (`-Dwe.trace.pass=true`, `-Dwe.trace.wire=N`), a tool.

## The BGA work (2026-11-21 to 23)

- **An open connection made between other pads of its two pieces**: no effect (a search runs along its own net's
  copper for next to nothing). `brk/retarget.patch`.
- **A plan's piece found again beside its own new vias**, instead of the plan refused: loses, with a crossing.
  `brk/commit-research.patch`.
- **Plane vias that prefer a place closing no passage**: mixed (four fewer on rings 1 and 2, two more on the
  level-shifter cells, a plane pad lost on both). `brk/planevias-open-passages.patch`.
- **Two end areas a net** (its narrowest pads, and the rest): costs BUS_5V_F a connection.
  `brk/two-end-areas.patch`. The right form came later: a row of pins is one pad, each group of end areas its own
  width (`Router.rows`, `Router.ends`).
- **The negotiation ripping a via's connection** with the wires of the gap the via makes over-full: loses on the
  bench (km11g-big fewer in 5 of 9, ulx3s fewer in 5). `brk/rip-vias.patch`.
- **The ways out on the far layer**: in the tree, off (`--breakout-back`); lose on the mainboard (KiCad 36 against
  33 open, 375 against 328 per variant).
- **An end narrowed only where another net's copper is near** (220eda2, reverted): a 2 mm trace leaving a small pad
  at an angle cuts the corner of the pad beside it. Done another way since 2026-12-25: `we.widen`, after the routing (T16).
- **Ways out drawn back where they fence the room in front of the next parts**: PocketBeagle walled 13 -> 1, but
  every variant worse over three seeds. `night/bo-only.patch` (`notes/07-night-2026-11-22.md`).
- **Pairs routed coupled, a first stage** (two nets side by side through the same gaps): on the 18 pair nets 6 of 9
  laid as one, on a 135-net part 3 of 9 and two connections fewer. Postponed by the user (T8). `pairs2/pairs2.patch`.

## Convergence: the negotiation and the repair (2026-11-23 to 27)

In the tree, off (`we.t1.*`, `we.t9.*`); all of them as one patch, `t1/night-t1-all.patch`
(`notes/07-night-2026-11-22.md`, "Morning report"):

- **Each negotiation round judged by its settle** (`judge`): worse on three subsets, slower.
- **A gate's excess ripped only; blockers only when nothing is over-full** (`ripExcess`, `blockers`): worse on the
  union subset.
- **A via keeping a wire's room from every corner** (`viaRoom`): `level` 29 -> 13, but the perturbed bench loses
  (km11g-big 225 -> 284).
- **The finder's bound, `-Dwe.x.deepen=4:60`** (T91's F2; out 2026-12-29, the user; never in `main`): the path finder's deepening stops at four times the first way's cost and sixty steps. Five whole mainboards
  against the baseline of 2026-12-28: no difference shown in the mean (+0.51 open a variant, standard error 1.16), 7 % less processor time, but the kept results worse on four seeds of five (KiCad 65 open summed
  for 43; the best of eight 10, 15, 15, 16, 11 for 12, 13, 10, 8, 6), because a run's variants come out closer together with it (spread 3.84 for 5.48); the unchanged baseline on seeds 5 to 9 gives 51, so the 65
  is not the seeds'. The patch (applies on 1be3140): `runs/day28/deepen/deepen-on-1be3140.patch`, the runs beside it; the journal of 2026-12-28, 22:40 and 23:55, and 2026-12-29, 04:25.
- **`-Dwe.x.repVias=none`** (a trial of 2026-12-29, never committed; worktree `~/git/routing/rr-repvias`): a repair round's settling with neither of its via passes (the via-removing pass, the planning again of the
  connections through vias). The tail a third shorter (seed 4 alone: 5525 s for 7939), and over the baseline's five seeds from the kept checkpoints 1.59 more open a variant (standard error 0.67), the best of eight
  60 summed for 49, KiCad 58 open for 43. The milder `replan` (only the via-removing pass left out): the entry below. Evidence: `runs/day29/repvias`, the journal of 2026-12-29,
  01:55 to 05:05.
- **`-Dwe.x.repVias=replan`** (the same trial; left off 2026-12-29, the user: "Yes, leave replan off."; never in `main`): a repair round's settling without the via-removing pass. By the agreed measure it
  passed on the baseline of 2026-12-29 (five seeds from the states after the negotiation: the tails' processor time 8.7 % less, the mean +0.45 open a variant at a standard error of 0.75, KiCad 44 open for 38, no
  error), and it is left off for what it does to the board that is kept: the average variant is the same and the best one is not (the best of eight 51 summed for 39; with the old baseline's five seeds 104 for 88,
  +1.6 a seed, 1.5 standard errors; KiCad 91 for 81). Every variant followed through the tail (`runs/day29/repvias2/course.py`): the repairs end with 14.6 open and 9.4 faults a variant for 13.5 and 7.1, the dropping
  evens that out; the control's two variants that repaired down to no fault at all (6 and 7 open) were the best boards of their seeds, and none of the 40 got there without the pass; six variants at 9 open or fewer
  and five at 24 or more for two and none. The likely reason, not proven: the pass takes vias out round by round (1 to 2 % fewer at the end), which is the room a repair's last faults need. **Only the best of a run
  is kept, so what narrows the spread at the same mean costs the kept board** (the finder's bound above went out for the same). The patches: `runs/day29/repvias/repvias-on-1be3140.patch`,
  `runs/day29/repvias2/repvias-on-rr-all.patch`; the runs `runs/day29/repvias2/runs` (chatelet `rr-perf/c-repvias2`); the journal of 2026-12-29, 04:20, 16:10 and 16:50.
- **The repair going back to its best round** (`bestRepair`): the bench loses on km11g-big (2026-11-22: 225 to 231 open summed, level by 2026-12-28's perturbed set). **With an exact score** (2026-12-28; what is open
  once the dropping has taken out all it takes: `-Dwe.t1.bestRepair=exact`, the patch `runs/day28/best/best-exact.patch` on 1be3140, not in the code): over the baseline's five mainboard seeds from their kept checkpoints
  the score is what the dropping leaves in 40 variants of 40, ten go back, and the end is -0.07 open a variant (standard error 0.26): nothing. The refining after the dropping gets more out of a late round's state
  than out of an earlier one that scored better (one variant: 25 open for 17). Evidence: `runs/day28/best` (`read.py`, `log.txt`), the journal of 2026-12-28, 21:35 and 22:25.
- **A via ripped that squeezes a wire alone on a gate for 3 rounds** (`squeeze`): the bench a little better, the
  mainboard over three seeds 321 against 317 per variant, a quarter slower.
- **The price cap at 100 and history 3x** (`cap`, `hist`): the negotiation ends with fewer open, the result does
  not follow. **Cap 1000 with stall 40** (2026-11-28): PocketBeagle settled -25 %, the mainboard no gain, 2.5 to 4
  times slower, out of memory at heat 8 (`notes/09-stock-taking.md`).

The drawing, the night of 2026-11-24 to 25 (`draw/night-draw-all.patch`, switches off; `notes/08-drawing.md` 8.3
to 8.11): **near discs, outline-neighbour discs, apex discs, `cutCap`, `cutRoom`, `portal`** (each worse: the pull
follows any disc it is given); **the gentle repair, the repair without blockers, ripped wires first in the repair**
(worse); **more repair rounds** (then no change); **no drawing repair** (much worse). **Withdrawal**
(`-Dwe.t1.withdraw`): a little better (293 against 317 per variant over three seeds), kept off by the user as
marginal.

The router's repair, the night of 2026-11-26 to 27 (`notes/08-drawing.md` section 11), out or without effect on
the mainboard: **neighbours ripped before violators** (`repRip=excess`), **violators routed first**
(`repOrder=viol`), **the blockers only of what the repair opened** (`repBlk=new`). **A repair that leaves alone what
was open before the drawing** (`repOld=skip`, 2026-12-01): PocketBeagle 122 against 123, `level` 29 against 16.

## Exactness, widths and the map (2026-11-28 to 12-03)

- **`--margin 0`**: D3-A 83 against 86 (8 lost to KiCad clearance errors 0.5 to 4 um short). **Outward buffers**:
  no gain. **Round corners only where two mitres close a passage**: no gain (`notes/09-stock-taking.md`).
- **Round corners everywhere** (`-Dwe.inflateRound=8 -Dwe.inflateRoundAll=true`, in the tree, off): with the
  turned polygon PCBWorld 105 either way (other boards fail), PocketBeagle 157 against 150 open per variant in four
  to five times the time. Kept out of the defaults and of `--fast` by the user.
- **The exact step and `exitEdge`** (`-Dwe.exact`, `-Dwe.exitEdge`, off): add nothing beside `padArcs`; the early
  form at 5 um is on.
- **A via's keep-off taken off the gates beyond its own spokes**: PocketBeagle 190 to 204 open per variant against
  35 to 46, PCBWorld 105 against 106. The fault it aimed at (0086) needs the width of the way through the triangle
  beside the via (T17). `t9/viareach.patch`.
- **A via site's vertices given the board's base** (`-Dwe.grownSites`, in the tree, off): the U1 subset 121 open
  per variant against 64.
- **`-Dwe.mitreLimit=1.0`** (every corner cut): the map half as large again, PCBWorld 108 with one lucky variant.
- **The ground ring joined apart** (`-Dwe.ringApart`, off): 0024's routes still run bar to bar.
- **The margin 0.003 on the mainboard** (`m30`, `m31`): 286 / 274 against 280 / 248 per variant, leaning worse.
- **`wideNarrow=1`** with the corner cut on the mainboard (`cw0..cw2`): not worse, no gain; on the perturbed bench
  nothing more or less routed. Still for the user to decide (T21).
- **The layer rule for planes** (`-Dwe.planes.dear=K`, off): on ulx3s a third less trace on In1.Cu, but the end no
  better and slower; the traces cut GND on In2.Cu instead. The night of 2026-12-03 has it once more.

## The price of a via (2026-12-05 to 08)

- **`-Dwe.viaPitches.late=K`** (the dear via of 170 pitches for the first K rounds of the main negotiation, then the
  default of 46; taken out 2026-12-08, the user: "Take it out"). Made for blinkSP1, which lost with the cheap via
  from the start (K 8: 12 of 36 variants complete, 1.17 open a variant, against 14 of 40 and 1.10 with the dear via).
  Under the default of 46: the mainboard undecided against plain 46 (`mb-n6-l0`, `-l1` against `mb-n7-d0`, `-d1`),
  Glasgow and blinkSP1 worse. The code (`CostParams.late`, `viaLate`, `VIA_LATE_ROUND`, `Router.Kept.viaLate`, the
  calls in `Router` and `Ripup`) is in git before the commit that takes it out (5deaa20). The bench check of the
  removal (`night8/bench.sh`, 2026-12-08): the nine bench boards' SES the same byte for byte.

## Differential pairs (2026-12-08 to 10)

- **`-Dwe.pairs.faceApart=K`** (of a pair's two ways, the one that turns no end towards another pair's end straight
  across goes first; made for J1603, where ETH_TRD1's end faced into the channel ETH_TRD3 needs; taken out
  2026-12-09, the user: "Yes, take it out"). With K 8, on the nine pairs alone (`face.sh`, `fc`/`fk`) and the J1604
  subset (`face2.sh`, `jp`/`jf`), seeds 0 to 2: the SES the same byte for byte; the way it put first was the one the
  router took first anyway. ETH_TRD3 at J1603 is laid by `pairs.neck` instead. The code (`FACE_APART`, `Nominal`,
  `nominals`, `facingOthers`, the reordering in `PairNets.join`) and `PairFaceTest`: in git at 1eb2bb9 to 8002e55,
  and `night8/face-apart.patch` (applied, it puts them back). The removal leaves the code as before 1eb2bb9 there.

- **`-Dwe.pairs.portUncrossed=true`** and **`-Dwe.pairs.portWay=true`** (two trials of 2026-12-10 for a port
  whose lead-in stays open, made for Glasgow's Z6, a pair twisted between its ends; both taken out the same
  evening). The first put a port's places whose two lead-ins, drawn straight from each pad to its port, do not
  cross before the others; the second also put places to which a pad has no way on the port's layer last
  (`wayIn`). On Glasgow's 29 pairs alone at the designers' sizes, seed 0 (`glown/gu` and `gw` against `gy`), both
  the same: Z6 laid whole, Z10's port moved to a place its lead-in cannot reach; 21 of 29 as pairs and 197
  routed in all three. Neither sign tells a working place beforehand (a ball with a dog-bone is reached from
  its via, not along the layer). The patches: `day10/port-uncrossed.patch` (12 lines in `PairNets.portOn`) and
  `day10/port-way.patch` (95 lines, `wayIn` too). What is left to try is by the outcome: a lead-in open after
  the routing, then another place (`notes/11-pairs.md`, 2026-12-10 19:15).

## The pairs and the ball arrays (2026-12-13)

- **The ways out laid before the pairs** (`-Dwe.pairs.waysFirst`, T8's last try): the other nets' ways out (and
  dog-bones) of the area arrays laid on the whole board first and kept clear by the pairs laid first, so that the
  pairs leave U8's balls their channels. Glasgow's stage 1, seed 0: 20 of 29 pairs laid against 22, with the
  dog-bones (Z11, Z14, Z4 lost) and without them (`stubs`: Z14 and Bank A's Vin lost), twice the time. Source:
  `day13/wf/PairsFirst.java.waysFirst`, `Router.java.waysFirst`; journal `11-pairs.md` 2026-12-13 20:50.

## The pairs at the ball arrays and at J6 (2026-12-16)

- **The other balls' ways out and dog-bones held as copper of no net in stage 1** (`-Dwe.pairs.reserve`): ulx3s
  stops after its pairs (USB_FPGA_D cannot leave its deep balls), Glasgow's stage 1 lays 23 but stops on 4 others.
  Too strong. `day16-reserve/reserve.patch`; `11-pairs.md` 2026-12-16 11:15.
- **The rescue for a connection walled in by the router's own vias** (`-Dwe.rescue.walled`): never fired on
  Glasgow's Z11 (it has a way; byte for byte the control). `day16-t8b/walled-debug.patch`.
- **T8b in stage 1: the pairs a rescue lifted laid again together** (`-Dwe.rescue.regroup=N`, also with the group
  growing by the pairs in the way): no J6 pair more on seeds 0 and 1; the pairs take turns. The crowding at J6
  comes from the price on the other nets' lines (at 0 a variant routes every pair on both seeds).
  `day16-t8b/regroup.patch` (with the trace `-Dwe.rescue.debug=NAME`); `11-pairs.md` 2026-12-16 18:45.
- **A price for going round the end of another row of a two-row part** (`-Dwe.pairs.rowEnd=N`, `plan.RowEnds`, a
  price on gates for one net in `PlanarMap`/`Search`): the J6 pairs alone at 8 vias are laid as the designers lay
  them (2 and 4 too little), but on the whole board few pairs went round an end without it, and stage 1 lays
  22, 22, 23 as without. The J6 pair is lost in the channel (a neighbour's via pair before its pins), which the
  fixed start in the channel (`-Dwe.pairs.channel`) answers. `day16-row/rowend.patch`, `RowEnds.java.trial`;
  `11-pairs.md` 2026-12-16 22:00. Its two-row detection stays, as `plan.PadRows`.

## A left-out pair routed loose while the pairs are laid (2026-12-17)

- **`-Dwe.pairs.leftLoose`**: a pair that cannot be laid as one (its ends far apart, more pads) routed as two loose
  nets in stage 1 instead of standing there as copper of no net, so that the pairs laid first leave it a way. Glasgow's
  ADC nets alone 1 open against 3, but the whole boards no gain: Glasgow KiCad 13, 20, 23 against 15, 22, 13, ulx3s 7, 5,
  7 against 6, 7, 6. Taken out on the user's word. `day17/leftLoose.patch`; `11-pairs.md` 2026-12-17 01:20. What shut in
  the ADC's A1 was then tried with `pairs.leavePads` (below), and is open still.

## What the pairs laid first shut in: two trials taken out (2026-12-19)

- **`-Dwe.pairs.leavePads`** (with `pairs.leaveWays`): a pad of no ball grid that the laid pairs leave no place for a
  via (a pin in a row before a large pad: Glasgow's U7, /ADC/A1 behind /ADC/A2) had the nearest such place kept free in
  the same rounds. Glasgow's pairs alone, seed 0: the three pins free, the balls of U8 shut in 12 to 3, the same 23
  pairs. The whole board, three seeds (2026-12-18, the jars of then): KiCad 13.0 open against 10.3 with `leaveWays`
  alone. Taken out on the user's word. `day19/leavePads.patch` (`plan.WaysLeft.shutPads` and its test);
  `11-pairs.md` 2026-12-17 10:00, 2026-12-18 11:40.
- **`-Dwe.keptNoBone`**: a ball whose net kept copper joins already (a pair laid first, a locked trace) got no way out
  and no dog-bone (Glasgow's U8: 17 second vias, 3 to 5 ways out; the mainboard's U1: 2 and 3). Alone on Glasgow no
  gain (19, 17, 14 against 19, 17, 12). On `leaveWays` + `boneOffMiddle`: **the mainboard, five seeds, KiCad 12, 16, 14,
  13, 13 against 11, 11, 14, 11, 11** (787 over the variants against 738), Glasgow 12, 8, 9 against 9, 5, 7, ulx3s, five
  seeds, 23 open in all either way (255 over the variants against 279: the one place it gained, and not in what is
  kept). Taken out on the user's word. `day19/keptNoBone.patch` (`Context.doneByKept`, the `done` nets of
  `Dogbone.place` and `Breakout.place`, the test); `11-pairs.md` 2026-12-18 22:45, 2026-12-19 04:55 and 08:00.

## The router's own vias give way at the end (T50, T10 in a narrow form; 2026-12-23)

- **`-Dwe.giveWay=planes|wires|all`**: each connection still open at the end in turn, what its diagnosis names in its way
  (plane vias first, then traces with their vias) taken off, all else kept as locked copper, that part routed again, kept
  if fewer are open. rp2040-devboard KiCad 7 to 5 open, three other bench boards nothing; **CPArti, one routing: `planes` 0
  of 26 tries, 62 open as without, 67 minutes; `all` 1 of 45, 61 open, 130 minutes.** The via named is seldom all that is in
  the way. Glasgow and the mainboard (at most 1 to 3 a run by the count) not tried. Taken out on the user's word.
  `day23/giveWay.patch` (`GiveWay`, its tests, the docs); `18-review-3.md` 2026-12-23 11:25 on.

## Each pad an end area of its own width (T66; 2026-12-25)

- **`-Dwe.ends.own`**: a small pad no longer narrowed the way to its wide neighbours, nor every plane join of its net; a net that would have more open
  so kept the common width. Three whole mainboards: the main paths narrower than their room 50 to 32, where `we.widen` (T16) makes them 0 after the
  routing; 35 open in KiCad against 30; the fingers to F1 25.8 mOhm where 29.9, with T16 and T4 27.0. What speaks for it: it keeps the room during the
  routing, `we.widen` takes what is left; no board has shown that need. Taken out on the user's word. Commit 71fcea6 has it whole, `runs/day25/t66/endsOwn.patch`
  against 50f5012; `18-review-3.md` 2026-12-25.

## A turned pad measured across itself (T78's second step; 2026-12-25)

- **`-Dwe.ends.turned`**: when the ends are narrowed, a pad that stands at an angle counted as wide as it is across, not as its upright box (a 0.2 mm pin at 45 degrees is 0.78 mm by its box and gets no
  end area). Of the boards here it touches only the two rp2040-devboards, whose U1 then gets one shared end area for 43 nets at 0.185 mm. Nine perturbed runs each, with `we.ends.shared`: rp2040-devboard 7 open to 9
  (none better, seven worse), rp2040-devboard-locked 6 to 8 (nine of nine worse). Why: with the ends at 0.185 mm no pad of U1 counts as shut in, so `neckShut` no longer necks everything inside the courtyard
  to 0.16 mm, and the room under the chip is lost. Never committed; `runs/t78/keep/t78-with-turned.patch` in the worktree `rr-t78` (the whole of T78 with it, against 15dcd23); the runs `runs/t78/chatelet/dev-off`,
  `dev-turned`; `18-review-3.md` 2026-12-25, 17:35.

## The next node's rows of the map read ahead in the search (T72; 2026-12-27)
- **The search's heap as one array, three values to an entry** (an experiment, no switch in `main`): the heap's estimate, cost and node side by side in one array of doubles in place of `heapF`, `heapG` and `heapN`; the same order of
  taking off, the search's tests pass. Slower: sixteen mainboard variants at once on pere +2.1 % (seven of eight variants), on chatelet +3.4 % (two variants read). The sinking and rising compare estimates only, and those lie
  closer in an array of their own. Patch: `runs/day27/x-heap3.patch`; the journal of 2026-12-27, 17:35.

- **A gate's four values as one row for the search** (an experiment, no switch in `main`): `cap`, `load`, `hist` and `count` of a gate copied side by side into one array of the state, which the search read in place of the four, the copy
  kept at each of the sixteen places that write them and checked against the arrays by the search where assertions are on; no result changes. One lone mainboard variant on pere's fast cores: 370.0 s with it, 365.5 s without (two
  passes). Sixteen variants at once: with it and the half-edge's record 461 s a variant against 476 s (3.2 % less), and the record alone 3.6 % less than the head: nothing is left for the row beyond the timings' own spread of about 1 %. Taken out for what it costs: a write of one of the four that forgets the
  copy is a wrong price in a search, and only the tests' assertions would say so. Making the row the only place the four live would end that, and is some forty writes and every reader for the same 2 %. Never committed;
  `runs/day27/b-rowtr.patch` (both layouts, against 3617e61), the runs `runs/day27/ab-row`, `ab8-rowtr`, `ab8-tr`, in the worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`; `20-days-from-2026-12-26.md`, 2026-12-27, 15:25.
- **A read made one step early** (an experiment, no switch in `main`): the counters say the search waits for memory when it takes a node, at the first read of that node's rows of the map's tables (`Kernel.astar`, 27 % of the reads that go past
  the last cache). After a node is taken off the heap the next one stands at the heap's top, so its rows (`tr`, `trN`, `count`) were read there, for the wait to overlap with the work on the node taken; no result changes. One lone mainboard
  variant each, side by side on pere's fast cores, the main negotiation's rounds 0 to 15 (`speed/ab.sh`): 374 s with it, 370 s without; reads past the last cache 0.39 a 1000 instructions with it, 0.35 without; the share of the capacity that
  waits for memory 40 % and 37 %. **One pass only** (the second was stopped to give the user the fast cores back), with nine other threads busy on the machine: enough to say it is no clear gain, not that it could never be one. Never
  committed; `runs/day27/x-ahead.patch` (against `Kernel.java` with the heap's change), the runs `runs/day27/ab-ahead`, in the worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`; `20-days-from-2026-12-26.md`, 2026-12-27.

## The search's test of a via's room made to foresee the site (T94's second trial) and the pad arrival (T91; 2026-12-27 and 28)

- **`-Dwe.x.viaSpokes`** (a trial, never committed): on the mainboard every one of a variant's 5168 refusals "no room beside the via" was at a point the search's own test (`Kernel.roomy`) had passed; in 44 % the corner's
  obstacle was nearer than the corner itself, in 42 % the gate was one made by a flip of the site's making. The trial made the test foresee both: each corner's distance taken to the two stretches of outline beside it, and for each
  edge of the triangle that the site would flip, the gate to the corner beyond. One variant of km11g-big: the refusals 3025 without, 1367 with `we.x.viaKeeps` alone, 638 with this; stm32h7 no gain. **The perturbed bench said no**:
  more routed / same / fewer 11 / 80 / 17 against off and 8 / 84 / 16 against `we.x.viaKeeps` alone (rp2040-devboard-locked 60 open over the nine for 53, ulx3s 70 for 62, km11g-big one open where none). A stricter test
  refuses points that the commit would have taken after all. Patch: `runs/day27/finder/whole-tree-with-all-trials-0210.patch` (the tree with every trial of that night, against 4ecf76d; the parts are `Kernel.Spokes`,
  `Sites.spokes`, `Paths.X_VIA_SPOKES`), the runs `runs/day27/perturb-sp`, `runs/day27/finder/perturb-compare-viaspokes.txt`, `spokes-*.txt`, in the worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`;
  `20-days-from-2026-12-26.md`, 2026-12-27, 23:45 and 2026-12-28, 00:47.
- **`-Dwe.x.padArrival`** (T91; a trial, never committed): the search's arrival at a pad of the net it starts from. Three whole mainboards at heat 8 (chatelet, seeds 0, 3, 4; the baseline in brackets): KiCad 7 (7), 9 (3),
  10 (9) open; over the 24 variants 139, 145, 153 (437 for 401). No gain, so nothing was built on top of it. Patch: `runs/day27/x-t91.patch` (against 4ecf76d), the runs on chatelet `~/git/routing/rr-perf/c-heat8/runs/t91`;
  `20-days-from-2026-12-26.md`, 2026-12-28, 00:47.


## The triangles where no via may be passed by in the search for via points (T72; 2026-12-28)

- **What:** `Kernel.viaPoints` tries five points in every triangle a search reached; on the benchmark mainboard two thirds of the points fall where no via may be and 42 % of the triangles have no legal point at all
  (counted over a whole lone variant). With a table of sums over the grid of legal cells, a triangle whose box covers no legal cell was passed by before its three roots and five points were worked out: speed only, the
  same bytes on the twelve bench boards.
- **Measured:** a lone variant, seed 0, with and without, each plain and with large pages (`runs/day27/thp`): instructions +0.4 % with it both times; cycles not less. The routine is a tenth of the profile, but that
  tenth is in the points that pass (their room test, the vias near them, the reads of the corners); the skip's own divisions and reads for every triangle cost what it spares for the 42 %.
- **Out** at 07:41. Patch of the tree with it: `runs/day27/x-whole-tree-0742-with-skip.patch` (worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`, not in git); the counting jar's source `runs/day27/vpcount-src`.
  The journal, 2026-12-28, 06:02 and 07:42.

## A shorter main negotiation, and the via-removing limit in the repairs only (T72; 2026-12-28)

- **`-Dwe.x.stall=4`** (a trial, never committed): the main routing's negotiation stopped after four rounds without a better state where `we.neg.stall` says eight (the pairs laid first and the repairs kept theirs). Read
  from the rounds of the baseline's forty variants it should have saved 8 % of a run. A lone mainboard variant took 2.8 % more instructions with it and routed eight fewer; three whole mainboards (seeds 0, 3, 4) left 461
  open over their variants for 401, KiCad 33 for 19, in no less time: the settling and the repairs work longer from the worse state and do not make it up.
- **`-Dwe.x.unvia=1:4:repairs`** (a trial, never committed): the limit of `we.x.unvia` only in the settlings of the repairs after the drawing. A lone variant took the same instructions to a hundredth of a percent: the
  gain of `we.x.unvia=1:4` is all in the first settling. No mainboard was run for it.
- Patch of the tree with both: `runs/day27/x-tree-with-stall-and-repairs-0905.patch` (against 4ecf76d; worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`, not in git); the runs `runs/day27/lone9-s0` and on
  chatelet `~/git/routing/rr-perf/c-heat8/runs/stall4`. The journal, 2026-12-28, 06:52, 08:35 and 09:05.

## The exact via-point test's cells in flat arrays (T72, T63's check; 2026-12-29)

- **What:** `Legal.stands` (`we.viaPoints.exact`) asks, for a via point in a grid cell an outline passes through, the cell's slot and then by region a byte and an array of the outline's pieces, kept as arrays of
  arrays. By instruction it is 11.4 % of the negotiation's cycles and 13.5 % of its last-cache misses on the mainboard. Tried: the cells' entries in one `int[]` and the pieces in one `double[]`, a region that holds
  every point of the cell left out; the same answers by construction.
- **Result:** the same bytes (five bench boards the reference's; a lone mainboard variant to the first drawing the same session), and **no gain: 13.118 for 13.086 x 10^12 instructions, 7.357 for 7.356 x 10^12 cycles,
  44.0 for 44.2 x 10^9 last-cache misses.** So what costs is not the walk through a cell's lists but the first read by cell, a point at a scattered place in a grid that is a net's own: the same read whatever
  lies behind it. What would spare it is the answer kept by triangle and net (as T94's room check keeps its own), a design with its own proof, parked with the single-run work (the user, 2026-12-29).
- Patch: `runs/day29/t63/legal-flat-no-gain.patch` (against 7372a4d; worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`, not in git); the runs `runs/day29/t63/perf` (the lines), `bench-flat5`, `main1`, `flat1`.
  The journal, 2026-12-29, 18:33, 18:35 and 19:10.

## The seed made to turn the search weighting, so that two seeds repeat no variant (T72, testing; 2026-12-29)

- **What:** a seed reaches the routing only through the draws of the selection, and two seeds sometimes end alike: a five-seed mainboard set has 1 or 2 of its 32 to 40 variants twice (four sets counted),
  computed twice and counted once by `tools/trial_read.py`. Tried: seed N routes the board's own routing at 1 + (N modulo 64) x 0.0001 of the weighting (`Router.seedTurn`, in the raced variant and in the lone
  run; the pairs laid alone not turned).
- **Result:** harmless at seed 0 (the twelve bench boards the reference's bytes on 7372a4d's source, 0b55a1e and dc79f43; the suite; the slow go-on tests at seed 4), and **too small to do its work**: on the
  mainboard from the baseline's pairs, at seed 1 (x 1.0001) 2 of 8 variants are other routings and variant 6 stays seed 0's, at seed 4 (x 1.0004) 5 of 8. A step that leaves under one variant in a hundred is
  about 0.2 % a seed (reckoned from those two points, not run), 2 % over ten seeds: the seeds of a set would differ in the setting as well as in the draw, and seeds 1 and up of every baseline would be run anew.
- **Out** (the user, 2026-12-29: "Leave it out"; the router session of the same mind): the gain is a fortieth of a set's standard error.
- **What not to conclude from a lone run:** a weighting given on the command line (`--cost h_weight`) reaches more searches than a variant's own does, so a lone run cannot stand for a variant other than 0,
  and the first showings here (a change at 1.50015 for 1.5) said too much. A showing of a variant is a race, with the pairs of a whole run (`--pairs-from`: `-Dwe.stopAt=drawn` ends the pairs' routings too).
- Patch: `runs/day29/seeds/seed-turn.patch` (against 7372a4d, applies clean on dc79f43; worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`, not in git); the runs `runs/day29/seeds` (`bench`, `bench2`,
  `bench3`, `lone`, `stopat`) and on chatelet `rr-perf/c-stage/runs/main3`, `seed3`. The journal, 2026-12-29, 18:41 to 21:44.

## A part of the mainboard routed alone, as a quicker test (T72, testing; 2026-12-29)

- **What:** only the nets with a pin on the FPGA (U1: 375 of the 1243 connections, which hold 56 % of the open connections over the baseline's 40 variants; with J1603's 432 and 68 %), by `bench.RouteSome`
  with the plane pads' vias, heat 8; the other nets' pads stand as obstacles, their traces are absent.
- **Result** (one seed, eight variants a part, pere): 45 % and 54 % of a whole race's computing, the whole board's memory, and 3.75 and 4.75 open a variant where the whole board leaves 7.9 on U1's nets
  alone: the part shows 2.6 to 2.8 open connections per 1000 s of computing, the whole board 4.5. A loss before the question whether it predicts the mainboard; not calibrated.
- **Why:** the hard zone is the slow zone, and half of what makes it hard is the traces of the nets left out.
- **Not tried:** the other nets' traces as fixed copper from a routed baseline.
- Evidence: `runs/day29/zone` (`where.py`, `density.py`, `sub.sh`, `u1-s0`, `u1j-s0`; worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`, not in git). The journal, 2026-12-29, 22:36 and the entry after.

## The pairs (2026-12-30)

- **The plane vias moved before a neck or a turn is tried** (T68, `we.pairs.viasFirst`): ETH_TRD2 is laid at once and at full width, but the lack of room at the jack goes on to ETH_TRD1 and ETH_TRD3; more narrow trace with it alone, with `cleanup` and with all three of T68's switches
  (57.7, 33.3 and 20.9 mm for 53.5, 27.7 and 13.0). `rr-t68b/runs/viasFirst.patch`; the journal, 2026-12-30, 10:00.

## The search's way through one gate twice (2026-12-27 to 30)

- **`we.x.readable=true`** (T93): it took the next route that could be read and left the search as it was. On the mainboard 13 % more open over the variants (2026-12-28). Taken out for `we.gateOnce`, which
  mends the search itself. The journal, 2026-12-27 and 28; `~/git/routing/rr-1/runs/day30/t91-t93/findings.md`, H2.
- **`we.pairs.makeWay`** (T60, 2026-12-30): a laid pair crossed by 8 lines or more laid again by itself: nothing better for the worst of them, the others stand in the way. `archive/t60/makeWay.patch`.

## Tries of the settling left out where nothing they read has changed (T72, 2026-12-30)

- **What:** each repair round settles the whole board again (`Ripup.settle`: 63 % of what follows the first drawing), though it moved a few wires. A try (a connection planned again, a detour or a via undone) that failed would be left
  out when nothing in the cells its searches reached has changed since. Only counted, nothing skipped (`-Dwe.again` of the patch).
- **Result** (one mainboard variant from its settling, the laptop): of 306 s of tries before the repairs 7 s could have gone, of 150 s in the first round 7, of 113 in the second 25, of 301 in the third 43 (that one short of memory, its times not to be
  trusted); and in the third 3 tries came out otherwise than foretold.
- **Why:** a search that finds nothing reaches much of the board, so hardly any stands where nothing has changed (of 736 vias tried again in the second round none); and the passes keep moving wires: 100 to 700 connections planned again are kept each round.
- `archive/t72/again.patch`, `again-counts.txt`.
- **A try of `untangle` or `unvia` ended as soon as it has more copper than it may** (the same day; only timed): of `untangle`'s 88 s before the repairs 3.1 come after that point, of its 10 to 20 s a round about 1, of `unvia`'s nothing; and 6 of some 700 were
  kept in spite of it (a wire put back can be less than its straight line by what the last measure counts). The wires that go back are few, and the time is in the first of them. `archive/t72/doom.patch`.
- **The ground vias moved out while the pairs are laid** (T103, 2026-12-31, `-Dwe.pairs.fence`): a via that leaves a gap a pair nearly fits in went up to 0.6 mm farther out along its stub. cm5io laid 20 of 32 pairs for 19, no more than another laying gives: the vias are not what holds the pairs back, `we.pairs.rowsTwoByTwo` was. `archive/t103/fence.patch`.

## The connections that come back open (T107, the session `rr-helper`; 2026-12-31 and 2027-01-01)

Every figure against five whole mainboards of the `main` of the day (309 open over the 40 variants, KiCad 15 open over the five kept boards) unless said. The evidence is not in git: `~/git/routing/rr-1/runs/day30/t91-t93/findings.md`, the sections named, with the runs in `t107/` beside it; the code of all of them is `t107/t107-trials-on-44b250f.patch` there.

- **Narrowing three times as far round a small part's pad** (`we.x.endsFar=3`): its targets fall (R26-1 open in 6 of 40 for 12, R1401-2 in 0 for 6), and three connections that were never open now are, without a way: +2.02 open a variant (standard error 0.74), KiCad 15 to 27. H7z9.
- **A rescue that lifts more traces** (`we.x.rescueDeep=4`, `rescueMost=24`; three seeds from their settle states): 22 fewer open after the settling over 24 variants, 25 more faults after the last repair, and at the end level (-0.08 a variant, standard error 0.63). What it puts in, it puts in where the gates say there is room and the drawing does not hold it. H7z6, H7z7.
- **Twelve repair rounds for eight** (`we.t1.drcRounds=12`): half a connection a variant fewer, the kept boards no better (KiCad 15 to 18), ten minutes a run more. Sixteen (three seeds): a few variants repair to the end, most stand still on the same faults. H7z11, H7z13.
- **A middle between four balls taken wherever it is nearer than the rays' place** (the wider form of `we.planes.arraySites`): ulx3s over its perturbed set 71 open for 52 (+2.1 a run, standard error 0.9). The form that is in takes a middle only for a pad the rays find no place for. H7z16.
- **A trace pushed off the point where its wide neighbour leaves its narrowing area** (`we.x.cutWiden`; five tails): it ends the faults it was made for (/power/EXT_PRESENT beside /power/EXT_5V, 17 before the drop to none, open in 0 of 40 variants for 6) and the boards are no better: +0.50 open a variant (standard error 0.46), KiCad 15 to 21. H7z18.
- **A plane via put where it leaves the exit of every way out open** (`we.x.fanoutExit`): SB15 at U1-M2 open in 0 of 40 variants for 23, so the pocket there is that connection's whole cause; but two vias moved the same way on the right side of U1 stand in the lane along the array's edge, and the ways out beside them are open in 39 for 12: level (309 and 308), KiCad 15 to 19. ulx3s, the one bench board it changes, over 18 perturbed pairs +1.0 open a run (standard error 0.67). The mend is in the drawing (T113). H7z20, H7z22.
- **A plane pad left joined to the pad beside it before the routing** (the first form of `we.planes.joinBeside`, in the fan-out's first pass): over nine perturbed runs a board better on two boards (hdd-synth, open at the median 10 to 6; esp32-s3-single-motor 63 to 62) and worse on the-eagle in six of nine (3 to 4: the stub at C213-2 is copper in its neighbourhood's way), and it changed two bench boards. The form that is kept joins after the routing only, a pad still open. H7z51 to H7z55.
- **A plane via placed again, before the routing, where it shuts in the pad beside it** (`we.planes.openPads`, T83 on the board collection's small boards; four builds, the last moving one via at a time; nine perturbed runs a board): better on aems in 9 of 9 (24 open to 22), worse on sunsprouthub in 6 of 9 (27 to 29) and on smartclock in 9 of 9 (a board routed whole gets one open), level on three. The map's test for "shut in" (under 64 triangles within reach) has 19 of smartclock's 118 ends shut in though all are routed, and a via moved off one pad stands in a way elsewhere (usb-c-pd-trigger: worse in 8 of 9 with the freed connection itself taken out). The late form (after the routing, for a connection open and walled in with a plane via named, that via placed again and put back if it did not help) can only gain, about five connections over the collection's 79 at the most; not built. Journal, 2027-01-01, 22:45; H7z56.
- **A plane via taken out after the routing for the connection it is in the way of, and placed again** (`we.lastTry.planeVia`, T83's late form, in `LastTry`; 2027-01-02): for a connection still open whose diagnosis names a plane via, that via and its stub out, the connection laid beside the finished copper, the pad's via placed again among the copper as it then is, kept only if the pad has its via again and the last check has nothing new. On the 23 small boards with such connections (107 of them) it keeps none: a via with one stub of its own could be taken out for 29; 21 are not laid without it either; 8 are laid and leave the pad with no place for its via, also where the join to the pad beside it is allowed. The via stands where it does because the pad has no other place, or the connection has more in its way. Branch `t107-late-via` (58f52ff, not merged); evidence `~/git/routing/rr-1/runs/day30/t91-t93/findings.md` H7z58, `t107/shut/late`; journal 2027-01-02, 01:00.
- **The ways out of the pins beside a plane pin held free while the plane vias are placed** (`we.planes.rowExits`, T83's third form; branch `t107-row-exits`, a trial, off): each neighbour's trace from its outer end on, two via diameters long, as copper the via keeps clear of. Nine perturbed runs of sixteen small boards (nine tenths done): better on courant, tiny-gpu, aems, esp32-s3 and airgrep, worse on ap3000, voxsense and lora-gps-tracker, eight level, 1169 open to 1171 over all paired runs. On lora the case it was made for is laid and the pin between two plane pins is walled in by their vias past the end of its held way. Not out for good: mended since (a second turn without the ways), and with T119's mend of the openings 200 open to 188 on the 82 small boards once (T83). Journal 2027-01-02, 04:40; H7z60.

## The check's allowance at the rule (2027-01-02, T119)

- **A trace up to 0.4 um short of the rule accepted by the router's own check** (`we.atRule.slack`; KiCad objects at 0.52): forgiven while the board is drawn, it cost hdd-synth three connections (the drawing's
  rounds are told less and end elsewhere); forgiven on the finished drawing only, level (568 open for 570 over fourteen small boards, five seeds, no error). Branch `t119-allowance` (e03c81f);
  the journal, 2027-01-02, 12:58.
