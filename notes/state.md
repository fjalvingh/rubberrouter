# Where the work stands

Rewritten when something changes; not a diary (the journal is). **State of 2026-12-26, 20:43.** The text before this
one (the pairs' history of 2026-12-07 to 13, the baselines of 2026-12-14 to 19, the candidates as they were judged) is in
git: `git show e598881:notes/state.md`; every figure of it is in the journal (`11-pairs.md`, `16-drawing.md`).

**The baseline is `main` with every switch at its default, as decided last** (the user, 2026-12-26; `decisions.md`). A run with a
switch on that is not the default is no baseline.

"Per variant" is the sum of open connections over the eight raced variants; "KiCad" is KiCad's count of open
connections with the zones filled, the measure that counts. Runs are under `runs/` (not in git), the runs others are read
against under `baselines/` (not in git, on both machines); `chatelet:` before a path is the second machine, under
`~/git/routing/`. What runs now, and how much memory the runs may take: `~/RUNS.md`.

## The phase

The order of work is review 3's (`review-3.md` section 5, `todo.md`), changed by the user on 2026-12-24 and 25: **T78,
T72, T67, T69, T68** first, then T60, T17 and T51 to T58. T42 to T49 are done, T50 and T66 were tried and taken out
(`done.md`, `tried.md`). The benchmark mainboard is fixed: everything is judged by it and it must not get worse
(`decisions.md`). The findings on it are the reviewer's (`mainboard-findings-1.md`, MF1 to MF8; the second look, MF9 to
MF16, and the reviewer's own board, TF1 to TF5: `todo.md`'s head says where).

Under way on 2026-12-26:

- **The mainboard's baseline at today's `main`** (the user, 2026-12-26): five seeds, `chatelet:rr-t43/runs-base/mb-s0` to `-s4`, the jar of fb42610 (`rr-main.jar`), heat 4, by `rr-t43/queue.sh`.
  **Seed 0 is in: KiCad no error, 11 open in 10 nets, per variant 160** (its checkpoints kept: `runs-base/mb-s0-ck`). Seeds 3 and 4 are due about 21:25; seeds 1 and 2 start then and are cut by the
  night's shutdown. Until three seeds are in, the baseline of 2026-12-23 below is the newest whole one, and it is older than T62's mends, `widen`, `planes.mainVias` and the defaults of 2026-12-26.
  It is without `lastTry` (the default since, 2a2b179): both sides of T78's comparison alike.
- **T78**: the mainboard with `we.ends.shared` (chatelet, `rr-t78/mb.sh`, the same jar), read against that baseline seed by seed. **Seed 0 is in: KiCad no error, 13 open in 12 nets, per variant 129.**
  Seeds 3 and 4 run side by side (due about 22:20 and 23:30). Then the user's word on the default.
- **T68, the pairs at the Ethernet jack** (in `main` since 2026-12-26, 20:29; worktree `../rr-necks`; judged by the pairs' stage alone on the mainboard, `runs/day26/necks`): the width rule (`pairs.neckPitch`, on), `pairs.cleanup`
  with its limit of 10 mm (the user, 2026-12-26), `pairs.leadsFree`, `pairs.leadsWide` (all off). With all four: nine of nine pairs, KiCad no error, 24.8 mm of trace at 0.1 mm where 34.4 without `leadsWide`
  (`wide3`; its two faults are mended, the journal, 19:25 to 20:20). What is left thin at the jack is ETH_TRD0's leads (5.8 and 7.3 mm), though most of their way has room; PCIE_MPU_TX has 4.6 mm more than before. The whole check
  passes on the worktree as it is (574 tests, the bench as the reference). Owed: a whole mainboard with the switches on, seeds against the baseline, then the defaults.
- **T17** is done: `we.lastTry` is the default in `main` (2a2b179, the user's word of 2026-12-26; `done.md`).
- **T18**: nothing runs. The perturbed bench is in for all four sides (the candidates' table): `viaPoints.exact` with `atRule.gates` is the best side (open 385 to 342). Next: the mainboard with both,
  several seeds, against the baseline above, when chatelet has room (2026-12-27).
- **The machines go off in the night of 2026-12-26** (the user; pere and chatelet, not the laptop). Every run on chatelet has checkpoints; the journal's entry of 19:10 has the commands that take them on.
- **No new line of work is started until T78 and T18 are closed** (said to the user, 2026-12-26; T17 is closed); after them the run time (T72), for which the performance session's findings R10 to R16 are the
  material (the journal, 18:12 to 19:05). T68's pair artefacts are the exception the user asked for. T67's three mainboards with `we.planes.viaGap=0.1` ended on 2026-12-26 (the candidates' table).

- **T67:** how two traces through a lane that fits them exactly are to be allowed (with `--margin 0` the pair is laid).
- **T7** is under way with the user: the definition is agreed, its faults go to T69 and T68.
- **Not committed, in worktrees:** T18 with `viaPoints.exact` (`../rr-t18`), `viaGap` (`../rr-gap`), T67's lanes (`../rr-t67`), the fix of T69's narrow strip (`../rr-t69`). The finished worktrees
  `rr-t16`, `rr-t4`, `rr-t77`, `rr-t78`, `rr-t69b`, `rr-lasttry` are gone; the run folders of the first five are `runs/from-rr-tNN`.
- **The speed of a run (T72, the performance session; 2026-12-26, 23:55):** two more speed-only commits on the branch `worktree-abstract-mapping-shell`, **not in `main`**: 320cd8c (what a search reached kept for the triangles reached) and
  0b361dc (the search's node tables filled in the order the search comes to the gates); `main` is merged into the branch (395b650). One lone variant of the benchmark mainboard, the same session: 1:11:53 to 53:28, the repair's first round
  404 s to 261 s; km11g-big one variant 266 s to 239 s and 232 s to 205 s. The whole check passed with both before the merge of `main` (564 tests, the bench byte for byte). **Running:** old against new on the laptop, one run at a
  time (`cite:~/rr-speed`, results about 8:00 on 2026-12-27). Owed before they go into `main`: the whole check on the merged branch. The journal, "the speed of a run"; the findings R23 to R34.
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
