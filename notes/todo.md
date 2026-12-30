# To do

What is still to be done, **in the order it will be done**: the first item is next. Agreed with the user on
2026-12-22 (review 3's order); to change the order, move the item.

- **Finished items** are in [`done.md`](done.md), with the long working notes of the open ones ("Earlier notes").
- **An item keeps its number** for good, wherever it stands. A new one takes the next free number: **T100**.
- **An item is short**: *What* it is, *Now* (where it stands), *Next* (the next step), *See* (the evidence).
  Measurements go in the journal, not here. When it is done, move it to `done.md`.
- **Next: T97** (made the default), **T99** (ulx3s), at the head of group 1; T63, T96 and T98 are done (2026-12-29).
- Codes such as C7, E2, L1 are findings of review 3 (`review-3.md`); MF1 to MF8 are those on the mainboard (`mainboard-findings-1.md`), MF9 to MF16 those of the second look (`runs/day25/findings-2/mainboard-findings-2.md`, not in git; `via_in_pad.py` and `planeres.py` are beside it); TF1 to TF6 those on the reviewer's own board (`~/rr-omnibone/day25/review/today-findings-1.md`).

| Group | Items, in order |
|---|---|
| [1. In order](#1-in-order) | **T97, T99** (the user, 2026-12-29), then **T78** (its last point: `endZone`), **T68** (going), **T60** (the user, 2026-12-26), T67, T69, then T51, T52, T53, T54, T55, T56, T57, T58; **T72 is done by another session** (the user, 2026-12-26) |
| [2. After those, or in between](#2-after-those-or-in-between) | T7 (under way with the user), T9, T26, T45 |
| [3. No place set yet](#3-no-place-set-yet) | T94 (open point: why it does not help), T80, T81, T82 (from the reviewer's second findings, 2026-12-25), T84, T83, T2, T5, T6, T11, T18, T20, T21, T24, T25, T74, T75, T76, T79, T35, T61, T62, T86 (the comparison's finding, 2026-12-26), T87, T88 (the comparison's, 2026-12-26), T89 (the pictures left), T90 (the search loop in Rust, measured: the user, 2026-12-27), T91 (the finder's order dependence: the performance session's finding, 2026-12-27), T92 (a pair's vias between the rows, 2026-12-27), T93 (a find that ends with none though it had a route, 2026-12-27) |
| [4. Lower](#4-lower) | T39, T41, T36, T19, T64, then T3, T12, T15, T34 |
| [5. Parked](#5-parked) | T8, T8b, T10, T23, T59 |

## 1. In order

### T97. The connections the mainboard leaves open run after run
- **What:** 25 connections are about half of all that stays open, several with the same figure at the same place every time: a mistake made again, not chance. Mended in the router, not for the board
- **Now:** three faults of the drawing found by the first two (`EN_EXT`, `SD_QOD`) and mended: `we.x.keepFits`, `we.x.capPiece`, `we.x.mendPlaces`, committed off on `t97-keep` (fb2b67e). No gain shown in the count (684 open for 730, on top of T63 598 for 596). **To be the default** (the user, 2026-12-29)
- **Next:** the two boards of `PairRoutingTest` made tighter, a test of each switch, proper names, the default. Then `JTAG_TDI`, `FPGA-TS4-L`, `/level/Q-S4-4`; `EN_EXT` with T63 on goes another way and breaks another rule
- **See:** the journal, 2026-12-28, 22:20 to 2026-12-29, 07:15; docs `switches/drawing`, "keepFits" and "mendPlaces"

### T99. ulx3s with T63: worse, or chance?
- **What:** KiCad counts 9 open for 7 with T63 on (one run). The user, 2026-12-29: finding out why "is important to at least investigate"
- **Now:** it is `we.viaPoints.exact` alone (the two of `ownClearance` give the same session as before). Without T63 nine shaken runs give 5 to 10 open, 7.2 on average, so one 9 says little; the same nine with T63 run on chatelet (`rr-ulx`)
- **Next:** those nine by KiCad; if worse, the cause. Apart from it: ball U1-H13 is shut in by four of the router's own plane vias, with T63 and without
- **See:** the journal, 2026-12-29, 09:40

### T78. End areas at an upright fine-pitch chip make the router crawl

- **What:** a chip with fine pins standing upright gives every net an end area of its own, all nearly the same ring round the chip: rp2040-devboard with U1 turned upright
  did not finish. A turned pad is measured by its upright box, so the bench's board, whose U1 stands at 45 degrees, has no end areas and does not show it.
- **Now:** in `main` since 2026-12-25, two switches: `we.ends.toNeck` (a part most of whose pads are only pinched gets no end areas, the neck inside its courtyard does it;
  **the default since 2026-12-26**) and `we.ends.shared` (nets whose areas are nearly the same share one; off). The cutting of traces by an area's outline, which took the time, is mended for every board. A pad measured by
  its own width was tried and taken out (`tried.md`).
- **Next:** `ends.shared`: the mainboard with it on against the baseline at the same jar (chatelet, `rr-t78/mb.sh` and `rr-t43/runs-base`): three seeds are in (KiCad 37 open on both sides, per variant 388 for 472, 8 % less computing); cparti over three seeds is a draw. **The default since 2026-12-26** (the user).
  And `endZone`'s "beside the pad", which falls by rounding where a row's gap is the trace's width exactly. Mended with its test (set 1, 2026-12-28); it changes one area on the mainboard (the user, 2026-12-28: a fix for a true defect must go in, its consequences are considered when they occur).
- **See:** `18-review-3.md` 2026-12-25, 16:45 to 20:57; `20-days-from-2026-12-26.md` (cparti's three seeds); `docs/switches/widths`.

Each is judged by runs on the old boards and the new.

### T68. The laying of the pairs: chance and detours

- **What:** small changes of the board decide which pairs are laid (9, 8 and 7 of 9 on three versions; MF1), and with the pairs on one layer some go
  far round (MPU_PCIE_RX five times the reference's length). Nothing mends a pair later: it is locked copper for the rest of the run, and the tidying leaves pairs alone.
- **Now:** a warning for a pair three times as long as its pads are apart (`Cli.pairLong`, in `main`). `we.pairs.shorten` (off, in `main`): a long pair is laid again
  with the pairs in its way; on the mainboard's pairs alone the longest come back to about the reference's length. One laying is one draw: it is judged on perturbed runs.
  **2026-12-26, the artefacts at the jack** (in `main`; the user: thinning "should not be needed at all, or only at the very end"): four switches, judged by the pairs' stage
  alone on the mainboard. `pairs.neckPitch` (on): both traces of a pair change width over the same stretch. `pairs.cleanup` (off): a neck comes off where the pair can be laid without it at most
  10 mm longer (the user's limit). `pairs.leadsFree` (off): the leads do not pay for crossed lines, which ends ETH_TRD0's loop round a pad. `pairs.leadsWide` (off): the leads are narrow only where
  the pair has a neck, and the necks are given once more after the later stages. With all four: nine of nine pairs, KiCad no error, no Ethernet pair thin but ETH_TRD0 at J1601; the whole check passed.
- **Next:** the whole mainboard with all four lost (seed 0: 15 open for 11, per variant 199 for 160). `main` at its defaults, three seeds, is in and shows no loss (`state.md`); now, as the loss must be explained before anything is taken out (`decisions.md`), which of `cleanup`, `leadsFree` and `leadsWide` costs, and what their copper takes at J1603. Why ETH_TRD0 cannot be laid without its neck at J1601 (`laidTogether` does not say), and
  a lead narrow only where it has to be. Not looked into: why a pair laid with no neck is not laid with a larger one; PCIE_FPGA_TX's 1 to 2 mm at 0.1 mm at U1; the thin, wide, thin
  sequence where a pair runs along an area's edge. Further: a perturbed set of the pairs' stage alone; why the detours arise. T64's "one laying" holds for the seeds only.
- **2026-12-28: the ninth pair hangs on one last resort.** /mpu/ETH_TRD2 is laid on the mainboard only by "plane vias moved off their way", after its neck and its turn have failed; with the trial `we.x.viaKeeps` that failed too
  on seeds 0 and 4, and the pair was routed as two loose nets, out of its skew (KiCad's error). So any change of the search can cost the pair: **before a mainboard's figures are read, look whether its log says "kept: 9 of 9"** (the
  performance session). Why the pair cannot be laid sooner is to be found out here.
- **Also (the user, 2026-12-25):** a pair keeps its full width and spacing up to its pads, narrower only where there is no room, both traces over the same stretch; the side it
  comes in from chosen so that its leads are short and make no loop. And a cleanup of the laid pairs before the rest is routed: each pair laid once more by itself, the others
  standing, without its necks and from any side, kept if it is better; the lengths tuned after that. Test place: ETH_TRD1 and TRD0 at J1601 (`runs/day25/t7/jack.png`).
  What a pair's way closes for others: one laid through the inside of a socket, one that fences the module's area (TF1).
- **See:** `20-days-from-2026-12-26.md`, 15:00 to 19:15; `runs/day26/necks` (`ses_look.py`, `ses_widths.py`, the pictures `jack-*.png`, `trd0-thin.png`); `docs/switches/routing/` in the worktree;
  `mainboard-findings-1.md` MF1, D1, R5; `18-review-3.md` 2026-12-24, 19:52 to 21:09, and 2026-12-25 (T7's findings 26 and 27; `pairLong`). The narrow pairs are MF12 of the second findings.

### T60. Pairs that shut in the pins of a plain part

- **What:** the pairs, laid first and locked, take room the other connections need. `pairs.leaveWays` looks at the balls of grids only.
- **Now:** begun (2026-12-26; next after T68, the user). cm5io at `main`: 43 open. 19 of them at two lanes at the module's connector that pairs' copper narrows, 16 shut in (J7 nine, J11 six), 8 others. A place kept free for
  each shut-in pin was tried and lost (`pairs.leavePads`, `tried.md`). With both of T63's switches: going (`runs/day26/t60/own`; 7 open on 2026-12-23).
- **Next:** after the pairs a short routing of the rest (five rounds and the settle, 2 to 3 minutes: T64's score); by `Diagnosis` which pairs bound the lanes and rooms of what is open; those laid again
  elsewhere; kept if fewer are open. First on stored layings, whether the short routing names the same pairs as the whole run.
- **Odds:** not known. At most about 16 open to win on cm5io (35.3 against 18.8), little expected on the
  mainboard. Judge it on other boards too: cm5io is of the set never tuned on.
- **Also (the comparison session, 2026-12-26, one run each):** cm5io has 43 open with the pairs and 3 without them (`we.pairs=false`). Two pairs laid first take the lane inside the module's connector that six others need, a
  second place beside J7.
- **See:** `18-review-3.md` 2026-12-23 01:00, 01:47 and "T60 counted"; `~/git/routing/rr-1/runs/freerouting/cm5io-report/report.md` (not in git).

### T67. A way out for a pair that cannot change layer

- **What:** with its pairs kept on F.Cu by a rule, the mainboard lays eight of nine: PCIE_REFCLK, six rows inside U1, is walled in by the
  dog-bones of the plane balls beside it. The reference keeps one column between the balls free of vias.
- **Now:** two things built, neither committed. A column kept free for such a pair before the dog-bones are placed (`../rr-t67`). And `we.planes.viaGap=MM` (`../rr-gap`, branch
  `t67-gap`): a plane pad's via at least that far from its pad; at 0.1 mm it gains nothing on the bench as a general distance. On three benchmark mainboards two of three have clearly
  fewer open, but /mpu/ETH_TRD1 ends far outside its skew limit in all three: not a default as it is.
- **Next:** with `viaGap=0.1` J1603-2's plane via moves into the lane ETH_TRD1 needs and the pair is given up (found 2026-12-26): the gap together with the column kept free, or only where no pair's lane is beside the pad (kin of T79). Two traces through a lane that fits them exactly (the
  pair's leads at U1) is decided (the user, 2026-12-25: the gap counted by the rule itself, not a smaller margin) and is T18's `we.atRule.gates`: with it the width no longer shuts PCIE_REFCLK in, but its N lead finds its way crossed by
  the pair's own P and PCIE_FPGA_TX. So this waits for T18's mainboards; then which lead takes which lane.
- **See:** `18-review-3.md` 2026-12-24, "a rule that keeps nets off a layer", 19:49 to 20:45 (`viaGap`), and 2026-12-25 13:07; `20-days-from-2026-12-26.md` (the three mainboards). The same on the reviewer's own board (`today-findings-1.md` TF2, D18).

### T69. A pour on a trace layer as a target

- **What:** neighbouring pins that stick 0.06 mm over the border of U10's two pours made the router leave both out; so U10-6 of EXT_5V stayed open, and
  U10-5 was called unreachable though its pour joins it (MF5). T5 names the same place.
- **Now:** `we.pours.join` (off, in `main`): such pads are cut out of the pour with their clearance, what is left is copper to end on. On the mainboard a draw and not a default as
  it is: U10-6 is joined, but EXT_IN falls apart at C52 in two of three runs. The cause is found (a zone's edges are judged as ways out by a stub from its middle) and a trial behind
  the switch judges the edge where the trace comes in (`Pad.island`); it costs a lane at the chip. `we.pours.overlap` (MF11, **the default since 2026-12-26**): a trace that only touches a zone of
  its net gets a piece of its own width into it; verified by the reviewer.
- **Next:** the two whole mainboards with `pours.join` and the trial are in (2026-12-26, `runs/day25/isle`; seed 4 stopped, the user): EXT_IN whole, EN_EXT left open at the lane beside
  C52-1, the board level with the baseline. So the lane is next: what the island takes from the three signals there. A trace that
  ends on a zone stops at its edge instead of running on to the zone's middle.
  A pour drawn with a strip narrower than its least width counts as two pieces: mended with its test (set 1, 2026-12-28; R7).
- **See:** `mainboard-findings-1.md` D5; `18-review-3.md` 2026-12-24, 15:20, and 2026-12-25, 19:05 to 22:50.

### T51. Meanders low and many

- **What:** `PairTune.lengthen` tries the fewest bumps first, each up to 1.0 mm high (E1). The usual guidance: about
  twice the pair's gap high, at least three trace widths long, near the end where the mismatch arises.
- **Matters for** PCIe and faster, not for Ethernet or USB 2.

### T52. The pair code's distances in pad pitches or pair widths

- **What:** `NEAR` 1.5, `FAR_PORT` 6, `PORT_APART` 8, `FAN_REACH` 4, `SHORT` 5 and `JOIN_REACH` 1 are millimetres
  found on the mainboard, Glasgow and ulx3s; on a board of another scale they may not fit (E7).
- **Test boards:** T43's boards with pairs.

### T53. Run time and memory

- **What:** 2.5 hours and 16 to 20 GB for the mainboard decide whether the plugin is usable (L2; kin of T20).
- **Next:** find where they go, and what `--fast` and fewer variants cost in open connections. Memory is roughly a
  variant's copy of the map and its snapshots, times the variants at work.

### T54. One implementation of "is this copper clear"

- **What:** it exists about eight times (`Drc`, `Drc.Live`, `Check`, `Smooth`, `Teardrop`, `Relax`, `Peephole`),
  with different tolerances and models of a round pad (C8).
- **With it, the checks' gaps:** hole to hole between a via and a through-hole pad (K2); two wide traces never
  compared (K3); a teardrop against another net's (K4); the half micrometre the tolerances leave (K5); a new hole beside a locked via's (found with T62).

### T55. Switches read once a run, not at class load

- **What:** so that the suite can run both sides of a switch, and a coupling ("`channel` never without
  `moveVias`") is checked in code (C9).
- **With it:** take out the code of the 32 switches of status "out" (about 500 of `Relax.java`'s lines).

### T56. `routeBoard` cut into stages with a seam

- **What:** (C10) done when a stage is next touched, not as a project of its own. With it: library code that prints
  and exits by itself.

### T57. The smaller hazards, as they are met

- one gate-is-over rule for `Kernel`, `TopoState.fits` and `overflow` (C11);
- `TopoState.insert` checks what it is given (C12);
- the relax memo's missing dependency (C14);
- the checkpoint's hand-mirrored locals (C16);
- a keepout dropped because its box matches a rule area's (C18).

### T58. A pass that spreads traces into free room

- **What:** long parallel runs are packed at the least clearance, where crosstalk comes from (E8). Kin of T2 and T41.

### T72. Why a mainboard run costs half as much computing again

- **Another session does this one** (the user, 2026-12-26: "We will do t72 by a different session"; since 2026-12-27 the session `rr-performance`); it is not in the order above.
- **What:** the same board and seed took 88 700 s of computing on 2026-12-23 and 138 300 s in T63's set on 2026-12-24; the tests take days, so this matters (the
  user, 2026-12-24). What counts is the speed of the tests (the user, 2026-12-27): memory low enough for three runs at heat 8.
- **Now:** the parallel collector (`tools/run_board.sh`, the mainboard in 12 GB) took most of it. In `main`'s way (checked, the router session merges it): the search's two table commits, the map's log packed (a variant
  holds two fifths less), the heap's smaller child without a branch; with them three runs at heat 8 take 0.6 to 0.7 of the time of two heats of four. On the branch since (3be0c89, 537dde1; the whole check passed, 2026-12-27 15:20): the pairs laid alone kept with the checkpoints (`pairs.ckpt`; `--go-on` takes them up, `--pairs-from DIR` takes another run's: a candidate that leaves the pairs as they
  were skips the pairs' stage), and the ways of a pair's lead tried by the run's workers at once (the start of a mainboard run 482 s where it took 645 on pere). All five bench boards with pairs gave the same session laid, taken and gone on. Read ahead in the search gained nothing (`tried.md`).
- **Next: the direction from 2026-12-29** (put to the user as the order of work; the user: "Write this down as the next direction for the performance process"). Runs have become slower: T63 costs about 8 %
  (reckoned) and **T94 1.78 times a run** (measured 2026-12-29; it waits out of `main` until that is mended: the user), against `adapt`'s tenth of a run; 64 % of a run is the repairs and what follows. **First what is in flight** (the journal, 2026-12-29,
  11:40, has the commands): the handover of `--checkpoint-keep-settle` (done, in `main`), and `we.x.repVias=replan` judged on the new baseline (done: left off). **Then, in this order:**
  1. **Win back what T63 and T94 cost, with no routing changed:** profile a mainboard variant on the new `main`, make the new checks cheaper; each change judged by the bench's bytes alone.
     **T94's check is the router session's from 2026-12-29, 18:20** (the user; `decisions.md`). **T63's check: closed, 2026-12-29, 19:10.** The exact test of the via points is 11 % of the negotiation's cycles by
     instruction; its cells in flat arrays gave the same bytes and no gain (`tried.md`); the rule lookup the recorder showed was not real.
  **From 2026-12-29, 18:36 (the user; `decisions.md`): the single-run speed work is parked after T63's check (closed), and what is left is the time of testing, in the order the user agreed (18:41): the seeds, trials of one stage, a set that stops itself, how many runs at once, one queue, a small board.**
  - **Testing, 1: the seeds that repeat variants: out** (the user, 2026-12-29; `tried.md`): one variant in twenty of a set is twice, and a step that parts them is too wide.
  - **Testing, 2: a trial ended at the first drawing. Made, not committed.** `UNTIL=drawn tools/trial.sh ... pairs`, read by `tools/trial_read.py` against the baseline's whole runs with no control run (shown:
    the baseline's jar gives its stage lines again), a third of a run's time. A screen: a "no" may be taken from it, a "yes" goes on to whole runs. Not with mode `whole`: `-Dwe.stopAt=drawn` ends the pairs'
    own routings too.
  - **Testing, 3: a set that stops itself. Made, not committed** (the user, 2026-12-29: the reckoning always, the stop on request). After every seed `tools/trial.sh` logs what the seeds still to come
    would have to average for a "yes"; `STOP=4` ends the set when that is more than four standard errors from the seeds so far, not before the second seed. Only for a "no". Its first uses are to be watched
    (a seed's variants are not independent draws) before it becomes the habit.
  - **Testing, 4: how many at once: answered, nothing to make.** A whole race at heat 8 keeps 7.0 GB alive of the 7.5 GB a 9 GB heap gives its old generation, so the heap is at its floor: chatelet
    five at once, pere two in 25 GB (three in 38). A trial whose processor time rises without a cause: its `gc.log` first.
  - **Testing, 5: one queue over the machines: not made.** pere and chatelet give the same routing, so a set is split by hand, seed by seed (the journal, 2026-12-29, 22:36, has the recipe); pere adds six
    tenths of chatelet at night.
  - **Testing, 6: a part of the mainboard: a loss as tried** (`tried.md`): the FPGA's nets alone take 45 % of a race's computing and its whole memory and show half the open connections a second that the
    whole board shows. Not tried: the other nets' traces as fixed copper (a day; the user's word first).
  - **Next:** nothing: this session's work stops here (the user, 2026-12-30: "Yes"; `decisions.md`). **The trial baseline is in** (2026-12-30): `chatelet:~/git/routing/rr-perf/c-base/runs/base`, `main` 1a6e702, the BASE of every trial (`state.md` has its figures). A whole five-seed set is 1:38 to 1:49 on chatelet. The one large piece left in a variant is the repair rounds' legalising and drawing of the whole board for a few moved wires (the journal, 2026-12-30): parked with the rest.
  - **Known of the method (2026-12-29):** a lone run is variant 0 of its seed's race, and five variants 0 are not a sample of a race's eight (the router session's lone tails said the opposite of its set); no command line makes another variant (`--cost h_weight` acts on more than a variant's weighting does).
  - **Parked, single run** (what was measured: the journal, 2026-12-29, 17:15, 18:21, 18:33): the end of a run (290 s of passes on the kept board after the variant is finished; the slide, fill and hooks after the
    last repair, 14 % of a variant; one repair round in seven changes nothing, 8 % of a tail, a judged trial); what a find tries for a via (about 143 000 points for 1.2 vias used; `Kernel.viaPoints`' own lines 14 %
    of the negotiation's cycles); the wires' nets as an array by wire (the router session's code); the search itself.
  The aim stays a mainboard under an hour, and what counts is the time of a trial. (The order of 2026-12-28 is closed: the repairs' rule is the default, the best state and the finder's bound are out, `tried.md`;
  the proof of `we.x.padArrival`, T91, stays open and is told to the router session before the finder is touched.)
- **The aim restated** (the user, 2026-12-28, evening: "I agree to keep T72 open restated as you said"): what counts is the time of a trial, not of a lone variant; T72 stays open until each remaining gain is in use
  or ruled out. In use: late-stage trials from kept checkpoints (a five-seed trial of the repairs in about 1.5 hours of pere, four times as sharp as five whole runs), `we.repair.negotiate=adapt` (the default, not
  yet committed). Out (the user, 2026-12-29): the finder's bound. Out too (the user, 2026-12-29): a repair round's settling without the via-removing pass (`we.x.repVias=replan`: the mean level, the kept board worse; `tried.md`). **Made in the night of 2026-12-28, not committed:** `tools/trial.sh` with `tools/trial_read.py`
  (a trial against a baseline in one command: `tail`, `settle`, `pairs`, `whole`; read the agreed way), and `--checkpoint-keep-settle` (worktree `~/git/routing/rr-settle`: each variant's state kept as its
  negotiation left it). **Next:** the user's word on both; the next baseline made with both keeps, which is the mainboard's proof of the second.
- **The aim** (the user, 2026-12-27, 16:20: "we should aim to get mainboard from 1:21 to under 1"): a whole lone variant of the benchmark mainboard (seed 0, `--portfolio 1 --workers 1`, pere, two fast cores). The 1:21 was a
  loaded afternoon's; in a quiet hour the branch as committed takes 1:01 and the working tree's speed-only set 0:56, so the aim's quarter less is about 0:46. On a machine that is otherwise idle the working tree's variant takes 0:53, with the three switches judged 0:43 to 0:45. **A lone
  variant's time moves by a tenth with what else runs: compare by perf's instruction count** (`runs/day27/lone8.sh`; the same jar twice differs by half a percent), large pages by its cycles.
- **Done when:** that variant runs a quarter faster than the branch as committed, and how the sets are run (how many at once, heap, heat) follows from the trial.
- **See:** `18-review-3.md` 2026-12-24, 16:00; `20-days-from-2026-12-26.md`, 13:06, 21:10, "the speed of a run" and 2026-12-27 "the speed of a set of tests"; the findings R1 to R34 (`runs/day26/runtime/findings.md` of the worktree
  `abstract-mapping-shell`, not in git); the day's runs and scripts: `runs/day27/` of the worktree `rr-1/.claude/worktrees/drifting-spinning-beaver`.

## 2. After those, or in between

The order from before the review. Where these fall among group 1 is not set.


### T7. Width gives way on branches, not on the trunk

- **What:** a connection to one component necked along its way where its class's width does not fit (the
  mainboard's MPU_3V3). The condition (the user): "the result needs to be electrically safe", the definition
  agreed on first.
- **Now:** the definition is agreed (`decisions.md` 2026-12-25) and `tools/narrow_check.py` judges a board by it: every fault the user named on the mainboard is found, no place they called fine is.
- **Next:** the faults go to T69 and T68 (T16 and T4 are done), each measured by the check. Then the narrowing along the way, for branches only.
- **See:** `17-necking.md`; the principles so far in `decisions.md` (2026-12-15).

### T9. The drawing

- **What:** the first drawing turns a settled state into 600 to 700 violations a run on the mainboard, most of them
  with room.
- **Now:** the whole settle after each repair round is the default (`t9.repSettle`). Cleaning the first drawing does
  not carry to the end; what is left there is the width at the ends (T7) and small shortfalls.
- **Next:** the repair: what turns a violation into an open connection is not studied. Also open: a route winding
  round its own end via; a repair that makes a loop (km11g-big wire 11083 at U3-5).
- **See:** `16-drawing.md`; the sum over the variants still moves between seeds (128 to 151, from T1).

### T26. Long ways round where a straight line with two vias would do

- **What:** Glasgow has 24 nets at 1.5 times the designers' length or more. A via costs 170 median pad pitches of
  trace in every search (110 mm on the mainboard).
- **Now:** `--cost viaCost=30` over three seeds on the mainboard: 215.7 open per variant against 244.7 (2026-12-05).
  Layer directions lose. `-Dwe.replan.more=N` (off) is a first try, not judged.
- **Next:** other prices, the price in pitches in `CostParams.forMap`; then the bench, PCBWorld, Glasgow, CPArti
  and ulx3s.
- **See:** `09-stock-taking.md` 2026-12-05.

### T45. The quick wins: what is left

- **What:** `corridorCap`'s triangles in a fixed order (C13). It changes the routing (km11g-big 276 vias for 283,
  both complete).
- **Next:** judge it over perturbed runs, or leave it. The rest of T45 is done.

## 3. No place set yet

### T94. The search does not count the room another via takes
- **What:** most plans that are refused are refused for "no room beside the via": the search does not take off, at a corner of a triangle, what a via standing there keeps. Nothing wrong gets on the board by it, it is searching for nothing
- **Now:** `we.x.viaRoom` counts it by the gate; committed with its faster check, off (the user, 2026-12-29). Five mainboards: no gain shown (738 open for 707, KiCad 54 for 43), about 13 % dearer (reckoned)
- **Next:** why plans that are refused less often do not give a better board; not tried on top of T63
- **See:** the journal, 2026-12-28; the earlier trial `we.x.viaKeeps` in `done.md`, "T94, the earlier notes"

Open, but the agreed order does not name them.

### T80. Open connections that had a way, and pins left with nothing

- **What:** on the mainboard reviewed (seed 0, 8 open) six of nine open connections had a way by the count of the gaps and lost it in the drawing, the trace 0.012 to 0.064 mm nearer its
  neighbour than asked; two of them are gates left floating, between pads 0.7 to 5.7 mm apart (MF9). Copper of a failed try stays on the board (43 mm of DBG6), and the report does not
  set apart an open connection that leaves a pin with nothing joined at all.
- **Next:** the report line first (cheap). Then why the drawing loses a hundredth where the neighbour could move (kin of T9), and the dead copper the tidying does not see.
- **Done when:** none open shorter than 6 mm on a whole mainboard (the reviewer's interim measure).
- **See:** `runs/day25/findings-2/mainboard-findings-2.md` MF9, D9. Also of the drawing and the tidying, from the reviewer's own board (`today-findings-1.md` TF5, D21): four ends that only touch a pad (under 0.1 mm of a 0.2 mm trace), two dog-bone vias left with nothing on them.

### T81. A supply's main path: few changes of layer, and its end on the pad

- **What:** the 5 V feed of the mainboard reviewed changes layer five times, the last four to pass a few thin traces, and ends in the thin inner strip 26 mm from the finger it feeds:
  117 mV at 3.4 A where the reference has 52 (MF10). No net is laid before another for its width, and a plane counts as ideal wherever it is entered.
- **Next:** not looked into. Both answers change the routing: whole runs.
- **Done when:** the feed has at most two changes of layer and ends on a finger or beside one; fingers to F1 27 mOhm or less at 2.0 mm, the strip counted as a grid (`planeres.py`).
- **See:** `mainboard-findings-2.md` MF10, D10. Also the vias into the plane (`today-findings-1.md` TF4, D20): the feed joined its strip by one via because `MainVias` passed over a pad's own plane via inside a run (mended 2026-12-25; its report now says "goes into its plane or changes layer"), and several pads of a wide net share one plane via (the fan-out's). The reviewer's second run (R2, 2026-12-26) verified the first; at the socket the one via stays, because two traces laid earlier took the room for more: when a wide net's plane vias get their places is part of this item.

### T82. Small things of the second findings

- **What:** the mark on a via's hole (0.001 um more, T73) reaches the board through `tools/import_ses.py`, which sets a hole only where the import left none: 65 holes of 0.250001 mm,
  two drill tools (MF16). For the user: whether a decoupling capacitor's branch may be long (C1510 on 10 mm of thin track: right by width).
- **Now:** the import takes the mark off (2026-12-25): on a finished mainboard the 65 holes are 0.25 mm, KiCad's result the same. Left: the question.
- **See:** `mainboard-findings-2.md` MF16, D16.

### T84. The documentation's pictures draw the zones

- **What:** a picture without its zones shows a trace or a via into a zone as ending in nothing: the nine spoke traces of rp2040-devboard on the comparison page looked like leftovers (the user, 2026-12-25).
- **Now:** `tools/pictures/BoardPicture.java --zones` (2026-12-25, committed, the user: "it will be useful even when default off"): each layer's zones under the traces, faint in the layer's colour, open round other nets' copper by the clearance, by a mask in
  the picture (nothing computed). A first picture: `runs/from-rr-t69b/t84/`; 78 kB where 43.
- **Waits for the user** (2026-12-25, on the first picture): "I'll need to think about it. It is more realistic, but visually busy, and the small traces still look wrong as they are a different color. As it still looks
  confusing it might be better to default this to off." It is an option and off unless asked for; no page is redrawn with it until they say.
- **Next, when they have decided:** the look (two zones on top of each other turn muddy: the top's only, or another shade; keepouts and holes are not cut out yet); its line in `tools/pictures/README.md`; then the comparison page's four pictures drawn
  again with it (the user: "Yes, let's do that"). Their sessions are on the laptop, Freerouting's among them: ours can be redrawn here from the same routing without teardrops, Freerouting's by the comparison session or from its files.

### T83. A plane via that closes a neighbour pad's way out

- **What:** on today's omnibone board (the reviewer's own run, not the benchmark) twelve connections are open at the module socket J1603, eleven "walled in": the plane vias of its ground
  pins stand 0.18 mm from the ends of the signal pads beside them, and a pair runs through the inside of the socket (TF1). The fan-out places a plane pad's via where the rules let it and
  does not ask what the neighbouring pad has left; the report names two of the vias, not the row.
- **Next:** not looked into. A measure first: after the fan-out, the pads of other nets with no way out left on any layer they have.
- **See:** `~/rr-omnibone/day25/review/today-findings-1.md` TF1, D17.

### T2. A cleanup pass

- **What:** straighten traces that meander, and take out vias a trace no longer needs. Kin of T26.
- **Next:** see what is left of it after T35's tidy pass, `Slide` and `redundant`.

### T5. C54 and the power FETs (EXT_5V) on the mainboard

- **What:** a copper plane there looks out of place, and the high-current line is narrow in places.
- **Now:** not looked at.

### T6. Every signal ball of a ball-grid part leaves its footprint

- **Now:** done on the mainboard (rings 1 to 3 of U1 all leave). Open for other boards: ulx3s' balls once the
  channels opened.

### T11. Bus nets

- **What:** 10 to 30 traces across their only way (SB*, DBG*), and the mainboard's long ways round (MEM-START-L,
  597 mm for 183).
- **Next:** see whether the gates' limit of 15 wires sends them round. (T50 counted it for open connections only: there it is not
  the cause.)

### T18. Exact against the rule: what is left

- **What:** gates of several wires at the rule; 0086; the perturbed bench and the mainboard for `-Dwe.atRule`.
- **Now:** `we.atRule.gates` is built (off, `../rr-t18`, not committed): alone it gains on one board of the perturbed bench and loses on four, ulx3s the most; **with `we.viaPoints.exact` the two are the best side (open 385 to 342 over the twelve boards, 2026-12-26), one board a connection a run worse (rp2040-devboard-locked).** Why, before anything is taken
  out (the user, 2026-12-25; `decisions.md`): **the larger part is found (2026-12-26).** Most of ulx3s' loss is two supply balls whose plans go to via points where no via may stand:
  the search judges a point by a grid of 0.25 mm, placing judges it exactly. That is a weakness of the search without the switch too. `we.viaPoints.exact` is built for it (off, the
  same worktree, with its tests): a point of a cell an outline passes through is told exactly, from the pieces of outline in the cell. On ulx3s, one run each way: with the gates on
  the two balls are joined and the run is no slower; with the gates off it takes twice the rounds.
- **Next:** the refusals of this kind that are left with the switch (most likely a point in no triangle of a layer, the refusal's other
  cause); the mainboard with both switches, several seeds, against the baseline at today's `main`; why rp2040-devboard-locked loses with them and why ulx3s takes twice the rounds; the switch's documentation. Three quarters of the bench's refused plans are refused for "no room beside the via": T94.
- **See:** `18-review-3.md` 2026-12-25, 13:30 to 23:46; `20-days-from-2026-12-26.md`; `runs/day26/t18`, `runs/day26/exact`, `runs/day26/placelog`.

### T20. Unexplained: ulx3s takes 30 to 45 min once its ball gaps are open

- **Next:** where the time goes (`-Dwe.stageTimes=true`, `-Dwe.negLog`). Kin of T53.

### T21. Boards that flip on any small change

- **What:** 0086 routes 10 to 12 of 13 by any sub-micrometre change; the cause is not found.
- **Now:** 0034 done; 0044's `wideNarrow` stays a knob, off (the user, 2026-12-08).

### T24. A plane that shares its layer with traces is cut by them

- **Now:** the groups are counted as KiCad does, and each cut-off group is routed as a connection (`planes.join`).
- **Next:** the count's misses (LCD1's spokes).

### T25. An area that forbids traces and not vias, taken exactly

- **Now:** done for the vias the router puts down by itself.
- **Next:** the routing's own vias still keep out of such an area, copper included.

### T74. A long way round to a plane is said

- **What:** a pad that stops short of its plane may be joined over hundreds of mm of trace, and nothing says so. A remark: how long, what resistance, how far the plane is.
- **See:** `18-review-3.md` 2026-12-24, 19:14 (a first run on another board, `runs/day24/hpbone`; T74 to T76).

### T75. More connections open in the notes than in KiCad

- **What:** the notes tell 17 open where KiCad has 14: pads of plane nets that are joined after all. Perhaps the extra joins of `planes.join`.
- **Next:** find out why the three are told; a connection KiCad sees joined is not one to tell as open. One cause is seen on cm5io (2026-12-26): the straight strips the router itself puts between two pads no trace leaves
  (`Router.java:554`, pads named "bridge") are counted as pads of the plane that are open, and the name reaches the user.

### T76. The via of a ball that stays open

- **What:** a ball walled in keeps its dog-bone's via, which joins nothing and cuts the planes. Take it out at the end, or say before the run that the ball cannot get out.

### T79. The gap between a plane via and its pad

- **What:** a pad's via to its plane stands 0.05 mm from the pad (`Fanout.GAP`), which leaves no solder mask between them (E5, left over from T4; the vias T4 adds
  keep 0.1 mm).
- **Now:** the distance is a switch, `we.planes.viaGap` (T67, `../rr-gap`, not committed): at 0.1 mm no gain on the bench; on three mainboards fewer open but a pair's skew broken (T67).
- **Next:** the gap from the board's mask rules; it moves vias before the routing, so it is judged by runs. And which stage set a +1V0 via 0.14 mm into the pad of ball U1-L11.
- **Done when:** `via_in_pad.py` (the reviewer's, `runs/day25/findings-2`) counts 2 or fewer vias over a pad's edge and none at a ball of U1; 13 on the board reviewed (MF14).

### T88. A pad called unreachable that a trace can end on beside its middle

- **What:** on cm5io the router says no trace reaches U3-11 (class clearance 1 mm). The designers reach it, and KiCad finds nothing: their trace ends 0.32 mm from the pad's middle. By the pads' places a 0.3 mm trace
  that ends in the middle is 0.90 mm from the ground pad U3-19 beside it, theirs 1.20 mm (2026-12-26).
- **Next:** where the ends of traces are set to a pad's middle, and what it takes to end elsewhere on the pad when only that keeps the clearance. U3-14 beside it may be shut in fact.
- **See:** `~/git/routing/rr-1/runs/freerouting/cm5io-report/report.md`, "Worth a look in the router".

### T35. The board tidied when drawn: what is left

- **Now:** the tidy pass is the default since 2026-12-18.
- **Next:**
  - narrowed traces and pair nets, which the pass leaves alone (80 narrowed traces on the mainboard, one with a
    0.06 mm fold: with T7);
  - a pair's lead drawn out, over and back (ulx3s B16);
  - one starved thermal more on each ulx3s run;
  - `Planes.count`'s two flaws: traces at full width, pours of one pad dropped (with T49);
  - a connection's number carried through where its trace stays one run;
  - seed 3 of the mainboard counting 1244 connections for 1243, not explained.
- **See:** `16-drawing.md` 2026-12-17 22:25 to 2026-12-18.

### T61. The plugin's loose ends

Left over from finished items (T28, T29, T44), gathered here on 2026-12-23.

- what is left of the board when the session's import fails: to be looked at;
- the router options the plugin drops when it routes in the window: see whether T47 answers it;
- the window's settings when run from the plugin (`settings.json` beside the jar) are lost on a reinstall through
  the manager;
- T44's new messages are not tried inside the editor.

### T62. Two vias whose holes are nearer than the rule

- **What:** Glasgow with one variant (2026-12-23) has two pairs of vias with 0.230 and 0.239 mm between their holes
  where 0.25 is asked; KiCad warns of them too. The routing makes them, not the passes after it.
- **Now:** both causes mended (2026-12-23): a kept via's hole was not read, and a slid via was checked by its copper only.
  Glasgow's three seeds have no such hole left; no sign that it costs pairs, the open connections a draw.
- **Next:** Glasgow's seeds 3 and 4 with and without the change, with eight variants (with one, the same laying of the
  pairs ended 18 and 22 open: too noisy), to see that it costs no connections; then done.
- **See:** `notes/18-review-3.md` 2026-12-23, "T62, the two causes".

### T86. KiCad's mask-bridge errors at ulx3s' jumpers, and the kind the bench's cap hides

- **What:** KiCad counts six `solder_mask_bridge` errors against the routing of ulx3s, all at its six normally-closed jumpers, whose footprints open the mask over two pads of two
  nets: the trace that ends in such a pad's centre is counted, though none of its copper lies outside its own pad (the comparison session's finding, 2026-12-26). And the bench's
  record cannot show the kind: the routed ulx3s has 199 of it, KiCad's limit, and `tools/bench_kicad.sh` leaves a kind out at 199.
- **Now:** not looked into here. The comparison's page lists the six as KiCad gives them, with a line saying what they are.
- **Next:** decide whether `bench_kicad.sh` and `compare_table.py` leave out a track inside its own net's pad under such an opening; whether the cap can be got round (the count by
  the board's own check, or the kinds counted from the board less the bare board's places); why the bench's run has 22 such lines where the comparison's has 16 (the teardrops?).
- **See:** `~/git/routing/rr-1/runs/freerouting/mask-bridge/finding.md` (the six places measured); `runs/day26/defaults/kicad/ulx3s/kicad/drc.json`.

### T89. The documentation's pictures of pairs, drawn again

- **What:** the mainboard's pictures show pairs whose traces run past their vias, as they were laid until 2026-12-27 (`we.pairs.viaEnd`, the default since; mended).
- **Next:** from the first whole mainboard at the defaults with it: `pcie-pairs.svg`, `eth-pairs.svg`, and the mainboard's of `docs/examples/`.
- **See:** `20-days-from-2026-12-26.md`, "a pair's trace ran past its via"; the commands: `tools/pictures/README.md`.

### T95. A cheaper or sharper test than five or ten whole mainboards

- **What:** the user, 2026-12-28: judging on noise makes the results random, so the test has to change; ten seeds stay possible only if nothing else is found, and the effort goes into an alternative or into making the
  mainboard test a whole lot cheaper (`decisions.md`). The performance session's.
- **Now:** measured: 85 % of the variance of a variant's open count is between the variants of one run and 15 % between seeds, so what counts is how many variants are run and what one costs; a variant's state after
  the first settling predicts its end weakly (r 0.47), the repairs after the drawing being half the time and half the noise; the two-layer bench boards do not show two known losses of the mainboard (`we.x.stall=4`,
  T93), and boards without its features show nothing; of the bench only ulx3s moves the mainboard's way (the calibration, ended). Of the repairs: a negotiation that begins with connections open is thrown away on
  the boards that leave connections open and kept on the boards that route nearly in full; `we.x.repNeg=adapt` (a trial switch, not committed: negotiate until one of the variant's negotiations is put back, then only
  with at most two open; **committed, off: c759044**) leaves the second kind byte for byte as it is (59 of 63 perturbed runs, ulx3s and km11g-big all 18) and takes 11.5 % off a mainboard variant with the same
  routing. The first kept-checkpoint trials on the mainboard reproduce the whole run. **Running (pere, to about 20:30):** the new baseline's seeds 0 to 4 gone on from their kept checkpoints, seed 0 also unchanged
  as the control (`runs/day28/goon/goon2.sh`; the journal's entry of 18:49 has how it is read and taken on). **The measure of such a trial is agreed** (`decisions.md`, 2026-12-28): the difference a variant over all
  forty, pair by pair. **The night of 2026-12-28:** a trial from kept checkpoints is four times as sharp as whole runs (it shows 0.6 open a variant in 1.5 hours of pere); `tools/trial.sh` and
  `tools/trial_read.py` run and read one; `--checkpoint-keep-settle` gives the settling and the drawing the same; the mean a variant does not see a narrower spread, which costs the best of eight (the
  finder's bound), so the reader prints both; the unchanged baseline on seeds 5 to 9 is not shown to differ from seeds 0 to 4; a seed is a weak source of difference (70 different variants in ten seeds). **Owed to the user:** a region of the mainboard proposed as a small test board, with a scripted way to cut it.
- **Next, in this order:** (1) the repairs made cheaper and steadier, which cuts a variant's cost and its noise: `adapt`'s mainboard check read (`runs/day28/goon/cmp.py`), then the user's word on a default; the best state kept
  (`we.t1.bestRepair`: level on the bench, three connections on one mainboard variant) from the new baseline's kept checkpoints; the whole-board settling; (2) a trial that
  changes only a late stage started from the baseline's checkpoints of the stage before, so that only the tail is run and the two arms share everything before it (`--checkpoint-keep-repair` keeps each variant's state at the start of its repairs: built 2026-12-28, the next baseline runs get it); (3) a board with the mainboard's features that runs in
  minutes: ulx3s as a race, a part of the mainboard itself (the FPGA with its escape and a few pairs), each calibrated against the known losses; (4) the statistics said before a trial: what difference it can show.
- **Done when:** a trial of the usual size gets an answer that is not noise in a few hours of one machine, or it is shown that only more seeds can do it.
- **See:** `20-days-from-2026-12-26.md`, 2026-12-28, 11:20 to 12:20 and 14:13 to 16:55; `runs/day28/repairs/findings.md`; `runs/day28/repbench` (`negs.py`, `rules.py`).

### T90. The search's loop in Rust, measured against the Java

- **What:** the user, 2026-12-27: "I'd like to at least measure the Rust solution on the largest performance hog at some time." Not a rewrite: the constant factor of the one loop that takes most
  of a run (`Kernel.astar` with its heap and `Kernel.viaPoints`), so that the question of the language is answered by a figure.
- **Now:** not begun. The counters say what limits the loop in Java: on pere's fast cores a third of the capacity waits for memory and a quarter is mispredicted branches (the journal, 2026-12-27),
  which a language does not change; what it can change is the bounds checks and the code around them.
- **Why still** (the user, 2026-12-28): the reports of what Rust does for memory use, and that less memory was what made this router faster; not urgent.
- **Next:** after the layout work of T72 (it changes what the loop reads). Record the searches of a mainboard stage (the map's tables, each query, each answer); the same loop in Rust over the same
  tables; both timed on the recorded queries, alone and several at once, the answers compared to the bit.
- **Done when:** the factor is known for the mainboard's searches, alone and at 12 and 24 at once.

### T91. The finder does not note a cheaper way to a pad it started from

- **What:** `Paths.find` goes a change of layer at a time, and a pad of the net that was reached is a start of the next searches. When such a search comes to the same pad again for less, that is not noted, so the
  route found depends on the hop in which a pad first became a start (found by the performance session, 2026-12-27; one find with the trace: 87.6 where 77.1 was there).
- **Now:** built by the performance session as `we.x.padArrival` (off, its working tree; the user, 2026-12-27, gave it the item). Find by find it does what it should (3870 cheaper, 112 dearer; 467 with a route only now, 42 only before),
  but no board gains: perturbed 10 runs more routed, 71 the same, 14 fewer; three mainboards KiCad 7, 9, 10 open for 7, 3, 9, per variant 139, 145, 153 for 127, 109, 165; no KiCad error. **It stays off.** `we.x.deepen` is not judged again on top of it.
- **Next:** why cheaper routes do not give more routed connections, before anything is taken out (`decisions.md`). A thought, not looked into: a cheaper way is often the one the others want too.
- **See:** `~/git/routing/rr-1/.claude/worktrees/drifting-spinning-beaver/runs/day27/finder/findings.md` (F1; F2 is the trial `we.x.deepen`, out since 2026-12-29: `tried.md`), `trace-net28.log` beside it.

### T92. A pair's two vias between the rows of a connector

- **What:** a pair that ends between the rows had its last bits routed after the ground vias, and went outside the connector (ETH_TRD0 at J1603; the user, 2026-12-27).
- **Now:** `we.pairs.channelVias` (off): both vias and their traces to the pins are placed with the end. Pairs alone, suite and bench are good.
  The whole mainboard, seed 0: J1603-13 (GND) is joined, but 13 open for 7 and per variant 173 for 127.
- **Next:** seeds 3 and 4 with it on, against the baseline of 2026-12-27; if they lose too, why, before anything is taken out. Not a default until then. (It was T90 on its branch until the merge.)
- **See:** `20-days-from-2026-12-26.md`, "a pair's two vias between the rows"; `runs/day27/trd0` (not in git).

### T93. A find ends with none though it had found a route

- **What:** `Paths.find` keeps the cheapest route only, and gives nothing when the way to it cannot be read back on an earlier layer (it crosses a gate twice). A dearer route it had is lost, and the cheapest one's cost
  was the bound of every later search. Found by the performance session (F3, 2026-12-27): 3.6 and 4 % of the finds on the two rp2040-devboards, 0.1 to 1.4 % on three other boards.
- **Now:** `we.x.readable` (off, branch `t93-readable`): a route becomes the best only when its whole chain reads back. One search's own null for its last piece stays as it is (`Search.read` says why).
  The perturbed bench (2026-12-28): 9 runs more routed, 53 the same, 11 fewer; no violation. stm32h7 over the variants 85 open for 170, but four unrelated trials all
  take 56 to 85 off that figure, so it is the off side's runs that were unlucky; ulx3s 85 open for 71. Undecided: ulx3s alone
  swings by about 8 open over its nine runs when nothing is changed (the performance session's null set, only another seed, reads like a trial: 13 / 87 / 8, stm32h7 over the variants 93 fewer).
  **Five mainboards (seeds 0 to 4):** KiCad 11, 8, 15, 12, 15 open (61) for 7, 14, 8, 3, 9 (41), per variant 165, 149, 163, 141, 166 (784) for 127, 160, 134, 109, 165 (695); no KiCad error, 9 of 9 pairs on all. Worse on four seeds of
  five, 13 % over the variants (t 1.9 over the five seeds: likely a loss, not shown beyond chance). **It stays off.**
  **Where it goes wrong:** a find that gave nothing left its connection open; now it lays it over others. After the negotiation, five seeds: 986 open for 1358, but 9205 over-full gates for 5102, and the key it judges by 11612 for 7109, worse on every seed; it then stalls.
  **It does not only need longer** (`we.neg.stall=16`, seeds 0 and 3, 2026-12-28): the key is then worse on 15 of 16 variants and by as much as at 8 (92 on average, both). What is open at the end does not follow it: 274 over the variants with the switch for 311
  without, KiCad 12 and 15 for 7 and 10; two seeds, within what seeds swing.
- **Next:** why the later finds are laid over others and stay there; after T94's second half (the search's room at a corner made the gate's), which decides which ways the search takes for free. It corrects a flaw, so it goes in once it is no longer much worse. Judged apart from T91.
- **See:** `~/git/routing/rr-1/.claude/worktrees/drifting-spinning-beaver/runs/day27/finder/findings.md`, F3; `runs/day27/t91` beside it (the counts).

## 4. Lower

### T39. Two traces of one net side by side into a pad, drawn as one

- **Now:** looked at only: 43 places at pads and 71 at vias on the mainboard, about 115 mm of 31.5 m. A matter of
  looks.
- **See:** `16-drawing.md` 2026-12-19 18:00; `archive/eval-2026-11-17/tools/sidebyside.py`.

### T41. Perhaps: slack measured in the drawn traces

- **What:** the length each trace has beyond the taut way, by cause. A number for T35, T2 and T26. Not started.

### T36. Parts that stand in the way, and a better place for them, as a suggestion

- **What:** find the parts that block open connections, and suggest a place that does better ("move C51 0.6 mm to the
  left"; the user's idea, 2026-12-18 and 2026-12-23). The router moves no part itself.
- **Now:** one run's list of blockers proves nothing: rp2350-pico2-bb48 without its three most named capacitors wins about
  two connections, and other nets stay open on every seed. Worth it only where the same nets stay open whatever the
  seed: CPArti (26 nets in all three runs), perhaps Glasgow (8 in all four), not the mainboard.
- **Next:** CPArti without C51, C23, C49, C29 and C32 (the capacitors on the left of the FPGA U1), three seeds, over an
  hour a run; the runs with them are there (`cparti-c0` to `-c2`, `chatelet:rr-wide/runs-t50/cparti-c`: KiCad 60 to 63 open).
  Their own connections are counted out on both sides. If it wins clearly (55 or fewer on each seed): search places for those five, scored by the room they open in the
  blocked gaps (no overlap, the same side, a decoupling capacitor near its pin), and route the best few.
- **See:** `notes/18-review-3.md` 2026-12-23, "T36".

### T19. Unexplained: a smaller margin draws more copper

- **What:** km11g-big 6 to 9 % more with `padArcs` at 0.003 to 0.001. Find which variant is kept and why, and
  whether `padArcs` or the margin does it.

### T64. The best of several layings of the pairs

- **What:** on cm5io the laying of the pairs decides the end (9 to 51 open a variant). Lay them a few times, score each by a
  short routing of the rest, go on with the best; pairs laid count first, the score only between layings with about as many.
- **Now:** the score is found (what is open after five rounds and the settle, two to three minutes; it tells the bad layings on cm5io).
  Not built: the mainboard, ulx3s and Glasgow have one laying, or layings that end alike.
- **Next:** only if another board with many pairs varies so: kintex-pcie over a few seeds.
- **See:** `notes/18-review-3.md` 2026-12-23, "can a bad laying of the pairs be told early"; the tool in `archive/eval-2026-11-17/day23/score`.

### T3. Later: `Stitch`'s count by equal copper cross-section

- **What:** trace width x thickness against pi x drill x plating, from the stackup.

### T12. Later: a trace takes the long way round a pad beside its line

- **What:** the search measures a route from the middle of one gate to the middle of the next, so a long gate in open
  space looks dear and traces are pulled towards parts. May be part of the mainboard's length ratio of 1.25.
- **Next:** cross each gate at the point nearest the line from the last crossing to the goal. It changes every
  board's routing: a full perturbed comparison.
- **See:** `done.md`, T12: the small case that shows it.

### T15. Later: junction replan

- **What:** lift every connection with a piece on a via, delete the via, plan them as a group.

### T34. Later: the router's notes shown in KiCad through the plugin

- **Now:** built 2026-12-15 (`--notes FILE`, the plugin's list with a zoom to each note); tried outside the editor.
- **Next:** the user tries it in the editor (the first try was routed in the window, which then wrote no notes; it
  does now).
- **See:** `13-kicad-plugin.md`; `decisions.md` 2026-12-15.

## 5. Parked

Not to be started without the user.

### T8. Differential pairs: what was parked

Pairs are done and the default since 2026-12-16 (`done.md`). Parked with them (the user, 2026-12-13):

- Glasgow's J6 as a group; `pairs.neck` (KiCad 19.6 open against 18.0); a sweep of the price; Bank C's Vin.
- Left out still: Glasgow's A1 and A4, whose ends lie 9.9 mm apart; ulx3s' FPDI_D1/CLK, which its designers route
  loose too.

### T8b. A negotiation in which a pair is changed only if it reconnects properly

- **Now:** the stage-1 form gave nothing (`tried.md`); the stage-2 form (balls walled in by locked pairs: ulx3s,
  Glasgow's U8) is not begun.
- **Why parked:** the mainboard about 0 and Glasgow at most about 8 to win, against about a week (2026-12-13).

### T10. The router's own vias give way

- **Why parked** (the user, 2026-12-10): the ceiling is high, but the trial `-Dwe.planes.stubs=true` (off) leaves 56
  open in plane nets against none. The narrow form, T50, was tried and taken out (`tried.md`). Start no run for it.
- **If taken up again:** first the whole-board test of the contested pads' vias placed first.
- **See:** `14-own-vias.md`.

### T23. A via or trace in a plane pad's spokes starves its thermal relief

- **Why parked** (the user, 2026-12-13): some days of work, for KiCad's error count only. T38's traces into the fill
  have since taken part of it away.
- **See:** `11-pairs.md` 2026-12-13 20:40.

### T59. The plugin on Windows and macOS

- **Not for now** (the user, 2026-12-22: "these will be solved by the community once that exists"). Tried on Linux
  only; a report from a user on those systems is where it starts.
- **Not known there:** finding Python and Java, paths with spaces, line endings, and whether another processor gives
  the same session byte for byte (P1).

### T87. `bench.DumpRoute` leaves an empty directory in `/tmp` on every run

- **What:** it makes `/tmp/dump_route*` for the session of a run without `-o` and never removes it (3368 on pere, empty, about 13 MB). Found by another session, 2026-12-26; low priority.
- **Next:** make it only when `-o` is not given, and remove it when the run ends.
- **See:** `~/aimove/router-findings/dump-route-tmp-dirs.md` (the evidence beside it); `DumpRoute.java` line 102.
