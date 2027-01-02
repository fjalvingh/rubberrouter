# Developing RubberRouter

How to change the router without making it worse. The code's layout is in
[`docs/architecture/`](docs/architecture/index.md), how it routes in
[`docs/routing-explained/`](docs/routing-explained/index.md).

## 1. Two kinds of change

**`tools/check.sh` is the check of either**: the whole suite, then the twelve bench boards against the reference,
then KiCad's own check of what the bench made, in one command; at the end it names the tests that failed and the
boards that differ or are worse in KiCad. With `TOGETHER=1` the suite and the bench run side by side, which needs
up to 28 GB.

**A change that is meant only to save time** has to give the same routing to
the last digit, on every board, with and without it. Check it with `bench.DumpRoute` on the boards
of `boards/` and compare the dumps; the SES files must be identical. `tools/bench.sh JAR OUTDIR` does that
against the recorded reference (`tools/bench-reference.sha256`, the checksum of each board's session): it routes the
twelve boards, about nine minutes two at a time, says `same` or `DIFF` for each, and fails on a difference, a
variant left out or a board without a session. When a change is meant to alter the routing, record the reference
anew (`--record`) and say so in the commit.

**A session that is the same as the reference can still be wrong**: a fault that was there when the reference was
recorded stays unseen (three were, in December 2026: arcs too flat for KiCad, teardrops too near each other, a
thermal pad taken for its hole). So `tools/bench_kicad.sh OUTDIR` has KiCad check every bench board that has its
KiCad files, routed and bare, and compares what the routing adds and what is open with `tools/bench-kicad.txt`. It
takes some fifteen seconds. `BenchBoardsTest` holds every
bench board to its KiCad files and its project's rules.

**For the coming time (the user, 2027-01-02) a change is tested on the small fast boards, in the four steps of `CLAUDE.md`, "How we
work on the router"**, and what follows is for when several seeds or the mainboard are called for.

**A change of the routing** is judged on results, over a spread, never on one
run. How a pass ends depends strongly on small differences early on: on
a small surface-mount board that was in the bench until 2026-12-22 a change of 4 % in the via price moved the
result between 41 and 52 connections, and on another the vias changed with nothing but a
different choice of diagonal in a few triangles. So:

- Run each board several times with small perturbations that should not
  matter: the margin (`--margin 0.001`, `0.0011`, `0.0009`), the search
  weighting and the price growth (`CostParams.hWeight`, `presGrowth`).
  `bench.Perturb` does this: every board of `boards/` with nine
  perturbations (the margin at 0.0008 to 0.0012 mm, the weighting and the
  growth 5 % either way), the race as the user gets it, in parallel child
  JVMs (section 2). A change is judged on the race's result, which is what a
  user gets.
- Report median and range of connections routed, vias and copper. Compare
  copper only between runs of equal completion.
- Every result must be clean: the command line's "measured from" line says
  OK; what is judged is the written file, not the state.
- Record the measurement in the journal (`notes/`) and the conclusion in
  `notes/state.md` (or `todo.md`, `tried.md`), replacing what it overrides.
- A board no perturbed set can hold (omnibone-mainboard, below) is judged
  over several seeds (`--seed N`) against control runs of the code before
  with the same seeds, variant by variant: the eight raced variants are eight
  routings of the board, and `stats.race` in `DumpRoute`'s JSON gives what
  each left open, its vias, copper and time. The kept result alone says
  little, and neither does one run: the sum of the variants' open
  connections moves by 30 to 70 between seeds of the same code (302 / 320 /
  329 and 288 / 359 / 316, 2026-11-24), so a difference under about 40 needs
  three seeds or more. Two runs fit at once under `-Xmx16g` each.
- **Reading few seeds.** Five seeds show a loss or a large gain, not a small one. "Not worse" on five seeds is enough to
  make a switch the default when there is another reason for it (a fault mended, a rule kept, a board that completes).
  "Better" needs more than one seed's difference: a mean that moves because one seed moved is no gain (`giveBack.rest`,
  11.6 to 11.2 open, was one seed moving by two). Give every seed's figure, not only the mean.
  This is the general rule; what is being tested may ask for more, or for less.
- Each variant's stage log (`stats.race[i].stages`: committed, every
  negotiation round, negotiated, settled, drawn, each repair, finished) shows
  where a change acts. A change of the negotiation can improve the settled
  count and still lose at the end, when the drawing and its repair add more;
  say which stage moved. Subsets of the mainboard (a few hundred nets,
  `RouteSome`) take 15 to 45 minutes and show the same stages.

Keep what was tried and not kept, with its numbers (in the journal, and the
patch beside it): that is what stops the same experiment being run twice.

## 2. Measuring

```
./gradlew fatJar
JAR=build/libs/rr-0.2.0-all.jar
java -cp $JAR to.etc.rr.bench.DumpRoute out/lily.json boards/lily58-pro.dsn --portfolio 1 --quiet
java -cp $JAR to.etc.rr.bench.Run --write            # every board, the metrics, bench/results-run-java.md
java -cp $JAR to.etc.rr.bench.Run --experiments      # the boards with one part of the method off at a time
java -cp $JAR to.etc.rr.bench.Perf                   # the performance targets
java -cp $JAR to.etc.rr.bench.Perturb --jobs 10 --heap 6g --out runs/perturb/NEW
java -cp $JAR to.etc.rr.bench.Perturb --compare baselines/day22/perturb/nine runs/perturb/NEW
```

`DumpRoute` writes the routing (wires, vias, pieces, metrics), what the
command printed and the time it took.

`Perturb` runs each board with each perturbation as a `DumpRoute` in its own
JVM (`--threads` workers, portfolio 8), as many at once as memory allows: it
learns each board's peak heap from its first run. km11g-big takes about 6 GB, so on a 60 GB machine memory, not cores,
limits it; a set takes about half an hour. It writes every dump and
`summary.md` (median and range of routed, vias, copper and time per board,
and what each raced variant gave); `--compare A B` tells, per board, in how
many perturbations B routed more, as many or fewer (judged by the connections
left open: with the plane groups joined the number of connections differs
between two routings), the violations, and the change of vias and copper
where both left as many open; under the table it names every board and run
that one side lacks or failed. `--boards`, `--runs` choose a part;
`--heap` sets each run's heap (default 4g), `--timeout` the seconds after
which a run is stopped (default: never); a run that goes out of memory leaves
its heap dump beside its files. `--race-all` races all eight variants; options after `--` go to every run
(`-- --cost unviaTrade=30`). Run it from a copied jar while editing the
code: runs started later would otherwise load freshly compiled classes.
Wall times are only comparable on an idle machine: the design records a run
of unchanged code taking 2,008 s against 15 s under load.

Give every `java` command that routes `-XX:+HeapDumpOnOutOfMemoryError
-XX:HeapDumpPath=DIR` (DIR must exist), so that an out-of-memory can be looked
into afterwards; the Gradle test tasks and `Perturb`'s child JVMs have it.
The heap cap cannot change a result. Three switches check the router's own
bookkeeping while it runs, at a cost in time: `-Dwe.check.local=true` (the
loads kept on the gates against a fresh tally), `-Dwe.check.locate=true` (the
grid for locating a point against a fresh sorting), and `Ripup.checkUndo`
(section 3).

The boards (`boards/`), and what each is for:

| Board | Layers | Connections | What it tests |
|---|---|---|---|
| pic-programmer | 2 | 124 | through-hole, traces of 0.5 and 0.8 mm, vias of 1.6 mm, needs no vias; 4 seconds; the board for a test that needs a real file |
| pico-vga | 4 | 92 (229 with the pours') | four layers with planes inside, about 65 vias; 7 seconds |
| rp2040-minimal | 2 | 79 (165) | a QFN at 0.4 mm, a USB pair, pours on both routed layers; half a minute. **At the defaults the router stops after the pairs** (the pair cannot be laid as asked at the connector): the bench gives it `-Dwe.pairs.stop=false`, and the pair is routed as two loose nets |
| juno-chorus | 2 | 297 | through-hole, traces of 1.0 and 1.5 mm, nets of 51, 19 and 18 pins drawn as traces; 10 seconds; the quick board whose raced variants do not all complete, so the one to iterate on |
| lily58-pro | 2 | 319 (438) | a keyboard: 68 keepouts, two pours; 317 of 319 in every run (two pads no trace can reach under its rules), so it moves in vias and copper only; half a minute |
| km11g-small | 2 | 245 | a real dense two-layer board (the km11-2 project), about 220 vias; one ground pin cut off from its pour; a minute |
| rp2350-pico2-bb48 | 4 | 145 (269) | a QFN, a USB-C connector, two pairs, three net classes; 19 open (KiCad, 2026-12-23), no clearance error; two minutes. Stops after the pairs at the defaults too: the bench gives it `-Dwe.pairs.stop=false` |
| rp2040-devboard | 2 | 103 | dense for two layers, and the one board of the bench whose USB pair is laid as asked; 7 open, and its variants move (7 to 12 open): half a minute |
| rp2040-devboard-locked | 2 | 93 | the same with six nets locked (80 tracks and vias): kept wiring; half a minute |
| stm32h7-hdmi-sodimm | 6 | 278 | six layers, a card edge, custom rules (`.kicad_dru`): widths by layer for nets of several classes; about 340 vias; two and a half minutes |
| ulx3s | 4 | 491 (831) | the whole board from its KiCad source: a 381-ball grid at 0.8 mm, 13 pairs, planes, rules at 0.127 mm; one variant only (`boards/ulx3s.args`; the race of eight, 25 minutes and more, is a run of `boards-large/`); 7 open; seven minutes. Until 2026-12-23 it was the same board exported with KiCad's default rules, of which a third could be routed |
| km11g-big | 2 | 396 | the same project as km11g-small, larger: about 275 vias; the board to judge completion on; four to five minutes |

Where each comes from, and its licence: `boards/README.md`. **The wide set**: four more
boards by others are measured and **never tuned on** (seven, buildbotics-controller, kintex-pcie, cm5io;
`tools/wide.sh`, `notes/boards.md`). A fault found there is mended for every board and judged on others. One seed of them
says little. Two more boards are kept outside the bench, for when
a change of the routing is judged (their files are not in the repository; `notes/18-review-3.md`): coldfire (KiCad's
demo, four layers, 14 minutes) and discretesim-hwtest (two layers, dense, 18 open, 5 minutes). **A board goes
into the bench only for what no other board tests, or because it routes in seconds**: one pass is about seventeen
minutes of routing, and every change waits for it.

Real boards are exported from KiCad 10 unrouted with `tools/export_dsn.py`,
run with a `python3` that has KiCad's `pcbnew` module (tracks removed from a
copy of the board, the `.kicad_pro` beside it, `pcbnew.ExportSpecctraDSN`; the
stripped board, saved by `pcbnew`, and its `.kicad_pro` and `.kicad_dru` are
written beside the DSN, which is where the router looks for them). Rule
areas that forbid neither tracks, vias nor pads are removed from the copy as
well: they only scope `.kicad_dru` rules, but the exporter writes every rule
area as a full keepout; the board saved beside the DSN keeps them, for those
rules (since 2026-11-09). (On omnibone-mainboard the full keepouts walled off the FPGA's
escape area and every neck-down, 239 pads.)

`boards-large/` holds the boards too large for the perturbed runs, routed only
on purpose (`bench.Perturb --boards-dir boards-large --heap 16g`). The first
is the mainboard. Its KiCad
files sit beside the DSN (since 2026-11-09; the runs before had none): custom
pad shapes, local and hole clearances, the 0.3 mm edge clearance and the
minimum track width, which lets nets be narrowed; and its custom rules
(`.kicad_dru`) with the rule areas they name, which relax the clearances in
the FPGA's ball field and escape area and neck the differential pairs down at
their pins, and the FPGA's courtyard, inside which traces neck down. Of the
boards of `boards/` stm32h7-hdmi-sodimm has custom rules, and the two km11g boards one the router does not keep to
(how many spokes a pad needs).

| Board | Layers | Connections | What it tests |
|---|---|---|---|
| omnibone-mainboard | 4 (2 planes) | 1231 (2358 with the plane pads, as KiCad counts) | 3400 pads, a 484-ball BGA at 1.0 mm, part and board keepouts, net classes, custom rules and neck-downs, nine differential pairs, about 930 plane pads; no variant connects everything, so every heat of the race runs: about 3.5 hours with the default heats of four under `-Xmx8g`, 1 h 25 min to 2 h 10 min with `--heat 8 --workers 24` under `-Xmx16g` (18 GB resident; 2026-11-24, two runs at once), the same result |

| glasgow | 6 (2 planes) | 1330 | Glasgow revD1 (0BSD): 2557 pads, a BGA-256 at 0.8 mm and two BGA-24, 29 pairs, one net class at 0.09 / 0.1 mm; five hours a run |
| cparti | 4 (2 planes) | 488 | an Artix-7 FTG256 at 1.0 mm, six net classes, pours on the routed layers, a rule area for tracks only; an hour. Not in git: its repository states no licence |
| pocketbeagle | 4 (1 plane) | | the OSD335x SiP (256 balls at 1.27 mm), 12 plane nets, most of them pours on the top layer (CC-BY-4.0); routed with `--no-breakout`, three seeds in two minutes |
| ulx3s | 4 | 463 | the same board as the bench's, exported from its KiCad source with its rules: via channels between the balls exactly as wide as the rules ask, a plane on a layer KiCad calls "signal" |

For these the designers' own routed boards are the reference (trace length
net by net, vias, how much of each pair runs at the pair's gap, how many
groups each plane net is left in): scratch tools so far, named in `CLAUDE.md`.
A board of ours read back through KiCad has every teardrop as a fan of
tracks, so the lengths of our routing are taken from the run's JSON.

**The common boards** are judged on PCBWorld-Bench, 109 small real boards kept
outside the repository: a board passes when KiCad's DRC has no error and
nothing is unconnected (`tools/pw.sh JAR OUTDIR`, seven minutes for all at eight boards at once).
Two seeds, since a board or two flips on any small change.

**Reading a perturbed set:** the kept result of a run is the best of its raced
variants, and on a board the variants differ widely (62 to 132 vias in one run of a
board with three large nets). Compare two sets over all complete variants, not over
the kept results, before saying that a change costs vias or copper.

One run of the mainboard, with what the last lines of the log then give (routed and
open, each open connection's cause, the dog-bones, the plane pads not reached,
the pairs, the measure of the SES):

```
java -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=OUT -Xlog:gc:file=OUT/gc.log \
     -cp JAR to.etc.rr.bench.DumpRoute OUT/mainboard.json boards-large/omnibone-mainboard.dsn \
     -o OUT/mainboard.ses --workers 24 --portfolio 8 --heat 8 > OUT/mainboard.log 2>&1
```

A part of the board can be routed in minutes for a first look at a change:
only the nets named are kept on their pads, the others' pads stay as copper of
no net. That is a scratch tool so far (`RouteSome`), not in the repository;
its results are not comparable with a full run's (a pad of no net asks the
default clearance).

The mainboard's measure is KiCad's: the SES imported into a copy of the board
(with its `.kicad_pro` and `.kicad_dru` beside it, under the board's own file
name, or KiCad's check silently drops the custom rules and the parity
check), the zones filled, the open connections counted from the pads
(sum of pads less one over the nets, 2358), and KiCad's design rules check.
The router's own count leaves the plane pads out.

## 3. The tests

```
./gradlew test                      # everything but the tests tagged slow or app (a few minutes)
./gradlew testSlow                  # the tests tagged slow (a real board end to end)
./gradlew test -PincludeSlowTests   # both
./gradlew testApp                   # the window on a real display
./gradlew test --tests 'to.etc.rr.topo.*'
```

The suite with a switch on is `JAVA_TOOL_OPTIONS=-Dwe.name=true ./gradlew test --rerun`: a `-Dwe.*` given to Gradle itself
does not reach the tests, and the suite then passes at the defaults without a word about it.

A test class is run by one JVM, so a class whose tests take minutes is split (the `RouterBga*` tests are for that
reason not in `RouterTest`).

A test that runs out of memory leaves `build/heapdumps/java_pid<n>.hprof`.

Three kinds:

- **Behaviour tests** (`RouterTest`, `topo.SearchTest`, `topo.TopoStateTest`,
  `topo.SitesTest`, `topo.CopyTest`, `io.IoTest`, `plan.ContextTest`,
  `plan.DogboneTest`, `plan.BreakoutTest`, `plan.FanoutTest`, `realize.RelaxKernelTest` (the pull
  kernel on rows captured from real boards), `realize.SmoothTest`, `realize.TeardropTest`, `LocalRulesTest`,
  `ClassClearanceTest`, `OwnCopperTest`, `SessionTest`, `VizTest`,
  `app.AppTest`, ...). They build
  small boards (`TestBoards`, `plan.PlanBoards`, `bench.Generators`) and
  assert what the router must do: a board routes, the result is clean, a pad
  in a keepout is reached where its copper is free, a via slides.
  `SitesTest.randomOperationsKeepTheInvariants` runs 10,000 random operations
  on the map and checks the rule that keeps the wires planar (`TopoState.checkInvariants`) after each.
- **Fixtures KiCad wrote** (`io.KicadFixturesTest`, `src/test/resources/kicad/make.py`): what the reader makes of a rule
  file, a drill offset, a zone with a hole, against what KiCad makes of them. A line marked FAULT holds a known fault
  as it is today: whoever mends it turns the line round.
- **Determinism tests** (`plan.PlanTest`, `ParallelTest`, `CopyTest`): the
  plan phases on ten synthetic boards decide the same with 1 and 4 worker
  threads, in batches, and with the exact-undo check on; `PlanRun` writes
  every decision as JSON so that the first difference is named.
- **Spikes** (`spike.TinfourSpikeTest`): what a library does, kept as a
  record.

Tests that depend on a map's detail (which site can be made where) run on
Tinfour's own triangulation of the test boards.

### Checking an exact undo

Passes that try something and take it back (`Ripup.untangle`, `replan`,
`Slide`) rely on `Context.record`/`undo` and `lift`/`putBack` being exact.
`Ripup.checkUndo` compares the state after every undone try with a snapshot:
gate orders, corner counts, wires, vias, pieces, loads to 1e-9, and the
stored gate paths. (`PlanTest` leaves those out with `-Dwe.x.paths=false`:
without that correction, the default since 2026-12-23, they go stale on its boards.)
`PlanTest.anUndoneTryLeavesEverythingAsItWas` runs every board with it on and
off and requires the same decisions; switch it on in a test of any new pass
of that kind.

### Mutation runs

A mutant is one small change of the code (`<` to `<=`, a sign, a call left out); the suite is run against it, and one
that survives shows code no test holds. They are for work on the tests, not for every change of the code.

`tools/mutation.sh OUTDIR` runs the whole code (about twelve hours on the laptop); one class:
`./gradlew --no-daemon mutation -Ptargets='to.etc.rr.plan.Planes,to.etc.rr.plan.Planes$*' -Pthreads=4 -Pout=runs/mutation/planes`.

**Test work on a class with mutation runs is finished** (the user, 2027-01-02) when each mutant still not caught is
written down in the work's journal entry with its reason: nothing to see (`<` for `<=` on a distance), not worth a test
(debug output, a figure of a report, wording, the screen, an experiment), or left, and why. No percentage is asked for:
what can be caught at all differs from code to code, and a percentage is met by the easy ones. The share caught is
written down too, as information.

## 4. Reproducible routing

The rules that make the same input give the same routing:

- Every collection whose iteration order can decide a result is a
  `LinkedHashMap`, `LinkedHashSet` or `TreeSet`, or is sorted by an id.
  Nothing is ordered by a hash table's iteration.
- Ties between equals are broken by something named (an id, a gate number),
  never left to whatever comes first.
- Workers never decide the order of anything (architecture, section 5).
- The geometry library is used through `Geo`: buffers at 16 segments per
  quarter circle, overlay with OverlayNG, one precision grid.

## 5. Style

- Google Java Format, 2 spaces, 100 columns.
- Comments say why the code is as it is, in the code's own terms: what it
  does, what it was measured on, what it replaced. No comment needs another
  program or a document outside the repository to be understood.
- Hot loops (`Kernel`, `RelaxKernel`) work on flat primitive arrays and local
  variables, with no objects made per node. Elsewhere, records and small
  classes with public fields.
- No decision may depend on elapsed time, thread scheduling or the number of
  workers (architecture, section 5).
- Build with `-Xlint:all` clean (`build.gradle`).

## 6. Where the work is

`notes/state.md` says where the work stands, `notes/todo.md` holds the
numbered to-do list, `notes/tried.md` what is not worth trying again, and the
rest of `notes/` is the journal with every measurement. The aim after the
routing work is a KiCad plugin.
