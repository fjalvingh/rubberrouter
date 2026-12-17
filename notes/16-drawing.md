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

### 2026-12-14, 22:28: the perturbed bench for the kernel fix started (`day14/pt/run.sh`, on pere)

The fix in `RelaxKernel.inside` (0ca681a) changes the routing, so it is judged over the perturbed bench (81 runs).
`rr-fix.jar` is HEAD b13826b; `rr-ctl.jar` is the same jar with `RelaxKernel.class` of 0ca681a^, the only class
that differs. `build/perturb/P-ctl` started 22:28 at 2 jobs of 6 GB (the user works until about 23:15);
`P-fix` starts at 23:15 with jobs by the memory then available (at most 6). Then `--compare P-ctl P-fix`. The old
control `N-def` (2026-12-07, chatelet) is too old to compare against.

### 2026-12-14, 22:40: why no gate measures the gap between the two vias (reading only)

The gap of the B.Cu cluster (11:00 above): two routed vias 3.5 mm apart, and between them the diagonal of their
quad runs between two **sleeping** sites. How that comes about, from the code:

- A routed via is a site made active when its plan is committed (`Context` commit: `Sites.create`, `setNet`), and
  then `Sites.legalise` flips the edges facing it until they are Delaunay. Plain Delaunay: a diagonal between two
  sleeping sites wins whenever the in-circle test says so, whatever lies at the quad's other two corners.
- A via ripped up is put to sleep and deleted (`Context`, `Sites.delete`), and **stays asleep** when the delete
  is refused: a trace ends on it, `planDelete` finds no fill, or a wire that passes the polygon twice would cross a
  new edge twice. A sleeping site takes no room (wires pass it on both sides) but it is a vertex of the map: its
  spokes stand where the gate between the copper on either side would be.
- So the count measures the gap in two halves through the sleeping site (spokes of 5.84 and 6.31, load 5 each),
  while the copper on either side leaves 8.26 for 9 to 10 traces. `Cuts` with `t1.splitPairs` sees it because it
  cuts between copper and leaves sleeping sites out.

Two ways to measure it, not built: (a) when a via is laid, its legalise also flips a diagonal between two
sleeping vertices whose far corner is copper (a quad that is convex, `flip`'s own refusals kept), so that a via
has a gate to every piece of copper it sees across sleeping sites; (b) fewer sleeping sites: delete them again
later (after each rip-up round), when the wire that stopped it may have moved. First owed: the ceiling, by a tool
on a checkpoint (the sleeping sites left, and the gaps between copper they hide that are over-full).

### 2026-12-14, 22:45 to 23:05: the sleeping sites counted (`day14/t9/sleep.sh`, jar `rr-sleep`)

**Its `pair` figures are wrong; corrected at 23:50 below** (a pair cut counted the violation's own wires whether or not
they crossed it).

`Cuts` with `t1.splitPairs` now also says of a violation over-full by a cut between two pieces of copper whether
that cut crosses a sleeping site's spoke (`pair-asleep`: the map measures the gap in pieces through the site) or
joins two corners a gate already joins (`pair-gate`), and counts the sleeping sites of each layer. **A fault of the
tool mended on the way**: a pair cut was told from a corner cut by its tag (2000 + a corner against 1000 + a
corner), which on the mainboard (over 1000 corners) mixed them; it is told by its own field now. (The 11:00 count
of `pair` held all the same: 19 of 19 `noroom` again on seed 0.)

The redraw of routing 2's variant 0 from `go-s0` / `go-s1` (repair round 1, the first drawing; 270 and 300 s, 5 GB):

| Seed | Violations | room | noroom | of them pair | pair-asleep | pair-gate | sleeping sites F.Cu / B.Cu |
|---|---|---|---|---|---|---|---|
| 0 | 50 | 25 | 19 | 19 | 3 | 15 | 73 / 101 |
| 1 | 116 | 54 | 53 | 53 | 2 | 30 | 77 / 118 |

(The inner layers, planes, hold 0 to 1.) **The gap hidden by sleeping sites is 3 of 50 and 2 of 116**: the B.Cu
cluster of seed 0 and little else. Neither way of 22:40 is worth building for that. Most `noroom` violations are
over-full by a cut whose two corners a gate joins: on seed 0 the wide nets beside their own end pads (Power at
R30-2, R36-2, C55-2, U1601-2; EXT_IN at U10: load 2.42 or 3.14 in gaps of 0.001 to 0.15 mm, the width family),
and gaps of 0.1 to 0.7 mm between two pads holding two traces where 1.3 to 1.6 fit (MD8-L / G-S4-2, FPGA-C1-L /
SB2, CFG_CCLK / FPGA_MODE_SLAVE, at C44-2). For those the gate is there: either the count gives it more room
than the cut does, or the drawing takes a trace across it that the count does not put through it. Next: for each
such cut, the gate's own capacity and load beside the cut's.

### 2026-12-14, 23:39: the perturbed bench for the kernel fix: neutral (`P-ctl` against `P-fix`)

`P-ctl` (2 jobs, 22:28 to 23:03, 2098 s) and `P-fix` (6 jobs, 23:15 to 23:39, 1397 s; the census redraws beside
it). **Every board leaves as many open on every one of its nine perturbations** (more / same / fewer 0 / 9 / 0
throughout; ulx3s's bench copy 384 open as ever, blinkSP1 0 to 1), no violation in either set. Vias and copper
moved on three boards: RAM Selector Tree (vias B-A 0, -9 to 6), km11g-big (-3, -36 to 22; copper 0.06 %, -8.49
to 5.70), km11g-small (0, -1 to 4). The wall times are not comparable (2 jobs against 6, and other runs beside the
second). With the mainboard's 444 against 447: **the mend stays** (it is in the code since 0ca681a). The first
perturbed sets on pere: `build/perturb/P-fix` is the control of the code as it stands (b13826b) from now on.

### 2026-12-14, 23:20 to 23:50: the pair cuts corrected (`sleep2.sh`, `sleep3.sh`; jars `rr-sleep2`, `rr-sleep3`)

`sleep2` printed beside each over-full pair cut the gate between the same two corners: where there is one, its
load is 0 and it holds no wire, while the cut counted two traces. **`Cuts` counts the violation's own wires on
every cut**, which is right for a cut through the violation's place and wrong for a pair cut, which only passes
within 0.3 mm of it. A pair cut now counts only the wires that cross it (`sleep3`). The first drawing of variant
0 (seed 0 343 s, seed 1 261 s, under 6 GB, beside `P-fix`):

| Seed | Violations | room | noroom | of them pair | pair-asleep | pair-gate |
|---|---|---|---|---|---|---|
| 0 | 50 | 33 | 11 | 7 | 0 | 4 |
| 1 | 116 | 86 | 21 | 17 | 0 | 0 |

So the 11:00 count ("about 10 of the 50" at a gap no gate measures, all 19 `noroom` over-full by a pair cut) and
the 22:45 table were made up in part by that rule. **Corrected:**

- **Sleeping sites hide no over-full gap** in either seed. The B.Cu cluster of seed 0 is over-full by the cuts
  through the place (load 9 and 10 against 8.26), not by the cut between the two vias.
- **`noroom` is a fifth to a quarter** (11 of 50, 21 of 116). Seed 0: the wide nets beside their own end pads (6:
  U10, U1601-2, C44-2, C55-2; load 2.42 or 3.14, the width family), the cluster (3), one gate the count itself left
  over-full (cap 1.57, load 3.02, at via15268). Seed 1: RN1403 (3 and 4 traces where 2.5 and 3.6 fit: the
  RN1404 kind), U1601-2 and C44-2 and C55-2 again, and some ten gaps of 0.2 to 0.35 mm between two pieces of
  copper holding 2 traces where 1.73 to 1.99 fit (pair cuts with no gate; a shortfall of a tenth of a trace or
  less).
- **Three quarters have room by every cut** (33 of 50, 86 of 116): the drawing's own faults, short by 0.001 to
  0.2 mm.

The two ways of 22:40 (a via's gate across sleeping sites, deleting sleeping sites later) are not to be built.
`Cuts` keeps the two tags and the gate beside an over-full pair cut (a tool, off).

### 2026-12-15, 04:20: the mainboard baseline of HEAD on pere, five seeds (`night15/night.sh`; the user: the machine until 08:30)

Jar `night15/rr.jar` = `day14/pt/rr-fix.jar` (HEAD b13826b, with the kernel fix), as `day14/base` (pairs on, price
10, `--portfolio 8 --workers 8 --heat 8`, `-Xmx16g`), seeds 0 to 4, two at a time (seed 4 alone), checkpoints every
10 rounds; kept per seed: routing 2's at repair round 1 and after the repair (`sN/keep/`), routing 1's in `sN/ck/`
(56 GB in all). Figures by `tools/mbeval.sh`, KiCad by `tools/kicad_check.sh` (zones filled):

| Seed | Routed | Open per variant | Sum | KiCad open (signals + planes) | Wall (two at a time) | RSS |
|---|---|---|---|---|---|---|
| 0 | 1221 / 1243 | 27 31 24 25 20 31 28 30 | 216 | 21 | 1:28:21 | 18.0 GB |
| 1 | 1223 / 1243 | 23 29 38 38 33 20 38 18 | 237 | 19 | 1:30:05 | 18.1 GB |
| 2 | 1228 / 1243 | 17 23 13 27 20 27 27 22 | 176 | 14 | 1:45:08 | 17.9 GB |
| 3 | 1223 / 1244 | 30 26 19 27 26 34 31 39 | 232 | 18 + 1 | 1:43:14 | 18.1 GB |
| 4 | 1224 / 1244 | 27 29 18 34 19 27 40 26 | 220 | 17 + 1 | 1:12:17 (alone) | 18.1 GB |

**KiCad 18.2 open on average** (17.8 in signal nets), against 18.0 of `mb-n13-d0`…`d4` (rr-o5, chatelet, the same
settings: 21, 18, 15, 19, 17); the per-variant sum 216.2 on average. No KiCad error but the open; the nine pairs
laid on every seed, coupled 94 % (95 % median), skew at most 0.76 mm. Seeds 0 and 1 against `day14/base` (139f219,
no kernel fix): 216 and 237 against 219 and 228. **This is the mainboard's control from now on** (`night15/sN`).

**The bench timed on pere** (`night15/quiet`, one board at a time after the mainboard, `--workers 4 --portfolio 8`,
quiet: load 3 to 4.6): ALU 9.4 s, Micromouse2026PCB 2.1, RAM Selector Tree 141.7, Word of RAM 2.0, blinkSP1 4.4,
km11g-big 114.8, km11g-small 31.0, omnibone-bareboard 1.75, ulx3s 50.7 (wall); 7 SES compared with `P-fix`'s
unperturbed runs, all the same (RAM Selector Tree and Word of RAM have none there under that name).

### 2026-12-15, 12:00 to 12:30: the repair, stage by stage (night15, 40 variants)

The stage lines of `night15/s0`…`s4` (`stats.race[].stages` in the JSON; scratch `t9r/stages.py`), mean over the
40 variants of routing 2:

| Stage | open | violations |
|---|---|---|
| settled (the negotiation's end, legal) | 23.0 | |
| drawn (the first drawing) | 23.0 | 71.5 |
| repaired 1 | 28.9 | 18.1 |
| the last repair round | 30.5 | 1.1 |
| dropped (where a violation was left: 20 of 40) | 33.7 | 0 |
| refined | 27.7 | 0 |
| finished | 26.9 | 0 |

**The repair opens about 7.5 a variant** (6 in its first round, which clears three quarters of the violations);
the refine after it (the whole settle, `Ripup.settle`, with what broke a rule held) wins back about 3, so the
drawing and its repair cost about 4 a variant net (23.0 settled against 26.9). A repair round is: the gates of
the violations narrowed (`penalise`), 5 rounds of negotiation (which go back to the best, mostly the round's
start), `tryLegalise`, then **`Ripup.legalise` alone**: rip until no gate is over-full and fill. The settle that
follows the first negotiation (refine, untangle, vias planned again, rescue) is not done in a repair round; the
first negotiation ends at 39 open over-full and its settle takes that to 20 legal.

**The repair's time**: 7 to 32 minutes a variant (seeds 0 and 1, from the mtimes of the kept checkpoints of repair
round 1 and after the repair), a fifth to a third of a variant's 85 minutes. 224 repair rounds in all, **49 of them
after the last change of their variant's open and violation counts** (e.g. seed 0 v0: 29 open, 1 violation from
round 4 to 8). Equal counts are not an equal routing (seed 0 v4 goes 29/1, 29/1, 29/8, 29/1, 29/0), so stopping on
them would change results; a time question, not taken further now.

(Seed 2 v5 and seed 4 v5 are the same in every stage: 19/105, 26/29, 26/23, 27/3, 27/1, 28 dropped, 27. Variant 5
may not take the seed; not followed.)

**Trial `-Dwe.t9.repSettle`** (`Router.repSettle`, off; jar `day15/t9/rr-repsettle.jar`): a repair round ends with
`Ripup.settle(ctx, Set.of(), true)` in place of the legalise, so what the round rips is placed again where there
is room before it is drawn. Not tried before (`tried.md`: the order, the blockers, the best round, more rounds,
withdrawal; none ended a round with the settle). Ceiling: the 4 a variant between settled and finished; the
refine already wins back 3 of the 7.5. To be run from each variant's repair round 1 checkpoint (`day15/t9/rest.sh
NAME JAR "PROPS" SEEDS`, go-on directories `day15/t9/go-sN` linking into `night15/sN`, `--workers 4 -Xmx12g`;
`day14`'s like run took 1:40 and 13.9 GB a seed), against night15's ends.

**13:13**: `rest.sh repsettle rr-repsettle.jar "-Dwe.t9.repSettle=true" 0 1` started (the user: "Yes"), seeds 0
then 1, one at a time.

### 2026-12-15, 15:19 and 17:16: the trial `repSettle` on seeds 0 and 1: 37 fewer open a seed, KiCad 15 and 15

`day15/t9/repsettle/s0`, `s1` (`rest.sh`, `--workers 4 -Xmx12g`, one at a time, from night15's checkpoints at
repair round 1; the stages before it are night15's, settled and drawn the same). Against night15:

| Seed | Open per variant (night15) | Sum | Open per variant (trial) | Sum | Best | KiCad open | Wall | RSS |
|---|---|---|---|---|---|---|---|---|
| 0 | 27 31 24 25 20 31 28 30 | 216 | 16 24 15 21 23 20 19 20 | 158 | 20 to 15 | 21 to **15** (14 nets) | 2:06:16 | 13.8 GB |
| 1 | 23 29 38 38 33 20 38 18 | 237 | 18 14 32 20 21 16 25 20 | 166 | 18 to 14 | 19 to **15** (14 nets) | 1:57:00 | 13.8 GB |

**Better in 14 of 16 variants** (seed 0 v4 20 to 23, seed 1 v7 18 to 20), the sum 453 to 324 (-8.1 a variant,
about five times the ±25 a seed of the mainboard's noise). Below the settled count too (sums 191 and 201 settled,
158 and 166 finished): the ceiling written above (the 4 between settled and finished) was wrong, each repair round's
settle works as a further round of improvement. KiCad (`tools/kicad_check.sh`, zones filled): no error but the
open, the nine pairs as in night15 (coupled 94 %, skew at most 0.76 mm, 18 vias); dangling tracks and vias 5/13
and 4/9 against 7/16 and 7/12. Vias 50 fewer a variant (919 to 955 against 906 to 1041), copper alike.

The rounds: every variant now uses all 8 (night15: 2 to 8, 5.3 on average), the violations at the last round 1 to 32 (night15 0 to 8), so the drop has more to do (open at the drop
15 to 34 against 30 to 44 where night15 dropped) and the refine then wins it back. Round 1 already lower: open 14 to
31 against 18 to 41, but more violations (16 to 147 against 6 to 77).

**Time not judged**: night15 ran two seeds at once at `--workers 8`, the trial one at a time at `--workers 4`
from the checkpoint; the variants' `seconds` are not comparable either. A control from the same checkpoints with
the switch off at the trial's settings is owed (it also shows that night15's ends come back from the checkpoint).

**17:55**: seeds 2 and 3 started side by side (the user: "two seeds in parallel now, the rest when they finish or
when I tell the night starts"); to follow: seed 4, the control (the same jar without the switch, seeds 0 and 1 from
the checkpoints, at the trial's settings) and the perturbed bench with the switch.
**19:04**: a change of plans (the user): the machine is restarted after seeds 2 and 3 (to bring chatelet back),
so seed 4, the control and the perturbed bench are not started tonight; they stay owed (`state.md`).
**19:53**: seeds 2 and 3 stopped unfinished at the user's word (the restart could not wait for their end, about
20:15); `repsettle/s2`, `s3` hold nothing usable. Owed: seeds 2 to 4 again (from `go-s2`…`go-s4`, about 2 h a seed
at `--workers 4`), the control and the perturbed bench.
**20:01** (after the restart): seeds 2 and 3 started again side by side (the user: "Run both seeds in parallel"),
the stopped directories kept as `repsettle/s2-stopped`, `s3-stopped`; about 2 h, 28 GB together. (The first start
failed at once: `rest.sh` changes to the repository, so its JAR must be a full path; started again at 20:03.)
**20:08 to 20:13, chatelet** (back after the restart, reached by its address; the user: all of chatelet may be used,
night and day): the same `day15/t9` laid out there (jar, `rest.sh`, `go-s0`, `go-s1`, `go-s4` copied as files; the
mainboard DSN, the bench boards and the JDK byte for byte pere's). Seed 4 of the trial from about 20:08 (`repsettle/s4`
there). `chatelet.sh` from 20:13: the perturbed bench with the trial jar, switch off (`build/perturb/P-rs0`) and on
(`P-rs`), 5 jobs of 6 GB; then the control, seeds 0 and 1 with the switch off side by side (`day15/t9/control`).
The control's time is chatelet's: compare it with seed 4's there, not with seeds 0 and 1 of pere.

### 2026-12-15, 22:23 and 22:27: the trial `repSettle` on seeds 2 and 3 (pere, side by side)

`day15/t9/repsettle/s2`, `s3` (`rest.sh`, `--workers 4 -Xmx12g`, both at once): 2:21:01 and 2:24:30, 13.8 and
13.9 GB. Against night15, with seeds 0 and 1 for the whole:

| Seed | Open per variant (night15) | Sum | Open per variant (trial) | Sum | Better / worse | Best | KiCad open |
|---|---|---|---|---|---|---|---|
| 0 | 27 31 24 25 20 31 28 30 | 216 | 16 24 15 21 23 20 19 20 | 158 | 7 / 1 | 20 to 15 | 21 to 15 |
| 1 | 23 29 38 38 33 20 38 18 | 237 | 18 14 32 20 21 16 25 20 | 166 | 7 / 1 | 18 to 14 | 19 to 15 |
| 2 | 17 23 13 27 20 27 27 22 | 176 | 19 22 13 20 17 15 18 23 | 147 | 5 / 2 | 13 to 13 | 14 to **14** (13 nets) |
| 3 | 30 26 19 27 26 34 31 39 | 232 | 22 22 17 20 18 34 22 25 | 180 | 7 / 0 | 19 to 17 | 19 to **17** (15 nets) |

Four seeds: the sum 861 to 651 (-6.6 a variant), better in 26 of 32 variants, worse in 4; KiCad 18.25 to 15.25 open
on average, never worse. Seed 2, night15's best seed, gains least (its best variant, v2, ends the same 13). KiCad
on 2 and 3: no error but the open (warnings: a copper sliver on 2, dangling tracks / vias 2/13 and 5/6); the
nine pairs as before (coupled 94 %, skew at most 0.76 mm, 18 vias). Seed 4 runs on chatelet.

### 2026-12-15, 20:13 to 21:16: the perturbed bench with `repSettle` (chatelet): no board worse, fewer vias

`chatelet.sh`, 5 jobs of 6 GB beside seed 4: `build/perturb/P-rs0` (the trial jar, switch off; 1635 s) and `P-rs`
(on; 2135 s), both copied back to pere. **`P-rs0` is `P-fix` byte for byte (81 of 81 SES)**: the trial jar with the
switch off is the code of b13826b, and chatelet routes as pere does. `P-rs0` against `P-rs`: every board as many
open on every run or fewer (blinkSP1 complete on all nine, one run had 1 open), no violation; vias fewer on
km11g-big (median 326 to 281, -53 a run, every run fewer), km11g-small (228 to 213) and RAM Selector Tree (72 to
65), the others the same; ulx3s's bench copy 205 of 590 as ever. km11g-small's connection count moves with its
plane groups (249 to 246), open 0 either way. Time (the runs' seconds summed by board, chatelet, 5 jobs): km11g-big
x1.39, km11g-small x1.33, ulx3s x1.21, RAM Selector Tree x1.17, the small boards about the same; the set x1.31.

### 2026-12-15, 23:41: the night on pere (the user: the machine until 2026-12-16 18:00)

`night16/night.sh`, the trial jar (`night16/rr.jar` = `day15/t9/rr-repsettle.jar`), switch off against on, each
pair side by side so both share the load: PCBWorld (`pw/n16-off`, `n16-on`, 6 jobs each, `night16/pw2.sh`: a copy
of `pw.sh` for the `rr` package, with `JOPTS` for the switch and without the time cap), ulx3s (`--workers 4`,
6 GB), Glasgow at the defaults (no pairs, seed 0, `--workers 8 --heat 8`, 20 GB), CPArti (`--workers 8`, 12 GB);
then the mainboard seed 4 from the start, on, alone, at night15's settings with checkpoints (`mb-on-s4`): its
time against night15's s4 (alone, 1:12:17), and its SES against chatelet's seed 4 gone on from the checkpoint
(the same routing expected, byte for byte). One line a board in `night16/results.txt`. Estimate: done by about 05:00.

### 2026-12-15, 23:07: the control (chatelet): night15 again, byte for byte

`day15/t9/control/s0`, `s1` (the trial jar, switch off, from night15's checkpoints at repair round 1, side by
side beside seed 4 and the bench's end; copied to pere): **both SES byte for byte night15's**, every variant's
open, vias and copper the same (27 31 24 25 20 31 28 30 and 23 29 38 38 33 20 38 18). So a run gone on from a
repair checkpoint ends as the run not stopped, on the other machine too, and the trial's gain is the switch's
alone. Wall 1:50:45 and 1:36:15, 13.8 GB: chatelet's, under load, not comparable with the trial's on pere; the
switch's time comes from `night16/mb-on-s4` against night15's s4.

**23:42, chatelet's queue** (`night16/chatelet.sh` there): when seed 4 has ended, Glasgow with pairs (as
`glasgow-n14-t0`: `pairs`, `pairs.loose`, `pairs.stop=false`), switch off against on, seed 0, `--workers 8
--heat 8`, 20 GB each, side by side (`night16/glasgow-p-off`, `-p-on` there).

### 2026-12-15, 23:44: seed 4 of the trial (chatelet): five seeds, KiCad 18.2 to 14.8 open

`day15/t9/repsettle/s4` (chatelet, from `go-s4`, 3:35:26 under the load of the bench and the control, 13.9 GB;
copied to pere): open per variant 32 29 14 24 16 15 26 16 = 172 against night15's 27 29 18 34 19 27 40 26 = 220,
better in 6, worse in 1 (v0 27 to 32); best 18 to 14. **KiCad 18 to 13 open** (13 nets), no error; dangling
tracks / vias 4/12; the pairs as before (coupled 94 %).

**The five seeds together:** the per-variant sum 1081 to 823 (-6.5 a variant), better in 32 of 40 variants, worse
in 5; **KiCad 18.2 to 14.8 open** (21, 19, 14, 19, 18 to 15, 15, 14, 17, 13), never worse on a seed, no error.

### 2026-12-16, 01:30: the night's first boards, `repSettle` off against on

`night16/results.txt` (pere) and `night16/chatelet/` (chatelet's Glasgow with pairs, copied to pere). KiCad's open
with the zones filled:

| Board | Per-variant sum off → on | KiCad open off → on | Time off → on |
|---|---|---|---|
| PCBWorld (109 boards) | — | 2 → 2 (DRC the same on all 109, no error) | 324 → 330 s (summed) |
| ulx3s (`boards-large`) | 26 → 25 | 1 → 2 | 13:07 → 13:32 |
| Glasgow, the defaults (seed 0) | 87 → 47 (better in 6, worse in 1) | 5 → 3 | 1:11:32 → 1:29:51 |
| Glasgow with pairs (chatelet, seed 0) | 171 → 142 (better in 7, the same in 1) | 17 → 13 | 1:35:50 → 1:41:05 |

PCBWorld: 103 of 109 SES the same but for the path in their first two lines; the other six (0074, 0144, 0203,
0260, 0316, 0344) differ and are as complete. ulx3s: the same open GP23 at C44 both ways (the router's one open);
the second with the switch on is +3V3, a track at (143.9, 99.8) and a via at (146.2, 104.2) on two islands of
the +3V3 fill, which the router's estimate of the fill held joined; starved thermals (GND) 36 to 43. Glasgow at the
defaults: vias 1122 to 1101; the pairs (routed as loose nets) coupled 10 to 24 %. Glasgow with pairs: the pairs
laid alone first are the same (A2, USB lines identical), coupled 68 to 65 % of the length, the median by pair
66 % both, skew most 41.9 to 13.2 mm (A4, routed loose with the run failed, now both halves routed); vias 1100 to
1081; 18 GB each, side by side.

**01:32, chatelet's second seeds** (`night16/chatelet2.sh` there): Glasgow at the defaults, seed 1, off against on,
side by side (20 GB each); beside them, one at a time, ulx3s seeds 1 and 2 off and on (6 GB), as ulx3s was the one
board one open worse.

### 2026-12-16, 03:31: CPArti, and the second seeds (chatelet)

| Board | Per-variant sum off → on | KiCad open off → on | Time off → on |
|---|---|---|---|
| CPArti (pere, seed 0) | 556 → 540 (better in 6, the same in 2) | 61 → 61 | 47:03 → 58:13 |
| Glasgow at the defaults, seed 1 (chatelet) | 73 → 54 (better in 6, worse in 1) | 6 → 4 | 1:26:06 → 1:47:05 |
| ulx3s, seed 1 (chatelet; the first heat complete, 4 variants) | 9 → 9 | 2 → 2 | 10:29 → 11:57 |
| ulx3s, seed 2 (chatelet) | 25 → 20 | 2 → 2 | 42:21 → 52:58 |

KiCad's open on ulx3s by net: seed 0 GP23 / GP23, +3V3; seed 1 GND, +3V3 / GND, +3V3; seed 2 GND, LED5 / AUDIO_L3,
+3V3. **A plane net split by the fill is ulx3s's own spread, with the switch off as well** (seed 1 off has the
+3V3 one); the router routes every connection on seed 1 and leaves one on 0 and 2, both ways. So ulx3s over three
seeds: KiCad 1, 2, 2 to 2, 2, 2, the router's open the same. Glasgow at the defaults over two seeds: 5, 6 to 3, 4.
The time grows about x1.2 to x1.25 on the large boards (CPArti x1.24, Glasgow x1.26 and x1.24, ulx3s x1.03 to x1.25).

### 2026-12-16, 03:59: the mainboard seed 4 from the start with `repSettle`: not the trial's seed 4

`night16/mb-on-s4` (pere, alone, night15's settings): open per variant 18 17 26 27 24 15 31 32 = **190** against
night15's 27 29 18 34 19 27 40 26 = 220 (better in 5, worse in 3: v2 18 to 26, v4 19 to 24, v7 26 to 32); best 18
to 15; **KiCad 16 open** (15 nets) against 18, no error. Vias 900 to 987 against 934 to 1005. **1:30:40 against
1:12:17 (x1.25)**, 18.1 GB both.

**Not byte for byte the trial's seed 4** (172, KiCad 13), as expected wrongly in the night's plan: routing 1 (the
pairs laid alone) has repair rounds of its own, and the switch acts there too; the trial went on from night15's
routing 2, so its routing 1 was night15's. The pairs differ a little (531 against 533 mm a net, skew at most 0.56
against 0.76 mm; coupled 94 %, 18 vias both). So the trial's five seeds measure the switch in routing 2's repair
with all before it held (paired, little noise); a default is to be judged from the start, where one seed's chaos
(about ±25 the sum) is as large as the gain seen here (-30).

**04:00, seeds 0 to 3 from the start** (`night16/mb2.sh SEED...`, the switch on, night15's settings, two side by
side as night15 ran them): 0 and 1 on pere (night15: 1:28:21 and 1:30:05 two at once), 2 and 3 on chatelet (times
not comparable). Against night15's s0 to s3 (216, 237, 176, 232).

### 2026-12-16, 06:27: the mainboard from the start with `repSettle`, five seeds: KiCad 18.2 to 14.2 open

`night16/mb-on-s0`, `s1`, `s4` (pere), `night16/chatelet/mb-on-s2`, `s3` (chatelet, copied to pere):

| Seed | Open per variant (switch on, from the start) | Sum (night15 → on) | Best | KiCad open (night15 → on) | Wall (night15 → on) |
|---|---|---|---|---|---|
| 0 | 21 23 16 28 11 28 39 17 | 216 → 183 | 20 → 11 | 21 → **11** | 1:28:21 → 2:20:07 (pere, two at once) |
| 1 | 15 22 22 18 21 31 29 20 | 237 → 178 | 18 → 15 | 19 → **16** | 1:30:05 → 2:15:40 (pere, two at once) |
| 2 | 20 25 24 26 15 28 19 21 | 176 → 178 | 13 → 15 | 14 → **15** | (chatelet) 2:23:23 |
| 3 | 14 16 30 16 19 13 12 13 | 232 → 133 | 19 → 12 | 19 → **13** | (chatelet) 2:25:32 |
| 4 | 18 17 26 27 24 15 31 32 | 220 → 190 | 18 → 15 | 18 → **16** | 1:12:17 → 1:30:40 (pere, alone) |
| All | | **1081 → 862** | | **mean 18.2 → 14.2** | |

**Better in 28 of 40 variants, worse in 12** (the trial from night15's routing 2: 32 and 5); the sum -5.5 a variant
(the trial -6.5). KiCad better on four seeds, one worse on seed 2 (night15's best seed, as in the trial, where it
was equal); no error but the open and seed 3's one starved thermal at J2-3 (GND), which night15's seeds 2 and 3
had too. The pairs the same on all five (531 mm a net, coupled 94 %, skew at most 0.56 mm, 18 vias: routing 1 is
the same on every seed, as before); dangling tracks / vias 4 to 6 / 8 to 15. 18.1 GB each, as night15.

**The time on pere: x1.25 alone (seed 4), x1.59 and x1.51 two at once (seeds 0, 1)**, the two at once on the same
machine with the same settings as night15's. The repair rounds: every variant now uses all 8 (night15 5.3 on
average, `15:19` above), and the settle is heavier than the legalise. The bench's x1.31 and the large boards' x1.2
to x1.25 (each pair side by side) are the like figure; the mainboard two at once pays most.

### 2026-12-16, 07:00: `repSettle` the default (the user: "Yes, make it default")

`Router.repSettle`: on unless `--fast` (as `repLegal=try`: the `--fast` decision of 2026-12-01 leaves the slow
optimizations out); `-Dwe.t9.repSettle=false` goes back. The docs: the switch's row, `docs/switches/index.md`,
`new/`, its explanation with the boards' figures; `routing-explained` (the repair's step and its table per stage)
and `architecture`.

The stages per variant over the five seeds from the start (the last settle before the drawing on; averages of 40
variants, as the night15 table, which this way gives the same 23.0 / 23.0, 71.5 / 28.9, 18.1 / 30.5, 1.1 / 27.0):
settled 26.6, first drawing 26.6 open and 72.4 rules broken, after the first repair round 23.0 and 38.9, after the
last 19.8 and 6.4, finished 21.6. **The settle before the drawing ends 3.6 higher** than night15's (26.6 against
23.0), though the switch acts only in the repair: it acts in routing 1's repair too (the pairs laid alone), whose
pairs differ a little, and routing 2 starts from them; what that chaos weighs is not measured (the trial's five
seeds, routing 1 held, ended 823 against 862 from the start). The repair then goes down from the drawing (26.6 to
19.8) where night15's went up (23.0 to 30.5).

### 2026-12-16, 08:30: the meander picture (the user: it shows the meander shorting over itself); done 10:45

The picture on `docs/using/pairs/` (and `docs/switches/routing/`), `sw-meander-round.svg` / `-square.svg`, is of
2026-12-06 (8748b4d), before `PairTune` kept a bump off the wire's own other stretches (`ownStretch`, 2af6767,
2026-12-09): its first bump lies on its own lead-in. A check (`selffold.py SES [NET...]`, scratch, in
`build/eval-2026-11-17/day16-meander/` once copied there): no fold in any meander of the current runs
(mainboard five seeds, Glasgow, ulx3s, CPArti, PCBWorld, the bench); it found the old picture's. Two folds of
plain traces on the bench, not meanders: omnibone-bareboard GND (every run, as in `P-fix`, older) and km11g-small
`g1.575` /I16_1 (`P-rs` only). **To do**: draw the round and square meanders again (`meanderpic.py SES PAIR OUT`,
P red, N amber, other nets grey, 1 mm bar) from `day16-meander/round.ses` and `square.ses` (the nine pairs alone,
`RouteSome`, the current jar, `-Dwe.pairs.tune.round=true/false`; runs started 08:31, lost if the desktop restart
of 08:50 ended them: rerun), replace both SVGs, captions as before; `tools/docs-check.sh`. Tests after
`repSettle` the default: 366, all passing. Nothing committed yet.

### 2026-12-15, 13:20 to 14:00: why seed 2's variant 5 is seed 4's

The seed reaches the routing in one place only: the global selection's random generator (`Select`, `new
Rng(ctx.seed)`, with `ctx.seed` = seed + variant: the restarts' random picks and the order each pass visits the
connections in). The pairs laid alone first are the same on all five seeds (their report lines identical). The
selection often ends at the same pick from different seeds: the committed counts (open, over, key) of night15's
routing 2 repeat for weight 1.0 at selection seeds 0 and 3, 1 and 7, 4 (variants 0 and 4 of seeds 4 and 0: seed +
variant alike), and for weight 2.0 (variant 5) at 5, 7 and 9. Most of those then part in the first negotiation
round (equal counts, not an equal routing; or the price growth differs); **seed 2's and seed 4's variant 5 do not
part at all** (the same 88 stage lines, 27 open, copper 30133.624, 934 vias). So 1 of the 40 variant runs of a
five-seed set is a repeat: no fault, and too small to change a baseline's figures; noted for when a seed set's
spread is read (variant 5 is less varied by the seed than the others).

### 2026-12-16, 10:45: the meander pictures drawn again

`day16-meander/run.sh round true` and `square false` (the nine pairs alone, `RouteSome`, `-Dwe.pairs.only=true`,
seed 0, jar of the working tree with pairs on by default; 59 min each, 5.3 GB, side by side; the first try at
08:55 without `pairs.only` routed the board's plane vias after the pairs and was stopped at 46 min, see
`11-pairs.md`). MPU_PCIE_CLK tuned to skew 0.000, coupled 94 %. `meanderpic.py` (now with an optional centre)
draws both at the round one's place (141.848, -110.887, 4 x 3.26 mm): round two bumps, square one; `selffold.py`
on both sessions: 53 wires, 0 folds. They replace `docs/switches/routing/sw-meander-round.svg` and `-square.svg`
(PNGs in `day16-meander/pics/`); the pairs page's caption no longer calls it a sketch.

### 2026-12-16, 09:00 to 16:00: the mainboard baseline again on chatelet, with checkpoints

`day16-ck/run.sh` on chatelet (the jar of 0c107d7, repSettle the default; pairs on, `--portfolio 8 --workers 8
--heat 8`, `-Xmx16g`, two at a time; `--checkpoints --checkpoint-every 10`, routing 2's checkpoints at repair round 1
and after the repair kept per variant in `sN/keep/`). Seeds 0 to 4: 1230, 1226, 1226, 1229, 1226 of 1243; KiCad 11,
16, 15, 13, 16 open (14.2); 2:34, 2:27, 2:26, 2:27 two at a time, 1:54 alone; about 18 GB each. **All five SES byte
for byte night16's `mb-on-sN`** (the checkpoints change nothing). Kept: about 7 GB a seed on chatelet (229 GB
free): the starting points for repair experiments (T9's item 4).
