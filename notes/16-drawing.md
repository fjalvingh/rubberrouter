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

### 2026-12-17, 19:37 to 20:20: the repair again, with `repSettle`; the narrowed gates' room refused for one broken rule (`giveBack.rest`)

The stages of the new baseline (`day17/mb4-s0` to `-s4`, chatelet; mean over the 40 variants of routing 2, open / rules broken): settled 21.2, first
drawing 21.2 / 80, after repair 1 19.4 / 39, 3 17.7 / 17, 5 17.0 / 19, the last 16.8 / 11 (median 8), dropped 22.4 (37 variants),
refined 19.9, finished 19.4. **The repair itself gains now (21.2 to 16.8); the drop costs 5.4 a variant and the refine wins 2.5 back.**
Finished minus the last round's open is about 1.5 + 0.12 a broken rule. Ending each variant at its best round by that measure would give
18.8 against 19.4: small (and `bestRepair` is out, `tried.md`). In the variants that win a seed the loss is about 1 or none: less than one a seed in KiCad's count.
**The narrowed gates get no room back on the mainboard**: the drawing after `Router.giveBack` broke a rule in 39 of 40 variants, in 32 of
them one rule, and all gates stayed narrow. ulx3s: never refused (6 runs); Glasgow 6 of 16 variants; the bench km11g-small one of 4. Of the 59
connections open in the five kept variants 4 are EN_EXT at U10 and some 4 more have narrowed gaps only: about one a seed besides EN_EXT.

**Trial `-Dwe.giveBack.rest`** (off; `Router.narrowedAt`, up to 5 tries; test): only the narrowed gates on the traces of the broken rules stay narrow.
Seed 0 from `day16-ck`'s checkpoints after the repair (copied to pere, `day17/gb/go-s0`; `gb/rest.sh`, the four pair switches of 12-17 off
as then, `we.asDrawn` on; `rr-gb.jar`; 36 min at 4 workers, 13.6 GB): the same up to the give-back. Every variant's second drawing clean (1 or 2 kept, 23 to 54 given back). Open
21 23 16 28 11 28 39 17 (183) to 21 **22** 16 **23** 11 **27** 39 **14** (173); the kept variant 11, KiCad 11 as before, the same connections.
`asDrawn`: the state drawn again as it stands is clean in every variant, so it is the given room that breaks the rule.
**Where: the same place in all eight**, (201.673, -137.050) on F.Cu in seven, its like 15 mm on, (216.673, -137.050), in the eighth: the wide trace
from R29-1 (R35-1) bends round the corner of R30-2 (R36-2, GND), 0.4905 where 0.501 is asked, 0.0105 short: a trace beside fixed copper, which the drawing's
repair has no answer to without `t9.cutCopper`. Whether that mends it at the source is not tried yet.

20:31: the bench with `giveBack.rest` (`day17/bench-gb.sh`, `rr-gb2.jar`, pere): off **and on**, all nine boards byte for byte `bench/def`. On, the switch acts in one
variant (km11g-small's 2: two gates given back, one kept), which ends with the same vias and copper. 20:31: `day17/gb/night.sh` started (the user: "Sure"): seed 0 with
`cutCopper` alone, then seeds 1 to 4 with `giveBack.rest`, from `day16-ck`'s checkpoints after the repair, one at a time.

### 2026-12-17, 22:25: leftovers round the BGAs (the user, looking at the new pictures); trial `we.tidy`

The user: "around the BGAs there are some traces that leave from a BGA pad just outside it, and then end without being connected ...
There are also strange routing choices made around those endings ... the neck goes straight up, then curves right and almost back
before hitting the pair's wider trace ... we should have a cleanup pass for things like this." Their place: PCIE_MPU_TX at U1-B8 and -A8.
Counted in the sessions (scratch `Dang.java`, `Hook.java`, kept in `day17/pics/`), mainboard `mb4-s0..s4`, ulx3s `u4-s1`:

- **Loose trace ends**: 6, 4, 8, 4, 6 on the mainboard, 1 on ulx3s; the bench boards none (what the tool lists there are teardrop
  outlines a hair outside their pad). Of `mb4-s1`'s four: LED7 and LED12 are ways out of balls whose connection is open (kept on purpose,
  2026-11-23), DBG19 a teardrop outline, **PCIE_MPU_TX_P at B8 a real leftover**; ulx3s: SRCLKN at Y12. Cause: `Router` kept whatever was laid at a ball
  as soon as the *ball* was in use (e315589, 2026-11-11); `cutBones` then saw no route on the stub and drew it whole.
- **Dog-bone vias with traces on one layer only**: 8, 13, 16, 15, 11 (some at open connections); ulx3s 3.
- **Hooks at the end of a way out**: at U1 in `mb4-s1` A8, B4, B1, B22, AA21, Y21; ulx3s A2, B19, W18, Y2. The way out is a fixed pad; the trace is pulled taut only as
  far as its end. (ulx3s's B16 is another thing: a pair's own lead drawn out, over and back, `pairs.outward`; not touched by this.)

**`-Dwe.tidy`** (off; `Options.tidy`, `realize.Tidy`, `Router.idleVias`, `Router.pullHooks`, `PairNets.pullLeads`): the three put right when drawn, before the corners are
rounded; at a pair before its last check and its tuning. Tests: `TidyTest`, `RouterTest.theLeftoversRoundABallArrayAreTidied` (8 x 8 BGA, nets to the far
side: 17 hooks pulled, idle vias 1 to 0, loose ends 2 to 0, copper 1262.8 to 1256.2 mm, clean, all routed).
The checks queued behind the evening runs (`day17/tidy.sh`) were cancelled at 22:51: the user wants the list complete first (below). Not run yet: the bench, the test suite, a whole board.

### 2026-12-17, 22:59: the evening runs (`day17/gb/night.out`): `giveBack.rest` gains on every seed

From `day16-ck`'s checkpoints after the repair, against the same runs' ends. Open over the eight variants, and KiCad's count:

| Run | Open, sum | KiCad |
|---|---|---|
| seed 0, `giveBack.rest` (afternoon) | 183 to 173 | 11 to 11 |
| seed 0, `cutCopper` alone | 183 to 171 | 11 to 11 |
| seed 1, `giveBack.rest` | 178 to 164 | 16 to 15 |
| seed 2, `giveBack.rest` | 178 to 160 | 15 to 14 |
| seed 3, `giveBack.rest` | 133 to 125 | 13 to 12 |
| seed 4, `giveBack.rest` | 190 to 179 | 16 to 14 |

No variant of the 40 is worse, no violation in any session. `cutCopper` alone: the give-back refused in one variant of eight (all eight without), no variant worse.
25 to 34 min a seed, 13.8 GB. The two together are not tried.

### 2026-12-17, 22:50 to 23:07: how "finished" a board looks (the user's list; T35)

On `mb4-s1` (scratch `Vias`, `More`, `Peep`, `Corner`, in `day17/pics/`):

- **Large vias on balls** (the user, at H6): four, 0.6 / 0.3 mm, on M4, H6, Y20 (+3V3) and L11 (+1V0). Each ball has its own dog-bone; the via belongs to a capacitor on the back
  (C1531, C1530, C1537, C1508) and stands on the ball only because the two are one net: `Fanout` keeps clear of other nets' pads, and of its own net's holes, not of its own net's pads.
  In all 68 vias overlap a pad of their own net: 25 at capacitors, 23 at resistor networks, 19 at ICs (one a thermal pad, 4 the balls), 1 at a resistor.
- **Balls without a connection** have no dog-bone and no trace (0 vias, 0 traces). Unused dog-bones of connected balls: `we.tidy`.
- **A dog-bone whose trace comes up again within 8 mm**: 21 cases, 15 of them could go straight on the ball's layer (GNDADC, MGTAVCC, FPGA_MODE_SLAVE: ball to ball, 1.0 to 1.4 mm). Estimated each by itself.
- **Straight pieces the rules allow** (not the pairs): up to 4 mm long 155, 38 mm in all, 34 of them over 0.3 mm; looking up to 25 mm ahead 71 detours of 0.5 mm or more, 92 mm, the largest 5.0 (FPGA-INT-STROBE).
  Of 37.8 m of copper: it is for looks, not length. Two connections on one trunk count twice.
- **Sharp corners** inside a trace: 61 over 45 degrees, 19 over 80; where two pieces of a trace meet at the BGA 12 more (the corners there are never rounded: each piece is rounded by itself).


### 2026-12-17, 23:15 to 2026-12-18, 00:10: the peephole pass on a finished board (T35; `realize.Peephole`, `bench.PeepholeRun`)

The user: "I want to focus on that peephole pass first, because with the tool you mention we can get that finished quickly ... The via overlap
thing should be next. ... it looks that you could actually move most of them out of the pad without moving other traces or vias."

**The tool**: `java -cp JAR to.etc.rr.bench.PeepholeRun board.dsn run.json run.ses out.ses` (`-Dwe.peephole.say=true` says why a layer change or a via stays).
It takes the traces and vias of one `DumpRoute` (the JSON, the widths from the session), prepares the board as the router does (`Cli.prepare` with the run's
arguments, `Router.neck`, `Router.ends`), runs `Peephole.tidy`, makes the teardrops again and writes a session; the pairs' nets go through as they were.
Scratch of the night in `build/eval-2026-11-17/day18/peep/` (`run.sh`, `all.sh` with KiCad's check, `draw.sh`, `Movable.java`, `Kinks.java`, `Short.java`, the pictures in `pic/`).

**The pass** (`Peephole.tidy`): the traces become runs (copper two connections share once, cut at pads, vias and branches, pieces of one trace joined), then
(1) ends that lead nowhere and vias with copper on one layer left out (not of open nets, nor of nets with a pour); (2) a run between two vias laid on the layer
its ends are on, the vias left out; (3) vias off the pads of their own net; (4) any stretch up to 25 mm replaced by a straight piece that fits and is shorter;
(5) corners rounded (`Smooth`), now across what were joints; (6) the plane nets counted (`Planes.count`), and where one has come apart the runs that did it
found by halves and put back. Everything new keeps the rules exactly (no tolerance: KiCad reports 0.001 mm).

**What went wrong on the way, and is mended** (each found by KiCad's check or the session's own measure):

- The tool read the board with `Dsn.readDsn` alone: no net classes' vias (0.45 taken for 0.6 and 0.8), edge 0.2 for 0.3: 239 clearance and 30 edge errors.
  The same fault was in tonight's first count of movable vias, counted again (the same figure).
- Widths: a necked trace is drawn at `drawnIn` (0.165), not `widthIn` (0.170); a capped trace (`Rules.cappedIn`) keeps its cap; a straight piece across the border of two
  areas has two widths; the corner's steps under 0.01 mm took the net's 2.0 mm.
- **A trace pulled straight can part a plane**: ulx3s's +3V3 (another net's trace cut its fill on B.Cu), the mainboard's /power/EXT_5V (its own trace no longer
  overlapped its pour). Hence step 6.
- **Two flaws of the estimate found by it, not mended in the router** (they would change routes): `Planes.count` draws every trace at its net's full width, also where it
  is drawn narrower (the pass's call, with `only`, uses the drawn widths); and a pour that reaches fewer than two pads of its net is dropped when the DSN is read
  (taken for a teardrop): now kept apart as `Board.loosePours`, which only the pass counts. /power/EXT_5V at U10-6 (a pad the router reports as unreachable on every run)
  was joined in `mb4-s1` by its trace overlapping that pour by chance; three of `day17`'s earlier KiCad checks have it open.

**Result**, `mb4-s1` and ulx3s `u4-s1` (`rr-peep.jar`, logs `r16-*.log`):

| | mainboard before | after | ulx3s before | after |
|---|---|---|---|---|
| KiCad open | 11 | 11 | 3 | 3 |
| KiCad errors, clearance and edge | 0 | 0 | 8, 46 (the board's own) | 8, 46 |
| KiCad dangling: tracks, vias | 3, 13 | 3, 2 | 1, 3 | 0, 1 |
| Vias | 1857 | 1843 | 532 | 530 |
| Ends that led nowhere left out | | 3 (2.1 mm) | | 1 (0.8 mm) |
| Runs laid on their ends' layer | | 3 (GNDADC twice, BUS_5V) | | 0 |
| Straight pieces; shorter | | 780; 140 mm | | 316; 46 mm |
| Runs put back for a plane | | 2 | | 1 |
| Vias on a pad of their net; moved off | 68 | 46 | 22 | 7 |
| Turns within 0.2 mm, outside pads: over 45, 60, 75 degrees | 23, 23, 22 | 20, 15, 6 | 26, 0, 0 | 0, 0, 0 |
| Time of the pass | | 87 s | | 20 s |

The session's own measure is OK before and after on both (gaps at the rule, no crossing, widths as ruled); ulx3s's starved thermals 44 to 45.
The three dangling tracks left on the mainboard are ways out of open connections (LED7, LED12, PCIE_MPU_TX_P's pair), kept on purpose.

**The user's question, measured** (`Movable.java`, each via by itself, all else as it is, a place within 2 mm off every pad of the net with room for the via and a
straight piece to each trace and pad it joined): mainboard 48 of 68 (capacitors 10 of 25, resistor networks 20 of 23, ICs 18 of 19 with all four balls, by 0.15 to 0.35 mm
there; the middle move 0.65 mm), ulx3s 7 of 22 (most are the BGA's own dog-bone vias under capacitors on the back). The pass moves 46 and 7, in turn, within 1.5 mm,
none parting a net or a plane. Those that stay: no place (dog-bone vias in the 1 mm grid under a capacitor's pad), one a thermal pad (left on purpose).

**Open points for the user**: (a) at C27, C36, C32 (+5V) the via moved off the pad lands beside the pad's own via: one via would do (the trace to the pad, the via left
out), not built; (b) how far a via may go (1.5 mm now; `Fanout` itself reaches 2 mm from a pad); (c) the layer step lays only 3 runs: of 384 runs between two vias
where that would spare a via, the rest have no room there as they lie or straight (the 15 counted on 2026-12-17 came from a scratch tool that, I think, also read the board
  without the project's rules: not checked); (d) the pass is
in the tool only: it is not yet part of the router's drawing (where it would come after `Exact` and before the teardrops, with `we.tidy`'s three steps folded into it),
has no tests of its own, and has not been run on the bench boards.

### 2026-12-18, 00:14 to 08:30: the pass in the router's drawing, its tests, its speed (the user: "You have the machine till 8:30")

The user, of the first before/after picture: "The first one's top part does not seem changed?" It was not: what shows at the top of the mainboard's BGA is on
pair nets (PCIE_MPU_TX at U1-A8/B8), which the pass leaves alone, and the tool does not run `we.tidy`'s steps inside the router. Hence tonight: the pass into the router.

**In the router** (`to.etc.rr.PeepholePass`, called from `Router.routeBoard(Board, Args)`, the outermost, so once, after `PairsFirst` or the plain route, under
`options.tidy` and not on a stopped run). The wires of pair nets stay as they are with their ids, widths and teardrops; every other wire goes to the pass and comes
back as its runs under new wire ids above the old; teardrops are made again (none for a capped trace or a stub, `PeepholePass.stub`); `stats.vias`, `stats.copper`
and the planes' count follow. New switch **`-Dwe.tidy.pass=false`**: `we.tidy` without the last pass (to tell the two apart, and for tonight's mainboard seeds,
which the tool tidies afterwards so that KiCad compares before and after on one routing). `RoutingResult.redrawn` makes the new result; `summary()` keeps the
`wirePads` of wires that have polylines.

- **The board the pass gets**: the real pads, the vias apart. The routing's other "pads" (a dog-bone's stub end, the end of a way out, a via it did not use in the end)
  were first left out altogether, and `RouterTest.theLeftoversRoundABallArrayAreTidied` failed (`wire 1233 to U1-23~: 0.0`): a trace pulled straight through the place
  kept for a ball's way out. They are obstacles of their net now (jar p11); the test passes (196 s).
- **A checkpoint of a run without `we.tidy` cannot be gone on from with it** (`IllegalStateException: ... is of another routing of the run or of other maps`: the pairs are
  drawn differently), and a `PairsFirst` routing cannot be gone on from at all. So no mainboard trial from `day16-ck` or `day17/gb/go-sN`: the seeds run whole.

**Tests**: `realize.PeepholeTest`, 13 (a detour pulled straight; clear of a pad; two traces keep their distance; a dead end left out; the end of an open net stays; a
one-layer via left out; a run between two vias laid on its ends' layer, and kept with its vias where it does not fit; a via on a pad moved off; a via in a large pad
stays; nets to leave alone; a trace of its own width; not through a pour it would cut). `PeepholePassTest` (slow, 88 s): blinkSP1 routed without and with `tidy` by
`Router.routeBoard`: all routed, no violation, the session measured clean, not more vias, not more copper, every wire with net and layer, every via among the board's pads.

**Speed.** The first in-router jar (p1) spent on RAM Selector Tree 163.5 s of 413 in the pass, ALU 33 s, km11g-big 26 s: each clearance test measured against whole
long traces. In turn, each checked on `mb4-s1` and `u4-s1` by the tool:

| Step | Exact? | Mainboard, ulx3s |
|---|---|---|
| Long runs indexed in chunks of 8 segments (`CHUNK`); a plain-arithmetic test before the exact one (`within`) | byte-identical (p3 = r16) | ALU's pass 29 s to 10 s |
| The last blocker tried first (`overLast`); the pads near a via looked up once (`padsBy`); `Locals.none` for a piece far from every rule area | byte-identical | little |
| Round 2 of the straightening skips a run nothing changed near | byte-identical | |
| **Sparse search** in `pull`: ends tried from the farthest down, each 1.15 times nearer (`NEARER`), the first that fits taken on stop by stop | not: 718 pieces, 138.9 mm (dense 780, 140.1); the visible turns the same | mainboard 87 s to 32 s, ulx3s 20 s to 14 s |

`NEARER` 1.4 lost 12 % of the length won (125.3 mm) and was refused. With jar p8 the bench's passes: RAM Selector Tree 8.7 s, km11g-small 5.3, ulx3s 3.3,
km11g-big 3.0, ALU 2.4, the rest under 1 s. What is left on the mainboard is `Drc.pieces` (`Locals.split`, JTS against the rule areas) inside the BGA's area, and
the three counts of the planes (about 3 s each).

**Tried and taken out: one via for two** ("join": a via on a pad left out where another via of its net stands beside it; open point (a) of the last entry). It merged
15 vias on the mainboard and 13 on ulx3s, nearly all of plane nets (GND, +3V3, +5V, +1V0, +1V1): the plane vias and dog-bones of neighbouring pads and balls, each
wanted. C27's two +5V vias are two plane vias of one pad, on purpose; both stay, moved off the pad (`pic/c27.png`). Code removed (jar p10).

**Corners.** `Smooth` keeps a little beyond each clearance (`SLACK`) and takes a round pad for its polygon, so a corner between two pieces the pass laid at the limit
gets no arc. New last step `soften`: a corner over 30 degrees (`SHARP`) left sharp is tried again with the pass's own exact measure, arcs down to 0.05 mm of each leg
(`ARC_LEAST`). Mainboard `mb4-s1`, turns within 0.2 mm outside pads over 30, 45, 60, 75 degrees: before 185, 23, 23, 22; pass without `soften` 147, 20, 15, 6; with it
151, 14, 2, 2 (ulx3s 42/26/0/0, 26/0/0/0, 25/0/0/0); `pic/k2.png`, `k2b.png` (BREAK-CYCLE-L, an 81 degree spike beside a via, round now). The line the pass prints
counted `Smooth`'s arcs for runs it does not change (pairs); it counts the corners of 12 degrees and more of its own runs now: mainboard 466 rounded, 113 left;
ulx3s 136 rounded, 387 left (nearly all between 12 and 30 degrees; not looked into).

**Left as they are, seen tonight:**
- The sharpest turn left on the mainboard, LED15 at (161.75, 143.06), 165 degrees: a fold of 0.06 mm (east, back west, on) at a corner of a **narrowed** trace (0.165 mm
  past the BGA's area to its via). Narrowed traces (a width of their own that is no cap, 80 of 3454 on the mainboard) are held as they are by the pass; the fold is
  the router's. With T7 (the narrow runs) open, not touched.
- FPGA-INT-STROBE and six more at y = 192.40 (the edge connector's ways out): a 53 to 75 degree corner where the way out meets the route, a short piece beside it
  leaving no leg for an arc (`pic/k3b.png`).

**The memory** (01:01): 11 GB available and swap at 6 of 7 GB, with two mainboards starting, ulx3s, the pairs stage, a Gradle test and the tool running, beside an
`ollama` server of the user's (3.8 to 8.6 GB, since 00:44). I stopped my pairs stage and ulx3s stream, three minutes in, and queued them one at a time at 6 GB
(`day18/slot.sh`); nothing of the user's was touched. From then: two mainboards, one 6 GB run, small tools.

**The top of the BGA, answered** (`day18/slot.sh`, the mainboard's pairs stage alone, `-Dwe.pairs.only=true`, seed 1, jar p10; `pic/top2.png`): with the tidying off
the loose way out of U1-B8 up the left channel and the hook of U1-A8's way out are there (1035.5 s, 9 of 9 pairs laid); with `-Dwe.tidy=true` both are gone, each
ball's neck running straight to its side of the pair (1116.3 s, 9 of 9). The line `0 hooks at ways out pulled straight` is printed all the same: what is done at a
pair's end is not counted there (`PairNets.pullLeads`); the line says so now (jar p14, the only change after p13).

**ulx3s whole with the tidying in the router** (`day18/ult-s0..2`, jar p12, `-Dwe.tidy=true`, 4 workers, 6 GB, beside two mainboards; baseline `day17/u4-s0..2`):

| Seed | KiCad open | Dangling tracks, vias | Starved thermals | The pass |
|---|---|---|---|---|
| 0 | 4 (4) | 1, 0 (1, 2) | 43 (42) | 6 of 22 vias off a pad, 303 pieces, 46.1 mm, 11 runs put back for a plane, 44.5 s |
| 1 | 3 (3) | 0, 0 (1, 3) | 45 (44) | 7 of 22, 268 pieces, 39.6 mm, 1 put back, 22.7 s |
| 2 | 8 (8) | 3, 0 (4, 2) | 38 (37) | 7 of 22, 416 pieces, 60.4 mm, 50 put back, 30.8 s |

(the baseline in brackets). Clearance 8, edge 46, shorting 4, mask bridge 199 as the board's own on every run; the session's measure OK on all three (smallest gaps
as the baseline's to 0.0001 mm). The same connections open, no dangling via left, one starved thermal more each. On `u4-s1` by the tool it is
U8's pad 10 (GND, F.Cu, at 177.78, 97.81; `pic/th1.png`; KiCad: "min spoke count 2; actual 1"): the pad's own traces from its stitching via were pulled straight to
the pad's middle and now come in across its neighbour and its right side, where I take one of the fill's two spokes to have been; that is read off the picture,
not checked against KiCad's fill. The pad is joined by its trace as before; not mended. The times are under load and say nothing.

**The mainboard whole with `-Dwe.tidy=true -Dwe.tidy.pass=false`** (`day18/mbt-sN`, `mb.sh`: heat 8, 8 workers, 16 GB, two at a time beside the smaller runs, so 2:53
to 2:57 a run where two alone took 2:20), then the pass by the tool with jar p13 (`tidied.sh`: `mbt-sN/tidied.ses`, `tidied.log`, KiCad in `tidied_check.out`), so
that KiCad compares before and after the pass on one routing. Baseline `day17/mb4-sN`: KiCad open 11, 11, 12, 13, 14; per variant 152, 140, 145, 159, 192.

| Seed | Routed | Per variant | KiCad open: run, after the pass (baseline) | KiCad errors | Dangling tracks, vias: run, after | The pass |
|---|---|---|---|---|---|---|
| 0 | 1231 / 1243 | 144 | 11, 11 (11) | none, none | 4, 3; 4, 2 | 1 one-layer via out, 3 runs laid over (3 vias), 47 of 68 vias off a pad, 959 pieces, 202.5 mm, 510 corners rounded, 119 left, 37.9 s |
| 1 | 1231 / 1243 | 142 | 11, 11 (11) | none, none | 4, 3; 4, 2 | 1, 3 (3), 46 of 68, 958 pieces, 201.4 mm, 509 rounded, 120 left, 38.6 s |
| 2 | 1228 / 1243 | 150 | 14, 14 (12) | none, none | 4, 1; 4, 0 | 1, 6 (6), 44 of 68, 849 pieces, 181.9 mm, 467 rounded, 116 left, 27.4 s |
| 3 | 1230 / 1244 | 157 | 11, 11 (13) | none, none | 0, 3; 0, 3 | 0, 3 (4), 53 of 68, 785 pieces, 147.2 mm, 473 rounded, 121 left, 1 run as it was, 23.1 s |
| 4, the pass inside the router (jar p13, `-Dwe.tidy=true`) | 1231 / 1243 | 145 | 11 (14) | none | 4, 2 | 1, 5 (6), 46 of 68, 1040 pieces, 216.7 mm, 567 rounded, 129 left, 36.3 s |

The session's measure after the pass: trace-pad 0.1501, trace-trace 0.1501 (seed 2: 0.1500; rule 0.15), via-via 0.1568, no crossing, widths as ruled, on each.
**Seed 2 (06:15) has 14 open in KiCad where its baseline has 12**, 14 before the pass and 14 after it: the pass changes nothing there; the two more are the
routing's with the inner tidying on (routed 1228, the baseline's five 1228 to 1230; per variant 150 against 145). One seed; with seeds 0 and 1 the same as
their baselines that is inside what a seed moves, and it is the reason the figure is read over all five.
**Seed 3 (06:23, 2:30 with seed 2 beside it for most of it) has 11 where its baseline has 13.** Four seeds: 11, 11, 14, 11 against 11, 11, 12, 13, the mean 11.75
both ways; per variant 144, 142, 150, 157 against 152, 140, 145, 159 (148.3 against 149.0). So the inner tidying neither costs nor gains connections, and the
last pass leaves KiCad's open count as it finds it on every one.
**Seed 4 (06:15 to 08:21, 2:06, the last 1:35 alone on the machine), the one whole mainboard through `PeepholePass` in the router: 11 open where its baseline
has 14**, no error, the session's measure OK (trace-pad 0.1501, trace-trace 0.1501), per variant 145 against 192. **Five seeds: KiCad 11, 11, 14, 11, 11
(11.6) against 11, 11, 12, 13, 14 (12.2); per variant 147.6 against 157.6.** Read as: not worse; the difference is inside what the seeds move.
Seed 3's "1 run as it was": a run whose rounding by `Smooth` would have broken a clearance by the pass's own measure while the run as it lay did not; it
stays as it lay (`round()`), as meant.

**06:28, the time left given to `we.giveBack.rest`'s owed runs** (jar p13, the tidying off; 34 GB free beside seed 4): the bench with it on against
`bench/off13` (`bench1.sh`, `bench/gb13`), and ulx3s whole, seeds 0 to 2 (`ul.sh`, `ulg-sN`; baseline `day17/u4-sN`: KiCad 4, 3, 8).
06:46, **the bench with `giveBack.rest` on: all nine sessions byte for byte as with it off** (`bench-gb13.out`), so on these boards it changes nothing that is
drawn (the times under load: km11g-big 477 s against 419).
07:25, **ulx3s whole with `giveBack.rest` on, seeds 0 to 2: each session byte for byte `day17/u4-sN`** (KiCad 4, 3, 8 open; 25 to 32 minutes beside the
mainboard). So the switch does nothing on ulx3s either: no gate is kept narrow at the end there for a rule broken elsewhere. That leaves the mainboard as
the only board it moves (from the checkpoints, five seeds, fewer open on each), and whole mainboard runs as what is owed. It also shows jar p13 with the
tidying off drawing ulx3s whole as the baseline's jar did.
At U1-A8/B8 neither run has the loose way out or the hook (`pic/top-s0.png`; `pic/top-s1.png`: `mb4-s1` beside `mbt-s1` tidied, the picture for the user).
Seen in `mbt-s1` under the BGA on B.Cu at (144.6, 140.4), before and after the pass alike (`pic/bl-s1.png`): two traces of one net that run into each other
side by side for 1 mm, a sliver between them. No rule is broken; drawing two branches of a net as one where they lie together would be a step of its own.

**The bench with jar p13** (`day18/after.sh`, one board at a time beside the mainboards): with the tidying **off** all nine byte for byte as `day17/bench/def`
(`bench/off13`).
With it **on** (`bench/on13`) every board routed as with it off and every session measured OK:

| Board | Routed | Straight pieces, mm shorter | Corners rounded, left | The pass |
|---|---|---|---|---|
| km11g-big | 396/396 | 124, 17.5 | 75, 29 | 3.2 s of 419 |
| blinkSP1 | 58/58 | 28, 6.8 | 11, 9 | 0.6 s of 9 |
| ALU | 409/409 | 150, 59.0 | 48, 14 | 2.5 s of 19 |
| RAM Selector Tree | 400/400 | 378, 124.3 | 79, 28 | 5.6 s of 278 |
| km11g-small | 242/242 | 46, 7.6 | 27, 12 | 5.0 s of 80 |
| Word of RAM | 85/85 | 0, 0.0 | 0, 0 | 0.4 s of 3 |
| ulx3s (the bench's part) | 219/607 | 57, 9.1 | 19, 3 | 3.1 s of 291 |
| Micromouse2026PCB | 69/69 | 4, 0.2 | 1, 0 | 0.5 s of 3 |
| omnibone-bareboard | 33/33 | 32, 2.4 | 36, 1 | 0.2 s of 3 |

**The tests** (`./gradlew -q test --rerun -Pforks=2`, 03:57 to 04:07, the tree as jar p13): 396, none failed (383 before tonight and `PeepholeTest`'s 13);
`PeepholePassTest` by `testSlow`, passed.

**PCBWorld-Bench with the tidying on** (`pw/d18-tidy`, `night16/pw2.sh` with `JOPTS="-Dwe.tidy=true"`, jar p13, three at a time, 04:10 to 04:16): 98 / 99 and
10 / 10 clean, **every board's KiCad result the same as `pw/n16-on`'s** (errors and unconnected, board by board; 0086 the one not clean, 2 open in all, as before).
The pass ran on all 109 without an exception: 30.8 s together, the longest 2.6 s; 246 straight pieces, 37.6 mm; no via stood on a pad of its net.

### 2026-12-18, 08:24: `tidy` the default (the user: "Make tidying default, and yes, commit"); what the tests then found

`Tidy.ON` reads `-Dwe.tidy` as on unless `false`; `Options.tidyPass` (`Tidy.PASS`, `-Dwe.tidy.pass`) is the last pass's own switch, so that a test can
look at the routing before it. Jar `day18/rr-d1.jar`: the bench byte for byte `bench/on13` (`bench-d1.out`), five quick boards with `-Dwe.tidy=false` byte for
byte `bench/off13`.

**The whole suite with the new default: 23 of 396 failed** (`day18/test-d1.out`). The night's suite had run with the tidying off, and `PeepholePassTest`
routes one board; with the default on, every test that routes a board goes through the tidying. Three of the 23 were flaws of the tidying, one a teardrop
lost, the rest tests that read the routing a trace a connection:

1. **A wide trace's layer change lost its own via** (`StitchTest`: 4 vias where the width asks 4, 3 after the pass). `plan.Stitch` adds vias beside the via
   a wide trace changes layer at, inside the trace's copper, with no trace ending on them. The pass took such a via for a place where the trace changes
   layer (its centre line passes within the via's radius), cut the trace there, saw a short run between two vias and laid it on the other layer, and the
   first via went. The trace stayed joined through the added vias, so neither the session's measure nor KiCad says anything. **Mended** (`Peephole.beside`):
   a via no trace ends on, whose middle is in the copper of a trace of its net wider than it, is no place where a run ends, stays where it is, and the run
   it stands in stays as it is. On the night's mainboard runs by the tool with the mended jar (`rr-d2.jar`): seed 0 the same figures as in the night;
   **seed 3: 2 runs laid over and 3 vias fewer where the night's pass had 3 and 4**, 1893 vias after it for 1892; seed 2 likewise, 5 and 5 for 6 and 6; seed 1 byte for byte the night's
   `tidied.ses` (`mbt-sN/tidied-d2.ses`, `.log`). So one wide trace each of seeds 2 and 3 (and, by its counts, perhaps of seed 4) is drawn in the night's
   sessions without the via it changes layer at. KiCad's counts of the night stand.
2. **A pair's port pulled apart** (`PairRoutingTest.aPairWithMorePadsStartsAtAPort`: 7 connections counted for 5). `PairNets.pullLeads` (the inner tidying,
   since 2026-12-17) takes a lead that starts on a pad and the one other lead that touches it for a way out with a hook, and draws the two as one line.
   At a port two leads meet where the pair's own trace ends: pulled into one line from pad to pad they left the pair's trace joined to nothing, and the
   second routing laid the net again as a loose trace 16 mm long, the pair's report still "routed as a pair". **Mended**: not where the pair's own trace
   ends too. The mainboard's five runs are not touched by it: 9 pairs, coupled 93 % of the length measured on the board on each (`kicad_check.out`), as the
   baseline. (Seed 3's "1230 / 1244" for 1243 is not explained by it; not looked into.)
3. **A teardrop lost at a pad joined off its middle** (`aPadWhoseCentreLiesInAKeepoutIsJoinedWhereItsCopperIsFree`: 2 teardrops for 4). The pass names the
   pad a trace ends on only where it ends at the pad's middle; a finger whose middle lies in a keepout is joined at its anchor. **Mended** in `PeepholePass`:
   an end at a pad's anchor is on that pad.
4. **Tests of the routing's structure** (17): they look a wire's connection up by its number, count the wires that end on a via, compare wire numbers
   with a routing without pairs, or look at what one stage draws (the smoothing's corners, a way out as laid). After the last pass the traces are runs
   with numbers of their own; after the inner tidying a way out nothing uses is not drawn. These now route with `RouterTest.asRouted(options)` (the last
   pass off) or, for the two of the ways out, `tidy = false`, each with its reason beside it. The tests of the drawing itself stay on the tidied result:
   `netIsConnected` reads a tidied net by where its traces end (pads, vias, the points where runs meet), `joins(result, wire)` gives a tidied wire the
   pads it ends on (the kink at a round pad, the three teardrop tests).

What this says of the night's evidence: the bench, PCBWorld and the five mainboard seeds measured the copper (the session's measure, KiCad), and that
stands; none of them could see a via too few at a wide trace or a teardrop not made. The tests could, once they ran with it on.

**After the mending** (jar `day18/rr-d2.jar`, 09:10 to 09:21): the whole suite, 396 tests, no failure, and `PeepholePassTest` (`test-d3.out`). The bench
against `bench/on13` (`bench-d2.out`, `bench/d2`): six boards byte for byte; **km11g-big, km11g-small and ulx3s differ by their teardrops only** (513, 521 and
12 more wires in the session, the same lines of the pass, the same vias): the teardrops at the pads joined at an anchor, their edge connectors' fingers,
which the night's pass had not made again. Every session measured OK. **The bench's reference with the tidying on is now `day18/bench/d2`**; with
`-Dwe.tidy=false` it stays `day17/bench/def`.

**ulx3s whole with the final jar at its defaults** (`day18/uld-s1`, seed 1, alone, 15:22): byte for byte the night's `ult-s1` (489 of 492, 529 vias, KiCad 3
open at U1's A17, B11 and E17, 45 starved thermals, the board's own 12 errors).

**The pictures of `docs/examples/` drawn again** (the user: "can you update the documentation images?"; `tools/pictures/BoardPicture.java`, jar `rr-d2.jar`,
the same views as `day17/pics/draw.sh`): km11g-big and blinkSP1 from `bench/d2`; ulx3s and its BGA from `uld-s1`; the mainboard, its BGA and its pairs
from `mbt-s1/tidied-d2.ses`, seed 1 routed with the inner tidying and the mended pass by the tool (1231 of 1243, 1893 vias, KiCad 11 open, no error, 2:53
beside a second run), not from seed 4, whose session is of the night's pass. The page's figures follow them; the captions of the two pair views and of the
BGAs were read against the new pictures and hold.

### 2026-12-18, 10:00: a via left on a pad of its net is warned of (the user: "try to prevent them, but if nothing works to allow them and give a warning in the log")

The user on the rule for a via on a pad of its own net: "By itself it is technically possible to have them when the vias are filled and covered,
apparently. But that would mean we need to warn about these. Perhaps an idea would be to try to prevent them, but if nothing works to allow them and give
a warning in the log"; then "Yes, build the warning first". So three steps: prevent where the vias are placed (to do, behind a switch), move off in the
last pass (there), warn of what is left (this).

**Built.** `Peephole.onPads(pads, vias, layers, why)`: the vias that overlap a pad of their own net on one side, by the test the pass moves them by (a
via wholly in a pad over three times its size is a thermal pad's and is not named); the pass keeps why each stayed (`stays`): a pair's via, a via beside a
wide trace's layer change, a trace of a width of its own ends on it, a trace leaves it and comes back, put back not to cut a plane, or no free place
within 1.5 mm with what refused most of the places tried (pads of its net all round, no room among pads and vias, traces in the way, the pour of its
plane, a trace that cannot follow, no straight piece back to the pad). `Peephole.Result.onPads` has them. `PeepholePass.warn` makes of them the report's
line (`Stats.viasOnPads`, printed by `Cli` as `WARNING: N vias stand on a pad of their own net: they need filling and capping, or moving by hand:` and a
line a via) and a remark each of the topic `viaOnPad`, severity warning, with the pad and the place, which `cli.Notes` gives the plugin as a note. With
the tidying or its last pass off `Router.routeBoard` warns too (`PeepholePass.onPads(result)`, no reasons). `bench.PeepholeRun` lists them.

**What it says** (jar `day18/rr-d3.jar`; the sessions byte for byte `bench/d2`, the warning changes nothing drawn): km11g-small 1 (GND on U11-5, pads of
its net all round); the bench's ulx3s 4 (GND on US2-6, C54-2 and twice on U6-21); **the mainboard's seed 1 by the tool: 22** (`scratchpad/t1/mb-s1-d3.log`):
13 of GND, 2 of +3V3, 3 of +1V0, one each of +5V, /fpga/VCCADC, MGTAVTT, MGTAVCC. Fourteen are at decoupling capacitors under U1 (C15xx, C48, C1501,
R1501) at places on the ball grid's lattice, that is a power ball's dog-bone via standing on the capacitor's pad on the back; one is on a ball
(U1-L11); the others at RN302, RN402, RN502, U8-25 and C32. For 17 the places tried were refused most by pads of the net lying all round, for 5 by no
room among pads and vias. So what is left on the mainboard is mostly where the board's own placement puts a capacitor's pad under a power ball's via, and
the first step (prevention) can gain little there: the dog-bone's place is the lattice's.

Tests: `PeepholeTest.aViaThatStaysOnItsPadIsNamed` (and none named where it is moved off, or in a thermal pad), `PeepholePassTest.aViaLeftOnAPadOfItsNetIsWarnedOf`
(the line and the remark; a routing without one says nothing).

**The prevention step is not planned** (the user's view, "not a decision, per se, just my idea on effectiveness", after the warning: "I am not sure the prevention step will be useful. It would lead to those connections
remaining open. Having a warning allows the designer to look at a proposed route and to fix it manually with an example."). As proposed it would have
taken a place on a pad as the last resort and so left nothing open, but with the pass moving what can move and the rest fixed by the placement it had
little left to gain. The rule is as built: move off in the last pass, warn of what stays.

### 2026-12-18, 10:40: where the vias on pads come from: the plane via beside a pad lands on its neighbour

Looked at the four left at the resistor networks (RN302-10, RN402-16, RN502-10, RN502-16; the user: "Yes"), seed 1 (`day18/mbt-s1`), scratch tools
`scratchpad/rn/Near.java`, `On.java`, `src/to/etc/rr/plan/Tr.java`, pictures `scratchpad/rn/rn*-after.png`.

**It is one cause, and it is the cause of most of them.** The GND via at (101.17, -196.23) is the plane via of RN302-**9** (`Fanout.before`), 0.42 mm up and
0.42 across from that pad's middle; RN302-10, -11 and -12, all GND at 0.5 mm pitch, share it. `Fanout.tries` orders the places by their gap to the pad the
via is for, then by ray: its first is that diagonal place (gap 0.0503), which is on RN302-10; the third (100.33, -196.23, the same gap, the other side) and
the fifth (100.93, -195.97, gap 0.0529) are on no pad. `legal` asks nothing about other pads of the net (`room.clear` does not refuse the own net), so the
first is taken. Whether the third and fifth were legal I have not checked (the board is empty there before the routing).

Counted on the whole board (a via on a pad that stands within 0.04 to 0.12 mm beside another pad of its net on that side): **41 of the 68** before the pass
(23 at resistor networks RNx02 pins 10, 12, 14, 16; 15 at U101 to U1201 pin 12 and U8; 3 at capacitors), 6 of the 22 after it (the four RN, U8-25, C32-1).
The other 27 before: 22 capacitors, 1 resistor, 4 U (the dog-bone vias under U1 among them). The four that stay cannot move because the traces and a signal via
routed later stand at their clearance from the via (0.476 and 0.478 mm from its middle, 0.475 needed; the via of /level/Q-F3-7 0.70 away): the reason the
warning gives, "pads of its net lie all round", is what refused most of the places tried, not all of it.

So the prevention has a narrow form that leaves nothing open: `Fanout.spot` taking the nearest place that is on no other pad of the net first, the nearest of
all if there is none. Not built; proposed to the user.

### 2026-12-18, 11:10: `we.planes.offPads`, a plane via kept off the pad's neighbours (a trial, off)

The user: "build the via change as you see fit" (and the idea of moving a part a little: T36 in `todo.md`; C1506's GND pad under U1 is 0.96 x 0.91 mm with
its middle on the lattice point of the balls' via, 0.45 mm vias at 1 mm: no shift takes it off a via).

**Built** (`Fanout.OFF_PADS`, `-Dwe.planes.offPads=true`, off): `Fanout.spot(pad, r, legal, others)` tries the places in two rounds, first those `GAP`
(0.05 mm) clear of every other pad of the net on one side within reach (`others`; not vias, not dog-bones' stand-ins), nearest first, then the rest. With the
switch off `others` is empty and the order is the old one. Both fan-outs go through it (before the routing and among the traces). Test
`FanoutTest.aViaIsPutClearOfTheOtherPadsOfItsNet`. Jar `day18/rr-o1.jar`.

**The placing alone** (scratch `scratchpad/rn/Fo.java`: neck, ends, dog-bones, `Fanout.before`; not the router's whole order):

| board | vias, off | on a pad | vias, on | on a pad |
|---|---|---|---|---|
| mainboard | 924 | 72 (C 27, J 2, R 1, RN 23, U 19) | 932 | 28 (C 24, R 1, U 3) |
| ulx3s | 36 | 2 | 37 | 0 |
| km11g-small | 0 | 0 | 0 | 0 |

**The bench, one run a board** (`day18/bench/o1off`, `o1on`, against `bench/d2`): off, all nine byte for byte. On: seven byte for byte; **ulx3s** 219/607
both, vias 159 to 162, the pass finds 2 vias on a pad where it found 11 (moved 7), warned of 2 (U6-21 twice) where 4, length ratio 1.143 to 1.125, measure
OK; **km11g-small** (its plane vias are placed among the traces, none before) 70 to 72 plane vias, 242/242 to 247/247 connections (five joins of the plane
more), vias 207 to 225, length ratio 1.067 to 1.103, GND's fill in 198 + 54 pieces where 205 + 47, no via on a pad where 1, measure OK. One run: whether
km11g-small's 18 vias are the switch or the run's chance is not known; stirred runs owed (`bench.Perturb`, both sides, as no stirred set of today's defaults
is kept), then the mainboard's seeds.

The whole suite with the switch on (`JAVA_TOOL_OPTIONS=-Dwe.planes.offPads=true ./gradlew -q test --rerun -Pforks=2`, `day18/test-o1on.out`): 399 tests, none
failed.

**Runs started 11:21** (the user: "You can continue to use the chatelet for runs. The stirred runs can be started here."). Pere: `day18/stir-o1.sh`,
`bench.Perturb` of km11g-small, km11g-big, ulx3s, nine stirrings, 2 jobs of 6 GB, off into `build/perturb/S-o1off` then on into `S-o1on`, the comparison in
`day18/stir-o1.cmp`, its end `day18/stir-o1.end`. Chatelet (idle: Glasgow's queue ended 06:06, its runs not read yet): `day18/mbo.sh` (pid in `mbo.pid`,
end `mbo.end`), the mainboard whole with `-Dwe.planes.offPads=true`, jar `rr-o1.jar`, seeds 0 to 4 as `mbo-s0..s4` by `mb.sh` (heat 8, 16 GB), two at a
time (0, 1, 2 and 3, 4), against pere's `mbt-s0..s4`; a run took about 3:20 there, so the end about 21:30.

### 2026-12-18, 11:40: the plan to decide the defaults tomorrow morning (the user: pere "fully around 20:00 tonight, until around 9:00 tomorrow")

The user: "Let's plan the runs in such a way that we can do these decisions as soon as feasible tomorrow, so they'll get off the list. You can start whatever
you need on pere as long as it is reasonably within the daytime memory limit". The candidates: **B** = `pairs.leaveWays` + `boneOffMiddle` + `keptNoBone`
(Glasgow's evidence in `11-pairs.md`), **O** = `planes.offPads`, **G** = `giveBack.rest`; `pairs.leavePads` to be taken out. All with jar `day18/rr-o1.jar`
(today's code; O off unless given).

| where, when | script (pid, end file) | what | against |
|---|---|---|---|
| pere, 11:21 to about 12:30 | `day18/stir-o1.sh` (`stir-o1.end`) | stirred runs of km11g-small, km11g-big, ulx3s, O off and on | each other (`stir-o1.cmp`) |
| pere, after it, to about 15:00 | `day18/aft.sh` (`aft.pid`, `aft.end`) | the suite with B on, with G on (`test-b1on.out`, `test-gbon.out`); the bench with B on (`bench/b1on`, `bench-b1on.out`); ulx3s whole seeds 0 to 2 with O (`ulo-s*`) and with B (`ulb-s*`); PCBWorld with B, O, G (`pw/d18-b`, `-o`, `-g`) | `bench/d2`, `ult-s0..s2`, `pw/d18-tidy` |
| pere, 20:00 to about 07:30 | `day18/night.sh` (`night.pid`, `night.end`) | the mainboard whole, five seeds each: `mbb-s*` (B), `mbg-s*` (G), two at a time | `mbt-s0..s4` |
| chatelet, 11:22 to about 21:30 | `day18/mbo.sh` (`mbo.pid`, `mbo.end`) | the mainboard whole, five seeds: `mbo-s*` (O) | `mbt-s0..s4` |
| chatelet, then to about 02:30 | `day17/glr.sh` (`glr.pid`, `glr.end`) | Glasgow whole seeds 0 to 2: `glasgow-or-s*` (B, today's code) | last night's `lw`, `om` |
| chatelet, then to about 07:30 | `day17/gls.sh` (`gls.pid`, `gls.end`) | Glasgow whole seeds 0 to 2: `glasgow-os-s*` (B without `keptNoBone`) | `glasgow-or-s*` |

What each decision then rests on: **B** the suite, the bench, ulx3s, PCBWorld, the mainboard's five seeds, Glasgow on today's code, and `gls` for whether
`keptNoBone` goes with it or out; **O** the stirred runs, ulx3s, PCBWorld, the mainboard's five seeds; **G** the suite, PCBWorld, the mainboard's five seeds.
The three are judged apart, each against the baseline; what they do together shows in the baseline runs made after the defaults change.

### 2026-12-18, 12:40: `planes.offPads`: the stirred runs are fine, the mainboard loses a pair

**The stirred runs** (`build/perturb/S-o1off`, `S-o1on`, nine stirrings, `day18/stir-o1.cmp`; 39 and 38 minutes at two jobs): km11g-big the same in every
run; km11g-small complete in all nine on both sides, vias median 213 (207 to 223) to 217 (213 to 225), stirring by stirring 6 more (-6 to 18), copper
-0.22 % (-4.59 to 2.87); ulx3s (the bench's) 388 open on both sides in all nine, vias 159 to 162 (3 more, -1 to 3), copper -0.94 %. So the 18 vias more of
km11g-small's one run were mostly that run's chance: about 2 % more vias, no connection lost.

**The mainboard** (`chatelet:day18/mbo-s0..s4`, `results.txt` there; `mbo-s0`'s log and session copied here): all five seeds **stopped after 14 minutes**,
the same in each (the pairs are laid before the seed counts): 8 of 9 pairs laid, **/mpu/ETH_TRD2 not laid** ("P and N would cross at an end: left open"),
and the run stops where a pair is not as asked. In the baseline (`mbt-s0`) that pair is not laid at first either, neither necked nor turned, and is laid
by `pairs.moveVias` ("plane vias moved off their way: /mpu/ETH_TRD2 (laid)"); with the switch on that step runs once and the pair stays unlaid. 702 plane
vias against 704; one plane pad more with no place for a via (J1603-7, GND, the pad beside the pair's at J1603). The plane vias near J1603-11 are the same
on the empty board with and without the switch (`scratchpad/rn/Fv.java`), so it is the place the via takes once it is kept off the pair's gap. Runs that lay
only the pairs, with the pairs' debug lines, switch on and off: `chatelet:day18/st1o.sh`.

Chatelet's queue went on by itself: `glr.sh` began 12:04.

### 2026-12-18, 13:45: `planes.offPads` on the mainboard: one flaw of its own (a thermal pad), and a pair lost by chance, it seems

Runs that lay only the pairs (`chatelet:day18/st1o-on`, `-off`, with the pairs' debug lines; `st1p-on`, `-off` with `PairsFirst` compiled with prints of
`moveVias`' discs, `scratchpad/pf`; `st1q-on` with `Fanout` printing each place that differs from the plain one, `scratchpad/fo`; logs copied to
`day18/st1*`).

- **Where the switch changes a place**: 50 pads on the empty board (`Fo` with the printing `Fanout`), 48 in the pairs' flow: U101 to U1201 pin 11, RNx02's
  pins, U8-2, U8-5, L1-2, D1410-1, C45-1, C1727-2, C1537-1. 45 of the 50 are at most 0.05 mm further from their pad, but on another side of it (U601-11:
  1.27 mm from the plain place); the furthest C45-1, 0.6 mm more.
- **The thermal pad of U8** (a flaw of the switch): U8-25 is the part's exposed pad, 2.6 x 2.6 mm, GND; nothing fits beside it, and it is joined by sharing
  the via of pin 2, which the plain choice puts 0.06 mm inside its edge. The switch moved that via to the other side of pin 2, and U8-25 was left open
  ("no way at all", walled in by the plane vias of U7-2, U8-5, U8-7). **Mended**: `Fanout.others` leaves out a pad more than three vias across (jar
  `day18/rr-o2.jar`); test `FanoutTest.aViaMayStandInAThermalPadOfItsNet`.
- **The pair**: `moveVias` sees the same seven tight places between the plane vias of J1603-7 and J1603-13 with the switch on and off and keeps the same
  seven discs; then off lays /mpu/ETH_TRD2, on does not ("P and N would cross at an end"). No plane via near J1601 or J1603 has another place with the
  switch. But the laying differs from its first round on: off necks PCIE_FPGA_TX at U1 (not laid) and it is laid in the `moveVias` round; on lays it at
  once and necks /mpu/ETH_TRD3 at J1601, where nothing was moved either. The board has 702 plane vias where 704, so the numbers of the vias after them
  shift, and with them what is tried first. So it looks like the chance of another board, not a via in the way; to know, the pairs laid alone under four
  stirrings (`--cost h_weight=0.95`, `1.05`, `pres_growth=1.425`, `1.575`) with the switch off and on: `chatelet:day18/st1r.sh`, results `st1r.txt`.
- `boneOffMiddle` changes no dog-bone of the mainboard or of ulx3s placed on the empty board (`scratchpad/rn/Db.java`: the same 227 and 140), so
  tonight's `mbb` runs measure `keptNoBone`, and what the pairs' flow adds.
- The afternoon's ulx3s and PCBWorld runs with the switch (`ulo-s*`, `pw/d18-o`) are of jar o1, before the mend.

### 2026-12-18, 14:25: the afternoon's queue on pere (`day18/aft.sh`, 12:39 to 14:24), jar o1

B = `pairs.leaveWays` + `boneOffMiddle` + `keptNoBone`, O = `planes.offPads` (before the thermal pad's mend), G = `giveBack.rest`.

- **The suite** with B on and with G on: 399 tests, none failed, each (`test-b1on.out`, `test-gbon.out`).
- **The bench with B on** (`bench/b1on`): all nine byte for byte `bench/d2`. B changes nothing on the bench.
- **ulx3s whole**, seeds 0, 1, 2 (`results.txt`):

| set | routed | open over the variants | vias | starved thermals | KiCad open |
|---|---|---|---|---|---|
| baseline `ult-s*` | 495 / 499, 489 / 492, 482 / 488 | 56, 57, 54 | 521, 529, 533 | 43, 45, 38 | 4, 3, 8 (5.0) |
| B `ulb-s*` | 486 / 490, 488 / 490, 489 / 493 | 44, 49, 50 | 533, 519, 532 | 40, 38, 37 | 6, 3, 4 (4.3) |
| O `ulo-s*` | 495 / 500, 490 / 494, 486 / 492 | 54, 47, 64 | 529, 531, 534 | 44, 43, 45 | 6, 5, 6 (5.7) |

- **PCBWorld** (`pw/d18-b`, `d18-o`, `d18-g` against `pw/d18-tidy`): 98 / 99 and 10 / 10 in each, board by board the same clean pass, errors and
  unconnected as the baseline.

### 2026-12-18, 17:15: why `planes.offPads` loses /mpu/ETH_TRD2: no via in the way; the pairs' stage hangs on which variant wins a race

**The nine runs on chatelet** (`day18/st1r.sh`, `st1r.txt`, jar o2, the pairs laid alone): `offPads` on, plain and under the four stirrings: 8 of 9
each, /mpu/ETH_TRD2 "P and N would cross at an end". Off under the four stirrings: 9 of 9 each. **But the stirrings hardly reach the pairs' stage**:
the four off results are one file byte for byte (md5 22830a3a), of the five on results three are one (3c4c2e32) and the two `h_weight` ones differ
(61a060e1, 332e9712). So this was close to one run against three, not four against five; the claim "not chance" made on it at 15:50 was too strong.

**No moved via is near a pair.** The plane vias of the pairs' stage printed (a scratch `Router` that prints `Fanout.before`'s bones and stops,
`scratchpad/pv`): 914 pads served off and on, 110 of them by a via in another place (733 distinct vias off, 740 on). Against the routes of
`off-h0.95.ses` and `on-base.ses`: none within 8 mm of an Ethernet pair (they run x 41 to 113, y -53 to -87), one within 3 mm of any pair (C44-1/C45-1's
MGTAVTT via by U1, 2.7 then 2.35 mm from PCIE_MPU_TX, whose route does not change).

**The switch on for some pads only** (a scratch `Fanout`, `-Dfs.only=REGEX` on the pad's name, `scratchpad/fs`; `day18/sub.sh`, `sub.txt`,
`sub/NAME`; two runs on pere, four on chatelet):

| the switch on for | pads served elsewhere | pairs laid | md5 of the SES |
|---|---|---|---|
| RN502 (the far corner) | 8 | 9 of 9 | 22830a3a (the off run) |
| the U parts | 28 | 9 of 9 | 22830a3a |
| C44-1, C45-1 | 3 | 9 of 9 | e39445af |
| the resistor networks | 75 | 8 of 9 | 65611ba6 |
| C1537-1, L1-2, D1410-1, C1727-2 | 4 | 8 of 9 | 65611ba6 |
| all but C44, C45 | 107 | 8 of 9 | 65611ba6 |

Two groups with no via in common and nothing near the pairs give the same losing result byte for byte.

**Not the vias' numbers** (my second guess, wrong): the losing groups shift the ids of the plane vias after them, those at J1603 among them (4106 to
4107, and to 4105), the keeping groups do not. But with the switch off and the vias only numbered one and two further on (`-Dfs.skip=1`, `2`;
`day18/skip.sh`, `skip.txt`): 9 of 9, md5 22830a3a, both.

**The races** (a scratch `Router` printing each variant's key and the one kept at every race of the stage, `scratchpad/rc`; `day18/race.sh`,
`race/off`, `misc`, `rn`). The stage routes 40 connections: the pairs' and 16 plane pads that have no place for a via and get a trace (`branches`). A
race keeps the least of (open, violations, vias, copper):

- **Off**, first race: six variants at open 3, vias 11; kept variant 2 by copper, 657.886 against 658.105 mm (0.22 mm). Then variants 5, 5, 5, 3.
- **The four pads** (`misc`): first race the same winner (2, 659.167 against 659.386); second race variants 4 to 7 now route one connection more
  (open 3, where off has open 4 in all but one) and variant 7 is kept, not 5; then 0, 0, 3.
- **The resistor networks** (`rn`): in the first race variant 0 routes one connection more than off (open 3, vias 9, copper 658.9 where off 4, 9,
  614.7) and is kept for its nine vias; then 0, 5, 5, 5, 3 (one laying more).
- In both losing runs the variant kept somewhere has /mpu/ETH_TRD3 not laid as a pair, so "necked where needed" necks it at J1601 (the summary line:
  off necks PCIE_FPGA_TX, ETH_TRD2, ETH_TRD1; the losing runs ETH_TRD3 as well). A neck once given stays; with ETH_TRD3 necked the layings end in the
  same place (hence the same file from two groups), ETH_TRD3 on F.Cu alone, 93.8 mm, where off has 72.1 mm with a via pair, and ETH_TRD2 finds
  no way: "plane vias moved off their way: /mpu/ETH_TRD2 (not laid)" where off has "(laid)".

**So**: a plane via moved far away changes what a variant of the negotiation ends with (one connection more or fewer of 40; how it reaches so far is
not followed up: the rounds, the stall count and the best round are counted over the whole board), the race is decided by a via or a fifth of a
millimetre of copper, and the key does not ask how many pairs are laid as pairs. Which pairs get necked then hangs on that choice, and no later step
takes a neck back. The switch is the trigger, not the cause; any change that moves a plane via can do the same (seven distinct layings seen today:
three lay nine pairs, four lose ETH_TRD2). The 13:45 reading ("the chance of another board") was nearer than 15:50's, but for another reason than the
numbering given there. To-do T37.

**For the decision**: `planes.offPads` cannot be a default while the mainboard stops with it; that says nothing against what it does. Its ulx3s and
PCBWorld runs (jar o1, before the thermal pad's mend) are not run again until it is a candidate again. Checked for tonight: does set B lay nine of
nine on jar o1 (`chatelet:day18/st1b.sh`), since a stage-1 loss would stop all five `mbb` runs after 14 minutes.

### 2026-12-18, 19:20: T37's first reading: the neck given for another pair's sake is what costs the pair; taken back, nine of nine in all three cases

**Each variant's open connections at every race** (the scratch `Router` of `scratchpad/rc` printing them too; `day18/race/misc2`, the four-pad case;
`rn2` and the baseline were stopped for the probe below):

- Only pair connections are ever open (a pair's own net, or a lead "(to b)"), no plane pad's trace. So the plane traces do not decide a race by being
  open (they still add copper to the key).
- Races 1 to 4: /mpu/ETH_TRD2 and /mpu/ETH_TRD1 open in every variant (ETH_TRD1 laid from race 3 on in most), **/mpu/ETH_TRD3 never open**. Race 2
  keeps variant 7 of four at open 3, vias 11 (666.549 against 666.662 mm); races 3 and 4 keep variant 0 of six at open 2, vias 11 (752.116 against
  752.391; the baseline keeps variant 5 there, 749.791 against 750.918).
- Race 5 (after the plane vias moved): variant 3 with one connection open (a lead of PCIE_FPGA_TX), the others three, ETH_TRD3 open in all seven.
  Not narrow. In variant 3 ETH_TRD2's net is routed; that P and N would cross at an end shows only when the net is split, after the race.
- So the 17:15 entry's "a kept variant has ETH_TRD3 not laid" was wrong, and a key that counts the pairs first would not have chosen otherwise here.

**Where ETH_TRD3's neck comes from**: `neckWhereNeeded`'s rule for pairs crowding at a part: a pair necked at an end and still not laid for another
pair's trace in its way has that pair necked there too. The grants of the losing runs (a scratch `PairsFirst` recording them, `scratchpad/tb`):
PCIE_FPGA_TX at U1, ETH_TRD2 at J1601 and J1603, ETH_TRD1 at J1601 and J1603 (each its own), and **ETH_TRD3 at J1601 for ETH_TRD1's sake**. The
baseline has the first five and not the sixth: whether ETH_TRD3 is named in ETH_TRD1's way hangs on the variant kept in that round.

**The probe** (`-Dtb=true` in that scratch `PairsFirst`; `day18/tb.sh`, `tb.txt`, `tb/NAME`; jar o2, the pairs alone, pere, 10 to 12 minutes a
run). First form (`tb1/`, `tb1.txt`): a neck given for the sake of a pair that still fails at the end is taken back: nothing to take back, since
ETH_TRD1 is laid and the pair that pays is a third one. Second form: **when any pair fails at the end, every neck a laid pair got for another's sake
is taken back and the pairs are laid once more; that laying is kept only if more pairs are laid as pairs** (so never fewer than without it):

| case | before | taken back | after | md5 of the SES |
|---|---|---|---|---|
| the four pads (`misc`) | 8 of 9, ETH_TRD2 | ETH_TRD3 at J1601 | 9 of 9 | 22830a3a (the baseline's laying) |
| the resistor networks (`rn`) | 8 of 9, ETH_TRD2 | ETH_TRD3 at J1601 | 9 of 9 | 22830a3a |
| `planes.offPads` on for all (`all`) | 8 of 9, ETH_TRD2 | ETH_TRD3 at J1601 | 9 of 9 | 1c59cfe4 |

One laying more (about 2 minutes on pere) and only when a pair has failed; the baseline, with nothing failed, is not touched by it. Not built in
the tree: it wants a switch, a test, its documentation, and then Glasgow (where pairs do fail at the end and crowd at J6 and U8, so it will act
there), ulx3s and the mainboard whole.

### 2026-12-19, 10:10: what the Python project did after the port, read for ideas (the user's question)

`../WeaveEngine` fetched (remote-tracking refs only; its `main` and working tree untouched): 236 commits on `origin/main` after the port's base
(083a910, 2026-11-07), the last 2026-11-23; versions 1.0.1, 1.0.2 and an unreleased 1.1. Read: the commit subjects, `ROADMAP.md`, `docs/design.md`
13.3c. Nothing on pairs, ball grids or large boards. What bears on our open items (their numbers, on their sweep of 32 small and middle boards):

- **Starved thermals (our T23, parked)**: (a) KiCad's default spoke angle is 45 degrees only for a `circle` pad; an oval or rounded pad as wide as
  long gets 90 (check `tools/starved.py` against that). (b) Of 96 spokes of 24 starved pads, 57 taken by another net's trace or via, 14 by
  another net's pad: room at the pad, as we found. (c) After the routing a pad short of spokes gets short traces into the fill, which KiCad counts
  as spokes; with the other pour joins mask/thermal 96 to 38 over the sweep, the routing unchanged. (d) Room for two spokes kept as part of the pad
  (`--spoke-room`): starved 41 to 30 but dense boards lose connections; off; their next step, unbuilt: only for the pads found starved after a
  first routing.
- **Two traces of one net side by side into a pad, drawn as one (our open item of the tidy pass)**: design 13.3c, `realize/ends.py`: in the
  drawing only; the wire with the longer way takes the shorter one's where they are within a clearance all along and part again before the pad;
  only where the net then meets itself sharply no more often.
- **Acute meetings of one net's copper** (13.3b, `--least-angle`): measured by kind, then blunted in the drawing (a trace leaves its pad square, a
  branch runs along its trunk and squares off); 53 to 36, 55 to 34 on their boards; about 10 % more time. We have nothing of it.
- **A net narrowed for fine-pitch pads planned at full width except in circles round those pads** (`wide-plan`, `taper`), a wedge drawn from narrow
  to wide; demoted to narrow all along if a connection stays open. Kin of T7 (paused): narrowing by place, not along the way.
- **Curves written as arcs** (`qarc`, at most 90 degrees a piece; whole wraps round a pad fitted): 34 to 90 % of the turning as arcs, about a fifth
  fewer tracks in KiCad. We write segments only.
- **Slack measured in the drawn traces by cause** (`bench/slack.py`): a measure for our tidy pass.
- **Pours**: a skeleton wire a pour, negotiated like any wire and not drawn, so traces do not cut it (on by default there; gives way to a trace);
  a trace walling off a pour piece hops layers between two vias; joins chosen by cost. Ours repairs afterwards (`planes.join`).
- **Control**: nets left unrouted by choice, two pads joined directly (a capacitor and its pin), a price on a layer, a time limit that writes the
  best so far. And their sweep: 32 open boards in tiers with pinned sources, each checked by KiCad, between PCBWorld's and our large ones in size.

The user, the same morning: "I would like to at least look at 1,2,5 and perhaps the slack measure. I cannot put a value on 3, and I think 4 we already
did/are doing." So: T38 (spoke traces), T39 (two traces drawn as one), T40 (arcs), T41 (the slack measure, perhaps); the acute meetings and the narrowing
by place are not taken up.

### 2026-12-19, 12:20: T37 built as a switch, `we.pairs.takeBack` (off); the mainboard's losing cases as the probe had them

Committed before it, on the user's "Yes": the defaults of this morning and `planes.offPads` as a trial (`0a3d7da`, not pushed).

**The code** (`PairsFirst`): `neckWhereNeeded` now says which necks it gave, in order (`Grant(pair, end, shape, forPair)`; `forPair` null for a
pair's own neck, else the pair in whose way it was). `takenBackWhereNeeded`, after the necks, the turns and the plane vias moved and before
`leaveWays` (so that the ways kept free are judged on the laying that stays): if a pair is not laid, the necks given for another's sake to pairs that
are not failed (`takenBack`) come out of `alone.pairNecks` (`necks` of the rest, merged in the order given), the pairs are laid once more, and that
laying is kept only if it lays more pairs; else the necks are put back. The stage's line says which necks, "N pairs laid without, M with, kept / not
kept". A test of the choice and of the necks left (`PairRoutingTest.aNeckGivenForAnotherPairsSakeIsTakenBackWhenAPairFails`). The suite: 399 tests,
0 failed (`day19/test-t37.out`). The switch's row, explanation, anchor and its line on the new-switches page are written.

Against yesterday's probe: there the take-back came after everything; `leaveWays` was off then, so "before `leaveWays`" is the same place.

**The mainboard's losing cases** (`day19/t37.sh`, `t37.txt`, `t37/NAME`; jar `day19/rr-t37.jar` (md5 c0ad5456), the pairs laid alone, seed 0, pere,
the two side by side, 12 and 13 minutes):

| case | the stage's line | md5 of the SES | the probe's |
|---|---|---|---|
| `planes.offPads` on for all (`all`) | /mpu/ETH_TRD3 at J1601 (given for /mpu/ETH_TRD1) taken back: 9 pairs laid without, 8 with, kept (112 s) | 1c59cfe4 | 1c59cfe4 |
| on for the four pads (`misc`, the scratch `Fanout`, compiled against this jar) | the same, kept (165 s) | 22830a3a | 22830a3a (the baseline's laying) |

Both the probe's files byte for byte.

**The bench** (pere, 12:19 to 12:32, `day19/bench/t37off`, `t37on`, `bench-t37off.out`, `bench-t37on.out`): with `rr-t37.jar` all nine boards byte
for byte `day18/bench/d2`, the switch off and on; it acts on none of them (no log has its line).

**Where else it can act: nowhere yet** (13:25). Glasgow's pairs laid alone with it (`chatelet:day19/t37c.sh`, `t37g.txt`, `t37g/sN`, seeds 0 to 2;
30 to 37 minutes each): 23 of 29 as before, and its line is not there: Glasgow gets no neck at all (no "necked down where needed"; its six pairs not laid
are not pairs the router lays as one, not failures). ulx3s the same (no neck in `day18/ulc-s0..s4`). **So "it will act on Glasgow" (yesterday's
entry and T37's text) was wrong**: no whole Glasgow or ulx3s run is needed for this switch; with it they are the baseline's runs.

**PCBWorld with `planes.offPads`** (and `takeBack`; `pw/d19-offpads`, `day19/pw-offpads.out`, 3 minutes, pere): 98 of 99 and 10 of 10, `score.json`
the same file as `pw/d19-b2`, the routes the same but for the times. This is the rerun owed since the thermal pad's mend.

**Running** (chatelet, since 13:26): `day19/mbp.sh`, the mainboard whole with `planes.offPads` and `takeBack`, seeds 0 to 4 (`day18/mbp-sN`), at
most three mainboards at once, against `day18/mbg-s*`; and `mbd-s0` (no switch, `rr-t37.jar`; to be `mbg-s0`'s routing), since 12:18.

**The suite with `planes.offPads` and `pairs.takeBack` on** (pere, 13:42, `day19/test-t37on.out`): rc 0, 399 tests, 0 failed.

**The mainboard whole on the new jar, no switch** (`chatelet:day18/mbd-s0`, `rr-t37.jar`, seed 0, 12:18 to 15:14, beside up to two other mainboards):
1231 of 1243, 128 a variant, 1891 vias, KiCad no error and 11 open: `mbg-s0`'s figures, and the SES the same file (md5 08d542af). So the defaults in
the code are last night's switches on the mainboard too, and `takeBack` off changes nothing there. This was the seed owed since the morning.

### 2026-12-19, 16:15: ulx3s whole with `planes.offPads` (and `takeBack`): the same open, one via on a pad fewer in three seeds of five

The user at 15:30: "Ok, start what is needed, leave some memory here for my work", and at 15:40: "I think you can start two more, for around 24gb max".
`day19/ulp.sh` (two at a time), its loops stopped at 15:40 by pid (its two runs went on) and the rest by `ulp2.sh`, four runs of 6 GB at most; 15:31 to
16:12. Jar `rr-t37.jar`, `day18/ulp-s0..s4` against `day18/ulc-s0..s4` (the baseline; `day18/results.txt`):

| seed | routed | variants' sum | vias | KiCad open | starved thermals | vias on a pad before the tidy, left after | the baseline: open, variants, starved, on a pad |
|---|---|---|---|---|---|---|---|
| 0 | 489 / 492 | 55 | 533 | 4 | 39 | 18, 14 | 6, 61, 34, 22 and 14 |
| 1 | 494 / 496 | 38 | 524 | 2 | 41 | 18, 14 | 5, 58, 43, 22 and 15 |
| 2 | 489 / 493 | 43 | 526 | 5 | 47 | 18, 14 | 5, 64, 43, 22 and 14 |
| 3 | 484 / 489 | 60 | 522 | 6 | 42 | 18, 13 | 3, 37, 48, 22 and 14 |
| 4 | 491 / 496 | 58 | 536 | 6 | 38 | 18, 13 | 4, 59, 38, 22 and 15 |
| sum | | 254 | 2641 | 23 (4.6) | 207 | 67 left | 23 (4.6), 279, 206, 72 left; vias 2640 |

KiCad's other errors the same in every run (clearance 8, shorts 4: the board's own); dangling tracks 14 against 11. **No worse, and hardly better
where it was meant to be**: the tidy pass moves most vias off their pads either way, so of the 22 on a pad 14 or 15 are left without the switch and 13
or 14 with it. The switch's gain is before the pass (18 where 22), not after it.

### 2026-12-19, 18:00: first looks at T38 and T39 (the user: "Can we pick up something else while waiting?"; both machines off about 0:00 tonight)

**T38, a trace into the fill for a pad short of spokes** (`tools/spokeroom.py RUNDIR/kicad BOARD [REACH [WIDEST]]`, scratch). How KiCad counts
(its zone-connection check, from memory of its source, to be confirmed on a board before anything is built): the spokes are the crossings of the
fill's outline with the pad's, halved; then every track joined to the pad with one end inside the pad and the other inside the zone's fill counts
as a spoke more; a pad with no spoke at all is not reported. So a short trace from the pad into the fill mends the count. `tools/starved.py` only
reads KiCad's report, so the spoke angle by pad shape does not touch it. The tool asks, for each starved pad: a straight trace from the pad's centre,
one of 24 directions, as wide as the zone's spokes (at most the pad's small side), ending in the fill at most 1.5 mm beyond the pad's rim, crossing
at least 0.1 mm that is not fill (so not laid over a spoke: copper is added), clear by the pad's clearance of every other net's copper on the layer;
two traces of a pad 40 degrees apart; as many as the pad lacks.

| board (KiCad's boards of the runs) | starved | room for all the pad lacks | no room: other copper in the way | no room: no fill within reach |
|---|---|---|---|---|
| ulx3s, `day18/ulc-s0..s4` | 34, 43, 43, 48, 38 (206) | 23, 28, 29, 31, 28 (139, 67 %) | 3 of seed 0's 11 | 8 |
| Glasgow, `chatelet:day17/glasgow-ot-s0..s2` (copies: `day19/gl-ot/sN`) | 82, 100, 97 (279) | 33, 42, 38 (113, 41 %) | 43, 46, 45 | 6, 12, 14 |
| the mainboard | none (KiCad: no error) | | | |

The traces: median 0.6 to 0.75 mm beyond the rim, the longest 1.4. A trace at most 0.25 mm wide (the spokes are 0.4 to 0.5): seed 0 of ulx3s 27 of
34, of Glasgow 41 of 82; a reach of 2.5 mm adds one on Glasgow. All of Glasgow's are surface pads on B.Cu (but one), the capacitors under the ball
grids; half of them have the routing's own traces and vias so near that nothing fits, which only leaving room while routing would mend.
**So**: a last-pass step could take about two thirds of ulx3s' and four to five in ten of Glasgow's starved thermals; where it belongs is
`PeepholePass` (it has the fills' outlines? it has `Planes`, not KiCad's fill: the router's own picture of the fill must be near enough, to check).

**T39, two traces of one net side by side from a pad, drawn as one** (`tools/sidebyside.py RUNDIR/kicad BOARD [SHOW [NEAR]]`, scratch; the run's
own lines from its JSON, since KiCad's board has the teardrops as tracks: the first count, on those, was 10 827 and meant nothing). Two lines of one
net on one layer that end in the same pad (or via) and stay nearer than two nets' traces may (centre lines within the width and the clearance), by the
length they stay so beyond the rim:

| board | from a pad: 0.5 mm or more, 1 mm, 2 mm, 5 mm | copper to save | from a via: 0.5, 1, 2, 5 mm | copper to save |
|---|---|---|---|---|
| ulx3s (`ulc-s0`) | 9, 4, 2, 0 | 12.2 mm | 7, 2, 0, 0 | 5.1 mm |
| Glasgow (`glasgow-ot-s0`) | 6, 1, 0, 0 | 4.7 mm | 4, 2, 0, 0 | 4.3 mm |
| the mainboard (`mbg-s0`) | 43, 25, 6, 1 | 56.5 mm | 71, 16, 2, 0 | 59.0 mm |

Taken twice as far apart: ulx3s 12 and 9, Glasgow 13 and 6. The longest: the mainboard's LINK-L at U801-16, 5.55 mm; FPGA-INT-STROBE from a via,
4.35 mm. **So**: a matter of looks, some tens of places on the mainboard and a handful on the others, about 115 mm of the mainboard's copper
(of 31.5 m); most are shorter than 1 mm. At a via as often as at a pad, which T39's text did not say.

### 2026-12-19, 18:00: the mainboard with `planes.offPads` and `takeBack`, the first two seeds: the pairs are laid, the board ends worse

`chatelet:day19/mbp.sh`, `day18/mbp-s0`, `-s1` (3:10 and 3:16, three mainboards at once):

| seed | the pairs' stage | routed | variants' sum | vias | KiCad open | vias on a pad: before the pass, left | the baseline `mbg`: open, variants, vias, on a pad |
|---|---|---|---|---|---|---|---|
| 0 | ETH_TRD3's neck at J1601 taken back: 9 laid without, 8 with, kept (177 s) | 1225 / 1243 | 168 | 1928 | **17** | 26, 16 | 11, 128, 1891, 68 and 21 |
| 1 | the same (197 s) | 1225 / 1243 | 146 | 1854 | **17** | 26, 17 | 11, 128, 1891 |

KiCad no error in either. **T37's switch does what it was built for** (nine of nine in a whole run, twice). **`planes.offPads` costs six
connections on each of the two seeds** for four or five vias on a pad fewer. Seeds 2 to 4 run until about 20:30.

### 2026-12-19, 18:05: first look at T40, curves as arcs (the user: "No, let's look at T40 first")

**How much of the drawing is curve** (`tools/arcs.py RUN.json...`, scratch; the run's own lines, no teardrops). A curve is written as chords of at
most 6 degrees (`Relax.ARC_STEP`, the wrap round an obstacle; `Smooth.ARC_STEP`, a rounded corner), 15 pieces a quarter turn. Counted as a curve: two
or more corners in a row turning the same way by 0.5 to 8 degrees, the chords between them alike in length (within a third):

| board | lines | pieces | chords of curves | curves | of all turning | median curve, widest | as arcs of at most 90 degrees: arcs, pieces in all |
|---|---|---|---|---|---|---|---|
| the mainboard (`mbg-s0`) | 3716 | 52 183 | 29 261 (56 %) | 5071 | 71 % | 17, 187 degrees | 5234, 28 156 (54 % of now) |
| ulx3s (`ulc-s0`) | 1162 | 15 241 | 6669 (44 %) | 1686 | 55 % | 17, 161 | 1697, 10 269 (67 %) |
| Glasgow (`glasgow-ot-s0`) | 2815 | 28 347 | 10 939 (39 %) | 3156 | 55 % | 17, 171 | 3215, 20 623 (73 %) |

(KiCad's boards hold more tracks than these pieces, 63 008 on the mainboard and 22 050 on ulx3s: the teardrops are tracks too.) Half the curves are
slight bends of three corners; the rest of the turning (29 to 45 %) is in single corners, which stay.

**What KiCad makes of an arc in a session** (KiCad 10.0.9; a copy of ulx3s and `ulc-s0`'s session with test wires `(wire (qarc LAYER WIDTH x1 y1
x2 y2 cx cy))`, `scratchpad/arc`): `pcbnew.ImportSpecctraSES` makes a `PCB_ARC` of each, on its layer, at its width and net. The arc runs
counterclockwise from the first point to the second as the session's axes stand (y up). 30, 90 (both ways round), 179 and 180 degrees come as
written; **181 and 270 degrees come as the short way round** (179 and 90), so an arc must stay at or under 180 degrees, and a piece of at most 90 is
safe. KiCad's check takes them as tracks (the dangling test arcs are reported as dangling tracks). **The plugin and `tools/import_ses.py` both
import by that same call**, so both would get arcs with nothing changed in them.

**What it would take here**: the drawing keeps no arcs, only the chords, so either the passes carry an arc along (`Smooth` and `Relax` know centre
and radius when they make the chords; `Peephole`, `Tidy`, the teardrops and the narrowing come after them), or the writer finds the chord runs again
(as the count above does) and fits the arc they were cut from: the chords stand outside the true arc and touch it at their middles, so the arc goes
through the chords' middles and ends on the straight pieces before and after; then checked against our own rules as an arc cut finer. The second is the
smaller change (`io.Ses` and a switch; the window's drawing and every pass stay as they are), and the session stays valid for any reader that knows
`qarc`. The gain: about half the mainboard's pieces gone, a third on ulx3s, a quarter on Glasgow, and curves KiCad's editor drags as curves; no
connection more or fewer.

### 2026-12-19, 18:15: T40 built as a trial, `we.ses.arcs` (off): the session's curves as arcs (the user: "T40 seems cheaper, let's try that")

**The fit** (`io.Arcs`, called by `Ses.writeSes` for each run of one width when the switch is on). Both makers of a curve (`Smooth.arc`, a rounded
corner; `Relax.arc`, the turn round a disc) cut it the same way: the first and last point on the true arc, between them corners at equal steps on a
circle a little larger, so every chord touches the arc at its middle. So a run of two or more corners that turn alike (within 1e-4) with chords
alike between them gives: half a chord h, the turn t, the radius h / tan(t/2), the corners' circle h / sin(t/2), the centre (each corner's, along
its bisector; averaged, and every corner must be on that circle within 1e-6 mm), the arc's start half a chord before the first corner and its end
half a chord after the last. Where the piece before has less than half a chord left (another arc ended on it, or the line came in from the side),
the arc starts at the first chord's middle and that corner stays; the same at the end. Written as `(wire (qarc LAYER WIDTH from to centre))` in
parts of at most a quarter turn, the paths before and after ending on it; a part whose ends round to one point is left out.

**Two limits**: a radius under 0.05 mm stays as drawn (half of ulx3s' and Glasgow's "curves" are hair's turns with a radius of a few um); and the
arc lies inside the chords by as much as their corners stand off it, so a curve is taken only where that is 1 um or less, the tolerance of our own
session measure ("the router works to one micron"; KiCad's check forgives 5 um). At 6 degrees a step that is a radius up to 0.73 mm; `Relax` cuts
finer where needed (0.4 um), `Smooth` does not, so its wide fillets stay as chords. On the three large boards 98 to 99 % of the chords are in
curves within the limit (measured from the runs' lines); on blinkSP1, with its wide fillets, 58 of 157 runs are over it. **If the gain is wanted
there too**: `Smooth` cutting a wide fillet finer, which changes the drawing (not done).

**Our own reader** (`Check.readSession`, the measure printed at the end of every run) takes a `qarc` as chords of a degree on the arc, the short
way round (`Arcs.chords`); before, it would have failed on one.

**Tests**: `io.ArcsTest` (seven: a rounded corner is one arc between its straight pieces; the same with the points on the arc taken out of the
line; a turn of 200 degrees in three parts; two curves meeting on one straight piece; a corner that stays where its piece is too short; what is no
curve stays; an arc read back) and `SesArcsTest` (blinkSP1 routed, its session written both ways: the same vias, every corner of either within
1.2 um of the other's copper of that net and layer, fewer tracks, the rules kept).

**First boards** (jar `day19/rr-arcs.jar`, `day19/arcs/NAME`, against `day18/bench/d2`; `tools/sescount.py` counts a path's pieces and one an arc,
the teardrops' pieces among them): blinkSP1 3129 tracks to 2084 (153 arcs), km11g-small 10 648 to 7159 (520 arcs); the routing the same (the JSON's
lines, vias and layers), our measure of the session OK on both with the same smallest gaps to 0.1 um.

**A mistake on chatelet, mended at once** (18:11): I started the mainboard with arcs while `mbp.sh`'s three mainboards still ran (55 of 60 GB in
use, 4 GB available); seen in the same command's output, the run and its script stopped by their pids within a minute, its directory removed; the
three runs were not touched. Now `chatelet:day19/arcs-c.sh` waits: the mainboard with arcs (`day18/mba-s0`, against `mbd-s0`) when `mbp-s2` has ended,
Glasgow with arcs (`day17/glasgow-arcs-s0`, against `glasgow-ot-s0`) when `mbp-s3` and `-s4` have, and only before 21:00 (the machines go off about
0:00). On pere since 18:12: the bench and ulx3s whole seed 0 with arcs (`day19/bench-arcs.out`, `day18/ula-s0` against `ulc-s0`).

### 2026-12-19, 18:35: `ses.arcs` on the bench and on ulx3s whole: the same routing, the rules kept, KiCad's report the same count for count

**The bench** (pere, 18:11 to 18:28, `day19/arcs/NAME`, `day19/bench-arcs.out`, jar `rr-arcs.jar`, `-Dwe.ses.arcs=true`): on all nine boards the
JSON's lines, vias and layers are `day18/bench/d2`'s, and our measure of the written session says OK as d2's does. Tracks (a path's pieces and one
an arc; in brackets the paths of one piece, mostly teardrops):

| board | without | with | arcs |
|---|---|---|---|
| ALU | 13 097 (6469) | 11 573 (88 %) | 612 |
| blinkSP1 | 3129 (1010) | 2084 (67 %) | 153 |
| km11g-big | 18 964 (5784) | 12 117 (64 %) | 999 |
| km11g-small | 10 648 (3693) | 7159 (67 %) | 520 |
| Micromouse2026PCB | 2134 (1348) | 2104 (99 %) | 30 |
| omnibone-bareboard | 1281 (221) | 1163 (91 %) | 19 |
| RAM Selector Tree | 23 323 (7006) | 17 363 (74 %) | 1788 |
| ulx3s (the bench's) | 6079 (3249) | 5692 (94 %) | 246 |
| Word of RAM | 2460 (1458) | 2336 (95 %) | 80 |

**ulx3s whole, seed 0** (`day18/ula-s0` against `ulc-s0`, 18:11 to 18:31): routed 493 of 498, 61 a variant, 527 vias: the same. KiCad: 820
`PCB_ARC` and 18 402 tracks where 22 050 tracks (87 %); its report the same in every count (956 violations: clearance 8, edge 46, shorts 4, mask
bridges 199, starved 34, dangling 4; 6 open), none of them at one of our arcs.

**Less than the first look said** (ulx3s: 10 269 of 15 241 pieces, 67 %): that count took every run of like turns, the hair's turns and the wide
fillets too, and did not ask the chords to be alike to 1e-4. What the limits leave out is the next thing to look at if the gain is wanted: `Smooth`'s
wide fillets (cut finer, the drawing changes) and the teardrops, a third to a half of all tracks.

**The suite** (pere, 18:32 to 18:45): off, rc 0, 407 tests (399 and the eight new), 0 failed (`day19/test-arcs-off.out`). With
`-Dwe.ses.arcs=true` (`test-arcs-on.out`): 2 of 407 fail, both because they count the session's wires, which an arc splits:
`RouterTest.teardropsAreWrittenToTheSessionAsTraces` (16 wires of a net where 4) and `IoTest.sessionMeasuredIndependently` (8 wires where 6
traces; its measure itself is OK). No fault of the arcs; the two would count otherwise if the switch became the default.

### 2026-12-19 19:50: the mainboard with `planes.offPads` and `takeBack`, three seeds; the last two stopped

`chatelet:day18/mbp-s0..s2` (jar `day19/rr-t37.jar`, both switches, 8 workers, heat 8, three at once) against `mbg-s0..s2`:

| Seed | Routed | Variants' sum | Vias | KiCad open | Baseline open | Vias on a pad, moved off, left | Time |
|---|---|---|---|---|---|---|---|
| 0 | 1225 / 1243 | 168 | 1928 | 17 in 17 nets | 11 | 26, 10, 16 | 3:10 |
| 1 | 1225 / 1243 | 146 | 1854 | 17 in 13 nets | 11 | 26, 9, 17 | 3:15 |
| 2 | 1227 / 1243 | 166 | 1849 | 15 in 15 nets, 1 starved thermal | 12 | 26, 9, 17 | 3:34 |

In all three the take-back acted and was kept (/mpu/ETH_TRD2 not laid, the neck /mpu/ETH_TRD3 got at J1601 taken back, nine of nine laid). The
baseline leaves 21 vias on a pad (68 before the tidy). So: 4 to 6 connections more open for 4 to 5 vias fewer on a pad. **`planes.offPads` is a loss
on the mainboard**, a draw on ulx3s (16:15). **Seeds 3 and 4 stopped by hand at 19:47** (the user: "If we have three mainboard runs in, and all are
bad- why finish the rest?"; at 3:09 and 2:29 of about 3:15 to 3:35; by the pids of their `mb.sh` and `java`; their directories hold no result): the
two could not have turned three seeds round, and the room let Glasgow with arcs (`day17/glasgow-arcs-s0`, 20 GB) start at 19:48 where it would have
started near 20:50 or not at all. Two lines "mbp-s3/-s4 stopped by hand" stand in `chatelet:day18/results.txt` (they are what `arcs-c.sh` waited for).

**Decided 19:58** (the user, on the summary of both, "Ok, agreed."): `planes.offPads` stays behind its switch, off (`out` in the documentation); `pairs.takeBack`
stays a trial, off. T37 is closed. The same evening's rule (`notes/decisions.md`): a set of runs that decides a question is stopped when its answer
can no longer change, early only for a "no".

### 2026-12-19 20:05: the repository's new name; the pairs page's two pictures drawn again

The user: the repository is now `rubberrouter` (was `topologicalrouter`); the root page of the documentation should link to it; and the page
"Differential pairs" shows the mainboard round U1 with the pairs as they were before the tidying.

- `origin` set to `git@github.com:fjalvingh/rubberrouter` (it answers: `main` at 17cf615, so `0a3d7da` is not pushed). The address changed in
  `Version.HOME`, the README and the two pages that link the releases; `docs/index.md` links the repository under the introduction and where it names
  "the source repository".
- `docs/using/pairs/pcie-pairs.png` and `eth-pairs.png` (of 2026-12-15) are replaced by `pcie-pairs.svg` (32 kB; 136 -139 156 -114) and `eth-pairs.svg`
  (15 kB; 100 -97 120 -75), by `tools/pictures/BoardPicture` from the run the examples page is drawn from (`day18/mbt-s1/tidied-d2.ses`, jar `rr-d2.jar`),
  so the documentation shows one routed mainboard. The captions written against the new pictures and the session (TRD2 on the top layer only; TRD0, 1
  and 3 on the bottom, one via a trace; 0.1 mm stretches at the pins). Not from today's defaults (`mbg-s1`): the examples page would then show another
  board; drawing all of them again from `mbg-s1` is a job of its own.

### 2026-12-19 20:12: every picture of the mainboard and ulx3s drawn again, from the runs with today's defaults

The user: "I would really like to do 4" (all mainboard pictures from today's defaults). `tools/pictures/BoardPicture`, jar `day18/rr-d2.jar`:

- **The mainboard from `day18/mbg-s1`** (seed 1, the defaults of 2026-12-19: 1231 of 1243, 1891 vias, KiCad 11 open and no error, 2:34 beside `mbb-s1`):
  `docs/examples/mainboard.svg`, `-bga`, `-eth`, `-pcie`; `docs/using/pairs/pcie-pairs.svg`, `eth-pairs.svg` (the same views as at 20:05; the pairs are
  laid as in `mbt-s1`, the captions hold); and `docs/using/bga/bga-whole.svg` (U1 with 1.2 mm round it) and `bga-corner.svg` (138.3 -149.3 150.3 -137.3),
  which replace the PNGs of 2026-12-15, drawn before the tidying.
- **ulx3s from `day18/ulc-s3`** (seed 3, the best of the five: 493 of 495, 528 vias, KiCad 3 open: U1's A18 (FPDI_CEC) and B11 (GP0) and one joint of
  +3V3; 48 starved thermals; 35 minutes beside `ulc-s4`): `ulx3s.svg`, `ulx3s-bga.svg`. The page's sentence on which balls the pairs shut in is taken
  out: not looked at for this run.
- km11g-big and blinkSP1 stay: the bench is the same with today's defaults (`bench/d2`).
- The examples page's figures follow the runs (five seeds: the mainboard 11 or 12 open, ulx3s 3 to 6). The pairs' coupling on the mainboard in KiCad is
  93 % in `mbg-s1` as in `mbt-s1`. Left as they are: `docs/using/planes/gnd-plane.png` (KiCad's fill) and the windows' screen shots.

### 2026-12-19 20:16: T38, the deciding experiment: KiCad counts a trace from a starved pad into the fill as a spoke

The question put before it: does KiCad's `starved_thermal` go for a pad that gets a short trace of its net from its centre into its zone's fill, where
the first look (18:00) found room? Measure: the starved count drops by the pads given a trace, no other count rises, as many connections open.
Scratch: `tools/spoketry.py` (spokeroom.py, writing the traces it finds: the zone's spoke width, the pad's centre to 0.05 mm past where the fill
starts), `tools/spokeadd.py` (adds them as tracks to a copy of the checked board, fills the zones again), `tools/spokecmp.py`; then `kicad-cli pcb drc
--refill-zones` as `kicad_check.sh` does.

| Board (the run) | Starved before | Traces added | Starved after | Of the pads given a trace, still starved | Other counts | Open |
|---|---|---|---|---|---|---|
| ulx3s (`day18/ulc-s3`; `day19/t38`) | 48 | 31 at 30 pads | 13 | 0 of 31 | none changed | 3, 3 |
| Glasgow (`day19/gl-ot/s0`; `day19/t38g`) | 82 | 33 | 48 | 0 of 33 | clearance 0 to 2, hole clearance 1 to 2 | 9, 9 |

- **Yes: every trace counted**, 64 of 64. So T38 can be built: about two thirds of ulx3s' starved thermals and four in ten of Glasgow's are in reach
  (the mainboard has none).
- Five more went without a trace on their layer: three through-hole pads of ulx3s (J1-37, J2-22, J2-38) starved on B.Cu whose trace is on F.Cu (KiCad's
  count does not ask which layer the track is on; no copper was added on B.Cu, so the router should give such a pad a trace on each layer it is
  starved on, not lean on this), and C58-2 (ulx3s) and C190-2 (Glasgow), not looked at.
- Glasgow's three new errors are the scratch tool's: it keeps 0.1 mm from other copper and does not know the hole clearance (0.16) nor a net's own
  clearance (a GND trace 0.153 from a via's hole, 0.06 from U40's pad 4, 0.078 from a track). The router has the rules; a build must hold them exactly.
- For a build (not started): the router must know where the fill is and where its spokes are (its own estimate of the fill, `plan`'s plane groups, or
  the zone's settings: the thermal gap and spoke width are in the board file); the trace is laid after the last pass, as a trace of the plane net.

**T40, the two counting tests (20:21).** `RouterTest.teardropsAreWrittenToTheSessionAsTraces` writes its two sessions with the curves as chords whatever
the switch says (it counts the teardrops' wires); `IoTest.sessionMeasuredIndependently`, which goes through the program, asks for six wires and traces
with the switch off and six or more with it on. With `-Dwe.ses.arcs=true` the whole suite: 407 tests, 0 failed (`day19/test-arcs2-on.out`); the two
tests with it off pass (`test-arcs2-off.out`).

### 2026-12-19 20:50: the pictures with true arcs; the root page's process picture; the detailed one brought up to date

**The pictures drawn with arcs** (the user, on the pictures being of sessions with chords: "Yes, do that; it would show the actual proper look").
`Check.Wire` has a fifth part, `centre` (null for a line; for a `qarc` the arc's centre, the points its chords of a degree as before), and
`tools/pictures/BoardPicture` writes such a wire as the picture's own arc (`a r r 0 0 sweep dx dy`; the board's counter-clockwise is the picture's
sweep 0; the radius to 0.1 of a unit). A session without arcs gives the page's files byte for byte (blinkSP1, km11g-big from `bench/d2`). The suite
after the reader's change: 407, 0 failed (`day19/test-pic-off.out`). Looked at large, side by side: the chords show kinks (their corners rounded
to the picture's 0.01 mm), the arcs are round and turn the right way.

- blinkSP1 and km11g-big from `day19/arcs/` (the bench with arcs, the same routing as `bench/d2`): 27 kB where 29, 188 where 198.
- **ulx3s seed 3 routed again with arcs** (`day18/ula-s3`, jar `day19/rr-arcs.jar`, alone on pere, 22:45): the same routing as `ulc-s3` (493 of 495,
  528 vias, the variants' 37), KiCad's report the same count for count (967 lines, 3 open, 48 starved); 778 arcs, 17 739 straight tracks where
  21 558. Its two pictures drawn from it (the whole board 271 kB where 269: an arc is longer to write than two short steps; the BGA 58 where 72).
- The mainboard waits for `chatelet:day18/mba-s0` (seed 0 with arcs, about 22:00); the page will then show seed 0, whose figures are seed 1's.

**The root page's picture** (the user: its arrows are misaligned, it speaks of problems, it holds implementation details; "it should just give an
overview of the routing process"): `docs/overview.svg`, seven steps of one or two lines, no class names, the arrows drawn as a line and a
triangle. **The detailed `routing-explained/pipeline.svg`** (the user: "if you do documentation it needs to be correct ;) So yes, let's fix it to
the current state of affairs") drawn again from the code as it is: one routing is steps 2 to 5 (`Router.routeOnce`), done twice on a board with
pairs (`PairsFirst`); the pairs made wide nets in the preparation and split at the end of the finish; the repair's rounds end with the settle;
give-back, last fill, slide and the planes' join at a variant's end (the order in `Router`: `giveBack`, `fillLast`, `Slide.slide`, `fillLast`,
`joinPlanes`); the unused dog-bones and ways out left off; then the tidy pass (`PeepholePass`) and the writing. The sentence under it, section 12
of that page and the architecture page's one picture follow. **Not gone through**: the rest of the two pages (the architecture's section 3, "the
pipeline in detail", is older than the pairs' two stages and the tidying).

### 2026-12-19 21:40: the mainboard with arcs in KiCad; its pictures drawn from it

`chatelet:day18/mba-s0` (seed 0, `-Dwe.ses.arcs=true`, jar `day19/rr-arcs.jar`; 2:42 beside the last `mbp` seeds and Glasgow) against `mbd-s0`:
the same routing (1231 of 1243, the variants 128 [19, 13, 17, 19, 13, 10, 17, 20], 1891 vias), **KiCad no error, 11 open in 11 nets, its report the
same count for count** (37 lines, 11 unconnected; the pairs coupled 93 %). The session: 34 653 straight tracks and 4127 arcs, 38 780 where 63 008
(62 %). The session is copied to `day19/mba-s0/`.

All eight pictures of the mainboard (`docs/examples`, `docs/using/pairs`, `docs/using/bga`) drawn from it with true arcs; the pair views are as in
seed 1, the captions hold. The examples page says seed 0's time (2 h 42 min, other runs beside it) and that the sessions were written with arcs; the
switch's table in `docs/switches/drawing` has the mainboard's row. Still running: `chatelet:day17/glasgow-arcs-s0` (since 19:48).

### 2026-12-19 23:00: Glasgow with arcs in KiCad

`chatelet:day17/glasgow-arcs-s0` (seed 0, `-Dwe.ses.arcs=true`, jar `day19/rr-arcs.jar`; 3:09:26, ended 22:58) against `glasgow-ot-s0`: the same
routing (1322 of 1331, the variants 107 [17, 14, 9, 9, 14, 13, 16, 15]), **KiCad 9 open in 9 nets, hole clearance 1, starved thermals 82: every
error count as without**. The report has 227 entries where 226: **one copper-sliver warning more** (2 where 1, both "Copper sliver (B.Cu)"; KiCad's
report gives a sliver no place and no items, so which of the two is new is not known). A sliver is in a zone's fill; the likely cause is that the fill round
an arc track is not the fill round its chords to the last micrometre (not shown: the place was not looked for). The session: 38 789 straight tracks and 2119 arcs, 40 908 where
47 412 (86 %).

That ends T40's runs: ulx3s (two seeds), the mainboard and Glasgow whole through KiCad, all the same routing; ulx3s and the mainboard the same
report count for count, Glasgow one sliver warning more. What `ses.arcs` owes still is the user's look inside the editor. Nothing runs on chatelet
or pere after this (both go off about 0:00).

### 2026-12-21 12:30: T38's first step: is the router's picture of the fill and its spokes near enough to KiCad's? Not as it was; near with three mends

(The user, from France: chatelet away for a day or two; "Ok, let's do that". On pere only, no long runs.) The question: for each plane pad
joined by spokes, does the router's own estimate (`plan.Planes`, the fill and the spokes it lays) give the count KiCad gives? Measure: per pad
and layer, the router's count against KiCad's, on ulx3s' finished runs (`day18/ulc-s0`, `s1`, `s3`); and how many of KiCad's starved pads
the router names (count 1), and how many it names wrongly.

Scratch (`day21/t38/`): `Planes.Count` keeps the spokes laid per pad and layer (`spokes`, a report only); `bench.SpokeCount` (scratch, in
`day21/t38/src`) runs `Planes.count` on a run's session; `kspokes.py` counts KiCad's way on the filled board (the crossings of the pad's outline
with the fill's, halved, then the net's track pieces from the pad into the fill), which names 39 of KiCad's 47 starved pads of seed 3 and 2
more: near enough to be the reference; `cmp2.py`, `plot.py` (the router's fill against KiCad's round one pad, `d2.png`, `four.png`).
Scratch switches in `Planes`, not to keep as they are: `we.planes.spokeDebug=PAD`, `we.planes.spokeModel=BITS`.

What the pictures showed (seed 3): **D2-1**, a row of GND pads 2.54 apart in a channel: their gaps nearly meet, KiCad's spokes run pad to pad
and join the fill at the row's end; the router keeps a spoke only if its end is in the fill, so none. **J1-4**: a spoke from one header pin to
the next of its net, the same. **H2-1**, a round pad: KiCad's spokes at 45 degrees (the pad's default angle), the router's along its axes.
**C3-2**: a piece of KiCad's fill the router does not have (not found why). And KiCad counts a track of the net from the pad into the fill
as a spoke, the router does not.

| model (`spokeModel`) | seed 3: counts the same (of 155) | router names starved / of them right / KiCad's found | seed 0 (of 156; 33 starved) | seed 1 (of 156; 41) |
|---|---|---|---|---|
| as it was (0) | 61 | 74 / 21 / 21 of 47 | 40; 68 / 12 / 12 | 38; 83 / 18 / 18 |
| end tested on the fill before the least width is taken (1) | 78 | | | |
| a spoke also kept whose end is in another pad's spoke (2) | 113 | 74 / 31 / 31 | | |
| 2 and round pads at 45 degrees (6) | 123 (spokes only) | 66 / 34 / 34 | | |
| 6 and the net's trace pieces from the pad into the fill (14), against KiCad's spokes and tracks | 121 | 47 / 34 / 34 of 47 | 120; 36 / 23 / 23 of 33 | 120; 39 / 28 / 28 of 41 |

(1 with 2 is worse, 83: too generous.) **So**: as it was, the router's picture is not near enough to place T38's traces by (it names 21 of
47, and 53 wrongly). With the three mends (model 14) it agrees on about 77 % of the pads on three seeds and names about 70 % of KiCad's starved
pads, about 70 % of what it names being right. Of the 13 it misses on seed 3, five are where my KiCad count and KiCad's own report differ;
the rest: C16-2 and D0-1 (0 against 1, the C3-2 kind), C28-2, C54-2, J1-21 B.Cu, LCD1-1 (2 against 1), GPDI1-0 (an oval shield pad, 4
against 2). Wrongly named: three pins of J1 / J2 on In1.Cu (oval on the inner layer), four U1 / U8 balls KiCad has no spoke at, D7-1, U10-4.
A trace given where KiCad did not need one costs some copper and nothing else; a pad missed stays starved.

The mends would change `Planes.count` for every caller (the peephole pass asks it whether a plane is parted), so a build keeps them to T38's own
use or behind its switch. Nothing committed.

### 2026-12-21 14:45: T38 built as a trial, `we.planes.spokeTraces` (off): ulx3s' starved thermals 48 to 20 on a whole run, nothing else changed

(The user: "Yes", to building on the mended model.) `SpokeTraces`, the last thing done to a result (after `PeepholePass`): `Planes.starved`
(the three mends of 12:30, kept to T38's own use: `Planes.count` is as it was) names the pads with one spoke; each gets, on each layer it is
short on, straight traces of its net as wide as the net's traces from its middle (its anchor if it has one), one of 24 directions, the shortest
first, ending 0.1 mm inside the fill at most 1.5 mm past the rim, crossing at least 0.1 mm outside the fill (not along a spoke), checked by
`Drc.checkFor` (the margin in), two of one pad 40 degrees apart. The teardrops count as the session writes them (fans of traces).

Two mends found on the way, by drawing the cases from KiCad's board (`day21/t38/kplot.py`): (1) a trace ended in a piece of the estimate's fill
that KiCad has not, or only as a sliver (J2-4 F.Cu, C3-2 B.Cu): **a trace ends only in a piece that touches two or more items of its net or is
1 mm^2 or more** (`Planes.FIRM`); (2) SD1-6 (ulx3s, seed 1): a trace ended under one of ulx3s' 32 rule areas that keep the pour out and let traces
through; **the KiCad reader keeps those** (`Board.noFill`, only T38's estimate leaves them out: taking them out of the pours would change where the
plane vias go, the routing of a bench board).

Placed on the finished runs' sessions (`SpokeTry`, scratch), the traces added to copies of KiCad's boards (`spokeadd.py`, `kcheck.sh`, `after.py`):

| ulx3s run | KiCad starved before | named | traces (pads) | starved after | of KiCad's starved given a trace, mended | other counts |
|---|---|---|---|---|---|---|
| `ulc-s0` | 34 | 37 | 32 (28) | 11 | 22 of 22 | the same |
| `ulc-s1` | 43 | 37 | 33 (28) | 18 | 25 of 25 | the same |
| `ulc-s3` | 48 | 46 | 37 (32) | 20 | 27 of 27 | the same |

(Before the two mends seed 3 had 19 left and 4 new dangling tracks; seed 1 one dangling more.) Left on seed 3: 11 pads the estimate does not
name, 7 named with no room found, 2 mended as a side effect.

**The whole run** (pere, 14:16 to 14:38, `day21/t38/run-s3`, jar `rr-t38.jar`, seed 3 with the switch): the session is `ulc-s3`'s, every wire
and via, with 37 wires more (63 mm; "spoke traces: 46 pads short of spokes on a layer (46 lacking); 37 traces laid at 32 pads; 4.2 s"). KiCad
(`run-s3/kicad_check.out`): starved thermals 48 to 20, every other count the same, 3 open as before. 22:10 wall, 9.3 GB resident (`ulc-s3`
7.2 GB; a single run, not looked at).

Tests: `SpokeTracesTest` (a pad with one spoke found and given a trace, after which it has two; none where there is no room; the pass on a routed
board adds one wire of the pad's net); the suite 410, all pass, with the switch off. **The bench with it off** (pere, 14:25 to 14:47,
`day21/t38/bench-off`, two at a time): all nine byte for byte as `day18/bench/d2`. **The suite with it on** (`JAVA_TOOL_OPTIONS`,
`day21/t38/suite-on.out`): 409 of 410; the pass ran in 190 routings, laid traces only in its own test, which failed because the routing had laid the
trace already; the test now holds either way (passes off and on).

## 2026-12-21 15:30: T38, the estimate counted as KiCad counts

The pads the estimate missed (about 11 a run) were studied against KiCad 10's own check (`DRC_TEST_PROVIDER_ZONE_CONNECTIONS::testZoneLayer`)
and its filler. What the estimate did otherwise than KiCad (`Planes`, T38's path only; the plane count of the routing is not touched):

1. **Its spokes all started at the pad's middle**, so a pad's spokes were one piece of fill through the pad. KiCad's go a little way into the pad
   (J3-1, ulx3s seed 3: the fill reaches 0.3 mm into the 1.7 mm pad, not its middle). A spoke now goes 0.01 mm into its pad (`INTO_PAD`).
2. **A spoke into an island that joins only one item does not count** ("we *are* that item"): KiCad counts such spokes only when the pad has
   no other. The estimate looks up the piece of fill each spoke lands in; a piece touching fewer than two items of the net is an island. (Without
   1 this could not act: every pad's spokes were one piece.)
3. **KiCad finds a spoke halfway across the gap** (the pad grown by half the thermal gap, crossings of the fill's outline): the piece is looked
   up at that point of the spoke.
4. **A trace counts from inside the pad grown by half the gap** (not the pad itself), and only where the spokes fall short.

A pad's own `thermal_bridge_angle` is now read from the KiCad board (`Pad.spokeAngle`), and the estimate lays its spokes at that angle; without
one, KiCad's default (45 degrees for a round pad, along the sides for any other). ulx3s' pads give none; Glasgow's give 32 (all 45). Trying
KiCad's default of 90 as if given on every ulx3s pad changed J3-1, C3-2 and three J1/J2 pins on In1.Cu: the candidates were the same to 1e-14 mm,
test points lying on an edge of the fill; the default stays the code it was.

On ulx3s' finished runs (`StarvedList`, `cmp2.py`; KiCad's starved lists from `day18/ulc-s*/kicad`):

| estimate | seed 0: named, of them KiCad's (of 33) | seed 1 (of 41) | seed 3 (of 47) | KiCad's found | named right |
|---|---|---|---|---|---|
| committed (a3e698b) | 37, 24 | 37, 28 | 46, 34 | 86 of 121 (71 %) | 86 of 120 (72 %) |
| 2 and 3 (spokes still joined through the pad) | 29, 23 | 40, 33 | 45, 37 | 93 (77 %) | 93 of 114 (82 %) |
| 1 to 4 | 43, 26 | 49, 35 | 54, 40 | **101 (83 %)** | 101 of 146 (69 %) |

A pad named in error gets a trace it did not need, no more. The traces placed (`SpokeTry`, on copies through KiCad, `kcheck.sh`;
`day21/t38/k4-*`, `k6-*`), no other count of KiCad's changed in any:

| ulx3s run | KiCad starved before | committed: traces (pads), starved after | 2 and 3 | 1 to 4 |
|---|---|---|---|---|
| `ulc-s0` | 34 | 32 (28), 11 | 27 (24), 12 | 38 (34), **9** |
| `ulc-s1` | 43 | 33 (28), 18 | 35 (30), 14 | 42 (36), **9** |
| `ulc-s3` | 48 | 37 (32), 20 | 37 (32), 17 | 43 (38), **15** |
| sum | 125 | 102, 49 | 99, 43 | 123, **33** |

With 1 to 4 (`after.py`): every trace given to a pad KiCad reported mended it, 87 of 87; no pad newly starved; 36 traces at pads KiCad did
not report (the J1/J2 pins on In1.Cu every run, GPDI1's mounting pads, small capacitors). Of the starved pads left, 14 were named with no room
found (2, 4, 8; J1-37/38, C3-2, C30-2, C54-2, C58-2 among them), 15 not named (6, 4, 5: C16-2, C28-2, C55-2, D0-1 and U8-10 F.Cu every run).

Test: `SpokeTracesTest.aSpokeIntoAnIslandDoesNotCount` (a spoke into a piece closed by another net's trace does not count while the pad has one
into the fill that joins another pad; without that pad both count).

## 2026-12-21 15:45: T38, ulx3s whole, five seeds

`day21/t38/seeds.sh` (pere, 14:57 to 15:44, two at a time, `-Xmx6g`, jar `rr-t38b.jar` = a3e698b, the estimate as committed), each against its
`day18/ulc-sN` (the session's wire and via lines; KiCad's report but for the starved and the track counts; `seeds.out`), seed 3 from 14:16
(`run-s3`):

| seed | pads short (the pass) | traces laid (pads), mm | session | KiCad starved | other counts | open | time, resident |
|---|---|---|---|---|---|---|---|
| 0 | 37 | 32 (28), 53.4 | 32 lines added, none gone | 34 to 11 | the same | 6 | 21:37, 5.5 GB |
| 1 | 37 | 33 (28), 52.4 | 33 added, none gone | 43 to 18 | the same | 5 | 22:13, 5.5 GB |
| 2 | 53 | 49 (44), 79.6 | 49 added, none gone | 43 to 17 | the same | 5 | 24:01, 7.2 GB |
| 3 | 46 | 37 (32), 63 | 37 added, none gone | 48 to 20 | the same | 3 | 22:10, 9.3 GB |
| 4 | 39 | 36 (30), 64.8 | 36 added, none gone | 38 to 11 | the same | 4 | 19:28, 6.5 GB |
| sum | | 187 | | **206 to 77** | | | |

Seeds 0, 1 and 3 give in the whole run what the traces placed afterwards gave (11, 18, 20): the pass is what `SpokeTry` does. The pass takes 4
to 5 s.

With the estimate as KiCad counts (15:30), the traces placed afterwards on the same five runs: 34, 43, 43, 48, 38 to **9, 9, 8, 15, 7** (206 to
48; `k6-*`), every trace at a pad KiCad reported mending it, no pad newly starved, no other count changed.

**Confirming whole runs** (`seeds2.sh`, pere, 15:58 to 16:22, jar `rr-t38c.jar` with the estimate as KiCad counts): seed 0, 38 traces, KiCad 34 to
**9** as by script, every trace the script's but one; **seed 2, 52 traces, 43 to 14, where the script gave 8.** Half of seed 2's traces differ, all
on B.Cu: the pass missed C1-2, C5-2, D21-2, J3-1, U10-4 and U7-4, which KiCad reports, and named five pads it does not (`tmatch.py`). The result
and the session hold the same copper (every wire, the vias to 0.001 mm). The cause: **the pass built its estimate on the result's board**, and a
routing with pairs carries stage 2's board (`PairsFirst.into`: `new RoutingResult(r.board, ...)`), on which the pairs laid first are obstacles,
their vias with the clearances they were laid at. The pass now builds on the board as given, with the result's vias as pads and its teardrops as
copper, as the script does (`SpokeTraces.board(given, r)`); test `thePassGoesByTheGivenBoard` (a result whose board carries another net's copper:
the same traces as without it; it fails with the result's board). Seeds 0 and 2 again with it (`seeds3.sh`, 16:26 to 16:51, jar `rr-t38d.jar`):
seed 0 34 to **9**, seed 2 43 to **8**, every trace the script's (38 of 38, 52 of 52), nothing else changed; 21:07 and 24:40, 5.7 and 6.5 GB. The
suite (412) with the switch off passes.

## 2026-12-21 17:50: T38 on Glasgow (pere), the trace's end, the via's hole

Chatelet is away; the user: start on pere, and the machine is mine from 17:50 to 9:00 on 2026-12-22. Glasgow's stored runs on pere are
`day17/glasgow-ow-s0..s2` (2026-12-17's switches, before `leaveWays`; enough to judge the estimate against KiCad). By script (`chk*.sh`,
`kcheck2.sh`, `after.py`), the traces added to copies of KiCad's boards:

| version | Glasgow s0, s1, s2 starved (109, 99, 99) | new KiCad errors | ulx3s s0..s4 (206) |
|---|---|---|---|
| 6691aac | 57, 54, 63 (174); named 130, 120, 122, of them KiCad's 104, 94, 94 (95 %) | a dangling GND track (C224-2, B.Cu) on every seed; on s0 a hole clearance (0.156 where 0.16, a GND trace by a +3V3 via) | 48 |
| + a piece kept only where an item of the net is anchored (a pad, a via's middle, a trace's end) | 64, 59, 68 | the same | 70 |
| + the vias the pass adds given their hole clearance | | hole clearance gone | the same |
| **+ a trace ends only in a piece of 1 mm^2 or more** (not also in a smaller one touching two items) | **46, 44, 56 (146)** | none but copper slivers, 2 more on s0, 1 on s1 (a warning; KiCad gives no place) | **48** (9, 9, 8, 15, 7) |

The dangling track: C224-2's trace ended in a small piece of the estimate beside Y3's GND trace and via; KiCad has no fill there (the zone's
outline covers it). KiCad keeps a piece that holds an anchor of the net (a track's end, a via's middle); the via's middle lies in C226-1's thermal
gap, so the piece holds none and is taken away. The anchor rule as tried counted the via's disc, which the estimate's piece includes, so it did not
find this one, and it cost elsewhere: taken out. The rule kept: a trace ends only in a piece of 1 mm^2 or more. The hole clearance: the check the
pass uses takes a via's hole clearance from the pad's `clearance`, which the router's own fan-out vias have (`Fanout`) and the result's vias the
pass made pads of did not; now each gets `rules.viaClearance` (`SpokeTraces.board`). Jar `rr-t38e.jar`.

Started 17:51: `gw.sh`, Glasgow whole seed 0 with today's defaults (`-Dwe.pairs.stop=false`), without and with the switch, at once, heat 8,
`-Xmx18g` each. The slivers: `sliver.py` halves seed 0's traces through KiCad (`sl0.out`).

**The slivers** (`sliver.py`, halving seed 0's 82 traces through KiCad, 18:00): U24-12 and U25-12 (GND, B.Cu), each a trace at about 20 degrees
from the pad's own trace to its via; the copper between the two is KiCad's sliver (it looks for angles under 20 degrees). A trace now keeps
`BESIDE` from the traces that leave its pad already (two new traces of a pad keep `APART`, 40 degrees, as before). By script on the eight stored
runs (`chk-a4`, `chk-a5`):

| `BESIDE` | Glasgow s0, s1, s2 starved left | new KiCad warnings | ulx3s s0..s4 left |
|---|---|---|---|
| none | 46, 44, 56 (146) | 3 copper slivers | 9, 9, 8, 15, 7 (48) |
| 40 degrees | 59, 57, 65 (181) | none | 10, 10, 9, 15, 9 (53) |
| **25 degrees** | **52, 50, 61 (163)** | none | **9, 10, 9, 15, 8 (51)** |

25 degrees kept (jar `rr-t38f.jar`). Glasgow by script: 307 starved to 163, no new error or warning; ulx3s 206 to 51. (`gw.sh`'s run with
the switch has `rr-t38e.jar`, before this rule.)

**18:45: the run without the switch stopped** (the user: why check the switches off all the time). The pass runs after the routing, so a run with
it is the run without it plus the traces; Glasgow's baselines with today's defaults are chatelet's `day17/glasgow-ot-s0..s2`, to be compared when
it is back; the suite off is not owed for changes only on the switch's path. `gw-off` had run 55 min (20 GB). The night's queue (`night2.sh`, jar
`rr-t38f.jar`, from 18:46): ulx3s whole seeds 0..4 with the switch (against `day18/ulc-s*` and the script's traces), then Glasgow seeds 1 and 2
with it, both at once, then the suite with it on; `gw-on` (seed 0, `rr-t38e.jar`) goes on.

**The night's whole runs** (pere, with the switch only):

| run | jar | traces (pads) | KiCad starved | other counts | against |
|---|---|---|---|---|---|
| ulx3s s0..s4 (`run4-s*`, 18:46 to 20:07, two at a time beside Glasgow) | `rr-t38f.jar` | 37, 39, 50, 42, 39 | 34, 43, 43, 48, 38 to **9, 10, 9, 15, 8** (206 to 51) | the same as `day18/ulc-s*` | every trace the script's (37, 39, 50, 42, 39 of as many) |
| Glasgow s0 (`gw-on`, 17:51 to 20:34, 2:44, 20.5 GB) | `rr-t38e.jar` (before `BESIDE`) | 54 (54); 101 pads named | **43** (chatelet's `glasgow-ot-s0`: 82) | 9 open (as `ot-s0`), 1 hole clearance (as `ot-s0`), 1 copper sliver, 3 dangling tracks, 2 dangling vias; to compare with `ot-s0` when chatelet is back | |

| Glasgow s1 (`gw1-on`, 20:35 to 23:02, 2:27, 20.5 GB) | `rr-t38f.jar` | 53 (53); 114 pads named | **57** (pere's older `ow-s1`: 99) | 5 open, 1 hole clearance (H5, as every run), no sliver, 3 dangling tracks (signal nets near 158,109: not the traces), no dangling via | |
| Glasgow s2 (`gw2-on`, 20:35 to 22:49, 2:14, 20.4 GB) | `rr-t38f.jar` | 61 (61); 121 pads named | **52** (`ow-s2`: 99) | 7 open, 1 hole clearance (H5), no sliver, 2 dangling tracks (signal nets), 2 dangling +3V3 vias | |

No sliver and no dangling item on a trace the pass laid, in any of the three; `gw-on`'s one sliver is with the jar before `BESIDE`. Whether the
open, dangling and via lines are as without the switch is for chatelet's `glasgow-ot-s0..s2` (lines only added), when it is back. The suite with
the switch on from 23:03.

## 2026-12-22 08:45: T38 on CPArti by script (pere)

`day21/t38/chk4.sh` (chk3.sh on `day17/cparti-c0..c2, m1, m2`), `rr-t38f.jar` (= 9048da7) with the scratch `cls5`. `kcheck2.sh` now copies the
board's `.kicad_dru` too: without it the copy lost CPArti's skew rules (the first try: `skew_out_of_range` 68 to 0, the script's, not the traces').

| run | named | traces (pads) | KiCad starved | other lines | mended / named, no trace / not named / given one, still | traces at pads not starved |
|---|---|---|---|---|---|---|
| c0 | 50 | 33 (33) | 51 to 25 | none | 26 / 15 / 6 / 0 | 7 |
| c1 | 57 | 41 (41) | 54 to 27 | 1 dangling track more (R22-2 B.Cu) | 26 / 14 / 7 / 1 | 14 |
| c2 | 56 | 37 (37) | 50 to 29 | 1 dangling track more (C41-1 F.Cu) | 21 / 15 / 8 / 1 | 15 |
| m1 | 53 | 35 (35) | 45 to 27 | none | 18 / 14 / 8 / 1 (C48-1 F.Cu) | 16 |
| m2 | 52 | 33 (33) | 47 to 26 | none | 21 / 16 / 5 / 0 | 12 |

Five runs 247 to 134; the estimate names 86 % of KiCad's starved pads, but 64 of its 179 traces go to pads KiCad did not report (Glasgow and
ulx3s far fewer). **Two traces dangle** (c1 R22-2, c2 C41-1): drawn with KiCad's fill (`kplot.py`), each ends where KiCad has no fill at all, not
in a small piece KiCad takes away; the router saw fill there. CPArti's GND zones have their own least widths (F.Cu 0.25, B.Cu 0.145, In1 0.175)
and its `.kicad_dru` holds only skew rules. Not yet found why; to study before the switch is offered on CPArti (the window ended 9:00).

## 2026-12-22 09:00: T38, CPArti's two dangling traces and one that did not count (pere; the user: "Work out why we have dangling traces", then "why not fix it now?")

**The dangling traces (c1 R22-2 B.Cu, c2 C41-1 F.Cu): the vias' hole clearance.** The router's fill (`StarvedWkt`, `plot2.py`: `kplot.py`
with KiCad's fill made again) against KiCad's: at C41-1 the trace ends in a strip of the router's fill beside a +3V3 via (205.201, 59.674);
KiCad's fill keeps 0.179 from that via, the router's 0.127 (the class clearance). CPArti's hole clearance is 0.254: from a 0.3 drill in a 0.45
via, 0.179 beyond the ring. At R22-2 the router's fill keeps a channel of 0.296 between two LED vias 1 mm apart (KiCad's: about 0.19), so it
lays C54-1 a spoke down into it that KiCad does not, and the trace ends in that spoke. Glasgow (0.16) and ulx3s (0.2) ask less. **Mend**
(`Planes`, the estimate only, `sink != null`): each item keeps its own ask (`Item.own`: a via `max(clearance, Rules.viaClearance)`, a pad or
obstacle its `clearance`) where that is more than the classes'. CPArti `cq-*`: no dangling track, 247 to 133; Glasgow and ulx3s (`a6-*`) as
before (52, 50, 61; 9, 10, 9, 15, 8).

**C48-1 (m1): a trace that joins but does not count.** Its end lay 0.1 inside the router's fill along the trace but only 0.014 from the fill's
edge sideways (a neck between the gaps of C48-1 and C46-1, 1.5 apart); KiCad's fill ended 0.015 short of it. **Mend** (`SpokeTraces.reach`,
`DEEP` 0.05): a way whose end lies 0.05 inside the fill every way (going on along the fill until it does) before any other; the others, with
their old length, after. Dropping the others outright (`rr-t38h`, `a7-*`) cost Glasgow 53, 52, 64 (5 traces fewer); with them after (`rr-t38i`):

| runs (by script) | starved | traces given that did not count | other lines |
|---|---|---|---|
| CPArti c0, c1, c2, m1, m2 (`cs-*`) | 51, 54, 50, 45, 47 to 25, 27, 29, 25, 26 (247 to 132) | 0 | none |
| Glasgow ow-s0..s2 (`a8-*`) | 109, 99, 99 to 52, 50, 61 | 0 | none |
| ulx3s ulc-s0..s4 (`a8-*`) | 34, 43, 43, 48, 38 to 9, 10, 9, 15, 8 | 0 | none |

Both mends act only with the switch on (the off side runs no line of them). The suite with the switch on: 412, 1 skipped (the test that assumes it off), no failure (09:33).

### 2026-12-22, 10:00: T40, `ses.arcs` looked at inside the editor: fine

The user opened ulx3s seed 0 with arcs (`day18/ula-s0/kicad/ulx3s.kicad_pcb`, a copy in the session's scratch; 820 arc tracks, 18 402
segments, the session imported by the same call as the plugin's, the zones filled) in pcbnew 10 and looked at it: "It looks fine." That
was the last thing `ses.arcs` owed; whether it becomes the default is the user's.

### 2026-12-22, 10:15: `ses.arcs` the default

The user, asked whether `ses.arcs` should be the default: "Yes". `Ses.ARCS` is on unless `-Dwe.ses.arcs=false`; its lines in `docs/switches/`
(the drawing page, the index, the new switches) and the examples page say so; `tools/docs-check.sh` OK.

- The suite with it on by default (pere, 10:00 to 10:06, `day22/test-arcs-default.out`): rc 0, 412 tests, 0 failed, 0 skipped.
- The bench (pere, 10:07 to 10:14, jar `day22/rr-arcsdef.jar`, the defaults, no property; `day22/bench.sh`, two at a time, 6 GB each;
  `day22/bench/arcsdef`, `day22/bench-arcsdef.out`): all nine sessions byte for byte `day19/arcs`'s (`rr-arcs.jar` with `-Dwe.ses.arcs=true`,
  the same routing as `day18/bench/d2`), every one complete but ulx3s' part (219 of 607, as before) and our measure OK. Times: km11g-big 264 s,
  RAM Selector Tree 201, ulx3s 176, km11g-small 57, ALU 12, blinkSP1 5, the rest under 3.

**The bench's reference is now `day22/bench/arcsdef`**; `day18/bench/d2` is the same with `-Dwe.ses.arcs=false`.


## 2026-12-22, 10:20: T38, Glasgow whole against `glasgow-ot-s*`: lines only added (pere; the user: "Let's finish T38", 40 GB until 12:00)

Chatelet is still away, but pere holds copies of `glasgow-ot-s0..s2`'s KiCad boards and reports (`day19/gl-ot/sN/kicad`). Compared with the
three whole runs with the switch (`day21/t38/gw-on`, `gw1-on`, `gw2-on`); the scratch tools `day22/t38/cmp.py` (every track, arc and via of
both boards by pcbnew: ends, width, layer, net) and `drc.py` (KiCad's report, count by type and item by item):

| seed | tracks, arcs, vias (`ot`, on) | only in `ot` | only with the switch | KiCad starved (`ot` to on) | every other line |
|---|---|---|---|---|---|
| 0 (`gw-on`, `rr-t38e`) | 48 523, 48 577 | 0 | 54 GND tracks (the pass's 54) | 82 to 43 | the same, count for count |
| 1 (`gw1-on`, `rr-t38f`) | 48 361, 48 414 | 0 | 53 GND tracks (53) | 100 to 57 | the same, item for item |
| 2 (`gw2-on`, `rr-t38f`) | 51 645, 51 706 | 0 | 61 GND tracks (61) | 97 to 52 | the same, count for count |

The routing is the baseline's to the nanometre, the pass's traces added and nothing else; 279 starved to 152, no pad starved that was not.
Where an open connection's line differs (seed 0: +1V1, -15V, Bank B's Vin+; seed 2: /FLAGA), it is KiCad naming another pair of items for
the same open connection of the same net. So "lines only added" holds, and Glasgow owes nothing more. The mends since `rr-t38f` (the vias'
hole clearance in the estimate's fill, a trace's end deep first) were checked by script on Glasgow (`a8-*`, 52, 50, 61, every trace counted);
the pass runs after the routing, so a whole run is the routing above plus the script's traces.

**The final jar whole** (`day22/t38/run.sh`, 10:24 to 11:03, jar `rr-t38def.jar` = `day22/rr-arcsdef.jar`, HEAD 5ddb4b9, arcs the
default, `-Dwe.planes.spokeTraces=true`; peak about 36 GB):

- The suite with the switch on (beside the first three ulx3s runs, 10:24 to 10:33, `day22/t38/suite-on.out`): rc 0, 412 tests, 1 skipped (the
  test that assumes the switch off), 0 failed.
- ulx3s whole, five seeds (`day22/t38/ul-sN`), each against `day18/ulc-sN` (every line of KiCad's report but the starved and track counts) and
  the script's traces (`day21/t38/a8-ulc-sN.json`, `tmatch2.py`: looked for among the session's wires, since the session now has arcs):

| seed | traces (pads) | KiCad starved | other lines differing | script's traces in the session | time, memory |
|---|---|---|---|---|---|
| 0 | 37 (33), 62.1 mm | 34 to 9 | 0 | 37 of 37 | 27:31, 5.3 GB |
| 1 | 39 (33), 62.4 mm | 43 to 10 | 0 | 39 of 39 | 27:39, 7.2 GB |
| 2 | 50 (44), 78.5 mm | 43 to 9 | 0 | 50 of 50 | 30:38, 5.4 GB |
| 3 | 42 (37), 71.8 mm | 48 to 15 | 0 | 42 of 42 | 29:16, 5.3 GB |
| 4 | 39 (34), 69.4 mm | 38 to 8 | 0 | 39 of 39 | 23:16, 5.2 GB |

206 to 51, as by script. Seeds 0 and 3 also against `day18/ula-s0`, `ula-s3` (the same seeds with arcs) by `cmp.py`: every track, arc and via
the same, the pass's 37 and 42 traces added (GND, 2V5_3V3, +3V3) and nothing else. The pass takes about 5 s a board.

**T38 owes nothing more.** Whether `we.planes.spokeTraces` becomes the default is the user's.

### 2026-12-22, 11:10: `planes.spokeTraces` the default

The user, asked whether it should become the default: "Yes, make it default, then commit and push". `SpokeTraces.ON` is on unless
`-Dwe.planes.spokeTraces=false`. `SpokeTracesTest.thePassGoesByTheGivenBoard`, which assumed the switch off, now takes the routing before the
pass (the plane net's one wire, the pass's trace, taken off) and runs either way. Its lines in `docs/switches/` (the planes page, the index, the
new switches), a paragraph in `routing-explained` after the tidy pass, a line in `pipeline.svg` (step 6) and `overview.svg` (Finish);
`tools/docs-check.sh` OK.

- The suite (pere, 11:14 to about 11:22, `day22/test-spokedef.out`): rc 0, 412 tests, 0 failed, 0 skipped.
- The bench (11:14 to 11:23, jar `day22/rr-spokedef.jar`, the defaults; `day22/bench/spokedef`, `day22/spokedef.out`): all nine sessions byte
  for byte `day22/bench/arcsdef`; every log says "spoke traces: no pad short of spokes" (the bench's ulx3s is a part of the board without its
  pours). **`day22/bench/arcsdef` stays the bench's reference.**
