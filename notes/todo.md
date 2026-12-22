# To do

The numbered list, agreed with the user; the only copy. A new item takes the next free number; a done or dropped
item keeps its number, marked so, and no number is used twice. **Next free: T42.** Each item says what it is,
where it stands and what is next; the journal has the evidence (the first full write-ups of T6, T7, T8 and T12 to
T15 are in `notes/06-todo.md`, the plans behind T9 in `notes/02-plans.md`).

## Order

Agreed with the user on 2026-12-12 ("Yes"), changed 2026-12-13 (the pairs' summary: "Yes, and let's mark the
others as postponed/parked"); change it here when the order changes.

1. **T7**, a connection necked along its way (the phase from 2026-12-15; **paused the same day** while the user
   looks at the mainboard's narrow runs; the principles so far in `decisions.md`). It is also most of what T9's
   census left (the width family).
2. **T9 with T1** (the phase 2026-12-13 to 15): the drawing adds a quarter of the final open and as much of the
   spread between runs; cleaning the first drawing did not carry to the end. Left: the repair's part (what turns a
   violation into an open connection), not studied.
3. **T26 and T17**, Glasgow's long ways round and its via sites.
4. The rest as they come up. "Later" items (T3, T4, T12, T14, T15, T36); T37 next, 2026-12-19 (the user); then a look at T38 (done 2026-12-22), T39, T40 (done) and perhaps T41 (the user, 2026-12-19; the order among them not set); and "only if needed" (T16) after that;
   T34 later (the user, 2026-12-15); T10, T8b and T23 parked; in T8 Glasgow's J6, `pairs.neck`, Bank C's Vin and a sweep of the price parked.

## Open

- **T1. Results that do not jump between runs.** The mainboard's kept result moves 27 to 42 open (KiCad) and the
  variant sum by about 25 between seeds. First cause found and fixed (6167085, `TopoState.ownPadEdge`); six
  further changes to the negotiation and repair were out (`tried.md`). The drawing and its repair add a quarter of
  the final open and as much spread: **T1 now goes through T9.** Judge negotiation changes by the settled count
  (`stats.race[i].stages`).
- **T2. A cleanup pass** (2026-11-23): straighten traces that meander where a straight line would do, and take out
  vias a trace no longer needs. See what `Slide` and `redundant` do first. Kin of T26.
- **T3. Later: `Stitch`'s count by equal copper cross-section**: trace width x thickness against pi x drill x
  plating, from the stackup.
- **T4. Later: a stitching pass for planes**: a pad of a wide class joined to its plane by as many vias as its width
  asks.
- **T5. C54 and the power FETs (EXT_5V)** on the mainboard: a copper plane there looks out of place, the
  high-current line is narrow in places. Not looked at.
- **T6. Every signal ball of a ball-grid part leaves its footprint.** Escape (3b6cbcf) and the ways out (0d8b3b0)
  done; rings 1 to 3 of U1 all leave. Open for other boards: ulx3s's balls once the channels opened.
- **T7. Width gives way on branches, not on the trunk.** Narrow ends done (`Router.ends`, `pinched`, `squeezed`,
  `endZone`, rows and end groups, `endsAlways`, `viaWideEnd`, `neckShut`). **Not built: a connection to one
  component necked along its way** where its class's width does not fit (0086's C1-1 -> U1-4, the mainboard's
  MPU_3V3). Next in the width family. **The current phase since 2026-12-15.** The condition (the user,
  2026-12-15): "narrowing can be done but the result needs to be electrically safe; we should ensure we agree on
  the definition for that": the definition first (`decisions.md`). Cases from T9's census (`16-drawing.md`,
  2026-12-14): U10's EXT_IN (the count takes it narrow, the drawing wide; the gates do not hold the three traces at
  the rules' widths and spacings), the wide nets beside their own end pads (U1601-2, C44-2, C55-2), MPU_3V3 among
  the rule breaks left at the end. 2026-12-15 (`17-necking.md`): 0086 is no T7 case any more (its open are the vias'; the
  reference routes at full width); the mainboard's wide nets leave about 1.4 open a seed (MPU_3V3, +1V8); the
  designer narrows MPU_3V3 and +1V8 far beyond the agreed rules (runs of 25 to 49 mm at 0.2, no zone): asked. Then
  `tools/narrow_check.py` judged the mainboard's narrow runs against the draft: about three quarters allowed;
  refused MPU_3V3's whole rail (169 mm), the level shifters' VCC stubs (74 mm), small capacitors far from a
  narrow pin (19 mm), loops (20 mm). **Paused**: the user looks at the mainboard first (it need not be right).
  The principles so far (`decisions.md`): a small IC's supply pin narrow by one stub to that pin only, never a
  narrow trace feeding several; FETs draw much; in doubt, leave it open and report it. Still to check: J2-2
  beyond the level shifters' pin 1 (fed through those stubs, or a fault of the tool's graph).
- **T8. Differential pairs routed as pairs. Closed 2026-12-13; the default since 2026-12-16** (the user, "Yes": the mainboard's pairs cost
  nothing measurable, 18.0 open against the designers' locked 19.0; on Glasgow they cost about 8 open at U8,
  which stays; the last try failed, `tried.md`; J6, the neck, the price sweep, Bank C's Vin and T8b parked).
  **2026-12-16/17 (the user: "Focus on finishing pairs as best as we can, after that we can work on what pairs
  broke"):** done: `pairs.channel`, `outward`, `portLeads`, `moveVias` the default since 2026-12-17 (the mainboard KiCad
  14.2 to 12.2 open, Glasgow's 23 pairs laid on every seed, CPArti's USB pair laid); `leftLoose` taken out (`tried.md`).
  "What pairs broke": `pairs.leaveWays` and `boneOffMiddle` the default since 2026-12-19 (Glasgow KiCad 16.7 to 7.0 open);
  `pairs.leavePads` and `keptNoBone` taken out (`tried.md`).
  Left out still: Glasgow's A1, A4 (ends 9.9 mm apart; `portApart` tried, no), ulx3s's FPDI_D1/CLK (the designers route
  them loose too).
  Was: **The current phase (the user, 2026-12-03; the goal of the coming
  period, 2026-12-10: pairs laid acceptably first, then T8b).** Recognised and reported
  (0946b42); measured against the designers' boards (ours 5 to 19 % at the gap, theirs 44 to 78 %); a first
  coupled stage not merged (`pairs2.patch`, stale: to be ported). Plan, test boards and questions:
  `11-pairs.md`. Done since: steps 1 to 5 (laid as one wide net, vias in pairs, fan-in, ports, the skew by
  round meanders), the last copper check (`pairs.check`, as KiCad measures: copper in areas, circles).
  Mainboard's pairs alone 36/39, 8 of 9 (2026-12-06). 2026-12-07: `pairs.again` (`.passes`), `boneFirst`,
  `viaAhead`: the corner at U8 back to 3 open, the mainboard's pairs alone all nine. **On whole boards the pairs
  lose to the other nets** (2026-12-08: the mainboard 5 of 9 laid and KiCad 19 against 15; Glasgow none laid, 45
  against 24; `state.md`). Glasgow with `pairs.loose` as well: not a gain (2026-12-08 night, KiCad 30 open against 19). **`pairs.neck`**
  lays ETH_TRD3 on every seed and four more pairs over five, but costs 2 connections a seed, **all of them plain
  nets at U1** (2026-12-09, `11-pairs.md`: with an end at U1 33 open against 15 over five runs; elsewhere none
  lost). Without the neck in `NECK_U1` (a scratch property, the night of 2026-12-09) the board counts are those of
  no neck and ETH_TRD3 stays laid. **Decided 2026-12-11:** no default by an area's name; the neck is built into
  T8's pairs stage as a neck only where a pair needs it to reach its pads (full width tried first), judged
  there by the crossing measure, then whole seeds.
  **2026-12-10, the design (the user, `decisions.md`):** pairs first on the nearly empty board; a pair that
  cannot be laid ends the run with a message that says which, where and why (a switch turns that off), the
  pairs that worked going back to KiCad; a pair too short to be laid as one is routed as two nets and the run
  still fails; a laid pair may be moved but never left open. The locked form is measured first (the night of
  2026-12-10). Built that evening: the warning before any routing for pairs wider than the balls they start
  among stand apart (`plan.PairFit`), the pair's width and gap from the command line (`--pair WIDTH GAP`).
  Steps 1 to 3 done (b1df3b8, 88ad75b: the two stages, the stop and its message). **Step 4, where the pairs lie
  (e8dd211, 0f9d10f):** the crossing measure in stage 1's line (`plan.OtherLines`); the trial
  `-Dwe.pairs.others=W`; the meander's low bump; `boneFirst` / `viaAhead` default with pairs; the neck only where
  needed (`pairs.neckNeeded`, on with `pairs.alone`). The whole mainboard at price 10, five seeds (the night of
  2026-12-12): KiCad 18.0 open, all nine laid, coupled 94 %; `pairs.neck` 19.6, stays a trial (2026-12-13:
  `viaAhead` took its gain at J1603, its cost at U1 is left). **Step 4 settled 2026-12-13:** at price 0 the
  whole mainboard is worse on every seed (28.8 against 18.0), so 10 is the default; no other price is run (the
  user). **Glasgow whole with the pairs stage** (`glasgow-n14-t0`, seed 0): 22 of 29 as pairs, KiCad 18 open
  against 3 without pairs and 10 with the designers' locked; the cost is **at U8, not J6**: 76 of U8's 88 ways out
  laid against 88 of 88 without pairs, some 10 of the open U8's balls walled in. **The last try failed** (2026-12-13
  21:00): the ways out of a ball array laid before the pairs, the pairs laid round them: stage 1 lays 20 of 29
  against 22, with the dog-bones kept clear or not (`tried.md`). **Parked 2026-12-13 (the user):** J6 as a group (no open connection there),
  `pairs.neck` (19.6 against 18.0), a sweep of the price, Bank C's Vin (below), T8b. PCIE_REFCLK's "via pair 8 mm apart" (explained 2026-12-12: without `boneFirst` its port is on F.Cu while its
  balls are reached on B.Cu, so each lead takes a via of its own; with `boneFirst` coupled 80 % against 36 %). Known and open: a lead-in of a
  fanned-in end laid in front of another end's way out (Glasgow's Z10 before `pairs.wayOn`); **a pair
  twisted between its ends** (Glasgow's Z6): **mended 2026-12-13 by `pairs.turnNeeded`** (the turn only for a
  pair not laid without it: Z6 and Z10 laid on F.Cu as the designers', all 16 FPGA pairs, 22 of 29; with it, the
  via hole fix `holesMoved`; committed f465afb). Before: the trial `pairs.turn` (off, 2026-12-10) turns one lead round
  the other's pad at a fanned-in end; Z6 and Z10 laid whole, but Z11, Z9, Z8 then open on the 29 pairs alone
  (`notes/11-pairs.md` 22:20). With the pairs first (2026-12-12, `day12/z6`): the same, Z6 and Vin laid,
  Z13 and Z1 lost between J6-30/31 and J6-MP, 565 s against 222. The designers (`11-pairs.md`
  2026-12-12 20:35): pairs to J6's near column on F.Cu, to its far column on In2 under the near column and
  up by a via pair in the channel; ours try the far column round the connector's ends. Why (2026-12-13): not the via
  price (Z1 alone goes round the end with no via at 46 and at 10 pitches); stage 1 lays one pair at a time, the
  pairs near an end take the room round it, and nothing sees the group at one connector. Whether it costs the
  rest is not measured (Glasgow whole with the pairs stage, `pairs.stop=false`). Vin of Glasgow's banks A and C: "P and N would cross at an end";
  **Bank C's Vin parked** (the user, 2026-12-13): U58's end faces into the part, the outward end (the designers')
  has no port place by the board's edge; the other way first with the port allowed 1 mm behind lays it as the
  designers' but its leads loop (skew 4.7 mm); one pair, an ADC input with a capacitor across, and the run stops
  naming it (`11-pairs.md` 2026-12-13 12:35).
- **T8b. A negotiation in which a pair is changed only if it reconnects properly.** Un-parked 2026-12-16 (the user, for
  Glasgow's J6); its stage-1 form (the lifted pairs laid again together) gave nothing, the crowding at J6 is the
  line price's (`tried.md`, `11-pairs.md` 2026-12-16 18:45); the stage-2 form (balls walled in by locked pairs:
  ulx3s, Glasgow's U8) not begun. Before: **Parked** (the user,
  2026-12-13: the expected gain, mainboard about 0 and Glasgow at most the ~8 its pairs cost at U8, against about
  a week; first the ways out laid before the pairs, T8). Was (the user, 2026-12-10: after
  T8 has the pairs at an acceptable state). In the routing of the rest a laid pair may be moved (ripped up and
  laid again) only where it is whole and coupled again afterwards; otherwise it stays as it is.
- **T9. The drawing.** On the mainboard the first drawing turns a settled state into 600 to 700 violations a run,
  640 of 683 not at U1, most with room (the drawing's fault). Done: the corridor cap, `penLoad`, 8 repair rounds,
  `repLegal=try`, `guardOnward`, the ends. Open: the "missing discs" (a wire not told what its row neighbour bends
  round), a route winding round its own end via, J1603's top in NECK_M1_ETH (no small test for it yet), a specimen
  of the repair making a loop (km11g-big wire 11083 at U3-5). 2026-12-09: an open connection whose
  trace broke a rule says where (the log's note, the JSON's `why[].at`): next, minute-sized subsets round those
  places on the baselines (20 of 58 causes over four runs). 2026-12-14 (`notes/16-drawing.md`): the "missing disc"
  at RN1404 was a fault of the pull (`RelaxKernel.inside`, mended, test; neutral on the mainboard: 444 against
  447 over seeds 0 and 1; the perturbed bench neutral, `P-ctl` against `P-fix`, 2026-12-14: it stays). Of the first
  drawing's violations (variant 0, seeds 0 and 1; corrected 2026-12-14, 23:50) three quarters have room by every
  cut (the drawing's own faults, short by 0.001 to 0.2 mm), the rest are the width family (wide nets at their own
  end pads), RN1403/RN1404's kind, and small gaps between two pieces of copper short by a tenth of a trace;
  sleeping via sites hide none. Trials `t9.cutOpposite` and `t9.cutBeyond` mend local faults and gain nothing whole (454, 221
  against 219). **Cleaning the first drawing does not carry to the end**: what is left of T9 is the width at
  the ends (T7's family) and the drawing's small shortfalls.
- **T10. The router's own vias give way** (plane vias, dog-bones): **parked** (the user, 2026-12-10;
  `notes/14-own-vias.md`, `notes/state.md`). The ceiling is high (the whole mainboard with `--fanout-last`: the
  best variant 2 and 4 signals open against 17 and 16, but 157 and 161 plane pads without room); the proof is
  done; the trial `-Dwe.planes.stubs=true` stays in the tree, off (the whole mainboard: KiCad 6 open in signal
  nets against 18, 56 in plane nets against none). If it is taken up again: first the whole-board test of the
  contested pads' vias placed first (`day9/first.sh`, prepared, not run; the rule for reading it is in the
  journal), then a stub as a connection of the negotiation.
- **T11. Bus nets** with 10 to 30 traces across their only way (SB*, DBG*); the mainboard's long ways round
  (MEM-START-L, 597 mm for 183) are a matter of order: the question for the user on 2026-12-05 (`state.md`).
- **T12. Later: a trace takes the long way round a pad beside its line** (the search costs gate middles).
- **T13. A real second BGA board**: Glasgow, PocketBeagle, CPArti and ulx3s from source are in `boards-large/`;
  measured with the mainboard. Not bench boards.
- **T14. Later: `RouteSome` and the KiCad count as bench tools.**
- **T15. Later: junction replan**: lift every connection with a piece on a via, delete the via, plan them as a group.
- **T16. Only if needed: an end not narrowed where nothing is near** (220eda2 done right): test the trace's real
  shape leaving the pad against the pads beside it.
- **T17. The via-site cases**: on Glasgow 22 of 54 open were "the via it needs does not fit", 7 of them "no room for
  a via site at this point of the triangle" (`topo.Sites`). Also 0086: a via's circle reaching into the channel
  beside it, which the capacity model cannot see (`tried.md`, viareach).
- **T18. Exact against the rule.** Done: `exact.early`, `padArcs`, the margin 0.001, round pads turned, the corner
  cut, `grownBase`; **`-Dwe.atRule` (off)** for a passage exactly the rule and routed vias at the rule (ulx3s 462 to
  463 of 463, PCBWorld 108). Left: gates of several wires at the rule, 0086, the perturbed bench and the mainboard
  for `atRule`.
- **T19. Unexplained: a smaller margin draws more copper** (km11g-big 6 to 9 % more with `padArcs` at 0.003 to
  0.001). Find which variant is kept and why, and whether `padArcs` or the margin does it.
- **T20. Unexplained: ulx3s takes 30 to 45 min once its ball gaps are open** (8 to 22 min variants). Where the time
  goes (`-Dwe.stageTimes=true`, `-Dwe.negLog`). `--fast` leaves out the repair's negotiation rounds.
- **T21. Boards that flip on any small change**: 0034 (`bridge.merged`, done), 0044 (`wideNarrow`, a knob, off; K = 1 the
  candidate), 0086 (routes 10 to 12 of 13 by any sub-micrometre change, cause not found). `wideNarrow` stays a
  knob, off (the user, 2026-12-08).
- **T23. A via or trace in a plane pad's spokes starves its thermal relief. Parked** (the user, 2026-12-13:
  looked at, `11-pairs.md` 20:40: two or three of a starved pad's four spoke ways pass other nets' pads, its own
  trace and via and other nets' traces take the rest; a fix changes the fan-out of every plane pad on a pour
  layer, some days, for KiCad's error count only) (KiCad's `starved_thermal`): Glasgow
  90 against the designers' 18, CPArti 49 against 4, ulx3s 40 to 48. Keep traces off a plane pad's spokes, or
  count them as KiCad does (`tools/starved.py`). Part of T24 where the pours share the routed layers.
- **T24. A plane that shares its layer with traces is cut by them.** Step one done: `plan.Planes` counts the groups
  as KiCad does. Step two: `planes.join` routes each group cut off as a connection, a default since 2026-12-05
  (KiCad's open count down on every board with planes). The layer rule (`planes.dear`) tried, no gain. Left: the
  count's misses (LCD1's spokes).
- **T25. An area that forbids traces and not vias, taken exactly.** Done for the vias the router puts down by
  itself (fan-out, dog-bones, stitching: `Obstacle.tracesOnly`, `Room.TRACES_OUT`, 2026-12-03). Left: the
  routing's own vias still keep out of it, copper included (the planar map has the area as a hole). On CPArti
  no via before the routing changes (the crystal's GND pads are reached by the F.Cu pour); after it not measured.
- **T26. Long ways round where a straight line with a via at each end would do** (Glasgow: 24 nets at 1.5 times
  the designers' length or more). `-Dwe.replan.more=N` (off) is a first try, not judged. On the mainboard the big
  detours are not for want of a via (T11). 2026-12-05: in every search a via costs 170 median pad pitches of
  trace (`CostParams.viaCost` = 1.7 x `presCap`; the mainboard: 110 mm), and a connection takes at most 4: the
  designers' MEM-START-L (213 mm, 5 vias) could not be found, its 597 mm way round costs less. Next: the price of
  a via, and a direction per layer (the user: "why don't we experiment with it?").
  **2026-12-05: the price of a via.** A via costs 170 median pad pitches in every search (110 mm on the
  mainboard). `--cost viaCost=30` over three seeds: 215.7 open per variant against 244.7 (z -2.45), vias +1.5 %,
  copper the same, fewer detours (`09-stock-taking.md`). Next: other prices, the price in pitches in
  `CostParams.forMap`, then the bench, PCBWorld, Glasgow, CPArti, ulx3s. Layer directions (`layerDir=1`) lose
  (320 and 276 against 246): off.
- **T28. The KiCad plugin** (the user, 2026-12-08; `kicad-plugin/`, `13-kicad-plugin.md`). A first version: an
  action plugin that writes the board, exports the DSN in a Python of its own, runs the router and imports the
  session; tried outside the editor (a small board the whole way, KiCad no error). Next: the user tries it in
  the editor; then Windows and macOS (finding Python and Java), the manager's install, undo.
- **T35. The board tidied when drawn** (the user, 2026-12-17: "a 'peephole' like optimization where these things are fixed, without major effort";
  how "finished" and "nice" the boards look). Figures: `16-drawing.md`, 2026-12-17 22:25 and 22:50. To do, on the finished routing, the topology left alone:
  (1) unused ways out and dog-bones left out, vias used on one layer only, hooks at a way out's end (built, `we.tidy`);
  (2) a dog-bone whose trace comes up again nearby, or that can reach the ball directly, replaced by a trace on the ball's layer;
  (3) plane vias kept off the pads of their own net, balls first (`Fanout`);
  (4) straight pieces where the rules allow them, along the whole trace; (5) corners rounded where two pieces of a trace meet too;
  (6) a pair's lead drawn out, over and back (ulx3s B16). A tool that tidies a finished session, to test it without routing.
  **2026-12-18: the pass is built, in the router and as a tool** (`realize.Peephole`, `PeepholePass` under `-Dwe.tidy`, `-Dwe.tidy.pass=false` without it;
  `bench.PeepholeRun` on a finished run; `16-drawing.md`, 2026-12-17 23:15 and 2026-12-18 00:14): steps 1, 2, 4, 5 and the vias moved off the pads (3, done on the
  finished board, not in `Fanout`), the plane nets kept whole; 14 tests; the bench byte for byte with it off, all routed and clean with it on; ulx3s by KiCad as its
  baseline, the mainboard 11.6 open over five seeds against 12.2. **The default since 2026-12-18** (the user: "Make tidying default"; `-Dwe.tidy=false` goes back;
  the new baselines in `state.md`). **The via rule, the user 2026-12-18**: prevent where it can be, else allow and warn; the warning is built (`PeepholePass.warn`, the
  report's `WARNING: N vias stand on a pad of their own net` and a note each); **the prevention where vias are placed is not planned** (the user's view, 2026-12-18, not a decision: "I am
  not sure the prevention step will be useful"; the warning gives the designer a proposed route to mend by hand; the mainboard's 22 left are mostly a power
  ball's dog-bone via on a decoupling capacitor's pad under U1, where nothing can move). **Found 2026-12-18 (`16-drawing.md`, 10:40): 41 of the mainboard's 68 are the plane via of
  one pad standing on its neighbour of the same net** (`Fanout.tries` takes the nearest place to the pad it is for and asks nothing of the other pads of the
  net; the pass moves 35 of them, 6 stay). **Built as `we.planes.offPads`, off** (11:10):
  the placing alone leaves 28 of 72 on the mainboard; the bench seven boards the same, ulx3s 2 where 11, km11g-small 18 vias more in its one run. The suite with it on passes (399), the stirred
  runs and PCBWorld are sound, **but the mainboard stops with it** (the pairs' stage loses a pair, by the race and not by a via: T37), so it waits for T37. **Still to do**: narrowed traces and pair nets are left alone by the pass (80 narrowed traces on the mainboard, one with a 0.06 mm fold: with T7);
  one starved thermal more on each ulx3s run, at a pad whose own traces the pass laid anew (the cause read off a picture only); two branches of one net that lie side by side drawn as
  one (now T39); step 6; the two flaws of `Planes.count` the pass found (traces at full width, pours of one pad
  dropped). After the pass the result's traces are runs with numbers of their own, no longer one a connection (`RoutingResult.wirePads` names the
  pads of a run that ends on two; the tests that need a trace a connection route with `Options.tidyPass = false`): to carry a connection's number through
  where its trace stays one run is open. Seed 3 of the mainboard counted 1244 connections for 1243 (`day18/mbt-s3`), not explained. Tried and out: one via for two beside each other (it merged plane vias that are each wanted).
- **T36. A part moved a little, as a suggestion** (the user's idea, 2026-12-18: "If we would be able to 'wriggle' the position of components (like those
  capacitors) a small amount, would that help with routing things like this?"). Not for the vias on pads (under U1 the capacitor's pad, 0.96 x 0.91 mm on a
  1 mm lattice of 0.45 mm vias, covers a via wherever it is put; elsewhere moving the via is cheaper: `we.planes.offPads`). Where it could pay: a connection
  left open for want of a few hundredths of a mm between two parts, a plane pad with no place for its via, a channel between a fine-pitch part and its
  neighbour. Form agreed on for now: **a suggestion in the notes** ("moving C12 by 0.2 mm to the left would free this"), worked out from what the diagnosis
  already holds of each open connection and each pad without a via (what refuses each place); the router does not move a part itself (a placement's
  reasons are not in the board file, and the result would have to go back as moved footprints). **First step, not done:** count on the mainboard's and
  ulx3s' open connections and via-less plane pads how many are that close to fitting. Later; after the open connections on the mainboard are looked at.

- **T39. Two traces of one net side by side into a pad, drawn as one** (the user, 2026-12-19, as T38; it was an open point of T35). The Python's
  design 13.3c (`realize/ends.py`): in the drawing only, the trace with the longer way takes the shorter one's where the two stay within a clearance of
  each other and part again before the pad, and only where the net then meets itself sharply no more often. **First look (2026-12-19, `16-drawing.md`
  18:00, `tools/sidebyside.py`)**: side by side for 0.5 mm or more from a pad: 43 on the mainboard, 9 on ulx3s, 6 on Glasgow; from a via: 71, 7 and 4;
  most under 1 mm, the longest 5.55 mm; about 115 mm of the mainboard's 31.5 m. A matter of looks, and at vias as often as at pads. Not built.
- **T41. Perhaps: slack measured in the drawn traces** (the user, 2026-12-19: "and perhaps the slack measure"). The Python's `bench/slack.py`: for a
  routed board, the length each trace has beyond the taut way, by cause (a bend with nothing near it, a bend round a via of its own net, round a via
  site nothing uses). A number for the tidy pass (T35) and for T2 and T26. Not started.
- **T34. The router's notes shown in KiCad through the plugin** (the user, 2026-12-15: "visit reporting
  issues through the plugin for later"; then the same day, next after the documentation of the repair: "showing
  router comments and warnings in an attractive/useful way in the plugin"). A SES file cannot carry them (tried 2026-12-15 with KiCad 10.0.9's
  `ImportSpecctraSES` on ulx3s: a `#` line is dropped without a trace, a section of our own fails the whole
  import; the format has wires, vias and placement only). So the router writes its notes beside the SES (as the
  JSON's `why[].at` now; T7's narrowings the same way), and the plugin, after the import: lists them in its last
  window with a button that zooms to each (`pcbnew.FocusOnItem`). **Agreed 2026-12-15 (`decisions.md`)**: a
  window of the plugin only, no markers on the board; it can be opened again in a later session (the notes kept
  beside the board), and a note can be marked done. **Built 2026-12-15** (`13-kicad-plugin.md`): `--notes FILE`,
  `notes.py`, the second button; tried outside the editor. The router's window writes them too
  (`--notes` beside `--ses`, at **Bring back**), and the plugin routes in that window by default (the user,
  2026-12-15). Next: the user tries it in the editor (first try: routed in the window, which then wrote none). DRC markers are out (`DRC_ITEM` is not in the Python API,
  and DRC clears them). Part of T28's line.

## Done or dropped

- **T38. A pad short of spokes gets traces into its fill. Done: the default since 2026-12-22** (the user, "Yes, make it default"; begun on the user's word of 2026-12-19: "I would like to at least look at 1,2,5 and perhaps the slack
  measure", of the ideas read in the Python project's later work, `16-drawing.md` 2026-12-19 10:10). KiCad's `starved_thermal` (T23, parked: Glasgow 82
  to 101 a run, ulx3s 34 to 48, CPArti 49): after the routing, a plane pad that the fill reaches by fewer spokes than its zone asks gets short traces of
  its net from the pad into the fill, which KiCad counts as spokes; nothing of the routing moves. There: `pour_spokes`, with the other pour joins
  mask and thermal errors 96 to 38 over 32 boards. **First look (2026-12-19, `16-drawing.md` 18:00, `tools/spokeroom.py`)**: room for all the pad lacks at
  139 of ulx3s' 206 starved pads (five seeds, 67 %) and 113 of Glasgow's 279 (three seeds, 41 %; 50 % with a trace of 0.25 mm); the traces 0.6 to
  0.75 mm beyond the rim; Glasgow's rest are capacitors under the ball grids with the routing's own copper beside them. The mainboard has none.
  `starved.py` only reads KiCad's report (no spoke angle in it). **Confirmed 2026-12-19 (`16-drawing.md` 20:16)**: traces added by script to copies of routed boards, KiCad's check again: ulx3s 48 starved to 13
  (31 traces, every one counted, no other count changed), Glasgow 82 to 48 (33 traces, every one counted; three clearance errors that are the scratch
  tool's, which does not hold the rules exactly). **To build** (not started): the trace laid after the last pass as a trace of the plane net, at the
  rules' clearances, one on each layer the pad is starved on; first whether the router's own picture of the fill and its spokes is near enough to
  KiCad's to place it. **That first step (2026-12-21, `16-drawing.md` 12:30)**: as it was, no (names 21 of seed 3's 47
  starved pads); with three mends to its spokes (a spoke may end in another pad's spoke, round pads at 45 degrees, the net's trace pieces from the
  pad into the fill counted) about 77 % of pads counted alike and about 70 % of the starved named, on three ulx3s seeds; scratch, not committed.
  **Built 2026-12-21 as `we.planes.spokeTraces` (off)** (`SpokeTraces`, `Planes.starved`, `Board.noFill`; `16-drawing.md` 14:45): ulx3s seed 3 whole,
  the same routing with 37 traces more, KiCad's starved 48 to 20, nothing else changed; seeds 0 and 1 (traces added to the runs' boards) 34 to 11
  and 43 to 18. The bench off byte for byte, the suite with it on. ulx3s five seeds whole: 206 starved to 77 (`16-drawing.md` 15:45). **The estimate
  counted as KiCad counts** (15:30: a spoke only a little way into its pad, a spoke into an island not counted, the piece found halfway across the gap,
  traces from the pad grown by half the gap, the pad's `thermal_bridge_angle` read): it finds 83 % of KiCad's starved pads where 71 %; the same five
  runs 206 to 48; whole runs of seeds 0 and 2 the same (after the pass was set to build on the board as given, not the result's, which carries
  the pairs laid first as obstacles; 16:26). Left on ulx3s about 3 a run named with no room, 3 not named (C16-2, C28-2, C55-2, D0-1, U8-10 F.Cu). **Glasgow (2026-12-21 evening, pere,
  `16-drawing.md` 17:50)**: the estimate names 95 % of KiCad's starved pads; three mends (ends only in a piece of 1 mm² or more: a small piece was
  taken away and left a dangling trace; the added vias' hole clearance; 25 degrees from the pad's own trace: slivers); by script 307 to 163, whole
  43, 57, 52 starved; ulx3s five whole 206 to 51. Committed 9048da7. **CPArti (2026-12-22, `16-drawing.md` 09:00)**: by script 247 to 132 after two mends (the vias' hole clearance in the
  estimate's fill: two traces dangled; a trace's end deep in the fill first: one did not count); every trace counted on CPArti, Glasgow, ulx3s. **Nothing owed (2026-12-22, `16-drawing.md` 10:20)**: Glasgow's three whole runs are `glasgow-ot-s*` to the nanometre with the traces added (279 starved to 152, every other line the same); HEAD's jar with it: the suite, and ulx3s five seeds whole 206 to 51 as by script. The default since 2026-12-22 (`=false` turns it off).
- **T40. Curves written to the session as arcs. Done: the default since 2026-12-22** (the user, "Yes", after a look inside the editor; asked 2026-12-19, as T38). We wrote segments only. The Python (`io/arcs.py`): `qarc`, at most 90
  degrees a piece (KiCad's import takes any arc up to 180 as written, checked there on KiCad 10), a whole wrap round a round pad, a via or an oval's
  end fitted as one arc and checked against the other nets' copper; 34 to 90 % of the turning as arcs, about a fifth fewer tracks in KiCad, which
  KiCad's drag tools treat as curves. **To look at first**: what share of our tracks are corner pieces (the mainboard, ulx3s), what KiCad's import and
  its check make of a `qarc` from us, and what the plugin's own import does with one. **First look (2026-12-19, `16-drawing.md` 18:05,
  `tools/arcs.py`)**: 56 % of the mainboard's drawn pieces are chords of curves (ulx3s 44 %, Glasgow 39 %); as arcs of at most 90 degrees the
  mainboard has 54 % of its pieces left, ulx3s 67 %, Glasgow 73 %. KiCad 10 imports `(wire (qarc ...))` as a true arc track, as written up to 180
  degrees (above that the short way round), and its check takes it; the plugin and the check's import use that same call. **Built 2026-12-19 as `we.ses.arcs` (off)** in the session's writer (`io.Arcs`; `16-drawing.md` 18:15 and 18:35), with tests and its documentation: the
  bench the same routing and our measure OK, tracks 64 to 99 % of before; ulx3s whole in KiCad the same report, 820 arcs, 87 % of the tracks.
  The mainboard and Glasgow whole in KiCad (2026-12-19, `16-drawing.md` 21:40 and 23:00): the same routing, the mainboard's report the same (38 780 tracks where 63 008), Glasgow's the same errors and 9 open with one copper-sliver warning more (40 908 where 47 412).
  **Looked at inside the editor 2026-12-22** (the user, ulx3s seed 0: "It looks fine."); the default the same day, the suite 412 with it. **Left**: `Smooth`'s wide fillets stay as chords (their corners
  stand more than 1 um off the arc: cutting them finer changes the drawing); the teardrops are a third to a half of all tracks. The suite passes
  with it on (the two tests that counted the session's wires mended the same day).
- **T27. Copper of a footprint between two pads of different nets that is no declared net tie. Closed 2026-12-13** (the user, "Yes": what is left, the footprints' own pad-to-bridge errors, is not the router's; every whole
  ulx3s run: 11 to 20 KiCad clearance errors and up to 3 shorts at RP1 to RP3, `09-stock-taking.md`, "`atRule`
  becomes a default". **2026-12-05 evening:** the errors are teardrops, met from the pad's side, filling the pad
  up to the strip of the bridge we cut away. Mended: a teardrop's pad part leaves out foreign copper within the
  clearance (`Teardrop`, always), and `-Dwe.tieDeclared=true` keeps the bridge whole where the footprint
  declares no tie (`Kicad.apply`). **Done 2026-12-06:** ulx3s with both (`ulx3s/t27-tie`): the same routing,
  0 KiCad errors of traces or teardrops at the jumpers (were 11 and 1 short); `tieDeclared` on by default. Left:
  the footprints' own pad-to-bridge errors (6), not ours. Older notes follow. ulx3s: the
  normally-closed solder jumpers RP1 to RP3, an `fp_poly` on B.Cu bridging P3V3 and +3V3). `Kicad.apply` takes it
  as a net tie: the pads cut out of it, and the check lets the two nets touch it. KiCad has a net tie only where
  the footprint says so (`net_tie_pad_groups`); else the polygon is copper of no net, measured whole. The joins
  of +3V3 and +1V1 (now a default) came 0.085 to 0.112 mm from it where 0.127 is asked (ulx3s pairs alone,
  2026-12-05: 6 KiCad clearance errors). Its pads overlap the polygon (8 KiCad errors of the board's own).
  **Where (2026-12-05, `scratchpad/u4/kc11/kicad/drc.json`):** RP3's polygon (0.8 x 1.0 with a 0.1 stroke,
  read with it) overlaps pad 2 by 0.13 mm (pad y 78.63 to 79.92, polygon to 78.76). We cut the pads out, so the
  router never sees that strip; the +3V3 join lands in pad 2 at its corner (y 78.74 to 78.88): inside its own
  pad to us, 0.085 mm from the strip to KiCad. `tied` matters only to our check (`Check.java`), not to routing.
  So reading `net_tie_pad_groups` alone is not the fix: a trace that lands on such a pad must keep clearance from
  the whole polygon inside the pad too, i.e. the pad needs a landing area smaller than its copper (pad minus the
  polygon grown by the clearance), which touches the pad, exit and check code; the pads' own overlap stays the
  board's error. Taking the polygon whole as an obstacle of no net would make the pads "closer to other copper
  than the clearance" and leave them open.

- **T33. Checkpoints of long runs** (2026-12-13, the user's wish; built that day, `15-checkpoints.md`):
  `--checkpoints DIR`, `--checkpoint-every N`, `--go-on`, `--go-on-from DIR` (another run's, other settings or
  jar; the user, 2026-12-13). Each variant of each routing of a run writes where it stands every N rounds of the
  negotiation, at each repair round and after the last; a run gone on from them ends byte for byte as the run not
  stopped: the bench boards killed and gone on, and **the mainboard (mb-ck8, 2026-12-14: killed three times, gone
  on, 1217/1243, the SES byte for byte mb-ck5's)**. On the mainboard a checkpoint is about 520 MB, 4 s. Done
  apart from: a routing gone on from an earlier one (the app's Continue) still starts over.

- **T30. Another pair's wide trace, narrow in its neck, in `PairTune.near`** (done 2026-12-09: `near` and
  `clear` draw a wide net not yet split narrow in its necks' cores; `12-review-fixes.md`). The fault was latent
  (no wide wire is left when the skew is tuned) and is not why `mb-n8-f3`'s ETH_TRD2 is "not tuned": that message
  stands without the neck too.
- **T31. A night that evaluates itself** (2026-12-10, the user's idea to save tokens). The night's script, when a
  pair of runs ends, writes the report (`nightreport.py`) and starts a fresh non-interactive session (`claude -p`
  with a brief, `--allowedTools` limited to the scratch tools, the run script and the journal) that evaluates it,
  writes the journal and may queue the next runs; it exits. Continuity in a night log; a lock so one session at
  a time; the script enforces memory and the end time; no commits, no pushes; code changes only after a first
  night has shown it behaves. About half a day; try it on a short run in the day first. **Doubtful** (the user,
  2026-12-15: "What is missing, for me, is how nights work now when results or trouble comes in: it allows
  evaluation, fixes, and even redirection of the plan. I do not see that happening with this solution"): a fresh
  session knows only its brief, so it reports a surprise rather than acts on it. Not to be built as it stands.
- **T32. A fixed via's hole clearance against traces** (done 2026-12-11: `Dsn` gives a kept via
  `Rules.viaClearanceFor` its size; Glasgow's subset 143 errors to 1, `11-pairs.md`). Found the night of 12-10/11. On
  Glasgow with the designers' 29 pairs locked (`glasgow-n10-hv`) KiCad finds 195 hole-clearance errors: the
  router's traces 0.151 to 0.159 mm from the hole of a locked 0.3 / 0.2 via, the rule 0.16. The router's own vias
  of that size keep it (`glasgow-n10-v`: none). A fixed via's site is to keep other nets' traces max(copper
  clearance + ring, hole clearance) from its centre's ring, as the router's own vias do. Small; a test with a
  fixed via of a narrow ring.
- **T29. `--ses PATH` for the router's window** (done 2026-12-09: `MainWindow.sesPath`, the plugin passes it;
  `13-kicad-plugin.md`). Still open from it: the window's settings when run from the plugin (`settings.json`
  beside the jar, lost on a reinstall through the manager).
- **T22. The check and a pad's or class's own clearance under the default's** (done 2026-12-03, `io.Check`,
  `Pad.override`).
- **T37. The pairs' first stage does not hang on one race** (found 2026-12-18 with `we.planes.offPads`, `notes/16-drawing.md`, 17:15 and 19:20). On the
  mainboard the stage lays the pairs again up to five times (neck, turn, plane vias moved); each time eight variants race and the least of (open,
  violations, vias, copper) is kept, often by a fraction of a mm of copper. A plane via moved anywhere changes which variant is kept; the kept variant
  says which pair is in a necked pair's way, and that pair is necked at the same part too ("pairs crowding at a connector"). On the mainboard
  /mpu/ETH_TRD3 so gets a neck at J1601 for /mpu/ETH_TRD1's sake in four of seven layings seen, and with it /mpu/ETH_TRD2 is lost and the run stops; the
  baseline's nine of nine is partly luck. **A probe (scratch, 2026-12-18): when a pair fails at the end, the necks laid pairs got for another's sake
  are taken back and the pairs laid once more, kept only if more pairs are laid: 9 of 9 in all three losing cases tried**, two of them the baseline's
  laying byte for byte. Ruled out by the reading: a key that counts the pairs first (the last race is not narrow, the failure shows only at the
  split), leaving the plane traces out of the key (none is ever open). **Built 2026-12-19 as `we.pairs.takeBack` (off)**, with a test and its documentation: the two losing layings tried give the
  probe's files byte for byte, the bench is the same off and on. It acts on no other board: Glasgow and ulx3s give no neck at all (the "it will act
  on Glasgow" of 2026-12-18 was wrong). **Done 2026-12-19**: the mainboard whole with `planes.offPads` and `takeBack`, three seeds (two more stopped): the take-back kept each time,
  nine of nine laid, but KiCad 17, 17, 15 open against 11, 11, 12, so `planes.offPads` is no candidate; ulx3s whole a draw; the suite passes with
  both on. **Decided 2026-12-19 (the user)**: both stay off, `takeBack` a trial (it has nothing to act on without `offPads`), `planes.offPads` not kept. T37 is closed.
