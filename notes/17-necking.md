# T7: a connection narrowed along its way (from 2026-12-15)

The journal of T7. The rules to try are in `decisions.md` (2026-12-15); the item in `todo.md`.

### 2026-12-15, 10:00 to 10:40: where T7's cases stand (no code yet)

**0086 (PCBWorld) is no T7 case any more.** Routed with HEAD (b13826b + the `Cuts` tool, `scratchpad/t7`, 0.5 s):
11 of 13, as in `pw/n5-v46`; the two open are "the via it needs does not fit" (C2-2 -> R1-2; U1-1 -> U1-4 of
the 0.47 mm class), not the narrow gate of 2026-12-01. With the two wide classes (0.635, 0.47) at the base width
(scratch copies of the DSN and project): 12 of 13 (C2-2 -> R1-2 still open); one class at a time: 11 of 13. The
reference board routes every net at its class's full width with 2 vias. Its open are the search's and the vias'.

**The mainboard's open held by width are not of wide nets.** `night15/s0`…`s4`: 20 open connections over the
five seeds have "too narrow for its trace with nothing in it" on their way, all of the 0.2 mm class (most at
J1603: SD_DAT3, SD_CLK, FPGA_ALIVE_M, FPGA_IRQ_M, MPU_UART_RXD_M; LED9 and LED13 at U1; MD10-L, IND1-L at the
level shifters): gaps narrower than the base trace between a pad and a via. Not T7. The wide classes' open
(Power 0.6: `+1V0 +1V8 +3V3 MPU_3V3 SD_3V3 MGT_1V8 MGTAVCC MGTAVTT`; Power-5V 2.0: `+5V BUS_5V_F EXT_5V EXT_IN
BUS_5V`) over the five: **MPU_3V3 5** (s0 C1602-2 -> J1603-78 clearance 0.4387 of 0.501; s1 U1601-1 -> C1602-2
and C1602-2 -> J1603-78, via; s4 R49-1 -> R48-1 and R50-1 -> R48-1, clearance 0.4797 of 0.501 at R48-1),
**+1V8 2** (C1516-1 -> FB1-1, s0 and s3). About 1.4 a seed.

**What the designer did** (`~/hobby/git/omnibone/kicad/mainboard/mainboard.kicad_pcb`, read only): MPU_3V3 has
no zone; of its 79 segments 12 are at the class's 0.6, 43 at 0.2, 21 at 0.3, the rest 0.5 / 0.55. Its narrow
runs: 41.7 mm at 0.2 (R1628-1, R48-1, R49-1, three vias), 34.1 mm at 0.2 (R1615-1, R19-1), 33.8 mm at 0.3
(C1614-1), 25.2 mm at 0.2 (R50-1), 0.2 at J1603-78, -84, -86 (1.7 mm). +1V8 (no zone either): 52 of 81
segments narrow, one run of 48.9 mm at 0.2 / 0.25 joining C1512 to C1518, NT1-1 and five balls of U1. EXT_IN
all at 0.5 (its narrow area's width). So the designer narrows far beyond the rules agreed this morning: runs of
tens of millimetres, several pads on one narrow run (pull-ups, decoupling capacitors), decoupling capacitors at
0.2. Under those rules the mainboard's reachable cases are MPU_3V3's branches to R49-1 and R50-1 (seed 4) and
perhaps U1601-1 -> C1602-2; J1603-78 is the rail's source, +1V8 at C1516 a decoupling capacitor.

### 2026-12-15, 11:00: the parts on the designer's narrow runs, with their values

The DSN carries each part's value (`(place R48 ... (PN 4.7k))`; `io.Dsn` reads it), so the router can tell a
pull-up from a 0 ohm link or a shunt. The designer's narrow runs of at least 1 mm (narrow segments joined, also
through vias; the pads at their ends; read only from the source):

| Net | Run | Width | Parts it reaches |
|---|---|---|---|
| MPU_3V3 | 41.7 mm | 0.2 | R1628 10k, R48 4.7k, R49 4.7k |
| | 34.1 | 0.2 | R1615 1k, R19 8.2k (DNP) |
| | 33.8 | 0.3 | C1614 1u |
| | 25.2 | 0.2 | R50 4.7k |
| | 22.7, 10.0, 4.9, 4.1, 4.0 | 0.2 to 0.55 | no pad (between vias) |
| | 21.5 | 0.2, 0.3 | R19 8.2k (DNP) |
| | 11.5 | 0.2 | R1615 1k, R1616 100k |
| | 9.9, 4.0 | 0.2 | R1605 470, R1606 470 |
| | 3.6 | 0.2, 0.5 | R1607 10k, U1601-1 (TPS22917, a load switch's input) |
| | 1.9 | 0.3 | Q1601-2 (BSS84) |
| | 1.8, 1.7, 1.6 | 0.2 | J1603-84, -78, -86 (the compute module's connector: the rail's source) |
| +1V8 | 48.9 | 0.2, 0.25 | C1512 4.7u, C1514 to C1518 470n, NT1 (sense), U1-H12, K12, M12, P12, R11 (the FPGA) |
| | 7.7 | 0.2 | no pad; meets a 0.6 segment |
| | 1.0 | 0.25 | C56 1.2n |
| | 1.0 | 0.2 | C1511 47u, FB1501 |

By the user's principles (resistors, not shunts; whatever reaches only small sinks; a decoupling capacitor near
a target that takes a narrow trace): the resistor runs are explained; C1614, U1601-1, Q1601-2, J1603's pins
and the FPGA's +1V8 run are for the user to say.

### 2026-12-15, 11:30 to 12:40: `tools/narrow_check.py`, the draft definition against the mainboard

`tools/narrow_check.py BOARD [--rmin OHM] [--decouple MM] [--fine-pins] [--nets RE] [--all]` (KiCad's pcbnew;
reads the board and its project only, about a second): every trace of a wide class (a class wider than
Default) narrower than its class, judged piece by piece (track ends, T joins, vias, pads and filled pours make
the net's graph; a piece that parts the net is judged by what each side draws): `end` (inside the courtyard of a
part whose pad its run reaches, or within the class's width of that pad: the router's end zone), `area` (inside a
rule area), `small` (one side draws little: resistors of at least `rmin`, parts not fitted, test points and net
ties, capacitors within `decouple` of an IC pin of the net a class-wide trace cannot reach; with `--fine-pins`
such an IC pin too), `loop` (a second way round), `refused`. Connector pins never draw little (they may be the
source). The draft's thresholds: 100 ohm, 3 mm.

The mainboard (the source, read only), narrow length by verdict, in mm:

| | end | area | small | loop | refused |
|---|---|---|---|---|---|
| draft | 382.7 | 55.3 | 131.6 | 16.8 | 194.6 |
| with `--fine-pins` | 382.7 | 55.3 | 162.0 | 16.8 | 164.1 |

The +1V8 run of 48.9 mm at the FPGA is `end` (under U1, inside its courtyard). The refused runs, whole runs:

- **MPU_3V3: 4 runs, 169 mm**, the whole rail: narrow from its source (J1603-78, -84, -86) on, through to
  U1601-1 (TPS22917, a load switch's input), Q1601-2 (BSS84) and the pull-ups. No rule of the draft allows a
  narrow trunk between the source and a load switch; only the user knows what it carries.
- **+3V3 at the twelve level shifters (SN74LVC8T245): 24 runs, 74 mm** at 0.3 over 2.8 to 3.4 mm, the VCC pins
  with their 100n. With `--fine-pins` the twelve at pins 23/24 are allowed; the twelve at pin 1 stay refused,
  each with J2-2 (the JTAG connector) beyond it (to be checked: J2-2 fed through those runs?).
- **Small capacitors not near a narrow pin: 5 runs, 19 mm**: C55 (1.2n on +1V0, 6.0 mm at 0.2 / 0.3), C56
  (1.2n on +1V8, 8.8 mm), C1505, C65, C70 (0.8 to 1.8 mm at 0.4).
- **Loops: 3 runs, 20 mm**: EXT_IN at 0.5 (7.5 mm, J3-1 to C52-1, a second way through its pour), +3V3 at
  C57 / L3-2 / R38-1 (0.2 / 0.4).

## 2026-12-15, afternoon: paused

The result above shown to the user. T7 is paused: the user looks at the mainboard first ("it is not a given that
it is correct"). On the level shifters (group 2) the user gave principles, quoted in `decisions.md`: small ICs
can do with thinner lines, but not FETs (small, yet they carry much), and not the drivers of terminated buses of
vintage boards, which sink much per bit: one trace from the power pin to the wide power trace may be narrow, a
narrow trace feeding several may not. In general: route what is reasonably sure (with a warning), leave the
rest open for the designer. For the draft: `--fine-pins` as it stands is too wide (it lets a narrow piece serve
any number of IC pins beyond it); what is meant is one stub to one pin. Not yet changed in the tool.
