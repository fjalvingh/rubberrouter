# Where the work stands

Rewritten when something changes; not a diary (the journal is). **State of 2026-12-26, 23:57.** The text before this
one (the pairs' history of 2026-12-07 to 13, the baselines of 2026-12-14 to 19, the candidates as they were judged) is in
git: `git show e598881:notes/state.md`; every figure of it is in the journal (`11-pairs.md`, `16-drawing.md`).

**The baseline is `main` with every switch at its default, as decided last** (the user, 2026-12-26; `decisions.md`). A run with a
switch on that is not the default is no baseline.

"Per variant" is the sum of open connections over the eight raced variants; "KiCad" is KiCad's count of open
connections with the zones filled, the measure that counts. Runs are under `runs/` (not in git), the runs others are read
against under `baselines/` (not in git, on both machines); `chatelet:` before a path is the second machine, under
`~/git/routing/`. What runs now, and how much memory the runs may take: `~/RUNS.md`.

## The phase

The order of work is review 3's (`review-3.md` section 5, `todo.md`), changed by the user on 2026-12-24, 25 and 26: **T78,
T68, T60**, then T67, T69 and T51 to T58. **T72 is done by another session** (the user, 2026-12-26). T42 to T49 are done, T50 and T66 were tried and taken out
(`done.md`, `tried.md`). The benchmark mainboard is fixed: everything is judged by it and it must not get worse
(`decisions.md`). The findings on it are the reviewer's (`mainboard-findings-1.md`, MF1 to MF8; the second look, MF9 to
MF16, and the reviewer's own board, TF1 to TF5: `todo.md`'s head says where).

Under way on 2026-12-26:

- **The mainboard's baseline at today's `main`** (the user, 2026-12-26): five seeds, `chatelet:rr-t43/runs-base/mb-s0` to `-s4`, the jar of fb42610 (`rr-main.jar`), heat 4, by `rr-t43/queue.sh`.
  **Seeds 0, 3 and 4 are in: KiCad no error, 11, 13 and 13 open, per variant 160, 157 and 155** (seed 0's checkpoints kept: `runs-base/mb-s0-ck`). Seeds 1 and 2 are going since 21:25 and are cut by the night's
  shutdown; the queue's command takes them on. The baseline of 2026-12-23 below is older than T62's mends, `widen`, `planes.mainVias` and the defaults of 2026-12-26.
  It is without `lastTry` (the default since, 2a2b179): both sides of T78's comparison alike.
- **T78**: the mainboard with `we.ends.shared` (chatelet, `rr-t78/mb.sh`, the same jar), read against that baseline seed by seed. **Three against three are in: KiCad no error, 37 open on both sides, per variant 388**
  **against 472, 8 % less computing** (the journal, 23:20). **The default in `main` since 2026-12-26** (the user). Owed: three mainboards of `main` at its defaults (above, T68), read against these.
- **T89, `we.pairs.viaEnd`** (the default since 2026-12-27): a pair's trace ends at its via. It moves the pairs' copper on the mainboard, so **the baseline above is no longer `main` at its defaults**: the next mainboards at the defaults, owed for
  T68 and T78, are run with it and are the new baseline.
- **T68, the pairs at the Ethernet jack** (in `main` since 2026-12-26, 20:29; worktree `../rr-necks`; judged by the pairs' stage alone on the mainboard, `runs/day26/necks`): the width rule (`pairs.neckPitch`, on), `pairs.cleanup`
  with its limit of 10 mm (the user, 2026-12-26), `pairs.leadsFree`, `pairs.leadsWide` (all off). With all four: nine of nine pairs, KiCad no error, 24.8 mm of trace at 0.1 mm where 34.4 without `leadsWide`
  (`wide3`; its two faults are mended, the journal, 19:25 to 20:20). What is left thin at the jack is ETH_TRD0's leads (5.8 and 7.3 mm), though most of their way has room; PCIE_MPU_TX has 4.6 mm more than before. The whole check
  passes on the worktree as it is (574 tests, the bench as the reference). **A whole mainboard with all four, seed 0, is a loss: KiCad 15 open for 11, per variant 199 for 160** (the journal, 23:31): the three stay off until it is known why. **Owed first: `main` at its defaults on the mainboard, three seeds, for `neckPitch` is on and has not been judged there alone.**
- **T17** is done: `we.lastTry` is the default in `main` (2a2b179, the user's word of 2026-12-26; `done.md`).
- **T63** (`we.ownClearance`, `.vias`): cm5io at today's `main` 43 open to 7 (seed 0). Six mainboards, each side alone at seeds 0, 3 and 4, are going, three on chatelet (`rr-t43/t63.sh`) and three on pere from 2026-12-27, 10:00 (`runs/day27/t63/go.sh`; the journal, 23:05, has every command to start again), before T18's and before T60 is built (the user, 2026-12-26).
- **T18**: nothing runs. The perturbed bench is in for all four sides (the candidates' table): `viaPoints.exact` with `atRule.gates` is the best side (open 385 to 342). Next: the mainboard with both,
  several seeds, against the baseline above, when chatelet has room (2026-12-27).
- **The machines go off in the night of 2026-12-26** (the user; pere and chatelet, not the laptop). Every run on chatelet has checkpoints; the journal's entry of 19:10 has the commands that take them on.
- **No new line of work is started until T78 and T18 are closed** (said to the user, 2026-12-26; T17 is closed); after T68 comes T60 (the user, 2026-12-26). The run time (T72) is another session's; the performance session's findings
  R10 to R22 are its material (the journal, 18:12 to 21:10). T68's pair artefacts are the exception the user asked for. T67's three mainboards with `we.planes.viaGap=0.1` ended on 2026-12-26 (the candidates' table).

- **T7** is under way with the user: the definition is agreed, its faults go to T69 and T68.
- **Not committed, in worktrees:** T18 with `viaPoints.exact` (`../rr-t18`), `viaGap` (`../rr-gap`), T67's lanes (`../rr-t67`), the fix of T69's narrow strip (`../rr-t69`). The finished worktrees
  `rr-t16`, `rr-t4`, `rr-t77`, `rr-t78`, `rr-t69b`, `rr-lasttry` are gone; the run folders of the first five are `runs/from-rr-tNN`.
- **The speed of a set of tests (T72, the session `rr-performance`; 2026-12-27):** in the local `main` since 15:24 (3d0077f, not pushed; the whole check passed on its tree: 583 tests, the
  bench byte for byte, KiCad as recorded; three whole lone mainboard variants, old and new, gave the same session, the new in 22 % less time): the search's two table commits (320cd8c, 0b361dc), the map's log packed (a variant holds 42 % less: four mainboard variants 6.04 GB to 3.49 GB at their third repair round) and the heap's
  choice of the smaller child without a branch (2 %). All speed only. Measured on the mainboard's main negotiation, three runs at once: 31 % less time a variant on pere and 21 % on chatelet at heat 4; three runs at heat 8 take 0.72
  (pere) and 0.61 (chatelet) of the time of two heats of four. **Running:** three whole mainboards at heat 8 with it (chatelet, `rr-perf/c-heat8/runs/heat8`, seeds 0, 3, 4, 16 GB each): what a run holds at its end and what a whole
  set takes; they are `main`'s routing at its defaults with `we.pairs.viaEnd`. The journal, 2026-12-27 "the speed of a set of tests".
- **The start of a run (the same session, 2026-12-27; the branch's 3be0c89 and 537dde1, not in `main`; the whole check passed at 537dde1; all five bench boards with pairs the same laid, taken and gone on):** a run that writes checkpoints keeps what its pairs laid alone left (`pairs.ckpt`):
  `--go-on` takes it up, and `--pairs-from DIR` lets a run from the start take another run's pairs, for a candidate that leaves the pairs as they were (`docs/using/long-runs/`). The ways of a pair's lead are tried by the run's workers
  at once: the start of a mainboard run to its main routing's round 0 took 645 s on pere and takes 482 s; from a pairs' checkpoint what is left is the main routing's own preparation. The journal, 2026-12-27, afternoon.
- **The search's layout (the same session, 2026-12-27; the branch's 7274798, not in `main`; the whole check passed on its tree with `main` at 1d229d1 merged in):** a half-edge's transitions, their count and lengths in one record for the search (`PlanarMap.trs`): 3.6 % less time a variant under sixteen variants at once, nothing on quiet cores. A gate's four
  values as one row gave nothing more that could be told and was taken out (`tried.md`). The journal, 2026-12-27, 15:25.
- **The quick refusal of a pair's lead's way (the same session, 2026-12-27, on the branch, not in `main`):** a way is refused from its centreline where it surely comes too near another pad, before the polygons are asked
  (`PairNets.Quick`). The same sessions on the twelve boards and on the mainboard's pairs; the mainboard's pairs' stage 906 s where it took 1088 at one worker, 333 s for 374 at eight. The journal, 2026-12-27, 16:25 and 17:35.
- **In `main` since 2026-12-26, 20:43:** the performance session's five speed-only commits (merged; the whole check: 578 tests, the bench byte for byte; the first four 9.6 % less time on a one-variant mainboard).
  `Paths.java` and `Context.java` meet `../rr-t18` there. A run goes on from its checkpoints with the jar that wrote them.
- `main` is ahead of the remote (from bb885cc on: the plugin's export fix, `lastTry` the default, T68, the comparison page with fifteen boards, the speed commits), **not pushed**; `docs/` changed: after the push the site wants the
  user's rebuild.

## Parked and standing

- **Parked** (not started without the user): T8's rest, T8b, T10, T23, T59 (`todo.md`, group 5).
- **Glasgow's figures before 2026-12-11 are of the wrong via and pair sizes**; `boards-large/glasgow` has the designers'
  since that day.
- **With `planes.join` the count of open connections has the plane groups in it**: against older controls compare the
  signals and KiCad's count.
- **Checkpoints**: `--checkpoints DIR [--checkpoint-every N] [--go-on] | --go-on-from DIR`; a run stopped and gone on
  ends byte for byte as the run not stopped (`15-checkpoints.md`). Every long run gets them: the machines may go off
  at night.
