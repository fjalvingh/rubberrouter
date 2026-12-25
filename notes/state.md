# Where the work stands

Rewritten when something changes; not a diary (the journal is). State of 2026-12-17, 08:15. Run directories are
under `build/eval-2026-11-17/` unless they start with `build/perturb/`; they survive a reset, not `./gradlew clean`.
**Since 2026-12-22**: a run's script, properties, `kicad_check.out` and the end of its log are tracked under
`archive/eval-2026-11-17/` by the same path (a perturbed set's `summary.md` under `archive/perturb/`); the baselines' whole runs
are in `baselines/` (see the table below; `build/perturb/P-rs` is `baselines/perturb/P-rs`, the designers' boards `baselines/ref/`).
**Every other run's session, dump, log and jar was deleted that day** (the user): a run not in `baselines/` is made again from its
commit, switches and board.
"Per variant" is the sum of open connections over the eight raced variants, the fairer comparison; "KiCad" is
KiCad's count of open connections with the zones filled.

## The phase

**2026-12-25: T78 is in `main`** (`we.ends.shared`, `we.ends.toNeck`, both off; the slow cut mended); owed for `ends.shared`: cparti (running on chatelet) and the mainboard. **`we.pours.overlap`** (off, T69's "also") is in `main` and verified by the reviewer. `we.pours.join` on the mainboard: a draw, and not a default as it is (`todo.md` T69). The comparison page and lily58-pro's ring rule are in `main` (662a40a). In `main` since that evening: the main-vias fix (a pad's own plane via counts), the pair's long-way-round warning, the pins-left-alone line, the import tool's mark (T82), the trial for `pours.join`. Then T67, T69, T68. T16 and T4 are done and the default, T66 closed that day.

**Since 2026-12-22 the order of work is review 3's** (`review-3.md`, section 5; `todo.md`; the user,
`decisions.md`): T42 (the basics into git), T43 (the boards for the testing gap, each measured at today's
defaults before any fix), T44 (the safety net), T45 (the quick wins), then the larger issues from T46 on. **T44 is done (2026-12-22): `tools/check.sh` checks a change whole.** **T48 is done (2026-12-23)**: the reader keeps to the custom rules' edge, hole and via constraints, to zone holes and to locked arcs; the bench's reference recorded anew (three boards, their traces into the fill). **The bench's boards are changed (2026-12-22, T43): nine boards, six of them new** (pic-programmer, pico-vga, rp2040-minimal, juno-chorus,
lily58-pro, rp2350-pico2-bb48 beside km11g-small, ulx3s, km11g-big; `boards/README.md`, `DEVELOPMENT.md`). **The bench's reference is
`tools/bench-reference.sha256`, checked by `tools/bench.sh JAR OUTDIR`** (the run in `day22/bench/nine2`; the three boards that stayed are byte for
byte as `day22/bench/arcsdef`). Both boards with a USB pair stop after the pairs at the defaults, so the bench gives them
`-Dwe.pairs.stop=false`. **Twelve boards since 2026-12-23** (rp2040-devboard, rp2040-devboard-locked, stm32h7-hdmi-sodimm more; the km11g boards with their KiCad files), KiCad's part of the reference in `tools/bench-kicad.txt`; the perturbed runs of those five are `chatelet:rr-wide/perturb-three` and `perturb-km`. **The perturbed baseline of the nine is `day22/perturb/nine`** (not for lily58-pro since 2026-12-25: its vias are 0.4 mm now, not 0.5; 2026-12-22; 81 runs with `-Dwe.pairs.stop=false`, the jar beside it; the table
in `notes/18-review-3.md` 16:20); the perturbed sets named below are of the old boards. What follows is the state before it.

The common boards route fully first; the mainboard is the next phase and must not get worse (`decisions.md`).
**T7, a wide connection narrowed along its way**: the definition agreed with the user on 2026-12-25
(`decisions.md`), checked by `tools/narrow_check.py`; the faults on the mainboard go to T69 and T68 (done 2026-12-25: T16, `we.widen`; T4, `we.planes.mainVias`). T9 with T1 (2026-12-13 to 15) stands at its census (`todo.md`):
cleaning the first drawing does not carry to the end; the repair's part is not studied. **T8, the pairs, closed 2026-12-13**: laid first
and kept, they cost the mainboard nothing measurable (18.0 open in KiCad over five seeds, the designers' pairs
locked 19.0); on Glasgow about 8 open at U8, which stays (the last try failed, `tried.md`). **`-Dwe.pairs` is on by
default since 2026-12-16** (the user: "we really cannot do without it"; ulx3s KiCad 6 open against 2, Glasgow
stops after its pairs on Z11, `11-pairs.md`); the plan, the answers and every measurement in `11-pairs.md`. What
follows is T8's record.

Built: a pair as one wide net split into its two traces, pairs of vias, fan-in at ends whose pads are not side by
side, ports, the skew tuned by round meanders, a last check of each pair's copper as KiCad measures it
(`pairs.check`), and the trial switches of 2026-12-07 (`pairs.again`, `pairs.boneFirst`, `pairs.viaAhead`; with
`pairs.again.passes`, in the tree since 2026-12-08). Where it stands:

| Test | Without pairs | Pairs alone | Pairs and the three |
|---|---|---|---|
| The mainboard's nine pairs alone (`round/mb18.nets`, plane vias) | | 36 / 39, 8 of 9 laid, KiCad no error | all nine laid |
| The whole mainboard, seed 0 | `mb-n6-l0` 1225 / 1243, 193 a variant, KiCad 15 | `mb-n6-p0` 1220, 255, KiCad 21, 7 of 9 laid | `mb-n7-pa0b` 1223, 196, KiCad 19, 5 of 9 laid |
| Glasgow whole | `glasgow-n6-l` 1308 / 1334, KiCad 24 | `glasgow-p0` 1216, KiCad 118, 2 of 29 laid | `glasgow-n7-pa` 1287, KiCad 45, none laid; with `loose`, the plain via (`glasgow-n8-p4`) 1302 / 1338, KiCad 30, 1 of 29 laid |
| Glasgow's LVDS corner at U8 (`u8/corner.nets`, 50 nets) | 3 open | 34 open | 3 open, 3 of 16 laid (older jar) |
| Glasgow's ADC nets (`u8/adc.nets`) | 192 / 193 | | 182 / 195; with `pairs.loose` 192 / 193 |

(Those whole-board runs are of the via at 46 with `late=8`, heat 8, and one further routing, not two.) **On whole
boards the pairs lose to the other nets**: the three bring the board's count most of the way back but lay fewer
pairs, and on Glasgow none. Two causes are known: a pair is 0.65 mm wide where Glasgow's trace is 0.09 mm, so in
the LVDS corner most pairs have no way as one net; and pairs with no end (Glasgow's ADC) are left out unless
`pairs.loose` is on. **The causes, run by run** (`11-pairs.md`, 2026-12-08): on the mainboard ETH_TRD3 at J1603 (6 of 8
whole runs, every subset run; not the facing of the ends: `faceApart` changed nothing and is out), and the drawing
of two wide traces side by side at J1604 (6 cases). **Glasgow with the four** (`glasgow-n8-p4`, 2026-12-08): KiCad 30 open
against 19 without pairs, 1 pair laid: not a gain. **`pairs.neck`** (2026-12-08 night): the J1604 subset 117/118 with all 9 laid
against 115/118 and 8 (ETH_TRD3 at J1603 laid narrowed), every seed, KiCad no error; off unchanged byte for byte.
**The whole mainboard with it** (pairs alone, `mb-n8-p0`…`-p4` against `mb-n8-k0`…`-k4`, 2026-12-09): ETH_TRD3 laid in
5 of 5 (0 of 5 without), 37 pairs laid of 45 against 35, KiCad no clearance error; **but** routed 1218.4 against
1221.2, KiCad 23.8 open against 20.8: the loss moves to the PCIe pairs. Not a gain yet. In two seeds ETH_TRD2 was
refused by a false clearance error of the pair check (another pair's wide net drawn at its full width in its
neck), mended (d4a894c): seeds 1 and 3 again (`mb-n8-f1`, `-f3`) lay ETH_TRD2, +2 routed and -2 KiCad open
each. **Five seeds with the mend:** 1219.2 routed, KiCad 23.0, 39 pairs laid, against 1221.2, 20.8, 35 without the
neck: the gap is 2 connections and 2.2 open a seed. **The loss is of plain nets at U1, not of the pairs**
(2026-12-09, by cause over the ten runs: pairs' connections open 6 against 10; plain connections with an end at
U1 33 against 15, elsewhere none lost; the ways out laid before the routing the same). **Without the neck in
`NECK_U1` the loss is gone** (the night of 2026-12-09, five seeds, `mb-n9-x0`…`-x4`, a scratch jar with
`-Dwe.x.neckNot=NECK_U1`; `11-pairs.md`): routed 1221.4, KiCad 20.4 open, 38 pairs laid, ETH_TRD3 in all five,
against 1221.2, 20.8, 35 without any neck. The neck at the connectors is a gain by itself; what to make of it
(the neck only where it helps a pair reach its pads, or `NECK_U1`'s made harmless) is open. `PairTune.near` draws
another pair's wide net narrow in its neck too (T30, done; it was latent). `faceApart`
(no effect on any test, the SES the same) was taken out on 2026-12-09 (the user; `tried.md`).

**Pairs kept, the rest routed (the night of 2026-12-10/11, `11-pairs.md`):** the mainboard with the nine pairs
locked, five seeds each: the designer's pairs KiCad 16, 18, 22, 19, 20 open (mean 19.0), the router's own (laid
alone by the pairs phase) 23, 33, 35, 26, 32 (mean 29.8); the ranges do not overlap. The router's placement
costs about 11 open connections, at the MPU's pairs at J1603 (ETH_TRD0, MPU_PCIE_CLK, MPU_PCIE_RX, PCIE_MPU_TX:
6 to 8 open nets cross them on every seed, 1 to 3 with the designer's). The quick measure (`cli.PairBlock`:
lines of the other nets crossing a kept pair, 67 / 54 against 50 / 38, the same on every seed) ranks them as the
open counts do: it is to judge the variants of T8's pairs stage before full runs.

**T8's two stages in the router (`PairsFirst`, b1df3b8, 88ad75b):** stage 1 lays the pairs as the pairs-alone
routing did, byte for byte; stage 2 routes the rest round them, clean in KiCad (`mb-n11-b2`, `-b1`: 30 and 35
open against the locked runs' 35 and 33).

**Step 4, where the pairs lie (2026-12-12; `11-pairs.md`):** stage 1's line now gives the
crossing measure (`plan.OtherLines`: the other nets' lines across a laid pair, on a layer of both ends). The
trial `-Dwe.pairs.others=W` prices those lines on the gates in stage 1. The mainboard's stage 1, every seed
alike: 54 at 0, 27 at 10, **22 with `boneFirst` and `viaAhead`** (flat from 3 to 20), all nine laid, every skew
within the limit (with the meander's mend of the day); the designer's pairs 38. Glasgow's stage 1 at 10: 21 of
29 laid against 20 (bank A's Vin too), 19 against 27. **The whole mainboard at 10, two seeds: KiCad 22 and 24
open, no error, against 30 and 35 at 0** (`mb-n12-o2`/`-o1` against `mb-n11-b2`/`-b1`); the designer's pairs
22 and 18 on those seeds. **PCIE_REFCLK** (2026-12-12): without `boneFirst` its port stands on F.Cu while its balls are reached on
B.Cu, each lead changes layer by a via of its own (P's 15 mm round): coupled 36 % in the whole runs; with
`boneFirst` the port is on B.Cu, one via pair, coupled 80 %. Made on by default with pairs (with `viaAhead` -0.5), 2026-12-12, the user: "Do both". **`pairs.neckNeeded`**
(on with `pairs.alone`, 2026-12-12): a pair not laid at full width is laid again narrowed at one end, inside that
part's pin field, and the pairs in its way there too (test board: three pairs through a channel, two narrowed).
**The whole mainboard with all of it (rr-o5, price 10, five seeds, the night of 2026-12-12, `mb-n13-*`): KiCad
18.0 open on average with the neck off (21, 18, 15, 19, 17; one `starved_thermal` error on seed 3), 19.6 with
`pairs.neck=true` (19, 18, 22, 17, 22; no error)**, all nine pairs laid on every run, coupled 94 to 95 %. Against
rr-o2 on seeds 1, 2: neck off 31 / 30, neck on 24 / 22. So the new code is the gain, the neck no longer helps
(the J1603 effect, `11-pairs.md` 19:45, was on rr-o2) and stays a trial. **Why** (2026-12-13, 10:30): the neck
helped on rr-o2 because two full-width pairs (ETH_TRD0, ETH_TRD3) turned back into J1603's channel by a via pair
and took the plain nets' way out; on rr-o5 `viaAhead` keeps ETH_TRD0 out (it leaves northward on F.Cu), one pair
there costs little (open at J1603 3.8 off against 3.4 on), and the neck's old cost at U1 is left (open at U1 9.2
on against 7.4 off). At price 0 (2026-12-13, `mb-n14-z*`, five seeds): 28.8, worse on every seed; **10 is the
default since 2026-12-13** (no other price run whole).

## The baselines, at today's defaults

**Since 2026-12-22 the baselines are in `baselines/`, on both machines** (those that were only on the second fetched that day);
they are outside `build/` and ignored by git (the
directories named as below, without their checkpoints, KiCad board copies and `gc.log`; `perturb/P-rs` for `build/perturb/P-rs`). The
checkpoints and KiCad copies under `build/eval-2026-11-17` were deleted that day: a run's `kicad/` there holds its `drc.json` and
`conn.txt` only, and `tools/kicad_check.sh` makes the board again from the session.

| Board | Run | Result |
|---|---|---|
| The perturbed bench (`boards/`, 9 boards x 9 perturbations) | `build/perturb/P-rs` (2026-12-15, chatelet, the `repSettle` jar with it on, 5 jobs 2135 s; as `P-rs0`/`P-fix` with fewer vias: km11g-big 281 a run against 326) and before it `P-fix` (2026-12-14, pere, b13826b, 6 jobs 1397 s) | km11g-big 396 of 396 on all nine, blinkSP1 58 (57 to 58) of 58, the others complete but ulx3s's bench copy (205 of 590, as ever); no violation. With pairs: `N-pairs`, `N-pairs3`. Compare over all variants (`tools/pall.py`) |
| PCBWorld-Bench (109 small real boards) | `pw/d18-tidy` (2026-12-18, pere, the tidying on; board by board KiCad's result as `pw/n16-on`, 2026-12-16) | 108 clean, 2 open (0024, 0086), as `n16-off` and `n5-v46` |
| The mainboard | **`day18/mbg-s0` to `-s4`** (pere, seed 4 chatelet, the night of 2026-12-18, jar `day18/rr-o1.jar` with `giveBack.rest` on; `leaveWays` and `boneOffMiddle`, the default with it since 2026-12-19, change nothing on this board: `mbs-s*` is `mbt-s*` seed by seed; `--heat 8 --workers 8`, `-Xmx16g`, 2:27 to 2:49 two at a time): 1230 to 1231, 137.4 a variant (128, 128, 143, 151, 137), **KiCad 11.2 open** (11, 11, 12, 11, 11), no error. Owed: one seed on the jar of the commit, to see it is the same file. Before: `day18/mbt-s0` to `-s4` (pere, 2026-12-18, the tidying on; seeds 0 to 3 with the last pass by the tool, `mbt-sN/tidied.ses`, seed 4 with it in the router; `--heat 8 --workers 8`, `-Xmx16g`, 2:06 to 2:57 beside other runs): 1228 to 1231, 147.6 a variant, **KiCad 11.6 open** (11, 11, 14, 11, 11), no error (the sessions are of the night's pass: in seeds 2 and 3 one wide trace lacks the via it changes layer at, mended the next morning; `mbt-sN/tidied-d2.ses` is the mended pass on seeds 1 and 2). Before: `day17/mb4-s0` to `-s4` (chatelet, 2026-12-17, the four pair switches on; `--heat 8 --workers 8`, `-Xmx16g`, 2:27 to 2:33 two at a time): 1228 to 1230, 157.6 a variant, **KiCad 12.2 open** (11, 11, 12, 13, 14). Before: `night16/mb-on-s0`, `s1`, `s4` (pere), `night16/chatelet/mb-on-s2`, `s3` (2026-12-16, the `repSettle` jar with it on, pairs on, `--heat 8 --workers 8`, `-Xmx16g`, 1:31 alone, 2:16 to 2:25 two at a time, 18 GB) | 1226 to 1230 of 1243, 172.4 a variant on average, KiCad 14.2 open of 2358 (11, 16, 15, 13, 16). **Checkpoints to go on from:** chatelet `day16-ck/sN/keep/` (seeds 0 to 4 again, 2026-12-16, byte for byte the same SES; routing 2's per variant at repair round 1 and after the repair, about 7 GB a seed). Before: `night15/s0`…`s4` (b13826b) 216.2 a variant, KiCad 18.2, with checkpoints kept to go on from (`16-drawing.md`) |
| ulx3s from its KiCad source, pairs on (the default since 2026-12-16) | **`day18/ulc-s0` to `-s4`** (pere, 2026-12-19, jar `rr-o1.jar` with `leaveWays` and `boneOffMiddle` on; `giveBack.rest` changes nothing here): KiCad 6, 5, 5, 3, 4 open (4.6), 58, 61, 64, 37, 59 a variant, starved thermals 34, 43, 43, 48, 38, 24 to 35 min. Before: `day18/ult-s0` to `-s2` and `ulu-s3`, `-s4` (pere, the tidying on): KiCad 4, 3, 8, 5, 5 open (5.0), 56, 57, 54, 57, 59 a variant; `ult`: starved thermals 43, 45, 38, no dangling via. Before: `day17/u4-s0` to `-s2` (pere, 2026-12-17, the four pair switches on): KiCad 4, 3, 8 open, starved thermals 42, 44, 37, 8 of 13 pairs laid, 18 to 26 min three at a time. Before: `day16-pairs/ulx3s-on` (seed 0, pere, `--workers 4`) | 499 of 504, KiCad 6 open; 8 of 13 pairs laid, 5 loose, status 4 (FAILED); 21 min; seeds 1, 2 `night17/ulx3s-s1`, `-s2` (chatelet): 484 of 490 and 478 of 482, KiCad 7 and 6 (open at U8 walled in by GN17's via, at D19 by FT2V5's), 55 and 38 min |
| Glasgow, pairs on | `day16-pairs/glasgow-s1` (seed 0, `pairs.only`); stage 1 alone also seeds 1, 2 (`day16-t8b/c1`, `c2`) | 22 of 29 pairs laid; the run stops on Z11 (16 min, 8.5 GB); seed 1 stops on Z9, seed 2 lays all 23 it lays and goes on |
| Glasgow whole, pairs on, `-Dwe.pairs.stop=false` | **`chatelet:day17/glasgow-os-s0` to `-s2`** (2026-12-18, jar `rr-o1.jar` with `leaveWays` and `boneOffMiddle` on, `--workers 8 --heat 8`, 20 GB, 2:09 to 3:09 two at a time); with `giveBack.rest` as well, so exactly the defaults, `glasgow-ot-s0..s2` (`glt.sh`, 2026-12-19): the same figures, variant by variant. Before: `night17/glasgow-on` (chatelet, 2026-12-16, seed 0) | **1322 to 1327 routed, 107, 98, 98 a variant, KiCad 9, 5, 7 open (7.0)**, one hole clearance each, starved thermals 82, 100, 97. Before: 1313 of 1329, 158 a variant, **KiCad 15 open** (pairs off: 3); 22 of 29 laid, Z11 loose; coupled 59 %, skew median 0.29 mm; 1:56 (off 1:30 on pere). Seeds 1, 2 (`glasgow-on-s1`, `-s2`): KiCad 22 and 13 (mean 16.7 against 3.5 off); seed 2 lays every J6 pair and has 13 open all the same: the loss is in stage 2 (I/O banks, U8, the ADC's left-out A1 open on every seed) |
| ulx3s from its KiCad source, pairs off (`boards-large/ulx3s.*`) | `night16/ulx3s-on` (seed 0, pere), `chatelet/ulx3s-s1-on`, `-s2-on` | the router 1, 0, 1 open (GP23 at C44), KiCad 2, 2, 2 (a plane net in two islands, as with it off: 1, 2, 2), 13 to 14 min. Before: `ulx3s/n5-v46` KiCad 1 |
| Glasgow, pairs off (corrected: the designers' via 0.3 / 0.2 and pair size; `boards-large/glasgow` since 2026-12-11, was `day10/glv`) | `night16/glasgow-on` (seed 0, pere) and `chatelet/glasgow-s1-on` (seed 1), 2026-12-16, heat 8, 1:30 and 1:47 | 1322 of 1326 both, KiCad 3 and 4 open (with it off 5 and 6); with pairs (`chatelet/glasgow-p-on`) 13. Before: `glasgow-n10-v` (seed 0, 2026-12-11): 1323 of 1326, KiCad 3 open; the pairs, each net by itself, no pairs (coupled 7 %). With the designers' 29 pairs locked (`-hv`): 10 open, and 195 hole-clearance errors at the locked vias (T32, mended 2026-12-11: the subset of those nets 143 to 1). The old board (`glasgow-n5-v`): KiCad 19 open |
| CPArti (not in git) | `night16/cparti-on` (2026-12-16) | 443 of 513, 540 a variant, KiCad 61 open, 58 min (before: `cparti-n5-v`, 556 a variant, 61); pairs on (`night17/cparti-on`): the same (443 of 513, 540, KiCad 61): neither of its 2 pairs is laid (both named /USB/USB_D; see `11-pairs.md` 2026-12-16 18:05) |
| PocketBeagle | `pbt/f-d40` (`pbt/pbfull.sh`, three seeds) | 115 open per variant (before the recent defaults) |

The mainboard's and Glasgow's runs at 46 with `late=8` (`mb-n6-l0`, `-l1`, `glasgow-n6-l`) are the controls of the
pairs runs above. Not a board of its own but known: km11g-small is complete and clean, yet leaves its GND pour in 11
groups (joined with `planes.join` + `giveBack.drawn`: 247 of 247 in 70 s).

## The defaults

What is on, with its switch to go back, is in `docs/switches/` (a page a group): the margin 0.001, `padArcs`,
round pads turned, `cornerCut`, `grownBase`, `endsLeast`, `endsAlways`, `viaWideEnd`, `neckShut`, `bridge`,
`bridge.merged`, `severity`, early exact at 5 um, the corridor cap, `penLoad`, 8 repair rounds, `repLegal=try`
(not with `--fast`), `guardOnward`, `ownVias`, `arrayMarks`, `planes.count`; since 2026-12-05 (the user)
`giveBack.drawn`, `planes.join` and `atRule`; since 2026-12-06 `tieDeclared`; since 2026-12-07 `viaPitches=46`
(a via at 46 median pad pitches in every search, not 170; 0 goes back); since 2026-12-13 `holesMoved` (a via moved
keeps its hole from the others' as a new one does; the bench byte for byte; committed f465afb); since 2026-12-16
(the user) `t9.repSettle`, not with `--fast` (a repair round ends with the whole settle; `16-drawing.md`), and
`pairs` (with `pairs.alone`, `.stop` and the others "with pairs"; a pair locked on the board is not routed again);
since 2026-12-18 (the user) `tidy` with `tidy.pass` (T35, the finished board tidied: round the balls unused ways out and dog-bones, one-layer vias and
hooks; then `PeepholePass` over all of the board: ends that lead nowhere, vias off the pads of their net, traces pulled straight, corners rounded, no
plane parted; `16-drawing.md`; the bench off byte for byte as before, PCBWorld board by board as `n16-on`, ulx3s KiCad 4, 3, 8 as before with one starved
thermal more each, the mainboard KiCad 11.6 against 12.2; the bench's reference with it on `day18/bench/d2`, with `-Dwe.tidy=false` `day17/bench/def`);
since 2026-12-19 (the user, "yes") `pairs.leaveWays` and `boneOffMiddle` together (Glasgow KiCad 16.7 to 7.0 open, the mainboard the same routing seed by
seed, ulx3s 5.0 to 4.6 on five seeds, the bench and PCBWorld the same) and `giveBack.rest` (the mainboard 11.6 to 11.2, no seed worse, 738 to 687 over the
variants; the bench and ulx3s byte for byte); the suite with all three on passes; the tables in `11-pairs.md` 2026-12-19 08:00. `keptNoBone` and
`pairs.leavePads` were taken out the same day (`tried.md`). Since 2026-12-22 (the user, "Yes") `ses.arcs` (T40: the session's curves as arcs, the
routing the same; `=false` writes straight pieces; the suite 412 with it; the bench's reference with it `day22/bench/arcsdef`, byte for byte `day19/arcs`; `day18/bench/d2` is it with `=false`). Since 2026-12-22 (the user, "Yes") `planes.spokeTraces` (T38: a pad short of thermal spokes gets traces of its net into the fill, the routing the same; `=false` turns it off; the suite 412 with it; the bench byte for byte `day22/bench/arcsdef`, which stays the reference: no bench board has a pad short of spokes).

## Candidates: off, waiting to be judged

| Switch | What it does | Measured | Owed |
|---|---|---|---|
| `-Dwe.pairs.again` (`.passes=N`, 2) | with pairs: pairs left open are routed as two loose nets in a further routing; the routing with the fewest open is kept. **Needs more heap** (it keeps the best result: the mainboard at heat 8 ran out of 8 GB, took 22.6 GB under `-Xmx20g`) | above; the perturbed ulx3s (`N-pairs3` against `N-pairs`) more routed in 4 of 9, fewer in none, 2.3 times the time | Glasgow with `pairs.loose` too (running); further mainboard seeds |
| `-Dwe.pairs.boneFirst` (**on with pairs since 2026-12-12**) | with pairs: an end deep in a ball array starts at a port on a layer below, its balls get dog-bones | the corner with `again`, two seeds: 3 pairs laid against 1 to 2, never more open; the mainboard's stage 1 with `viaAhead`, three seeds: 22 crossing against 27, REFCLK coupled 80 % against 36 %; the whole mainboard with both at price 10, five seeds (`mb-n13-d*`): KiCad 18.0 open, all nine laid | the default with pairs; done |
| `-Dwe.pairs.others=W` (**10 with pairs since 2026-12-13**) | with the pairs laid first: a gate costs W pitches a line of the other nets across it on a layer of both its ends (T8 step 4) | stage 1: 54 to 22 with `boneFirst` and `viaAhead`; the whole mainboard (rr-o5), five seeds: 18.0 open at 10, 28.8 at 0 | none (the user: 10 "at this time"; no other price run whole) |
| `-Dwe.pairs.viaAhead=COS` (**-0.5 with pairs since 2026-12-12**) | with pairs: no via point behind the pad (a turn sharper than COS) | the corner: time down 36 to 44 %, the result as before; with `boneFirst` above; it is what keeps ETH_TRD0 out of J1603's channel (without it ETH_TRD0 is not laid at all) | as `boneFirst` |
| `-Dwe.pairs.loose` (knob) | with pairs: a pair that cannot be routed as one is routed as two nets | Glasgow's ADC: 192 / 193 as without pairs (182 without it) | the whole Glasgow with the four switches: not a gain (KiCad 30 open against 19, 2026-12-08 night) |
| `-Dwe.pairs.neck` | with pairs: inside a rule area whose rules give the pair a narrower width or gap (the mainboard's `NECK_*`), the wide net is routed narrow (0.301 against 0.614) in the area less a band, the sides move in at 45 degrees in the band and are drawn narrow inside the area | the J1604 subset: all 9 laid against 8, +2 routed a seed; the whole mainboard, five seeds: ETH_TRD3 laid in all, but 2 fewer routed and 2.2 more open by KiCad with the check mended (above); without the neck in `NECK_U1` (a scratch property) the board counts are those of no neck and ETH_TRD3 stays laid. On the new code (rr-o5, five seeds): KiCad 19.6 open against 18.0 off; still costs at U1, no longer gains at J1603 (`viaAhead`) | a trial; nothing owed (`neckNeeded` took its place) |
| `-Dwe.pairs.neckNeeded` (on with `pairs.alone`) | the neck only where a pair needs it: a pair not laid at full width is laid again narrowed at one end inside that part's pin field, pairs in its way there too (2026-12-12) | test board: two of three crowded pairs narrowed, all laid; the mainboard's stage 1 9 of 9, nothing to do; the J1604 subset 113/118, all pairs laid; the suite; committed (0f9d10f) | the default with `pairs.alone`; done |
| `-Dwe.pairs.turnNeeded` (on with `pairs.alone`) | a pair not laid is laid again with a lead turned round the other net's pad at a fanned-in end, until no pair left open was laid without the turn (2026-12-13) | test board: a twisted pair laid, the other not turned; Glasgow's stage 1: 22 of 29 against 21, all 16 FPGA pairs (Z6, Z10 on F.Cu with no via), 853 s against 240; the bench byte for byte | the default with `pairs.alone`, committed f465afb (the user, 2026-12-13); Glasgow whole with it `glasgow-n14-t0` (KiCad 18 open, 22 of 29 laid); done |
| `-Dwe.pairs.channel`, `.outward`, `.portLeads`, `.moveVias` (on since 2026-12-17) | the far row of a two-row connector by a via pair in the channel; a tie to the end facing out of its part; a port by its leads; the router's own plane vias off a gap a pair needs (`docs/switches/routing`) | the mainboard, five seeds, KiCad 14.2 to 12.2; ulx3s 4, 3, 8 against 6, 7, 6; CPArti 63, 60, 59 against 61, 60, 63, its USB pair laid; Glasgow (three of them) 19, 17, 12 against 15, 22, 13, all 23 pairs laid on each seed | the default, together (`channel` never without `moveVias`); done |
| `-Dwe.t9.cutCopper` | the drawing's repair also gives a disc to a trace too near a pad or other fixed copper | off: the bench byte for byte; on: seven of nine the same, km11g-big and km11g-small complete as before; 2000 random boards: 53 violations left to 37; ulx3s whole with `leaveWays` 7, 7, 2 open against 5, 4, 5 without it (within the spread); **the perturbed bench (`P-cc` against `P-rs`, eight boards): every run complete on both sides**, km11g-small 6 vias more of 213, copper -1.6 %, the rest the same | the mainboard, several seeds |
| `-Dwe.planes.offPads` | a pad's via to its plane goes to the nearest place clear of the other pads of its net (not counting a pad more than three vias across), onto one only where there is no other | the placing alone (2026-12-18): the mainboard 28 vias on a pad where 72, 8 vias more; the bench one run a board: seven the same, ulx3s 2 where 11 (3 vias more); stirred: km11g-small complete both sides, 6 vias more, ulx3s the same open; the suite passes with it on; PCBWorld the same board by board; ulx3s whole 6, 5, 6 open in KiCad against 4, 3, 8 (the last three before the thermal pad's mend). **The mainboard stops with it alone: the pairs' stage loses /mpu/ETH_TRD2**, not for a via in the way but because the stage hangs on which variant wins a race (T37; `notes/16-drawing.md`, 17:15); with `pairs.takeBack` nine of nine. PCBWorld on the mended jar (2026-12-19, `pw/d19-offpads`): the same scores and routes | **No candidate for a default (2026-12-19)**: with `pairs.takeBack` the mainboard whole, three seeds (`chatelet:day18/mbp-s0..s2`), KiCad 17, 17, 15 open against 11, 11, 12 for 16 or 17 vias left on a pad where 21 (seeds 3 and 4 stopped, the user); ulx3s whole, five seeds (`day18/ulp-s*`), 23 open against 23, 13 or 14 vias left on a pad where 14 or 15 (`notes/16-drawing.md` 16:15 and 19:50). **Decided 2026-12-19 (the user, "Ok, agreed."): it stays behind its switch, off**; `out` in the documentation. One look left open: whether the loss comes from where the vias go instead |
| `-Dwe.ses.arcs` (T40, 2026-12-19; **the default since 2026-12-22**) | the session's writer finds the curves again (runs of chords that turn alike) and writes each as arcs of at most a quarter turn (`qarc`); the routing and the drawing are the same; taken only where the chords' corners stand 1 um or less off the arc and the radius is 0.05 mm or more | the bench: the same routing on all nine, our measure of the session OK, tracks 64 to 99 % of before (km11g-big 18 964 to 12 117; Micromouse 2134 to 2104); ulx3s whole seeds 0 and 3: KiCad's report the same count for count (seed 0: 820 arcs, 19 222 tracks where 22 050); **the mainboard whole seed 0 (`chatelet:day18/mba-s0`): the same routing, KiCad no error and 11 open as without, 38 780 tracks where 63 008, 4127 arcs**; **Glasgow whole seed 0 (`chatelet:day17/glasgow-arcs-s0`): the same routing, KiCad 9 open, every error count as without, one copper-sliver warning more (2 where 1, on B.Cu; KiCad gives no place for it), 40 908 tracks where 47 412, 2119 arcs**; the suite passes with it off and with it on (407; the two tests that counted the session's wires mended 2026-12-19) | the default since 2026-12-22 (the user, "Yes", after a look inside the editor at ulx3s seed 0: "It looks fine."); the suite 412 with it; done What it leaves: `Smooth`'s wide fillets (radius over 0.7 mm at 6 degrees a step) and the teardrops, a third to a half of all tracks |
| `-Dwe.planes.spokeTraces` (T38, 2026-12-21; **the default since 2026-12-22**) | the last thing done to a result: a pad of a poured net that the fill joins by one spoke (the router's estimate, KiCad's way: `Planes.starved`) gets straight traces of its net from its middle into the fill, which KiCad counts as spokes; nothing of the routing moves | ulx3s five seeds whole (`day21/t38/run-s*`, a3e698b): the same sessions with the traces added, KiCad's starved thermals 206 to 77, every other count the same. The estimate then counted as KiCad counts (2026-12-21 15:30: spokes not joined through their pad, islands, halfway across the gap, the pad's own spoke angle read): on the same five runs, traces added afterwards, 206 to 48, every trace at a pad KiCad reported mending it; whole runs of seeds 0 and 2 with it (the pass on the board as given) 34 to 9, 43 to 8, the script's traces exactly. Three mends from Glasgow (2026-12-21 evening: a trace ends only in a piece of fill of 1 mm² or more, the vias' hole clearance, a trace 25 degrees or more from the pad's own trace: no sliver): Glasgow by script on `day17/glasgow-ow-s0..s2` 109, 99, 99 to 52, 50, 61; ulx3s five seeds whole (`day21/t38/run4-s*`) 206 to 51, every other count the same, the script's traces exactly; Glasgow whole (`gw-on`, `gw1-on`, `gw2-on`; s0 before the 25 degrees) 43, 57, 52 starved, no sliver or dangling item on a trace laid. CPArti (2026-12-22, by script on `day17/cparti-c0..c2, m1, m2`): two dangling traces and one not counted, mended (the estimate's fill keeps off vias by their hole clearance; a trace's end 0.05 inside the fill every way first): 247 to 132, every trace counted, Glasgow and ulx3s as before | **Nothing owed (2026-12-22, `16-drawing.md` 10:20)**: Glasgow whole (`gw-on`, `gw1-on`, `gw2-on`) against `glasgow-ot-s*` (pere's copies `day19/gl-ot`): the routing to the nanometre, only the pass's traces added, every other KiCad line the same, 279 starved to 152; HEAD's jar (arcs the default) with it: the suite 412 (1 skipped, the test that assumes it off), ulx3s five seeds whole (`day22/t38/ul-s*`) 206 to 51, no other line, every trace the script's. The bench off byte for byte. **The default since 2026-12-22** (the user, "Yes"); done |
| `-Dwe.widen` (T16; **the default since 2026-12-25**) | the last thing done to a result: the narrowed traces of the wide nets get their class's width, or as much as there is room for; not a branch to parts that draw little (`Draws`), a ball gets its own width; nothing moves | six finished mainboards: `narrow_check`'s rule 2 98 faults to 0, KiCad no error, open 65 to 64; the bench's routing the same (pic-programmer's session changes) | `=false` goes back |
| `-Dwe.planes.mainVias` (T4; **the default since 2026-12-25**) | after `widen`: a main path that enters a plane or changes layer gets as many vias as its width asks, two at least where all of a net's current passes; along the trace too; nothing moves | six finished mainboards: `narrow_check`'s rule 4 17 faults to 1 (no room), 20 to 26 vias more, KiCad no error, open 64 and 64; it adds nothing on the bench or on six boards of others (no class wider than its via). **Inside a run it passed over a pad's own plane via** (the figures are of sessions read back, where it did not): mended 2026-12-25 (`18-review-3.md` that day, 21:40) | `=false` goes back |
| `-Dwe.ends.shared` (T78, 2026-12-25) | nets whose end areas are nearly the same (a row of fine pins: the ring round the chip) share one area, the two shapes together | rp2040-devboard with U1 upright, turned and placed, nine perturbed runs each: KiCad 13 and 15 open at the median, as with an area a net, a run seven to fifteen times quicker; seven 6 open at the median either way (47 against 54 over nine runs); lily58-pro the same nine sessions; the bench's reference holds; the suite passes with it on | cparti (8 areas to 6) and the mainboard (29 to 17) with it on |
| `-Dwe.ends.toNeck` (T78, 2026-12-25) | a part with a courtyard, half or more of whose pads are as wide as the trace and only pinched, gets no end areas for them: the neck inside its courtyard comes instead; a pad no neck narrows enough gets its end area after all | rp2040-devboard with U1 upright, nine perturbed runs each: placed KiCad 13 open at the median where 15 (the sessions those of `--no-ends`), turned 13 and 13; none of the other 23 boards has such a part, the mainboard among them; the bench's reference holds; the suite passes with it on | nothing more to run; the user's word |
| `-Dwe.pours.join` (T69; 2026-12-24) | a zone that neighbours' pads only stick into, or that holds one pad of its net, is that net's copper: a trace may end anywhere on it | rp2350-pico2-bb48, nine perturbed runs: the router's open 19.0 to 17.2; the mainboard, seeds 0, 3, 4 with the last try: KiCad 12, 12, 8 open against 8, 12, 10, U10-6 joined in all three, EXT_IN in four pieces at C52 in two | the cause is found (a zone's edges judged as ways out from its middle) and a trial behind the switch mends it at the chip (`Pad.island`), at the price of a lane there: whole mainboards with the trial; cparti with the switch on 64, 66, 65 open, no gain |
| `-Dwe.pours.overlap` (T69, MF11; 2026-12-25) | the last thing done to a result: a trace that has less than its width in common with a zone of its net gets a straight piece of its own width into the zone; nothing moves | six finished mainboards: `narrow_check`'s rule 5 3 faults to 0 (EXT_5V at Q3's trace), KiCad no error and the same open; of eighteen other finished boards two get a piece of 0.1 mm or so | verified by the reviewer on `runs/day25/t69/mbs0` (EXT_5V 21.2 mOhm, the reference 20.8); the user's word on the default, and then the bench's reference for the one board whose session changes (rp2350-pico2-bb48) |
| `-Dwe.pairs.takeBack` (T37, 2026-12-19) | when a pair is not laid at the end of the pairs' stage, the necks laid pairs got for another pair's sake are taken back and the pairs laid once more; kept if more pairs are laid | the mainboard's two losing layings (the pairs alone): 9 of 9 where 8, the probe's files byte for byte; the bench byte for byte off and on; acts on no other board (Glasgow and ulx3s give no neck); 399 tests | nothing owed for what it does: the mainboard whole with `planes.offPads`, three seeds, the take-back kept each time, nine of nine laid; the suite passes with it on (399). Not run: the mainboard whole with it alone (no pair fails there, so the same file is expected). **Decided 2026-12-19 (the user, "Ok, agreed."): it stays a trial, off**, since nothing gives it work without `planes.offPads` |
| `-Dwe.pairs.first` | with pairs: a pair's connection placed before single nets | the whole mainboard, one run: 4 pairs laid, KiCad 33 (without: 7, 26) | more runs if it is to be judged |
| `-Dwe.replan.more=N` | N more vias where each saves `replan.worth` (30) pitches | ALU 36 vias for 10 % less copper, omnibone-bareboard -8 vias for +31 %, km11g-big worse; the mainboard not worse | a knob, off (the user, 2026-12-08): no runs planned |
| `-Dwe.wideNarrow=1` | a wide wire pays for gates that take only a base trace | PCBWorld 107 either way; bench neutral; mainboard no gain | a knob, off (the user, 2026-12-08): no runs planned |
| `we.x.hist`, `x.hold`, `x.paths`, `x.restore`, `x.catchUp`, `x.viaApart` | the review's corrections (`12-review-fixes.md`) | the bench: `x.hist` gains on blinkSP1 and km11g-big, the others byte-identical; the mainboard, two seeds: 4 fewer routed, 4 to 6 more open by KiCad. **2026-12-23 apart** (`18-review-3.md` 03:12): `paths`, `restore`, `hold`, `catchUp` together the bench byte for byte, the mainboard five seeds 11.0 open for 11.2; `hist` two seeds 14, 16 for 11; `viaApart` loses ETH_TRD1 | **the four the default since 2026-12-23** (the user; `=false` goes back), `hist` and `viaApart` stay off (T46); Glasgow not run |

With `planes.join` the count of open connections has the plane groups in it and older controls' have not: compare
signals and KiCad's count.

## Waiting for the user

- **The four pair switches of 2026-12-17 are the default** (the user, "Yes, please"; `leftLoose` out).
  **Then, the user's order (2026-12-17): "what pairs broke"** (begun 08:25, `11-pairs.md`): the pairs shut in the
  same balls of Glasgow's U8 on every run (K1, K3, P7 open in eight of eight, in none without pairs); the diagnosis
  that named C152 was wrong and is mended. Answered by `pairs.leaveWays` and `boneOffMiddle`, the default since
  2026-12-19 (the user, "yes"; Glasgow KiCad 16.7 to 7.0 open); `keptNoBone` and `pairs.leavePads` taken out
  (`tried.md`); /ADC/A1 at U7, behind /ADC/A2 down the front of its row of pins, is open still.
  Also open: J6 laid in full but untidy (56 vias, 294 mm a side against
  the designers' 32 and 236; a bundle in order would be larger work, not started). The `moveVias` picture
  (CPArti, no licence) was left out of the docs; one from the mainboard (ETH_TRD2 at J1603) is offered.

- **Checkpoints of long runs (T33, committed 2026-12-14)**: `--checkpoints DIR [--checkpoint-every N]`, `--go-on`,
  `--go-on-from DIR`; killed runs on the bench and the mainboard gone on byte for byte (`15-checkpoints.md`). On the
  mainboard about 520 MB and 4 s a checkpoint. A mainboard experiment can start from another run's checkpoint.

- **Glasgow's figures before 2026-12-11 are of the wrong sizes** (found 2026-12-10, `11-pairs.md`): the router took the net
  class's via (0.45 / 0.3) and pair (0.2 wide, gap 0.25), the designers used 0.3 / 0.2 for 1500 of 1532 vias and
  pairs 0.09 wide (0.28 mm over all, which is what passes between two balls of U8). The baseline
  `glasgow-n5-v` and every pairs result on Glasgow are to be measured again with the designers' sizes before
  anything is concluded from that board. The copy with those sizes: `day10/glv` (`glpv` with the designers'
  29 pairs locked); **since 2026-12-11 that copy is `boards-large/glasgow`** (the user: "Ok on replacing Glasgow"). **Its 29 pairs alone at those sizes** (2026-12-10, four
  mends: `11-pairs.md`): all 16 pairs of the FPGA laid as pairs (15 whole, Z6 a lead-in open), 197 of 206,
  measured clean; 12 before the mends, 3 with the class's sizes. Left: Z6's lead-in, Vin of banks A and C
  ("P and N would cross at an end").
- **Pairs, the bar** (the user, 2026-12-10): the pairs phase is judged against the pairs laid by hand and
  locked with the rest routed, not against each net routed by itself (which no board with pairs can use).
  The mainboard with the designer's nine pairs locked (`day10/mbp/`), seed 0, `mb-n10-h0`: **1209 of 1226,
  KiCad 16 open** (all in signal nets), the nine pairs as laid by hand, against 18 at the defaults with no
  pair and 20.4 with the pairs phase (`11-pairs.md`, 2026-12-10 19:05; 2:17 at heat 4). With the router's
  own nine pairs of seed 0 locked instead (`day10/own/mb0`, `mb-n10-o0`): **1202 of 1227, KiCad 23 open** (22 in
  signal nets, 1 in a plane net; 2:33 at heat 4; 21:45). One seed each: the router's pairs leave the rest
  seven connections worse than the designer's. A kept trace joins its pads since that day (it was routed a
  second time before). Owed: more seeds of both (`mb-n10-h1` at heat 4 from 21:47, the rest in the night),
  Glasgow's the same way (`day10/night10.sh`).
- **T10 is parked** (the user, 2026-12-10: "Park T10, without any more runs"; `14-own-vias.md`). What is known:
  with no plane via on the board the mainboard's signals route far better (`--fanout-last`, two seeds: the best
  of 8 variants 2 and 4 open, the median 17 and 10, against 17 / 27 and 16 / 22 with the vias first), but 157 and
  161 plane pads then find no room. The trial (`-Dwe.planes.stubs=true` with `--fanout-last`; `plan.PlaneStubs`,
  `Router.planeStubs`; 7e699b3) lays each plane pad's via when a variant has routed: on the whole mainboard
  (`mb-n9-s0`, one seed, 5:25) KiCad 6 open in signal nets against 18, but 56 in plane nets (81 pads) against
  none. It stays in the tree, off. Why parked: a third of the pads left are at the FPGA and the MPU's
  connectors, where the defaults lose their signals too; on a small part, the contested pads' vias placed first
  moved the loss to other pads (3, 3, 2 left over three passes); and a default would be a week or more away,
  for 8 to 10 connections at best and a run two to three times as long. A whole-board test of the contested
  pads' vias first was prepared and not run (`day9/first.sh`, `day9/first/s0-left.txt`).
- **The night of 2026-12-09 is read** (`day9/night9.out`): the baseline with the day's jar is `mb-n7-d0` /
  `-d1` byte for byte (`12-review-fixes.md`); the neck without `NECK_U1` over five seeds has the board counts
  of no neck and keeps ETH_TRD3 (above, `11-pairs.md`); `mb-n9-k0` is `mb-n8-k0`'s routing but for one tuned
  trace's meander.

## Owed, not urgent

- With pairs, the note "a pair routed as one would turn back at it" was in none of the five neck runs: still
  unseen. (T3's catch is narrowed to `Sites.NoRoom` since 2026-12-12: `12-review-fixes.md`; on Glasgow that stopped 4 of 8 variants on "not an edge of the site's triangle", mended 2026-12-13 as a refused plan, committed 0b2673c, its test 0123331.)
- PCIE_REFCLK's pair of vias at its port end stands 8 mm apart (P loops round on B.Cu; coupled 36 to 64 %):
  `11-pairs.md`, 2026-12-12, `day12/refclk-n10.png`.
- Whether a pair's reported lengths move (now measured with the given board's pads) is not looked at.
- The router's own drawing check and an area's edge: done 2026-12-12 (`Drc.pieces` holds a segment
  to the areas its copper is in, as KiCad and `Check`; two tests). Changes the routing on boards with rule areas:
  its time and result on whole mainboard runs owed.

- The bench's times old against new on a quiet machine (`fix1/quiet1.sh`; the run of 2026-12-08 had a mainboard
  beside it: large boards 11 to 31 % faster, every SES identical).
- The review's state check (its T3, `-Dwe.check.local`): done. Four whole mainboard runs had it on (`mb-n6-a0`,
  `mb-n7-d0`, `-d1`, `mb-n7-pa0b`), and it never fired.
