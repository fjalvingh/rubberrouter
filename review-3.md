# Review 3: code quality, electrical choices, the to-do list, the test boards

2026-12-22, of commit 0fade49. Asked for by the user: the technical quality of the code, the electrical
soundness of the paths chosen, whether the to-do items work toward a properly working router, and whether the
test boards are representative.

**How it was done.** Nothing was built or run. Five reviewers each read one area of the code in full (the
topology core, the orchestration, the drawing, the file readers, the tests with the build and tools); the
electrical side, the notes, the to-do list and the boards were read by the session that wrote this, which also
checked the reviewers' main claims in the files. In this document **verified** means the code path was read and
found as described; **suspected** means it was read but not traced to a failing case. Statements about KiCad's
own behaviour (its pair-name rule, a pad's drill offset, older file formats) are from memory and marked so.
What was not read is listed at the end.

Paths without a directory are under `src/main/java/to/etc/rr/`.

**The codes.** Every issue has a code that is used nowhere else in this document, so that it can be referred
to. The letter says where it belongs; `T` is left to the to-do list (`notes/todo.md`).

| Code | What | Where |
|---|---|---|
| C1 to C20 | the code | section 1 |
| P1 to P11 | the project round the code: tools, build, tests' upkeep, the plugin | section 1 |
| E1 to E10 | the electrical choices | section 2 |
| L1 to L5 | what the to-do list lacks | section 3 |
| B1 to B8 | the test boards | section 4 |
| F1 to F9 | gaps in what the reader takes of KiCad's files | appendix A |
| K1 to K5 | gaps in the router's own rule checks | appendix B |
| G1 to G6 | gaps in the tests | appendix C |

**The proposed order of work is section 5.**

## The verdict

The core is well built and the working method is unusually disciplined. The weak points are around the core:
faults that can hide as "a few more open connections", design rules that are dropped without a word, and a test
base that has almost nothing between tiny two-layer boards and FPGA boards. The to-do list is sound on what it
parks, but its recent items polish the result and none aims at the 11 connections the mainboard still leaves
open.

## 1. Code quality

### What is good

- **The search kernel and the pull geometry.** `topo/Kernel.astar` is allocation-free on flat arrays; the slot
  model (a node is a half-edge and a place, the corner counts are the planarity rule) is sound.
  `realize/RelaxKernel` has no acos or asin, guards every square root and handles coincident and overlapping
  discs explicitly. No unbounded loop was found anywhere in the drawing: every fix-point loop has a cap or
  shrinks a counter.
- **Determinism.** No violation found in the routing path: no clock, random source, identity hash or parallel
  stream decides anything; raced results are merged in item order and the winner is picked by a key with the
  variant's number as the tie. One exception by the letter is C13.
- **Thread isolation.** Each variant gets a full copy of the context; parallelism inside a variant is switched
  off; what is shared is synchronised.
- **Refusals change nothing.** `Sites.flip`, `delete` and `move` refuse before mutating, and tests assert it.
- **The tests.** About 400 methods, roughly 2300 assertions, almost none of the "does not throw" kind. Results
  are measured by independent oracles (`RouterTest.assertClean`, `PairRoutingTest.assertApart`, `io.Check` on
  the written session). `SitesTest.randomOperationsKeepTheInvariants` checks the invariant after each of 10 000
  random operations. Determinism is tested with 1 against 4 workers, in batches, with the exact-undo check, and
  by a checkpoint gone on byte for byte. No test leaks global state.
- **The reader.** It takes far more of KiCad's rules than a DSN router usually does (local clearances with
  KiCad's override semantics, hole clearances, ring and drill minimums, custom pad copper, copper text, mask
  openings, declared net ties, zone priorities, rule severities) and rounds shapes to the safe side (round
  shapes circumscribed, a custom rule's "maybe inside the area" taken as the larger clearance).
- **Reporting.** Every open connection gets a cause; exit statuses have meanings; checkpoints are written
  atomically with field names and report class changes on load.
- **Documentation.** 179 of 180 switches are documented, and the six documented as removed are gone from the
  code. The comments say why, with measurements.
- **The build.** A pinned Gradle wrapper, three pinned dependencies, a reproducible jar, no secret or home path
  in a tracked source file.

### The code (C)

Most important first.

| Code | Finding | Where | State | Why it matters |
|---|---|---|---|---|
| C1 | A variant that throws any `RuntimeException`, the router's own consistency checks included (`Context.checkTouched`, `checkState`, "wire has no path"), is left out of the race; the exit status does not change. Drops in the pairs' stage reach stderr only (`PairsFirst` merges the second stage's statistics). | `Router.java:2883`, `cli/Notes.java:62` | verified | A bug shows up as a slightly worse result, inside the seed noise. No check asserts that nothing was dropped. The 14 baseline runs checked (`day18/mbg-s0..s3`, `ulc-s0..s4`, `day22/t38/ul-s0..s4`) dropped none: a latent risk, not a present one. |
| C2 | Six corrections of known stale-state faults are off (`we.x.paths`, `x.restore`, `x.hold`, `x.catchUp`, `x.hist`, `x.viaApart`), judged on two mainboard seeds (4 fewer routed). Without them: an undone commit that made a via leaves other wires' stored gate paths naming a site that is gone; a new via site inherits the congestion history of whatever held its slot; a restore that changes a site's net does not invalidate the caches keyed on the map's change count. | `plan/Context.java:1174`, `:1180`, `plan/Ripup.java:773`, `topo/Sites.java:246`, `topo/Search.java:367` | faults verified; wrong routing suspected | A consistency fix should be judged on correctness, not on a score inside the noise. It also conflicts with the rule of 2026-12-01 that a fix of a plain fault is on by default. |
| C3 | The undo checker `Ripup.same` compares gate orders, corners, loads, wires, vias and pieces, but not the stored gate paths, the demand, the barrier or the map's tables: it cannot see the fault `x.paths` mends. `Context.restore` leaves out fields (`broke`, `narrowed`, `fails`, `dead`) that each caller patches back by hand, a different subset each time. | `plan/Ripup.java:1497`, `plan/Context.java:2226` | verified | Exact undo rests on discipline. |
| C4 | A gate takes at most 15 wires whatever its width (`n >= SLOTS - 1` skips it, with no congestion price and no diagnosis); long triangle edges are not split (by a search of `geom/Triangulate.java`). Undocumented, untested, hard-coded in four places. | `topo/Kernel.java:426`, `:468`, `:503`, `topo/Sites.java:1214` | limit verified; effect suspected | May bear on T11's buses of 10 to 30 traces across their only way. |
| C5 | A custom rule with any constraint but `clearance` or `track_width` is skipped with no note (`edge_clearance`, `hole_clearance`, `hole_size`, `annular_width`, `via_diameter`, `hole_to_hole`, `physical_clearance`, `disallow`; `skew` without `within_diff_pairs`). A rule whose condition is not understood is dropped with a note inside the long "from X.kicad_pcb: ..." line, not a `WARNING:`. | `io/Kicad.java:1903`, `:1914` | verified | Fab-house rule files carry their limits in exactly these kinds; a rule that raises a clearance (high voltage) is routed at the class clearance. The means to do better exists: the condition's "unknown" truth value already makes `Locals.pair` take the larger clearance. |
| C6 | Pairs are recognised only by `_P`/`_N` and `+`/`-`. KiCad (from memory) skips trailing digits and underscores and then takes `P`/`N` or `+`/`-`: `USB_DP`/`USB_DN`, `CLK_P0`/`CLK_N0`. | `board/Pair.java:60` | code verified; KiCad's rule from memory | Such pairs are routed as two loose nets without a word, now that pairs are the default. Decided 2026-12-22: KiCad's rule is not taken as it is (it would add 28 `GP`/`GN` GPIO on ulx3s and the supply rails `/+15` and `/-15`, beside 5 real serdes pairs); the log is to name what it would pair, and an option is to name pairs by pattern. |
| C7 | The tidy pass and the spoke traces run after the last internal rule check; only the measure of the written session sees them, and that measure uses the same board model as the router. `Peephole.round` accepts a smoothed run when the old one was not clear either. | `Router.java:300`, `realize/Peephole.java:1558` | order verified; effect suspected | A reader error (a hole in the wrong place, a dropped rule) passes both checks; only KiCad catches it. |
| C8 | "Is this copper clear" exists about eight times, with different tolerances (1e-6 to 1.1e-3 mm) and different models of a round pad (a circle, a 16-gon, a 128-gon). Point-to-segment distance exists six times, arc drawing three. | `realize/Drc.java`, `Smooth`, `Teardrop`, `Relax`, `Peephole`, `io/Check.java` | verified | A new rule kind must be added in each place; one missed copy is a violation let through. |
| C9 | 180 switches, about 150 read into `static final` fields at class load, with no registry: a mistyped `-Dwe.*` is silently ignored; the suite can only run one combination; three conventions for truth (`Boolean.getBoolean`, `!"false".equals`, strings); couplings such as "`channel` never without `moveVias`" exist only in the notes. 32 switches of status "out" still have their code in the main loops (about 500 of `Relax.java`'s 2880 lines; `notes/tried.md` records them as worse). | 34 files | verified | Half of every switch is never executed by `./gradlew test` (23 of 396 tests failed when `tidy` became the default, `notes/16-drawing.md:978`). An A/B run with a typing error compares a baseline with itself. |
| C10 | `Router.java` is a static class of 4760 lines; `routeBoard` is one method of about 885 lines with some 30 mutable locals; `Ripup.negotiate` about 360, `Context.commitPlan` about 310, `afterDrawn` about 290. About a third of `negotiate` is experiment branches. A new stage is added by editing the middle of `routeBoard`. Library code prints and exits directly (`Router.java:3935`). | `Router.java:352`, `plan/Ripup.java:123` | verified | Order dependencies between steps are implicit. |
| C11 | The gate-is-over rule exists three times (`Kernel`, `TopoState.fits`, `overflow`) and already differs for wires of no net. | `topo/Kernel.java:526`, `topo/TopoState.java:277`, `:306` | verified | Search and negotiation can disagree after a change to the capacity model. |
| C12 | `TopoState.insert` silently clamps an out-of-range slot and checks nothing against the corner counts; the planarity rule is checked only at a variant's end. Its "gate twice" exception is thrown after four fields are already changed. A search's result is read back against the live map, guarded only by the caller. | `topo/TopoState.java:338`, `:360`, `topo/Search.java:149` | verified | A stale route becomes a crossing found hours later with no pointer to the insert. |
| C13 | `corridorCap` walks a `HashSet` of triangles and takes the first that holds a point; a point on a gate lies in two. | `realize/Relax.java:2504` | iteration verified; outcome suspected | Reproducible in practice for small integers, but against the letter of the determinism rule. |
| C14 | The relax memo (`Kept.stale`) looks only at a wire's own gates, while its disc radii use the margin of every gate at a vertex. | `realize/Relax.java:1726` | dependency verified; effect suspected | A hazard for the byte-identity rule and for checkpoints. |
| C15 | `Planes.count` holds two fill models in one method of 406 lines, switched by whether the starved pads are asked for: the open count and the tidy pass's plane guard use the more optimistic one. A trace laid anew on an outer layer by the tidy pass, and a spoke trace, are not guarded against parting a pour. | `plan/Planes.java:167`, `realize/Peephole.java:204`, `SpokeTraces.java:169` | order verified; effect suspected | `docs/architecture/index.md` says "no plane parted". |
| C16 | Checkpoints mirror the loops' locals by hand (`Checkpoint.Loop`, `Repair`): a new loop-carried local that is not mirrored makes a resumed run differ with no error. | `plan/Checkpoint.java` | verified | Only the byte-for-byte tests guard it. |
| C17 | More than 64 rule areas throws an `IllegalStateException` that nothing catches. | `board/Locals.java:225` | verified | A stack trace for the plugin's user. |
| C18 | A DSN keepout is dropped when its bounding box matches, within 0.01 mm, any rule area that allows tracks; neither layer nor shape is compared. | `io/Dsn.java:739`, `io/Kicad.java:1383` | logic verified; a board that triggers it suspected | Two stacked areas of one outline would lose the real keepout. |
| C19 | A pad's drill `(offset x y)` is added to the hole's position; in KiCad (from memory) the offset moves the copper, not the hole. No sample board has one. | `io/Kicad.java:989` | code verified; KiCad's meaning from memory | A hole kept clear in the wrong place. |
| C20 | The window and the command line set up the rules by two implementations that differ (the edge clearance where the project ignores it, `--ignore-keepouts`, an unreadable project file). The plugin routes in the window; every measurement is made through the command line. | `cli/Cli.java:719`, `Settings.java:475` | verified | What is measured is not exactly what the plugin's user gets. |

### Round the code (P)

| Code | Finding | Why it matters |
|---|---|---|
| P1 | The checks the project's rules depend on are run by hand from pasted commands: the suite, then the nine bench boards against a reference. There is no one command for them. | A step is forgotten or done against the wrong reference. A hosted CI is **not** proposed: everything is worked on and tested here, the deciding runs take hours on machines faster than any CI's, and a CI could only repeat the five-minute suite. It starts to pay in two cases, neither of them now: the plugin on Windows and macOS (a job of minutes that builds the jar and routes one small board on three systems, and shows whether another processor gives the same session byte for byte: Java's `Math.sin` and `atan2` may differ in the last bit; not checked), and somebody else sending a change. |
| P2 | The instruments are untracked. `git ls-files tools` holds `docs-check.sh`, `export_dsn.py`, `narrow_check.py` and the picture tools. `kicad_check.sh` ("the measure that counts"), `pw.sh`, `RouteSome`, the mainboard scripts, the 112 patches `notes/tried.md` points to and every baseline and reference live in `build/eval-2026-11-17` (124 GB), which git ignores and `./gradlew clean` deletes. Other baselines exist only on the second machine. | One `clean` or disk fault takes the instruments and the evidence behind `notes/`. T14 has this as "later". |
| P3 | A run does not record what made it: `DumpRoute` writes the arguments and the costs, not the `-Dwe.*` in effect, the jar's digest or the commit; the version is "0.1.0" for every build. `Checkpoint.switches()` and `program()` already compute exactly this. | A result cannot be traced to its code and settings afterwards. |
| P4 | The measuring tools have no tests (`Perturb.compare`, which judges every routing change). `bench.Run --write` writes into a `bench/` directory that does not exist, so the documented command would fail after routing every board (read, not run). | The judge is unjudged. |
| P5 | Exit status 1 means "clean but something open" and also any I/O fault, uncaught exception or out-of-memory; the plugin then says "some connections are open (or the board could not be read)". | A script, or the plugin's user, cannot tell an open board from a failed run. |
| P6 | The released jar carries no licence texts (checked in `build/libs/rr-0.1.0-all.jar`): not the project's own, nor those of its three libraries. The nine bench boards have no source or licence recorded. `metadata.json` says "GPL-3.0" where the README says "3 or later" (the user, 2026-12-22: it is 3.0; the README and the documentation corrected). Six of the nine boards are the Python project's, which states no source or licence for them either. | To be right before the repository is public. |
| P7 | The plugin has no test, although `core.py` is written to be testable; it leaves a work folder in the temp directory on every run; if the session's import fails the board may be left without its unlocked tracks and the plugin does not say so (suspected); it drops router options silently when it routes in the window. (The first version of this review said it was never tried inside the editor; the user has tried it there, T28 is done: corrected 2026-12-22.) | The plugin is the stated aim. |
| P8 | `CLAUDE.md`, `notes/` and `improvements-2.md` are tracked and hold working detail (machine names, travel, quoted remarks). No secret. | Decided 2026-12-22: they stay tracked, this review with them; personal detail is kept out of tracked files from now on. |
| P9 | About 70 assertions compare exact message text; `ParallelTest` asserts a wall time under 20 s; `PlanTest.unviaOnlyEverTakesViasAway` ends in an assertion that cannot fail; the test task defaults to 4 forks of 4 GB. | Churn on rewording; a failure under load; the 16 GB rule. |
| P10 | The command line: `--workers` is said to default to all cores and is capped at 12; an output name is cut at the last dot of the whole path (`../dir/board` gives `..ses`); values are not validated (a negative margin, a drill larger than its via); `--narrow-nets` and `--seed` are missing from the help; `tools/export_dsn.py` exits 0 when the export fails. | Small traps. |
| P11 | Stale comments (`CostParams.java:56` on the via price, `Drc.java:31` on the margin, `PairTune.java:49` "the SES carries no arcs", `Check`'s "true circles") and Python words left in comments against the standing rule (`CostParams.java:84`, `Sites.java:1549`, `Check.java:704`, `Dsn.java:269`, `Teardrop.java:330`). | A reader is misled. |

## 2. The electrical choices

### Sound

- Pairs laid first as one wide net and kept; the run stops, saying which and why, when a pair cannot be laid;
  short pairs routed loose with a warning.
- The skew verified by KiCad's own rule; 0.13 mm (5 mil) as the default is a sensible strict limit. The
  router tunes to KiCad's measure (0.000 mm in the report); a plain sum of the track lengths gives up to
  0.67 mm on the mainboard, about 4.5 ps, harmless at these speeds.
- No swap of P and N by default.
- Every plane pad gets its own via with a short stub no wider than the pad; power balls are each joined from
  outside the array, not ball to ball.
- T7's rule for narrowing: only a branch, never the trunk or a trace that feeds several; in doubt, leave it
  open and report it.
- Dead ends taken off, teardrops, arcs: no electrical objection.
- A via on a pad of its net is allowed and warned of.
- KiCad's check is the oracle, and the documentation tells the user to run it.

### What I would change (E1 to E7)

- **E1. Meanders are tall and few.** `plan/PairTune.java:108` tries the fewest bumps first, each up to 1.0 mm
  high (`MOST_HIGH`), with legs at the trace's width plus the minimum clearance. The usual guidance for skew
  bumps is the opposite: many low ones (a height of about twice the pair's gap, so about 0.4 mm on the
  mainboard, and a bump at least three trace widths long), placed near the end where the mismatch arises. The
  code takes the first straight stretch that fits, in wire order. Inside a tall bump the pair is uncoupled and
  its impedance rises. This matters for PCIe and faster, not for Ethernet or USB 2.
- **E2. One via per plane pad whatever the current (T4, "later").** A 0.45/0.25 mm via is good for roughly
  1 A. A regulator's output, an inductor or a FET on a plane net gets the same single via as a pull-up
  resistor. The net class's width, or the pad's size, is the proxy at hand. Worth raising in the order.
- **E3. The stitching rule is right but misreports.** "One via per via-width of trace" agrees with the copper
  cross-section (pi x drill x plating against width x thickness) to within about 20 % for vias whose drill is
  half their diameter. But the cap of four is applied before the count (`plan/Stitch.java:147`), so a 5 mm
  trace on 0.6 mm vias is reported as "all as many as their width asks".
- **E4. Narrowed power runs are reported by length only.** The mainboard's log: "+1V8 65.2 mm at 0.165 where
  its class asks 0.6". Over five balls that is about 13 mm and 40 milliohm each, good for roughly 0.6 A at a
  10 C rise by IPC-2221. Resistance and current are what T7's definition already asks of every narrowing;
  printing them for the narrowings that exist today (in a courtyard, to the power balls) is cheap.
- **E5. A plane via stands 0.05 mm from its pad** (`plan/Fanout.java:65`). That leaves no solder-mask web
  between them, so solder can run into the via unless vias are tented. A gap from the rules (the mask's least
  web) would be safer; nearer is better only for inductance.
- **E6. `tools/narrow_check.py:30` reads `10m` as 10 megohm** (the value is lower-cased, and `m` is a
  million). A milliohm current-sense shunt is then judged "draws little", the unsafe direction for T7's check.
- **E7. The pair code's distances are fixed millimetres** (`NEAR` 1.5, `FAR_PORT` 6, `PORT_APART` 8,
  `FAN_REACH` 4, `SHORT` 5, `JOIN_REACH` 1), found on the mainboard, Glasgow and ulx3s. The search elsewhere
  works in median pad pitches. On a board of another scale (a 0.4 mm array, large connectors) they may not
  fit: a risk to the goal "boards like the mainboard, not the mainboard".

### Not modelled (E8 to E10)

- **E8. Spacing beyond the minimum clearance.** A rubber-band router packs long parallel runs at the minimum,
  which is where crosstalk comes from. No pass spreads traces into free room.
- **E9. Reference planes and return paths**: a pair or a fast net changing layer gets no ground via beside it,
  and nothing knows whether a trace runs over a gap in its plane or a pour.
- **E10. Length-matched groups** (memory buses, lanes of an interface) and **net topology** (the order of a
  terminated bus, a decoupling capacitor between its supply and the pin on a board without planes).

These are the designer's to lock by hand before routing. The documentation says so for lengths only
(`docs/using/rules/index.md`, "Known limits"); it should say so for the rest (L5).

## 3. The to-do list against the goal

**The mainboard's open count has stopped moving.** KiCad counts 11, 11, 12, 11, 11 open over five seeds
(`day18/mbg-s*`), after 12.2 and 11.6. The log of seed 0 names the causes: the router's own vias and plane vias
in the way (T10, parked), "its via does not fit" (T17), traces across the way, and two pads no trace can reach
under the rules (U10-5, U10-6: not the router's). Since 2026-12-17 the work went to finish quality (T35, T38,
T40) and the pairs' robustness (T37): right for acceptance, but it does not touch these.

**The parking is sound.** T10, T8b and T23 were each parked with odds and costs stated. T1's text is stale: the
kept result no longer jumps between seeds (the sum over the variants still does, 128 to 151).

**Items of the list this review would move**: T14 (the scratch tools as bench tools) from "later" to first,
with P2; T4 up, with E2; T10 in a narrow form (L1); T39, T41, T36,
T26's knobs and T19 lower.

**What the list lacks (L)**

- **L1. T10 in a narrow form.** Only for the connections still open at the end, lift the own vias the
  diagnosis already names, route, and place them again. The odds are unknown; T10's ceiling runs (2 and 4
  signals open in the best variant with no plane via on the board, against 17 and 16) say there is room.
- **L2. Run time and memory.** 2.5 hours and 16 to 20 GB for the mainboard decide whether the plugin is
  usable; only T20 (ulx3s' time, unexplained) touches it. Memory is roughly proportional to the variants at
  work (about 1.2 GB each on the mainboard), since each holds a full copy of the map and several snapshots.
- **L3. Kept wiring from a real design.** `tools/export_dsn.py` strips every track, locked ones too, so no
  large board has a kept trace; the plugin's main use (lock what matters, route the rest) is tested on
  synthetic boards and on the locked-pair experiments only.
- **L4. Files saved by KiCad 8 or 9**, and a DSN from another tool: every sample is KiCad 10's (F9).
- **L5. The documentation of what is not modelled** (E8 to E10), and a spreading pass (E8) as an item.

A gap that is known and not for now (the user, 2026-12-22; T59 in `notes/todo.md`): the plugin and the router
are tried on Linux only; Windows and macOS are left to the community once there is one.

## 4. Are the test boards representative?

Not yet. They cover the two ends and leave out the middle. (Figures taken from the DSN files on 2026-12-22.)

| Set | What it holds | What it lacks |
|---|---|---|
| The bench, `boards/`, 9 boards | Eight two-layer boards of 113 to 670 pins (ALU 669, RAM Selector Tree 670, km11g-big 529, km11g-small 453, omnibone-bareboard 144, Word of RAM 128, Micromouse 113, blinkSP1), and an old export of ulx3s (4 layers, 1160 pins) | No inner plane (one pour, km11g-small), no pairs, no custom rules, no kept wire; trace widths 0.15 to 0.635 mm |
| PCBWorld, 109 boards (outside the repository) | 107 two-layer, one four-layer; 6 to 101 pins, median 24, nine in ten under 52; 43 with more than one width; 30 with keepouts | No plane, one board with a pair, no kept wire: "108 clean of 109" says little about real work |
| The large boards, `boards-large/`, 5 boards | The mainboard (4 layers, 3336 pins, a 484-ball array at 1.0 mm, 9 pairs), Glasgow (6 layers, 2557 pins, 0.8 mm, 29 pairs), CPArti (4 layers, 1500 pins), ulx3s from source (1160 pins, 0.8 mm), PocketBeagle (4 layers, 483 pins) | One family, FPGA and SiP boards with a ball array; ulx3s counted twice; every one of them tuned on |

**The gaps (B)**

- **B1. No ordinary two- or four-layer microcontroller board**: QFN or QFP at 0.5 mm, 200 to 800 pins, ground
  pours on the routed layers, one USB pair. It is what most users of a KiCad plugin will route first.
- **B2. No board with locked wiring.** No test board holds a single kept wire (L3).
- **B3. No fab-house rule file** (the mainboard's `.kicad_dru` was written to the supported subset; CPArti's
  is skew-only), so C5 has nothing to show itself on.
- **B4. No high-current board** with several widths (a converter, motor drivers), for E2 to E4 and T7.
- **B5. No board of eight layers, no ball array finer than 0.8 mm.**
- **B6. No board the router was not developed on.** With every board tuned on, nothing says whether a default
  generalises.
- **B7. Decisions are close to the noise.** Defaults are decided on the same five seeds of the same boards.
  `giveBack.rest`'s gain of 11.6 to 11.2 open is one seed moving by two connections: fine as "not worse",
  weak as "better".
- **B8. The real-board regression in the suite is thin** (G4): two small two-layer boards end to end.

**A ready source.** The autorouter-bench checkout that PCBWorld comes from (`notes/boards.md`) also holds 8
curated and 25 further real boards with pinned sources and licences, 2 to 8 layers: RP2040 boards, CM4 and CM5
carriers, SoM evaluation boards, an ECP5 board with a 381-ball array, HackRF Pro. No note mentions them. Its
own preparation deletes the zones (there every net is the router's to connect), so they would need exporting
with `tools/export_dsn.py`, zones kept.

## 5. The proposed order of work

Five steps. Each step makes the next one safer or cheaper: what is in git cannot be lost while the rest is
changed; the new boards are measured before any fix, so that the fixes are judged on them and not fitted to
them; the safety net makes a fault show before the larger changes are made. The sizes are estimates, not
measured: **S** an hour or two, **M** half a day to a day, **L** days, with runs.

### Step 1: the basics, into git

| What | Codes | Size |
|---|---|---|
| The scratch tools that measure and run into `tools/` (`kicad_check.sh`, `pw.sh`, `bench.sh`, `mbeval.sh`, `RouteSome`, the mainboard and Glasgow scripts, `pairs.py`, `starved.py` and their kin), with the paths they assume made arguments | P2, T14 | M |
| The 112 patches of `notes/tried.md` into a tracked directory (they are small) | P2 | S |
| The bench's reference as a tracked list of checksums, one per board's session: enough for a byte-for-byte check, and a few hundred bytes | P2, P1 | S |
| The baselines' small files (each run's `kicad_check.out`, the last lines of its log, its properties) into a tracked directory; the bulk (124 GB) moved out of `build/`, where `./gradlew clean` deletes it, and copied to the second machine | P2 | M |
| The licence texts into the jar and the plugin's zip; the bench boards' sources and licences written down; `metadata.json`'s licence as the README's | P6 | S |
| The user's decision on what of `CLAUDE.md`, `notes/` and `improvements-2.md` is published | P8 | the user |

### Step 2: the boards for the testing gap

Done before any fix of steps 3 to 5, and **each new board measured once at today's defaults** (routed,
KiCad's count and check), so that there is a "before".

| What | Codes | Size |
|---|---|---|
| A set that is measured and never tuned on: six to ten boards of the autorouter-bench's 33, exported with their zones kept; chosen to cover a two-layer and a four-layer microcontroller board, a carrier with pairs, one of six or eight layers, one with its own rule file | B6, B1, B5 | L (most of it run time) |
| Two or three mid-size ones of them into the bench (`boards/`), so the byte-for-byte check and the perturbed sets hold a board with planes and a pair | B1, B8, G4 | M |
| One large board exported with its designers' locked tracks kept (`export_dsn.py` given a switch for it), the mainboard's pairs or Glasgow's | B2, L3 | M |
| A board with a fab-house rule file beside it, and small hand-written fixtures for the reader: a rule file with unsupported constraints and conditions, a drill offset, a zone with a hole, a file saved by KiCad 8 or 9 | B3, F1 to F9, L4, G5 | M |
| A high-current board (a converter or motor driver) | B4 | M |
| The rule for reading results on few seeds written into `DEVELOPMENT.md`: "not worse" on five seeds makes a default; "better" needs the difference to be more than one seed's | B7 | S |

### Step 3: the safety net

| What | Codes | Size |
|---|---|---|
| One command that runs the suite and then the nine (later twelve) bench boards against the tracked checksums, and says which board differs | P1 | M |
| A dropped variant is carried into the result from both stages, gives a status of its own, and fails the bench check | C1, P5 | M |
| A run's JSON and log record the `-Dwe.*` in effect, the jar's digest and the commit (from `Checkpoint.switches()` and `program()`) | P3 | S |
| An unknown `-Dwe.*` name is refused at the start (a list of the known names, checked against `docs/switches/index.md` by a test) | C9 | M |
| The undo checker compares the stored gate paths too | C3 | M |
| Exit status 1 only for "something open"; a fault or an out-of-memory gets another, and the plugin says which | P5 | S |
| More than 64 rule areas gives a message, not a stack trace | C17 | S |
| `Perturb.compare` and its helpers get tests; `bench.Run --write` makes its directory | P4, G6 | M |

### Step 4: the quick wins

Each small, none changes a routing (so the bench stays byte for byte), unless said.

| What | Codes | Size |
|---|---|---|
| Count the gates that hold 15 wires in a finished mainboard run, and on which nets' ways they lie | C4 | S |
| A `WARNING:` line for every custom rule not honoured, by name and constraint | C5 | S |
| The stitching's report says when the cap of four was what stopped it | E3 | S |
| Resistance and current (10 C rise) printed for every narrowed run | E4 | S |
| `narrow_check.py` reads `m` as milli | E6 | S |
| `corridorCap`'s set in a fixed order (to be shown byte for byte on the bench) | C13 | S |
| The drill offset checked against KiCad with a fixture, and mended if wrong | C19 | S |
| A warning where the DSN's grid is coarser than the margin; a stop, with a switch to go on, where the `.kicad_pcb` beside the DSN cannot be read | F7, F8 | S |
| The documentation's "Known limits" says what is not modelled | L5, E8 to E10 | S |
| The command line's small traps; stale comments and Python words | P10, P11 | S |
| The tests that cannot fail or depend on the clock | P9 | S |
| T1's text in `notes/todo.md` brought up to date | (section 3) | S |
| The plugin's work folder removed after a run; a test for `core.py` | P7 | M |

### Step 5: the larger issues

In the order I would take them; each is judged by runs, on the old boards and the new.

| # | What | Codes | Size |
|---|---|---|---|
| 1 | The `we.x.*` corrections decided on consistency: with C3's checker on, do the faults occur on the bench and a mainboard run; those that do become defaults | C2 | L |
| 2 | One set-up of the rules for the window and the command line | C20 | M |
| 3 | Rule fidelity: a rule with a condition not understood applied as the larger clearance; the constraints fab files use (`edge_clearance`, `hole_clearance`, `annular_width`, `via_diameter`, `hole_to_hole`) taken; the pair-name rule as KiCad's, after the decision on what ulx3s' `GP`/`GN` are to be | C5, C6, F1 to F6 | L |
| 4 | A rule check after the last two passes, and the plane guard for the tidy pass's moved runs and the spoke traces | C7, C15 | M |
| 5 | Completion: T10 in its narrow form; if step 4's count shows gates at 15 wires on a bus's way, long edges split or more slots; then T17 | L1, C4 | L |
| 6 | Vias by current at plane pads; the via's gap to its pad from the rules | E2 (T4), E5 | L |
| 7 | Meanders low and many, near the end where the mismatch is | E1 | M |
| 8 | The pair code's distances in pad pitches or pair widths | E7 | L |
| 9 | Run time and memory: where they go, and what `--fast` and fewer variants cost | L2 | L |
| 10 | One implementation of "is this copper clear", with the gaps of appendix B closed | C8, K1 to K5 | L |
| 11 | Switches read once a run, not at class load, so that the suite can run both sides; the "out" experiments' code removed | C9 | L |
| 12 | `routeBoard` cut into stages with a seam, when a stage is next touched; not a project of its own | C10 | L |
| 13 | The smaller hazards as they are met: one gate-is-over rule, checks in `TopoState.insert`, the relax memo's dependency, the checkpoint's mirrored locals, the keepout matched by its box | C11, C12, C14, C16, C18 | M each |
| 14 | A pass that spreads traces into free room | E8 | L |

Not placed, because they are the list's own and stay where it has them: T7 (paused, the user's), T9, T26.

## Appendix A: what the reader takes of KiCad's rules

| Rule or construct | State | Where |
|---|---|---|
| Net class clearance | applied; two nets keep the larger; typed clearances (`smd_smd`) ignored | `io/Dsn.java:513`, `board/Rules.java:359` |
| Net class track width | applied | `io/Dsn.java:892` |
| Net class via size and drill | see F1 | `io/Dsn.java:831`, `:902` |
| Net class pair width and gap | read from the project; `diff_pair_via_gap` not read | `io/Kicad.java:363` |
| Pad and footprint local clearance | applied; a smaller override honoured by the check only | `io/Kicad.java:891`, `io/Check.java:342` |
| Board minimum clearance | applied as a floor, also under custom rules | `io/Kicad.java:1443` |
| Minimum track width | the floor for narrowing only (a hard floor of 0.127 mm); see F2 | `io/Kicad.java:1441`, `board/Rules.java:176` |
| Minimum ring, via diameter, drill; hole to hole; hole to copper | applied (severity "ignore" honoured) | `io/Kicad.java:1452` to `:1627` |
| Copper to edge | applied, in the front ends, not the reader (C20) | `cli/Cli.java:805`, `Settings.java:566` |
| Custom `clearance`, `track_width` | applied; the last matching rule wins | `io/Kicad.java:1901`, `board/Locals.java:632` |
| Custom `diff_pair_gap`, `skew within_diff_pairs` | read for the pairs; a gap rule with a layer clause not used (said) | `io/Kicad.java:1987` |
| Other custom constraints | not used, silently (C5): `length`, `diff_pair_uncoupled`, `via_count`, `hole_clearance`, `edge_clearance`, `hole_to_hole`, `hole_size`, `via_diameter`, `annular_width`, `physical_clearance`, `disallow`, `creepage`, `zone_connection`, `thermal_*` | `io/Kicad.java:1903` |
| Conditions understood | `&&`, `||`, `!`, brackets; `intersectsArea`, `insideArea`, `enclosedByArea`, the courtyard functions, `hasNetclass`; `Type`, `NetClass`, `NetName`, `Layer` with `==` or `!=`; the layer clause | `io/Dru.java:163` |
| Conditions not understood | the rule dropped with a note (C5): `inDiffPair`, `isCoupledDiffPair`, `memberOf*`, `isPlated`, `isMicroVia`, `isBlindBuriedVia`, `existsOnLayer`, `fromTo`, `Pad_Type`, `Via_Type`, `Width`, `<` and `>`, property against property | `io/Dru.java:282` |
| Net-tie footprints | read (`net_tie_pad_groups`) | `io/Kicad.java:1675` |
| Zone priority, clearance, connect mode, thermal gap and spoke width, least width, smoothing | applied to the pour model and the fill estimate | `io/Kicad.java:501` |
| Rule areas by kind | tracks and vias, vias only, tracks only, pour only: each taken; pad and footprint flags ignored | `io/Dsn.java:725`, `io/Kicad.java:1338` |
| Locked tracks and vias | kept as obstacles that join their pads; see F5 | `io/Dsn.java:1141` |

**The gaps (F)**

- **F1. A via's drill is known only from KiCad's padstack name** (`Via[..]_D:d_um`): any other name gets half
  the diameter with no note, and a class's via with another name is skipped silently (`io/Dsn.java:847`,
  `:912`). Verified.
- **F2. Class widths are not checked against the board's minimum track width**; it is the floor for narrowing
  only (`board/Rules.java:176`). Verified.
- **F3. Zone holes, hatch, island removal and arcs in zone outlines are not read**; nor a pad's
  `zone_connect` (Glasgow has 14 pads with `zone_connect 0`: a pad the fill does not join is taken as joined
  by its plane; PocketBeagle has two zone holes) (`io/Dsn.java:954`, `io/Kicad.java:936`). Not read: verified;
  the effect on the routing: suspected.
- **F4. Through vias only**: blind, buried and micro vias are neither read nor made; a kept via is an obstacle
  on every layer (`io/Dsn.java:1198`). Verified.
- **F5. A kept wire written as `polyline_path` or `qarc` is not read** (said in the output)
  (`io/Dsn.java:1315`). Verified. A board with locked arc tracks loses them.
- **F6. A plane layer is known only by the DSN's `(type power)`**, which many boards leave at "signal"; a
  board outline of several polygons keeps only the largest, with no note (`io/Dsn.java:556`, `:640`).
  Verified.
- **F7. The output grid is the DSN's, with no check against the margin.** KiCad's 0.1 um is safe; a DSN at
  `mil 10` would round by up to 1.27 um, more than the 1 um margin (`io/Ses.java:251`). Arithmetic verified; a
  DSN that does it suspected.
- **F8. An unreadable `.kicad_pcb` gives a warning and the board is routed on the DSN alone**, without local
  clearances, holes or custom rules; a fault in the board file after parsing surfaces as "not a readable
  Specctra DSN file" (`io/Kicad.java:426`, `io/Dsn.java:458`). No message names a line. A name with a quote or
  a backslash does not survive (`io/Ses.java:461`). Verified.
- **F9. Only KiCad 10's files are tested.** Suspected, from memory of the older forms: zones on `F&B.Cu` or
  `*.Cu` lose their settings (`io/Kicad.java:556`), `gr_arc` in centre-and-angle form is dropped (`:1213`),
  per-layer padstacks are not read.

## Appendix B: how far the router's own rule checks can be trusted

For trace clearances, to about half a micrometre. For anything that depends on the board model (a hole's
place, a dropped rule or keepout), for vias and for the pours, KiCad's check stays necessary.

- **K1. `realize/Drc` checks traces only**, against copper, the edge and each other. Not via to via, via to
  pad, via to edge, hole to hole, teardrops or widths. `io/Check` reads the session back and covers vias and
  teardrop tracks.
- **K2. `Check` measures hole to hole only between the session's vias**, not between a via and a through-hole
  pad (`io/Check.java:376`). Verified.
- **K3. Two traces with a mean width over about 2 mm are never compared**: the search's reach is the widest
  clearance plus 2.0 (`io/Check.java:490`, `:670`). Verified.
- **K4. A teardrop is not tested against another net's teardrop** (`realize/Teardrop.java:593`). Verified.
- **K5. The tolerances leave about half a micrometre unaccounted for**: the margin is 1 um; `Drc` objects only
  beyond 0.1 um inside the rule; the session's arcs may lie up to 1 um off the chords that were checked
  (`io/Arcs.java:32`); `Check` passes up to 1.1 um inside the rule (`io/Check.java:116`). A gap 0.5 to 1.1 um
  short would pass `Check` and could fail KiCad (whose tolerance is from memory). Numbers verified.

## Appendix C: what the tests cover

| Package | Lines | Coverage | Largest classes with no direct test |
|---|---|---|---|
| root | 9 100 | good through `RouterTest` (integration) | `Router`'s stages one by one; `PairsFirst` (1 116); `ProgressEstimate` |
| topo | 6 200 | good: `Sites`, `Search`, `TopoState`, copies | `PlanarMap` indirect; `Kernel` one test |
| plan | 19 300 | mixed | `PairNets` (3 846); `Ripup` (1 817) indirect; `Diagnosis`, `Cuts`, `ViaBlame`, `Escape`, `Slide` |
| realize | 7 600 | `Peephole` good (14 cases); `RelaxKernel`, `Smooth`, `Teardrop` one to five cases | `Relax` (2 880, 19 switches); `Drc`; `Exact` |
| io | 5 700 | good: one construct a test, on small hand-written files | see G5 |
| board, geom | 4 500 | indirect | `Locals` (1 196) through `LocalRulesTest`; `Exits`, `Geo` |
| app, cli | 6 600 | smoke tests with screenshots; output text | the argument parser; the window's rule set-up against the command line's |
| bench | 1 900 | `Generators` only | see G6 |

**The gaps (G)**

- **G1. `PairNets` is reached by about 52 tests, all on tiny boards**: none with a ball array and several
  pairs contending, which is where the mainboard and Glasgow gave trouble.
- **G2. `Relax`, `Drc` and `Exact` have no direct test**; `Drc.Live` is said to give the same order as the
  exact check and only the bench's byte identity backs that; `RelaxKernel` has no invariant test (a pulled
  string keeps its distance from every disc).
- **G3. The topology's random test does not compare the kept loads with a fresh tally**, does not run
  `Sites.undo`, and uses one wire weight; the 15-slot limit (C4) and the cost's optimality are not tested.
- **G4. The default suite routes two real boards end to end** (blinkSP1, omnibone-bareboard), both two-layer;
  no test routes a real board with planes, a ball array or pairs, and none compares a session with a stored
  file.
- **G5. The reader has no fixture** for a file of KiCad 8 or 9, a rule file with unsupported constraints or
  conditions, a drill offset, a zone with a hole, more than 64 areas.
- **G6. The measuring tools have no test** (`Perturb.compare`, `DumpRoute`; P4).

## Appendix D: what was not read

- **Read in full**: all of `topo/`; `Router.java`, `plan/Context.java`, `plan/Ripup.java`,
  `plan/Checkpoint.java`, `Parallel.java`; `realize/Relax.java`, `Peephole.java`, `Drc.java`, `RelaxKernel.java`;
  `io/Dsn.java`, `io/Kicad.java`, `board/Rules.java`, `board/Locals.java`; `plan/PairTune.java`,
  `plan/Stitch.java`; `notes/state.md`, `todo.md`, `decisions.md`, `boards.md`; `DEVELOPMENT.md`; the user
  pages on pairs, planes and rules.
- **In part or by search only**: `plan/PairNets.java` (its constants and the first 110 lines), `PairsFirst.java`
  (about half), `plan/Paths.java`, `plan/Diagnosis.java`, `plan/Fanout.java` (its header), `SpokeTraces.java`
  (its header), `Settings.java`, `cli/Cli.java`, `geom/` (so "long edges are not split" rests on a search of
  `Triangulate.java`), the `app` package, most test bodies, the plugin's `notes.py`.
- **Not read**: the journal beyond the entries looked up, `notes/tried.md`, `improvements-2.md`,
  `docs/switches/`, KiCad's source, the libraries' licence files (their licences are from memory: JTS under
  EPL-2.0 or EDL-1.0, Tinfour and Gson under Apache-2.0).
- **Not traced**: `x.hist` and `x.viaApart`; whether `Sites.undo`'s restore of a wire's note is safe when the
  wire was removed and inserted again since; the effect of the readers' gaps on the plan code.
