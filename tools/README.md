# The tools

The scripts that run the router on a board and measure what it made. Each finds the repository from its own
place and takes the directories it reads and writes as arguments; a board is named as in `boards-large/` or
`boards/`. **New runs go under `runs/`** (ignored by git; not under `build/`, which `./gradlew clean` deletes).
The first lines of each script say how it is called. The Python scripts that read a board need a `python3` with
KiCad's `pcbnew` module; some need `shapely` or `PIL`.

## Running

| Tool | What it does |
|---|---|
| `check.sh [OUTDIR]` | **The whole check of a change**: the suite, the jar, `bench.sh`, then `bench_kicad.sh`; says at the end which tests failed and which boards differ or are worse in KiCad. `TOGETHER=1` for the suite and the bench side by side |
| `bench.sh JAR OUTDIR [--record]` | The bench check: the twelve boards of `boards/` routed, each session's checksum against `bench-reference.sha256`; `--record` writes both references |
| `bench_kicad.sh OUTDIR [--record]` | KiCad's check of what `bench.sh` left in OUTDIR: what the routing adds to the bare board's errors and what is open, against `bench-kicad.txt` |
| `wide.sh fetch`, `wide.sh run JAR OUTDIR` | The wide set, four boards never tuned on: fetched from their pinned sources (`wide-boards.sha256`), routed and checked by KiCad |
| `run_board.sh JAR OUTDIR BOARD ["PROPS"] [ARGS...]` | One board whole, then KiCad's check; the jar copied, the switches, commit, time and memory written beside the result. `X`, `GC`, `HEAT`, `SEED`, `WORKERS` in the environment |
| `mutation.sh OUTDIR` | The mutation run of the whole code (T116), in parts, each saved as it ends; run again to go on |
| `room.py --mem GB --cpu THREADS [--alone] -- COMMAND` | **Starts a run when its machine has room for it**, by what the run says it needs, first come, first served; `room.py --list` shows what runs, what waits and the limits (`~/.run-room/limits`). `run_board.sh`, `trial.sh` and `bench.sh` use it by themselves (`ROOM=off`: not). See [Room](#room) |
| `small.sh JAR OUTDIR [BOARD...]` | **The test of a change of the routing** (`CLAUDE.md`, "How we work on the router"): the named small boards of the board collection, or the 82 of `small-boards.txt` (under 60 s each; 5:30 in all on pere), one run each with KiCad's check, against the collection's stored reference; `OPTS` for switches |
| `trial.sh JAR OUTDIR BASE MODE "PROPS" SEED...` | **A trial against a baseline's runs**, seed by seed, in the baseline's own form (heap, collector, heat, workers and switches from each run's `props.txt`): `tail` goes on from the baseline's kept checkpoints and runs only each variant's repairs and what follows, `settle` goes on from each variant's state as its negotiation left it, `pairs` routes whole with the pairs as the baseline laid them, `whole` everything. `UNTIL=drawn` ends each variant at its first drawing (with `pairs` or `settle` only: under that switch a run would lay its own pairs otherwise than a whole run does): a screen of a change to the negotiation or the settling in a third of a run's time (with `pairs`), with no run of the baseline for it. `PAR` at once; a line in `OUTDIR/log.txt` as each run ends; started again it leaves what has a result. After every seed the log gets `trial_read.py`'s line on what the seeds still to come would have to do for a "yes"; **`STOP=Z` ends the set when they cannot** (more than Z standard errors away, not before the second seed; 4 is the careful choice): no further seed is started, the runs going are ended, the log says STOPPED. Only ever for a "no"; the same command without `STOP` takes the set on |
| `nightly.sh DIR` | **The mainboard's guard**, from cron on chatelet: fetches `main`, builds its jar in DIR (a checkout of its own) and routes five whole mainboards of it, seeds 0 to 4 at once, with checkpoints; nothing where the router is that of the last whole set; a set that was stopped is taken on. `DIR/runs/nightly/log.txt` has a line a day (it runs late in the morning; the names still say nightly), the set's `compare.txt` its figures beside the set named in `against`. Cron runs a copy in `DIR/runs/nightly`, `compare_sets.py` beside it: a change here is to be copied there |
| `compare_sets.py NAME=DIR...` | Sets of runs of one board side by side (`DIR/mb-s0`, `mb-s1`, ...): by seed the open connections of every variant, KiCad's count, the time; each set's paired difference from the first with its standard error; what was taken off for a broken rule |
| `trial_read.py BASE TRIAL [--control DIR] [--planned N [--stop Z]] [SEED...]` | How a trial is judged: the open connections of every raced variant, the same seed and variant a pair, the mean difference with its standard error and what the set can show; a variant that is another seed's over again counted once; KiCad's count of the kept results and the processor time beside it. A trial ended at the first drawing is read there, against the same stage line of the baseline's whole runs, and says so: a "no" may be taken from it, a "yes" goes on to whole runs. With `--planned N`, while fewer seeds have a result: what the seeds still to come would have to average for a "yes", and how far that is from the seeds so far; with `--stop Z` the exit code is 3 when, from the second seed on, that is more than Z standard errors |
| `pw.sh JAR OUTDIR [PAR] [ARGS...]` | The 109 small boards of PCBWorld-Bench, scored by the benchmark's own script (`PCBWORLD`: its checkout) |
| `export_dsn.py SRC_DIR NAME OUT_DIR [--keep-locked] [--lock-nets FILE]` | A DSN of a KiCad board, unrouted (tracks, vias and teardrops taken off), with the stripped board and its project file beside it; with `--keep-locked` its locked copper kept, with `--lock-nets` that of the nets named locked first |
| `compare.sh RR.jar FREEROUTING.jar OUTDIR BOARD.dsn...` | The boards routed by this router and by Freerouting on the same cores, both judged by KiCad (`docs/comparison/`); goes on where it was stopped. Times count only on a machine that does nothing else |
| `compare_table.py OUTDIR [--json FILE]`, `compare_table.py --page FILE.json...` | What `compare.sh` left, measured; and the tables of `docs/comparison/` from it |
| `java -cp JAR to.etc.rr.bench.Perturb` | The perturbed set of the bench boards (`DEVELOPMENT.md`) |
| `java -cp JAR to.etc.rr.bench.RouteSome OUT.ses NETS.txt BOARD.dsn` | Only the nets named in a file, on a real board |

## Room

Every run of `run_board.sh`, `trial.sh`, `bench.sh` and `small.sh` takes a ticket with `room.py` and starts as soon as the memory and
the threads it asks are free, whichever set or session the runs before it belong to. A set therefore need not wait for the
end of the set before it: start it behind it, and its first run takes the first place that comes free.

- **A run counts for what it asked**, not for what it holds: a mainboard holds 6 GB for its first twenty minutes and 10.6
  at the end. A run that took more than it asked is marked in `~/.run-room/log`.
- **What runs without a ticket** (other programs, `./gradlew`, runs started by hand) is seen only by the memory it holds now:
  leave room for what it will still take.
- **First come, first served**: a small run waits behind a large one that came earlier, also if it would fit.
- **The limits** are in `~/.run-room/limits` on each machine (`mem` and `cpu` for the runs together, `used` for all
  that is in use on the machine, so that it does not run full), with the date and the words they come from as comments; what holds is the machine's row in `~/RUNS.md`, and a change there is to be made here too. The room
  replaces neither a run's row in `~/RUNS.md` nor the asking before a long run on pere.
- **A run whose time is measured** gets `--alone` (`ALONE=1` with `run_board.sh`); how busy the machine was at its start is
  in `wait.txt`. While it waits nothing that came after it starts: behind five mainboards on chatelet that is up to 1:45,
  so do not put a timed run behind a set without meaning to.
- **What `room.py` says** (why a run waits, again every ten minutes; how long it waited; that it took more than it asked) is
  in `wait.txt`, for the bench in `NAME.wait`.
- The tests: `python3 tools/room_test.py`.

## KiCad's verdict

| Tool | What it does |
|---|---|
| `kicad_check.sh OUTDIR SES [BOARD]` | The session imported into a copy of the board, the zones filled, KiCad's DRC and the pad census; the measure that counts |
| `import_ses.py`, `fill.py`, `conn.py` | Its steps: a session into a board (a copy), every zone refilled, the pad census (connections needed and open, net by net) |
| `pairs.py` | The differential pairs as routed: length, skew, the share that runs coupled |
| `starved.py RUNDIR/kicad BOARD` | KiCad's starved thermals by net, layer and pad kind, and what stands at each pad |
| `grp.py BOARD.kicad_pcb NET`, `zoneclr.py`, `thermals.py` | A net's pad groups as KiCad joins them; the clearance the fill really keeps; pads in a fill by shape |
| `ball.py BOARD.kicad_pcb REF PAD...` | What each pad is joined to directly |
| `cap_hosts.py` | how well a rule without positions tells which chip a decoupling capacitor belongs to (`notes/19-placement.md`) |
| `place_check.py JAR OUTDIR BOARD.kicad_pcb` | `rr --place` tried on a finished board: its parts placed anew on a copy, imported and checked by KiCad against the board as it was |
| `PairLook.java` | How a board's differential pairs lie, from the placement alone; writes the list of their nets for `bench.RouteSome` |
| `narrow_check.py BOARD.kicad_pcb` | Whether the copper of the wide nets is as wide as it has to be, by the user's definition (T7; `notes/decisions.md` 2026-12-25): narrow main paths, the vias into a plane, a trace's overlap with a zone, narrow pairs. Three seconds a mainboard; `--all` lists what is right too |

## A run's own figures

| Tool | What it does |
|---|---|
| `mbeval.sh RUNDIR [CONTROLDIR]` | A mainboard run's figures beside a control's |
| `stages.py RUNDIR...` | The open connections stage by stage, summed over the raced variants |
| `psum.py SET_A SET_B`, `pall.py SET...` | Perturbed sets compared: summed per board, and over all raced variants |
| `open_tally.py RESULT.json... [-- RESULT.json...]` | Which connections stay open, over all raced variants of one set of results, or of two side by side (T96) |
| `diag.py RUNDIR [RUNDIR2]`, `cell.py RUNDIR X0 X1 Y0 Y1` | The first drawing's violations of a diagnostic run (`-Dwe.t1.kinds=true -Dwe.t1.split=true -Dwe.t1.splitList=N`), by kind and place |
| `near3.py SES CLEARANCE` | Traces of two nets drawn nearer than the clearance |
| `exits.py SES [ring...]` | How the mainboard's balls of U1 leave the array |

## Against the designers' routing

The designers' routed boards are not in the repository (`baselines/ref/` on the working machine).

| Tool | What it does |
|---|---|
| `lens.py REF.kicad_pcb RUN.json NAMES.txt` | Length net by net, theirs and ours |
| `detour.py REF.kicad_pcb RUN.json NAMES.txt OUTDIR [N]` | The nets where ours is longest against theirs, with pictures |
| `wound.py RUN.json...`, `round.py RUN.json PADS.txt`, `hops.py RUN.json NAMES.txt LAYERS` | Traces that go round more than they need, what they go round, and long ways round |
| `look.py RUN.json PADS.txt OUT.png X0 Y0 X1 Y1` | A window of a routed board to scale |

`NAMES.txt` is `names/BOARD.txt` (the nets as the router numbers them) and `PADS.txt` a board's pads and fixed
copper; both are written by `java -cp JAR to.etc.rr.bench.BoardText names|pads BOARD.dsn`. `names/u1box.txt` is
the box of the mainboard's U1, for `diag.py`.

`pictures/` holds the programs that draw the documentation's pictures (`meander.py`: a window of one pair); `docs-check.sh` checks `docs/`.

The scripts of earlier runs, as they were, are in `archive/`: records, not kept working.
