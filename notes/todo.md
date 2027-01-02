# To do

What is still to be done, **in the order it will be done**: the first item is next. Agreed with the user on
2026-12-22 (review 3's order); to change the order, move the item.

- **Finished items** are in [`done.md`](done.md), with the long working notes of the open ones ("Earlier notes").
- **An item keeps its number** for good, wherever it stands. A new one takes the next free number: **T128**.
- **An item is short**: *What* it is, *Now* (where it stands), *Next* (the next step), *See* (the evidence).
  Measurements go in the journal, not here. When it is done, move it to `done.md`.
- **The order from 2027-01-01, 17:10 (the user): the small boards first**, by the board collection's working set (`board-collection/_findings/2027-01-01-working-set/findings.md`), the larger numbers first (the user, 2027-01-02): **T127, the pairs (T68, T124), the gap class**, then T117's rest; T123 is in `main` with low leftovers, T119's first part, T121, T122 and T126 are in `main`. The walled-in class and the exposed pads are `rr-helper`'s (T107). The mainboard's five run once a day on what is in `main`, as the guard (chatelet, from 2027-01-03); no mainboard run for a single change. T18 is parked. Done on 2027-01-01: T92, T103, T106, T108, T109, T110, T112, T114, T118; before them T51 and T52 (2026-12-31), T93, T95 and T97 (2026-12-30).
- Codes such as C7, E2, L1 are findings of review 3 (`review-3.md`); MF1 to MF8 are those on the mainboard (`mainboard-findings-1.md`), MF9 to MF16 those of the second look (`runs/day25/findings-2/mainboard-findings-2.md`, not in git; `via_in_pad.py` and `planeres.py` are beside it); TF1 to TF6 those on the reviewer's own board (`~/rr-omnibone/day25/review/today-findings-1.md`).

| Group | Items, in order |
|---|---|
| [1. In order](#1-in-order) | **The small boards (the user, 2027-01-01): T127, T68 and T124 (the pairs on the small boards), the gap class, T117; T107 (the session `rr-helper`: the walled-in class)**; then T125, T60, T69, T115, T53, T54, T55, T56, T57, T58; **T72** rests until a baseline goes over a time limit |
| [2. After those, or in between](#2-after-those-or-in-between) | T7 (under way with the user), T9, T26, T45 |
| [3. No place set yet](#3-no-place-set-yet) | T80, T81, T82 (from the reviewer's second findings, 2026-12-25), T83, T2, T5, T6, T11, T20, T21, T24, T25, T74, T75, T76, T79, T35, T61, T62, T86 (the comparison's finding, 2026-12-26), T88 (the comparison's, 2026-12-26), T89 (the pictures left), T90 (the search loop in Rust, measured: the user, 2026-12-27), T91 (the finder's order dependence: the performance session's finding, 2026-12-27), T100 (a ground pin cut off from the fill, 2026-12-29), T101 (T93's mend in the whole search, with `rr-helper`, 2026-12-30), T116 (mutation runs of the tests: a separate session on the laptop, the user, 2027-01-01) |
| [4. Lower](#4-lower) | T39, T41, T36, T19, then T3, T12, T15, T34 |
| [5. Parked](#5-parked) | T18 (2027-01-01), T8, T8b, T64, T67, T10, T23, T59, T87 |

## 1. In order

Each is judged by runs on the old boards and the new.

### T127. The fast boards with the most open: ends with no way out at all

- **What:** half of the 349 connections open on the small boards under 120 s were on five boards their designers routed whole: flashkeeper--fpga 53 and --fpga-notab 37, ttdbv3-fpga-ice40up5k 36, meerya-dev 28, machxo2-kicad-board 20.
- **Now:** in `main` (2027-01-02): `we.viaInPad=all` (a via on every small pad, where the board's owner asks for it) takes the flashkeepers to 15 and 10; a rule with the designer's sizes under U6 takes machxo2 to 1; `--via` mended (the session had the DSN's via size).
- **Next:** in the collection: `-Dwe.viaInPad=all` for the two flashkeepers, machxo2's `.kicad_dru` (`archive/t127`) beside its board. Then meerya: its small vias at IC1 alone (a via on a ball takes the default size, whatever its net's class): 1 open with them on the whole board, which is looser than its designer's. Then `all` on the boards whose designers put many vias on small pads (cp-som-one, qssc, sunsprouthub). ttdbv3 is T119's second part.
- **See:** journal, 2027-01-02, 15:50; `archive/t127`.

### T72. The time of a mainboard run, held under its limit

- **What:** the limit (the user, 2026-12-30 and 31, `decisions.md`): a run in a set of five on chatelet 2:20; a lone variant is the early warning, about 1:20 on chatelet, 50 minutes on pere. `main` with T68: 51:03 and 2:01; before it 43:37 and 1:42.
- **Now:** each step gives the same session byte for byte. Both sets are in `main` (the second since 2026-12-31): a lone variant on chatelet 1:19:05 before T72, 1:05:00 with the first, 58:43 with three of the second's four steps. On pere: 51:03, 39:43 and, with all four, 35:24. Five whole mainboards at once there: the baseline's sessions, 1:42 on average (2:01 before T72).
- **Next:** one lone variant on an idle chatelet, to make its 1:20 firm. What is left was looked at and is small (the counts of the planes in the last passes, about half a minute a run) or gave nothing (`tried.md`): then T72 rests until a baseline goes over a limit.
- **The heap (2026-12-31):** at `-Xmx9g` all eight variants repairing at once filled it, and seed 4 of T101's five took 2:41 by the collector alone. 3 of the 8 GB in use were what it takes to undo changes nothing goes back to; dropped (`Sites.forget`): at most 4.9 GB in use, the same session; in `main` since 2026-12-31. A run goes in `-Xmx7g` (8.7 GB of room for 10.7; the same session). Next: whether six at once on chatelet end sooner than five.
- **See:** `20-days-from-2026-12-26.md`, 2026-12-29, 17:15 to 18:33 and 22:36, and 2026-12-30, 11:20, 18:40 and 21:15; the earlier text in `done.md`.

### T68. The laying of the pairs: chance and detours

- **What:** small changes of the board decide which pairs are laid (MF1), and with the pairs on one layer some go far round. Nothing mends a pair later: it is locked copper for the rest of the run. And
  (the user, 2026-12-25) a pair keeps its full width and spacing up to its pads, narrower only where there is no room, both traces over the same stretch.
- **Now:** `we.pairs.cleanup`, `leadsFree`, `leadsWide` and `fanTurn` are the default (2026-12-30): no Ethernet pair is narrow anywhere on the mainboard, five mainboards level. `we.pairs.shorten` (off): one laying is one draw, to be judged on perturbed runs.
- **Next, not before T18 (the user, 2027-01-01, once the present figures were known), a speed item for when a baseline nears its time limit:** the pairs' stage takes 700 to 745 s of a mainboard run now (five at once on chatelet, the baseline of 2027-01-01), 375 to 392 s of it the clean-up: fifteen tries of about 25 s, five kept; PCIE_MPU_TX is laid again six times for nothing, MPU_PCIE_RX three times. The 1400 s and 820 s of 2026-12-30 were before T72's second set. What is left to win: the tries of one pair prepare the whole board anew each time. **Before a mainboard's figures are read, look whether its log says "kept: 9 of 9".**
- **Not looked into:** why a pair laid with no neck is not laid with a larger one; the thin, wide, thin sequence along an area's edge; why the detours arise; what a pair's way closes for others (TF1).
- **From the small boards (kawa, 2027-01-02):** what shuts F1-1 and U3-5 in is the pair's branches (the joins to the further pads at its end), laid and locked with it. A trial, `we.pairs.branches=false` (branch `t68-kawa`, `../rr-t68k`), leaves them to the rest: kawa 4 open to 2, 27 small boards 138 to 132, four of them worse by one. Next: those four over perturbed runs, the whole check, then to the user.
- **Also to look into:** pairs the log calls laid that KiCad finds open (kiwisdr's AIN, voxsense's VOX_CLK_P; in `main` too).
- **See:** `20-days-from-2026-12-26.md`, 2026-12-26, 15:00 to 19:15, and 2026-12-30; `mainboard-findings-1.md` MF1, D1, R5; the earlier text in `done.md`.

### T60. Pairs that shut in the pins of a plain part

- **What:** the pairs, laid first and locked, take room the other connections need. `pairs.leaveWays` looks at the balls of grids only.
- **Now:** counted anew (2026-12-30): cm5io has KiCad 12, 14, 14 open with the pairs and 2, 2, 2 without. No single pair is the cause: the three USB3 pairs together cost the most. With T68's four switches each seed has a laying of its own, all of 19 pairs, and **6, 7 and 19 open: which laying is drawn decides**, and the count of lines crossed does not tell the good from the bad.
  Tried and lost: a place kept free for each shut-in pin (`pairs.leavePads`, `tried.md`); a pair crossed by many lines laid again by itself (`archive/t60/makeWay.patch`).
- **The mainboard with `we.planes.stubFits` (2027-01-02), looked into:** no fault of the switch. The pairs are laid another way by chance (the via that turns it is far from every pair), and the two pads named shut in (U1601-6, C1602-2) have room for a via beside them: T124.
- **Next:** T103 is in `main` (cm5io lays 29 pairs of 32 with it and gains little by KiCad): what the pairs shut in there is to be counted anew. Several layings, the best kept (T64), is parked (2026-12-31).
- **Odds:** not known. Judge it on other boards too: cm5io is of the set never tuned on.
- **Also (the comparison session, 2026-12-26, one run each):** cm5io has 43 open with the pairs and 3 without them (`we.pairs=false`). Two pairs laid first take the lane inside the module's connector that six others need, a
  second place beside J7.
- **See:** `18-review-3.md` 2026-12-23 01:00, 01:47 and "T60 counted"; `~/git/routing/rr-1/runs/freerouting/cm5io-report/report.md` (not in git).

### T125. A pair laid with one trace far longer than the other

- **What:** phaseloom's /I is laid with 21.6 mm beside 5.0, where the limit is 0.13 and the designer has 20.6 beside 17.7. Its nets have four pads each, and the pair is laid between two of them.
- **Now:** the harm it did is mended (in `main`, 2027-01-02): the pairs are laid again for the pins they shut in beside a loose pair too, and no pair is spoilt for it. 1 open for 5.
- **Next:** how the length of a net with more than two pads is to be counted for a pair (the whole net, or the way between the pair's ends), then whether such a laying is worth keeping. Kin of T68 (kawa's pair D) and T60.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-02, 11:05 and 11:50.

### T124. A pad with room for a via is called shut in by the pairs

- **What:** the check for pads the pairs shut in (T109, `we.pairs.leaveWide`, `Context.reached`) counts what a trace reaches on one layer and knows no via. A pad in a pocket large enough for a via is named, the pairs are laid again for it, and the clean-up refuses layings that have one (`pinsShut`).
- **Now:** found on the mainboard (U1601-6, C1602-2); nothing changed.
- **Next:** a pocket in which a via of the net fits counts as a way out. It moves the pairs' laying, so it is judged like any change of the routing; cm5io, where the rounds cost most, is the board to begin with.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-02, 10:35; `runs/day0102/stubs`.

### T69. A pour on a trace layer as a target

- **What:** neighbouring pins that stick 0.06 mm over the border of U10's two pours make the router leave both pours out: U10-5 (EXT_IN) and U10-6 (EXT_5V) are called unreachable though their pour touches them. **8 of the 23 connections open on `main`'s five mainboards stand at U10** (2026-12-31).
- **Now:** `we.pours.join` (off, in `main`) makes such a pour copper to end on. With the three mends of branch `t69-end` (not in `main`) three mainboards were worse: the zone made solid shuts out one of the three nets that pass its edge beside U10. **It stays off** (the user, 2027-01-01).
- **Next:** T115. The branch's mends wait for it; one of them (the last try goes round a pour it would part) acts with the switch off too and needs mainboards of its own before `main`. From the reviewer's R7: a pour drawn with a strip narrower than its least width stays one island.
- **See:** the journal on branch `t69-end`, 2026-12-31, 16:30 and 22:10; `mainboard-findings-1.md` D5, R7; `18-review-3.md` 2026-12-24, 15:20, and 2026-12-25, 19:05 to 22:50.

### T107. The connections that come back open

- **What:** the same few connections are open at the end in many variants, on the mainboard and on the board collection's small boards; on the small boards they are mostly reported as walled in with the router's own vias in the way. The session `rr-helper` has it (2026-12-31); since 2027-01-01 it works on the small boards and starts no mainboard run (the user).
- **Now:** in `main`: `we.planes.arraySites`, `we.branches.viaEnd`, `we.planes.inPad` and `we.inPadVias` (a large pad with no place beside it gets its via inside itself). In `collection`, for `main` with the user's yes: `we.viaInPad` (a via on a small pad no trace can leave is the board owner's choice; the plugin asks), `we.planes.joinBeside` (after the routing a plane pad still open is joined to the pad of its net beside it), and the report no longer says "inside a keepout" of a pad a keepout only touches.
  Parked (the user, 2027-01-01): the rescue before "finished" (`we.x.rescueLast`), until a small board shows its case; with it the via place 3 mm out for C1510.
  Out (`tried.md`): a plane via placed again where it is in a connection's way, before the routing (the map cannot tell a pad shut in from one that looks so) and after it (`we.lastTry.planeVia`: it lays nothing); a plane pad joined to the pad beside it before the routing; a middle wherever it is nearer than the rays' place; a plane via put where it leaves every way out's exit open; a trace pushed off the point where a wide neighbour leaves its narrowing area; twelve repair rounds for eight; a rescue that lifts more traces; narrowing three times as far round a small part's pad.
  Measured (2027-01-02): over the collection's 79, four fifths of what is open is open at the end of the negotiation; after that the repair loses most (30 connections on eight boards, rr-routing's part), the settle 14. The report of a plane pad that a join reaches is mended (in `collection`).
- **Next:** what is left of the walled-in class on the collection's 79 (about 250 connections) is mostly the fine ball grids, where the board's own pads stand round a ball and its via does not fit (flashkeeper, machxo2, the eMMC of aems); of "no room in a gap" (about 85) what the negotiation leaves over-full (tiny-gpu: a bus of seven past one plane via) is the part not yet looked into. In `collection` with the user's yes (2027-01-02): `we.ripup.viaOwners` (a via gives way with every connection through it; on kawa the pair D is then laid and shuts in three pads, T68) and `we.planes.stubFits` (a plane pin's stub a step narrower where the pins beside it stand at exactly the clearance; six pins on three boards). The helper session takes up no more work (the user, 2027-01-02); left open: a net tie's second pad that only a via on the pad leaves (mp2-esc), and the gap class. Waiting with the mainboard (this session starts no mainboard run): the signals from their vias under the FPGA to parts far off (CFG_CCLK, FPGA-INHIBIT and three more), and the narrow branch as a width of the connection's own (the user, 2026-12-31).
- **See:** `~/git/routing/rr-1/runs/day30/t91-t93/findings.md` (not in git), H7y to H7z60, `t107` and `look` beside it; `20-days-from-2026-12-26.md` 2027-01-01, 17:45, 19:05, 19:20, 19:55, 22:45 and 23:45, 2027-01-02, 01:00, 04:40 and 09:15.

### T117. The faults that stand through the repair: beside a routed via, and at neighbouring vias

- **What:** connections taken off for a broken rule: a third of what the mainboard's baseline leaves open (112 of 331), and 53 connections on 19 of the collection's boards on c8c0faa.
- **Now:** judged on fourteen small boards over five seeds (`runs/day0101/t117/seeds`): 641 open becomes 590. In `collection`: **`we.ends.rowFits`** (a pin of a row of its net's pins gets an end where the full width does not fit on it), **`we.ends.onMiddle`** (a pin at an angle was judged by its box), **`we.ends.rowBeside`** (two rows of two nets side by side share the room between their pins), and the message names the copper the trace was too near. Also in `collection`: **`we.capOwnNet`** (the mainboard's kind A: `Relax.corridorCap` held a push at a gate the way does not cross whose only trace is of its own net). **`we.t9.cutCopper` is on, with `we.openAgain`** (a drawing without a fault gets the repair's rounds for what is open: the missing rounds were why the disc for a pad lost): 590 becomes 565, 20 runs better and 1 worse.
- **Next:** rests behind T127 (the user, 2027-01-02: the larger numbers first): 33 connections on 15 of the 149 boards are left. Found and not mended: a via that shuts the pin beside its own, a trace's end on a side of its pad a via has shut, the repair's rounds that make more faults than they mend. Two trials did not mend their boards (`archive/t117/vias-trials-on-275fb54.patch`); pins at exactly the rule belong to T119.
- **See also:** journal, 2027-01-02, 14:39.
- **See:** journal, 2027-01-02, "the night, second part" and "third part", "fifth part" and "sixth part"; `runs/day0101/t117` (`seeds/result.csv`, the looks, `cutsay5.patch`).

### T115. A zone's edge that gives way to another net's trace

- **What:** T69's next form. Three nets share the lane beside U10, 1.3 mm wide where they need 1.4; today they pass through the edge of EXT_IN's zone, whose fill gives way to them, and a zone made solid shuts one out. A trace of another net may enter a zone's edge at a price, as long as the zone's own pads stay joined through what is left.
- **Now:** not begun (the user, 2027-01-01: after T114, T18 and T112). A small board with the other side of it (`rr-helper`, 2027-01-01): riteshsalikeripatil--esp32-iot-development-board, U1-17 and U1-19, where the zones of /VBAT and +5V are taken as copper by their outline 0.023 and 0.123 mm from the pins, so nothing leaves them (`rr-1/runs/day30/t91-t93/findings.md` H7z40, H7z48); aokblast's board the same kind.
- **Next:** the odds and the whole cost said first; at best it wins the 8 open connections at U10. It builds on the mends of branch `t69-end`.
- **See:** T69.

### T53. Run time and memory

- **What:** the time and the memory of a mainboard decide whether the plugin is usable (L2; kin of T20).
- **Now:** measured on 2026-12-31: four variants a third quicker for about one connection more a run, two or `--fast` cost much more (`docs/using/reference`). The default stays at eight. The time itself is T72's.
- **Next:** the least heap a mainboard needs (9 GB was given to all; it takes what it gets). Then this is closed.
- **See:** `20-days-from-2026-12-26.md`, 2026-12-31, 09:10 and 10:50.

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

### T83. A plane via that closes a neighbour pad's way out

- **What:** on today's omnibone board (the reviewer's own run, not the benchmark) twelve connections are open at the module socket J1603, eleven "walled in": the plane vias of its ground
  pins stand 0.18 mm from the ends of the signal pads beside them, and a pair runs through the inside of the socket (TF1). The fan-out places a plane pad's via where the rules let it and
  does not ask what the neighbouring pad has left; the report names two of the vias, not the row.
- **Now:** looked into on the board collection's small boards (`rr-helper`, 2027-01-01 and 02): 107 open connections on 23 of 79 boards name a plane via. Both remedies are out (`tried.md`): placing the via again before the routing (the map's test has pads shut in that are routed, and the moved via stands in a way elsewhere), and after it (`we.lastTry.planeVia`: of 29 connections whose via could be taken out, 21 are not laid without it either and 8 leave the pad with no place for its via).
- **Next:** a third form is a trial on its own branch (`we.planes.rowExits`, `t107-row-exits`: the neighbours' straight ways out held free while the plane vias are placed): better on five of sixteen boards, worse on three, level in sum. Mended since (a second turn without the held ways; the ways held four via diameters) and run once a board: 158 open without, 150 with. Owed before it says anything: nine perturbed runs of its sixteen boards. The case of J1603 on the reviewer's board waits for a board that has it.
- **See:** `~/rr-omnibone/day25/review/today-findings-1.md` TF1, D17; journal, 2027-01-01, 22:45, 2027-01-02, 01:00, 04:40 and 09:15; `rr-1/runs/day30/t91-t93/findings.md`, H7z60.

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

- **What:** every picture of a routed board is replaced by a new one the next time its board is routed with the router as it then is (the user, 2026-12-31).
- **Now:** done for release 0.2.0: the mainboard (seed 2 of the baseline), km11g-big, pico-vga, ulx3s, the router's window, its settings, the plugin's routing and notes windows. Pictures of a switch's before and after stay as they are.
- **Next:** what is left: the comparison's (`docs/comparison/`, with its figures: all boards routed again by `tools/compare.sh`), `gnd-plane.png`, `placing-routed.svg`.
- **See:** `tools/pictures/README.md`.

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

### T101. The search mended everywhere, with one via plan a round in the negotiation

- **What:** T93's mend in every search (`we.gateOnce`; `=hard` is T93's step alone). In the negotiation the mend by itself ends worse, so with it the rule: one plan a round, the next plan in the next round (`we.neg.onePlan`).
- **Now:** both are the default since 2026-12-31 (the user: a fix of clearly incorrect behaviour always goes in, `decisions.md`). Level on the perturbed bench and on five whole mainboards (KiCad 15 open for 23); the routing's work takes no more time. The session `rr-helper` has it.
- **Next:** why the mend does not gain what was hoped: the negotiation ends with far fewer gaps over-full, the settling then comes to the same count either way, and on the bench the repairs give back what was left (findings H7u, H7v). What stays open after the settling is the thing to look at. The mainboard's heap at its limit (H7w, with T72). T91 on top.
- **See:** `~/git/routing/rr-1/runs/day30/t91-t93/findings.md`, H7m to H7w; the journal, 2026-12-31, 15:45.

### T100. A ground pin the traces cut off from the fill, on a board the race calls complete
- **What:** km11g-small's J1-AC2 (GND; J1-BC2 at times) is cut off from the pour by traces in some runs, whatever is changed: KiCad counts it open, and the router's own report names it ("cut off")
- **Now:** seen since 2026-12-22 in many changes' bench runs; 2 of 9 shaken runs with T94 and 2 of 9 without
- **Next:** the fill is counted after the winner is chosen, so the race cannot see it: whether it can choose by it, and why the join of a cut-off group (`we.planes.join`) does not mend it
- **See:** the journal, 2026-12-29, 11:30 and 13:40; `18-review-3.md`, line 746; `19-placement.md`, the edge connector's ground pads

### T119. Pads of a fine-pitch part called unreachable on boards their designer routed

- **What:** on 8 of 60 small boards of the board collection (2027-01-01) the router says pads "sit closer to other copper than the clearance and the narrowest trace allow" and leaves their connections open, where the designer's routing has no DRC error. One has 60 such pads (`techy-robot--…-battery-controller`, 123/186 routed, 14 s): U4's pads are 0.2 mm wide with 0.2 mm between them under rules of 0.2/0.2, so a trace leaves a pad along its axis at exactly the rule.
- **Now:** the first kind is mended and in `main` (2a7d4a3, by `small-2`; `we.padArcs.sides`, `we.atRule.exits`): a pad was grown 2 to 3 um beyond its copper on its straight sides, and a way out at exactly the rule was held to the margin; it is let out at the rule only for a trace that cannot be narrower (a wider one is necked as before). techy-robot's board: 60 pads out of reach become none, 123 of 186 connections 160, KiCad without a clearance error.
- **The allowance** (the user, 2027-01-02) is made and measured, on `t119-allowance`: level on the fourteen small boards (568 open for 570), left out of `main` (the user; `tried.md`; the journal, 2027-01-02, 12:58).
- **A joint at the edge of a rule area** (`main`'s mainboard, seed 2, one KiCad error): found and mended, in `main` (36e5932): the tidy step did not measure what was left of a segment it cut. Seen beside it: an arc partly in an area that asks more is held to it whole by KiCad, by the router only where it is in (the journal, 2027-01-02, 12:45).
- **Next:** (2) The fan-out's stub at a pitch that is exactly the rule (`Fanout.stubOk`, `Room.clear`: kawa, techy-robot, hdd-synth by `rr-helper`): copper laid at the rule itself, or a narrower stub (`rr-helper`'s `we.planes.stubFits`, being judged; and on kawa's U1 `Fanout.besideEnds` of T121 gives no narrower end where the pin beside has a connection: to be read). (3) The other kinds of the class, each its own: an exposed pad the designer joined by a via inside it (tkey, voltera, ice40-catears, troika: **`rr-helper`'s**, as a dog-bone of the pad, after its `we.planes.inPad`), a zone of another net beside the pad taken as solid (aokblast: T115), a fine BGA's inner balls (voxsense), pads in a keepout (chipfoundry: T25). (4) sina-yeganeh's board fails the router's own check on `main`: T121.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-01, "T119 made"; `runs/day0101/t119`; `board-collection/_findings/2027-01-01-small-boards-open/findings.md` (`causes.txt`); `runs/day0101/newboards/techy-*.log`; T88, T18.

### T123. The other copper errors by KiCad in the router's results on the collection

- **What:** wrong copper by KiCad that is the reader's doing, kind by kind, each with a test and its board clean by KiCad.
- **Now:** in `main` (c8c0faa): a net name with a line break, a drawing's round corners (`we.drawnStroke`), a doubled reference, a least width named by `A.Width <`. In `collection`: `we.widthBeside`, `we.customHeld`, `we.viaOffPads` (a rule's `physical_hole_clearance` between a via and pads; not kept where the project ignores the hole clearance), `we.slotBare`, and `--ignore-keepouts` leaves the holes and the copper without a net. Over the collection (`rr-newboards`, 148 boards): copper errors 523 on bfab9e6, 89 on c8c0faa, 67 on 8db694d.
- **Next:** mp2-esc's 1 is mended (`we.tieHoles`, in `collection` since 2027-01-02, 09:25: a via's hole keeps the hole clearance from all of a net tie's copper; the board's 4 open are its ties' second pads, which the designer leaves by a via on the pad: told to `rr-helper`, T107). What is left: a trace that goes round its own net's via at 0.025 mm (sunsprouthub, by chance of the run), `track_angle` (sunsprouthub 48, 24 places, since the teardrops' fans are left out on such a board: tiny pieces of 0.03 mm or less where a trace meets a pad or a via; low), its 30 `track_not_centered_on_via` (not looked at), perir's 4 (28 minutes a run), icepi-zero's 214 pads outside its outline as read.
- **See:** `20-days-from-2026-12-26.md`, 2027-01-01, "the night, first part", and 2027-01-02, "second part"; `runs/day0101/t123`; `board-collection/_findings/`.

### T116. Mutation runs of the tests

- **What:** mutants of the code are made one by one and the suite is run against each; where a mutant survives, no test pins that code (T114's defect stood in such a place). The user, 2027-01-01: "It might be a good plan to run a set of mutation testing runs to validate our tests."
- **Now:** the whole code is run (2027-01-02, `tools/mutation.sh`, the task `mutation`): 47 % of 35 964 mutants killed without the ten slow test classes; 4416 mutants on lines no test reaches. Tests for the via's clearance, `Exact` and `Ripup` are in `main`.
- **Next:** the user's word on more tests; the code no test reaches (`Relax`, `Cuts`) first.
- **See:** `20-days-from-2026-12-26.md`, T116's entries of 2027-01-01 and 02; the results in `../rr-t116/runs/mutation/all` (not in git)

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

### T18. Several traces in a gap that is exactly the rule

- **What:** two traces of 0.1 mm at 0.1 mm just fit between balls 0.5 mm apart; the router counts its margin between them and lets one through.
- **Now:** `we.atRule.gates` (off) on today's `main`, branch `t18-gates` (`../rr-t18g`, fcb1bae); the room beside a via (T94) counts with it. The exact test of a via's place, the larger part of T18's gain on the bench of 2026-12-26 (385 open to about 360, with the gates 342), is in `main` since T63.
- **Five whole mainboards (2026-12-31):** 319 open over the variants for 296, 0.57 a variant with a standard error of 0.63: no difference shown. KiCad 25 for 23.
- **The perturbed bench (2026-12-31):** ulx3s 62 open for 52 over nine runs, the other eleven boards no difference. No gain anywhere: the switch stays off.
- **Why no gain, found (2027-01-01):** the switch has next to no gap to act on. On the boards as read it counts one trace more in no gap of eleven bench boards (ulx3s among them), glasgow and pocketbeagle, and in 14 narrow gaps of the mainboard's 96 000. The differences measured are two routings of one board. The two cases named for it (USB_DP at U9-1, C1507) are gone from the baseline.
- **As the default, five mainboards (2027-01-01, with T114 and `rr-helper`'s `viaEnd`: branch `three`, whole check passed):** 356 open for the baseline's 331 (+0.62 a variant, SE 0.74), KiCad 19 for 19, dropped for a broken rule 64 for 112. Two connections at R50-1 are open in all forty variants: with the gates at rule the pair /mpu/MPU_PCIE_CLK is laid with a hook round its own end when R50-1's place is kept, cannot be split, and the pad is given back (T109's case back). Without those two: 276 for 331.
- **Parked, the switch stays off (the user, 2027-01-01, about 17:08: "Park it, switch stays off"):** the code stays on the branches `t18-gates` and `three`, not in `main`. Four small boards of the gap class with it: 5, 1, 7, 4 open for about 4, 2, 6, 4 (one variant). Taken up again if a small board shows a gap where it decides, or when the pairs' laying no longer trips over it.
- **See:** `18-review-3.md` 2026-12-25, 13:30 to 23:46; `20-days-from-2026-12-26.md` 2026-12-26, 11:41 to 17:40, 2026-12-31, 12:50 and 23:59, 2027-01-01, 03:50; the text before in `done.md`.

### T8. Differential pairs: what was parked

Pairs are done and the default since 2026-12-16 (`done.md`). Parked with them (the user, 2026-12-13):

- Glasgow's J6 as a group; `pairs.neck` (KiCad 19.6 open against 18.0); a sweep of the price; Bank C's Vin.
- Left out still: Glasgow's A1 and A4, whose ends lie 9.9 mm apart; ulx3s' FPDI_D1/CLK, which its designers route
  loose too.

### T8b. A negotiation in which a pair is changed only if it reconnects properly

- **Now:** the stage-1 form gave nothing (`tried.md`); the stage-2 form (balls walled in by locked pairs: ulx3s,
  Glasgow's U8) is not begun.
- **Why parked:** the mainboard about 0 and Glasgow at most about 8 to win, against about a week (2026-12-13). **Since then** cm5io: 6 to 19 open with its pairs locked and 2 without (2026-12-30), the case the user asked for on 2026-12-10 ("built only if locked pairs cost connections").
- **Parked again (the user, 2026-12-31)**, with T64's test: what the pairs cost the rest is not measurable on the mainboard, kintex-pcie and rp2040-devboard, 4 connections on Glasgow, 2 on ulx3s; the last two stop after their pairs by default.

### T64. The best of several layings of the pairs

- **What:** where the laying of the pairs decides the end (cm5io: 6 to 19 open), lay them a few times, score each by a short routing of the rest, go on with the best.
- **Now:** the test of 2026-12-31 on six boards with pairs: cm5io can be told from the others by what the short routing leaves open per 100 connections (7.5; the others 0 to 3.6), so no other board would pay for it.
- **Why parked (the user, 2026-12-31):** it lays no more pairs, only another nineteen of the 32; the router stops on such a board by default; and cm5io is the only board known that would gain. T103 goes for the cause instead.
- **See:** `20-days-from-2026-12-26.md`, 2026-12-31, 11:22; the tool in `archive/t64`.

### T67. A way out for a pair that cannot change layer

- **What:** with its pairs kept on F.Cu by a rule, the mainboard lays eight of nine; PCIE_REFCLK, six rows inside U1, is walled in by the vias of the plane balls beside it.
- **Now:** parked (the user, 2026-12-31): a pair that starts so deep should change layer, and without the rule all nine are laid. On F.Cu alone all nine cost the other nets: 22 open for 11 (one run each, 2026-12-24). The note on such a pair says that a rule keeps it on one layer and that another layer would help (T102).
- **If taken up:** a column between the balls kept free of vias (`../rr-t67`), the exact fit of two traces in it (T18), then which lead takes which lane. `we.planes.viaGap` (`../rr-gap`) is no answer: at 0.1 mm it closes the lane ETH_TRD1 needs; it is T79's.
- **See:** `18-review-3.md` 2026-12-24, 13:00 to 20:45, and 2026-12-25, 12:07 to 13:07; `20-days-from-2026-12-26.md` 2026-12-26, 12:20 and 12:28.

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
