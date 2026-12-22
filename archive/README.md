# The archive of runs' scripts, patches and results

The record behind the notes: every script that started or measured a run, every patch of something that was
tried and taken out, and the small result files of the runs, as they stood in the run directory
`build/eval-2026-11-17` (2026-11-17 to 2026-12-22). The notes name these files by their path under that
directory: **`day19/keptNoBone.patch` in a note is `archive/eval-2026-11-17/day19/keptNoBone.patch` here.**

These are records, not tools: the scripts are not kept working, and most name jars and run directories that
no longer exist. The tools that are kept working are in `tools/`.

| What | Files |
|---|---|
| shell scripts, Python, Java (scratch tools as they were), nets lists | 730 with the patches |
| patches and diffs of what was tried (`notes/tried.md`) | 118 |
| a run's `kicad_check.out`, `props.txt`, `time.txt`, `summary.md`, `results*.txt` | 1367 |
| other printed output and text under 200 kB (`*.out`, `*.txt`, `*.md`) | 1288 |
| the last 40 lines of a run's log, where the run was checked by KiCad (`*.log.tail`) | 468 |

The runs made on the second machine (`day17`, `day18`, `night16` to `night19` for the most part) were added from its
run directory on 2026-12-22, by the same rule and with the same replacements: 313 files and the ends of 78 logs.

`perturb/` holds the same of the perturbed sets that were in `build/perturb` (the old bench boards' sets, 2026-11-08 to
2026-12-15): each set's `summary.md` and the set's printed log. A note's `build/perturb/P-fix` is `archive/perturb/P-fix`
here.

Not here: the sessions, dumps, whole logs, jars and board files of the runs. The router is deterministic: a run
is made again from its commit, its switches (`props.txt`, the script) and the board.

**What was changed in the copies**: the path of the repository on the machine reads `REPO`, the home directory
`/home/USER`, the login name `USER`. Nothing else. `mkarchive.py` is the script that made the copy
(`python3 -I archive/mkarchive.py archive/eval-2026-11-17`, run at the repository's root).

Jars built before 2026-12-03 have the classes as `to.etc.weaveengine.*`, and the scripts of those days name that
package.
