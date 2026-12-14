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
