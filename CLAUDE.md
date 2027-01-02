# RubberRouter (`rr`): notes for continuing work

RubberRouter, `rr` for short, is a topological PCB autorouter in Java (package `to.etc.rr`, program `rr`, jar
`build/libs/rr-0.2.0-all.jar`, environment `RR_OPTS`, `RR_WORKERS`, `RR_CHECK_UNDO`). It began as a port of the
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
Actions, "Build and publish site"), not when this one does. **Publishing the documentation is allowed** (the user, 2027-01-01; before that the user did it): commit the `docs/` change, check it with `tools/docs-check.sh`, push `main`, then start the site's last build again:
`gh run list -R fjalvingh/fjalvingh.github.io -L 1` for its id and `gh run rerun ID -R fjalvingh/fjalvingh.github.io` (it fetches `docs/` anew; no commit is needed in the site's repository, whose workflow starts on a push only). **Only start the build: do not wait for it or look at the site afterwards** (the user, 2027-01-02, who checks it regularly). The site's repository may be pushed too, but holds the user's own work: change nothing there that this documentation does not need.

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

## Now (2027-01-02, before noon)

Kept short on purpose (the user, 2026-12-10: the tokens). It says where to read and what is under way, nothing more:
where a thing stands is in `notes/state.md`, what is next in `notes/todo.md`. Replace this list, do not append.

- **Read `notes/state.md` first** (its "Where to go on"), then the item in `notes/todo.md`. The journal from 2026-12-26 is
  `notes/20-days-from-2026-12-26.md`; 2026-12-22 to 25 is `notes/18-review-3.md`.
- **The plan:** the small fast boards first, the larger numbers of errors first; how: "How we work on the router", below. What is next: `notes/todo.md`.
- **Under way** (`notes/state.md`, "Where to go on"): `collection`, the night of 2027-01-01 and the morning after, is in `main` since 2027-01-02 (the user). The daily guard on chatelet (`tools/nightly.sh`, from cron; the hour in `~/RUNS.md`)
  is the first to measure all of it on whole mainboards, on 2027-01-03: read `chatelet:rr-nightly/runs/nightly/log.txt` when it is done. chatelet is free to share for all else (`~/RUNS.md`). The last set of five is `runs/main-five` (305 open, KiCad 19, `main` before that merge).
- **Runs and memory:** `~/RUNS.md` lists every session's runs and the memory the user allows on each machine, which is for RubberRouter's
  processes alone. **The limits and their times stand there and nowhere else** (the user, 2027-01-01): not here, not in the notes. `run_board.sh`, `trial.sh` and `bench.sh` start a run when there is room for it (`tools/room.py`, `--list`; `tools/README.md`, "Room"). The machines may be off at night: every long run gets checkpoints,
  and the journal's last entry on the runs has the commands that take them on.
- **Other sessions** work beside this one (the placement mode, the reviewer on the omnibone board, the comparison
  pages). Unfinished work stands in a worktree of its own (`../rr-tNN`), so that `main` stays clean; `notes/state.md`
  names the worktrees with work not committed.

**Standing:** No personal detail (travel, where someone is) in tracked files (the user, 2026-12-22). T10 is parked (start no run for it). A waiter tests for a run by its pid or its end file, never by
`pgrep -f` on a text. The documentation and the comments do not refer to the Python (but for the
acknowledgement of its author on the front page and in the README, 2026-12-15), nor to other programs or
toolkits; the repository is to become public, so nothing secret goes into it. Scratch of earlier days:
`notes/boards.md`.

## How we work on the router (every session, for the coming time)

The user, 2027-01-02. **This section is the one place for it**; where an older note asks for more runs, this holds.

- **The larger numbers first, on the small fast boards.** Choose the work by how many open connections share a cause on boards that route
  in under a minute or two; count from logs that exist before routing anything. A cause worth a few connections is written down and waits.
- **The designer's routing is the measure.** Look first at what the designer did at that spot. Where it does what our rules forbid, that
  board gets a rule that allows the same; where it keeps our rules, the router lacks something.

**Testing a change, in this order; stop at the first step that says no:**

1. **The one board it is for**, one run, seconds to a minute or so: `tools/small.sh JAR OUTDIR BOARD`. A change that does not mend its own board
   goes no further: find out why first.
2. **The small boards once**, when that board improves: `tools/small.sh JAR OUTDIR` (the 82 that route in under 60 s, 5:30 on pere with nothing beside it, KiCad's
   check with it). It names the boards that differ from the reference. A few connections either way on a board may be chance.
3. **Several seeds only when step 2 is too close to call**, and only on the boards that differ.
4. **The whole check once** (`tools/check.sh`), when the change is ready to hand over; then the merge rules below.

**Not for a single change:** the collection's 149 boards (9.5 hours of routing; now and then, before a release say), perturbed sets of the bench, mainboards.
The mainboard's five run once a day on what is in `main`, as the guard (chatelet); the benchmark mainboard stays fixed. A set that
seems to need more than this is asked for first, with what it decides and how long it takes, on chatelet too.

## Sessions and tokens

Agreed with the user, 2027-01-02, to use fewer tokens at about the same pace.

- **One item of `notes/todo.md` per session.** When it is done: the journal and the kept-current notes updated and
  committed, then say that the session can be cleared (`/clear`). Do not go on to the next item in the same session.
  A new session starts from `notes/state.md` and its item, so what it needs must stand there.
- **The user starts the sessions**, and chooses their number, their model and their work; `rr-routing` helps the user decide
  what goes where, and decides when a branch is merged into `main` and pushed. A session keeps to the work it was given.
- **Messages between sessions** only when the other is blocked, or its work is no longer valid. Anything else goes in a file;
  a message is one or two lines with the file's path. No acknowledgements.
- **A merge into `main` takes at most two messages** (the user, 2027-01-02). *Ready*: the working session merges `main` into its
  branch, runs the whole check, writes the results in its notes, then sends `rr-routing` one line: the branch, the commit, the
  evidence's path. *Refused*: `rr-routing` answers only when the branch does not go in, with the reason; that it went in
  is seen in git. `rr-routing` may merge several ready branches together and run the whole check once on the result.
- **What goes where** is written in `notes/todo.md`, not sent round in messages; the user starts a session with its item.
- **Routine work goes to the agent `checker`** (Sonnet, `.claude/agents/checker.md`): `tools/check.sh`, the bench, reading
  logs, tabulating results. Give it the worktree, the command and the question. Not for a single short command, and
  the judgement of a result stays with the session.
- **Output:** long output goes to a file, and only the lines needed are read.

## Working rules

- **Work from an up-to-date `main`** (the user, 2027-01-02): "always work from an up-to-date main, unless the work is clearly related to some regression which needs
  an earlier branch/version." So `git fetch` and `git merge --ff-only origin/main` before reading the notes or making a worktree.
- **Commits:** commit without asking, on a branch or on `main` (notes); **into `main` only the router session (`rr-routing`) merges**; the others hand it their branches. Without asking: what changes no router code (tests, notes, tools) and a fix of a real bug, each once its checks pass, and the user is told. **Any other change of the router is asked for first** (the user, 2027-01-02, replacing "only a merge into `main` is asked for"). Pushing this repository is free too (the user, the same day). A blank line after the subject; end the message with the attribution lines
  the session gives.
- **Determinism:** the router stays deterministic, with no cut-offs that depend on timing. A change meant only for
  speed gives byte-identical SES on every bench board. A change of the routing is judged as
  "How we work on the router" says.
- **Long runs:** estimate a run before starting it (time a small one when unsure: a subset's time is not its
  net count); ask before anything that will run more than 30 minutes on pere (the mainboard, perturbed sets).
  **On chatelet no ask** (the user, 2026-12-16) for a run that "How we work on the router" has a place for. Never cap
  a run with `timeout`. A run that is sound but takes longer than expected, past the agreed end time: leave it
  and tell the user, who decides whether it may finish. A run that is going wrong or is no longer useful may be
  stopped (say so, and note it in the journal): that gives the time to something else (the user, 2026-12-10,
  replacing "never stop it" of 2026-12-06).
- **A set of runs that decides a question stops when the answer can no longer change** (the user, 2026-12-19): say
  before the set starts what it decides and by what measure, read every result as it comes (a waiter on each result
  line, not only on the end file), and stop the rest when they cannot turn it; the room goes to the next thing.
  **Early only for a "no"**: a "yes" that makes a default gets every seed agreed.
- **The time of a mainboard run has a limit; over it, work on speed comes first** (the user, 2026-12-30): "Whenever a single mainboard run exceeds an hour, we have a mandatory session to improve performance." **chatelet is the master** (the user, 2026-12-31: nobody works on it, pere's times swing with what runs beside them):
  a whole run in a set of five at once there takes 2:20 at most (1:42 now); that alone decides. A lone variant (`--portfolio 1 --workers 1`) is the early warning: about 1:20 on chatelet, 50 minutes on pere (35 now). pere's times serve to compare two versions side by side. Every baseline is read
  for it, and a change proposed as a default says how many minutes it costs a run.
- **Machines:** since 2026-12-14 the work runs on **pere** (Core Ultra 9 285K, 24 cores, 60 GB). Every time
  in the journal before then is **chatelet**'s (48 threads, 60 GB): time a baseline on pere before comparing.
  chatelet is used as well, driven from here (`ssh chatelet.local`; the worktrees there are under `~/git/routing/`).
- **Memory:** what all sessions' runs together may take on each machine, and until when, is the row in `~/RUNS.md`: read it and `free -g` before a run, and write no figure or hour of it
  anywhere else. What a run takes: `TOGETHER=1 tools/check.sh` up to 28 GB; every run gets at most `-Xmx8g`, subset runs
  `-Xmx4g`; a mainboard at `--heat 8` takes `-Xmx10g`, 11 GB resident (2026-12-28; 9 GB is to be tried), and only with memory free (`free -g` first). Nights and agreed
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
- `./gradlew -q test fatJar` runs the tests (620 at the last whole run, all passing; about 3:30 on pere) and builds the jar. Gradle skips tests whose inputs it holds as up to date (a run of 3 seconds):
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

- **Mainboard run** (`--heat 4` under `-Xmx8g` about 3:45; `--workers 8 --heat 8` under `-Xmx10g` about half that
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
  and the check and writes the switches, the commit, time and memory beside them: `X=10g HEAT=8 WORKERS=8 tools/run_board.sh JAR
  runs/NAME omnibone-mainboard "-Dwe.check.local=true"`).
