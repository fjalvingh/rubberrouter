# Done

The finished, closed and dropped items of [`todo.md`](todo.md), by number, and the long working notes of the items
still open. **The texts are as they stood in `todo.md`** when they were moved here (from 2026-12-23): records, not kept
current. The evidence is in the journal. A finished item is added to the table and its text put under its number.

## Finished

| Item | Done | What |
|---|---|---|
| [T1](#t1) | 2026-12-22 | Results that do not jump between runs |
| [T4](#t4) | 2026-12-25 | As many vias as its width asks where a main path enters a plane: `we.planes.mainVias`, the default |
| [T8](#t8) | 2026-12-13 | Differential pairs routed as pairs; the default since 2026-12-16 (what was parked: `todo.md`) |
| [T13](#t13) | 2026-12-22 | A real second BGA board; the boards still lacking were T43 |
| [T14](#t14) | 2026-12-22 | `RouteSome` and the KiCad count as bench tools; part of T42 |
| [T16](#t16) | 2026-12-25 | A wide trace keeps its width up to the pad: `we.widen`, the default |
| [T17](#t17) | 2026-12-26 | The via-site cases: one more try round the finished copper, `we.lastTry`, the default |
| [T22](#t22) | 2026-12-03 | The check and a pad's or class's own clearance under the default's |
| [T27](#t27) | 2026-12-13 | Copper of a footprint between two pads of different nets that is no declared net tie |
| [T28](#t28) | 2026-12-22 | The KiCad plugin (loose ends: T61) |
| [T29](#t29) | 2026-12-09 | `--ses PATH` for the router's window (loose end: T61) |
| [T30](#t30) | 2026-12-09 | Another pair's wide trace, narrow in its neck, in `PairTune.near` |
| [T31](#t31) | dropped 2026-12-15 | A night that evaluates itself: not to be built as it stands |
| [T32](#t32) | 2026-12-11 | A fixed via's hole clearance against traces |
| [T33](#t33) | 2026-12-13 | Checkpoints of long runs |
| [T37](#t37) | 2026-12-19 | The pairs' first stage does not hang on one race |
| [T38](#t38) | 2026-12-22 | A pad short of spokes gets traces into its fill |
| [T40](#t40) | 2026-12-22 | Curves written to the session as arcs |
| [T42](#t42) | 2026-12-22 | The basics, into git |
| [T43](#t43) | 2026-12-23 | The boards for the testing gap |
| [T44](#t44) | 2026-12-22 | The safety net: `tools/check.sh`, exit statuses, unknown switches refused (loose end: T61) |
| [T46](#t46) | 2026-12-23 | The `we.x.*` corrections decided on consistency |
| [T47](#t47) | 2026-12-23 | One set-up of the rules for the window and the command line |
| [T48](#t48) | 2026-12-23 | Rule fidelity: the board's rules kept to where the reader dropped or misread them |
| [T49](#t49) | 2026-12-23 | A rule check after the last two passes, and their plane guard |
| [T50](#t50) | tried and taken out 2026-12-23 | The router's own vias give way at the end |
| [T51](#t51) | 2026-12-31 | Meanders low, and where the lengths come apart: `we.pairs.tune.low`, the default |
| [T52](#t52) | closed 2026-12-31 | The pair code's distances stay in millimetres: they fit every board there is |
| [T65](#t65) | 2026-12-24 | The reports: a stopped run, a pad's net, a pair over a split |
| [T66](#t66) | 2026-12-25 | A wide net takes the width of one small pad: answered by T16; `we.ends.own` taken out |
| [T70](#t70) | 2026-12-24 | A track runs straight into its arc |
| [T71](#t71) | 2026-12-24 | KiCad's own teardrops, a choice in the plugin's dialog |
| [T73](#t73) | 2026-12-24 | The holes of the vias after the plugin's import |
| [T77](#t77) | 2026-12-24 | Vias kept on the board join a pour to its plane |
| [T85](#t85) | 2026-12-26 | A place left with fewer vias than its width asks is told: a warning a place in the report and the notes |
| [T95](#t95-a-cheaper-or-sharper-test-than-five-or-ten-whole-mainboards-done-2026-12-30) | 2026-12-30 | A test that is not decided by noise: five mainboards read variant by variant, under two hours |
| T63 | 2026-12-29 | A net's vias keep their own clearance, not the widest class's, and a via's place is judged exactly (T18's): `we.ownClearance`, `.vias`, `we.viaPoints.exact`, the default. Five mainboards 596 open for 707, KiCad 38 for 43; the journal, 2026-12-28 and 29, 01:18. ulx3s: T99 |
| T99 | 2026-12-29 | ulx3s with T63, 9 open for 7: chance. Nine shaken runs each, by KiCad: 60 open with it, 65 without (5 to 10 a run) |
| T96 | 2026-12-29 | Every raced variant's open connections in the dump, with the rule broken, the place and the gap: `stats.race[].left`, `tools/open_tally.py` |
| T98 | 2026-12-29 | A custom rule's area begins where KiCad has it begin, 0.5 um in, a courtyard 5 um: `we.areaEdge`, the default; the journal, 2026-12-29, 02:50 to 05:25 |
| T97 | 2026-12-30 | The connections the mainboard leaves open run after run: seven mistakes of the drawing and the repair mended, the default (`we.keepFits`, `we.capPiece`, `we.mendPlaces`; `we.repair.floor`, `we.capEmpty`, `we.repair.holds`, `we.cutLine`). The last four: five mainboards 366 open for 565, KiCad 22 for 33 |
| T93 | 2026-12-30 | A find that ended with none though it had found a route: a way in through a gate on one side of a trace, round the pad, out through the same gate cannot be kept as a route, and stood for everything behind it. Mended where a route is laid to stay: `we.gateOnce`, the default (9fc6a72). Bench 12 better, 90 the same, 6 worse of 108 perturbed runs, no violation; KiCad's bench km11g-small 1 to 0, rp2350 17 to 15, ulx3s 6 to 5; five mainboards level (-0.95 a variant, SE 0.86; KiCad 22 for 22). The negotiation's searches: T101 |
| T102 | 2026-12-31 | The notes show where a failed pair's trouble is: a note a pair with its place, what to do and a picture, in the plugin and on a page beside the session |
| T104 | 2026-12-31 | The progress bar stood at 100 % while the routing went on: it knows the pairs' stage, a second heat and a second routing now |
| T105 | 2026-12-31 | The user's review of the plugin on cm5io: a run stopped by its pairs says so and what can be done; no notes on the pairs' helper nets and on planes that are whole; the pictures of the pairs not laid drawn anew; what is only to know needs no tick |
| [T126](#t126-kicads-own-teardrops-reach-into-areas-closed-to-tracks-done-2027-01-02) | 2027-01-02 | KiCad's own teardrops that reach into areas closed to tracks: a fault of KiCad, gone round in the plugin |

### T1

**T1. Results that do not jump between runs. Closed 2026-12-22** (the user, "Agreed", on review 3): the kept
result no longer jumps (KiCad 11, 11, 12, 11, 11 open over the mainboard's five seeds, `day18/mbg-s*`); the sum
over the variants still moves (128 to 151), which stays under T9. Was: the mainboard's kept result moved 27 to
42 open (KiCad) and the variant sum by about 25 between seeds. First cause found and fixed (6167085,
`TopoState.ownPadEdge`); six further changes to the negotiation and repair were out (`tried.md`). Negotiation
changes are judged by the settled count (`stats.race[i].stages`).

### T4

- **What:** a pad of a wide class joined to its plane by as many vias as its width asks (E2). Today every plane
  pad gets one via: a regulator's output stands on the same via as a pull-up. The class's width or the pad's size
  is the proxy at hand.
- **With it:** a plane via stands 0.05 mm from its pad (`Fanout.GAP`), which leaves no solder mask between them;
  take the gap from the rules (E5).
- **Test board:** the mainboard only. buildbotics-controller has no wide class (0.25 mm all of it, the power in pours): nothing there asks for more vias.
- **Now:** built, off: `we.planes.mainVias` (`MainVias`, in `../rr-t4`): after `we.widen`, on main paths only, 0.1 mm from the net's pads. Six finished mainboards: 17 places with one via became 1
  (no room), KiCad no error more, the planes in as many pieces.
  The suite passes with it on, the bench is byte for byte with it off.
- **Done 2026-12-25:** the default (the user). Left over: the gap of the other plane vias (E5), T79.
- **Agreed (the user, 2026-12-25):** a main path enters and leaves a plane through as many vias as it gets at its other changes of layer. Test places: BUS_5V's
  strip to F1 (one via, C77's), J1's three fingers, L3 to the +3V3 plane (one via of 0.3 mm drill for the whole rail). See `18-review-3.md` 2026-12-25, T7's findings 3 and 6.

Earlier:

**T4. A stitching pass for planes**: a pad of a wide class joined to its plane by as many vias as its width
asks. **Raised 2026-12-22 (review 3, E2; step 5 of the order, after T50 and T17)**: every plane pad gets one
via whatever it carries, and a 0.45/0.25 mm via is good for roughly 1 A, so a regulator's output, an inductor
or a FET on a plane net stands on the same single via as a pull-up resistor; the net class's width, or the
pad's size, is the proxy at hand. With it E5: a plane via stands 0.05 mm from its pad (`Fanout.GAP`), which
leaves no solder-mask web between them; the gap from the rules (the mask's least web). Both change the
routing: judged by runs. T43's high-current board is their test.

### T8

**T8. Differential pairs routed as pairs. Closed 2026-12-13; the default since 2026-12-16** (the user, "Yes": the mainboard's pairs cost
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

### T13

**T13. A real second BGA board**: Glasgow, PocketBeagle, CPArti and ulx3s from source are in `boards-large/`;
measured with the mainboard. Not bench boards. The boards still lacking (all five are of one family, and all
tuned on) are T43's.

### T14

**T14. `RouteSome` and the KiCad count as bench tools.** No longer "later": part of T42, the first step of the
order (2026-12-22).

### T16

- **What:** an end is narrowed to its pad's narrow side though nothing is near: F1's pads are 1.25 x 1.75 mm, the 2.0 mm trace meets the 1.75 side with
  nothing in its way, and T66 gives it 1.26. Full width up to the pad; narrower only where something nearby leaves no room (the user, 2026-12-25).
- **Now:** built as a pass after the routing (`we.widen`, off, `../rr-t16`): on six finished mainboards no main path is narrower than its room allows, KiCad no error and no more open.
- **Next:** the user decides on the default (suite and bench done, off and on).
- **See:** `18-review-3.md` 2026-12-25, T7's finding 1; `decisions.md` 2026-12-25.

Earlier:

**T16. Only if needed: an end not narrowed where nothing is near** (220eda2 done right): test the trace's real
shape leaving the pad against the pads beside it.

### T17

- **What:** connections left open because "the via it needs does not fit": 22 of Glasgow's 54 when counted, 7 of
  them "no room for a via site at this point of the triangle" (`topo.Sites`).
- **Also:** 0086, a via's circle reaching into the channel beside it, which the capacity model cannot see.
- **Done (2026-12-26):** more tries for a via do not help. One more try at the very end, round the finished copper, is the default (`we.lastTry`, 2a2b179; `-Dwe.lastTry=false` leaves it out): on five whole mainboards 12 of the 60 connections open at the end are laid, two or three a run, KiCad no error, a pour never cut; the suite passes with it; the bench does not change (it lays nothing there); CPArti's first seed a draw.
- **Left:** nothing of this item. Glasgow and CPArti's other seeds were not run (the user, 2026-12-26: decided on the mainboard's five seeds and the suite). 0086 is with T18.
- **See:** `tried.md`, viareach; `18-review-3.md` 2026-12-23 22:30, "T17"; 2026-12-24 21:39; `20-days-from-2026-12-26.md` 16:52.

### T22

**T22. The check and a pad's or class's own clearance under the default's** (done 2026-12-03, `io.Check`,
`Pad.override`).

### T27

**T27. Copper of a footprint between two pads of different nets that is no declared net tie. Closed 2026-12-13** (the user, "Yes": what is left, the footprints' own pad-to-bridge errors, is not the router's; every whole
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

### T28

**T28. The KiCad plugin. Done** (the user, 2026-12-22: "T28 is already done"; begun 2026-12-08; `kicad-plugin/`,
`13-kicad-plugin.md`). An action plugin that writes the board, exports the DSN in a Python of its own, runs the
router and imports the session; tried outside the editor (a small board the whole way, KiCad no error) and by
the user inside it (first on 2026-12-15, km11g-big and 0086, `13-kicad-plugin.md`). Review 3 took the notes'
older "not tried inside the editor" for its state and was wrong there (corrected the same day). What its text
named after the try: Windows and macOS (finding Python and Java), now T59, not for now; the manager's install
and undo: done (the user, 2026-12-22: "Consider them done"). From review 3 (P7), in T45: its work folder is left in the temp directory on every run (it stays so, the user), `core.py` had no
test (it has now); to be looked at: what is left of the board when the session's import fails, and the router options it
drops when it routes in the window (T47).

### T29

**T29. `--ses PATH` for the router's window** (done 2026-12-09: `MainWindow.sesPath`, the plugin passes it;
`13-kicad-plugin.md`). Still open from it: the window's settings when run from the plugin (`settings.json`
beside the jar, lost on a reinstall through the manager).

### T30

**T30. Another pair's wide trace, narrow in its neck, in `PairTune.near`** (done 2026-12-09: `near` and
`clear` draw a wide net not yet split narrow in its necks' cores; `12-review-fixes.md`). The fault was latent
(no wide wire is left when the skew is tuned) and is not why `mb-n8-f3`'s ETH_TRD2 is "not tuned": that message
stands without the neck too.

### T31

**T31. A night that evaluates itself** (2026-12-10, the user's idea to save tokens). The night's script, when a
pair of runs ends, writes the report (`nightreport.py`) and starts a fresh non-interactive session (`claude -p`
with a brief, `--allowedTools` limited to the scratch tools, the run script and the journal) that evaluates it,
writes the journal and may queue the next runs; it exits. Continuity in a night log; a lock so one session at
a time; the script enforces memory and the end time; no commits, no pushes; code changes only after a first
night has shown it behaves. About half a day; try it on a short run in the day first. **Doubtful** (the user,
2026-12-15: "What is missing, for me, is how nights work now when results or trouble comes in: it allows
evaluation, fixes, and even redirection of the plan. I do not see that happening with this solution"): a fresh
session knows only its brief, so it reports a surprise rather than acts on it. Not to be built as it stands.

### T32

**T32. A fixed via's hole clearance against traces** (done 2026-12-11: `Dsn` gives a kept via
`Rules.viaClearanceFor` its size; Glasgow's subset 143 errors to 1, `11-pairs.md`). Found the night of 12-10/11. On
Glasgow with the designers' 29 pairs locked (`glasgow-n10-hv`) KiCad finds 195 hole-clearance errors: the
router's traces 0.151 to 0.159 mm from the hole of a locked 0.3 / 0.2 via, the rule 0.16. The router's own vias
of that size keep it (`glasgow-n10-v`: none). A fixed via's site is to keep other nets' traces max(copper
clearance + ring, hole clearance) from its centre's ring, as the router's own vias do. Small; a test with a
fixed via of a narrow ring.

### T33

**T33. Checkpoints of long runs** (2026-12-13, the user's wish; built that day, `15-checkpoints.md`):
`--checkpoints DIR`, `--checkpoint-every N`, `--go-on`, `--go-on-from DIR` (another run's, other settings or
jar; the user, 2026-12-13). Each variant of each routing of a run writes where it stands every N rounds of the
negotiation, at each repair round and after the last; a run gone on from them ends byte for byte as the run not
stopped: the bench boards killed and gone on, and **the mainboard (mb-ck8, 2026-12-14: killed three times, gone
on, 1217/1243, the SES byte for byte mb-ck5's)**. On the mainboard a checkpoint is about 520 MB, 4 s. Done
apart from: a routing gone on from an earlier one (the app's Continue) still starts over.

### T37

**T37. The pairs' first stage does not hang on one race** (found 2026-12-18 with `we.planes.offPads`, `notes/16-drawing.md`, 17:15 and 19:20). On the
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

### T38

**T38. A pad short of spokes gets traces into its fill. Done: the default since 2026-12-22** (the user, "Yes, make it default"; begun on the user's word of 2026-12-19: "I would like to at least look at 1,2,5 and perhaps the slack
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

### T40

**T40. Curves written to the session as arcs. Done: the default since 2026-12-22** (the user, "Yes", after a look inside the editor; asked 2026-12-19, as T38). We wrote segments only. The Python (`io/arcs.py`): `qarc`, at most 90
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

### T42

**T42. The basics, into git: done 2026-12-22** (`notes/18-review-3.md` 15:50 to 17:00). The archive of scripts, patches and results is `archive/` (pushed); the instruments in use are
in `tools/` (`tools/README.md`: `run_board.sh`, `pw.sh`, `kicad_check.sh` with a pad census of its own,
`mbeval.sh`, `stages.py`, `psum.py`, `pall.py` and the measuring scripts; `kicad_check.sh` gives the stored
result of the mainboard's and ulx3s' baselines line for line; `diag.py` and `cell.py` are not tried, no
diagnostic run exists), `bench.RouteSome` and `bench.BoardText` are in the tree; the licence texts are in the
jar and the plugin's zip (the GPL 3, the Eclipse Distribution License 1.0 for JTS, the Apache 2.0 for Tinfour,
Gson and the errorprone annotations, and the list `META-INF/THIRD-PARTY.txt`; the user agreed); the bench's
reference is `tools/bench-reference.sha256`; the baselines are in `baselines/` (not in git), new runs go under
`runs/` (not in git), and `build/eval-2026-11-17` and `build/perturb` are deleted (the user). The baselines are on both machines (`baselines/`, 501 MB), those that existed only on the second fetched,
and its runs' scripts and results added to the archive. The second machine's run directory is pruned by the same rule and its `build/perturb` deleted (the user; 120 GB).
**Left there: its checkout, which is at 0ca681a.** What
follows is the item as it was worked through. (step 1; takes T14 in). The instruments and the evidence behind the notes live
in `build/eval-2026-11-17` (124 GB), which git ignores and `./gradlew clean` deletes; other baselines exist
only on chatelet (P2). **Prepared 2026-12-22 (the inventory in `notes/18-review-3.md`, 15:50; nothing moved
yet)**: (3) is done (`tools/bench-reference.sha256`, `tools/bench.sh`), and the bench boards' part of (5)
(`boards/README.md`). What is there: 680 scripts and patches (9.5 MB; 118 patches 6.3 MB, 323 shell, 114
Python, 125 Java), 661 distinct, about 475 named in the notes by path or name; 462 run directories with a
`kicad_check.out` (all the `kicad_check.out`, `props.txt`, `time.txt`, `summary.md` together 1 MB); the bulk
is sessions' KiCad copies (57 000 files, 12 GB), checkpoints and 1042 jars (3.3 GB), 58 GB of it in `night15`.
**The plan**: (a) the instruments in use, about thirty files (`notes/boards.md`, "Running" and "Measuring"),
into `tools/`, finding the repository from their own place and taking the board's directory as an argument
(`kicad_check.sh` knows only `boards-large` and calls a pad census outside the repository, `conn.py` of a
personal skill: one written here takes its place); `RouteSome` into the jar's `bench` package, so that it is
compiled with the router and not against an old jar (**done 2026-12-22**, the user: "put it in the tree";
`bench.RouteSome`, tried on six nets of pico-vga); (b) **built 2026-12-22 (the user: "The scripts and patches move into the public repo."): `archive/eval-2026-11-17/`**,
3853 files, 20 MB, made by `archive/mkarchive.py`, the repository's path, the home directory and the login
name replaced by `REPO`, `/home/USER`, `USER`; no mail address, address or key in it; not committed yet:
everything else small, as it is and with its
directories kept, into one tracked archive, so that a path in `tried.md` holds with a prefix: the patches,
the one-off scripts, the 50 nets files, each run's `kicad_check.out`, properties, time and the last lines of
its log; (c) the bulk: **the user asks what of it is needed at all** (2026-12-22: "a large amount of largely historic
data no one really needs anymore"). Counted that day (`notes/18-review-3.md` 16:22): 111.5 GB of the 124 are
320 checkpoint files of runs of 2026-12-14 to 17, which name the program that wrote them and belong to runs
nobody goes on with; 12.6 GB are KiCad copies of routed boards, made again from a session in a minute; 3.3 GB
are 1042 jars (539 distinct), built again from a commit and a patch. Needed: the baselines new runs are read
against (`notes/state.md`: about 15 run directories and the two sets of 2026-12-22, under 200 MB without
their KiCad copies) and the sessions the documentation's pictures are drawn from. **Done 2026-12-22 (the user: "Yes, delete what is not needed.")**: the baselines copied to `baselines/` (ignored
by git, 396 MB, the directories as under `build/eval-2026-11-17`; `notes/18-review-3.md` 16:28), then deleted
from `build/eval-2026-11-17`: the 320 checkpoints, the board files of every `kicad/` and `kicad0/` directory
(their `drc.json` and `conn.txt` stay), the PCBWorld runs' board copies, the scripted copies of `day21/t38`,
the profiler recordings: 124 GB to 9.1 GB. **The remainder removed the same day, after the archive was committed and pushed (the user: "Push, then remove
the remainder")**: 9.2 GB of older runs' sessions, dumps, logs, jars and board files, and `build/perturb`
(2.9 GB; each set's `summary.md` and log first saved as `archive/perturb/`, not committed yet). The designers'
routed boards (`ref/`) went to `baselines/ref/` first. `build/eval-2026-11-17` is 42 MB: its scripts and small
result files, still in place with their real paths until the instruments are in `tools/`. **Open: where new
runs are written** (still under `build/`, which `./gradlew clean` deletes; a directory outside it, ignored by
git, when the instruments take the output directory as an argument); (d) the GPL's text and the libraries' licences (JTS, Tinfour, Gson and the errorprone annotations Gson
brings; none of their jars carries a licence file, so each is read at its source; the jar holds no licence
text today; **read 2026-12-22 in the libraries' project files on Maven Central**: JTS core 1.20.0 the Eclipse
Public License 2.0 or the Eclipse Distribution License 1.0, Tinfour 2.2.0, Gson 2.13.2 and
error_prone_annotations 2.41.0 the Apache License 2.0; Tinfour carries one class of JTS,
`org.tinfour.vividsolutions.jts.math.DD`, "Copyright (c) 2016 Martin Davis", under the Eclipse Public License
1.0 and the Eclipse Distribution License 1.0. So three texts beside the GPL's: the EDL 1.0 (JTS taken under
it, not the EPL), the Apache 2.0, and a list of the libraries with version, holder, licence and source; not
yet looked up: whether Gson or the annotations have a NOTICE file to carry) into the jar and the plugin's zip. **For the user**: whether the archive goes into the
public repository (299 of its files hold the home path with the login name, 76 name the machines; no
password, key or mail address was found), as it is, with the path replaced, or kept outside; where the bulk
goes. To do: (1) the scratch tools that measure and run into `tools/`: `kicad_check.sh`,
`mbeval.sh`, `pw.sh`, the bench check's script, `RouteSome`, the mainboard's and Glasgow's run scripts,
`pairs.py`, `starved.py`, `stages.py`, `pall.py`, `psum.py` and their kin (51 files in that `tools/` alone),
the paths they assume made arguments; (2) the patches `tried.md` points to (over a hundred patch files there) into a
tracked directory; (3) the bench's reference as a tracked list of checksums, one for each board's session:
enough for a byte-for-byte check; (4) the baselines' small files (each run's `kicad_check.out`, the last lines
of its log, its properties) tracked, the bulk moved out of `build/` and copied to the second machine; (5) the
licence texts into the jar and the plugin's zip, and the bench boards' sources and licences written down
(P6). **The licence is the GPL, version 3, not "or later"** (the user, 2026-12-22: "It is 3.0"): the README
and the documentation's front page said "or any later version" and are corrected that day; `metadata.json`
said it rightly. **The boards (looked up 2026-12-22, in the Python project's repository as it is now)**: six of the nine
(ALU, blinkSP1, Micromouse2026PCB, RAM Selector Tree, Word of RAM, ulx3s) are byte for byte the ones that
repository had until its commit 3bf4377 of 2026-11-07, "Example boards: the author's own replaced by four
open-source boards ... credited with their licenses", the day after its GPL release. So five are its
author's own designs (ulx3s is EMARD's, its licence in `boards-large/ulx3s.LICENSE.md`), published for a day
under that repository's licence with nothing said of the boards themselves, and then taken out. Its boards
now: pic-programmer (2 layers, 236 pins), lily58-pro (2 layers, 495 pins, 68 keepouts), coldfire (4 layers,
816 pins, QFP) and hackrf-one (4 layers, 1612 pins, QFN, 9 pair nets by name, 9 zones), each a DSN with its
`.kicad_pcb` and `.kicad_pro`, its source and commit named, its licence beside it (CC BY-SA 4.0 for KiCad's
two demos, MIT, CERN-OHL-P 2.0). km11g-big, km11g-small and omnibone-bareboard are exports made here.
**Decided later that day: the five and the bareboard are replaced, the bench as T43 says.** What follows is
how the candidates were found. (The user: "we might consider replacing them with the new set".) km11-2 is the user's own design, as omnibone is (the user, that day).
**Candidates for what the five tested and the four do not (looked up that day, none exported or routed
yet)**: for the dense through-hole board with large nets drawn as traces (RAM Selector Tree 670 pins, nets
of 73, 35, 19; ALU 669 pins, 89), the user's own designs under `~/hobby/git` (their remotes are the user's): `amdcpu-orig` (2 layers, 920
through-hole pads, nets of 94, 63, 28, no zone, not routed, KiCad 10), `cpuexperiment`'s ALU board (494 pads,
nets of 53 and 30, a KiCad 9 file; its repository has a licence file), the second also a file of KiCad 9,
which review 3 misses (L3). **Both may be used, under the GPL version 3** (the user, 2026-12-22: "Both
amdcpu-orig and cpuexperiment can be used. Their license is also GPL 3.0"; `cpuexperiment`'s own repository
carries a GPL 2 text, so the copies here get a line saying version 3 by the user's word). km11g-big and km11g-small: the
GPL version 3 too (the user, 2026-12-22: "km11g's license is GPL-3.0 too"; `boards/README.md`). **omnibone-bareboard leaves the bench with the five** (the user,
2026-12-22: "Yes, leave it out"): it routes 33 of 33 in 2 seconds every run and tells no two versions
apart; pic-programmer has its coarse rules at three times the size; its two tests in `RouterTest` and its
line in `docs/switches/drawing/index.md` move to another quick board. For a cheap board the user named
`hpbone`'s `testcard` (2 layers, 405 pins, 267 connections, both kinds of pad, a zone, its own
`.kicad_dru`); once at the defaults: 261 of 261 in 75 s, KiCad no error and 0 open (`notes/18-review-3.md`):
complete and sound, but no 2-second board. **Timed that day, once each** (`notes/18-review-3.md`):
pic-programmer 4 s, complete; lily58-pro 25 s, 317 of 319; amdcpu-orig 456 s and 7 GB, complete; coldfire
813 s, 326 of 327, **and 199 `track_width` errors in KiCad: a trace narrowed to the board's least width
(0.19812 mm) is written as 0.1981 by the session's rounding** (mended the same day: a width is never rounded down, `Ses.w`). Few boards, each
earning its place (the user, `decisions.md`): which go in is not decided, but **km11g-big stays and
amdcpu-orig is not the stand-in** (the user, 2026-12-22: his own board, and dear; another's is looked for).
Boards by others for that place, once each (`notes/18-review-3.md`): juno-chorus (GPL 3, 14 s), tiny-8088
(GPL 2, 28 s), zx-sizif-128 (MIT, 38 s; KiCad one open where the router says complete, at the poured net),
KiCad's `interf_u` (17 s); all complete with few vias.
**Not the user's** (the user, 2026-12-22; first noted here wrongly as theirs):
`uTracer11` with its `M93X2probe` (4 layers, 1120 pads, zones, a KiCad 8 file) and `KM11.pcb`; it is
another author's repository with a licence file of its own, so it stands with the boards below, not with
the user's. With a stated licence:
KiCad's demo `video` (4 layers, 2118 pads, 912 through-hole, memory buses of 10 pins a net) and, from
PCBench, `zx-sizif-512-ext` (MIT, 2 layers, 774 pads, a KiCad 5 file). For Word of RAM and Micromouse (128
and 113 pins) pic-programmer and PCBWorld do. For blinkSP1's dialect (written by another program: single
quotes, mil, a hexagon in a rectangle) no other such file is on this machine; `IoTest` covers the quote by a
text of its own and the rest by reading the file, so a small fixture written here has to take its place.
The licence of KiCad's demos is stated differently in two places (CC BY-SA 4.0, GPL 3 or later): to look up
in KiCad's own tree before one is taken. (6) **Decided 2026-12-22 (the user, "Agreed")**: the notes, `CLAUDE.md` and
`improvements-2.md` stay tracked (they are public already and hold no secret), `review-3.md` is tracked as
they are, and personal detail (travel, when someone is away) is kept out of tracked files from now on (P8).

### T43

**T43. The boards for the testing gap** (step 2; the review's section 4, B1 to B8). **The bench's boards are
changed (2026-12-22; the user: "do the licenses, then swap the boards. Use the Juno board"; `notes/18-review-3.md`
15:40): nine boards, 712 s a pass where 716.** Stay: km11g-small, ulx3s, km11g-big ("should definitely stay").
In: pic-programmer (4 s, the quick fixture for a test that needs a real file), pico-vga (7 s, four layers with
planes inside), juno-chorus (10 s, through-hole, large nets as traces), lily58-pro (27 s, 2 open: the quick
board that does not complete), rp2040-minimal (28 s, a QFN, a pair, pours), rp2350-pico2-bb48 (118 s, 20 open
and a rule broken). Out: ALU, blinkSP1, Micromouse2026PCB, RAM Selector Tree, Word of RAM (their author's own,
taken out of his project) and omnibone-bareboard. Each new board has its `.kicad_pcb` and `.kicad_pro` beside
the DSN, with **the designers' own rules**, and its source, commit, checksum and licence text
(`boards/README.md`). **The bench check is `tools/bench.sh JAR OUTDIR`** against `tools/bench-reference.sha256`
(recorded with the jar of the swap; km11g-small, km11g-big and ulx3s byte for byte as `day22/bench/arcsdef`;
the run in `day22/bench/nine2`). **Both boards with a USB pair stop after the pairs at the defaults**
(rp2040-minimal and rp2350-pico2-bb48): the bench gives both `-Dwe.pairs.stop=false`, to be taken off when the
router lays such a pair or goes on by itself (T45, P/E items of the stop). **Outside the bench**: coldfire
(816 s) and discretesim-hwtest (276 s, 18 open), for when a routing change is judged; their files are in
`build/` only. Not taken: tiny-8088 (GPL 2 only), amdcpu-orig (the user: his own, and dear), testcard,
zx-sizif-128, `interf_u`, the `cpuexperiment` ALU board but as a KiCad 9 file for the reader. **Few boards, each
earning its place** (the user; `decisions.md`): the wide set of point (1) below is four to six boards at most,
run when a default is decided. **Licences** (read at the sources): pic-programmer CC BY-SA 4.0, lily58-pro and
rp2350-pico2-bb48 MIT, juno-chorus GPL 3, km11g GPL 3 (the user), the two Raspberry Pi boards under its
general grant for design files (that it covers these two files is not confirmed). **The perturbed baseline of
the nine: `day22/perturb/nine`** (81 runs, 35 minutes five at once, every run with `-Dwe.pairs.stop=false`;
`notes/18-review-3.md` 16:20): six boards complete in every run; lily58-pro 317 of 319 in every run and every
variant (two pads no trace can reach under its rules: it moves in vias and copper only); rp2350-pico2-bb48 16
to 20 open and the session's check failing in 4 of 9 runs; juno-chorus the cheap board whose variants move (8
of 36 leave one or two open). The tables of
`docs/switches/` keep the old boards' names: they are records of what was measured then. **Found by the first
runs, for T45 and after**: a trace narrowed to the board's least width is written below it by the session's
rounding (coldfire, 199 errors); the stop after the pairs at a USB connector, with exit 0 (rp2040-minimal,
rp2350-pico2-bb48); 25 clearance errors at a QFN's middle pad that the router's own measure does not see
(rp2350-pico2-bb48); KiCad one open at a pour where the router says complete (zx-sizif-128). The older text: The sets cover the two
ends: PCBWorld's 109 boards have 6 to 101 pins (median 24), 107 of them two layers and none a plane; the bench
is eight two-layer boards and an old ulx3s; the five large boards are all FPGA or SiP boards with a ball array,
and every one is tuned on. **Each new board is measured once at today's defaults (routed, KiCad's count and
check) before any fix of T44 to T58**, so that there is a "before". To do: (1) a set that is measured and
never tuned on (B6): six to ten of the 33 real boards of the autorouter-bench checkout (`boards.md`; 2 to 8
layers, pinned sources and licences), exported with `tools/export_dsn.py`, their zones kept (that bench's own
preparation deletes them), chosen to hold a two-layer and a four-layer microcontroller board (B1), a carrier
with pairs, one of six or eight layers (B5), one with its own rule file; (2) two or three mid-size ones of
them into `boards/`, so that the byte-for-byte check and the perturbed sets hold a board with planes and a
pair (B8, G4); (3) one large board exported with its designers' locked tracks kept, `export_dsn.py` given a
switch for it (B2, L3: no test board holds a single kept wire)
(**the switch is made, 2026-12-22**: `--keep-locked`, `--lock-nets`; the mainboard with the designers' pairs locked runs on
chatelet, `18-review-3.md` 17:46); (4) a board with a fab-house rule file beside
it (B3), and small hand-written fixtures for the reader: a rule file with constraints and conditions the
reader does not take, a drill offset, a zone with a hole, more than 64 rule areas, a file saved by KiCad 8 or
9 (G5, L4, F1 to F9); (5) a high-current board, a converter or motor drivers (B4), for T4 and T7; (6) the
rule for reading results on few seeds written into `DEVELOPMENT.md` (B7; **written 2026-12-22**): "not worse" on five seeds makes a
default, "better" needs more than one seed's difference (`giveBack.rest`'s 11.6 to 11.2 was one seed moving
by two).
**Rounded off 2026-12-23**: twelve boards on the bench (rp2040-devboard, rp2040-devboard-locked and stm32h7-hdmi-sodimm more: a laid
pair, locked copper, six layers and a rule file), KiCad's check of them in `tools/check.sh`, the wide set of four in `tools/wide.sh`.
km11g-small and km11g-big have their KiCad files since the same day (the user's km11-2 project), and ulx3s is the full board from its source, one variant, where it had been the same board with
the wrong rules. `BenchBoardsTest` holds the boards to their projects.

### T44

**T44. The safety net** (step 3). **Done 2026-12-22** (`18-review-3.md`, 17:14): `tools/check.sh` (the
suite, then the bench; nine minutes); a failed variant of either stage in the result, exit status 5, the bench
check fails on it; the switches, version, commit and jar digest in a run's log and JSON; an unknown `-Dwe.*` refused
(`Switches`, `SwitchesTest`); 6, 7 and 8 for an input that cannot be used, no memory, a fault; more than 64 areas a
message; tests for `Perturb.compare`. No hosted CI (the user, 2026-12-22, `decisions.md`). Left: the plugin's new
messages are not tried inside the editor. **For T46**: `Ripup.same` compares the stored gate paths, and they do go
stale on `PlanTest`'s boards; with `-Dwe.x.paths=true` they do not. `PlanTest` compares them only with that switch.

### T46

**T46. The `we.x.*` corrections decided on consistency** (step 5, first; C2). Six corrections of known
stale-state faults are off (`x.paths`, `x.restore`, `x.hold`, `x.catchUp`, `x.hist`, `x.viaApart`), left so
on 2026-12-07 after two mainboard seeds (4 fewer routed, inside the noise). With T44's checker on: do the
faults occur on the bench and in a mainboard run? Those that do become defaults (the rule of 2026-12-01: a
fix of a plain fault is on by default); the rest say why not. **Decided 2026-12-23 (the user): the four
the default, `hist` and `viaApart` off** (`18-review-3.md`, 03:12): `paths`, `restore`, `hold`, `catchUp` together: the bench byte for byte, the mainboard
five seeds KiCad 11.0 open for 11.2, a draw; the default (`restore`'s fault was never seen, a guard).
`hist` (14 and 16 open for 11) and `viaApart` (loses ETH_TRD1) stay off. In the code, the tests and `docs/switches/`; **T46 is done**, next is T47.

### T47

**T47. One set-up of the rules for the window and the command line** (C20). **Done 2026-12-23**: `SetUp`, used by
both; `SetUpTest` compares the two field by field on every bench board (`notes/18-review-3.md`, 09:45).

### T48

**T48. Rule fidelity** (C5, C6, F1 to F3, F5, F6, F9). **Built 2026-12-23** (`notes/18-review-3.md`, 10:00; `docs/using/rules/index.md`): a condition not understood keeps the
larger clearance; `edge_clearance`, `hole_clearance`, `hole_to_hole`, `annular_width`, `hole_size`, `via_diameter` taken (`io.Limits`); the nets KiCad pairs by name are named and
`--pair-names` takes them; zone holes, a pad's `zone_connect`, `F&B.Cu`, locked arcs (KiCad's DSN has only their chord), class widths under the least. Through vias only (F4) stays,
`polyline_path` is not read (said). **Done the same day**: a custom rule may ask less than the board's
minimum clearance, as in KiCad; `seven` over five seeds 4, 4, 4, 5, 5 open in KiCad for 6, 6, 6, 6, 7 (`18-review-3.md`, 10:35).

### T49

The tidy pass and the spoke traces ran after the last internal check (C7, C15), and a run laid on another layer was not
guarded against parting a pour. Built: `realize.LastCheck` (the rules and the planes, before against after),
`PeepholePass.guarded` (made again without what broke something, or given up), `SpokeTraces.guarded` (the trace taken out);
the planes by the stricter estimate (`Planes.strict`). Neither pass has broken anything on any board so far: a net under
them, not a gain. `notes/18-review-3.md` 2026-12-23 11:03.

### T50

T10 in a narrow form (L1, C4): only for the connections still open at the end, what the diagnosis names in their way
lifted, routed, and the plane vias placed again. Built as a trial (`we.giveWay`), measured, taken out: `notes/tried.md`.
The gates' limit of 15 wires does not show in what is left open (no tight gate on an open way holds 15 wires).

### T65

The reports: a stopped run, a pad's net, a pair over a split (2026-12-24; `mainboard-findings-1.md` MF7, MF5, MF3; `18-review-3.md` 13:55). `tools/run_board.sh`
says STOPPED in its result line; a pad no trace can reach is named with its net; `plan.Splits` says where a pair runs over the edge of the plane
beside its layer. The routing is not touched: the bench byte for byte.

### T51

Meanders low and many (2026-12-31).

- **What:** `PairTune.lengthen` tries the fewest bumps first, each up to 1.0 mm high, on the first stretch with room (E1). The usual guidance: about
  twice the pair's gap high, at least three trace widths long, near the end where the mismatch arises. It matters for PCIe and faster, not for Ethernet or USB 2.
- **Now:** built (2026-12-31, in `main`): `we.pairs.tune.low`, off. Half as high on five boards, nearer to where the lengths come apart on the mainboard and cm5io; as many pairs laid, nothing new in KiCad's check.
- **Next:** the user's word on the default. Five whole mainboards: level (-1.08 open a variant, standard error 0.70; KiCad 21 -> 23, no error), no time to speak of; the suite passes with it on. As the default it changes ulx3s's session on the bench.
- **See:** `20-days-from-2026-12-26.md`, 2026-12-31, 03:10; `docs/switches/routing/index.md`.
- **Done:** the default since 2026-12-31 (the user, with these figures before them).

### T52

The pair code's distances in pad pitches or pair widths (2026-12-31).

- **What:** `NEAR` 1.5, `PORT_APART` 8, `FAN_REACH` 4 and `JOIN_REACH` 1 are millimetres found on the mainboard, Glasgow and ulx3s; on a board of another scale they may not fit (E7).
- **Now:** looked into on fourteen boards with pairs of 0.19 to 0.95 mm (2026-12-31): no pair is left out or laid worse for one of them, and the pad distances near a limit are the parts', not the pairs'. A longer `JOIN_REACH` gives the same bytes.
- **Closed** by the user, 2026-12-31, with these figures before them. A board on which one does not fit is a new item.
- **See:** `20-days-from-2026-12-26.md`, 2026-12-31, 03:50.

### T66

- **What:** three causes that narrow the main path of a power net: `Router.branches` gives every plane join of a net its narrowest end,
  `Router.ends` merges a wide pad's end area with a small neighbour's, and a join is no wider than its via (MF2).
- **Now:** the report is done (`plan.Thin`); the width is built (`we.ends.own`, off): each pad an end area of its own width.
- **Measured (2026-12-25):** three mainboards with it on: a third of the narrow main paths mended, where T16's pass mends all of them; 35 open against 30.
- **Closed 2026-12-25:** `we.ends.own` taken out (the user), `tried.md`; T16 and T4 do what it was for.
- **Done when:** the acceptance of MF2 (R2) holds, and no more is open over several seeds.
- **See:** `mainboard-findings-1.md` D2, R2, D8, R5.

### T70

- **What:** where the tidy pass pulls a track straight, a piece of about 0.1 mm can stay between it and the arc it leads to, at an angle (/I08_1 of
  km11g-big at the via of /I28_1; the user, 2026-12-24). And a wide gentle curve is written as short segments, not as an arc (/I06_1 beside it).
- **Next:** first make sure of the cause (`Peephole.LEAST`, `SHARP`); then the straight piece drawn on to where it touches the arc, where that keeps the
  clearance; and a wider tolerance for the arcs (`io.Arcs.MOST_OFF`), the clearance measured on the arc.
- **Done when:** no such piece is left on the bench where there is room, KiCad finds nothing new, and the bench's reference is recorded anew.
- **See:** `18-review-3.md` 2026-12-24, 15:05.

**Done 2026-12-24:** `Peephole` (`touch`, `KINK`, `finer`), `io.Arcs.finer`; the bench's reference recorded anew. **Again the same day** (the user still saw segments): one arc for a turn drawn in several, `Peephole.gather`, `io.Arcs.exact`; bends over 3 degrees on the twelve boards 16 403 to 10 853.

### T71

- **What:** the session file holds tracks and vias only, so a teardrop is written as a fan of short tracks; tools that add up lengths or count tracks
  are misled by them (the reviewer was).
- **Now:** the router's window has "Write teardrops to the SES" (on), the command line `--no-ses-teardrops`; the plugin's own dialog shows neither.
- **Tested 2026-12-24, clean:** the session without teardrops, then teardrops switched on for pads and vias, then KiCad's "Fill All Zones", which draws them.
- **Next:** the plugin does that by itself after the import; a choice to be seen in the UI (KiCad's own, as tracks, none) brings the tracks back, for use with
  other tools (the user, 2026-12-24). A board without zones is still to be tried; the undo step and the pads' own teardrop settings too.
- **See:** `decisions.md` 2026-12-24.

**Done 2026-12-24:** `plugin.py` (`teardrops_on`, `fill_all_zones`), `prepare.py`, the window's `--ses-teardrops` and `--no-ses-teardrops`; documented in `docs/using/kicad-plugin/`.

### T73

KiCad's import leaves the hole of a via of the default size to its net's class: a ball's via, always the board's
smallest, got the larger hole on a supply net (0.45/0.30 for 0.45/0.25), and too narrow a ring. KiCad does so
where the hole is exactly that of the class Default; the session names it 0.001 um larger there (`Ses.holeKept`), so an import by hand
is right too, and the plugin sets the exact hole. Not seen before, for `tools/import_ses.py` always set the
holes. `18-review-3.md` 2026-12-24, 19:14 to 19:20.

### T77

Done 2026-12-24 (`Planes.count`, `Fanout.keptToPlane`). The text as it stood:

- **What:** a locked via was counted as a separate piece on each layer: planes told in pieces, a long trace to mend it, a second via at a pad that had one.
- **Left:** a zone smaller than twice its pad is left out by the DSN reader (J1-39 and J1-40 of the board it was found on).
- **See:** `18-review-3.md` 2026-12-24, 20:46 and 20:50.

### T85

Done 2026-12-26 (8496eb1; `plan.Stitch.Place`, `MainVias.warn`). The reviewer's TF6, asked for by the user: "a person using the router should get a clear note that there is a
problem with that supply track in the sense that the required number of via's could not be placed."

- **What:** where a wide net goes into its plane or changes layer and the vias its width asks do not fit, the router knew it and said one line by net and count on stderr, no place,
  nothing in the notes.
- **Done:** every place the pass looks at is handed back with the vias it has and those asked; a place left short is a warning in the report ("WARNING: N places have fewer vias
  than the width of their trace asks", a line a place: net, pads, place, the counts, what of other nets is in the way or that its own copper has no room) and a remark in the notes;
  the report has the sentence of the pass on the finished board beside the one of the step while the board is drawn. No routing changes: the bench byte for byte.
- **Left:** what is in the way is the copper of other nets at the places tried; a place short for the board's edge or a keep-out says "no room beside it" with no name. The
  reviewer's own board, where the socket's place is, has not been run with it.
- **See:** `20-days-from-2026-12-26.md` 12:54 and 13:35; `docs/using` ("Fewer vias than a wide trace asks"); `~/rr-omnibone/day25/review/today-findings-1.md` TF6, D24.

## Earlier notes of items still open

The whole text each had in `todo.md` on 2026-12-23, before that list was made short. What counts now is in
`todo.md`.

### T2 (open)

**T2. A cleanup pass** (2026-11-23): straighten traces that meander where a straight line would do, and take out
vias a trace no longer needs. See what `Slide` and `redundant` do first. Kin of T26.

### T3 (open)

**T3. Later: `Stitch`'s count by equal copper cross-section**: trace width x thickness against pi x drill x
plating, from the stackup.

### T5 (open)

**T5. C54 and the power FETs (EXT_5V)** on the mainboard: a copper plane there looks out of place, the
high-current line is narrow in places. Not looked at.

### T6 (open)

**T6. Every signal ball of a ball-grid part leaves its footprint.** Escape (3b6cbcf) and the ways out (0d8b3b0)
done; rings 1 to 3 of U1 all leave. Open for other boards: ulx3s's balls once the channels opened.

### T7 (open)

**T7. Width gives way on branches, not on the trunk.** Narrow ends done (`Router.ends`, `pinched`, `squeezed`,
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

### T8b (open)

**T8b. A negotiation in which a pair is changed only if it reconnects properly.** Un-parked 2026-12-16 (the user, for
Glasgow's J6); its stage-1 form (the lifted pairs laid again together) gave nothing, the crowding at J6 is the
line price's (`tried.md`, `11-pairs.md` 2026-12-16 18:45); the stage-2 form (balls walled in by locked pairs:
ulx3s, Glasgow's U8) not begun. Before: **Parked** (the user,
2026-12-13: the expected gain, mainboard about 0 and Glasgow at most the ~8 its pairs cost at U8, against about
a week; first the ways out laid before the pairs, T8). Was (the user, 2026-12-10: after
T8 has the pairs at an acceptable state). In the routing of the rest a laid pair may be moved (ripped up and
laid again) only where it is whole and coupled again afterwards; otherwise it stays as it is.

### T9 (open)

**T9. The drawing.** On the mainboard the first drawing turns a settled state into 600 to 700 violations a run,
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

### T10 (open)

**T10. The router's own vias give way** (plane vias, dog-bones): **parked** (the user, 2026-12-10;
`notes/14-own-vias.md`, `notes/state.md`). The ceiling is high (the whole mainboard with `--fanout-last`: the
best variant 2 and 4 signals open against 17 and 16, but 157 and 161 plane pads without room); the proof is
done; the trial `-Dwe.planes.stubs=true` stays in the tree, off (the whole mainboard: KiCad 6 open in signal
nets against 18, 56 in plane nets against none). If it is taken up again: first the whole-board test of the
contested pads' vias placed first (`day9/first.sh`, prepared, not run; the rule for reading it is in the
journal), then a stub as a connection of the negotiation. A narrow form, only for the connections still open
at the end, is T50 (review 3, 2026-12-22); T10 itself stays parked.

### T11 (open)

**T11. Bus nets** with 10 to 30 traces across their only way (SB*, DBG*); the mainboard's long ways round
(MEM-START-L, 597 mm for 183) are a matter of order: the question for the user on 2026-12-05 (`state.md`).
2026-12-22 (review 3, C4): a gate takes at most 15 wires whatever its width (`Kernel.SLOTS`), with no price and
no diagnosis, and long triangle edges are not split; whether that is what stops these buses is not known. The
count that says so is in T45; what follows from it in T50.

### T12 (open)

**T12. Later: a trace takes the long way round a pad beside its line** (the search costs gate middles).

The first write-up (2026-11-21):

**T12. A trace takes the long way round a pad beside its straight line** (found 2026-11-19, `step5/src/.../Detour.java`):
two pads at (6.2, 2) and (6.2, 18) on an empty 30 x 20 board and a third pad 1.0 x 1.4 at (5, 10): the trace passes the third pad
on its far side (16.6 mm, not 16.0), with or without smoothing, plane or no plane.
**Cause:** the search measures a route from the middle of one gate to the middle of the next (`PlanarMap.edgeMid`, `Kernel.astar`).
The gates on the pad's near side run from its corners to the far board edge, 24 mm long, so their middles are 12 mm off the trace's line
and that side is costed at about 26 mm against 18 mm for the far side. The design names it (risks, item 3: "Length estimate in search
is crude (midpoint to midpoint) ... consider a funnel-based correction if the gap is large"; also its line 935 on vias in large triangles).
It pulls traces out of open space towards short gates, that is towards parts. A candidate for later: cross each gate at the point
nearest the line from the last crossing to the goal. It changes every board's routing, so it needs a full Perturb comparison.
May be part of the mainboard's length ratio of 1.25.

### T15 (open)

**T15. Later: junction replan**: lift every connection with a piece on a via, delete the via, plan them as a group.

### T17 (done 2026-12-26: the earlier notes)

**T17. The via-site cases**: on Glasgow 22 of 54 open were "the via it needs does not fit", 7 of them "no room for
a via site at this point of the triangle" (`topo.Sites`). Also 0086: a via's circle reaching into the channel
beside it, which the capacity model cannot see (`tried.md`, viareach).

### T18 (open)

**T18. Exact against the rule.** Done: `exact.early`, `padArcs`, the margin 0.001, round pads turned, the corner
cut, `grownBase`; **`-Dwe.atRule` (off)** for a passage exactly the rule and routed vias at the rule (ulx3s 462 to
463 of 463, PCBWorld 108). Left: gates of several wires at the rule, 0086, the perturbed bench and the mainboard
for `atRule`.

### T19 (open)

**T19. Unexplained: a smaller margin draws more copper** (km11g-big 6 to 9 % more with `padArcs` at 0.003 to
0.001). Find which variant is kept and why, and whether `padArcs` or the margin does it.

### T20 (open)

**T20. Unexplained: ulx3s takes 30 to 45 min once its ball gaps are open** (8 to 22 min variants). Where the time
goes (`-Dwe.stageTimes=true`, `-Dwe.negLog`). `--fast` leaves out the repair's negotiation rounds.

### T21 (open)

**T21. Boards that flip on any small change**: 0034 (`bridge.merged`, done), 0044 (`wideNarrow`, a knob, off; K = 1 the
candidate), 0086 (routes 10 to 12 of 13 by any sub-micrometre change, cause not found). `wideNarrow` stays a
knob, off (the user, 2026-12-08).

### T23 (open)

**T23. A via or trace in a plane pad's spokes starves its thermal relief. Parked** (the user, 2026-12-13:
looked at, `11-pairs.md` 20:40: two or three of a starved pad's four spoke ways pass other nets' pads, its own
trace and via and other nets' traces take the rest; a fix changes the fan-out of every plane pad on a pour
layer, some days, for KiCad's error count only) (KiCad's `starved_thermal`): Glasgow
90 against the designers' 18, CPArti 49 against 4, ulx3s 40 to 48. Keep traces off a plane pad's spokes, or
count them as KiCad does (`tools/starved.py`). Part of T24 where the pours share the routed layers.

### T24 (open)

**T24. A plane that shares its layer with traces is cut by them.** Step one done: `plan.Planes` counts the groups
as KiCad does. Step two: `planes.join` routes each group cut off as a connection, a default since 2026-12-05
(KiCad's open count down on every board with planes). The layer rule (`planes.dear`) tried, no gain. Left: the
count's misses (LCD1's spokes).

### T25 (open)

**T25. An area that forbids traces and not vias, taken exactly.** Done for the vias the router puts down by
itself (fan-out, dog-bones, stitching: `Obstacle.tracesOnly`, `Room.TRACES_OUT`, 2026-12-03). Left: the
routing's own vias still keep out of it, copper included (the planar map has the area as a hole). On CPArti
no via before the routing changes (the crystal's GND pads are reached by the F.Cu pour); after it not measured.

### T26 (open)

**T26. Long ways round where a straight line with a via at each end would do** (Glasgow: 24 nets at 1.5 times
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

### T34 (open)

**T34. The router's notes shown in KiCad through the plugin** (the user, 2026-12-15: "visit reporting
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

### T35 (open)

**T35. The board tidied when drawn** (the user, 2026-12-17: "a 'peephole' like optimization where these things are fixed, without major effort";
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

### T36 (open)

**T36. A part moved a little, as a suggestion** (the user's idea, 2026-12-18: "If we would be able to 'wriggle' the position of components (like those
capacitors) a small amount, would that help with routing things like this?"). Not for the vias on pads (under U1 the capacitor's pad, 0.96 x 0.91 mm on a
1 mm lattice of 0.45 mm vias, covers a via wherever it is put; elsewhere moving the via is cheaper: `we.planes.offPads`). Where it could pay: a connection
left open for want of a few hundredths of a mm between two parts, a plane pad with no place for its via, a channel between a fine-pitch part and its
neighbour. Form agreed on for now: **a suggestion in the notes** ("moving C12 by 0.2 mm to the left would free this"), worked out from what the diagnosis
already holds of each open connection and each pad without a via (what refuses each place); the router does not move a part itself (a placement's
reasons are not in the board file, and the result would have to go back as moved footprints). **First step, not done:** count on the mainboard's and
ulx3s' open connections and via-less plane pads how many are that close to fitting. Later; after the open connections on the mainboard are looked at.

### T39 (open)

**T39. Two traces of one net side by side into a pad, drawn as one** (the user, 2026-12-19, as T38; it was an open point of T35). The Python's
design 13.3c (`realize/ends.py`): in the drawing only, the trace with the longer way takes the shorter one's where the two stay within a clearance of
each other and part again before the pad, and only where the net then meets itself sharply no more often. **First look (2026-12-19, `16-drawing.md`
18:00, `tools/sidebyside.py`)**: side by side for 0.5 mm or more from a pad: 43 on the mainboard, 9 on ulx3s, 6 on Glasgow; from a via: 71, 7 and 4;
most under 1 mm, the longest 5.55 mm; about 115 mm of the mainboard's 31.5 m. A matter of looks, and at vias as often as at pads. Not built.

### T41 (open)

**T41. Perhaps: slack measured in the drawn traces** (the user, 2026-12-19: "and perhaps the slack measure"). The Python's `bench/slack.py`: for a
routed board, the length each trace has beyond the taut way, by cause (a bend with nothing near it, a bend round a via of its own net, round a via
site nothing uses). A number for the tidy pass (T35) and for T2 and T26. Not started.

### T45 (open)

**T45. The quick wins** (step 4). Each small; none changes a routing, so the bench stays byte for byte, unless said.
**Done 2026-12-22** (`18-review-3.md`, 17:54 on): (2) a `WARNING:` for every custom rule not honoured; (3) the
stitching's report says when its cap of four was what stopped it; (5) `tools/narrow_check.py` reads `10m` as milliohm;
(7) a drill's offset leaves the hole where the pad is; (8, the half) a warning where
the DSN's grid is coarser than the margin; (9) "Known limits" says what is not modelled; (10) the command line's
traps. Beside them, both faults of the routing found by the wide set: a rule on `A.NetClass` for a net of several
classes, and the clearance of another net's class in the pairs' first stage.
(4) The narrowed supply runs of a ball array (`Router`, "drawn narrower than their class") give the worst single run's
length, resistance and current at a 10 C rise (`plan.Carry`). (8) The command line stops where the `.kicad_pcb`
cannot be read; `--dsn-alone` goes on. (11) The stale comments and Python words, the test that could not fail and the
one on the clock. (12, the half) `kicad-plugin/test_core.py`, run by `tools/check.sh`.
Also: a trace's width is never rounded down in the session (coldfire).
**To do**: (6) `corridorCap`'s triangles in a fixed order (C13): **not byte for byte** (a `TreeSet` moves km11g-big: 276
vias for 283, complete both), so a change of the routing, to be judged over perturbed runs or left.
(1) **The gates that hold 15 wires: counted on 2026-12-22** (`runs/night22/c-s0`): seven of the mainboard's eight variants have gates
full at 15 (1 to 9 of them), and km11g-big, km11g-small and lily58-pro have some: the limit bites; it goes to T50. The plugin's work folder (P7) stays after a
run (the user, 2026-12-22: "keep the plugin work folder"): it is there to look into a problem.

### T49 (finished since: its text above, under "Finished")

**T49. A rule check after the last two passes, and their plane guard** (C7, C15). The tidy pass and the spoke
traces run after the last internal check; only the measure of the written session sees them. A run laid anew
on an outer layer by the tidy pass, and a spoke trace, are not guarded against parting a pour; `Planes.count`
holds two fill models and the guard uses the more hopeful one.

### T50 (finished since: its text above, under "Finished")

**T50. T10 in a narrow form; the gate's limit** (L1, C4). The mainboard's open count has stopped moving
(KiCad 11, 11, 12, 11, 11); the log names the router's own vias and plane vias in the way, "its via does not
fit" (T17), traces across the way, and two pads no trace can reach under the rules. Only for the connections
still open at the end: lift the own vias the diagnosis names, route, and place them again. **The odds are not
known** (to be given before runs are spent on it); T10's ceiling runs say there is room (2 and 4 signals open
in the best variant with no plane via on the board, against 17 and 16). T45's count (2026-12-22) shows gates full
at 15 wires in seven of the mainboard's eight variants, on LED, DBG, MA/MD and FPGA lines: long edges split, or more slots. Then T17.

### T51 (finished since: its text above, under "Finished")

**T51. Meanders low and many** (E1). `PairTune.lengthen` tries the fewest bumps first, each up to 1.0 mm
high, legs at the least clearance, on the first straight stretch that fits. The usual guidance: a height of
about twice the pair's gap (0.4 mm on the mainboard), a bump at least three trace widths long, near the end
where the mismatch arises. It matters for PCIe and faster, not for Ethernet or USB 2.

### T52 (finished since: its text above, under "Finished")

**T52. The pair code's distances in pad pitches or pair widths** (E7). `NEAR` 1.5, `FAR_PORT` 6, `PORT_APART`
8, `FAN_REACH` 4, `SHORT` 5, `JOIN_REACH` 1 are millimetres found on the mainboard, Glasgow and ulx3s; on a
board of another scale they may not fit. T43's boards with pairs are its test.

### T53 (open)

**T53. Run time and memory** (L2; kin of T20). 2.5 hours and 16 to 20 GB for the mainboard decide whether the
plugin is usable. Where they go, and what `--fast` and fewer variants cost in open connections; memory is
roughly a variant's copy of the map and its snapshots times the variants at work.

### T54 (open)

**T54. One implementation of "is this copper clear"** (C8, K1 to K5). It exists about eight times (`Drc`,
`Drc.Live`, `Check`, `Smooth`, `Teardrop`, `Relax`, `Peephole`) with different tolerances and models of a
round pad. With it the checks' gaps: hole to hole between a via and a through-hole pad (K2), two wide traces
never compared (K3), a teardrop against another net's (K4), the half micrometre the tolerances leave (K5).

### T55 (open)

**T55. Switches read once a run, not at class load** (C9), so that the suite can run both sides of one and a
coupling ("`channel` never without `moveVias`") is checked in code; the code of the 32 switches of status
"out" removed (about 500 of `Relax.java`'s lines among them).

### T56 (open)

**T56. `routeBoard` cut into stages with a seam** (C10): when a stage is next touched, not a project of its
own. With it: library code that prints and exits by itself.

### T57 (open)

**T57. The smaller hazards, as they are met**: one gate-is-over rule for `Kernel`, `TopoState.fits` and
`overflow` (C11); `TopoState.insert` checks what it is given (C12); the relax memo's missing dependency
(C14); the checkpoint's hand-mirrored locals (C16); a keepout dropped because its box matches a rule area's
(C18).

### T58 (open)

**T58. A pass that spreads traces into free room** (E8). A rubber-band router packs long parallel runs at the
least clearance, where crosstalk comes from. Kin of T2 and T41.

### T59 (open)

**T59. The plugin on Windows and macOS. Not for now** (the user, 2026-12-22: "I will not be able to test on
Windows and MacOS, so these will be solved by the community once that exists"). A known gap: the plugin and the
router are tried on Linux only. What is not known there: `find_python` and the finding of Java, paths with
spaces, line endings, and whether another processor gives the same session byte for byte (review 3, P1: Java's
`Math.sin` and `atan2` may differ in the last bit; not checked). No work is planned; a report from a user on
those systems is where it starts. It was the last open part of T28.

### T60 (open)

**T60. Pairs that shut in the pins of a plain part** (the user, 2026-12-23: yes, next to T50). `pairs.leaveWays` looks at the
balls of grids only; on cm5io the pair PCIE_CLK, laid along connector J7's row on F.Cu, shuts nine pins into one
room (five of six seeds with T45's clearance fix, one of six without; `18-review-3.md`, 2026-12-23 01:00 and 01:47).
After the pairs are laid: ask for every other connection whether it has a way at all with the pairs kept
(`Diagnosis`' "no way at all", at the start instead of the end); where a pair takes the last way of several, lay that
pair again elsewhere. At most about 16 open to win on cm5io (35.3 against 18.8 over six seeds); little expected
on the mainboard; the odds not known. **To judge it on other boards as well: cm5io is of the set never tuned on.**

## The longer texts of open items, taken out of `todo.md` on 2026-12-26

As they stood that morning, when the items were made short again (an item of `todo.md` holds no measurements). What counts now is in `todo.md`.

### T78 (open, 2026-12-26): End areas at an upright fine-pitch chip make the router crawl

- **What:** a chip with fine pins standing upright gives every net an end area of its own, all nearly the same ring round the chip: rp2040-devboard with U1 turned upright
  did not finish. A turned pad is measured by its upright box, so the bench's board, whose U1 stands at 45 degrees, has no end areas and does not show it.
- **Now:** two switches, both off and candidates (worktree `../rr-t78`, branch `t78`, not committed), and the cutting of traces by an area's outline, which took the time, mended for every
  board (the bench byte for byte). `we.ends.shared`: nets whose areas are nearly the same share one; a draw in connections on the turned and the placed board and on seven, seven to fifteen
  times quicker on the first two. `we.ends.toNeck`: a part half or more of whose pads are only pinched gets no end areas, the neck inside its courtyard does it; two connections a run on
  the placed board, a draw on the turned one, nothing changed on the other 23 boards (the mainboard among them). A pad measured by its own width was tried and taken out (`tried.md`).
- **Next:** for the user: whether to commit. Before `ends.shared` can be the default: cparti (8 areas to 6) and the mainboard (29 to 17) with it on. `ends.toNeck` needs no more runs
  (it touches no other board here); whether it becomes the default is the user's. And `endZone`'s "beside the pad", which falls by rounding where a row's gap is the trace's width exactly.
- **See:** `18-review-3.md` 2026-12-25, 16:45 to 18:30; `docs/switches/widths`.

### T67 (open, 2026-12-26): A way out for a pair that cannot change layer

- **What:** with its pairs kept on F.Cu by a rule, the mainboard lays eight of nine: PCIE_REFCLK, six rows inside U1, is walled in by the
  dog-bones of the plane balls beside it. The reference keeps one column between the balls free of vias.
- **Next:** before the dog-bones are placed, keep a column free for such a pair (built, `../rr-t67`); then two traces through a lane that fits
  them exactly, the pair's leads at U1 (T18): the margin between them shuts it. With `--margin 0` the pair is laid; how to do it is for the user to say.
- **See:** `18-review-3.md` 2026-12-24, "a rule that keeps nets off a layer". The same on the reviewer's own board (`today-findings-1.md` TF2, D18).

### T69 (open, 2026-12-26): A pour on a trace layer as a target

- **What:** neighbouring pins that stick 0.06 mm over the border of U10's two pours made the router leave both out; so U10-6 of EXT_5V stayed open, and
  U10-5 was called unreachable though its pour joins it (MF5). T5 names the same place.
- **Now:** built (`we.pours.join`, off): such pads are cut out of the pour with their clearance, what is left is copper to end on. EXT_5V joined in KiCad.
- **Done:** the suite with it on; rp2350-pico2-bb48, better over nine perturbed runs.
- **Next:** the mainboard is run (seeds 0, 3, 4): a draw on the whole board (32 open to 30 with the last try), U10-6 joined in all three, but EXT_IN in four pieces at C52 in two of three. Not a default as it is.
  **The cause is found** (2026-12-25, 21:56): a zone's edges are judged as ways out by a stub from its middle at the width there (`geom.Exits.exitWindows`), 2 mm wide and 8 mm long for this one, so every edge beside the chip is a wall.
  Tried (`Pad.island`, behind the switch): the edge judged where the trace comes in; at the chip alone EXT_IN is whole, without a via. Left, and the switch's own cost: with both zones hard copper three
  signal traces share one lane of 1.3 mm where they need 1.4, so one or two stay open there. To judge it: whole mainboards with the trial (chatelet). Also to do: a trace that ends on a zone stops at its edge instead of running on to
  the zone's middle. cparti with the switch on: 64, 66, 65 open, no gain.
  Small: a pour drawn with a strip narrower than its own least width, nothing cut from it, still counts as one piece (`Pours.cut`; R7).
- **Also (the user, 2026-12-25):** a trace that ends on such a zone overlaps it over the trace's full width. Test place: EXT_5V's zone at U10 and the 2 mm trace
  to Q3, which touch at a corner, some 0.3 mm of copper, and nothing reports it (`18-review-3.md` 2026-12-25, T7's finding 5). MF11 of the second findings. **Built: `we.pours.overlap`** (off, a candidate; `PourEnds`,
  worktree `../rr-t69b`): on six finished mainboards the three touches mended, KiCad the same; for the reviewer to check, then the user's word on the default.
- **See:** `mainboard-findings-1.md` D5; `18-review-3.md` 2026-12-24, 15:20.

### T68 (open, 2026-12-26): The laying of the pairs: chance and detours

- **What:** small changes of the board decide which pairs are laid (9, 8 and 7 of 9 on three versions; MF1), and with the pairs on one layer some go
  far round (MPU_PCIE_RX five times the reference's length).
- **Next:** a perturbed set of the pairs' stage alone, on chatelet; then why the detours arise. T64's "one laying" holds for the seeds only. The warning for a pair three times as long as its pads are apart is built (`Cli.pairLong`, 2026-12-25; TF3, D19): 313.5 mm between pads 37.7 mm apart, 8.3 times; no benchmark run has one over 1.71. And what a pair's way closes for others: one laid through the inside of a socket, one that fences the module's area (TF1).
- **Also (the user, 2026-12-25):** a pair keeps its full width and spacing up to its pads, narrower only where there is no room, both traces over the same stretch; the side it comes in from chosen so that its
  leads are short and make no loop. And a cleanup of the laid pairs before the rest is routed (their suggestion): each pair laid once more by itself, the others standing, without its necks and from any side, kept if it is better; the lengths tuned
  after that. Nothing mends a pair later: it is locked copper for the rest of the run, and the tidying at the end leaves pairs alone. Test place: ETH_TRD1 and TRD0 at J1601 (`runs/day25/t7/jack.png`; `18-review-3.md` 2026-12-25, T7's findings 26 and 27).
- **See:** `mainboard-findings-1.md` MF1, D1, R5; `18-review-3.md` 2026-12-24. The narrow pairs are MF12 of the second findings (74 mm at 0.1 mm, the reference 35).

### T18 (open, 2026-12-26): Exact against the rule: what is left

- **What:** gates of several wires at the rule; 0086; the perturbed bench and the mainboard for `-Dwe.atRule` (off;
  a passage exactly the rule, ulx3s 462 to 463 of 463 when tried).
- **Now:** `we.atRule.gates` is built (off, `../rr-t18`, not committed). The suite with it on, the bench with it off the same; the perturbed bench with it on is read (2026-12-25, 21:58): seven boards the same, three 2 to 3 connections
  worse over nine runs, rp2350-pico2-bb48 16 better, ulx3s 35 worse, the last two against baselines of older code.
  Those two run with it off at the same jar (23:10): rp2350-pico2-bb48 171 open to 155 (better in 7 of 9), ulx3s 71 to 97 (worse in 6 of 9).
- **Next:** why it loses, before anything is taken out (the user, 2026-12-25; `decisions.md`). **The larger part is found (2026-12-26):** 16 of ulx3s' 26 are two +3V3 balls (U1-P9, U1-P10) whose plans go to via points where no
  via may stand: the search judges a point by a grid of 0.25 mm, placing judges it exactly. With only exact points offered (a trial, one run) the two are joined with the switch on. That is a weakness of the search without the switch
  too. So: build it properly (a switch; the grid knows which cells an outline cuts, only those ask), then the perturbed bench with it alone and with `we.atRule.gates`. Then the same reading of the three boards that lose 2 or 3.
- **See:** `18-review-3.md` 2026-12-25, 23:26, and 2026-12-26, 10:45 and 11:22; `runs/day26/t18`.

## The order as it was written on 2026-12-22

Agreed with the user on 2026-12-22: review 3's order of work (`review-3.md`, section 5; the user: "This is
fine", then "so that the next steps will follow the review's decided order"). It replaces the order of
2026-12-12 and 12-13; change it here when the order changes. Each step makes the next safer or cheaper: what is
in git cannot be lost while the rest is changed; the new boards are measured before any fix, so the fixes are
judged on them and not fitted to them; the safety net makes a fault show before the larger changes are made.

1. **T42**, the basics, into git (T14 is part of it). **Done 2026-12-22.**
2. **T43**, the boards for the testing gap; each new board measured once at today's defaults before any fix.
   **The bench's part done 2026-12-22** (nine boards, the reference, the perturbed baseline); left of it: the
   wide set (six boards, being measured on the second machine since 2026-12-22 17:28), a board with locked tracks kept. **The reader's
   fixtures are made (2026-12-22, `KicadFixturesTest`)**; the high-current board is buildbotics-controller, of the wide set.
3. **T44**, the safety net. **Done 2026-12-22.**
4. **T45**, the quick wins. **Next**, after what is left of T43.
5. The larger issues, in this order, each judged by runs on the old boards and the new: **T46** (the `we.x.*`
   corrections decided on consistency; **done 2026-12-23**), **T47** (one set-up of the rules for the window and the command line),
   **T48** (rule fidelity; built 2026-12-23), **T49** (a rule check after the last two passes), **T50** (T10 in a narrow form, with
   the gate's limit of 15 wires: T45's count shows it bites), **T60** (pairs that shut in a plain part's pins; the
   user, 2026-12-23) and then **T17**, **T4** (vias by current at plane
   pads), **T51** (meanders low and many), **T52** (the pair code's distances), **T53** (run time and memory),
   **T54** (one clearance check), **T55** (switches read once a run), **T56** (`routeBoard` in stages, when a
   stage is next touched), **T57** (the smaller hazards, as they are met), **T58** (traces spread into free room).
6. The order before the review stands behind steps 1 to 4; where it falls among step 5's items is not set (the
   review left them where the list has them): **T7**, a connection necked along its way (**paused** 2026-12-15
   while the user looks at the mainboard's narrow runs; the principles so far in `decisions.md`); **T9** (left:
   the repair's part, what turns a violation into an open connection, not studied; T1 is closed); **T26**,
   Glasgow's long ways round.
7. Lower (the review): T39, T41, T36, T26's knobs, T19. "Later" items (T3, T12, T15) and "only if needed" (T16)
   after that; T34 later (the user, 2026-12-15); T10, T8b and T23 parked; T59 (the plugin on Windows and macOS)
   not for now, the community's; in T8 Glasgow's J6, `pairs.neck`,
   Bank C's Vin and a sweep of the price parked.

## The longer texts of open items, taken out of `todo.md` on 2026-12-30

As they stood in `todo.md`; what counts now is there.

### T68 (open, 2026-12-30): The laying of the pairs: chance and detours

- **What:** small changes of the board decide which pairs are laid (9, 8 and 7 of 9 on three versions; MF1), and with the pairs on one layer some go
  far round (MPU_PCIE_RX five times the reference's length). Nothing mends a pair later: it is locked copper for the rest of the run, and the tidying leaves pairs alone.
- **Now:** a warning for a pair three times as long as its pads are apart (`Cli.pairLong`, in `main`). `we.pairs.shorten` (off, in `main`): a long pair is laid again
  with the pairs in its way; on the mainboard's pairs alone the longest come back to about the reference's length. One laying is one draw: it is judged on perturbed runs.
  **2026-12-26, the artefacts at the jack** (in `main`; the user: thinning "should not be needed at all, or only at the very end"): four switches, judged by the pairs' stage
  alone on the mainboard. `pairs.neckPitch` (on): both traces of a pair change width over the same stretch. `pairs.cleanup` (off): a neck comes off where the pair can be laid without it at most
  10 mm longer (the user's limit). `pairs.leadsFree` (off): the leads do not pay for crossed lines, which ends ETH_TRD0's loop round a pad. `pairs.leadsWide` (off): the leads are narrow only where
  the pair has a neck, and the necks are given once more after the later stages. With all four: nine of nine pairs, KiCad no error, no Ethernet pair thin but ETH_TRD0 at J1601; the whole check passed.
- **Next:** the whole mainboard with all four lost (seed 0: 15 open for 11, per variant 199 for 160). `main` at its defaults, three seeds, is in and shows no loss (`state.md`); now, as the loss must be explained before anything is taken out (`decisions.md`), which of `cleanup`, `leadsFree` and `leadsWide` costs, and what their copper takes at J1603. Why ETH_TRD0 cannot be laid without its neck at J1601 (`laidTogether` does not say), and
  a lead narrow only where it has to be. Not looked into: why a pair laid with no neck is not laid with a larger one; PCIE_FPGA_TX's 1 to 2 mm at 0.1 mm at U1; the thin, wide, thin
  sequence where a pair runs along an area's edge. Further: a perturbed set of the pairs' stage alone; why the detours arise. T64's "one laying" holds for the seeds only.
- **2026-12-28: the ninth pair hangs on one last resort.** /mpu/ETH_TRD2 is laid on the mainboard only by "plane vias moved off their way", after its neck and its turn have failed; with the trial `we.x.viaKeeps` that failed too
  on seeds 0 and 4, and the pair was routed as two loose nets, out of its skew (KiCad's error). So any change of the search can cost the pair: **before a mainboard's figures are read, look whether its log says "kept: 9 of 9"** (the
  performance session). Why the pair cannot be laid sooner is to be found out here.
- **Also (the user, 2026-12-25):** a pair keeps its full width and spacing up to its pads, narrower only where there is no room, both traces over the same stretch; the side it
  comes in from chosen so that its leads are short and make no loop. And a cleanup of the laid pairs before the rest is routed: each pair laid once more by itself, the others
  standing, without its necks and from any side, kept if it is better; the lengths tuned after that. Test place: ETH_TRD1 and TRD0 at J1601 (`runs/day25/t7/jack.png`).
  What a pair's way closes for others: one laid through the inside of a socket, one that fences the module's area (TF1).
- **See:** `20-days-from-2026-12-26.md`, 15:00 to 19:15; `runs/day26/necks` (`ses_look.py`, `ses_widths.py`, the pictures `jack-*.png`, `trd0-thin.png`); `docs/switches/routing/` in the worktree;
  `mainboard-findings-1.md` MF1, D1, R5; `18-review-3.md` 2026-12-24, 19:52 to 21:09, and 2026-12-25 (T7's findings 26 and 27; `pairLong`). The narrow pairs are MF12 of the second findings.

### T72 (open, 2026-12-30): Why a mainboard run costs half as much computing again

- **Another session does this one** (the user, 2026-12-26: "We will do t72 by a different session"; since 2026-12-27 the session `rr-performance`); it is not in the order above.
- **What:** the same board and seed took 88 700 s of computing on 2026-12-23 and 138 300 s in T63's set on 2026-12-24; the tests take days, so this matters (the
  user, 2026-12-24). What counts is the speed of the tests (the user, 2026-12-27): memory low enough for three runs at heat 8.
- **Now:** the parallel collector (`tools/run_board.sh`, the mainboard in 12 GB) took most of it. In `main`'s way (checked, the router session merges it): the search's two table commits, the map's log packed (a variant
  holds two fifths less), the heap's smaller child without a branch; with them three runs at heat 8 take 0.6 to 0.7 of the time of two heats of four. On the branch since (3be0c89, 537dde1; the whole check passed, 2026-12-27 15:20): the pairs laid alone kept with the checkpoints (`pairs.ckpt`; `--go-on` takes them up, `--pairs-from DIR` takes another run's: a candidate that leaves the pairs as they
  were skips the pairs' stage), and the ways of a pair's lead tried by the run's workers at once (the start of a mainboard run 482 s where it took 645 on pere). All five bench boards with pairs gave the same session laid, taken and gone on. Read ahead in the search gained nothing (`tried.md`).
- **Next: the direction from 2026-12-29** (put to the user as the order of work; the user: "Write this down as the next direction for the performance process"). Runs have become slower: T63 costs about 8 %
  (reckoned) and T94 next to nothing since its check is kept by triangle (journal, 2026-12-29, 19:40), against `adapt`'s tenth of a run; 64 % of a run is the repairs and what follows. **First what is in flight** (the journal, 2026-12-29,
  11:40, has the commands): the handover of `--checkpoint-keep-settle` (done, in `main`), and `we.x.repVias=replan` judged on the new baseline (done: left off). **Then, in this order:**

  1. **Win back what T63 and T94 cost, with no routing changed:** profile a mainboard variant on the new `main`, make the new checks cheaper; each change judged by the bench's bytes alone.
     **T94's check: closed**, in `main` with T94 (journal, 2026-12-29, 19:40). **T63's check: closed, 2026-12-29, 19:10.** The exact test of the via points is 11 % of the negotiation's cycles by
     instruction; its cells in flat arrays gave the same bytes and no gain (`tried.md`); the rule lookup the recorder showed was not real.
  **From 2026-12-29, 18:36 (the user; `decisions.md`): the single-run speed work is parked after T63's check (closed), and what is left is the time of testing, in the order the user agreed (18:41): the seeds, trials of one stage, a set that stops itself, how many runs at once, one queue, a small board.**
  - **Testing, 1: the seeds that repeat variants: out** (the user, 2026-12-29; `tried.md`): one variant in twenty of a set is twice, and a step that parts them is too wide.
  - **Testing, 2: a trial ended at the first drawing. In `main`.** `UNTIL=drawn tools/trial.sh ... pairs`, read by `tools/trial_read.py` against the baseline's whole runs with no control run (shown:
    the baseline's jar gives its stage lines again), a third of a run's time. A screen: a "no" may be taken from it, a "yes" goes on to whole runs. Not with mode `whole`: `-Dwe.stopAt=drawn` ends the pairs'
    own routings too.
  - **Testing, 3: a set that stops itself. In `main`** (the user, 2026-12-29: the reckoning always, the stop on request). After every seed `tools/trial.sh` logs what the seeds still to come
    would have to average for a "yes"; `STOP=4` ends the set when that is more than four standard errors from the seeds so far, not before the second seed. Only for a "no". Its first uses are to be watched
    (a seed's variants are not independent draws) before it becomes the habit.
  - **Testing, 4: how many at once: answered, nothing to make.** A whole race at heat 8 keeps 7.0 GB alive of the 7.5 GB a 9 GB heap gives its old generation, so the heap is at its floor: chatelet
    five at once, pere two in 25 GB (three in 38). A trial whose processor time rises without a cause: its `gc.log` first.
  - **Testing, 5: one queue over the machines: not made.** pere and chatelet give the same routing, so a set is split by hand, seed by seed (the journal, 2026-12-29, 22:36, has the recipe); pere adds six
    tenths of chatelet at night.
  - **Testing, 6: a part of the mainboard: a loss as tried** (`tried.md`): the FPGA's nets alone take 45 % of a race's computing and its whole memory and show half the open connections a second that the
    whole board shows. Not tried: the other nets' traces as fixed copper (a day; the user's word first).
  - **Next:** nothing: this session's work stops here (the user, 2026-12-30: "Yes"; `decisions.md`). **The trial baseline is in** (2026-12-30): `chatelet:~/git/routing/rr-perf/c-base/runs/base`, `main` 1a6e702, the BASE of every trial (`state.md` has its figures). A whole five-seed set is 1:38 to 1:49 on chatelet. The one large piece left in a variant is the repair rounds' legalising and drawing of the whole board for a few moved wires (the journal, 2026-12-30): parked with the rest.
  - **Known of the method (2026-12-29):** a lone run is variant 0 of its seed's race, and five variants 0 are not a sample of a race's eight (the router session's lone tails said the opposite of its set); no command line makes another variant (`--cost h_weight` acts on more than a variant's weighting does).
  - **Parked, single run** (what was measured: the journal, 2026-12-29, 17:15, 18:21, 18:33): the end of a run (290 s of passes on the kept board after the variant is finished; the slide, fill and hooks after the
    last repair, 14 % of a variant; one repair round in seven changes nothing, 8 % of a tail, a judged trial); what a find tries for a via (about 143 000 points for 1.2 vias used; `Kernel.viaPoints`' own lines 14 %
    of the negotiation's cycles); the wires' nets as an array by wire (the router session's code); the search itself.
  The aim stays a mainboard under an hour, and what counts is the time of a trial. (The order of 2026-12-28 is closed: the repairs' rule is the default, the best state and the finder's bound are out, `tried.md`;
  the proof of `we.x.padArrival`, T91, stays open and is told to the router session before the finder is touched.)
- **The aim restated** (the user, 2026-12-28, evening: "I agree to keep T72 open restated as you said"): what counts is the time of a trial, not of a lone variant; T72 stays open until each remaining gain is in use
  or ruled out. In use: late-stage trials from kept checkpoints (a five-seed trial of the repairs in about 1.5 hours of pere, four times as sharp as five whole runs), `we.repair.negotiate=adapt` (the default, not
  yet committed). Out (the user, 2026-12-29): the finder's bound. Out too (the user, 2026-12-29): a repair round's settling without the via-removing pass (`we.x.repVias=replan`: the mean level, the kept board worse; `tried.md`). **Made in the night of 2026-12-28, not committed:** `tools/trial.sh` with `tools/trial_read.py`
  (a trial against a baseline in one command: `tail`, `settle`, `pairs`, `whole`; read the agreed way), and `--checkpoint-keep-settle` (worktree `~/git/routing/rr-settle`: each variant's state kept as its
  negotiation left it). **Next:** the user's word on both; the next baseline made with both keeps, which is the mainboard's proof of the second.
- **The aim** (the user, 2026-12-27, 16:20: "we should aim to get mainboard from 1:21 to under 1"): a whole lone variant of the benchmark mainboard (seed 0, `--portfolio 1 --workers 1`, pere, two fast cores). The 1:21 was a
  loaded afternoon's; in a quiet hour the branch as committed takes 1:01 and the working tree's speed-only set 0:56, so the aim's quarter less is about 0:46. On a machine that is otherwise idle the working tree's variant takes 0:53, with the three switches judged 0:43 to 0:45. **A lone
  variant's time moves by a tenth with what else runs: compare by perf's instruction count** (`runs/day27/lone8.sh`; the same jar twice differs by half a percent), large pages by its cycles.
- **Done when:** that variant runs a quarter faster than the branch as committed, and how the sets are run (how many at once, heap, heat) follows from the trial.
- **See:** `18-review-3.md` 2026-12-24, 16:00; `20-days-from-2026-12-26.md`, 13:06, 21:10, "the speed of a run" and 2026-12-27 "the speed of a set of tests"; the findings R1 to R34 (`runs/day26/runtime/findings.md` of the worktree
  `abstract-mapping-shell`, not in git); the day's runs and scripts: `runs/day27/` of the worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`.

### T93 (open, 2026-12-30): A find ends with none though it had found a route

- **What:** `Paths.find` keeps the cheapest route only, and gives nothing when the way to it cannot be read back on an earlier layer (it crosses a gate twice). A dearer route it had is lost, and the cheapest one's cost
  was the bound of every later search. Found by the performance session (F3, 2026-12-27): 3.6 and 4 % of the finds on the two rp2040-devboards, 0.1 to 1.4 % on three other boards.
- **Now:** `we.x.readable` (off, branch `t93-readable`): a route becomes the best only when its whole chain reads back. One search's own null for its last piece stays as it is (`Search.read` says why).
  The perturbed bench (2026-12-28): 9 runs more routed, 53 the same, 11 fewer; no violation. stm32h7 over the variants 85 open for 170, but four unrelated trials all
  take 56 to 85 off that figure, so it is the off side's runs that were unlucky; ulx3s 85 open for 71. Undecided: ulx3s alone
  swings by about 8 open over its nine runs when nothing is changed (the performance session's null set, only another seed, reads like a trial: 13 / 87 / 8, stm32h7 over the variants 93 fewer).
  **Five mainboards (seeds 0 to 4):** KiCad 11, 8, 15, 12, 15 open (61) for 7, 14, 8, 3, 9 (41), per variant 165, 149, 163, 141, 166 (784) for 127, 160, 134, 109, 165 (695); no KiCad error, 9 of 9 pairs on all. Worse on four seeds of
  five, 13 % over the variants (t 1.9 over the five seeds: likely a loss, not shown beyond chance). **It stays off.**
  **Where it goes wrong:** a find that gave nothing left its connection open; now it lays it over others. After the negotiation, five seeds: 986 open for 1358, but 9205 over-full gates for 5102, and the key it judges by 11612 for 7109, worse on every seed; it then stalls.
  **It does not only need longer** (`we.neg.stall=16`, seeds 0 and 3, 2026-12-28): the key is then worse on 15 of 16 variants and by as much as at 8 (92 on average, both). What is open at the end does not follow it: 274 over the variants with the switch for 311
  without, KiCad 12 and 15 for 7 and 10; two seeds, within what seeds swing.
- **Next:** why the later finds are laid over others and stay there; after T94's second half (the search's room at a corner made the gate's), which decides which ways the search takes for free. It corrects a flaw, so it goes in once it is no longer much worse. Judged apart from T91.
- **See:** `~/git/routing/rr-1/.claude/worktrees/drifting-spinning-beaver/runs/day27/finder/findings.md`, F3; `runs/day27/t91` beside it (the counts).

### T95 (open, 2026-12-30): A cheaper or sharper test than five or ten whole mainboards

- **What:** the user, 2026-12-28: judging on noise makes the results random, so the test has to change; ten seeds stay possible only if nothing else is found, and the effort goes into an alternative or into making the
  mainboard test a whole lot cheaper (`decisions.md`). The performance session's.
- **Now:** measured: 85 % of the variance of a variant's open count is between the variants of one run and 15 % between seeds, so what counts is how many variants are run and what one costs; a variant's state after
  the first settling predicts its end weakly (r 0.47), the repairs after the drawing being half the time and half the noise; the two-layer bench boards do not show two known losses of the mainboard (`we.x.stall=4`,
  T93), and boards without its features show nothing; of the bench only ulx3s moves the mainboard's way (the calibration, ended). Of the repairs: a negotiation that begins with connections open is thrown away on
  the boards that leave connections open and kept on the boards that route nearly in full; `we.x.repNeg=adapt` (a trial switch, not committed: negotiate until one of the variant's negotiations is put back, then only
  with at most two open; **committed, off: c759044**) leaves the second kind byte for byte as it is (59 of 63 perturbed runs, ulx3s and km11g-big all 18) and takes 11.5 % off a mainboard variant with the same
  routing. The first kept-checkpoint trials on the mainboard reproduce the whole run. **Running (pere, to about 20:30):** the new baseline's seeds 0 to 4 gone on from their kept checkpoints, seed 0 also unchanged
  as the control (`runs/day28/goon/goon2.sh`; the journal's entry of 18:49 has how it is read and taken on). **The measure of such a trial is agreed** (`decisions.md`, 2026-12-28): the difference a variant over all
  forty, pair by pair. **The night of 2026-12-28:** a trial from kept checkpoints is four times as sharp as whole runs (it shows 0.6 open a variant in 1.5 hours of pere); `tools/trial.sh` and
  `tools/trial_read.py` run and read one; `--checkpoint-keep-settle` gives the settling and the drawing the same; the mean a variant does not see a narrower spread, which costs the best of eight (the
  finder's bound), so the reader prints both; the unchanged baseline on seeds 5 to 9 is not shown to differ from seeds 0 to 4; a seed is a weak source of difference (70 different variants in ten seeds). **Owed to the user:** a region of the mainboard proposed as a small test board, with a scripted way to cut it.
- **Next, in this order:** (1) the repairs made cheaper and steadier, which cuts a variant's cost and its noise: `adapt`'s mainboard check read (`runs/day28/goon/cmp.py`), then the user's word on a default; the best state kept
  (`we.t1.bestRepair`: level on the bench, three connections on one mainboard variant) from the new baseline's kept checkpoints; the whole-board settling; (2) a trial that
  changes only a late stage started from the baseline's checkpoints of the stage before, so that only the tail is run and the two arms share everything before it (`--checkpoint-keep-repair` keeps each variant's state at the start of its repairs: built 2026-12-28, the next baseline runs get it); (3) a board with the mainboard's features that runs in
  minutes: ulx3s as a race, a part of the mainboard itself (the FPGA with its escape and a few pairs), each calibrated against the known losses; (4) the statistics said before a trial: what difference it can show.
- **Done when:** a trial of the usual size gets an answer that is not noise in a few hours of one machine, or it is shown that only more seeds can do it.
- **See:** `20-days-from-2026-12-26.md`, 2026-12-28, 11:20 to 12:20 and 14:13 to 16:55; `runs/day28/repairs/findings.md`; `runs/day28/repbench` (`negs.py`, `rules.py`).

## T94, the earlier notes (moved from `todo.md`, 2026-12-29)

- **What:** most plans that are refused are refused for "no room beside the via" (59 % on a lone mainboard variant, 74 % on the bench): `Kernel.roomy` counts the new via's keep-off at a corner of its triangle, not that of a
  via standing there, which `Sites.capacityOf` does take off. Planning again after a refusal is 20 % of a lone mainboard variant's time. Found by the performance session (F4, 2026-12-27), which has it in hand.
- **Now:** a trial, `we.x.viaKeeps` (off, that session's working tree). One run each: stm32h7 all routed for 2 open, refusals a third, 182 s for 326; km11g-big all routed both, 12 more vias. The perturbed bench: 13 runs more
  routed, 85 the same, 10 fewer, fewer vias on most boards, no violation. Three mainboards: KiCad 12, 12, 9 open for
  7, 3, 9, per variant 140, 123, 116 (379) for 127, 109, 165 (401); one `skew_out_of_range` error at seeds 0 and 4, which the baseline has not. Seeds 0 and 4 again with the pairs' stage left as it is: 9 of 9 pairs, no error, 15 and 12 open, per variant 137 and 148; seeds 1 and 2: 11 and 12 open, per variant 129 and 147. **Five seeds: per variant 684 for 695, no difference; but KiCad 15, 11, 12, 12, 12 open (62) for 7, 14, 8, 3, 9 (41):** its variants lie closer together and none is under 11,
  where the baseline has 3, 7, 8 and 9. Not shown to be more than chance, not to be ignored. **Not proposed.**
  **Where it goes:** after the negotiation fewer connections are open (1195 for 1358 over the forty variants) but more gates are over-full (5795 for 5103): by the key it judges by it ends worse on every seed (7746 for 7109). The settling takes the overfill
  out and ends level (766 for 779). Its time: the walls were read against an older jar and say nothing; lone variants of one jar 20 and 6 % fewer
  instructions, and 9 % more, at seeds 3, 4 and 1. A second trial that foresees more refusals, `we.x.viaSpokes`, showed no gain (within what the bench swings by itself: 11 more, 80 the same, 17 fewer;
  ulx3s 70 open for 62): it takes away via points the commit would have taken.
  **The whole correction** (`we.x.viaRoom`, off, 2026-12-28, `../rr-t94`): the search reckons the gates as the commit does, load, nearer copper and local rules; checked by vias made in the middle of three boards' routing: none offered that does not hold. Its five mainboards: KiCad 54 open for 43, per variant 738 for 707 (t 0.6): no difference shown. It took about 40 % more processor time: the check itself, mostly repeated questions (not the 7 % said first). Mended: the same bytes, 36 568 s to 29 453 s at seed 4 on pere.
- **Next:** the user's word on the commit and on the default (a proper name then, `we.x.viaKeeps` out). Then T63 with T18's `we.viaPoints.exact`.
- **See:** `~/git/routing/rr-1/.claude/worktrees/drifting-spinning-beaver/runs/day27/finder/findings.md`, F4.

## T63, the earlier notes (moved from `todo.md`, 2026-12-29)

- **What:** where a via may stand is reckoned with the widest clearance of any class, for every net; one class of
  1 mm takes the room from all (cm5io). `-Dwe.ownClearance`, `-Dwe.ownClearance.vias`, off.
- **Now:** built, in `main`; cm5io over six seeds a clear gain, most with `.vias`; at today's `main` 43 open to 7 (2026-12-26). **The mainboard, seeds 0, 3 and 4 against the baseline of
  2026-12-27** (2026-12-28, 9 of 9 pairs and no KiCad error on all): over the variants 387 with `ownClearance`, 397 with both, 401 without; KiCad's count of the best variant 12, 8, 6 (26) and 10, 11, 9 (30) for 7, 3, 9 (19).
  After the negotiation the key it judges by is 15 and 17 % lower (3642 and 3561 for 4295), better on every seed. So level over the variants. **The best variant is not only luck with both switches:** with
  the three older mainboards (2026-12-24: 15, 15, 14 for 11, 13, 13) it is worse in five of six and level in one, 3 more a board (t 2.6); `ownClearance` alone 5, 5 and -3. Why the best variant loses while the sum does not is not known.
  **The proof** (2026-12-28, every asked via point against the rule itself): of the points where a via holds, today's search can use 35 % on cm5io, 76 % with `ownClearance`, 87 % with both; on the mainboard 73, 79 and 81 %. The suite passes with either.
  **Mended and complete** (2026-12-28, `../rr-t63v`, branch `t63-room`, not committed): the region of a via where local rules hold is reckoned from the copper itself (`geom.ViaRegion`), T18's exact points in it, out of the pairs' stage. **Five mainboards: 596 open for 707 over the variants, KiCad 38 for 43, no error, 8 % more
  processor time.** Suite passes on and off; the bench nothing new to KiCad.
- **Next:** the user's word on the commit and on the default (proper names, T18's switch with it).
- **See:** `notes/18-review-3.md` 2026-12-23, "T63"; 2026-12-24 16:31, 21:39; `20-days-from-2026-12-26.md` 22:50, 22:53; `cite:rr-night/runs/night`.

## T94. The search's room beside a via (done 2026-12-29)

`we.viaRoom`, the default since 2026-12-29 (0b55a1e): the search counts the room beside a via as the laying does. Level at the end (1303 open for 1305 over the variants of ten mainboards); its check a word a triangle, -3.2 % of processor time on the one
seed measured. Several seeds were not measured: the figure decides nothing, and the next mainboard runs show the time by themselves. Journal, 2026-12-29, 19:40 and 19:50.
Seen beside it: km11g-small's J1-AC2, now T100.

## T78. End areas at an upright fine-pitch chip make the router crawl

- **What:** a chip with fine pins standing upright gives every net an end area of its own, all nearly the same ring round the chip: rp2040-devboard with U1 turned upright
  did not finish. A turned pad is measured by its upright box, so the bench's board, whose U1 stands at 45 degrees, has no end areas and does not show it.
- **Now:** in `main` since 2026-12-25, two switches: `we.ends.toNeck` (a part most of whose pads are only pinched gets no end areas, the neck inside its courtyard does it;
  **the default since 2026-12-26**) and `we.ends.shared` (nets whose areas are nearly the same share one; off). The cutting of traces by an area's outline, which took the time, is mended for every board. A pad measured by
  its own width was tried and taken out (`tried.md`).
- **Done 2026-12-29** (both switches the default; the turned board 21 s where it was not done in 12 minutes): `ends.shared`: the mainboard with it on against the baseline at the same jar (chatelet, `rr-t78/mb.sh` and `rr-t43/runs-base`): three seeds are in (KiCad 37 open on both sides, per variant 388 for 472, 8 % less computing); cparti over three seeds is a draw. **The default since 2026-12-26** (the user).
  And `endZone`'s "beside the pad", which falls by rounding where a row's gap is the trace's width exactly. Mended with its test (set 1, 2026-12-28); it changes one area on the mainboard (the user, 2026-12-28: a fix for a true defect must go in, its consequences are considered when they occur).
- **See:** `18-review-3.md` 2026-12-25, 16:45 to 20:57; `20-days-from-2026-12-26.md` (cparti's three seeds); `docs/switches/widths`.

## T97. The connections the mainboard leaves open run after run (done 2026-12-30)

- **What:** 25 connections were about half of all that stayed open, several with the same figure at the same place every time: a mistake made again, not chance.
- **The first three** (2026-12-29): `we.keepFits`, `we.capPiece`, `we.mendPlaces`. **The last four** (2026-12-30): `we.repair.holds` (a gap the repair narrowed was wide again at the next via that changed; this is what gains), `we.repair.floor`, `we.capEmpty`, `we.cutLine`.
- **Why `we.repair.tightest` helps the small board and not the mainboard:** on a full board the tightest gap is the one others need as well. It stays off.
- **`FPGA-TS4-L` and `/level/Q-S4-4`** were open in none of 80 variants, `JTAG_TDI` in 1 of 40.
- **Left, no item of its own:** `SB15` is open in 17 of 40 variants (8 before): four times too near its neighbour at 138.2 -148.7, twelve times with no way, not looked into; `/power/EN_EXT` at U10 is a lack of room;
  the faults grow in the later rounds of the drawing's repair (the journal, 2026-12-30, 02:50).
- **See:** the journal, 2026-12-28, 22:20 to 2026-12-29, 07:15, and 2026-12-29, 22:20 to 2026-12-30, 04:10.

## T95. A cheaper or sharper test than five or ten whole mainboards (done 2026-12-30)

- **What:** judging on noise makes the results random, so the test has to change (the user, 2026-12-28).
- **Now:** a trial is read variant by variant over the 40 of five seeds, the mean with its standard error, KiCad as the guard (`decisions.md`, 2026-12-29); T97 was judged so: -4.66 a variant, standard error 0.83. A whole set takes under two hours on chatelet, one from kept checkpoints less. A small part of the mainboard as the test: tried, a loss (`tried.md`).
- **Closed** by the user, 2026-12-30: a set of five gives an answer that is not noise in under two hours of one machine (T97: more than five standard errors).
- **See:** `20-days-from-2026-12-26.md`, 2026-12-28, 11:20 to 18:49, and 2026-12-29, 22:36 and 23:13; the earlier text in `done.md`.

## T18 and T67, the earlier notes (moved from `todo.md`, 2026-12-31)

### T18 (open, 2026-12-31): Exact against the rule: what is left

- **What:** gates of several wires at the rule; 0086; the perturbed bench and the mainboard for `-Dwe.atRule`.
- **Now:** `we.atRule.gates` is built (off, `../rr-t18`, not committed): alone it gains on one board of the perturbed bench and loses on four, ulx3s the most; **with `we.viaPoints.exact` the two are the best side (open 385 to 342 over the twelve boards, 2026-12-26), one board a connection a run worse (rp2040-devboard-locked).** Why, before anything is taken
  out (the user, 2026-12-25; `decisions.md`): **the larger part is found (2026-12-26).** Most of ulx3s' loss is two supply balls whose plans go to via points where no via may stand:
  the search judges a point by a grid of 0.25 mm, placing judges it exactly. That is a weakness of the search without the switch too. `we.viaPoints.exact` is built for it (off, the
  same worktree, with its tests): a point of a cell an outline passes through is told exactly, from the pieces of outline in the cell. On ulx3s, one run each way: with the gates on
  the two balls are joined and the run is no slower; with the gates off it takes twice the rounds.
- **Next:** the refusals of this kind that are left with the switch (most likely a point in no triangle of a layer, the refusal's other
  cause); the mainboard with both switches, several seeds, against the baseline at today's `main`; why rp2040-devboard-locked loses with them and why ulx3s takes twice the rounds; the switch's documentation. Three quarters of the bench's refused plans are refused for "no room beside the via": T94.
- **See:** `18-review-3.md` 2026-12-25, 13:30 to 23:46; `20-days-from-2026-12-26.md`; `runs/day26/t18`, `runs/day26/exact`, `runs/day26/placelog`.


### T67 (parked, 2026-12-31): A way out for a pair that cannot change layer

- **What:** with its pairs kept on F.Cu by a rule, the mainboard lays eight of nine: PCIE_REFCLK, six rows inside U1, is walled in by the
  dog-bones of the plane balls beside it. The reference keeps one column between the balls free of vias.
- **Now:** two things built, neither committed. A column kept free for such a pair before the dog-bones are placed (`../rr-t67`). And `we.planes.viaGap=MM` (`../rr-gap`, branch
  `t67-gap`): a plane pad's via at least that far from its pad; at 0.1 mm it gains nothing on the bench as a general distance. On three benchmark mainboards two of three have clearly
  fewer open, but /mpu/ETH_TRD1 ends far outside its skew limit in all three: not a default as it is.
- **Next:** with `viaGap=0.1` J1603-2's plane via moves into the lane ETH_TRD1 needs and the pair is given up (found 2026-12-26): the gap together with the column kept free, or only where no pair's lane is beside the pad (kin of T79). Two traces through a lane that fits them exactly (the
  pair's leads at U1) is decided (the user, 2026-12-25: the gap counted by the rule itself, not a smaller margin) and is T18's `we.atRule.gates`: with it the width no longer shuts PCIE_REFCLK in, but its N lead finds its way crossed by
  the pair's own P and PCIE_FPGA_TX. So this waits for T18's mainboards; then which lead takes which lane.
- **See:** `18-review-3.md` 2026-12-24, "a rule that keeps nets off a layer", 19:49 to 20:45 (`viaGap`), and 2026-12-25 13:07; `20-days-from-2026-12-26.md` (the three mainboards). The same on the reviewer's own board (`today-findings-1.md` TF2, D18).

## Done on 2027-01-01 (moved from `todo.md`)

### T111. Traces side by side at the edge of an area, drawn as if all were outside it

- **What:** of several traces past a corner all were held to the rules where the farthest runs; near U1's outline the inner ones were drawn 0.351 mm apart for 0.316.
- **Now:** mended, `we.keepEach`, on by default on branch `t111-keep`, with a test. 6 % fewer faults in the first drawings of five mainboards.
- **Done:** in `main` on 2027-01-01 (6d306df, the user's yes): five whole mainboards with both, 294 open over the variants for 336, KiCad 16 for 24, SB15 at U1-M2 open in 1 of 40 for 17, 2.6 minutes more a run; the bench recorded anew, the whole check passed.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-01, 07:00.

### T113. Two traces that part, one drawn past the point where the other reaches its pad

- **What:** nothing kept a trace off the point where its neighbour reaches its pad, if it passed no corner of that pad. SB14 and SB15 at ball M2: open in 23 of the baseline's 40 variants.
- **Now:** mended, `we.keepParted`, on by default on branch `t111-keep`, with a test. At M2 the fault is gone from the first drawings (7 of 16 to 0).
- **Done:** in `main` on 2027-01-01 (6d306df, the user's yes): five whole mainboards with both, 294 open over the variants for 336, KiCad 16 for 24, SB15 at U1-M2 open in 1 of 40 for 17, 2.6 minutes more a run; the bench recorded anew, the whole check passed.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-01, 09:00.

### T84. The documentation's pictures draw the zones

- **What:** a picture without its zones shows a trace or a via into a zone as ending in nothing: the nine spoke traces of rp2040-devboard on the comparison page looked like leftovers (the user, 2026-12-25).
- **Done:** closed on 2027-01-01 by the user, who saw the first picture again (`runs/from-rr-t69b/t84/`): "Close and leave as is. Zones cannot be drawn like that." `tools/pictures/BoardPicture.java --zones` stays, off; no page is drawn with it. The comparison page's caption says what the nine stubs are.
- **See:** `tools/pictures/README.md`; `18-review-3.md`, 2026-12-25.

### T92. A pair's two vias between the rows of a connector

- **What:** a pair that ends between the rows had its last bits routed after the ground vias, and went outside the connector (ETH_TRD0 at J1603; the user, 2026-12-27).
- **Done:** `we.pairs.channelVias` places both vias and their traces to the pins with the end. The default, in `main` since 2027-01-01 (c29562e, with T103; the user's word), after the whole check. Five whole mainboards with T103: level (331 open for 317, KiCad 20 for 17).
- **See:** `20-days-from-2026-12-26.md`, "a pair's two vias between the rows", and 2027-01-01, 07:50 and 09:40.

### T103. Pairs that cannot cross under a connector

- **What:** cm5io laid 19 of its 32 pairs: nine of the others have to get to the other side of the module's connector, two connectors in one footprint with four rows, which `pairs.channel` did not know.
- **Done:** `we.pairs.rowsTwoByTwo` mends that. The default, in `main` since 2027-01-01 (c29562e, with T92; the user's word), after the whole check (655 tests, the bench the reference's bytes). cm5io with both: 29 pairs of 32, KiCad 7, 10, 8 open for 9, 9, 9, and 215 open over the variants for 258. Of the nineteen boards here no other has such a part.
- **See:** `20-days-from-2026-12-26.md`, 2026-12-31, 11:38 to 12:20, and 2027-01-01, 07:50 and 09:40.

### T106. A gap counted full for a trace that ends at its edge

- **What:** the router counted a wide trace beside a pad it ends on as if it kept half its extra width from that pad; the drawing never does. On cm5io five of the twelve pairs not laid stopped at one gap for that.
- **Now:** mended in the count, a via's room and the search (branch `t106-owncount`), with tests that fail without it. A real defect: it goes in (the user, 2026-12-31).
- **Done:** in `main` since 2027-01-01 (338867d, the user's word), the four together: 336 open over the 40 variants of five mainboards for 309 (SE 0.69 a variant: level), KiCad 24 for 15.
- **See:** the journal, 2026-12-31, 16:15.

### T108. A pair whose P and N would cross at an end

- **What:** a pair's way is searched as one wide trace; which side P arrives on is seen only afterwards, and a pair that arrives the wrong way round is refused. The mainboard's ETH_TRD2 hung on that: T106 lost it on four of five.
- **Now:** the race counted a crossed pair as routed and could keep it before a variant that lays it; mended (branch `t108-sides`, merged into `t92-ways`), and ETH_TRD2 is laid. It goes in as the mend of a real defect.
- **Done:** in `main` since 2027-01-01 (338867d, the user's word), the four together: 336 open over the 40 variants of five mainboards for 309 (SE 0.69 a variant: level), KiCad 24 for 15.
- **See:** `20-days-from-2026-12-26.md`, 2026-12-31, 20:45, 21:15 and 21:50.

### T109. The pairs' laying shuts in a pad of another net

- **What:** the pairs are laid first, alone, and the laying takes no account of the ways out of the pads it passes. On the mainboard MPU_PCIE_CLK beside R50-1 left some 4 % too little room for a trace of 0.6 mm, and two connections of `/mpu/MPU_3V3` stayed open in all 40 variants. A laying is shared by all variants, so one such place costs every one.
- **Now:** `we.pairs.leaveWide`, the default on branch `t110-ownvia`: a pad shut in (the planes' vias counted) keeps a trace's width free round it, or where that costs a pair, has its connection laid with the pairs. Finds and mends both pads known (R50-1, and J1604-104 on `main` with `rr-helper`'s `we.planes.arraySites`); a laying that shuts nothing in stays the same.
- **Done:** in `main` since 2027-01-01 (338867d, the user's word), the four together: 336 open over the 40 variants of five mainboards for 309 (SE 0.69 a variant: level), KiCad 24 for 15.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-01, 00:05, 00:50, 04:00 and 05:00.

### T110. A wide trace beside a via of its own net

- **What:** it was counted as needing no room there, also on its other side; a via was then put in where the trace had no way left, and the trace was dropped at the end (the mainboard's SD_3V3 at C1603).
- **Now:** mended, branch `t110-ownvia`, with a test; the suite passes. A real defect.
- **Done:** in `main` since 2027-01-01 (338867d, the user's word), the four together: 336 open over the 40 variants of five mainboards for 309 (SE 0.69 a variant: level), KiCad 24 for 15.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-01, 04:10.

### T112. A thin trace beside a wide one, where the wide one's narrow end stops

- **What:** a wide trace is narrow round the pad it ends on; a thin one beside it is spaced for the narrow piece and comes too near the wide one right behind the area's edge (EXT_PRESENT beside EXT_5V at C54-1: 0.57 mm for 1.30; `/mpu/MPU_3V3` at R49-1).
- **Now:** in nearly every variant's first drawing; at the end one connection open in 5 to 8 variants of 40. `rr-helper`'s trial of a cut that grows wide was worse over all.
- **Found (2027-01-01):** there is room (the board east of the thin trace is empty). A small board has the fault in its first drawing and the drawing's own repair mends it there (`WideNeighbourTest`, branch `t112-shoulder`, `../rr-t112`); on the mainboard the same repair leaves it.
- **Cause (2027-01-01):** the repair's disc goes round the wide trace's point inside its end area, too far from the fault to hold the thin trace there, and is refused; nothing else pushes. **The mend** is on the branch (`we.cutWiden`, 7891bdc): a disc round the point where the other changes its width, where no other disc was taken.
- **Next:** five mainboards for "not worse" (it can win a tenth of a connection a variant, which a set cannot show), after the set of the three; its whole check passed and no bench board changes.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-01, 07:00.
- **Done (2027-01-01):** five whole mainboards against the baseline of that day: 274 open over the variants for 331 (-1.43 a variant, SE 0.50), KiCad 11 for 19; merged into `main` with the user's yes (779b102). Journal, 2027-01-01, "T112's five are in and better".

### T114. A ground plane called joined that KiCad finds cut

- **What:** on ulx3s (bench, with T111 and T113) traces cut U3-2, C3-2, C4-2, C5-2 and RB1-1 with their vias off from GND on all three layers. KiCad counts it open; the router's count (`Planes.count`) says "246 pads, joined", so nothing tries to mend it. Not T100: there the report names the pin.
- **Now:** the cause is found. The board has rule areas that keep a fill out; the count the routing goes by leaves them out of the fill only in its strict form (`Planes.strict`). North of RB1-1 on B.Cu it has fill inside such an area, which joins two pieces KiCad keeps apart. (The reading of 09:20, a piece on F.Cu, was of another routing.)
- **Next:** the mend is made (`we.planes.keptOut`, branch `t114-nofill`, `../rr-t114`), with a test on a small board. On the bench only ulx3s routes differently (KiCad 6 open, as recorded); ulx3s with T113 and the mend has KiCad 6 open for 7, the island joined. Documented; a picture is owed. **Not into `main` before the new baseline** (the user, 2027-01-01): then five mainboards against it (the mainboard has 3 such areas).
- **See:** `20-days-from-2026-12-26.md`, 2027-01-01, 09:20 and 09:40; `../rr-t111/runs/gnd3` (`tools/path2.py`, `near.py`, `gap.py`, `isl2.py`).
- **Done (2027-01-01):** `we.planes.keptOut` in `main` by the merge of `small-1` (40b5b9d), with the user's yes; ulx3s's reference recorded (KiCad 6 open for 7). On the mainboard it ran only inside the set of three (level). A picture for its documentation is still owed.


### T118. An outer layer typed "power" that carries parts

- **What:** a layer the DSN types as power carries no traces; where it is an outer layer with SMD pads on it, those pads cannot be reached at all and the board stays open (the board collection, 2027-01-01: 19 of 757 boards type an outer layer so; three small ones go from 52/132, 3/84 and 104/110 to complete with `--route-power-layers`, KiCad finding nothing). The log then blames the pads' clearance, which is not the cause.
- **Now:** the rule is decided (the user, 2027-01-01: "Outer layers with SMD pads are routed"): an outer layer typed power that carries surface-mount pads is a signal layer, traces are routed on it and a zone on it is a pour traces may cut; inner layers typed power stay planes; the log says so in one line. Nothing made yet. First of the small-board items after the crash fix and T114.
- **Next:** make it; the five power boards of the working set complete and clean by KiCad; the bench and the suite.
- **See:** `board-collection/_findings/2027-01-01-outer-power-layers/findings.md`; `docs/using/planes/index.md`.
- **Done (2027-01-01):** the rule the user chose ("Outer layers with SMD pads are routed") is `we.outerPower`, in `main` by the merge of `small-1` (40b5b9d). Four boards of the collection: 52/132, 3/84, 7/56, 0/87 become 132/132, 131/131, 55/56, 88/91 (KiCad 0, 0, 1, 3 open). afriorbit's board, whose power layer has through-hole pads only, gets `--route-power-layers` as its own rule in the working set.

### T121. Two ends on pads that stand nearer than two traces may come

- **What:** a board's rule lets copper come to 0.1 mm of one part's pads (`A.memberOfFootprint('U7') || B.memberOfFootprint('U7')`), where two traces keep 0.2. The rule is read rightly. The fault: each of two neighbouring pads (0.2 wide, 0.15 apart) got an end, or a stub to its plane's via, as wide as itself, and the two lay 0.148 to 0.19 from each other: 3 clearance errors by KiCad.
- **How:** mended on branch `t121-ends` (`../rr-t121`, b0df1d2; `we.endsBeside`, on, with a test and the documentation): the end, the fan-out's stub and the tidy step's stub are narrower than the pad by what the two lack between them, down to the board's least width. The board (sina-yeganeh's lora-gps-tracker): no clearance error by KiCad, 87 of 93 routed (5 open by KiCad for 4 with the three errors).
- **Done:** merged into `main` by `small-2` (2a7d4a3, 2027-01-01, the user's yes) after the whole check. The other boards with copper errors by KiCad are T123.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-01, "a custom rule by footprint" and "T121 made"; `runs/day0101/t121`.

### T122. Three boards of the collection that end in a fault

- **What:** esc4in1 ("Overlay input is mixed-dimension" in the count of a plane's pieces), retro-tv (a `TopologyException` in the last try's copper test), glasgow ("no routable free space": a rule area forbids tracks over the whole board, and its designer routed in it).
- **Done (2027-01-01, in `main` 6d59c9c):** all three mended, with tests: the overlays take the areas of a mixed collection, the intersection test falls back to the robust one, and a layer with no room is said as the input's doing with `--ignore-keepouts` named. The two boards routed with it: see the journal.
- **The whole check:** 670 tests, the bench the reference's bytes, KiCad as recorded. glasgow gets `--ignore-keepouts` in the collection's `router-args.json` (`rr-newboards`).
- **See:** `20-days-from-2026-12-26.md`, 2027-01-01, "three crashes"; `board-collection/_findings/2027-01-01-three-crashes`; `runs/day0101/crash2`.

### T120. A track a hair too near an arc of the board's edge (done 2027-01-01, on `collection`)

`we.edgeArcs` (on): a round cut-out or notch of the edge is the board file's circle or arc itself, not the DSN's
straight pieces, which lie in the cut. garden36's 22 tracks at 0.498 to 0.4991 for 0.5 and ap3000's 3 are gone; of the
bench boards stm32h7-hdmi-sodimm routes differently (complete by KiCad, was 1 open). Journal: 2027-01-01, "the night,
first part". On `collection` 5413aef, waiting for the user's word on `main`.

### T126. KiCad's own teardrops reach into areas closed to tracks (done 2027-01-02)

- **What:** the plugin has KiCad draw the teardrops, which does not look at rule areas: 6 errors on the mainboard (`items_not_allowed`), at the card edge's fingers.
- **It is a fault of KiCad, not of the router:** its check takes a teardrop as a track, its drawing of them never asks whether a track may be there (10.0.9, and the development version of 2027-01-02). **Not reported, on purpose** (the user: only together with a solution; `decisions.md`). Near it in KiCad's list: #13264 (the same for areas closed to copper fill, mended in 7.0) and #12171.
- **Done:** the plugin turns the teardrops off at the pads and vias where one would reach in (`teardrops.py`, `teardrops_on`), and a remark in the window of notes names them. When KiCad minds the areas itself, both can go.
- **Left:** an area that a custom rule (`disallow track`) closes is not looked at, nor are the teardrops between two tracks, which the plugin does not turn on.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-02, 13:30; `runs/day0102/t126`.
