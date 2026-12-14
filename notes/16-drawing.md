# T9, the drawing (from 2026-12-13)

The earlier work on the drawing is in `08-drawing.md` (to 2026-11-23). This file: from T9 becoming the current
phase (2026-12-13, the user: "Yes" after T8 closed).

### 2026-12-13, 21:30: where the open connections' traces broke a rule (the five seeds of `mb-n13-d0` to `d4`)

Price 10, the neck off, KiCad 21, 18, 15, 19, 17 open. Causes of what stays open in the router's own count, over
the five: CHANNEL 35, RULE 19 (22 %), CROSSING 17, VIA 12, WALLED 5. The 19 "broke a rule", by place:

- Q704-6 to U701-15 (MD6-L, seed 2) and Q404-6 to U401-15 (BUS-STROBE, seed 4): clearance 0.1149 where 0.251,
  the same distance at the same pair of parts on two seeds.
- x = 137.4 (LE_S4, RD_OE_S4, SB11 on F.Cu, SB8 on B.Cu; seeds 2 to 4): spacing 0.327 to 0.344 where 0.351.
- round U202, x 160 to 165 (DBG16, DBG13, FPGA-RETURN, FPGA-IO-PAUSE-L, FPGA-INT-STROBE): 0.266 to 0.344.
- MPU_3V3 (three), +1V8 (two), SB5 (two at one place), BUS_5V_PRESENT.

**A subset does not show it.** MD6-L with the eight nets within 3 mm of the place (`day13/t9/q704.nets`,
`RouteSome`, seeds 2 and 4, 150 s, 3.4 GB): no violation in any first drawing. The drawing goes wrong in the
crowd of the whole board only.

### 2026-12-13, 22:00 to 23:50: the redraw (`-Dwe.t9.redraw`, a test aid)

A run gone on from a checkpoint of a repair round (`--go-on-from DIR`) draws the routing as it stood there
again, says whether the drawing is the checkpoint's, lists its violations (kind, layer, place, distance/asked,
nets) and ends; `-Dwe.t9.redraw.out=FILE` writes the drawing (a line a wire; the vias and the ends of the ways
out); with `-Dwe.t1.split` each violation is classed (`plan.Cuts`: room, noroom, closed, exit). A drawing trial
acts only from the redraw on (`Relax.redrawTrials`), so what the run takes up stays the checkpoint's.
`day13/t9/redraw.sh NAME CKDIR [JAR] ["PROPS"]`; pictures `tools/redrawpic.py LINES X Y HALF OUT [LAYER]`
(REDRAW_LOG marks the violations).

On `mk3/A`'s repair round 1 (seed 0, one variant, the mainboard as mb-ck1): **about 235 s a run, 16 s of it the
drawing, 5.3 GB.** 54 violations, the same 54 every run; the drawing differs from the checkpoint's in 3 of 2457
wires by one point each (the checkpoint holds the state after the first drawing straightened the ends:
`Terminals.straighten`), so a trial is judged against the redraw, not the checkpoint's drawing.

The 54 by class (`Cuts`): **room 33, noroom 11, closed 7, exit 2, edge 1.** By place:

- **RN1404 and RN1405** (resistor networks, F.Cu, y = -99): two columns 1.0 mm apart, rows 0.3 mm apart;
  RAILS_GOOD passes down the gap between the columns, DBG12 leaves pad 1 down it, PROBE13 leaves pad 7 up it. The
  gap holds two traces (0.502 + 0.351 = 0.853 mm of 1.0), not three. No gate is over-full: the two that leave
  pads 1 and 7 take room beside the gate between those pads that no count sees (the "missing disc" of
  `08-drawing.md` 4.1). The same at RN1405, 5 mm on (identical distances 0.1276 and 0.0553). 13 violations.
- **U10 (EN_EXT, ILM_EXT, EXT_IN, F.Cu round 243.5, -55.5)**: 11, most "closed" (the grown copper either side
  overlaps).
- **The boundary of the ball array's area of local rules** (x = 162.5 on U202's side): two ways out end 0.5 mm
  apart 1 mm inside; their traces cross the boundary 0.4448 apart (enough inside, where 0.3335 is asked) and
  head out at 40 degrees, so just past it they are 0.4448 x cos 40 = 0.341 apart where 0.351 is asked (measured
  0.3426). The five seeds' small shortfalls at x = 137.4 and 160 to 162.5 are this case. About 8 here.
- EXT_5V against EXT_PRESENT (1.3 mm asked, 6), +5V against PROBE9 (3), +1V8_SENSE across +3V3 (3), the rest
  one or two a place, most short by 0.007 to 0.03 mm.

**Trial `-Dwe.t9.reach=MM`** (`Relax`: the rules a disc keeps are those within its radius and this much beyond,
so corners near the boundary take the outside rule): 54 -> **72 (0.25), 122 (0.5), 150 (1.0)** violations; room
33 -> 52 / 73 / 101, noroom 11 -> 12 / 37 / 37. The routing was settled on the narrower rule's room: widening the
drawing near the boundary takes room it does not have. Out, and taken out of the tree (2026-12-14, 01:40;
with it `Relax.redrawTrials`, which only it needed).

### 2026-12-14, 01:40 to 02:40: U10 (EN_EXT): the count and the drawing take EXT_IN at different widths

**How much the drawing costs, seed 0 (`mk3/A`, 24 open in the router's count):** one open has the cause RULE
(DBG12 at RN1404), and five more have on their way gaps "narrowed after a rule was broken there" (INHIBIT, SB3,
EN_EXT, CFG_FCS_B, DRV_EN_S5): about 6 of 24, a quarter, as T9's entry says. CHANNEL is 14.

**U10** (the TPS259470's VQFN, 0.45 mm pitch; 11 of the 54 violations, the cause of EN_EXT's open). Picture
`day13/t9/u10.png`. The redraw draws EN_EXT's trace from U10-1 straight across U10-5 (EXT_IN) and U10-6 (EXT_5V)
at 0.000 mm, and through the gap between U10-8 and U10-9 across ILM_EXT. Its way (`-Dwe.t9.redraw.net`, the new
listing of a net's gates) runs the other side: along nine gates from C52-2's GND plane via (241.7, -53.0) to the
tops of U10-6, U10-5 and U10-1 (y -54.2), each 1.3 to 2.3 mm long, capacity 4.4 to 5.4, load 3.14 (EN_EXT 1.0,
two EXT_IN traces 1.07 each). The discs the pull gets (`-Drr.wire`, scratch): the via's corners **2.25 mm**
(EN_EXT third from it, after the two EXT_IN traces), the pad tops 0.0005. A 2.25 mm disc on a 1.3 mm gate puts
the trace below the pad tops, through the pads.

EXT_IN is Power-5V (2.0 mm, 0.5 at least outside NECK_PWR), and U10-5, U10-6 are buried pads, so it is
narrowed round U10. **The count** takes a gate's rules at its two ends and middle (`Locals.View.gate`), all
inside the narrowing: EXT_IN counts narrow. **The drawing** takes a vertex's rules over the disc it keeps
(`placeWithin(vertex, far)`), which grows with the width it finds and so reaches the wide rule outside: EXT_IN is
kept at its width there.

**Trial `-Dwe.t9.keepAlong`** (the drawing's rules taken along the gate up to `far` from the vertex, where the
wires cross it, as the count does; rr-g4): EN_EXT is drawn above the pads, on its way, but 1.18 mm from EXT_IN
where 1.30 is asked (a rule between the two nets), and the redraw has **56 violations against 54** (closed 7 ->
3, room 33 -> 42; at U10 12 against 9). The gates do not hold the three traces at the widths and spacings the
rules ask: the count was wrong at U10, not the drawing alone. Out, taken out of the tree.

### 2026-12-14, 06:40: starting points for the drawing's experiments

The checkpoints are committed (139f219; the mainboard killed three times and gone on ends byte for byte as the run
not stopped, `15-checkpoints.md`). `day14/base`: the committed jar, the mainboard as the baseline runs (pairs on,
price 10 by default, `--portfolio 8 --workers 8 --heat 8`, `-Xmx16g`), seeds 0 and 1, checkpoints every 10 rounds;
kept per seed in `keep/repair_round_1/` each variant's checkpoint of routing 2 at its first repair round (the
negotiation ended, nothing drawn yet) and in `keep/after_the_repair/` the last. A change of the drawing can then be
tried from the end of each variant's negotiation (`--go-on-from DIR`, or the redraw aid `-Dwe.t9.redraw`) instead
of after an hour of routing. (Started 06:41; the first attempt, 06:36, sent the checkpoint lines to the time file
and was stopped at once.) These are also the committed jar's first two whole-board results (the order fix in
`Relax` changes the drawing).

**08:15.** `day14/base`: seed 0 **1221/1243** (1:38, 18.2 GB), seed 1 **1223/1243** (1:42, 18.1 GB); **each SES
byte for byte `mb-n13-d0`'s and `-d1`'s** (2026-12-12, price 10 by `-D`, the jar before the order fix in `Relax`
and the checkpoints): the committed jar routes the mainboard as before (KiCad 21 and 18 open, measured then). Kept:
the 8 variants' checkpoints at repair round 1 and after the repair, each seed (`s0/keep`, `s1/keep`, about 4 GB
each).

### 2026-12-14, 08:40 to 09:30: the missing discs begun; a fault of the pull instead (`RelaxKernel.inside`)

**The redraw on today's checkpoints** (`day14/t9/redraw.sh NAME GODIR [JAR] ["PROPS"]`: the mainboard as `day14/base`,
`--portfolio 8 --heat 8 --workers 1`, gone on from `day14/t9/go-s0`: routing 1's checkpoints after the repair and
routing 2's at repair round 1, links into `day14/base/s0`; routing 2's variant 0 draws again and the program ends;
about 340 s, 5.0 GB). `day13/t9/redraw.sh` with `--portfolio 1` refuses these checkpoints ("of another routing of the
run or of other maps": routing 2's maps follow routing 1's best of eight). Seed 0, variant 0: **55 violations** (room
39, noroom 8, closed 8). RN1404 of 2026-12-13 (`mk3/A`, the older jar) is not among them; the same place 5 mm on is:

**RAILS_GOOD at RN1405** (5 violations: across pad RN1405-3 at 0.000, crossing DBG16, against DBG18 and PROBE13).
Its way (`-Dwe.t9.redraw.net=RAILS_GOOD`) comes from its via at (171.486, -90.215) down the gap between RN1405's
two columns (gates 54894 to 54844, load 1 to 2, capacity 2.4) and out at the bottom; the drawing runs it west of
the left column, across pad 3, round DBG17's via and back into the gap. The scratch print of a wire's discs at each
pull (`-Dwe.t9.discs=W,...`, in `Relax.pull`, not to be committed as is): the first drawing is right (the string
goes down the gap); **the last pull of the first drawing, the one with the ends held, runs straight from the via to
a via 19 mm on**, every corner of the gap on its wrong side; the repair then gives the wire DBG17's and PROBE13's
vias as discs on the side that wrong trace has them, and the wrong way is kept.

**Why** (replayed outside the router, scratch `Replay`, from the print at full precision): a held pull starts the
string at the point where the wire leaves its via, which is the via's corner, and that corner is also its first
disc, radius 0, on the left. `RelaxKernel.inside` took two discs as one only on the same side; the start point has
none, so the second point stayed as a disc of the left string of its own, a run of no length. With it the left
string "has discs of its own" (`reach`: then a disc of the right string is in its way only where the string cuts
it), and the gap's corners (radius 0.0015) stopped it nowhere. Six discs show it: start, the same point on the left,
three corners of a column on the right, end: the string goes straight through the column (`[0, 1, 5]`); with the
mend round it (`[0, 2, 4, 5]`).

**The mend:** two points (radius 0) at one place are one point whatever their sides (`RelaxKernel.inside`). Test
`RelaxKernelTest.aSecondPointOnTheStartDoesNotLetTheStringPastTheOtherSide`; the suite 365 of 365. The redraw
(`day14/t9/in1`, jar `rr-in1`): **50 violations against 55**, the five of RAILS_GOOD gone, nothing new; one wire
drawn differently (and wire 505, which differs from the checkpoint's in both). A rare fault, then: one wire of 2452
on this variant.

**The rest, by place** (`in1`): the gross ones (distance near 0) are U10 (EN_EXT, 10, known), a cluster on B.Cu round
(132, -165.6) (7: SB3, SB6, SB7, LE_S4, MPU_JTAG_TCK, FPGA_PROGRAM_B), SD_DAT0_J across MPU_3V3 (3, the wide net of
T7), FPGA-INT-RQST-L across FPGA-INTER-IO-L (2), GNDADC (1); the rest short by 0.01 to 0.04.

**The B.Cu cluster is the repair's runaway disc** (`08-drawing.md` 8.4): five traces go round FPGA-INTER-IO-L's
via at 0.476 and each turns square in towards it on one line. LE_S4 (`dbg4`): its first drawing is right; the
repair then gives it a disc at (133.957, -164.331) of radius 3.284 on its left (`cutAll`: a spacing more for each
wire beyond on the gate), and in later rounds discs on both sides of that point (3.284 right, 3.986 left). The via
it keeps on its right is 3.502 from that centre, the two radii 3.760: no line passes between, and the pull goes
square across (`RelaxKernel.heading`, "one disc reaches into the other").

**Trial `-Dwe.t9.cutOpposite`** (`Relax.cut`, off: a disc the repair gives a wire is no larger than leaves room
between it and every disc the wire's trace touches on its other side; where that leaves the trace no room to move,
it is not given). With the mend (`day14/t9/opp1`, jar `rr-in2`): **44 violations against 50** (room 34, noroom 4,
closed 6); the B.Cu cluster 7 -> 2 (SB3/SB7 0.093, SB6/SB7 0.067 left), one spacing at MD8-L gone, nothing new;
7 wires drawn differently. Whether fewer violations in the first drawing carry to the end is the next measure (they
did not in November: `08-drawing.md` 9): the repair from repair round 1 onwards, each variant against its own end in
`day14/base` (the checkpoints of round 1 give the same settled state, so the eight variants are eight pairs a seed).
In the base run that part took 17 to 30 minutes a variant after round 1, and the run ended 24 minutes after the last.

### 2026-12-14, 10:00 to 11:00: what the cap left; the B.Cu cluster is a count fault

The rest of routing 2 from repair round 1, both seeds, with the mend and `cutOpposite` (`day14/t9/rest.sh rest1`,
jar `rr-rest1`, `--workers 4 -Xmx12g`) started 09:54 (the user: "Yes"); the redraws below beside it (the user: "I
think there's room").

**SB7 and SB6 at (132.3, -165.2)**, the two left of the B.Cu cluster (`dbg5`, `net6`): SB7's own discs are
FPGA-INTER-IO-L's via (130.892, -166.027), radius 1.880 on its right, and LE_S3's via (133.957, -164.331), 1.880 on
its left: it is fifth of nine traces between two vias 3.502 apart, which hold 2 x 0.476 + 8 x 0.351 = 3.760. Eight
fit. **No gate measures that gap**: SB7's gates there run from each via to a sleeping via site (131.411, -163.733)
and (132.640, -166.477) (`null` in the listing: 2.35 mm, capacity 5.84, load 5; 2.52 mm, 6.31, load 5); the
triangulation's diagonal between the two vias is the one between the two sleeping sites. The negotiation could
not see the gap, and the drawing has no line through it. LE_S4's runaway disc of 3.284 was centred on LE_S3's via:
the same gap. So `cutOpposite` moved the cluster's trouble off the inner traces, it did not find room: the
cluster is `noroom` by the drawing's measure (`Cuts` calls it room: its cuts go through the violation's place and
the corners within 1.5 mm, and the two vias are 1.6 mm and more away). The kind of `08-drawing.md` 4.3 ("a trace
takes room at a point that no gate counts"), here between two vias across a quad of two sleeping sites.

**The crossing at (103.0, -179.9)** (FPGA-INTER-IO-L across FPGA-INT-RQST-L, in every drawing since the base):
FPGA-INT-RQST-L (20559) goes round (105.447, -180.653) at 2.582 on its right; the repair gives FPGA-INTER-IO-L
(20859), whose trace starts at its via 2.9 mm off, a disc round the same point of the same radius 2.582, inserted
at place -1 (the foot was on its first run, from its start), so the two arcs lie on one another. Not followed
further yet.

### 2026-12-14, 11:00: how many violations lie at a gap no gate measures (`-Dwe.t1.splitPairs`)

`Cuts` (read only) with `-Dwe.t1.splitPairs=MM`: besides its cuts through the place, a cut between every two pieces
of copper within MM of it (the map's corners and routed vias; not a sleeping via site, which wires pass on both
sides of) whose line passes within 0.3 mm of the place; a violation over-full by such a cut also counts as `pair`.
The load is the drawn traces that cross the cut, as for the other cuts (a trace drawn off its way can add to it).
On the mend's drawing of seed 0 (`day14/t9/pairs1`, jar `rr-in3`, 4 mm; 452 s): **room 25, noroom 19, closed 6
against room 37, noroom 7, closed 6**; all 19 `noroom` are over-full by a pair cut. (The tags of the worst cut in
the listing cannot tell a pair from a corner: both are a number plus a vertex.) The 12 that moved:

- **Plain nets across a gap between two pieces of copper**: three of the B.Cu cluster (LE_S4, MPU_JTAG_TCK; the cut
  between the two vias: length 2.55, capacity 8.26, load 9 and 10; the other four of the cluster lie further than
  0.3 mm from that line, the same gap), CFG_CCLK / FPGA_MODE_SLAVE at (137.4, -143.9) (capacity 1.44, load 2),
  FPGA-C1-L / FPGA-TS4-L at (140.6, -154.5) (2.93 against 3.60), MD8-L / G-S4-2 at (149.8, -207.1) (1.38 against 2).
  With the cluster's other four, **about 10 of the 50**.
- **Wide nets** (Power, weight 2.42; EXT_IN, EN_EXT; MPU_3V3; MGTAVTT) at gaps of 0.001 to 0.6 mm beside their own
  end pads (R30-2, R36-2, C55-2, U1601-2, U10): over-full only with the trace counted at its full width, which it is
  not near a narrowed end; the width family (U10 above, T7), not this kind.

So the count's blind spot between two pieces of copper accounts for about a fifth of the first drawing's
violations on this variant, most of them in one place (the two vias); what stays `room` is 25, most of them short
by 0.001 to 0.04 mm, and the four crossings.

### 2026-12-14, 12:20: the rest of routing 2 with the kernel fix and the cap, seed 0 (`day14/t9/rest1`)

`rest.sh rest1 rr-rest1.jar "-Dwe.t9.cutOpposite=true"`: the mainboard as `day14/base` (pairs, portfolio 8, heat 8;
here workers 4 under -Xmx12g), gone on from each variant's repair round 1 checkpoint of routing 2 (`go-s0`). Seed 0:
1:39:57, 13.9 GB. Open per variant, against `day14/base/s0` (the same checkpoints, the committed jar):

| | v0 | v1 | v2 | v3 | v4 | v5 | v6 | v7 | sum | best |
|---|---|---|---|---|---|---|---|---|---|---|
| base | 27 | 32 | 20 | 25 | 20 | 37 | 28 | 30 | 219 | 20 |
| fix + cap | 27 | 32 | 20 | 25 | 21 | 32 | 25 | 29 | 211 | 20 |

The final 1222/1244 against 1221/1243 (22 open both). Four variants the same, three better (5, 3, 1), one worse by
1: -8 of 219, within what one seed's chaos gives, but paired from the same checkpoints. The fix alone (`kern1`, jar
`rr-in1`) runs beside seed 1, to tell the fix from the cap, which only moved a count fault.

### 2026-12-14, 12:20 to 12:50: the kernel fix on the bench; the crossing at (103.0, -179.9) (`-Dwe.t9.cutBeyond`)

**Bench** (`day14/t9/bench.sh`, jar `rr-in1`, one board at a time, against `day10/bench11`): six the same;
RAM Selector Tree, blinkSP1 and km11g-big differ, all still fully routed and clean: km11g-big 343 -> 323 vias,
length ratio 1.176 -> 1.179; blinkSP1 36 -> 35 vias, 1.272 -> 1.281; RAM Selector Tree the same counts. A change of
the drawing, to be judged over a perturbed set.

**The crossing.** A temporary print in `cut` (`dbg6`): FPGA-INTER-IO-L (wires 18856 and 20859, the same net, the
same way) comes 0.17 mm from 18891 at (103.22, -180.00), where 18891 bends round the corner C (105.447, -180.653)
at 2.231. The repair gives both wires a disc round C at 2.231 + 0.351 = 2.582. But FPGA-INT-RQST-L (20559) bends
round C at exactly 2.582: the count put it between 18891 and FPGA-INTER-IO-L, which has no disc of its own at C
(C is not a corner of its triangles: the missing disc). The repair laid the trace on top of the next wire, and the
two crossed. Its disc should be 2.582 + 0.351 = 2.933.

Trial `-Dwe.t9.cutBeyond` (`Relax.beyond`): such a disc is pushed past every other wire that bends round the same
corner where it would come within their spacing (a wire the count put beyond it stands further by its width and
is not reached). The disc centre is not always a corner of the map at the same coordinates; the nearest corner
gives the place for the local rules (a first try that required the same coordinates did nothing here, `beyond1`).
Seed 0, variant 0's first drawing (`beyond3`, jar `rr-in4c`, kernel fix on, 385 s): **49 against 50**, 24 wires
drawn otherwise. The crossing is gone (the disc is now 2.933), and on F.Cu also the four spacings at (144.3, -160.5);
on B.Cu the cluster between the two vias went (4) and 11 small spacings came elsewhere on B.Cu (0.006 to 0.134
short). Room 39, noroom 4, closed 6. The local fault is mended; the layer as a whole is reshuffled, as every disc
change of the repair did in November (08-drawing 8.4). Not run whole.

### 2026-12-14, 13:05: seed 1 of the fix with the cap; the cap judged

`rest1` seed 1: 1:30:50, 13.8 GB. Open per variant against `day14/base/s1`:

| | v0 | v1 | v2 | v3 | v4 | v5 | v6 | v7 | sum | best |
|---|---|---|---|---|---|---|---|---|---|---|
| base | 27 | 29 | 37 | 32 | 27 | 20 | 38 | 18 | 228 | 18 |
| fix + cap | 29 | 33 | 37 | 36 | 31 | 21 | 38 | 18 | 243 | 18 |

Both seeds: 447 -> 454, the best variant the same on each (20, 18): **no gain**. The cap moved a count fault and is
not worth more runs. Started 13:06: the fix alone on seed 1 (`kern1`, beside its seed 0) and the fix with
`cutBeyond` on seed 0 (`beyond`, jar `rr-in4c`).

### 2026-12-14, 14:06: the kernel fix alone, seed 0 (`kern1`)

Jar `rr-in1`, from `go-s0`: 1:45:08 (beside two other runs), 13.7 GB. Open per variant: 27, 32, 20, 25, 20, **26**,
28, 30 = **208** against base 219 (v5 37 -> 26, the other seven the same to the connection); with the cap (`rest1`)
211. The final best (v2, 20) the same: 1221/1243.
(The final SES differs from the base's at the same count; not looked into.)

### 2026-12-14, 14:44: the kernel fix alone, seed 1; the fix judged on the mainboard

`kern1` seed 1: 1:38:02, 13.8 GB. Open per variant: **30**, 29, 37, **37**, 27, 20, 38, 18 = **236** against base 228
(v0 27 -> 30, v3 32 -> 37, the other six the same); the final best (v7, 18) the same, the SES not.

| Seeds 0 + 1, summed over the variants | open | best per seed |
|---|---|---|
| base (`day14/base`) | 447 | 20, 18 |
| the kernel fix | 444 | 20, 18 |
| the fix and `cutOpposite` | 454 | 20, 18 |

The fix moves three variants of sixteen, by +3, +5 and -11: the drawing is cleaner where the fault was (5 violations
of seed 0's first drawing), and what the rest of the routing makes of it is chance. **Neutral on the mainboard.**
It is a fault mended (a string past the discs that should hold it), so it is kept on its merits if the perturbed
bench set does not lose; that set is owed.

### 2026-12-14, 14:50: `cutBeyond` on seed 0 (`beyond`)

Jar `rr-in4c` (the kernel fix with it), from `go-s0`: 1:44:27, 13.8 GB. Open per variant: 27, 32, 20, 25, 20, **39**,
28, 30 = **221** against base 219 and the fix alone 208; v5 again the only variant that moved (37, 26 with the fix,
39 with both). Although variant 0's first drawing was drawn otherwise on 24 wires, it ended the same to the
connection. **No gain; not run on more seeds.** The crossing it mends is real, but two violations of fifty do not
carry to the end.
