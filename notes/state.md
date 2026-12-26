# Where the work stands

Rewritten when something changes; not a diary (the journal is). **State of 2026-12-26, 13:25.** The text before this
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

- **The mainboard's baseline at today's `main`** (the user, 2026-12-26): five seeds, `chatelet:rr-t43/runs-base/mb-s0` to `-s4`, the jar of fb42610, heat 4; seed 0 since 14:09, the others by the queue from
  about 17:00. Until it is in, the baseline of 2026-12-23 below is the newest, and it is older than T62's mends, `widen`, `planes.mainVias` and the defaults of 2026-12-26.
- **T78**: the mainboard with `we.ends.shared`, seeds 0, 3, 4 one after the other (chatelet, `rr-t78/mb.sh`, `main` at fb42610), read against that baseline.
- **T17** is done: `we.lastTry` is the default in `main` (2a2b179, the user's word of 2026-12-26; `done.md`). The mainboards running on chatelet (the baseline and `ends.shared`, `rr-main.jar` = fb42610) are without it, both sides alike.
- **T18**: nothing runs. The perturbed bench is in for all four sides (below); the mainboard with both switches is the next run, when chatelet has room.
- **No new line of work is started until T78, T17 and T18 are closed** (said to the user, 2026-12-26, when asked how near the items in flight are to their end); after them the run time (T72). T67's three
  mainboards with `we.planes.viaGap=0.1` ended on 2026-12-26 (the candidates' table).
- **T18**: why `we.atRule.gates` loses on ulx3s. The larger part is found: the search offers via points where no via may
  stand. `we.viaPoints.exact` is built for it (`../rr-t18`, not committed); it does that, and since 14:08 at no cost in time (ulx3s with the gates on: 7 open for 9, 364 s for 608). Its bench and perturbed sets are owed.

## The baselines, at today's defaults

| Board | Run | Result |
|---|---|---|
| The bench, twelve boards (`boards/`), one run each | `tools/bench-reference.sha256` (the sessions' checksums; recorded last on 2026-12-25, 143c5ff) and `tools/bench-kicad.txt` (KiCad's part); `tools/check.sh` checks both | byte for byte, or the change is one of the routing |
| The bench perturbed, nine runs a board | pic-programmer, pico-vga, rp2040-minimal, juno-chorus: `baselines/day22/perturb/nine`. km11g-small, km11g-big: `baselines/day23/perturb/perturb-km`. rp2040-devboard, rp2040-devboard-locked, stm32h7-hdmi-sodimm: `baselines/day23/perturb/perturb-three`. rp2350-pico2-bb48: `baselines/day24/perturb/rp2350`, and with ulx3s `runs/day25/t18/perturb-off` (2026-12-25, the newest). ulx3s before that: `baselines/day23/perturb/perturb-ulx` (491 connections then, 497 now). lily58-pro: none since its ring rule was corrected on 2026-12-25 | rp2350-pico2-bb48 171 open over the nine runs, ulx3s 71 (`perturb-off`); the others in the journal where each set was made. Every run with `-Dwe.pairs.stop=false`; read with `Perturb --compare` and `tools/psum.py` |
| **The mainboard, five seeds: the baseline** | `runs/night22/four-s0` to `-s2` (pere), `chatelet:rr-t43/night/four-s3`, `-s4` (2026-12-23, every switch at its default, heat 8) | 1231 of 1243, 137.2 a variant (133, 124, 137, 152, 140), **KiCad 11.0 open** (11 on each seed), no error. They are the runs that made the four `x.*` corrections the default; T62's mends, `widen` and `planes.mainVias` are newer and no five seeds have been run since (three seeds with T62 in, before their last try: 11, 12, 12 by the router's count). Before: `baselines/day18/mbg-s0` to `-s4`, 11.2 |
| Not a baseline: the mainboard with `we.lastTry` on, seeds 0, 3, 4 | `chatelet:rr-t43/runs-lasttry/mb-s0`, `-s3`, `-s4` (2026-12-24, heat 4, 12 GB) | KiCad 8, 12, 10 open. The comparison only for runs that have the last try on too. T66's and T69's mainboards, run without it, were read against these: their conclusions were drawn with the last try done to them afterwards, and stand |
| The wide set, never tuned on (seven, buildbotics-controller, kintex-pcie, cm5io) | `baselines/wide` (2026-12-22, 23), `chatelet:rr-wide`; `tools/wide.sh` | cm5io 35.3 open over six seeds; the rest in `18-review-3.md` 2026-12-22, 17:28 on, and `boards.md` |
| ulx3s whole, from its KiCad source | `baselines/day18/ulc-s0` to `-s4` (2026-12-19) | KiCad 6, 5, 5, 3, 4 open (4.6). Not run whole since; the bench's ulx3s is the same board with one variant |
| Glasgow whole, `-Dwe.pairs.stop=false` | `chatelet:day17/glasgow-os-s0` to `-s2` (2026-12-18) | KiCad 9, 5, 7 open (7.0). T62's mends (2026-12-23) are newer: its runs with them in `18-review-3.md` that day |
| CPArti (not in git) | `chatelet:rr-t78/cparti/off-s0`, `off-s1` (2026-12-25, heat 4, 8 GB) | KiCad 62 and 63 open. Before: `baselines/day17/cparti-c0` to `-c2`, 60 to 63 |
| PCBWorld-Bench (109 small boards) | `baselines/pw/d18-tidy` (2026-12-18) | 108 clean, 2 open (0024, 0086). Not run since |

One mainboard run moves by a few connections between seeds: a change of the routing is judged over the seeds, variant by
variant, and on the perturbed bench, never on one run (`DEVELOPMENT.md`).

## The defaults

Every switch that is on, with its way back, is in `docs/switches/` (a page a group; `docs/switches/new/` by the day it
came). What became the default, newest first:

| Since | Switch | What |
|---|---|---|
| 2026-12-26 | `lastTry` (T17) | when the board is finished and tidied, each connection still open is tried once more round the copper as it is drawn; nothing that was there moves (five mainboards: 12 of 60 open connections laid; the bench does not change) |
| 2026-12-26 | `ends.toNeck` (T78), `pours.overlap` (T69); the notes file | a part most of whose pads are only pinched gets no end areas, its neck does it (only the two upright rp2040-devboards have such a part); a trace that only touches a zone of its net gets a piece of its width into it (the bench's reference changed for rp2350-pico2-bb48 alone). Not a switch: `rr` writes `NAME.notes.json` beside the session unless `--no-notes` |
| 2026-12-25 | `widen` (T16), `planes.mainVias` (T4) | when the board is finished: the wide nets' narrowed ends get their width back where there is room; a main path that enters a plane gets as many vias as its width asks |
| 2026-12-23 | `x.paths`, `x.restore`, `x.hold`, `x.catchUp` (T46) | corrections of stale state; the bench the same, the mainboard a draw over five seeds |
| 2026-12-22 | `ses.arcs` (T40), `planes.spokeTraces` (T38) | the session's curves as arcs; a pad short of thermal spokes gets traces into its fill |
| 2026-12-19 | `pairs.leaveWays`, `boneOffMiddle`, `giveBack.rest` | what the pairs laid first shut in |
| 2026-12-18 | `tidy`, `tidy.pass` (T35) | the finished board tidied |
| 2026-12-17 | `pairs.channel`, `.outward`, `.portLeads`, `.moveVias` | together; `channel` never without `moveVias` |
| 2026-12-16 | `pairs` (with `pairs.alone`, `.stop`, `.boneFirst`, `.viaAhead`, `.others=10`, `.neckNeeded`, `.turnNeeded`), `t9.repSettle` | differential pairs laid first and kept; a repair round ends with the whole settle (not with `--fast`) |
| 2026-12-13 and before | `holesMoved`, `viaPitches=46`, `tieDeclared`, `giveBack.drawn`, `planes.join`, `atRule` and the older ones | `docs/switches/` |

## Candidates and trials: off

| Switch | Item | Where | Measured | Owed |
|---|---|---|---|---|
| `we.ends.shared` | T78 | `main` | a draw in connections on the boards with an upright fine-pitch chip, a run seven to fifteen times quicker there; CPArti three seeds a draw (65, 64, 61 open with it; 62, 63, 66 without) | the mainboard with it on (seed 0 running on chatelet, then 3 and 4); then the user's word |
| `we.pours.join` | T69 | `main` | rp2350-pico2-bb48 better over nine perturbed runs; the mainboard a draw, EXT_IN in pieces in two of three; CPArti no gain | with the trial that judges a zone's edge where the trace comes in, two whole mainboards (2026-12-26): EXT_IN whole, EN_EXT open at the lane beside C52-1, 12 and 11 open where the baseline has 11 and 11. Not a default as it is; the lane is what is owed |
| `we.ownClearance`, `.vias` | T63 | `main` | cm5io over six seeds a clear gain (35.3 to 10.3 open with `.vias`); the mainboard three seeds a loss (15, 15, 14 for 11) | why the mainboard loses; not a default as it is |
| `we.planes.viaGap=MM` | T67 | `../rr-gap`, not committed | at 0.1 mm no gain on the perturbed bench (ulx3s worse); the mainboard, seeds 0, 3, 4: KiCad 12, 7, 6 open for 11 each, **but /mpu/ETH_TRD1 3 to 7 mm outside its skew limit in all three** | the cause is found: the gap moves J1603-2's plane via into the pair's lane and the pair is given up. Owed: the gap only where no pair's lane is beside the pad, or with T67's column kept free |
| `we.pairs.shorten` | T68 | `../rr-t68`, not committed | the mainboard's pairs alone: two of the three longest back to the reference's length (326 to 69 mm, 182 to 78) | perturbed runs of the pairs' stage |
| `we.atRule.gates` | T18 | `../rr-t18`, not committed | the perturbed bench (2026-12-26, open over the twelve boards): alone 385 to 402 (ulx3s 71 to 97); **with `viaPoints.exact` 385 to 342**, ulx3s 69, rp2040-devboard 68 to 52, rp2350-pico2-bb48 171 to 141, rp2040-devboard-locked 54 to 62; no violation | only together with `viaPoints.exact`: the mainboard with both, several seeds; why rp2040-devboard-locked loses one connection a run |
| `we.viaPoints.exact` | T18 | `../rr-t18`, not committed | the perturbed bench (2026-12-26): alone open 385 to 360 over the twelve boards, with `atRule.gates` 342 (the row above); ulx3s takes about half as long again; with the switch off the bench is the reference | the mainboard with both; why ulx3s takes twice the rounds; rp2040-devboard-locked; its documentation |
| `we.t9.cutCopper` | T9 | `main` | the perturbed bench: every run complete on both sides | the mainboard, several seeds |
| `we.x.hist`, `we.x.viaApart` | T46 | `main` | `hist` two mainboard seeds 14, 16 for 11; `viaApart` loses a pair | stay off (the user, 2026-12-23) |
| `we.pairs.takeBack` | T37 | `main` | lays the mainboard's ninth pair where one fails | a trial, off (the user, 2026-12-19): nothing gives it work |
| `we.planes.offPads` | T37 | `main` | the mainboard 17, 17, 15 open for 11, 11, 12 | out (the user, 2026-12-19) |
| `we.pairs.again`, `.neck`, `.loose`, `.first`; `we.replan.more`; `we.wideNarrow`; `we.planes.stubs` | T8, T26, T21, T10 | `main` | `docs/switches/` | trials and knobs, nothing owed; T10 is parked |

## Waiting for the user

- **Defaults to decide:** `ends.shared` when its three mainboards and the baseline's three are in (the evening of 2026-12-26).
- **T84**, the zones in the documentation's pictures: their look ("I'll need to think about it"); no page is redrawn until then.
- **T82:** whether a decoupling capacitor's branch may be long (C1510 on 10 mm of thin track).
- **T67:** how two traces through a lane that fits them exactly are to be allowed (with `--margin 0` the pair is laid).
- **T7** is under way with the user: the definition is agreed, its faults go to T69 and T68.
- **Not committed, in worktrees:** T68's `pairs.neckPitch` and `pairs.cleanup` (`../rr-necks`, with `pairs.shorten` in it), T18 with `viaPoints.exact` (`../rr-t18`), `viaGap` (`../rr-gap`), T67's lanes
  (`../rr-t67`), `pairs.shorten` (`../rr-t68`), the fix of T69's narrow strip (`../rr-t69`). The finished worktrees `rr-t16`,
  `rr-t4`, `rr-t77`, `rr-t78`, `rr-t69b` are gone since 2026-12-26; their run folders are `runs/from-rr-tNN`.
- `main` is pushed (2026-12-26, 13:35: the defaults, the notes file, T85); `docs/` changed with each of them and with the placement mode's pages: the site wants the user's rebuild.

## Parked and standing

- **Parked** (not started without the user): T8's rest, T8b, T10, T23, T59 (`todo.md`, group 5).
- **Glasgow's figures before 2026-12-11 are of the wrong via and pair sizes**; `boards-large/glasgow` has the designers'
  since that day.
- **With `planes.join` the count of open connections has the plane groups in it**: against older controls compare the
  signals and KiCad's count.
- **Checkpoints**: `--checkpoints DIR [--checkpoint-every N] [--go-on] | --go-on-from DIR`; a run stopped and gone on
  ends byte for byte as the run not stopped (`15-checkpoints.md`). Every long run gets them: the machines may go off
  at night.
