# Where the work stands

Rewritten when something changes; not a diary (the journal is). **State of 2026-12-31, 02:00.** The text before this
one (the pairs' history of 2026-12-07 to 13, the baselines of 2026-12-14 to 19, the candidates as they were judged) is in
git: `git show e598881:notes/state.md`; every figure of it is in the journal (`11-pairs.md`, `16-drawing.md`).

**The baseline is `main` with every switch at its default, as decided last** (the user, 2026-12-26; `decisions.md`). A run with a
switch on that is not the default is no baseline.

"Per variant" is the sum of open connections over the eight raced variants; "KiCad" is KiCad's count of open
connections with the zones filled, the measure that counts. Runs are under `runs/` (not in git), the runs others are read
against under `baselines/` (not in git, on both machines); `chatelet:` before a path is the second machine, under
`~/git/routing/`. What runs now, and how much memory the runs may take: `~/RUNS.md`.

## The phase

The order of work is review 3's (`review-3.md` section 5, `todo.md`), changed by the user on 2026-12-24, 25 and 26: **T68,
T60** (T97 is done, 2026-12-30), then T67, T69 and T51 to T58. **T72 is done by another session** (the user, 2026-12-26). T42 to T49 are done, T50 and T66 were tried and taken out
(`done.md`, `tried.md`). The benchmark mainboard is fixed: everything is judged by it and it must not get worse
(`decisions.md`). The findings on it are the reviewer's (`mainboard-findings-1.md`, MF1 to MF8; the second look, MF9 to
MF16, and the reviewer's own board, TF1 to TF5: `todo.md`'s head says where).

**Set 1 (2026-12-28; the user: finish and merge what is in flight before anything new is started):** the performance session's four speed-only changes, the quick refusal of a pair's lead, `we.unvia.limit=1:4` (the default), large pages in
`tools/run_board.sh`, `--checkpoint-keep-repair`; T78's rounding at an end area; T69's narrow strip of a pour; `we.x.viaKeeps` (T94), off, and `we.x.readable` (T93), out since 2026-12-30. It changes the routing, so the bench reference is recorded anew and **the
mainboard's baseline is to be run anew, seeds 0 to 4**; until that is in, the baseline below is of the code before it. **Set 2 after it, one at a time against the new baseline:** T94 whole (the search's room at a corner made the gate's), then T63 with
T18's `we.viaPoints.exact` on top of it. T18's gates, T91 and T93 later; T67, T68's three switches, T60 and `we.x.deepen` wait.
**The performance session's part of set 2:** `we.x.repNeg=adapt` (off, in `main` since 1be3140; T95: a repair negotiates until one of the variant's negotiations ends no better than it began, then only with at most two
open). **Judged over the baseline's five seeds from their kept checkpoints (2026-12-28, 20:36): every seed's result the baseline's bytes, 39 variants of 40 the same (one 12 open for 10), the tail a fifth shorter;
the user's word at 20:55: the default, as `we.repair.negotiate=adapt`**. Made and checked on the performance session's branch (600 tests, the slow stop-and-go-on tests, the twelve bench boards at the reference's bytes,
KiCad's part unchanged), **committed 2026-12-29 (bcf87ba) and merged with the router session's `main` (2708c73; the whole check passed: 611 tests, the bench at the reference's bytes, KiCad as recorded); the router session takes it into `main`** (the user, 2026-12-29). The best state kept over the repairs with an exact score: judged over the five
seeds the same night, nothing gained, out (`tried.md`). The finder's bound (`we.x.deepen=4:60`), five whole mainboards: no difference shown in the mean over the variants, 7 % less processor time, the kept
results worse on four seeds of five (KiCad 65 open summed for 43) because a run's variants spread less with it: **out** (the user, 2026-12-29; `tried.md`). How a trial is read: the user's six points of
2026-12-29 (`decisions.md`): the mean over all variants decides, KiCad guards it. Made the same night, not committed: `tools/trial.sh` and `tools/trial_read.py` (this worktree), `--checkpoint-keep-settle` (worktree `~/git/routing/rr-settle`, proven on the mainboard). A trial of the
repair rounds' settling from the kept checkpoints (`we.x.repVias`, worktree `~/git/routing/rr-repvias`): without the via-removing pass (`replan`) the mean is level and a tail 8.7 % shorter on the new baseline, and the best variant of a run, the one kept, is worse: **left off (the user, 2026-12-29; `tried.md`)**;
without any via pass (`none`) more open, out. The unchanged baseline on seeds 5 to 9 (chatelet, `rr-perf/c-fresh`, with both kinds of kept checkpoints): as wide a spread and nearly as good a
best of eight as on seeds 0 to 4. **The performance session at 2026-12-30, 11:19** (it has stopped, T72 is parked; the journal's entries of 2026-12-29 from 12:40 and of 2026-12-30 have every figure and command): `adapt`, the trial tools and `--checkpoint-keep-settle` are in `main` (e2580fd). **T94's check was half of a run** (the router session's timing: 1.78 times a run; by `perf` two reads from memory a point), **and is made cheaper by a memo by triangle** (`ViaRoom.Tri`, the second version): the same bytes on the twelve bench boards and on a whole mainboard variant, the whole check passed, a whole lone variant 2372 s of processor time for 3393 s. **A fifth version, the router session's, a word a triangle cleared by what changes it, went into `main` with T94** (-3.2 % on seed 0, the one seed measured; journal, 19:40). `we.x.repVias=replan` judged on the new baseline and left off (the user; `tried.md`); its third arm (`always`) is whole: `adapt` gives the control's bytes in five seeds of five and 18 % less processor time in the tails. **The single-run speed work is parked (the user, 2026-12-29, 18:36; `decisions.md`)** after T63's check, which is closed: the exact test of the via points is 11 % of the negotiation's cycles, its cells in flat arrays gave no gain (`tried.md`). What was measured of the parked items (the end of a run, the via points tried, the wires' nets) is in T72. **What goes on is the time of testing** (T72, in the order agreed). The seed made to turn the weighting, so that seeds repeat no variant, is **out** (the user, 2026-12-29; `tried.md`). **The six testing steps are gone through** (`todo.md`, T72): memory decides how many races run at once (7.0 GB alive in a 9 GB heap: chatelet five, pere two or three), pere and chatelet give the same bytes so a set may be split, a part of the mainboard routed alone is a loss. **In `main`: a set that stops itself** (`STOP=4 tools/trial.sh`: after every seed the log says what the rest would have to do for a "yes", and with `STOP` the set ends when it cannot; only for a "no"). **In `main`: a trial ended at the first drawing** (`UNTIL=drawn tools/trial.sh ... pairs`: a third of a run's time, read against the baseline's whole runs with no control; a screen for a "no"). **`-Dwe.stopAt=drawn` ends the pairs' own routings too**: a run under it takes its pairs with `--pairs-from` (the mainboard otherwise keeps 8 of 9 pairs). **The baseline every trial is read against since 2026-12-30 is `chatelet:~/git/routing/rr-perf/c-base/runs/base`** (`main` 1a6e702, the four mends of the repair as defaults; jar 616e677569e02898; seeds 0 to 4 from the beginning, `ck/pairs.ckpt` and `ck/at-settle` kept): 366 open over the 40 variants (78, 83, 61, 64, 80), KiCad 22 (4, 6, 3, 4, 5), no error, 9 of 9 pairs kept in each; a race 1:38 to 1:49 five at once, 10.6 GB. `rr-all/runs/all` (565, KiCad 33) is the baseline of dc79f43 and of nothing later; its times are of an older jar (the router session) and are not to be compared. **Where a variant's 5309 s go at these defaults:** to the first drawing 47 % (the pairs and first routes 12, the negotiation 26, the settling 8), the repair rounds 37 % (7.1 rounds of 277 s), the gates' room back and the refining 10 %, the rest 6 %. The kept checkpoints of seeds 0 to 9 from before T98 are refused by `main` (it changes the maps).

Under way on 2026-12-26:

- **The mainboard's baseline is `rr-set1/runs/base/mb-s0` to `-s3` on chatelet and `mb-s4` on cite** (2026-12-28, `main` c4ce879 at its defaults, jar 94ee2a1026429243, `baseline.sh`: `--workers 8 --heat 8`, `-Xmx10g`). **KiCad no error, 12, 9, 9, 6, 7 open (43),
  per variant 127, 138, 167, 120, 155 (707, a mean of 141, sd 19).** Against the one before it, seed by seed: 12 more over the forty variants (t 0.3), 2 more by KiCad: level. Four at once on chatelet 85 to 90 minutes each, 11.1 GB resident.
- **The mainboard's baseline before set 1 is `chatelet:rr-perf/c-heat8/runs/heat8/mb-s0`, `-s3`, `-s4`** (2026-12-27; the performance session's trial of heat 8): the jar of b23b4c6 with the first speed set (`rr-main-packed.jar`, sha256 b82caae2...), every switch at its default,
  `--workers 8 --heat 8`. **KiCad no error, 7, 3 and 9 open (19), per variant 127, 109 and 165 (401)**, about 2 hours for the three at once. Nothing that came into `main` after it, up to 4334dd6, changes the routing. 
  **Seeds 1 and 2** (2026-12-28, `chatelet:rr-t93/runs/base/mb-s1`, `-s2`, the jar of da2883e): KiCad no error, 14 and 8 open, per variant 160 and 134. **So over five seeds (0, 1, 2, 3, 4): 7, 14, 8, 3, 9 open (41), per variant 127, 160, 134, 109, 165 (695, a mean of
  139, sd 23), 9 of 9 pairs on all.** Seeds 0 and 3 are good ones: read a trial against the same seeds, seed by seed, and decide on five; three show only a large effect.
  12 GB a run is enough (6.8 GB held at the most).
- **The baseline before it**, `chatelet:rr-t43/runs-base/mb-s0`, `-s3`, `-s4` (the jar of fb42610, heat 4): 11, 13 and 13 open (37), per variant 160, 157 and 155 (472). It is without `ends.shared`, `lastTry`, `neckPitch` and `viaEnd`; it serves only runs of its own jar (T63's
  begun ones). Its seeds 1 and 2 were stopped at their checkpoints and are not taken on.
- **T78, `we.ends.shared`** (the default since 2026-12-26, the user): three against three at the jar of fb42610, KiCad 37 open on both sides, per variant 388 against 472, 8 % less computing (the journal, 2026-12-26, 23:20). **The three mainboards of `main` at its defaults that were owed are in**
  (the baseline above): per variant 401 against its 388, within the seeds' noise; KiCad 19 open against 37, of which the last try laid 4.
- **T89, `we.pairs.viaEnd`** (the default since 2026-12-27): a pair's trace ends at its via. It is in the baseline above.
- **T68, the pairs at the Ethernet jack**: `we.pairs.cleanup`, `leadsFree`, `leadsWide` and `fanTurn` are the default since 2026-12-30 (the user). Five mainboards (`chatelet:rr-t68j/runs/turn`) 378 open for 366, SE 0.83 a variant: level; KiCad 18 for 22; no Ethernet trace at 0.1 mm for 53.5 mm;
  processor time +8.8 %. cm5io over three seeds KiCad 6, 7, 19 for 12, 14, 14.
- **T93, `we.gateOnce`** is the default since 2026-12-30: five mainboards (`chatelet:rr-t93f/runs/t93/hard-settle`, gone on from the baseline's settle states) -0.95 a variant, SE 0.86: level; KiCad 22 for 22. `we.x.readable` is out. Both are in the baseline of 54652e4 (next line).
- **T51, `we.pairs.tune.low`** is the default since 2026-12-31: low meanders where the lengths come apart. Five mainboards (`chatelet:rr-t51/runs/five`; here `rr-t51/runs/low-five`) 296 open for 335, -1.08 a variant, SE 0.70: level; KiCad 23 for 21, no error; no time to speak of. **Not in the baseline of 54652e4**: the next one, with T101, has it.
- **The mainboard's baseline is `pere:rr-room/runs/base-54652e4/mb-s0` to `-s4`** (2026-12-31, `main` 54652e4 at its defaults, jar 84f3952640f53613, heat 8, `-Xmx9g`; from the beginning): **335 open over 40 variants (62, 81, 56, 63, 73), KiCad 21 (4, 4, 4, 5, 4), no error, nine of nine
  pairs on all.** Against the one of 1a6e702, before T68 and T93 (366; KiCad 22): -0.78 a variant, SE 0.68: level. 1:38 to 1:50 a run, 1:46 on average, four at once on pere; 10.6 GB; `ck/pairs.ckpt` and `ck/at-settle` kept.
- **T17** is done: `we.lastTry` is the default in `main` (2a2b179, the user's word of 2026-12-26; `done.md`).
- **T63** (`we.ownClearance`, `.vias`, `we.viaPoints.exact`) **is the default since 2026-12-29** (the user): 596 open for 707 over the variants of five mainboards, KiCad 38 for 43, 8 % more processor time. ulx3s no worse (T99: nine shaken runs, 60 open for 65). **T98** (`we.areaEdge`) **too**: a custom rule's area begins
  where KiCad has it begin. **T96**: `stats.race[].left` in the dump. The bench's reference is recorded anew for them.
- **T63's five mainboards (`rr-set1/runs/t63`) are what a trial is read against from here on**: 9, 7, 9, 6, 7 open by KiCad (38), per variant 110, 128, 122, 130, 106 (596). T98 is not in them; no mainboard is run for it alone (the user, 2026-12-29): where a later one does worse, T98 is one of the things to look at.
- **T97's last four are the default since 2026-12-30** (the user): `we.repair.floor`, `we.capEmpty`, `we.repair.holds`, `we.cutLine`. Five mainboards from the baseline's states before the drawing: **366 open for 565 over 40 variants (-4.66 a variant, SE 0.83), KiCad 22 for 33** (4, 6, 3, 4, 5;
  per variant 78, 83, 61, 64, 80; `chatelet:rr-t97h/runs/six`). The bench 36 for 36. **The baseline before it was `chatelet:rr-perf/c-base/runs/base/mb-s0` to `-s4`** (2026-12-30, `main` 1a6e702 at its defaults, jar 616e677569e02898, heat 8, `-Xmx9g`; from the beginning): **366 open over 40 variants (78, 83, 61, 64, 80), KiCad 22 (4, 6, 3, 4, 5), no error, nine of nine pairs on
  all**; 1:38 to 1:49 each, five at once; `ck/pairs.ckpt` and `ck/at-settle` kept. The same figures as `rr-t97h/runs/six`, gone on from the states of the code before. The baselines named below are of earlier code.
- **T97**'s three (`we.keepFits`, `we.capPiece`, `we.mendPlaces`) are the default since 2026-12-29 (the user): over fifteen mainboards 1.1 fewer open a variant (SE 0.6), KiCad 120 for 127; the bench 36 for 38. `we.repair.tightest` stays off (KiCad 51 for 33 on five mainboards, though it mends the small board). **T94** (`we.viaRoom`) is the default since 2026-12-29: level at the end (1303 open for 1305 over the variants of ten mainboards, two sets), in because the search now counts what the laying counts; its check costs next to nothing since the answers are kept by triangle and cleared by what changes them (journal, 19:40). **The baseline** of `main` with T94 and T97 is likely there already: `chatelet:rr-all/runs/all` had both on; since then came only `adapt`, which gave the same bytes on those five seeds with T97 off, and T94's check, which changes no byte. Not shown with T97 on: the first trial gone on from its states shows it by its control.
- **T18**: nothing runs. The perturbed bench is in for all four sides (the candidates' table): `viaPoints.exact` with `atRule.gates` is the best side (open 385 to 342). Next: the mainboard with both,
  several seeds, against the baseline above, when chatelet has room (2026-12-27).
- **The machines go off in the night of 2026-12-26** (the user; pere and chatelet, not the laptop). Every run on chatelet has checkpoints; the journal's entry of 19:10 has the commands that take them on.
- **No new line of work is started until T18 is closed** (said to the user, 2026-12-26; T17 and T78 are closed); after T68 comes T60 (the user, 2026-12-26). The run time (T72) is another session's; the performance session's findings
  R10 to R22 are its material (the journal, 18:12 to 21:10). T68's pair artefacts are the exception the user asked for. T67's three mainboards with `we.planes.viaGap=0.1` ended on 2026-12-26 (the candidates' table).

- **T7** is under way with the user: the definition is agreed, its faults go to T69 and T68.
- **Not committed, in worktrees:** T91's `we.x.padArrival` (`../rr-t91`), T101 (`../rr-t101`), both of the session `rr-helper`; T18 with `viaPoints.exact` (`../rr-t18`), `viaGap` (`../rr-gap`), T67's lanes (`../rr-t67`), the fix of T69's narrow strip (`../rr-t69`). The finished worktrees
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
