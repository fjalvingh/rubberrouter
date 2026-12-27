# The placement mode (from 2026-12-24)

`rr --place`: a board with some parts placed and the others not; rr places the others so that the routing is expected
to work. Worked on in its own checkout, `~/git/routing/rubberrouter-placement`, beside the router's work in the
original one: so its decisions and its steps are kept in this file, not in `decisions.md` and `todo.md`, until it is merged.

## Where it stands (2026-12-27)

**Paused, usable as it is.** The user, after the pairs: "For now this is OK; we lack sufficient testing capacity."

- **Works:** `rr --place` and the plugin's button place parts by their signal nets, large ones first, with the project's clearance, clear of text on
  copper, pairs known. KiCad finds nothing new on the eleven bench boards tried, the mainboard and Glasgow, but for lily58's U1 (no room).
- **The chips lie in one direction (2026-12-27, asked by the user):** pin 1 of all in the same corner, and otherwise only where nearly all of a chip's nets would go round it or
  where it has no other room ("Decided", 5; journal, 2026-12-27). There is no switch for it. **Known:** the direction is chosen by the
  length alone, and on km11g-small that took the worst (bottom right 10.3 open, top left 1.0, free chips 4.0); two other measures were tried and predict nothing (journal, 2026-12-27). The figures below are of before it.
- **A small capacitor (to 1 uF) lies beside its chip, by the supply pin (2026-12-27, asked by the user):** one part with it while the board is placed; on a full board each by itself, near its
  pin (`place.Decoupling`; journal, 2026-12-27, evening). km11g-big, pico-vga and rp2040-minimal route completely with it, km11g-small 6 open. **Owed:** the boards with a large chip (ulx3s,
  rp2350-pico2-bb48) and Glasgow routed with it; Glasgow's nets are 11 % longer.
- **Routed whole from a placement (2026-12-25, before both):** four of eight small boards completely, as from the designer's. Open in KiCad, the designer's first:
  km11g-small 1, 4 (one run); rp2040-devboard 7, 10.3 (three arrangements, with `--no-ends`: the router crawls otherwise, a finding sent to it); rp2350-pico2-bb48 19, 23.2
  (five); **ulx3s 6, 27.7** (three). lily58 not usable (U1 without room). Glasgow, the mainboard, PocketBeagle and stm32h7 not routed from the present version.
  The user has looked at one placement (km11g-big); no defects reported yet.
- **Boards made as small as could be are not the target** (the user, 2026-12-25; "Decided", 4). The placing says "the board is full" when even little
  room for traces takes more than 70 % of the free area (rp2350-pico2-bb48 139 %, stm32h7 99 %, rp2040-devboard 77 %; eleven other boards not), and the plugin
  then waits for **Move the parts**.
- **Weak:** such boards. **ulx3s, which has room: 27.7 open for the designer's 6**: its BGA gets 185 to 204 of its 249 dog-bone vias where 221, capacitors on the
  back lie on the places of the vias (the designer has them under the power balls in the middle); a rule that keeps them off (built 2026-12-25, journal 23:00) gave 18.7 in its trial; the rest not explained. km11g-small, which has room: 4 open for 1, one run each, not looked at. No rows, no groups to the eye; transistors of three pins and two-pin parts turned either way.
  Pairs by themselves only by `_P`/`_N` and `+`/`-`; the others KiCad sees are told of, and taken by `--pair-names` or in the plugin's dialog (2026-12-25). Two parts of a pair without room together are both left off. Net classes other than
  *Default* and custom rules are not read. Which chip a small capacitor is for is a guess; it lies beside that chip (journal, 2026-12-27, evening).
- **Upstream:** all of 2026-12-24 is in the router's `main` (b07ed7e) and on GitHub. `--pair-names` for the placing, the note of a full board and the chips' rules (2026-12-25) are merged into the router's `main` (8e0003d, by the router's session: the suite 541 tests, the bench's twelve boards byte for byte the reference, KiCad's part as recorded; `WeaveEngine-java/runs/day25/check-merge-placement`). The capacitors' rule (0b709d3, 2026-12-26) is committed here with the router's `main` of that day merged in (fa1ecd6; it builds, the placement's 25 tests pass) and waits for the router's session to merge it. Not pushed: the user's.
- **A chip has its own rules (built 2026-12-25, the user: "let's at least finish the two changes that do better as we do know that"):** a part with 30 pins
  or more on signal nets, all on its own side, keeps 3 mm free round it however full the board, and parts with signal nets keep out from under it on the other
  side while they have room elsewhere (a capacitor may lie there, its pads off the places where the vias of the chip's signal pins come). Where that costs a part its place the board is placed without (stm32h7). Open in KiCad, before
  and with: rp2350-pico2-bb48 29.8 and 23.2 (five arrangements), **ulx3s 51.7 and 27.7**, rp2040-devboard 13.7 and 10.3 (three each); seven boards without such a
  chip, or with nothing near it, keep their placement, the four that route completely among them. There is no switch for it.
- **The capacitors' rule is committed (2026-12-26, the user: "Yes please"), measured by its trial only.** **Owed before it
  is called measured:** three routings of ulx3s and five of rp2350-pico2-bb48 from `runs/place-cap/s*` (journal, 23:00). **Started on chatelet on 2026-12-26 and stopped
  at 12:31 without a result** (the user: "we will continue when there is more capacity available"); all is in place there to start them anew (journal, 2026-12-26).
- **Next, in this order:** the user tries the plugin on a board they know; ulx3s: the rest of its gap to the designer's 6 (a lead: plane pads with no place for a via); km11g-small's 4 for 1 (first whether that
  is more than the spread between runs).
- **Documented (2026-12-26, the user asked):** `docs/using/placing/` (how it is used), `docs/placing-explained/` (how it works), entries on the root page, in
  "Using the router", the reference, the plugin's page and the architecture's page (journal, 2026-12-26).

**The tools:** `tools/place_check.py` (a finished board's parts placed anew, KiCad's check), `tools/PairLook.java` (how the pairs lie), and the pairs alone routed:
`java -Dwe.pairs.stop=false -cp JAR to.etc.rr.bench.RouteSome OUT.ses NETS.txt PLACED.dsn --workers 3 --portfolio 4`. A placement routed whole and
checked by KiCad: `runs/place-8/one.sh`, `archive/place-chip/route.sh`; another random start of the placer: `archive/place-chip/seed.patch` (`-Dpl.seed=N`, not in the source). Not kept: the half boards, the
random tight boards, the script that drove the plugin in KiCad's editor offscreen (`xvfb-run`, the mouse by `wx.UIActionSimulator`; KiCad ignores menu events sent by script).

## Decided (the user, 2026-12-24, "Yes" to both)

1. **What is placed already is read from the KiCad board**, without a file of its own. In this order: a **locked** part
   stays, always; a part **named** by an option (or selected in the plugin) is placed; a part that **touches the board**
   stays (a connector may stand over the edge); a part **wholly outside** the outline is placed.
2. **The first version requires a board outline** (Edge.Cuts), and refuses a board without one. Later a size may be given
   (`--board 100x80`; only locked parts then count as placed). A size rr finds itself is a project of its own.

3. **It need not be autonomous nor perfect** (the user, 2026-12-24): "Decoupling caps can be a try but it is really [not]
   important; more important are larger components, and components over nets other than the power nets." So: no marks for
   capacitors, no reading of the schematic; the parts are placed by their signal nets.
   **Since 2026-12-27** (the user): "Small value capacitors (usually 100nF) over power should be moved next to each chip." They are placed with their chip.

4. **A board made as small as its parts allow is not the target** (the user, 2026-12-25, on rp2350-pico2-bb48 and rp2040-devboard routing worse from
   a placement than from their designers'): "That probably means that these boards are made to be the smallest possible. That might be too hard a
   target for a placement mechanism." So: the placing tells when a board is that full ("Yes, write it down and build the warning"), a change of the
   placer is judged on the boards with room, and the packed ones are a stress case only, not tuned for.

5. **The chips lie in one direction, pin 1 of all in the same place** (the user, 2026-12-27): "Make placement prefer one direction over the other, and let it align the
   majority of chips in that same direction AND with the same location for "pin 1". It should ONLY disobey for a chip if that placement would really give a very bad routing
   result (for as far as it knows)."

Mine, not asked: a part **without pads** (a logo) is never placed, and stays wherever it is.

## The steps

1. *Done:* the initial set (`io.KicadParts`, `place.InitialSet`, `place.PlaceCli`): `rr --place --list [--move R1,C*] BOARD.kicad_pcb`
   tells which parts stay and which are to be placed.
2. *Built, a first version:* the placing (`place.Placer`) and the session that carries it back (`place.PlacementSes`):
   `rr --place [--move REFS] [--only REFS] [-o OUT.ses] BOARD.kicad_pcb`.
3. *Next:* the user tries it on a board. The plugin's button is there. Large parts without room, text on copper, the project's
   clearance, pairs: done (below).
4. *Done 2026-12-26:* the documentation: `--place` on the command line (`docs/using/placing/`), how it works (`docs/placing-explained/`),
   and the package `place` on the architecture's page.

## Journal

### 2026-12-24: what KiCad 10.0.9 carries, tried on copies of rp2040-devboard

- **The DSN does not say which parts are locked**: five parts locked, nothing in the export. The `.kicad_pcb` does.
- **A board without Edge.Cuts is exported all the same**, with the box round everything as its boundary, and only a warning on
  the console. From the DSN it cannot be told from a real outline: hence the reading of the `.kicad_pcb`.
- **The session import moves parts**: a `(placement (component IMAGE (place REF X Y front|back ROT)))` moved, turned and flipped
  the three parts named, and left the others. So a SES carries a placement back. **It moves a locked part too**: only the parts rr
  placed may be named. A part sent to the back at 45 degrees is at -135 in KiCad: the convention is to be matched in step 3.
  A session with only a placement still takes every track and via that is not locked off the board (tried later the same day).
- Three board files of sixteen have any locked part, so "not locked" cannot mean "to be placed".
- In `io.Dsn` the pads are made at their final places while reading, and a net counts as a plane net by the pads its pour
  touches: both are to be done again after parts have moved.

### 2026-12-24: step 1

- The outline's area is KiCad's own (`GetBoardPolygonOutlines`) on the twelve bench boards, Glasgow, PocketBeagle and the mainboard.
- On a copy of each, every third part that can be placed put 200 mm beside the board: exactly those are told as "to place" (12 to 261 parts).
- On the boards as they are, none is.
- The router is untouched by it: the suite 510 tests, all passing; the twelve bench boards the reference's sessions byte for byte; KiCad's
  check as recorded on all twelve (`runs/place-1`).

### 2026-12-24: which chip a decoupling capacitor belongs to, told without positions (`tools/cap_hosts.py`)

Fourteen finished boards (rp2040-devboard-locked is rp2040-devboard again; km11g-small and -big are kin). Taken: a capacitor between
a ground net and a net X with chips on it. The designer's choice is taken to be the chip with the pad on X nearest to it. Equal
capacitors (net, value, footprint) are interchangeable, so compared is how many each chip gets.

- **On 164 the net has one chip** and decides by itself. (113 of them stand within 5 mm of it.)
- **On 460 it has several**; 378 stand within 5 mm of one, the rest are bulk or belong elsewhere. Of the 378 right:

| Boards | Capacitors | sheet, then pins | pins only | all to the largest chip |
|---|---|---|---|---|
| several sheets (Glasgow, mainboard, stm32h7, ulx3s) | 306 | 240 (78 %) | 190 (62 %) | 62 (20 %) |
| one sheet (eight boards) | 72 | 54 (75 %) | 54 (75 %) | 38 (53 %) |
| all | 378 | **294 (78 %)** | 244 (65 %) | 100 (26 %) |

- Each chip gets one first, then by the number of its pads on X. The rule was fixed before the first run; only the counting was
  corrected after it (equal capacitors were compared sheet by sheet: stm32h7's eight equal RAM chips gave 39 of 66, now 52).
- **The misses:** small capacitors 81 % right, those of 2.2 uF and more 63 %. The large chip gets too few: the mainboard's FPGA U1 5
  too few, its regulators U6 and U7 5 too many (a regulator's sheet holds the FPGA's capacitors; and a chip drawn on several
  sheets has only one of them in the `.kicad_pcb`), Glasgow's U8 6 too few.
- **26 of 203 chip supplies** that have a capacitor from the designer get none by the rule.
- "Nearest" is itself not always what was meant: 57 of the 378 have a second chip less than 1 mm further (47 on stm32h7).
- So: good enough to start a placement from, not to bind a capacitor to a chip for good. The placing may exchange equal capacitors.

### 2026-12-24: the first placer (`place.Placer`)

**How:** every part with a signal net is moved, turned by quarters and exchanged at random, less and less (simulated annealing, four
seeded starts, the best taken: the same result every time), for the least half-perimeter of the signal nets, overlaps costing more
and more. Then each part, the largest first, takes the nearest place where it fits. Power nets do not pull (grounds; and nets of five
pads or more with a zone, a power pin or a supply's name). Parts on power nets only come last, each beside a supply pin. A part keeps its
side. A part without any net that says where, or without room, is left and named.

**Measured** on 14 finished boards: all parts but connectors, switches, holes, locked ones and those over the edge taken (`--move`) and placed
again, the session imported by KiCad, the board checked by KiCad.

- Every placed part is where the session says, turned and on its side; 80 locked tracks on rp2040-devboard-locked outlive the import.
- The signal nets against the designer's: km11g-small 85 %, km11g-big 90, juno 75, pic-programmer 72, pico-vga 93, rp2040-devboard 84,
  rp2040-minimal 95, rp2350 97, ulx3s 91, Glasgow 95, the mainboard 82, PocketBeagle 103.
- New in KiCad's check: nothing on nine boards; on juno, pic-programmer and rp2350 one to three clearances to text on copper or a fiducial.
  **lily58 (U1) and stm32h7 (U2, U4) have no room for one or two large parts**, which stay where they were, under the others.
- 1 to 6 s a board, Glasgow (715 parts) and the mainboard (530) about 80 to 95 s on the busy machine.

**Shorter is not better.** The first version kept 0.025 mm of room for each signal pin; km11g-small came out at 68 % of the designer's
length, and rr left 48 of 258 connections open where the designer's placement has none. Two changes: the room grows until the parts
take 70 % of the free area (`FULL`), and the parts that stay get it too (the chips stood against the edge connector). Open, one
variant (`--portfolio 1`, `pairs.stop=false`):

| Board | Designer's | Room by free area | and at the parts that stay, 50 % | 70 % |
|---|---|---|---|---|
| km11g-small | 0 of 245 | 32 of 270 | 5 of 257 | 5 of 259 |
| juno-chorus | 0 of 297 | 0 | 1 of 297 | 0 of 299 |
| rp2040-minimal | 0 of 79 | 1 of 81 | 0 of 82 | 0 of 80 |
| pico-vga | (0 of 92, the bench) | - | 0 of 93 | 0 of 96 |
| rp2350-pico2-bb48 | 23 of 152 | 32 to 39 | 41 of 157 | 41 of 157 |

One run each: a direction, not a judgement. rp2040-devboard's routings were stopped or not awaited (over nine minutes; its USB pair could not
be laid on the first version's placement). ulx3s, km11g-big, Glasgow and the mainboard have not been routed from a placement.

The router is untouched: the suite 517 tests, all passing; the twelve bench boards the reference's sessions byte for byte; KiCad's check as
recorded on all twelve (`runs/place-2`).

### 2026-12-24, 17:35: km11g-big from its connectors alone

At the user's asking: on a copy, all but J1 to J5, the mounting holes and the logo put beside the board (54 parts), then `rr --place`
(`runs/place-km11g-big`). All placed, no overlap or clearance error in KiCad, signal nets 7795 mm (the designer's 8544). Routed with the bench's
settings: **396 of 396**, 288 vias, as measured clean (the designer's placement: 396 of 396, 274 vias). The user: "It looks ok for now."
To the eye: no rows (the eight 74HCT165 scattered and turned), resistor networks away from their chips, the regulator away from its capacitors.

### 2026-12-24, evening: a placing button in the KiCad plugin

The user: "we need to extend the kicad plugin to allow placement. That makes it a lot easier for manual testing." A third button,
**RubberRouter place parts** (`plugin.py`, `RubberRouterPlacePlugin`; the commands and the session's reading in `core.py`):

- It asks: the parts outside the board (what `rr --place --list` names), or those selected in the editor (`--move` and `--only`). It runs
  `rr --place` on a copy of the board as it is in the editor; no DSN, so no Python of its own.
- **It moves the parts itself and does not import the session.** KiCad's import takes every track and via that is not locked off the
  board, also for a session with a placement only (80 tracks of which 40 locked: 40 left; the earlier trial had all 80 locked).
  `rr --place` now says so where the board has tracks.
- Not done: the zones are not filled again after the move (the dialog says to press B).

Tried in KiCad 10.0.9's editor itself, offscreen, with settings and plugin folder of its own, the buttons pressed by mouse. km11g-big from its
connectors: 54 parts moved, one undo puts all back, redo the same as placed; U1 selected by a drag of the mouse: only U1 moved. The routing
button, whose window's class was changed, routed pic-programmer unseen and imported it. The move against KiCad's own import of the same
session, half the parts of each of the twelve bench boards taken off: no part different on ten (114 of the placed parts on the back); the two rp2040-devboards
are refused, for several parts named `REF**`. With tracks: all 80 as they were, locked or not. `test_core.py` 16 tests.

### 2026-12-24, evening: large parts without room

Asked of every part without room, on the boards whole (as before) and half (every other part put beside the board): is there a place at all?
Two causes, both the placer's:

- **One after the other, never looked at again.** stm32h7's U2 and U4 had over 5000 places each, and none once two to six larger parts were down.
  Now a part without room takes the place where the least is in its way, and what was there looks for another; a part taken away before costs
  more to take away again (`Placer.push`, 150 times at most; the arrangement with the least area missing is kept). Of the four starts the one
  with the least area missing is taken, not the fewest parts.
- **Boxes on a lattice of 0.25 mm, rounded outwards.** Designers keep courtyards apart nearly everywhere, but not their boxes (Glasgow: the boxes
  of 91 parts of 781 overlap, the courtyards of 2). Where the boxes find nothing the shapes themselves are tried, in steps of 0.2 mm.

| Without room | before | now |
|---|---|---|
| stm32h7 whole | U4 U2 | U2 |
| stm32h7 half | U2 U5 U1 U8 | U8 |
| juno half | RV5 | none |
| rp2040-minimal half | J3 | none |
| lily58 whole, half; ulx3s half | U1; 15 switches; J2 U9 | the same |
| 57 small random boards, 60 to 85 % full | 45 parts | 37 parts |

What is left on the half boards cannot be placed without an overlap: at the designer's own place each overlaps a courtyard or the edge (lily58's
switches each other, ulx3s' U9 a logo and the edge, J2 the edge, one of stm32h7's four memories its capacitors). stm32h7's U2 whole is a real miss, on a board with both sides
full; ten times the tries do not help. **A part named but without room stays where it was, under the others**: on stm32h7 and lily58 that is all
KiCad has to say. For the rest nothing new on the boards whole and half, Glasgow (715 parts, 99 s) and the mainboard (530, 34 s) but the known text on
copper and one fiducial. The boards without a part missing before are placed as before. Time: 1 to 12 s a
board, stm32h7 whole 20 s (four at a time on the busy machine).

### 2026-12-24, evening: text on copper, fiducials, and the project's clearance

- **Text and drawings on copper** are read as the router reads them (`Kicad.text`, `Kicad.drawing`): the board's own as `KicadParts.copper`,
  a part's as pads without a net. A part keeps off them; only where nothing else is free may its body lie on text, its pads never.
- **A pad's own clearance** (a fiducial's, a mounting hole's; the pad's or its footprint's) is kept.
- **The project's clearance** was not looked at: 0.25 mm was taken everywhere, and juno-chorus asks 0.635. Now the *Default* class's or the
  board's minimum, at least 0.25 mm, and the board's rule for copper to edge, from the `.kicad_pro` beside the board (the plugin puts it there).
  The other classes are not read, nor custom rules.
- Up against the parts that stay the cells are too coarse (0.11 mm of overlap can hide between them): such a place is now confirmed by the shapes.

KiCad's check of the boards whole and half, Glasgow and the mainboard: **nothing new on any**, but for lily58's U1, which has no room and lies
where it was. (Before: text on juno and pic-programmer, a fiducial on rp2350.) stm32h7 whole now has all 85 parts, U2 too, 118 % of the
designer's length; the least change turns such a full board, so no more is to be read in it. Without room on the half boards: as above. The 57 random boards:
46 parts, where 37 before these rules (their pads lie 0.1 mm inside the courtyards, which now counts).

### 2026-12-24, evening: differential pairs

The user: "Go straight on to the pairs for now, we can handle defects later." A pair is what the router takes for one (`Pair.named`; `--pair-names`
is not known to `--place`). What was wrong, on the finished boards placed again: the two series resistors or capacitors of a pair lay 6 to 20 mm apart
on average (the designers' 1 to 4; the mainboard's C13 and C14 35 mm), and other parts lay before the pads the pair leaves by. Now:

- **The two equal parts on a pair's nets are placed as one** (`place.Twins`): two pads each, the same footprint, value and side; where a net has
  several, first those whose other nets are a pair too, then the nearest numbers. Side by side, turned alike, and which is which is part of the search.
- **The ends of a pair face each other** (`Arrangement.facing`): it costs 1 mm for each mm the other end lies beside the way straight out, and up to 6 mm
  for P and N the wrong way round.
- **The way out is kept free** (`Arrangement.inFront`): a part of another net in the 2.5 mm before the two pads costs 2 mm a mm2. Also for a pair
  between two parts that stay. Not for pads more than 2.5 mm inside their part (a ball array).

The pairs alone routed (`bench.RouteSome`, 4 variants, `pairs.stop=false`), on the designer's placement, on the last commit's and on the new one; laid as a pair / failed (the rest
too short to be laid as a pair, a warning):

| Board | Pairs | Designer's | before | twins only | and facing | and the way free (kept) |
|---|---|---|---|---|---|---|
| rp2040-devboard | 1 | 1 / 0 | 0 / 1 | 0 / 1 | 0 / 0 | 1 / 0 |
| rp2040-minimal | 1 | 1 / 0 | 0 / 1 | 0 / 1 | 0 / 1 | 1 / 0 |
| rp2350-pico2-bb48 | 2 | 0 / 1 | 0 / 2 | 1 / 0 | 1 / 0 | 1 / 1 |
| ulx3s | 13 | 8 / 3 | 6 / 6 | 10 / 1 | 8 / 2 | 9 / 1 |
| all | 17 | 10 / 4 | 6 / 10 | 11 / 3 | 9 / 3 | **12 / 2** |

One placement and one run each: that the twins help is clear, the two costs rest on the two rp2040 boards. rp2040-devboard's pair is laid with 13.7 mm of skew.
Only the pairs were routed; no board whole. The mainboard's and Glasgow's were not routed (the mainboard's baselines were stopped after a
quarter of an hour: most of its pairs lie between parts that stay).

How the pairs lie on the two large boards, not routed (P and N between the parts of a pair, as straight lines):

| Board | | Designer's | before | now |
|---|---|---|---|---|
| the mainboard, 9 links | the two of a twin apart, on average | 2.0 mm | 20.0 | 1.0 |
| | P and N differ in length, all together | 12 mm | 87 | 12 |
| | P and N cross | 6 | 6 | 6 |
| Glasgow, 43 links | the two of a twin apart, on average | 7.2 mm | 13.8 | 1.7 |
| | P and N differ in length, all together | 52 mm | 179 | 29 |
| | P and N cross | 15 | 16 | 13 |

The mainboard 24.0 m of signal nets (80 % of the designer's), 49 s; Glasgow 7.9 m (95 %), 77 s, both on the busy machine. Nothing new in KiCad's check of either.

The seven bench boards without pairs by these names are placed byte for byte as before. KiCad's check of the eleven bench boards whole: nothing new but lily58's U1
(no room, as before). rr's signal length on the boards with pairs: 84, 95, 97, 91 % of the designers', as before.
Twins without room are both left off, also where one of them alone would fit. Not done: a pair's length, the legs of three-pad parts (ESD arrays are just parts).
The suite: 526 tests, all passing. The routing bench was not run: only `place/` changed.

### 2026-12-25: `--pair-names` for the placing

The user: "yes, add --pair-names to rr --place and the plugin". Finding C6 (review 3) was settled for the routing only (T48): a pair such as `USB_DP`/`USB_DN`, one to
KiCad and not to the router, was placed as two loose nets and nothing said so.

- **`rr --place --pair-names NAMES`**: as for the routing, by the same code (`io.PairNames`, taken out of `SetUp` and `Dsn`; `place.Pairs`). The pairs passed over are told
  in one line, with `--list` all of them. Supplies are left out: the placing takes no supply for a pair's net.
- **The plugin's placing dialog** lists those pairs where the board has any, with a field for the names (kept as `pair_names` in the plugin's settings; the routing does not use it).
- **It is the whole name that has to fit**, for the routing too: ulx3s has `/serdes/SRXP00`, so `*SRX*` and not `SRX*`. Now in the help and the documentation.

ulx3s, all `R*`, `C*` and `U*` placed anew (160 parts): the two coupling capacitors of its four such pairs with capacitors (`*SRX*,*STXP11`) lie

| | C63, C64 | C65, C66 | C69, C70 | C71, C72 |
|---|---|---|---|---|
| the designer's | 1.5 mm | 1.5 | 1.5 | 1.5 |
| without the option | 3.1 | 5.3 | 2.8 | 7.0 |
| named | 1.5 | 1.5 | 1.5 | 1.5 |

The signal nets 6690 mm for 6775. One placement each, not routed, no check by KiCad. Without the option the placements of rp2040-devboard, rp2040-minimal,
rp2350-pico2-bb48 and ulx3s are byte for byte those of the version before.
The suite: 528 tests, all passing. The routing bench: the twelve boards the same as the reference. The plugin was not clicked through in the editor.

### 2026-12-25, afternoon: eight small boards routed whole from a placement

The present version (cc49b61), all parts but connectors, switches, holes, locked ones and those over the edge placed anew (`tools/place_check.py`), routed with the bench's
settings and `pairs.stop=false`, checked by KiCad (`runs/place-8`, not in git; `one.sh` there does a board). One run each: only large differences count. The designer's from
the day's bench and `tools/bench-kicad.txt`.

| Board | Open in KiCad, designer's | placed | Vias, designer's | placed | Seconds, designer's | placed |
|---|---|---|---|---|---|---|
| pic-programmer | 0 | 0 | 0 | 0 | 9 | 8 |
| pico-vga | 0 | 0 | 64 | 64 | 13 | 14 |
| juno-chorus | 0 | 0 | 7 | 0 | 18 | 10 |
| rp2040-minimal | 0 | 0 | 24 | 48 | 34 | 23 |
| km11g-small | 1 | 4 (all GND) | 220 | 273 | 96 | 376 |
| rp2350-pico2-bb48 | 19 | 31 | 114 | 120 | 453 | 480 |
| rp2040-devboard | 7 | 13 with `--no-ends` | 65 | 57 | 53 | 52 with `--no-ends`; stopped after 56 minutes without |
| lily58-pro | 2 | 23, not usable | 61 | 129 | 44 | 123 |

- **lily58-pro:** U1 has no room and stays where it was, under other parts: shorts before the routing begins.
- **rp2040-devboard:** the placer turns U1 from -135 to -90 degrees, and the router then gives each of 43 nets its own large area round the pins and crawls
  in them. A fault of the router and not of the placement: the designer's board with only U1 turned does it too. Written up with the evidence in
  `runs/place-8/devboard-slow/finding.md`, its path sent to the router session. The figures with `--no-ends` are not quite like for like: the designer's
  were routed without it. The USB pair is not laid as a pair from the placement (2 pads not reached); the designer's is.

### 2026-12-25, 15:10: rp2350-pico2-bb48, why it has more open

Compared with the designer's placement (`runs/place-rp2350/compare-placements.py`): 15 connections open at U3 (the RP2350, a QFN of 80 pins) for 6. U1 is 1.6 mm from it
(the designer's 4.0), Q1 1.3 (3.0), and R20, R25 and R26 lie on the back under it, where the designer has only capacitors. Straight lines cross 334 times for 289.

Tried on a copy of the placer with switches (`runs/place-rp2350`: `trial-switches.patch`, `rr2.jar`; not in the source, not in git), routed as in the entry before, one run each:

| Placement | Switches | Open in KiCad | Signal nets, of the designer's |
|---|---|---|---|
| the designer's | | 19 (16 to 20 in nine perturbed runs) | 100 % |
| as it is | | 31 | 97 |
| 90 % full for 70 | `pl.full=0.9` | 35 | 98 |
| 3 mm free round the chip | `pl.chip=3` | 30 | 100 |
| no signal part under the chip | `pl.under=true` | 26 | 98 |
| the last two | `pl.under=true`, `pl.chip=3` | **21** | 99 |

- **The room for traces** is made smaller until parts and room take 70 % of the free area (`FULL`). Here the parts alone take 81 %, and the room goes to nothing (a factor of 0.02;
  rp2040-devboard 0.55; the six others 4.5 to 12). It looked like the cause, but 90 % gave no better a result.
- **Twelve more, 15:20 to 15:50**: as it is, `under` and both, each from four other random starts (`pl.seed` 1 to 4): `base-s*`, `under-s*`, `both-s*`; with the runs
  above five arrangements each. **Decided by** the mean of what is open in KiCad. All twelve ended (they outlived a restart of the session):

| Placement | Open in KiCad, seeds 0 to 4 | Mean |
|---|---|---|
| the designer's | 16 to 20 in nine perturbed runs | 19 |
| as it is | 31, 29, 27, 36, 26 | 29.8 |
| no signal part under the chip | 26, 27, 29, 26, 27 | 27.0 |
| and 3 mm free round it | 21, 26, 22, 22, 25 | **23.2** |

- **Read:** the two together are clearly better here (no run of them above 26, none as it is below 26); `under` alone is within the spread, `chip` alone was one run (30).
- **Whether it reaches the other boards** (`archive/place-rp2350/chips.py`: what lies under and within 3 mm of every part of 30 pads or more, the designer's and the placer's):
  rp2040-devboard has nothing under U1 in either, and its designer has 11 parts within 3 mm of U1, capacitors against its courtyard, where the placer has 14, the nearest
  at 1.2 mm: 3 mm free is not what the designer did. km11g-small has no part on the back and no chip above 20 pads. The four boards that route completely have nothing under a chip.
  On a board with room a chip of 60 signal pins has 5 mm of room already.
- **Not built** (mine, after "Decided" 4 of the same hour): it acts on packed boards only. The patch, the results and the scripts are in `archive/place-rp2350`.
- The switches take a chip to be a part of 30 signal pins or more with a courtyard, not named EXT or J: for the trial only, to be done properly if it is built.

### 2026-12-25, 16:00: the note of a full board

The user, on the three boards that route worse: these are made as small as could be, and that may be too hard a target ("Decided", 4). The placer has the measure: it makes the
room for traces smaller until parts and room take 70 % of the free area (`FULL`). **`Placer.Result.full`** is that share with the room at its least (`PIN_ROOM`, 0.025 mm a
signal pin; the room of the parts that stay counted, so it depends on which parts are moved), and `crowded()` is more than 70 % of it, by whole per cents. `rr --place` then
prints `note: the board is full: with little room for their traces the parts need N % of the free area, and the placing aims at 70 %. Take this placement as a start only: ...`
(exit status as before); the plugin does not move the parts by itself then, and says "the board is full: see the note above" (`core.board_full`).

Fourteen boards placed anew by `tools/place_check.py` (which prints the note now; `runs/place-full`):

| Full | Boards |
|---|---|
| 139 % | rp2350-pico2-bb48 (31 open for the designer's 19) |
| 99 % | stm32h7-hdmi-sodimm (not routed from a placement) |
| 77 % | rp2040-devboard (13 for 7) |
| 70 %, no note | PocketBeagle (26 parts taken; the first version said "need 70 %, aims at 70 %": hence the whole per cents) |
| below, no note | juno-chorus, km11g-big, km11g-small, lily58-pro, pic-programmer, pico-vga, rp2040-minimal, ulx3s, Glasgow, the mainboard |

- lily58-pro has no note and no room for U1: one large part without a place is another matter than a full board, and is told as before.
- The placements are the same: the eight sessions of `runs/place-8` byte for byte. The suite 532 tests, all passing; the plugin's 18; `tools/docs-check.sh` OK.
  The bench was not run: the router's code is untouched.
- The plugin's part was not tried inside KiCad's editor.

### 2026-12-25, 16:10 to 17:50: a chip's room, and nothing under it

The user, after the twelve routings of rp2350-pico2-bb48 (the entry of 15:10): "let's at least finish the two changes that do better as we do know that." Built in `Placer`,
without switches:

- **A chip** (`CHIP_PINS`, `Placer.chip`) is a part with 30 pads or more on signal nets, all of them on its own side. Not by its name, as the trial had it: a pin header
  or an edge connector has pads on both sides, and is none; a connector soldered on one side with so many signal pins is one.
- **3 mm free round it** (`CHIP_ROOM`): a chip's room for traces is 3 mm at least, where the room of the other parts goes to nothing on a full board. As all room it holds in
  the first pass of `fit`, 0.4 of it in the second, and not after; a chip that stays has it in the first pass only. `Result.full`, the figure of the note of a full board, is
  counted without it and has not changed.
- **Nothing with a signal net under it, on the other side** (`Arrangement.under`): counted as overlap while the blocks are drawn together and in `meet`, and for a chip that
  stays in the maps `roomySignal` and `takenSignal`. It holds in the first two passes of `fit`, so a part with no other place still gets one. A power-only part (a
  capacitor) is not kept away: under a chip is where a designer puts it.
- **Where it costs a part its place**, the board is arranged again without both, and the arrangement with less missing is kept (`run`, `chips`): stm32h7 lost U2 with the
  rules (84 of 85 placed, 57 new findings in KiCad), and has all 85 again, the session byte for byte that of before.

**Tests:** `aSignalPartKeepsOutFromUnderAChip` (a chip that stays and one that is placed; a capacitor does lie under it) and `aChipKeepsRoomOnAFullBoard`; both fail with
the placer of b274496. Nothing tests the falling back but stm32h7. The suite 534 tests, all passing; the plugin's 18; `tools/docs-check.sh` OK. The bench not run: the router is untouched.

**rp2350-pico2-bb48:** the session is byte for byte the trial's `both` (its U3 is locked, and its only chip), so the 23.2 open over five arrangements stand.

**Fourteen boards placed anew** (`tools/place_check.py`; `runs/place-full` before, `runs/place-chip` with the rules, `runs/place-chip2` with the falling back; the lines in
`archive/place-chip/fourteen-boards.txt`). The same placement: juno-chorus, km11g-big, km11g-small, lily58-pro, pico-vga, pic-programmer, rp2040-minimal. KiCad finds nothing
new on any (lily58's U1 as before). Changed:

| Board | Signal nets, mm before | with | Of the designer's, before | with |
|---|---|---|---|---|
| Glasgow | 7890 | 9045 | 95 % | 109 |
| the mainboard | 23949 | 24019 | 80 | 80 |
| PocketBeagle | 2258 | 2307 | 103 | 105 |
| rp2040-devboard | 698 | 705 | 84 | 85 |
| rp2350-pico2-bb48 | 1593 | 1619 | 97 | 99 |
| ulx3s | 6771 | 7184 | 91 | 97 |
| stm32h7 | 3038 | 3038 (fallen back; 2742 with U2 lost) | 118 | 118 |

What lies at the chips (`archive/place-rp2350/chips.py`), the designer's, before, with:

| Chip | Parts other than capacitors under it | Parts within 3 mm on its side |
|---|---|---|
| Glasgow U8 | 5, 24, 8 | 5, 11, 4 |
| Glasgow U7 | 5, 16, 3 | 27, 18, 8 |
| Glasgow U2 | 4, 1, 1 | 23, 38, 4 |
| ulx3s U1 | 0, 25, 2 | |
| ulx3s U2 | 13, 10, 1 | |
| ulx3s U9 | 5, 6, 5 | |
| the mainboard U1 | 4, 2, 0 | |
| PocketBeagle U1 | 5, 5, 5 (test points that stay) | 16, 14, 12 |
| rp2040-devboard U1 | 0, 0, 0 | 11, 14, 4 |

- **Under a chip** the placements come near the designers' (ulx3s U1: 25 parts to 2, the designer's none). **3 mm free is not what designers do**: they stand capacitors
  against a chip (Glasgow U7 has 27 parts within 3 mm, the placer now 8). What is left under a chip with the rules got there in the last passes, or stays.

**Routed, 17:06 to 17:46** (`runs/place-chip/route-*`, `archive/place-chip`: `route.sh`, `results.txt`, `placements.txt`): ulx3s and rp2040-devboard, the two changed boards
that route in minutes, each from three arrangements of the placer before (b274496) and with the rules, the bench's settings with `pairs.stop=false`, ulx3s `--portfolio 1`,
rp2040-devboard `--no-ends`, four at a time, checked by KiCad. The arrangements are other random starts, by a property patched into copies of both jars
(`archive/place-chip/seed.patch`, `-Dpl.seed` 0 to 2; start 0 gives the sessions of these two boards as they were, byte for byte, with both jars). **Decided before:** whether the rules harm a board
that is not packed, by the mean of what is open in KiCad.

| Board | The designer's | Before: open in KiCad, starts 0 to 2 | Mean | With the rules | Mean |
|---|---|---|---|---|---|
| ulx3s | 6 | 48, 53, 54 | 51.7 | 25, 31, 27 | **27.7** |
| rp2040-devboard | 7 | 13, 14, 14 | 13.7 | 13, 9, 9 | **10.3** |

- **ulx3s is no packed board** (no note of a full board), and has the largest gain: no run with the rules above 31, none before below 48. Vias 471, 464, 488
  before and 555, 530, 539 with; signal nets 6771, 6793, 6760 mm and 7184, 7338, 7290 (the designer's 7382); 15 to 25 minutes a run with four going, where the
  designer's takes 7. KiCad's shorts (4) and clearances (8) are the same in all six and not the routing's (the placing adds none to the designer's board); starved thermals 7 to 15.
- **rp2040-devboard:** 13.7 to 10.3; start 0 the same 13. Vias 57, 53, 59 and 54, 67, 55.
- **Which of the two rules does it was not parted here**: on rp2350-pico2-bb48 each alone did little (27.0 and one run of 30 for 29.8) and both 23.2.
- **So "it acts on packed boards only" (15:10) was wrong**: it acts wherever a chip has parts on the other side, and ulx3s' ECP5 is the plainest case. And ulx3s from a
  placement is far from its designer's (27.7 for 6), which was not known: the larger boards had not been routed from a placement.
- **Not routed:** Glasgow (its signal nets 95 % to 109 % of the designer's), the mainboard, PocketBeagle: hours each.

### 2026-12-25, 21:40: ulx3s, why 27.7 open for the designer's 6

The user: "Look at why ulx3s has 28 open against 6". **Nearly all of it is at U1**, the ECP5 (a BGA of 381 balls at 0.8 mm, 249 of them wanting a dog-bone via):
the router's own count of what is open at U1 is 18, 36 and 31 in the three routed placements (`runs/place-chip/route-ulx3s-now-s*`; KiCad 25, 31, 27 on the board) and 3 on
the designer's (`WeaveEngine-java/runs/day25/check-merge-placement/ulx3s.log`). The balls are "walled in": 12, 14, 12 balls of open connections have no trace out of the array.

| Placement | Dog-bone vias under U1, of 249 | Open in KiCad |
|---|---|---|
| the designer's | 221 | 6 |
| before the chips' rules, starts 0 to 2 | 139, 145, 141 | 48, 53, 54 |
| with them | 204, 185, 188 | 25, 31, 27 |

**A ball gets no via where a pad on the back covers the place.** Counted on the boards (`archive/place-ulx3s/under2.py`: the 169 signal balls from the third row in, each with
four places for its via, the middles of the squares of balls round it; a place is covered when a back pad is nearer its middle than a via's radius and the clearance):

| Placement | Balls with all four places covered | With some | The parts that cover all four (balls) |
|---|---|---|---|
| the designer's | 2 | 24 | C19 (2) |
| before the chips' rules, start 0 | 26 | 119 | diodes, resistors, U10, three capacitors |
| with them, start 0 | 28 | 51 | C25 (8), C47 (8), C30 (5), C50 (5), C27 (4), C16 (3), R33 (2) |
| start 1 | 33 | 57 | the same six capacitors, C63 (5), R33 (3), R32, C64 |
| start 2 | 35 | 48 | the same six, R33 (5), C63 (3), C51 (3), R32, C66 |

- **It is the capacitors now.** The chips' rules took the resistors and diodes out from under U1 (some covered: 119 to 51) and left the capacitors, which may lie there. The
  placer puts each beside a supply pin of U1, wherever that pin is: 13 to 16 of them up to 9.6 mm from the middle of U1, under the rows of signal balls. C47 and C16 are 0805
  (3.4 by 1.9 mm with their courtyard) and take the places of 8 and 3 balls; the designer has both elsewhere on the board (19 and 36 mm from U1).
- **The designer has 11 capacitors under U1, all within 3.8 mm of its middle but C19** (0, -6.4), on the grid of the balls (2.4, -1.6; -2.4, 0.6; ...): under the power
  balls, which are in the middle of an ECP5 (GND 87, +1V1 32, +3V3 17, +2V5 8). They cover some place of 24 signal balls and all four of 2.
- R33 and R32 (pull-ups, +3V3 and a signal) are under U1 still: put there in the later passes of `fit`, without their room.

**A trial, 21:45 to 22:30** (`archive/place-ulx3s/trial-capUnder.patch`, a copy of the placer with `-Dpl.capUnder=true`; `runs/place-ulx3s`; not in the source): a power-only
part may not lie over a signal pad of a chip on the other side, nor within 0.75 of the chip's pitch and 0.35 mm of its middle (the place of its via), but in the last pass of
`fit`. Off, the session is that of before, byte for byte. Placed from the same three starts and routed as the entry before, three at a time. **Decided before:** whether the
covered places account for what is open, by the mean of what is open in KiCad.

| Start | Balls with all four places covered, before | trial | Dog-bone vias of 249, before | trial | Open in KiCad, before | trial |
|---|---|---|---|---|---|---|
| 0 | 28 | 2 (R33) | 204 | 210 | 25 | 17 |
| 1 | 33 | 7 (C63 5, R33 3, R32, C64) | 185 | 195 | 31 | 17 |
| 2 | 35 | 6 (R33 4, C63 2, R32, C66) | 188 | 193 | 27 | 22 |
| mean | | | | | 27.7 | **18.7** |

- **A third of the gap** (27.7 to 18.7, the designer's 6; no run of the trial above 22, none before below 25). Signal nets the same length (7184, 7338, 7290 mm: the
  capacitors do not count in it); KiCad finds nothing new on the placements; its shorts and clearances on the routed boards as before. 23 to 28 minutes a run with three going.
- **The rest is at U1 still and not explained**: the dog-bone vias rose by 6 to 10 only, where the count of covered places said 26 to 29, so my count of covered places
  is not the router's reason for most of the balls without a via. A lead, not followed: "plane pads with no place for a via" are 19 on the designer's board, 24 in
  start 0 and 51 and 53 in starts 1 and 2 (31, 56, 57 before), where U1 lies 1.6 mm further left; and the capacitors that leave from under U1 go where the trial did not look.
- C63, C64 and C66 are on signal nets (coupling capacitors), so they are no power-only parts and the trial does not see them; R33 and R32 neither.
- **Not built.** The patch is a trial: the pitch is the least distance between two signal pads, the pad's own size is not counted, and a part with nothing but such places
  left goes to the last pass.

### 2026-12-25, 23:00: the capacitors' rule built

The user: "Build the capacitor rule." In `Placer`, with the chips' rules and off where they are (`chips`; so not on stm32h7, which falls back):

- **Where a chip's vias come** (`vias`, `VIA_REACH`, `VIA_ROOM`): round the middle of each of its signal pads, 0.75 of the chip's pitch (`pitch`: the least distance between two
  of its pads that have a net) and 0.35 mm for the via's radius and clearance, on the other side of the board. 0.95 mm for a BGA of 0.8 mm, so the rows of signal balls are
  closed and what is left is below the power balls. Made when the capacitors are placed (`beside`), of the chips that stay and of those just placed.
- **No pad of a power-only part lies there** (`Arrangement.offVias`, in `fit`): its pads, not its courtyard, which is the one difference with the trial beside the pitch
  (there the least distance between signal pads). Not in the last pass of `fit`, so a part with no other place still gets one.
- A part with signal nets that came under a chip in the later passes (R33, R32, the coupling capacitors C63, C64, C66 of ulx3s) is not held to it: not asked, not tried.

**Test:** `aCapacitorKeepsOffTheViasOfAChip` (a chip with its supply pins between two rows of signal pins, staying and placed: the capacitor lies under it, its pads 0.56 mm
from the middle of the nearest signal pad, where 0.50 with the placer of 8e0003d, with which the test fails). The suite 542 tests, all passing (23:46); `tools/docs-check.sh` OK.
The bench not run: the router is untouched.

**Fourteen boards placed anew** (`runs/place-cap`), against the sessions of 8e0003d: the same on ten (juno-chorus, km11g-big, km11g-small, lily58-pro, pic-programmer, pico-vga,
PocketBeagle, rp2040-devboard, rp2040-minimal, stm32h7). KiCad finds nothing new on any. Changed, and only power-only parts moved:

| Board | Parts moved by the rule | mm, median | most |
|---|---|---|---|
| ulx3s | 13 capacitors | 2.8 | 10.4 |
| rp2350-pico2-bb48 | 8 capacitors | 1.4 | 2.0 |
| Glasgow | 72 capacitors, 2 diodes | 5.8 | 20.5 |
| the mainboard | 44 capacitors | 3.0 | 11.1 |

**ulx3s, starts 0 to 2** (`runs/place-cap/s*`, a copy of the jar with the random start's patch): balls with all four places covered 2, 7, 6, as in the trial; the sessions are
not the trial's byte for byte (the pads for the courtyard).
**Not routed yet:** ulx3s' 18.7 is the trial's, and rp2350-pico2-bb48's 23.2 is of before its eight capacitors moved. Three and five routings, 6 GB each; at 23:50 other
sessions' runs take 36 GB of pere's 33, so they wait, and for the user's word (over 30 minutes on pere one at a time).

### 2026-12-26, 11:11: the owed routings, on chatelet

pere holds 42 of its 45 GB with other sessions' runs; chatelet had 11 GB available (three mainboards and cparti of the router's session, 4 GB to stay free), so room for one
run of 6 GB. The eight placements of `runs/place-cap/s*` are routed there one after the other, ulx3s' three first, then rp2350-pico2-bb48's five
(`chatelet:git/routing/rr-place/runs/place-cap`: `go.sh`, which starts a run only with 10 GB available and skips what has its line in `results.txt`; `route.sh`, that of
`archive/place-ulx3s` with the same router's jar, `runs/place-8/rr.jar`; the tools copied beside; both scripts are in `archive/place-cap`). chatelet is reached as
`chatelet.local`.

**Decided before:** whether the rule as built keeps what its trial gave. ulx3s by the mean of what is open in KiCad over starts 0 to 2: 27.7 before, 18.7 in the trial, the
designer's 6. rp2350-pico2-bb48, a full board and so a stress case only ("Decided", 4): the mean over five starts against 23.2, to see that it is not made worse.

**Stopped at 12:31** (the user: "I need to cancel the runs, we will continue when there is more capacity available"). No result: the first run, ulx3s' start 0, had gone
1 h 19 without ending (6.8 GB; on pere 23 to 28 minutes with three going), so my estimate of the end was wrong by a factor of three at the least, for a reason not looked
into: time one run on chatelet before estimating a set there. The chain was stopped by its own session (`go.sh`, pid 17846, and its `java`); nothing else was touched; the
line in `~/RUNS.md` is out. Left on chatelet, 29 MB: `git/routing/rr-place` (the tools, the jar, the eight placed boards, `go.sh`). **To go on:** on chatelet
`cd git/routing/rr-place/runs/place-cap && setsid nohup ./go.sh > go.out 2>&1 < /dev/null &` (from a shell there: by `ssh` the command stays attached until the chain ends), or
on pere `runs/place-cap/route.sh NAME runs/place-cap/sN/BOARD/placed BOARD` for each, as `go.sh` does.

### 2026-12-26, 12:40 to 13:00: the documentation

The user: "The documentation site needs to get information on the placement option. This needs a small entry on the root page, an explanation under
\"using the router\", and perhaps an explanation around the technical process somewhere."

- **`docs/using/placing/index.md`** (menu 75, before the reference): which parts are placed, from KiCad, the command line with its options and what it prints,
  reading what it says, how the parts are arranged, a full board, what to expect (the figures of 2026-12-25), what it does not do.
- **`docs/placing-explained/index.md`** (menu 35, after "How it routes"): the steps in the order of the code, with a diagram: what is read, the measure, the room, the
  annealing, `settle` / `fit` / `push`, the four starts, the chips' rules, pairs, the power-only parts, the session, what it does not know. Written from `Placer` as it is
  at 0b709d3; its constants are named so that the page can be held against the code.
- **Entries:** the root page (a paragraph and two lines of the list), "Using the router" (the introduction, the command line, where to go next), the reference (a section
  `rr --place`), the plugin's page (a link; its figures of a full board brought up to the chips' rules: 23 for 19), the architecture's page (the package `place`).
- **Pictures** (`runs/place-docs`): km11g-big with all but its connectors, mounting holes and logo beside the board (`runs/place-km11g-big/1-unplaced`, of 2026-12-24),
  placed with today's jar (1.35 s; **the session is byte for byte that of 2026-12-24**, so that day's routing of it, 396 of 396 and 288 vias, is of this placement), drawn by
  `kicad-cli pcb export svg` (`F.Cu,F.CrtYd,F.Fab,Edge.Cuts`; the picture before with its view widened to the parts beside the board) and made PNG by Inkscape; the routed
  board by `tools/pictures/BoardPicture` from `runs/place-km11g-big/route.ses`.
- `tools/docs-check.sh` OK (28 pages); the two new pages looked at as the site draws them.
- Said there and to be kept true: the placing is newer than release 0.1.0 (the tag is of 2026-12-16).

### 2026-12-27: the chips in one direction

The user: "One problem with that mode is regularity, and that is the largest in chip orientation: they are placed horizontal, vertical, all over the board. This needs to
change, because no designer would ever do that. Make placement prefer one direction over the other, and let it align the majority of chips in that same direction AND
with the same location for "pin 1". It should ONLY disobey for a chip if that placement would really give a very bad routing result (for as far as it knows)."

**What the designers did** (the bench's boards, Glasgow, the mainboard; every part of five pins or more, the corner of its pin 1 seen from its own side): juno-chorus 8 chips
of 8 in one direction, km11g-big 10 of 12 (and 7 of 8 resistor networks, in another), km11g-small 10 of 12 (8 of 8), pic-programmer 4 of 5. The mainboard's back has the corner
of its front, seen from behind (KiCad's angle is -90 for both). Glasgow and ulx3s mix them.

**Built** (`place.PinOne`, `Placer`; no switch):

- **Which parts:** `U` and `IC` of three pins or more; `RN`, `RP`, `Q` and whatever has a chip's package by its footprint's name, of five pins or more. No connectors.
- **The direction** is the corner of pin 1, seen from the part's side of the board: numbered against the clock, chips with pin 1 in one corner have their rows the same way too.
  Pin 1 in no corner (PLCC, one row): KiCad's angle. A pad now carries its number (`KicadParts.PadAt.number`).
- **The price** of lying otherwise (`ASKEW` 0.6, `ASKEW_LEAST` 25 mm) is counted with the length of the nets, in the annealing and after; `fit` tries the common direction
  through all its passes before any other. The least of 25 mm came of rp2040-minimal: its regulator U1, three pins, lay otherwise for 14 mm.
- **All four directions** from the first start, the other three starts in the best: 7 arrangements for 4 before. The chips that stay pay as well, so they give the direction.
- `rr --place` prints the corner with the number of chips, and names those that lie otherwise.
- With the preference off, five boards (km11g-big and -small, juno-chorus, pic-programmer, pico-vga) come out byte for byte as from 0b709d3.

**Routed** (cite, the laptop, two at a time beside other runs; `archive/place-align`: `job4.sh`, `results.txt`; the parts but connectors, switches, holes and those over the edge
placed anew, the bench's settings with `pairs.stop=false`, KiCad's count of what is open; one run each, by the first random start). "Free" is the placer as it was, 0.6 the price as built,
1 a trial of it:

| Board | Open: free | 0.6 | 1 | Vias: free | 0.6 | 1 | Signal nets, mm: free | 0.6 | 1 |
|---|---|---|---|---|---|---|---|---|---|
| pico-vga | 0 | 0 | 0 | 64 | 64 | 66 | 1024 | 1062 | 1063 |
| pic-programmer | 0 | 0 | 0 | 0 | 0 | 0 | 734 | 774 | 750 |
| juno-chorus | 0 | 0 | 0 | 0 | 0 | 2 | 2147 | 2215 | 2313 |
| rp2040-minimal | 0 | 0 | 0 | 48 | 32 | 35 | 1064 | 1051 | 1052 |
| km11g-big | 0 | 0 | - | 269 | 296 | - | 7750 | 7843 | - |
| **km11g-small** | 4 | **13** | 3 | 273 | 281 | 278 | 3727 | 3870 | 3780 |

- **km11g-big from its connectors alone** (`runs/place-align/big`, the documentation's pictures): 21 chips of 21 with pin 1 bottom left, 7858 mm for 7795, 396 of 396 routed,
  288 vias, nothing open in KiCad.
- **Full boards**, placed only: stm32h7 9 chips of 9, 2641 mm for 3038, nothing without room; rp2350-pico2-bb48 4 of 5 (U1 otherwise), 1645 for 1619. ulx3s 10 of 10, 7581 for 7184.
  lily58-pro has one chip and is as before.
- **km11g-small routes worse with pin 1 bottom right.** Not the price: all 21 chips lie in one direction at 0.6 and at 1. More random starts, open in KiCad (signal nets, mm):

  | Chips | Open | Mean | Signal nets |
  |---|---|---|---|
  | free (starts 0, 1, 2) | 4, 4, 4 | 4.0 | 3727, 3845, 3779 |
  | pin 1 bottom left (start 0 at the price 1; 1, 2) | 3, 5, 5 | 4.3 | 3780, 3751, 3823 |
  | pin 1 bottom right (0, 3, 4) | 13, 7, 11 | 10.3 | 3870, 3846, 3854 |

  **Read:** one direction for the chips costs nothing here, the wrong one does (no run of bottom right below 7, none of the others above 5). The length hardly tells them apart (3751 to
  3823 and 3846 to 3870), and of six random starts four take bottom right, the default's among them.
- **A second measure for the direction was looked for and not found** (the user: "Yes"; `archive/place-align`: `cross.py`, `cross2.py`, `ways.py`). How often the straight lines between joined
  pins cross does not tell bottom left (840 to 928) from bottom right (874 to 911). How far nets run back over the chip they leave, because their pin is on the far side, did on the nine
  routed placements of km11g-small: 1283 to 1389 mm at bottom left, 1715 to 1822 at bottom right. **Tried on eight more runs with the direction given and the predictions written down before
  (`job7.sh`, `start7.sh`), it failed on both boards:**

  | Board | Pin 1 | Back over the chip, mm | Predicted | Found, a figure a start |
  |---|---|---|---|---|
  | km11g-small | top left | 1707 to 1737 | 7 to 13 open | **2, 0, 1 open** (the designer's 1) |
  | km11g-small | top right | 1470 to 1499 | between | 12, 5 open |
  | km11g-big | top left | 1617 to 1912 | clearly fewer vias than bottom left | 272, 290 vias; bottom left (3784 to 3856 mm) 296, 262 |

  **Read:** on km11g-small the direction decides (top left 1.0 open, bottom left 4.3, top right 8.5, bottom right 10.3; two or three runs each), on km11g-big it does not, and nothing the placer can
  count says which. The choice stays by the length.
- **Every start in every direction** (16 arrangements for 7) was tried and taken out: the same arrangement in 10 of 12 tries, in the other two 0.6 and 2.1 % shorter.
- **The large boards** (placed only, on cite with three threads beside other runs; no check by KiCad): the mainboard 133 chips in one direction and 3 resistor networks otherwise, 25346 mm for
  24019; Glasgow 74 of 74, 8225 for 9045; PocketBeagle 3 of 3, 2286 for 2307. 180 and 436 s for the first two, not comparable with the earlier times; 7 arrangements for 4 take
  longer where the threads are few.

**Tests:** `theChipsLieWithPinOneInTheSameCorner`, `theChipsThatStayGiveTheDirection`, `aChipWithAllItsNetsOnTheWrongSidesMayLieOtherwise`, `whichPartsAreLaidInOneDirection`. The suite on
cite: 585 tests, all passing; the plugin's 18; `tools/docs-check.sh` OK. The bench not run: only `place` and `io.KicadParts`, which only `place` reads, are changed.

Not done: transistors of three pins, which the designers mostly lay one way too; rows.

### 2026-12-27, evening: the small capacitors beside their chips

The user: "One more thing: decoupling caps. Small value capacitors (usually 100nF) over power should be moved next to each chip."

**What was wrong** (`archive/place-align/caps.py`: a capacitor to 220 nF between a supply and ground, from its supply pad's edge to the nearest chip pin on that net, median mm): they came last, to a
pin already chosen, but outside the room the chip keeps for its traces. km11g-big 4.7 (the designer 2.2), pico-vga 6.9 (2.2), rp2040-minimal 5.9 (1.9), ulx3s 6.2 (0.0, under its BGA).

**Built** (`place.Decoupling`, and in `Placer`: `group`, `apart`, `easily`; `KicadParts.ground`, `.supply`; `PinOne.active`):

- Capacitors of 1 uF or less by their value, on a supply (any net with a power pin, a zone or a voltage in its name, however few pads). One for each supply of each chip first, the chips with
  the most pins first; of the chip's own sheet, of its side, nearest 100 nF. The others to the chips with the most supply pins for those they have.
- A chip and those on its side are **one part** while the board is placed; the capacitors of a chip that stays are put beside it. One on the other side goes, when all have their place, to the free place nearest its pin.
- `GROWS`, 0.1 mm for each mm2 the box of the two grows: without it a capacitor lay past the chip's corner (km11g-small 4127 mm of signal nets for 3903, the mainboard 26586 for 25337); 0.3 cost Glasgow a part.
- **Where any part finds no place that way** (`easily`: no search by the shapes as they are, 30 pushes) the board is placed with each capacitor by itself, near its own pin. Without this stm32h7 took over six
  minutes, PocketBeagle lost X2 and rp2350-pico2-bb48 D1.
- Told: `small capacitors placed beside their chip` (5 mm), `small capacitors further from their chip, for want of room`.
- Found on the way: the map of free room judges a cell by its middle, so a fiducial's own clearance came out up to 0.13 mm short (rp2350-pico2-bb48, L2 0.986 for 1.016 mm). It has a margin now; `aFiducialKeepsTheClearanceItAsksFor` fails without it.

| Board | Median, mm: designer | before | now | Signal nets, mm: before | now |
|---|---|---|---|---|---|
| km11g-big | 2.2 | 4.7 | 0.8 | 7843 | 7865 |
| km11g-small | 2.8 | 3.1 | 0.8 | 3870 | 3903 |
| pico-vga | 2.2 | 6.9 | 0.7 | 1062 | 1085 |
| rp2040-minimal | 1.9 | 5.9 | 1.4 | 1051 | 1088 |
| rp2040-devboard | 1.5 | - | 1.7 | - | 844 |
| rp2350-pico2-bb48 | 1.0 | - | 0.6 | 1645 | 1676 |
| ulx3s | 0.0 | 6.2 | 2.2 | 7581 | 7602 |
| stm32h7 (full: each by itself) | 0.7 | - | 1.8 | 2641 | 2641 |
| the mainboard | 3.0 | - | 0.8 | 25346 | 25337 |
| Glasgow | 0.6 | - | 0.7 (of 7 only; 109 of 110 to 1 uF within 5 mm) | 8225 | **9163** |

**Time:** Glasgow (715 parts) 210 s on cite with its 16 threads, alone but for one other session's light load; km11g-big from its connectors 4 s on pere, busy. The documentation says some minutes for 700 parts now, where it said about one.

KiCad finds nothing new on 13 of 14 boards (`kc.sh`; the last fix, the fiducial's margin, checked on rp2350-pico2-bb48 only); lily58-pro's U1 has no room, as before. PocketBeagle's two lie 12 mm off, and are named.

**Routed**, the same direction and random start without and with the capacitors beside their chips (`job7.sh`, `job8.sh`; one run each):

| Board, pin 1, start | Open: without | with | Vias: without | with |
|---|---|---|---|---|
| km11g-small, top left, 0 | 2 | 2 | 285 | 280 |
| km11g-small, top left, 1 | 0 | 3 | 275 | 289 |
| km11g-small, top left, 2 | 1 | 5 | 268 | 285 |
| km11g-big, top left, 0 | 0 | 0 | 272 | 306 |
| km11g-big, top left, 1 | 0 | 0 | 290 | 278 |
| km11g-big, by the length (bottom left) | 0 | 0 | 296 | 301 |
| pico-vga | 0 | 0 | 64 | 64 |
| rp2040-minimal | 0 | 0 | 32 | 51 |

km11g-small loses a little: 3.3 open for 1.0 (three runs each). **Nine of the ten are ground pads the pour does not reach** (KiCad's nets and the router's estimate agree): the edge connector's J1-AC2 and J1-BC2
five times, U3-8, U2-10, RN2-1 and one of a capacitor (C11-2). Signals: one open in the three runs, for two in the three before.

**km11g-small as the placer places it now** (the direction by the length; starts 0 and 1): 6 and 6 open, 285 and 284 vias; three and one of them ground pads by the router's estimate. Before the capacitors' rule
start 0 left 13, at another direction (bottom right; now bottom left, 3903 mm). So the direction still weighs more than the capacitors do.

**The documentation's board** (km11g-big from its connectors, `runs/place-align/big2`): 21 chips of 21 bottom left, 12 capacitors beside U1 to U12, 7898 mm, 396 of 396 routed, 284 vias, nothing open in KiCad.
The three pictures are of it, but for the first, which did not change.

**Tests:** `aSmallCapacitorGoesBesideEachChip`, `aSmallCapacitorGoesBesideAChipThatStaysAndUnderOneFromTheOtherSide`, `aBoardTooFullForAChipWithItsCapacitorsIsPlacedAllTheSame`, `aCapacitorsValueIsRead`,
`aFiducialKeepsTheClearanceItAsksFor`. Run: `PlacerTest` 26, `InitialSetTest` 8, the KiCad readers', the plugin's 18, `tools/docs-check.sh`. The whole suite and the bench not: only `place` and `io.KicadParts`, which only `place` reads, are changed.
