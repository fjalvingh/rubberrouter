# 15. Checkpoints of long runs (from 2026-12-13)

The user, 2026-12-13 13:10: "We might also invest some time in allowing long runs to be snapshotted in some way
so that they can be continued from some point." On the size of a checkpoint: "Frankly, size does not really
matter; it should not exceed the JVM's size, and storage for files is very cheap." Then: "Build it the best way
you see fit, I will not be available until around 17:00."

## 2026-12-13, 13:15: what there was, and the choice

- The router keeps a routing in memory to take it up on another copy of the maps (`Router.keep` / `adopt`:
  `Context.snapshot` and the maps' logs of via sites, replayed by `Context.restore`), between passes and for the
  application's Continue. Nothing went to a file, and nothing was kept inside a variant.
- Where a mainboard variant's time goes (`09-stock-taking.md`, `mainboard-st3`): committed at 2 minutes,
  negotiated at 25 to 56, drawn at 36 to 71, finished at 94 to 126. The negotiation is about half, the repair
  after the drawing (8 rounds, each with a negotiation of its own) the other half.
- A heap histogram of the running `mb-n14-z0` (8 variants at heat 8, 13:05): 287 million objects, 12.9 GB; the
  maps' logs of via sites are most of them (17 million each of `Sites$EdgeTris`, `TriAt`, `TriRow`, 12 million
  `EdgeRow`, 6 million `FlipEntry`). Java's serialization keeps a table of every object written (a GB and more
  for one variant, in a heap that is full): the data is written as a stream instead (`util.Plain`: records,
  collections of their kind and order, arrays, objects field by field, as a tree, no table).
- CRIU (a whole process to a file) is not installed and needs root: not used.
- **A probe, whether a restore is exact** (scratch `-Dwe.x.self=1`: each round of the negotiation begins with
  `ctx.restore(ctx.snapshot())`, `day13/rr-s1.jar`, `day13/bench-s1`): the nine bench boards byte for byte the
  same as `day10/bench11`. A restore loses nothing that decides the routing.

## The design (`plan.Checkpoint`, `util.Plain`; `--checkpoints DIR`, `--checkpoint-every N`, `--go-on`)

- A run's routings are numbered in the order it makes them (the pairs stage's, its rounds again, the main one,
  the pairs again as loose nets): the same order every time. Each variant of each has one file,
  `routingK-variantV.ckpt`, replaced (written beside, then moved) at each checkpoint.
- Written at the start of every N-th round of the first negotiation (`Ripup.negotiate`, N default 10), and at
  the start of each repair round (`Router.afterDrawn`). It holds the maps' logs, `ctx.snapshot()`, the cost
  parameters (field by field), every connection (field by field, in the order of `ctx.conns`), `unrouted`,
  `broke`, `narrowed`, `stages`, `joined`, the repair's sets, `exp`, per layer `demand`, `airIndex`, the state's
  `net` and `fresh`, the round; then the loop's own: the negotiation's best key and snapshot, stall, the T1
  judge's, the squeeze map; or the repair's round, its drawing (`Realized`), `disturbed`, the T1 best repair,
  what was open at the drawing.
- `--go-on`: the run does all again up to a variant's routing; a variant with a checkpoint replays the logs on
  its fresh maps, restores the snapshot, sets the rest, and goes on from that round (Phases 1 and 2 skipped; for
  a repair checkpoint also the negotiation, the settle and the drawing). Its stages say "went on from the
  checkpoint at round R" (or "at repair round R").
- A fingerprint refuses another run's checkpoint: a digest of the jar, every `-Dwe.*` switch, the options but
  `-o`, `--svg`, `--workers`, `--quiet` and the checkpoints' own, a digest of the board's file and of
  `--kicad-pro`'s; per routing a digest of its maps as built; the variant.
- Not covered: what comes after the repair rounds (drop, settle again, plane stubs: goes on from the last repair
  round), a routing gone on from an earlier one (`Args.resume`), the repair's negotiations inside a round.
- Each checkpoint written is said on the error stream with its size and the seconds it took.

## The checks

- `util.PlainTest` (3): values, kinds and orders of collections, objects field by field. `CheckpointTest`
  (tagged slow, 204 s under load): ALU, portfolio 2, stopped by the stop flag once a variant reached round 4,
  gone on: the traces equal to the run not stopped; another run's fingerprint refused.
- ALU by the command line (`day13/ck.sh`, `ck-alu`): checkpoints every 3, run A and the run going on from its
  last checkpoints, both the reference SES. (The first version did not carry `ctx.rounds`: the variants went on
  "from round 0", ALU the same all the same; mended.)
- Killed runs (`day13/ckkill.sh JAR BOARD OUT EVERY SECS...`: the run with checkpoints killed by its pid after
  SECS, then gone on; the SES against `day10/bench11`): ALU every 2, killed at 6, 9, 12, 15 s (gone on from
  nothing, round 0, rounds 0 to 2, rounds 2 to 10): the same each time. ulx3s every 3 killed at 30 s (gone on
  from rounds 9, 12, 15, 9): the same.
- The rest of the killed runs (13:35 to 13:56; `day13/ckk`, `rr-c3.jar`, negotiation checkpoints only, every 3):
  ulx3s killed at 60 s (gone on from rounds 15, 15, 18, 9), km11g-small at 20 and 40 s (rounds 15, 12, 9, 9), RAM
  Selector Tree at 80 and 160 s (rounds 9 to 12; 15 to 27), km11g-big at 70 and 140 s (rounds 21 to 30): all the
  same as the reference.
- Repair checkpoints (`day13/ckr`, `rr-c4.jar`, every 3): Word of RAM killed at 2 and 3 s (from nothing; rounds 0
  and 3), km11g-small at 25 s (rounds 9 to 15) and at 35 and 42 s (gone on from repair rounds 1, 1, 3, 4): all the
  same as the reference.
- `rr-c5`: one variant writes at a time (a checkpoint holds a copy of the variant's states while it is written;
  the mainboard's eight variants fill the heap already).
- 14:31, `rr-c6.jar` (the tree as it stands: rr-c5 and the slow test's tag): the suite 359 of 359
  (`-Pforks=2`); the bench without checkpoints (`day13/bench-c6`) and with one at every round
  (`--checkpoint-every 1`, `day13/bench-c6k`): nine of nine byte for byte, both. What the checkpoints cost, every
  round: km11g-big 125 written, the largest 52 MB in 0.5 s, 253.8 s against 253.3 s; RAM Selector Tree 94, 31 MB
  in 0.4 s, 303.5 s against 268.2 s (two mainboard-size runs beside it); ulx3s 132, 10 MB in 0.1 s, 105.1 s
  against 102.1 s. The directories: km11g-big 192 MB (eight variants), RAM Selector Tree 93 MB.
- Not measured: the mainboard (a variant's checkpoint, its seconds and the heap it takes while written); a
  mainboard run killed and gone on (about three hours with the run not stopped to compare with).
- 14:33: `mb-ck1` started (rr-c6, the whole mainboard, one variant: `--portfolio 1 --workers 2`, `-Xmx5g`, seed 0,
  `-Dwe.pairs=true -Dwe.pairs.others=10`, `--checkpoints`, every 10): a variant's checkpoints on the mainboard,
  their size and seconds; its SES the reference for a run killed and gone on. Small on purpose: two night14 runs
  (2 x 18 GB) beside it, 14 GB free when it started.
- `CheckpointTest.theOptions` (in the suite): `--go-on` without `--checkpoints` and `--checkpoint-every 0`
  refused; the settings a checkpoint depends on the same with another `-o`, `--workers` and with checkpoints,
  another with another seed.
- **mb-ck1** (16:02): 1:30:39, RSS 6.4 GB (`-Xmx5g`, heap at most 4.2 GB after a collection), 1217/1243 routed,
  53 rip-up rounds. 11 checkpoints: the pairs stage (routing 1) 10 to 21 MB in 0.1 to 0.2 s; the main routing
  (routing 2) at rounds 0, 10, 20: 31, 233, 347 MB (0.2, 1.9, 2.8 s); at repair rounds 1 to 5: 434 to 436 MB in
  3.5 to 4.1 s. Written last at 15:32, the run ended 16:02: a stop after the last repair round goes back 30 min.
- **mb-ck2** (started 16:03, rr-c6, `mb-ck2/run.sh`): mb-ck1's run killed 120 s after its round-20 checkpoint,
  gone on, killed 120 s after its repair round 2, gone on; the SES compared with mb-ck1's.
- 16:14: the suite on the final tree (the help text, the options test): 360 tests, no failures.
- **mb-ck2: the SES differs** (17:46). Run a killed at 16:32 (120 s after round 20 of routing 2), b gone on and
  killed at 17:02 (after repair round 2), c gone on to the end (2635 s): 1215/1244 routed against mb-ck1's
  1217/1243, 1911 vias against 1970. The number of connections differs, so something of the routing is not
  taken up. Both runs' routing-1 checkpoints (the pairs stage, repair round 1, before any kill) differ in their
  bytes but read back alike: `Set.of` writes in the JVM's own order, which differs run to run (no fault). Not
  known yet: whether routing 1 or routing 2 goes wrong. On the bench no board has pairs, so a run of two
  routings was never gone on from. Next: the pairs stage alone (`-Dwe.pairs.only`), killed and gone on
  (`day13/pk`).

### 2026-12-13, 18:00 to 19:45: why the mainboard gone on differed, and the fix

- `day13/pk` (rr-c7, the pairs stage alone, `-Dwe.pairs.only`, checkpoints every 2): killed after round 18
  (three times) and after repair round 1, gone on: **the same SES each time**. Routing 1 goes on well.
- `day13/mk` (rr-c7, every checkpoint kept): A the whole run; C routing 1 taken up after its repair, routing 2
  from the start; B routing 2 gone on from A's round 10. C's routing-2 checkpoints at rounds 0, 10, 20 read back
  as A's (`CkDiff3`; `Set.copyOf` sets come back in another order: the JVM's own, no fault), and **C's SES and
  A's are mb-ck1's byte for byte** (three whole runs, rr-c6 and rr-c7, one with routing 1 taken up: the
  mainboard is the same run to run). B's round 20 differs: a site's spokes in the log.
- `day13/mk2` (rr-c8, scratch digests of the maps' tables, `-Drr.ckdump`): right after taking up round 10 the
  maps' geometry (vertices, edges, triangles) was A's, but **`edgeCap` and the sites' spokes were not**. The cause:
  a routing taken back to its best (`Context.restore`, `Sites.rewind`) puts a spoke back at the end of its
  site's list and works capacities out again, so its map is not what the same changes done afresh (the
  replay of the log) make. A run is the same run to run; a replay cannot give its history back.
- **The fix** (rr-c9, rr-c10): the checkpoint holds each map's own tables as they stand (`Checkpoint.tables`:
  every field of `PlanarMap` but the free space, the view, the others' lines, what is attached, the log, the free
  slots and the sites), set by name into the map's own arrays and collections after the replay; the via sites'
  fields set into the replayed sites (the same objects, which the other tables point at); and the free slots
  (`Sites.setFreeSlots`). The replay also puts a site into the slot its log entry names (`Sites.takeNext`)
  instead of the next free one. With it (`mk2`, rr-c9): **all 59 fields of every layer's map alike** at the take
  up and at round 20 (digests), and B's round-20 checkpoint A's but for the stage line "went on" and one log
  entry's copy of a deleted site, whose spokes an undo takes from the entry's own list.
- mb-ck3 (rr-c10, started 19:47): the kill test of mb-ck2 again; the bench off and every round, the suite.
- rr-c10 (20:00): the bench **9 of 9 the same** with checkpoints off (`day13/bench-c10`) and with one every round
  (`bench-c10k`). The suite: 362 tests, one failure, `PairRoutingTest.theRestIsRoutedRoundThePairLaidFirst`:
  the price on the other nets' lines (now 10 by default) sends the pair round T's line, which the test lays it
  straight across; the test now sets the price to 0 (what it tests is the rest routed round a kept pair). The
  pair tests then 18 of 18.

### 2026-12-13, 21:05: mb-ck3 (rr-c10, the maps' tables in the checkpoint): SES DIFFER

Killed after routing 2's round 20 (+120 s), gone on; killed after repair round 2 (+120 s), gone on; ended 21:02.
1215/1244 routed, against mb-ck1's 1217/1243: the same result as mb-ck2's failure. mk2 had shown the maps equal
at round 20 after a take-up at round 10, so the fault is later, or in the take-up after a repair round. `day13/mk3`:
A, the run never stopped, a copy of every checkpoint kept; B gone on from A's round 20, C from A's repair round 2;
each keeps its checkpoints; the SES and checkpoints compared with A's (started 21:05, about 1.5 hours).

### 2026-12-13, 22:30: mk3 finds it: the sites' order after a take-up at a repair round

`day13/mk3` (rr-c10), compared by the scratch `CkDiff4` (`mk3/cmp.sh X TAG`):

- **A** (never stopped) = mb-ck1 byte for byte (1217/1243).
- **B** (gone on from A's round 20): equal to A at repair rounds 1 to 5 and after the repair in every part but
  the stage line (one line more: "went on") and a log entry's copy of a site (known harmless); **B's SES = A's**.
  So a take-up in the negotiation is right.
- **C** (gone on from A's repair round 2): at repair round 3 the contents are equal, but **the order** is not:
  each layer's `pmap.sites` (a LinkedHashMap) holds the same sites in another order, and so the snapshot's
  `vias` (built from layer 0's sites in their order); one IntList's spare backing array differs (harmless).
  `setSites` copied each site's fields into the replayed map's objects and left the replay's order.

Fix (rr-c11): `setSites` puts the sites back in the checkpoint's order. **D** (rr-c11, `--go-on-from` A's repair
round 2, as the jar is another) runs now; its checkpoints and SES against A's.

### 2026-12-13, 23:00 to 24:00: the order fixed, and a second fault after the repair

**D** (rr-c11, from A's repair round 2): equal to A at repair rounds 3 and 4 and after the repair (but for the
stage line, the harmless log copy and an IntList's spare array), **yet its SES differs: 1215/1244 against
1217/1243**, C's result. **E1 and E2** (rr-c10, A's own jar, `--go-on` strict, from copies of A's after-the-repair
and repair-round-5 checkpoints): **both 1215/1244, SES DIFFER.** So what follows the repair (drop, settle again,
fill, slide) depends on something built before it that no checkpoint holds; B (from round 20) builds it as A
does. Not static state (none mutable in the router), not `hist` (in the snapshot's caps). Candidates: the map's
lazily built caches (`pmap.attached`: `_locate_grid`, `_extent`, `_own`, `_net_pads`, `_board_pads`),
`freeSpace`, the barrier, the context's `viaToldPairs`, `refusals`, `trail`.

`day13/mk3/runG.sh` (rr-dg, a scratch `plan.Digest`: everything reachable from the context, a line a path, at
the point after the repair, `-Drr.digest`): **G1** from A's round 20 (`--go-on-from`), **G2** from G1's own
after-the-repair checkpoint (`--go-on`); the two digests compared show the state the checkpoint misses.
Started 00:00.

### 2026-12-14, 00:00 to 01:30: the second fault: the drawing's memo puts kept traces first

**mb-ck4** (rr-c11, the sites' order fixed; killed in round 20 and in repair round 2, gone on twice): **1215/1244,
SES DIFFER** from mb-ck1, as E1 and E2 said it would.

**G1/G2** (`mk3/runG.sh`, rr-dg): the scratch `plan.Digest` (everything reachable from the context, a line a
path) at the point after the repair, G1 gone on from A's round 20 (in-process repair, as A), G2 from G1's own
after-the-repair checkpoint; G2 ends 1215/1244 too. Sorted by path and joined (5.3 and 4.1 GB; 405 596 values
differ), most of it the walk's naming (a shared object is named by the first path that reaches it). What is
real: the state's `epoch` (120 275 against 1) and `stamp`, the context's `pairs` (a `Set.copyOf`, the same
nets; only asked `contains`), `byNet` (two empty sets more in G1), and the caches: the map's `attached` (keyed by
`changes` and `epoch`: pure) and **the state's `attached{_relaxed}`, the drawing's memo** (each wire's discs and
pulled trace while nothing on its gates changed), full in G1 and empty in G2.

**The memo is not exact.** The bench with the memo emptied at every drawing (`-Drr.nomemo`, rr-nm): RAM Selector
Tree DIFFERS, the eight others the same. A check of every kept entry against a fresh working (`-Drr.memocheck`,
rr-mc): every kept disc and every kept pulled trace equal to a fresh one, and no kept trace out of its corridor;
yet the SES differs. **The cause is order**: a kept trace was put into `lines`, `where`, `touch` (LinkedHashMaps)
as it was met, a pulled one only after the pull, so with a memo the maps run "kept wires, then pulled ones" and
without one in the wires' order; what reads them in order (the checks, the repair) reads them otherwise. A run
taken up after the repair starts with an empty memo. **Fix** (rr-c12, `Relax.Run.relax`): every wire takes its
place in the three maps as it is met, its kept trace or nothing, and the pull fills it in. The result then does
not depend on what is kept; it changes the routing wherever the order mattered (RAM Selector Tree at least).
Check: the bench with and without the memo (must be equal on every board) and against the reference.

**Checks of the fix (01:30 to 02:00).** The bench with rr-c12, with and without the memo (`-Drr.nomemo`, scratch):
**the same SES both ways on all nine boards**; eight byte-identical to the reference (`day10/bench11`), RAM
Selector Tree not (400/400, 80 vias, length ratio 1.232 both: the drawing moves, the counts do not). A test,
`RouterTest.theDrawingGivesTheSameWhateverItKept` (the demo board drawn, one gate of the first wire marked
changed, drawn again, and drawn from an empty memo: the same traces in the same order); without the fix it fails
(`expected [2, 1, 3] but was [1, 3, 2]`). The suite: 362 tests, no failures (before the new test). The scratch
(`plan.Digest`, `rr.nomemo`, `rr.memocheck`) and the failed T9 trial `we.t9.reach` taken out: rr-c13.

**The kill test again** (started 01:30): `mb-ck5` (rr-c13, never stopped: the new reference) beside `mb-ck6`
(rr-c13, killed 120 s after round 20, after repair round 2 and after the after-the-repair checkpoint, gone on each
time). mb-ck6's SES is compared with mb-ck5's when both have ended (about 03:30).

### 2026-12-14, 03:00: the kill test still fails; the fault is after the repair

**mb-ck5** (rr-c13, never stopped): **1217/1243, the same SES as mb-ck1** (the drawing's order fix changes nothing
on the mainboard). **mb-ck6** (rr-c13, killed after round 20, after repair round 2 and after the after-the-repair
checkpoint): **1215/1244, SES DIFFER**, as every run before that went on from a repair round or later (C, D, E1,
E2, mb-ck3, mb-ck4). B (from round 20, the repair in-process) was the same as A. So the memo's order was a fault
but not this one.

What the take-up hands on: the drawing in the checkpoint (`Realized`: the polylines, the violations, the wires'
nets; all written), `disturbed`, and the tables; `openAtDrawn` is null by default. The digest's differences that
are not the walk's naming: `epoch`/`stamp`, the caches, the barrier's union-find, `ctx.legal` (built lazily from
the free space, which does not change), and **the site log's entries sharing other objects** (a Site's `verts`
shared with another entry's slot after the replay, its own array in the run never stopped); no array of a site
is changed in place, so that alone should not matter.

Started: **mb-ck7** (from mb-ck5's own after-the-repair checkpoint, the same jar, `--go-on`) and **`day13/rs`**
(rr-rs: four runs from A's round 20 doing at the after-the-repair point in-process, `-Drr.reset`: nothing,
`barrier` (rebuilt), `caches` (the map's and the state's emptied, the epoch restarted), `load` (the checkpoint
just written read back into the same context, as a take-up does)). The one that ends 1215/1244 names the state.

**04:00.** **mb-ck7** (from mb-ck5's own after-the-repair checkpoint, the same jar, a new process): **1215/1244,
SES DIFFER.** **`rs`**: control, barrier, caches and **load all 1217/1243, the same SES as mb-ck5**: the checkpoint
read back into the same context in-process loses nothing. So the fault is what a new process has otherwise than
the run that made the checkpoint, in what the take-up does not set. (The digest of G1 was incomplete: that JVM ran
out of heap in the walk, so the context's later fields were never compared; the comparison by `join` also left
out paths found in one run only.) `day13/hh` (rr-dg2, a digest leaving out the big caches and geometry, every
path walked): H1 in-process from A's round 20 with the load, H2 a new process from H1's own after-the-repair
checkpoint, each digest right after the load.

**05:00.** `hh`: **H1 1217/1243** (in-process, the checkpoint read back), **H2 1215/1244** (a new process from H1's
own after-the-repair checkpoint): reproduced. The digests right after the load differ in: `ctx.alone` (H1 a map
of 1223, H2 null), `ctx.checked` (a counter for a printout), the order inside `Connection.demandGates`' sets (the
same sets; nothing reads their order: `Context.activate` adds per gate, `Candidates.demandOverflow` asks
`contains`), and the locator's list of moved edges with the states' epoch and stamps (caches: a new process builds
its locator whole). **`ctx.alone`** (`Ripup.alone`: each connection's length alone on the board, through its gates
on an empty state, worked out once and kept) is worked out on the map **as it is when first asked**: in the run
that made the checkpoint during the negotiation, in a new process after the take-up, on a map with other via sites:
other lengths, so `detours` orders otherwise. Checks: `al` (rr.reset=alone, in-process, `alone` emptied at the
after-the-repair point, from A's round 20; 1215/1244 would say it is the cause), and **rr-c14** (format 5: the
checkpoint carries `ctx.alone`), **mb-ck8** the kill test with it (started 05:04, about 1.5 hours).

**06:00.** **`al`: 1215/1244, the SES byte for byte mb-ck6's** (the run killed and gone on). `ctx.alone` emptied
in-process at the after-the-repair point, nothing else: **it is the cause.** With rr-c14 the checkpoint carries it
(format 5); `CheckpointAloneTest` (crossingBoard(6): a value no map gives put into `alone`, written, taken up
in a new context: equal; without the line that sets it, it fails with the value worked out again). The comments
of `Ripup.alone` and `Context.alone` said "the board does not change": the map does (via sites), corrected.

**06:40.** **mb-ck8 (rr-c14): SES THE SAME.** Killed 05:25 after round 20, 05:49 after repair round 2, 06:05
after the after-the-repair checkpoint; each part took up where the last stopped (b writes from repair round 1, c
from repair round 3, d none); 1217/1243, the SES byte for byte mb-ck5's. A checkpoint 520 to 522 MB, 3.7 to 4.0 s.
The scratch taken out (`rr.reset`, `rr.digest`, `Checkpoint.loadOwn`, `Digest`): **rr-c15**. Bench with rr-c15
against `day10/bench11`: 8 the same, RAM Selector Tree differs (the order fix in `Relax`) and is byte for byte
`bench-c12`'s; the same with a checkpoint every round. Suite with the slow tests: 368, none failing. Committed.
