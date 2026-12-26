---
menu:
  title: Compared with Freerouting
  sort: 25
---
# Compared with Freerouting

[Freerouting](https://github.com/freerouting/freerouting) is the open-source autorouter most KiCad users know. Here both
programs route the same fifteen boards, on the same machine, and KiCad judges both results the same way.

RubberRouter is `rr` in the tables: the version of 2026-12-25 (commit 793ac66), at its defaults. Freerouting is version 2.6.0.

!w **Eleven of these boards favour RubberRouter.** They are boards it is tested on after every change, so its faults
!w on them have been found and mended. Freerouting never had that chance. The four marked † were not used to tune
!w it. Every figure is one run, so read small differences as a draw.

[TOC hierarchy]

## In short

- **Open connections:** on the fifteenth board, buildbotics-controller, Freerouting fails, and RubberRouter leaves 33 of
  890 open. Of the other fourteen RubberRouter leaves fewer open on ten, the same on three, and more on one (2 against
  none). The gap is wide on rp2040-devboard (7 against 36), rp2350-pico2-bb48 (19 against 110) and ulx3s (5 against 191).
- **Signals only:** each program does better on four of the fourteen, and on six they are even. Freerouting completes
  every signal of eight boards, RubberRouter of seven.
- **cm5io is the board where RubberRouter does badly:** 41 signals open against 2. The cause is
  [the differential pairs](#differential-pairs), which the two programs do not treat alike.
- **Errors:** RubberRouter adds no clearance or width error to any board. Freerouting does on seven, mostly because it
  cannot see the rule ([why](#errors-in-kicads-check)).
- **Time:** RubberRouter is faster on ten boards, by 1.8 to 25 times. Freerouting is faster on four, by 1.6 to 3 times:
  three that both finish in little more than a minute or less, and km11g-big. On two large boards Freerouting was still
  at work when its time limit stopped it.
- **Memory:** Freerouting uses less on twelve of the fourteen.
- **Vias and length:** on nets both complete, RubberRouter needs fewer vias on thirteen boards and as many (none) on the
  fourteenth. Its traces are 1 to 10 % shorter on ten boards, and 3 to 16 % longer on four.

## Open connections and time

"Open" is what KiCad still finds unconnected after the session is imported and the copper zones are filled. The number in
brackets counts only signals: nets without a copper zone.

| Board | Layers | Connections | Open: `rr` | Open: Freerouting | Time: `rr` | Time: Freerouting |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| pic-programmer | 2 | 125 | 0 | 1 (0) | 12 s | 7 s |
| rp2040-devboard | 2 | 139 | 7 (7) | 36 (16) | 82 s | 27 min |
| rp2040-minimal | 2 | 165 | 0 | 3 (0) | 72 s | 44 s |
| pico-vga | 4 | 229 | 0 | 10 (0) | 30 s | 10 s |
| seven † | 4 | 240 | 4 (4) | 18 (1) | 9 min | 42 min |
| rp2350-pico2-bb48 | 4 | 269 | 19 (19) | 110 (93) | 5 min | 29 min |
| juno-chorus | 2 | 301 | 0 | 0 | 27 s | 64 s |
| km11g-small | 2 | 323 | 1 (0) | 1 (0) | 2 min | 13 min |
| km11g-big | 2 | 399 | 0 | 0 | 7 min | 2 min |
| cm5io † | 4 | 435 | 43 (41) | 83 (2) | 51 min | 3.7 h |
| lily58-pro | 2 | 438 | 2 (2) | 4 (0) | 65 s | 2 min |
| stm32h7-hdmi-sodimm | 6 | 567 | 2 (2) | 0 | 4 min | 16 min |
| kintex-pcie † | 8 | 706 | 21 (0) | 45 (33) | 48 min | 5.0 h (stopped) |
| ulx3s | 4 | 831 | 5 (3) | 191 (56) | 28 min | 12.0 h (stopped) |
| buildbotics-controller † | 4 | 890 | 33 (13) | failed | 22 min | failed |

Freerouting 2.6.0 stops with an internal error (`NegativeArraySizeException`) four seconds into
buildbotics-controller, also without any setting of ours.

**Why the brackets matter.** Freerouting takes a pad as connected when it lies inside a zone's outline. KiCad
fills the zone round the traces, and the fill can fall apart into islands. A pad on an island is open, though Freerouting
reported it done. On five boards that is all Freerouting leaves open. Such a connection
often needs only a via or a short trace by hand; an open signal can need much more. On cm5io too, 81 of the 83 it leaves
open are on zone nets. RubberRouter can be caught the same way: all 21 it leaves open on kintex-pcie are on nets with a zone.

![rp2040-devboard, a two-layer board with a microcontroller, routed by RubberRouter: 7 connections open. The nine short stubs that end in nothing, at ground pads, are no leftovers: each is a trace into the ground zone, which is not drawn, at a pad the zone's fill would join by too few spokes.](rp2040-devboard-rr.svg)

![The same board routed by Freerouting: 36 connections open, 16 of them signals. Many of its vias go down to the ground zone, which is not drawn.](rp2040-devboard-fr.svg)

## Errors in KiCad's check

What KiCad's design rules check finds that it does not already find on the unrouted board.

| Board | `rr` | Freerouting | Freerouting at its defaults |
| --- | --- | --- | --- |
| pic-programmer | none | 3 clearance | 2 clearance, 25 track width |
| rp2040-devboard | none | none | 12 copper edge clearance |
| rp2040-minimal | none | none | 4 track width, 1 starved thermal |
| pico-vga | 1 starved thermal | 6 starved thermal | 6 starved thermal |
| seven † | none | 1 starved thermal | not run |
| rp2350-pico2-bb48 | none | 11 clearance, 6 hole clearance, 10 solder mask bridge | 8 clearance, 21 copper edge clearance, 76 hole clearance, 4 solder mask bridge |
| juno-chorus | none | none | none |
| km11g-small | none | none | 190 track width |
| km11g-big | none | none | none |
| cm5io † | none | 113 or more hole clearance | not run |
| lily58-pro | 8 starved thermal | 10 clearance, 7 starved thermal | 10 clearance, 12 copper edge clearance, 2 track width, 8 starved thermal |
| stm32h7-hdmi-sodimm | none | 199 or more track width | 12 copper edge clearance, 199 or more track width |
| kintex-pcie † | none | 1 clearance, 25 hole clearance | not run |
| ulx3s | 6 solder mask bridge, 10 starved thermal | 10 clearance, 5 copper edge clearance, 3 hole clearance, 2 shorting items, 8 or more solder mask bridge, 27 starved thermal | not run |
| buildbotics-controller † | 2 starved thermal | failed | not run |

Most of Freerouting's errors have one cause: **a DSN file does not carry all of a board's rules**, and a DSN is all
Freerouting reads. RubberRouter also reads the KiCad files beside it. What was missing here:

- **stm32h7-hdmi-sodimm:** the custom rules give four net classes a width for each layer. "199 or more" is where KiCad stops
  counting.
- **rp2350-pico2-bb48:** the fiducials ask for a clearance of their own, 1 mm.
- **lily58-pro:** the mounting holes ask for a clearance of their own.
- **pic-programmer:** a trace runs through text drawn in copper.
- **cm5io:** the mounting holes of the module ask for 1.7 mm of clearance round them, eight other holes for 1.3 mm. The DSN
  has only the hole. Freerouting's traces or vias pass through these rings on 36 nets, so part of what it completes, it
  completes there. RubberRouter keeps out. On a copy of the board without the rule it left 25 connections open instead of
  43 (one run of each).

The causes on kintex-pcie and ulx3s have not been looked into. RubberRouter's six solder mask bridges on ulx3s are at
its six normally-closed jumpers, whose footprint opens the mask over two pads of two nets: the trace that ends at a pad's
centre is counted, although none of its copper lies outside its own pad.

Other limits a DSN leaves out can be given to Freerouting as options: the clearances of holes and of the board's edge, and
the narrowest trace. The main column has them set to each board's own values. The last column shows Freerouting without them,
which is how you get it when you give it only the DSN.

A "starved thermal" is a pad that its zone reaches by fewer spokes than the board asks for.

## Trace length and vias

A net left open has no length, so the program that leaves more open would look better. These figures are therefore
only over the nets that **both** programs complete and that have no copper zone. The last two columns count every via on
the board.

| Board | Nets | Length: `rr` | Length: Freerouting | Vias: `rr` | Vias: Freerouting | All vias: `rr` | All vias: Freerouting |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| pic-programmer | 33 | 1418 mm | 1555 mm | 0 | 0 | 0 | 1 |
| rp2040-devboard | 34 | 542 mm | 603 mm | 20 | 38 | 65 | 79 |
| rp2040-minimal | 47 | 877 mm | 959 mm | 1 | 19 | 24 | 44 |
| pico-vga | 53 | 1048 mm | 1016 mm | 2 | 32 | 64 | 53 |
| seven † | 71 | 2668 mm | 2921 mm | 72 | 117 | 143 | 142 |
| rp2350-pico2-bb48 | 15 | 150 mm | 131 mm | 2 | 9 | 114 | 70 |
| juno-chorus | 107 | 4268 mm | 4500 mm | 7 | 12 | 7 | 12 |
| km11g-small | 103 | 4841 mm | 5194 mm | 145 | 264 | 220 | 379 |
| km11g-big | 104 | 10656 mm | 10804 mm | 274 | 358 | 274 | 358 |
| cm5io † | 115 | 10675 mm | 9186 mm | 208 | 318 | 341 | 527 |
| lily58-pro | 54 | 4434 mm | 4088 mm | 64 | 141 | 64 | 149 |
| stm32h7-hdmi-sodimm | 93 | 3093 mm | 3300 mm | 179 | 211 | 343 | 317 |
| kintex-pcie † | 249 | 2712 mm | 2993 mm | 122 | 247 | 494 | 586 |
| ulx3s | 229 | 5638 mm | 5897 mm | 204 | 398 | 538 | 562 |

Two boards are poor comparisons. On rp2350-pico2-bb48 only 15 nets qualify. On stm32h7-hdmi-sodimm
Freerouting did not know the widths it had to keep to.

![juno-chorus, an audio board both programs complete, routed by RubberRouter: 7 vias, 4268 mm of trace.](juno-chorus-rr.svg)

![The same board routed by Freerouting: 12 vias, 4500 mm. The thin lines are supply and signal traces it narrowed.](juno-chorus-fr.svg)

## Traces narrower than asked for

Where a trace does not fit, a router can make it narrower than its net class asks for. KiCad accepts that down to
the board's least width, so it is not in the errors above. It does matter on a supply net, which has its width for the current.

| Board | `rr` | Freerouting |
| --- | ---: | ---: |
| pic-programmer | 4 mm, 0 % | 157 mm, 10 % |
| rp2040-devboard | 103 mm, 10 % | 30 mm, 4 % |
| rp2040-minimal | 0 mm, 0 % | 0 mm, 0 % |
| pico-vga | 0 mm, 0 % | 0 mm, 0 % |
| seven † | 248 mm, 8 % | 580 mm, 18 % |
| rp2350-pico2-bb48 | 0 mm, 0 % | 245 mm, 42 % |
| juno-chorus | 0 mm, 0 % | 321 mm, 7 % |
| km11g-small | 0 mm, 0 % | 797 mm, 15 % |
| km11g-big | 0 mm, 0 % | 1447 mm, 13 % |
| cm5io † | 0 mm, 0 % | 4637 mm, 36 % |
| lily58-pro | 0 mm, 0 % | 455 mm, 11 % |
| stm32h7-hdmi-sodimm | 1160 mm, 33 % | 793 mm, 19 % |
| kintex-pcie † | 0 mm, 0 % | 136 mm, 4 % |
| ulx3s | 0 mm, 0 % | 0 mm, 0 % |
| buildbotics-controller † | 0 mm, 0 % | failed |

- **RubberRouter** narrows a trace only at a pad, inside a fine-pitch part, or where the board's rules ask for it. On stm32h7-hdmi-sodimm the custom rules
  ask for the narrow traces, and on seven all but 7 of its 248 mm lie inside the footprint of one module, to reach its pads.
- **Freerouting** also narrows whole traces. On juno-chorus 287 mm of the supply nets, whose class asks for 1.5 mm, is 0.25 mm wide.

## Differential pairs

Seven of the boards have differential pairs; on buildbotics-controller only RubberRouter has a result. "Coupled" is the
share of the length on which the two traces run side by side at their gap; "skew" is the difference between their
lengths. Both are taken over the pairs that have some trace.

| Board | Pairs | Coupled: `rr` | Coupled: Freerouting | Median skew: `rr` | Median skew: Freerouting |
| --- | ---: | ---: | ---: | ---: | ---: |
| rp2040-devboard | 1 | 93 % | 4 % | 0.84 mm | 6.12 mm |
| rp2040-minimal | 1 | 59 % | 0 % | 0.44 mm | 0.14 mm |
| rp2350-pico2-bb48 | 2 | 26 % | 0 % | 7.50 mm | 10.02 mm |
| cm5io † | 32 | 69 % (27 pairs) | 5 % | 0.25 mm | 5.88 mm |
| kintex-pcie † | 38 | 73 % | 0 % (36 pairs) | 0.01 mm | 2.09 mm |
| ulx3s | 13 | 60 % | 2 % | 0.00 mm | 0.32 mm |

**The two programs are not doing the same task here.** Freerouting routes the two nets of a pair as separate nets.
RubberRouter [lays them as pairs](../using/pairs/index.md): two traces side by side, laid before the rest and kept where
they are. Where that works, the pair can be used. Where it does not, the laid pairs cost other connections.

cm5io shows it most. There two of the pairs take the lane inside the module's connector that six other pairs need, and one of
the two also runs along another connector's row of pins, so that the signals there find no way. With `-Dwe.pairs=false`, which has
RubberRouter route the two nets apart as Freerouting does, the same version leaves **3 connections open there instead of
43**: the two signals that Freerouting also leaves open, and one pad of a zone net. That was one run beside another, so
its time, some 8 minutes, is only an indication. The tables on this page have the pairs on, which is the default.

On rp2350-pico2-bb48 RubberRouter lays the pairs badly: the skew is far too large for either result to be used.

## Memory

The most each program held at any moment, of the 8 GB of Java heap both were allowed and the Java machine's own share.

| Board | `rr` | Freerouting |
| --- | ---: | ---: |
| pic-programmer | 1.1 GB | 0.7 GB |
| rp2040-devboard | 2.9 GB | 2.0 GB |
| rp2040-minimal | 1.6 GB | 1.4 GB |
| pico-vga | 1.4 GB | 0.8 GB |
| seven † | 2.6 GB | 3.1 GB |
| rp2350-pico2-bb48 | 2.4 GB | 1.8 GB |
| juno-chorus | 2.3 GB | 1.8 GB |
| km11g-small | 5.8 GB | 2.9 GB |
| km11g-big | 8.8 GB | 2.1 GB |
| cm5io † | 9.2 GB | 3.6 GB |
| lily58-pro | 4.4 GB | 2.7 GB |
| stm32h7-hdmi-sodimm | 3.4 GB | 4.2 GB |
| kintex-pcie † | 9.1 GB | 1.7 GB |
| ulx3s | 9.1 GB | 1.8 GB |
| buildbotics-controller † | 9.1 GB | failed |

## Freerouting at its defaults

Given only the DSN, without the board's other limits (not run on ulx3s and the four boards marked †):

| Board | Open | Vias | Length | Time |
| --- | ---: | ---: | ---: | ---: |
| pic-programmer | 1 (0) | 0 | 1600 mm | 24 s |
| rp2040-devboard | 33 (15) | 60 | 717 mm | 29 min |
| rp2040-minimal | 4 (0) | 35 | 1050 mm | 53 s |
| pico-vga | 10 (0) | 53 | 1080 mm | 10 s |
| rp2350-pico2-bb48 | 61 (43) | 102 | 967 mm | 55 min |
| juno-chorus | 0 | 29 | 4547 mm | 72 s |
| km11g-small | 1 (0) | 348 | 5463 mm | 20 min |
| km11g-big | 0 | 350 | 10632 mm | 2 min |
| lily58-pro | 4 (0) | 164 | 4268 mm | 3 min |
| stm32h7-hdmi-sodimm | 0 | 359 | 3925 mm | 9 min |

## How it was measured

- **The input:** the same DSN file for both, exported from the unrouted board. RubberRouter also has the
  `.kicad_pcb` and `.kicad_pro` beside it, as it does when you use it from KiCad.
- **The machine:** a laptop with an Intel Core i7-10875H, one program at a time, each held to the same four cores with 8 GB of
  Java heap.
- **RubberRouter:** 4 workers and 8 variants, the defaults, with two settings changed. `-Dwe.pairs.stop=false` lets it go on when a pair cannot be
  laid, and `--no-ses-teardrops` leaves out teardrops, which would count as trace length.
- **Freerouting:** no window. Its router works on one core and its optimizer on three. On ulx3s and the four boards
  marked † a run had a time limit, at which Freerouting stops and writes what it has: 5 hours, and for ulx3s its own
  12 hours. kintex-pcie and ulx3s were stopped by it. On the other ten we set no limit on time or passes, and every run
  ended by itself.
- **The verdict:** each session imported into a copy of the board, zones filled, and checked by KiCad 10. Open connections are counted
  from the pads and the copper, not taken from either program's report.

The boards without †, with their sources, are listed in the repository's
[`boards/README.md`](https://github.com/fjalvingh/rubberrouter/blob/main/boards/README.md). The four marked † are not in the
repository; `tools/wide.sh fetch` makes them from their sources. They are seven (4 layers), buildbotics-controller (motor
drivers, high current), kintex-pcie (8 layers, a fine ball grid) and cm5io (a carrier for the Raspberry Pi Compute Module 5).
To repeat the runs, or to run your own boards, use `tools/compare.sh`, and `tools/compare_table.py` for the tables.
