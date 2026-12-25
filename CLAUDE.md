# RubberRouter (`rr`): notes for continuing work

RubberRouter, `rr` for short, is a topological PCB autorouter in Java (package `to.etc.rr`, program `rr`, jar
`build/libs/rr-0.1.0-all.jar`, environment `RR_OPTS`, `RR_WORKERS`, `RR_CHECK_UNDO`). It began as a port of the
Python WeaveEngine (`../WeaveEngine`), whose name it carried until 2026-12-03; the journal still says WeaveEngine.
The `-Dwe.*` switches keep their prefix, and the SES and DSN files still say `host_cad weaveengine`. **Jars built
before the rename (all of `build/eval-2026-11-17/`) have the classes as `to.etc.weaveengine.*`; the scripts there
name that package.** The KiCad plugin is in `kicad-plugin/` (a first version; tried inside the editor by the user, T28 done).

## Where things are

| File | What it holds |
|---|---|
| `notes/state.md` | **Read first.** Where each board stands (the baseline runs and their figures), the defaults, the candidate switches with what is owed to judge them, and what waits for the user |
| `notes/todo.md` | The to-do list, open items only, **in the order they will be done**: the first is next |
| `notes/done.md` | The finished items by number, and the earlier long notes of the open ones |
| `review-3.md` | Review 3 (2026-12-22): the code, the electrical choices, the to-do list, the test boards; every finding with a code (C, P, E, L, B, F, K, G), which T42 to T58 refer to |
| `notes/decisions.md` | The user's decisions and principles, dated, quoted where the words were written down |
| `notes/tried.md` | What was measured and taken out, with where its patch and evidence are |
| `notes/boards.md` | Where the large boards came from, what was changed on the copies, the scratch tools that run and measure them |
| `notes/01`… `notes/10`… | The journal: every measurement and night, by date (index: `notes/README.md`) |
| `DEVELOPMENT.md` | How a change is judged, the boards and what each tests, the tests |
| `docs/` | The documentation: how the router is used (`using/`), how it routes (`routing-explained/`), the code (`architecture/`), every `-Dwe.*` switch by group (`switches/`), the mathematics behind it |
| `README.md` | What it is, building, tests, benchmarks |
| `archive/eval-2026-11-17/` | The scripts, patches and small result files of the runs the notes name, by the notes' paths (records; `archive/README.md`) |
| `baselines/` | Not in git: the whole runs new runs are read against (`notes/state.md`), copied out of `build/` |
| `notes/19-placement.md` | The placement mode (`rr --place`, package `place`, the plugin's placing button): its own decisions, state, steps and journal, worked on in the checkout `~/git/routing/rubberrouter-placement`. **Working there: read its "Where it stands" first** |
| `tools/` | The tools that run and measure, kept working (`tools/README.md`); new runs go under `runs/` (not in git) |
| `kicad-plugin/` | The KiCad plugin (first version, 2026-12-08; `notes/13-kicad-plugin.md`, T28): its package, `package.py` builds the manager's zip |

**How to write them.** The evidence goes in the journal (a dated entry, every number). The conclusion goes in
`state.md`, `todo.md`, `decisions.md` or `tried.md`, replacing what it overrides: those files are kept current,
not appended to. **An item of `todo.md` stays short** (the user, 2026-12-23): *What*, *Now*, *Next*, *See*, a few lines each, no
measurements; its place in the file is its place in the order; when it is done it moves to `done.md`. When a switch is added, becomes a default or is taken out, change its line in `docs/switches/`
too. **A new switch also gets an explanation on its group's page** (the user, 2026-12-05), not only its row:
what problem it answers, what it does, and what it did on the boards, with a picture where one helps; a line
on `docs/switches/new/index.md` under the day it was added; and an anchor `<a id="we-name-with-hyphens"></a>`
at its explanation (or its row), which its row in `docs/switches/index.md` links to. Read the
part you need, not all of it.

**The documentation is published** at https://etc.to/software/rubberrouter/, the user's website. It is made by
sigeto from `~/git/fjalvingh.github.io`, whose `site/content/software/rubberrouter/include.txt` fetches `docs/`
from this repository's `main` on GitHub. **The site is built only when its own repository gets a push** (GitHub
Actions, "Build and publish site"), not when this one does. **The user pushes `main` and rebuilds the site
themselves** (2026-12-05): commit the `docs/` change, check it with `tools/docs-check.sh`, and say it is ready;
do not push or rerun the site's workflow. Never push the site repository; that is the user's.

`docs/` has one directory with an `index.md` a page, the pictures beside it, menu order by front matter (`menu:
sort:` from 10 by 10), and links that stay inside `docs/`. Only how the router is used and how it works goes there.
Check with `tools/docs-check.sh [OUTDIR]` (it fails on a dangling link, image or `#anchor` and on a PlantUML
error; with OUTDIR, look at `OUTDIR/rubberrouter/.../index.html` in a browser). sigeto's Markdown, beyond
GitHub's (all of it: `~/git/fjalvingh.github.io/sitegenerator/README.md`, "Markdown features"):

- **Callouts**: a block whose every line starts `!w ` (warning), `!i ` (note), `!v ` (good), `!x ` (error); a
  line `!i ` with nothing after it is a paragraph break inside the box. Use them for what a reader must not miss:
  a result to check by KiCad, a switch that is off, a known limit.
- **Diagrams**: a ` ```plantuml title="What it shows" ` fence becomes an SVG beside the page (Graphviz is
  installed; `@startuml` may be left out; any PlantUML warning stops the build). For stages, flows, the packages.
- **Figures**: an image alone in its paragraph is a figure, its alt text the visible caption: write it as a
  sentence. Images on consecutive lines are one figure with one caption.
- `[TOC hierarchy]` for a contents list (h2 and below); `H~2~O`, `2^16^` (one word between the markers);
  `${name}` variables of the site (`\${` for a literal one); `:emoji:`.

On GitHub (the README links into `docs/`) a callout shows as plain `!w` text and a diagram as its source; the
site is where the documentation is read.

## Now (2026-12-22, 13:00)

Kept short on purpose (the user, 2026-12-10: the tokens): the detail is in `notes/state.md` (read it first),
`notes/todo.md`, `notes/decisions.md` and the journal `notes/11-pairs.md`. Replace this list, do not append.

- **The order of work is review 3's since 2026-12-22** (the user; `review-3.md` section 5, `notes/todo.md`, `notes/decisions.md`): **T42** the
  basics into git (the scratch tools, the patches, the bench's reference as checksums, the baselines' small files, the licence texts), **T43** the
  boards for the testing gap (each new board measured once at today's defaults before any fix), **T44** the safety net (one command for the suite
  and the bench check, a dropped variant fails it, runs record their switches and commit, unknown `-Dwe.*` names refused), **T45** the quick wins,
  then the larger issues from T46 on. **The bench's boards were changed first (the user, 2026-12-22; T43): nine boards, six new** (few
  boards, each earning its place; `boards/README.md`, `done.md` T43, `notes/18-review-3.md`); the reference is `tools/bench-reference.sha256`,
  checked by `tools/bench.sh`; the perturbed baseline of the nine is `day22/perturb/nine` (since 2026-12-23 not for the two km11g boards, which have their KiCad files now, nor the three new boards: `baselines/day23/perturb/perturb-three`, `perturb-km`, and `chatelet:rr-wide/perturb-ulx`; 35 minutes at `--jobs 5 --heap 6g`, every run
  with `-Dwe.pairs.stop=false`). **T42 is under way (2026-12-22; `done.md` T42, `notes/18-review-3.md` 15:50 on)**: the scripts, patches and small result files
  of `build/eval-2026-11-17` are in `archive/eval-2026-11-17/` (the user: into the public repository; paths in the notes hold under it), `RouteSome`
  is `bench.RouteSome` (the user), the baselines are copied to `baselines/` (ignored by git) and the checkpoints and KiCad copies deleted (the
  user; 124 GB to 9 GB). **T42 is done** (2026-12-22; the baselines are on both machines): the instruments in use are in `tools/` (`tools/README.md`;
  `kicad_check.sh` gives the stored result of the mainboard's and ulx3s' baselines line for line), `bench.BoardText` writes the names and pads
  files, the licence texts are in the jar (`META-INF/`) and the plugin's zip, **new runs go under `runs/`** (ignored by git), and
  `build/eval-2026-11-17` and `build/perturb` are gone (the user): of a run not in `baselines/` only what `archive/` holds exists
  (`build/perturb/NAME` is `archive/perturb/NAME`, `ref/` is `baselines/ref/`). **T44, the safety net, is done** (2026-12-22; `done.md` T44): `tools/check.sh` is the suite and the bench check in one command (nine minutes); an unknown `-Dwe.*` is refused; exit status 5 to 8 (`docs/using/index.md`). **T43 is done** (2026-12-22, `notes/18-review-3.md` from 17:28): the wide set of six boards on chatelet (`~/git/routing/rr-t43`),
  `KicadFixturesTest`, `export_dsn.py --keep-locked` / `--lock-nets`; the runs are in
  `rr-t43`. **T45, the quick wins, is all but done** (`todo.md` T45): what is left is the gate count off a mainboard run and `corridorCap`'s order
  (the plugin's work folder stays: the user). Found by the wide set and mended: `A.NetClass ==` for a net of several classes, and another net's class
  clearance in the pairs' first stage. **T46 is done** (2026-12-23): `x.paths`, `x.restore`, `x.hold`, `x.catchUp` the default (the user; the bench the same, the mainboard a draw over five seeds), `x.hist` and `x.viaApart` stay off. **The boards rounded off (2026-12-23, the user):** twelve on the bench (with six layers, a rule file, a laid pair, locked tracks), KiCad's check in `tools/check.sh`, the wide set of four by `tools/wide.sh` (`notes/boards.md`). **T47 is done** (2026-12-23: `SetUp` sets the rules for the window and the command line, `SetUpTest` holds them alike). **T48, rule fidelity, is done** (2026-12-23: `io.Limits`, `--pair-names`, zone holes, locked arcs, a custom rule may go below the board's minimum clearance; `done.md` T48). **T49, a rule check after the last two passes, is done** (2026-12-23: `realize.LastCheck`; nothing has made it act yet). **T50 was tried and taken out** (`we.giveWay`: CPArti 62 open to 61 for two hours; `notes/tried.md`). **T62 is mended** (2026-12-23: kept vias' holes, slid vias; the bench's reference anew for ulx3s). **Next: T63** (a net's vias keep its own clearance, `we.ownClearance.vias`, off: cm5io 35.3 to 10.3 open; the mainboard runs on chatelet since 2026-12-24), and **first of the list since 2026-12-24 (the user): T66 to T69** (T65, the reports, is done), from the findings on the mainboard (`mainboard-findings-1.md`; another session is the reviewer); then T60, which waits for T63. No hosted CI
  (the user, 2026-12-22). The licence is the GPL version 3, not "or later" (the user; README and `docs/index.md` corrected, committed with the review
  and the notes of that day, **not pushed: `docs/` is ready for the user to push**).
- **T16 done: `widen` the default since 2026-12-25** (the user; `=false` goes back; `Widen`, `plan.Draws`): when the board is finished the wide nets' narrowed ends get their full width where there is room. T7's definition is agreed (`decisions.md`), `tools/narrow_check.py` checks it. **T4 done: `planes.mainVias` the default since 2026-12-25** (`MainVias`, after `Widen`: as many vias as its width asks where a main path enters a plane). **T66 closed** (`ends.own` taken out, `tried.md`). **T78 is in `main`** (2026-12-25, both switches off): `we.ends.shared` (nets whose end areas are nearly the same share one), `we.ends.toNeck` (a part of only-pinched pads is left to the neck inside its courtyard) and the slow cut of traces by an area's outline mended (the bench byte for byte); owed for `ends.shared`: cparti (running on chatelet, `rr-t78/cparti.sh`) and the mainboard with it on (`todo.md`). The placement's work is merged to 8e0003d (2026-12-25). The reviewer's second findings (`runs/day25/findings-2/mainboard-findings-2.md`, MF9 to MF16) are answered and agreed: T80 to T82 are new, with no place in the order yet; MF13 is decided: the benchmark mainboard stays as it is, everything is judged by it (`decisions.md`). **`we.pours.overlap`** (off; `PourEnds`, the last pass, T69's "also", MF11): a trace that only touches a zone of its net gets a piece of its width into it; verified by the reviewer on `runs/day25/t69/mbs0`; the default is the user's to decide. **In `main` since the evening of 2026-12-25:** the comparison page and lily58-pro's ring rule (662a40a, the comparison session's); the main-vias pass mended (inside a run it passed over a pad's own plane via; T4's figures were of sessions read back); a pair's line warns of a long way round (`Cli.pairLong`), a line names the pins an open connection leaves with nothing joined (`Cli.aloneNotes`); `tools/import_ses.py` takes the hole's mark off (T82); a trial behind `we.pours.join` (`Pad.island`: a zone's edges judged where the trace comes in), owed whole mainboards. T18 (`we.atRule.gates`, `../rr-t18`, not committed) gains on one bench board and loses on four; **it is not taken out before the cause is known** (the user, `decisions.md`): 16 of ulx3s' 26 lost connections are two +3V3 balls (U1-P9, U1-P10) whose trace to a neighbour's plane via is refused, the mechanism not yet known (`todo.md` T18). Two mainboards with `we.pours.join` and the trial are under way on pere, checkpointed (`runs/day25/isle/go.sh 0 3` goes on; `18-review-3.md` 2026-12-25, 23:33 has every restart command). The memory allowed on each machine is in `~/RUNS.md`. Then T67, T69, T68. Under way on chatelet: the mainboard queue (`18-review-3.md`, the end).
- **T38: `planes.spokeTraces` the default since 2026-12-22** (the user; `=false` turns it off; `SpokeTraces`, `Planes.starved`; `notes/16-drawing.md`
  2026-12-21 12:30 to 2026-12-22 11:10): after the routing, a pad the fill joins by too few thermal spokes gets short traces of its net into the fill;
  the routing does not move. Glasgow whole the baseline's routing plus the traces, 279 starved to 152; ulx3s five seeds 206 to 51; CPArti by script
  247 to 132; the suite 412; the bench byte for byte (no bench board has such a pad; `day22/bench/arcsdef` stays the reference).
  chatelet is away until about 2026-12-22/23. T41 and T39 are lower in the order now.
- **T35, the board tidied when drawn: `tidy` the default since 2026-12-18** (the user; `-Dwe.tidy=false` goes back; `notes/16-drawing.md`). Round the
  balls unused ways out, one-layer vias and hooks go while the routing is drawn; then `PeepholePass`, the last thing done to a result (`realize.Peephole`:
  dead ends, vias off the pads of their net, traces pulled straight, corners rounded, no plane parted; pair nets and narrowed traces left alone;
  `-Dwe.tidy.pass=false` without it; `bench.PeepholeRun` does it to a finished run). The mainboard, five seeds, KiCad 11.6 open against 12.2 (`day18/mbt-s*`,
  the new baseline); the bench's reference is now `day22/bench/arcsdef` (`-Dwe.ses.arcs=false`: `day18/bench/d2`; with also `-Dwe.tidy=false`: `day17/bench/def`). A via left on a pad of its net is warned of in the report and the notes (the user: allow and warn; a general
  prevention step is not planned). **`we.planes.offPads`** (2026-12-18, off): a plane pad's via keeps off the other pads of its net (41 of the mainboard's 68
  vias on a pad were that); **the mainboard stops with it** (the pairs' stage loses /mpu/ETH_TRD2: no via in the way, the stage hangs on which variant wins
  a race, **T37**, `notes/16-drawing.md` 17:15 and 19:20), so alone it is no candidate. **T37 built 2026-12-19: `we.pairs.takeBack`** (off;
  `notes/16-drawing.md` 12:20): when a pair fails at the end of the pairs' stage, the necks laid pairs got for another pair's sake are taken back and the pairs
  laid once more, kept if more pairs are laid; the mainboard's losing layings 9 of 9, the bench the same off and on, Glasgow and ulx3s give no neck so it cannot
  act there. The suite passes with both on, PCBWorld the same; ulx3s whole with both, five seeds, a draw (`day18/ulp-s*`). T37's and T40's switches, tests, docs and notes are committed and pushed (2026-12-19, the user; the repository is `fjalvingh/rubberrouter` since that day). **The defaults were decided on 2026-12-19** (the user, "yes"; the tables in `notes/11-pairs.md` 2026-12-19 08:00): `pairs.leaveWays`, `boneOffMiddle` and
  `giveBack.rest` are the default (`=false` goes back; Glasgow KiCad 16.7 to 7.0 open, the mainboard 11.6 to 11.2, ulx3s 5.0 to 4.6), `keptNoBone` and
  `pairs.leavePads` are taken out (`notes/tried.md`, the patches in `day19/`). The new baselines: the mainboard
  `day18/mbg-s*`, ulx3s `day18/ulc-s*`, Glasgow `chatelet:day17/glasgow-os-s*` (`glasgow-ot-s*` with `giveBack.rest` given: the same figures; `notes/state.md`). **The mainboard with `planes.offPads` and `takeBack`, three seeds: nine pairs laid each time, but KiCad 17, 17, 15 open where 11, 11, 12** (`mbp-s0..s2`; seeds 3 and 4 stopped at 19:47, the user: why finish the rest; `notes/16-drawing.md` 19:50): `offPads` is a loss on the mainboard; `takeBack` does its work but has nothing to act on without it. **Decided 2026-12-19 (the user, "Ok, agreed."): both stay off, `takeBack` a trial, `planes.offPads` out; T37 closed.** **From the Python project's later work (the user, 2026-12-19)**: T38 (room for a spoke trace at 67 % of ulx3s' starved pads, 41 % of Glasgow's; **confirmed 2026-12-19 that KiCad counts such a trace**: ulx3s 48 starved to 13, Glasgow 82 to 48, by script on copies, `notes/16-drawing.md` 20:16; to build), first looks at T39 (looks only: 43 places at pads and 71 at vias on the mainboard) and T40 are in `notes/16-drawing.md` 18:00 and 18:05. **T40 built 2026-12-19 (the user: "T40 seems cheaper, let's try that"): `we.ses.arcs`** (`io.Arcs`): the session's curves as arcs of at most a quarter turn, the routing the same; the bench's tracks 64 to 99 % of before, ulx3s whole in KiCad the same report with 820 arcs; the suite 407 with it off and with it on. The mainboard and Glasgow whole with arcs through KiCad (`chatelet:day18/mba-s0`, `day17/glasgow-arcs-s0`): the same routing, the same errors and open connections, Glasgow one copper-sliver warning more (`notes/16-drawing.md` 23:00); **the default since 2026-12-22** (the user, "Yes", after a look inside the editor: "It looks fine."; `=false` goes back; the suite 412, the bench byte for byte `day19/arcs`). Nothing is running. **The documentation's pictures (2026-12-19)**: the mainboard and ulx3s drawn again from runs with the day's defaults (`mbg-s1`, `ula-s3`); `BoardPicture` writes a session's arcs as true arcs (`Check.Wire.centre`), all the pictures drawn so (the mainboard from `chatelet:day18/mba-s0`, seed 0 with arcs: KiCad no error, 11 open, the report as without, 38 780 tracks where 63 008); the root page has its own overview (`docs/overview.svg`), `routing-explained/pipeline.svg` is drawn from the code as it is; the architecture page's section 3 is not gone through. **Both machines go off about 0:00 on 2026-12-20.** T41 perhaps a slack measure. Open: one starved thermal more a ulx3s run.
- **T8 closed 2026-12-13; pairs the default since 2026-12-16** (`-Dwe.pairs=false` off; laid first and kept,
  price 10); the mainboard 18.0 open in KiCad (designers' pairs locked 19.0), Glasgow about 8 more than the
  designers' at U8, which stays. Parked: J6, the neck, the price sweep, T8b, T23.
- **`pairs.channel`, `.outward`, `.portLeads`, `.moveVias` the default since 2026-12-17**, together (`channel` never
  without `moveVias`); `leftLoose` taken out: the mainboard, five seeds, KiCad 14.2 to 12.2 open (`day17/mb4-s*`, the
  baseline until 2026-12-18), Glasgow lays all 23 pairs it can and goes on, ulx3s 4, 3, 8 against 6, 7, 6.
- **"What pairs broke"** (2026-12-17 to 19): the pairs shut in the same balls of Glasgow's U8 every run. Answered by
  `pairs.leaveWays` (a shut-in ball's way out kept free, the pairs laid again) and `boneOffMiddle` (a dog-bone's via
  beside the middle of its gap), the default since 2026-12-19; `keptNoBone` and `pairs.leavePads` tried and taken out.
  /ADC/A1 at U7 is open still.
- **T7 paused** (a wide connection narrowed along its way; 2026-12-15): the user looks at the mainboard's narrow
  runs first; the definition so far in `notes/decisions.md`, the check `tools/narrow_check.py`
  (`notes/17-necking.md`).
- **T9: `t9.repSettle` the default since 2026-12-16** (a repair round ends with the whole settle; off with
  `--fast`): the mainboard from the start, five seeds, KiCad 18.2 to 14.2 open, no board worse, about 1.25 times
  the time; the new baselines in `notes/state.md` (`notes/16-drawing.md`).
- **Checkpoints (T33, committed 2026-12-14)**: `--checkpoints DIR [--checkpoint-every N] [--go-on]
  | --go-on-from DIR`; the bench boards and the mainboard stopped and gone on end byte for byte as the run not
  stopped (`notes/15-checkpoints.md`). A mainboard experiment can go on from another run's checkpoint (about
  520 MB a checkpoint).

**Standing:** No personal detail (travel, where someone is) in tracked files (the user, 2026-12-22). T10 is parked (start no run for it). A waiter tests for a run by its pid or its end file, never by
`pgrep -f` on a text. The documentation and the comments do not refer to the Python (but for the
acknowledgement of its author on the front page and in the README, 2026-12-15), nor to other programs or
toolkits; the repository is to become public, so nothing secret goes into it. Scratch of earlier days:
`notes/boards.md`.

## Working rules

- **Commits:** commit only when asked. A blank line after the subject; end the message with the attribution lines
  the session gives.
- **Determinism:** the router stays deterministic, with no cut-offs that depend on timing. A change meant only for
  speed gives byte-identical SES on every bench board. A change of the routing is judged over perturbed runs
  (`bench.Perturb`), never on one run; the mainboard over several seeds, variant by variant.
- **Long runs:** estimate a run before starting it (time a small one when unsure: a subset's time is not its
  net count); ask before anything that will run more than 30 minutes on pere (the mainboard, perturbed sets).
  **On chatelet no ask** (the user, 2026-12-16): a run of any length that fits an agreed task starts at once. Never cap
  a run with `timeout`. A run that is sound but takes longer than expected, past the agreed end time: leave it
  and tell the user, who decides whether it may finish. A run that is going wrong or is no longer useful may be
  stopped (say so, and note it in the journal): that gives the time to something else (the user, 2026-12-10,
  replacing "never stop it" of 2026-12-06).
- **A set of runs that decides a question stops when the answer can no longer change** (the user, 2026-12-19): say
  before the set starts what it decides and by what measure, read every result as it comes (a waiter on each result
  line, not only on the end file), and stop the rest when they cannot turn it; the room goes to the next thing.
  **Early only for a "no"**: a "yes" that makes a default gets every seed agreed.
- **Machines:** since 2026-12-14 the work runs on **pere** (Core Ultra 9 285K, 24 cores, 60 GB). Every time
  in the journal before then is **chatelet**'s (48 threads, 60 GB): time a baseline on pere before comparing.
  Using chatelet as well, driven from here, is planned.
- **Memory:** the machine has 60 GB; the IDE and browsers take 30 to 42 GB. **Since 2026-12-23 all runs together may take 33 GB on pere
  "for the coming period"** (the user; `TOGETHER=1 tools/check.sh` fits, with nothing beside it). When that period ends, the rule is again: while the user works, all runs
  together "not more than about 16GB": two 6 GB runs, or PCBWorld at 4 jobs (`pw.sh JAR RUN 4`); no perturbed
  set, no mainboard, no `bench2.sh` (5 x 6 GB) without asking. Every run gets at most `-Xmx8g`, subset runs
  `-Xmx4g`; a mainboard at `--heat 8` takes `-Xmx16g` and only with memory free (`free -g` first). Nights and agreed
  windows are as agreed then. Claude Code stops background commands when memory runs low. (Measurements:
  `notes/10-days-2026-11-22-to-12-03.md`, "Memory".)
- **Heap dump on out-of-memory (the user's requirement):** every test and every routing run gets
  `-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=DIR` (DIR must exist). The dump is as large as the heap in use:
  keep it out of git, delete it when done. The Gradle test tasks have it (`build/heapdumps`), `bench.Perturb` gives it
  to its child JVMs; add it by hand to any other `java` command, scratch tools included. For a histogram start
  `java` directly with `&` and use `$!` (not through `/usr/bin/time`).
- **KiCad files:** never hand-edit them; work on copies with the `.kicad_pro` beside them. Never write to the
  omnibone source repository. The CPArti files stay out of git (no licence).

## Build and check

- **The whole check of a change: `tools/check.sh [OUTDIR]`** (the suite, the jar, the bench against the reference, KiCad's check of the bench; `TOGETHER=1` sooner, up to 28 GB).
- `./gradlew -q test fatJar` runs the tests (472 on 2026-12-23, all passing; about 3:30 on pere) and builds the jar. Gradle skips tests whose inputs it holds as up to date (a run of 3 seconds):
  `./gradlew -q test --rerun` forces them.
- **Copy the jar before a long run**: a rebuild during the run would otherwise replace it.
- **Scratch tools:** the `javac` on the PATH is Java 21, the jar is built for Java 25: compile with
  `~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/javac`. A tool that needs package-private API (for example
  `Dogbone.lattice`) must be declared in that package.
- **Bench check (byte-identical SES):** `tools/bench.sh JAR OUTDIR` routes the twelve boards of `boards/` (pic-programmer,
  pico-vga, rp2040-minimal, rp2040-devboard, rp2040-devboard-locked, juno-chorus, lily58-pro, km11g-small, rp2350-pico2-bb48, ulx3s, stm32h7-hdmi-sodimm, km11g-big; about ten minutes,
  two at a time, 6 GB each) and compares each session's checksum with `tools/bench-reference.sha256`; it fails on a
  difference, a variant left out, a stop after the pairs or a missing session. `--record` writes the reference anew, KiCad's part (`tools/bench-kicad.txt`, `tools/bench_kicad.sh`) too (only
  for a change meant to alter the routing). rp2040-minimal and rp2350-pico2-bb48 get `-Dwe.pairs.stop=false` from the
  script. One board by hand:

  ```
  java -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=OUT -cp JAR to.etc.rr.bench.DumpRoute OUT/NAME.json "boards/NAME.dsn" \
       -o OUT/NAME.ses --workers 4 --portfolio 8 --quiet > OUT/NAME.log 2>&1
  ```

- **Mainboard run** (`--heat 4` under `-Xmx8g` about 3:45; `--workers 8 --heat 8` under `-Xmx16g` about half that
  (since R3, 34a6330, the workers cap how many of a heat run at once: `--workers 4 --heat 8` is no faster than
  heat 4), the same result on a board no variant completes; on a board the first heat completes a larger heat can change the result,
  so bench comparisons keep the default):

  ```
  /usr/bin/time -v java -Dwe.check.local=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=OUT -Xlog:gc:file=OUT/gc.log -cp JAR to.etc.rr.bench.DumpRoute \
       OUT/mainboard.json boards-large/omnibone-mainboard.dsn -o OUT/mainboard.ses \
       --portfolio 8 --workers 4 [or: --workers 8 --heat 8] > OUT/mainboard.log 2>&1
  ```

  The last lines of the log give routed/open with causes, the dog-bones, the plane pads not reached, the plane
  groups and the SES measure. `local state check on: ...` comes from `-Dwe.check.local` and is not an error. The
  measure that counts is KiCad's (`tools/kicad_check.sh OUTDIR SES [BOARD]`; `tools/run_board.sh JAR OUTDIR BOARD` does the run
  (with the parallel collector, the mainboard in 12 GB: T72)
  and the check and writes the switches, the commit, time and memory beside them: `X=16g HEAT=8 WORKERS=8 tools/run_board.sh JAR
  runs/NAME omnibone-mainboard "-Dwe.check.local=true"`).
