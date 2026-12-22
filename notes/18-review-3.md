# Review 3's work: the basics, the boards, the safety net (from 2026-12-22)

The journal of T42 to T45 (`review-3.md` section 5; the items in `todo.md`). Times are pere's.

## 2026-12-22, 13:30: where the bench boards came from, and what could stand in for them

Looked up for T42 (the licences); no board was added or taken out.

- **The Python project's repository as it is now** (a fresh copy; the checkout here was 236 commits behind): its commit 3bf4377 of
  2026-11-07, "Example boards: the author's own replaced by four open-source boards (KiCad's pic_programmer and coldfire demos, Lily58 Pro,
  HackRF One), credited with their licenses", took out ALU, Micromouse2026PCB, RAM Selector Tree, Word of RAM, blinkSP1 and ulx3s. The six
  in `boards/` here are those, byte for byte (`cmp`). Its `boards/README.md` now says the example boards are not under its GPL, each keeps
  its own licence.
- **Its four boards**, from their DSN files (pins, connections as pins less nets):

  | Board | Layers | Pins | Connections | Besides | Licence |
  |---|---|---|---|---|---|
  | pic-programmer | 2 | 236 | 125 | widths 0.5 and 0.8, vias 1.6/0.6, 4 keepouts, 4 zones in the board file | CC BY-SA 4.0 (as stated there) |
  | lily58-pro | 2 | 495 | 438 | 68 keepouts, 2 zones | MIT |
  | coldfire | 4 | 816 | 538 | two QFP, widths 0.2 and 0.4, 3 zones | CC BY-SA 4.0 (as stated there) |
  | hackrf-one | 4 | 1612 | 1233 | QFN, 0.127 mm rules, 9 nets that pair by name, 10 keepouts, 9 zones | CERN-OHL-P 2.0 |

  The licence of KiCad's demos is given as GPL 3 or later in the benchmark collection's README (`~/git/routing/examples/autorouter-bench`):
  not looked up in KiCad's own tree.
- **Stand-ins for what the five tested** (read from the board files; none exported or routed but the testcard below). The user's own designs
  (their repositories' remotes are the user's): `amdcpu-orig` 2 layers, 920 pads all through-hole, 341 nets, the largest without a zone 94,
  63, 28, not routed, KiCad 10; `cpuexperiment`'s ALU board 2 layers, 494 pads (394 through-hole), 165 nets, 53 and 30, a KiCad 9 file. Both
  may be used, under the GPL 3 (the user). Not the user's: `uTracer11` (BSD 3-Clause, another author's) with `M93X2probe`, 4 layers, 1120
  pads (1048 through-hole), a KiCad 8 file. With a licence: KiCad's demo `video` (4 layers, 2118 pads, 912 through-hole, the largest net
  without a zone 31, memory buses of 10), PCBench's `zx-sizif-512-ext` (MIT, 2 layers, 774 pads, a KiCad 5 file). Without one, so out:
  PCBench's Aleste-520EX (2114 through-hole pads). No DSN on this machine but blinkSP1 is written by another program than KiCad.
- **omnibone-bareboard leaves the bench with the five** (the user): 33 of 33 in 2 seconds every run, no two versions told apart by it.

## 2026-12-22, 13:50: `hpbone`'s testcard, once at the defaults (the user named it as the cheap board)

- The board: the user's `~/hobby/git/hpbone/hw/testcard`, exported by `tools/export_dsn.py` to a copy (the source only read): 2 layers,
  405 pins (302 surface-mount, 103 through-hole), 138 nets, the largest 63 pins, widths 0.25 and 0.4, vias 0.6/0.3 and 0.8/0.4 (20 nets),
  4 keepouts, 3 zones, a `.kicad_pro` (edge clearance 0.3) and a `.kicad_dru` that holds no rule.
- The run (jar `day22/rr-spokedef.jar`, 0fade49, the defaults, `-Xmx4g`, `--workers 4 --portfolio 8`; `day22/testcard/`): **261 of 261
  routed, 109 vias, length ratio 1.189, 75 s wall** (74.0 s by the log), most memory 4.36 GB resident; the router's own measure OK (trace to
  trace 0.2006 where 0.2). Spoke traces: 6 pads short, 3 traces laid.
- KiCad (the session imported into the copy, zones filled, `kicad-cli pcb drc`): **no error, 0 open of 267 connections**; warnings only of
  the board itself (46 `silk_edge_clearance`, 1 `lib_footprint_issues`).
- What it says: complete at the first try, so it does not tell versions apart by open connections; 75 s is km11g-big's class (115 s), not
  the bareboard's 2 s. One run, no perturbed set.

## 2026-12-22, 13:55 to 14:10: four candidate boards, once each at the defaults

The user, on the testcard: "we should not have a zillion test cards unless they really add value and/or are cheap to route. Running all tests
on all boards like mainboard takes multiple hours and really influences progress." So each candidate is timed before it is proposed. One run
each, jar `day22/rr-spokedef.jar` (0fade49), the defaults, `-Xmx6g`, `--workers 4 --portfolio 8`, two runs side by side at most; the files in
`day22/newboards/`. The three open-source boards are the Python project's files as they are (DSN, `.kicad_pcb`, `.kicad_pro`); `amdcpu-orig`
is exported here from a copy (920 pads, 342 nets, 579 connections, 2 layers, no zone, one net class). KiCad: the session imported into a
copy, zones filled, `kicad-cli pcb drc`; for coldfire and lily58-pro also the unrouted copy, to take off the board's own errors.

| Board | Routed | Vias | Wall | Most memory | KiCad, of the routing |
|---|---|---|---|---|---|
| pic-programmer | 124 of 124 | 0 | 4 s (3.6 by the log) | 1.1 GB | no error, 0 open of 125 |
| lily58-pro | 317 of 319 | 61 | 27 s (24.5) | 3.2 GB | 2 open of 438, 2 `starved_thermal`; the board's own errors the same unrouted and routed (clearance 4, drill 58, hole clearance 116, mask bridge 199) |
| amdcpu-orig | 579 of 579 | 150 | about 7.7 min (455.8 s) | 7.0 GB | no error, 0 open of 579 |
| coldfire | 326 of 327 | 254 | 13:36 (812.6 s) | 4.3 GB | **199 `track_width` errors** (none unrouted), 1 `via_dangling`, 1 open of 538 |
| testcard (above) | 261 of 261 | 109 | 75 s | 4.4 GB | no error, 0 open of 267 |

- **coldfire's width errors are a fault of the router's, found at the first run of a board it was not built on.** The board's least track
  width is 0.19812 mm (7.8 mil, `min_track_width` in its `.kicad_pro`); its class's width is 0.2. The session has 330 pieces of trace at
  `1981` (resolution `um 10`, so 0.1981 mm), 4953 at 2000, 284 at 4000, and 54 at 3048 to 3055: a trace narrowed to the board's least width
  is written rounded to the session's step of 0.1 um, and the rounding goes below the least width by 0.02 um. KiCad: "min width 0.19812 mm;
  actual 0.1981 mm". The router's own measure sees it too ("widths WRONG for +3.3V, ... -> VIOLATIONS", 75 nets named), and the run ends with
  exit 0. Why 330 pieces are narrowed at all on a board whose class asks 0.2, 0.002 mm more, is not looked at. Not mended: the order says
  measure first (T43), and the mend is a quick win (T45).
- coldfire's open connection: /CLKMOD0, U102-40 to JP101-6, "its trace broke a rule there: clearance (0.2015 mm where 0.25006 is asked)".
- lily58-pro in 25 s and not complete: the kind of board blinkSP1 was (quick, and it tells runs apart by what stays open). One run; whether
  its two open connections move between perturbed runs is not known.
- The bench's times today (`day22/bench/arcsdef`, the log's own seconds): km11g-big 263, RAM Selector Tree 200, ulx3s 175, km11g-small 57,
  ALU 11, blinkSP1 5, Micromouse 2, Word of RAM 2, bareboard 2: 716 s, of which the six that leave are 222.

## 2026-12-22, 14:20 to 14:30: four boards by others for RAM Selector Tree's place, once each

The user: km11g-big stays; amdcpu-orig is not wanted there ("also a board of mine AND expensive, and I'm not that experienced in this").
Looked for: two layers, mostly through-hole, 300 to 800 pads, large nets with no zone, a repository that states a licence. PCBench (the
collection under `~/git/routing/examples/autorouter-bench/work/pcbworld/PCBench`, 1183 boards, each with its source in `metadata.json`; the
licences from its `github_meta`, of 2023) gives seven such boards; three taken, and KiCad's demo `interf_u`. Exported by a scratch script
(`day22/newboards/strip_export.py`: a copy, tracks and vias removed, saved and exported by pcbnew 10; the PCBench files are KiCad 5's and
have no project file, so the rules are what pcbnew makes of the board file). The runs as above (`day22/rr-spokedef.jar`, `-Xmx6g`, two side
by side); KiCad on the unrouted and the routed copy.

| Board | Source, licence | Pins, connections, largest nets | Rules | Routed | Vias | Wall | Memory | KiCad, of the routing |
|---|---|---|---|---|---|---|---|---|
| juno-chorus | gligli/juno-chorus-clone, GPL 3.0 | 408, 301; 51, 19, 18; no zone | 1.016 trace, 0.635 clearance, via 1.905/0.889 | 297 of 297 | 7 | 14 s | 2.0 GB | nothing changed, 0 open of 301 |
| interf_u | KiCad's demos, licence to look up | 373, 200; 42; one zone | 0.4, 0.254, via 1.4/0.6 | 170 of 170 | 24 | 17 s | 1.7 GB | 1 `starved_thermal`, 0 open of 200 |
| tiny-8088 | nkeck720/tiny-8088, GPL 2.0 | 446, 284; 50, 36, 27; no zone | 0.25, 0.2, via 0.6/0.4 | 284 of 284 | 23 | 28 s | 2.2 GB | nothing changed, 0 open of 284 |
| zx-sizif-128 | UzixLS/zx-sizif-128, MIT | 446, 326; 56; two zones | 0.25, 0.2, via 0.8/0.4 | 288 of 288 | 23 | 38 s | 3.0 GB | `starved_thermal` 4 to 9, **1 open of 326** |

- All four are a thirtieth to a twelfth of amdcpu-orig's 456 s, and all complete by the router's count with few vias (RAM Selector Tree: 400
  of 400 in 200 s, over a hundred vias): cheap, and on one run not hard.
- **zx-sizif-128: the router says 288 of 288, KiCad one open of 326.** The 38 connections between the two counts are the poured net's; one of
  its pads is not joined after the fill. Not looked into (which pad, and whether the routing parted the pour or the pad was starved).

## 2026-12-22, 14:25 to 14:35: the two published sets of autorouter test boards, and four of their boards once each

The user: "I found, I think, two places on the Internet containing a set of boards used for evaluating autorouter performance. Are those
logged somewhere". They are in one checkout, `~/git/routing/examples/autorouter-bench` (Koppar-AI/autorouter-bench, MIT; `notes/boards.md`
names it only as PCBWorld-Bench's source): (1) its own eight boards, professionally routed (pic-programmer, rp2040-minimal, pico-vga, cm5io,
rk3328-som-evb, scalenode-cm4, stmp157-som-evb, imx8mp-som-evb; 2 and 4 layers, 125 to 997 connections); (2) `zap25`, the 25 boards Zap!
(Mutual Solutions) published its comparison on (2 to 8 layers, 52 to 1843 connections); (3) PCBWorld-Bench, the 109 used here. No board is
stored there: `boards/manifest*.json` give each board's pinned source, author and licence, `scripts/fetch_boards.py` downloads them and
checks them (`BENCH_WORK` says where to). That benchmark deletes the zones and has ground routed too; here the zones are kept.

Four fetched into the scratchpad, exported by `tools/export_dsn.py` (tracks and vias removed, zones kept; for the first two the project is
the upstream one with the benchmark's rule floor applied, `boards/rules/NAME.json`), routed once (`day22/rr-spokedef.jar`, the defaults,
`-Xmx6g`), KiCad on the unrouted and the routed copy; the files in `day22/newboards/`.

| Board | By, licence | Layers, pins, connections | Routed (the router's count leaves out the pours) | Vias | Wall | Memory | KiCad, of the routing |
|---|---|---|---|---|---|---|---|
| rp2040-minimal | Raspberry Pi, its design-files terms | 2, 217, 165; a QFN, 1 pair, GND poured | 79 of 79, the pair laid | 25 | 9 s | 1.3 GB | 0 open of 165; `starved_thermal` 5 to 2, 1 `copper_sliver` warning |
| pico-vga | Raspberry Pi, the same | 4, 301, 229; four nets poured | 92 of 92 | 66 | 7 s | 1.5 GB | 0 open of 229; `starved_thermal` 13 to 5 |
| rp2350-pico2-bb48 | Olimex, MIT | 4, 364, 269; a QFN, USB-C, 2 pairs, 413 teardrops | **stopped after the pairs** (4 of 7) | 0 | 23 s | 1.7 GB | not checked |
| the same, `-Dwe.pairs.stop=false` | | | **125 of 145** | 110 | 2:10 | 2.0 GB | **21 open of 269 in 20 nets, 29 `clearance` errors** (none unrouted) |

- **rp2350-pico2-bb48 at the defaults stops**: /USB_D- goes to the USB-C connector's doubled pins (A7 and B7); "its way has room, but the via
  it needs does not fit", so one pair is "not as asked" and the run ends with the pairs only, exit 0. The other pair, /D, is "too short to be
  laid as a pair" and goes as two loose nets, a warning. A board with a USB-C connector is an ordinary one; none of the boards so far has it.
- **With the stop off it is the worst result of the day for its size**: 20 connections unrouted by the router's own count ("no room in 12
  gaps on its way", at the QFN: /RUN, /+1V1, /GPIO13, /GPIO14, ...), KiCad 21 open, and 29 clearance errors of the routing's: 25 between a
  track and "Pad 81" (the QFN's middle pad, by its number; not looked at further) and 4 between tracks. The router's own measure reports one of them
  ("VIOLATIONS [trace-trace: /USB_D+ and /USB_D- on F.Cu", 0.1231 mm where 0.127) and none at pad 81, and the run ends with exit 0. Not
  looked into; nothing mended.
- The DSN of that board holds 416 `plane` entries, 413 of them the teardrops KiCad stores as zones; the reader names two nets as poured.
- **discretesim-hwtest** (cnlohr, MIT; 2 layers, 743 pins, 582 connections, the largest net 99, GND poured, 0.15 trace, 0.135 clearance):
  **438 of 456**, 127 vias, 4:36 wall (274.1 s), 4.8 GB; the router's measure OK; KiCad 18 open of 582 in 7 nets, nothing else changed. As
  dear as km11g-big, and not complete.

## 2026-12-22, 14:40: the candidates side by side (one run each; nothing decided)

| Board | By | Layers | Connections | Wall | Result | What no other has |
|---|---|---|---|---|---|---|
| pic-programmer | KiCad's developers | 2 | 125 | 4 s | complete, clean | coarse rules, through-hole; the quick fixture |
| pico-vga | Raspberry Pi | 4 | 229 | 7 s | complete, clean | four layers with planes inside, in seconds |
| rp2040-minimal | Raspberry Pi | 2 | 165 | 9 s | complete, clean | a QFN board with a pair and pours on the routed layers |
| juno-chorus | gligli | 2 | 301 | 14 s | complete, clean | wide analog rules, large nets as traces |
| interf_u | KiCad's developers | 2 | 200 | 17 s | complete, 1 starved thermal | little |
| lily58-pro | kata0510 | 2 | 438 | 27 s | 2 open | quick and not complete; 68 keepouts |
| tiny-8088 | nkeck720 | 2 | 284 | 28 s | complete, clean | large nets as traces at fine rules (RAM Selector Tree's kind) |
| zx-sizif-128 | UzixLS | 2 | 326 | 38 s | 1 open in KiCad where the router says none | that disagreement |
| testcard | the user | 2 | 267 | 75 s | complete, clean | little beside km11g-small |
| rp2350-pico2-bb48 | Olimex | 4 | 269 | 23 s stopped; 130 s with the stop off | 21 open, 29 clearance errors | USB-C, the stop, a QFN the router fails at |
| discretesim-hwtest | cnlohr | 2 | 582 | 276 s | 18 open | a dense two-layer board that does not complete |
| amdcpu-orig | the user | 2 | 579 | 456 s | complete, clean | not wanted (the user) |
| coldfire | KiCad's developers | 4 | 538 | 816 s | 1 open, 199 width errors | the width rounding fault |

The bench today is 716 s; km11g-big 263, ulx3s 175 and km11g-small 57 stay (495 s).
