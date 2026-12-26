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

## 2026-12-22, 15:00: the new boards' licences, as far as read at their sources

Read by fetching each source's licence file and front page; nothing was taken from memory.

| Board | Where read | What it says |
|---|---|---|
| pic-programmer (and coldfire, `interf_u`) | KiCad's `LICENSE.README` at tag 10.0.4 | "Licensed under CC BY-SA 4.0: - All the demo files provided in demos/*". The benchmark collection's "GPL-3.0-or-later" for it is wrong |
| lily58-pro | kata0510/Lily58 `LICENSE` | MIT, "Copyright (c) 2018 Naoki Katahira", with notices of three earlier keyboards it draws on (Helix, crkbd, Ergo42) |
| tiny-8088 | nkeck720/tiny-8088 `LICENSE` | the GPL version 2's text, no copyright line of the author's and no "or later"; the README: "This exists as a mirror only" |
| rp2350-pico2-bb48 | OLIMEX/RP2350-PICO2-BB48 `LICENSE` at the pinned commit | MIT, "Copyright (c) 2025 OLIMEX LTD BULGARIA"; the text speaks of "this software", the hardware is not named apart |
| rp2040-minimal, pico-vga | raspberrypi.com/licensing, "Design file licensing" | "Most of the design files released and hosted by us ... are made available openly, with no limitations." "Permission to use, copy, modify, and/or distribute these designs for any purpose with or without fee is hereby granted." Neither design is named there, and the files themselves were not read for a notice |

- **tiny-8088 is the one that does not fit**: a design under the GPL version 2 only cannot be given out under this repository's GPL version
  3. A test board is data beside the program, not part of it, so it may lie in the repository under its own licence, as the other boards do;
  whether that is wanted is the user's. juno-chorus (GPL 3.0 by GitHub's record of 2023, not read at the source) is the other choice.
- Raspberry Pi's grant reads as free of conditions; what is not confirmed is that it covers these two files ("most of the design files").

## 2026-12-22, 15:40: the bench's boards changed

The user: "Ok, do the licenses, then swap the boards. Use the Juno board." Done before the rest of T42, since the
reference T42 puts into git would otherwise be made for boards that leave a day later.

**The six boards**, fetched from their sources at a pinned commit or file (checksums in each `boards/*.LICENSE.md`),
loaded and saved once by KiCad 10, tracks and vias removed and the DSN written by `tools/export_dsn.py`. **Each has
its designers' own rules**: the benchmark collection's prepared project files change them (pic-programmer's trace
0.5 to 0.2 mm and via 1.6 to 0.6 mm, its POWER class dropped; rp2040-minimal's clearance 0.15 to 0.127 mm), so the
timings of 13:00 to 14:30 for those boards were on other rules than the files now in `boards/`.

**The reference**, `tools/bench.sh build/libs/rr-0.1.0-all.jar day22/bench/nine2 --record` with the jar built from
the tree of the swap (the source changes are a comment, `bench.Generators`' board names and `bench.Perturb`'s
example; the first run, `day22/bench/nine`, with the jar of 0fade49, gave the same sessions for the eight boards it
routed alike):

| Board | Routed | Vias | Time | Peak memory | The router's measure | KiCad (routed copy against the unrouted) |
|---|---|---|---|---|---|---|
| pic-programmer | 124 of 124 | 0 | 4.4 s | 1.1 GB | OK | 0 open of 125, nothing added |
| pico-vga | 92 of 92 | 64 | 7.0 s | 1.5 GB | OK | 0 open of 229; starved thermals 13 to 3 |
| rp2040-minimal | 79 of 79 | 24 | 27.6 s | 1.6 GB | OK | 0 open of 165; starved thermals 5 to 2 |
| juno-chorus | 297 of 297 | 7 | 10.3 s | 1.8 GB | OK | 0 open of 301, nothing added |
| lily58-pro | 317 of 319 | 61 | 27.0 s | 3.8 GB | OK | 2 open of 438; 2 starved thermals added |
| km11g-small | 242 of 242 | 207 | 57.3 s | 3.1 GB | OK | (as `day22/bench/arcsdef`, byte for byte) |
| rp2350-pico2-bb48 | 125 of 145 | 110 | 118.4 s | 2.0 GB | VIOLATIONS (/USB_D+ and /USB_D-) | 21 open of 269; 29 clearance errors added |
| ulx3s | 219 of 607 | 159 | 216.7 s | 2.6 GB | OK | (as `arcsdef`) |
| km11g-big | 396 of 396 | 283 | 242.9 s | 6.8 GB | OK | (as `arcsdef`) |

711.6 s summed (the old nine 716 s); about seven minutes on the clock two at a time. (Peak memory moves between
runs of the same board: ulx3s 4.2 GB in the first run, 2.6 in this.)

- **rp2040-minimal stops after the pairs at the defaults**, with its designers' clearance of 0.15 mm: "/USB_D: routed
  as a pair, but its two sides come 0.1510 mm apart: left open", 23 of 25 routed and exit 0. So both boards with a
  USB pair stop. The bench script gives both `-Dwe.pairs.stop=false`; with it rp2040-minimal routes the pair as
  two loose nets (lengths 0.442 mm apart, over the default limit) and completes. `tools/bench.sh` counts a
  "STOPPED" line as a failure, so that the switch cannot be forgotten on a new board.
- **The tests moved**: `IoTest`'s two tests of the other dialect read a fixture written here
  (`src/test/resources/dsn/other-cad.dsn`: single quotes, mils, a rectangle on `pcb` round a hexagon on `signal`);
  `CheckpointTest`, `PeepholePassTest` and `SesArcsTest` route juno-chorus; `RouterTest`'s two-layer board test is
  juno-chorus (pic-programmer could not take it: its solder jumper JP1 has interlocking pads of two nets, 0.45 mm
  from a trace's middle by the test's plain distance to the pad's hull, which the router and KiCad both accept),
  its sliding test pico-vga, the two tests of the bareboard pic-programmer. Three things of the test's own helpers
  were widened, no router code: a narrowed wire's own width in `assertClean`, pads of one net that lie on one
  another joined in `netIsConnected` (juno-chorus has such), and the session of the board test written without
  arcs so that a wire is one trace.
- **The suite**: `./gradlew -q test fatJar --rerun` 412 tests, none failed; `testSlow` 4 of 4 (CheckpointTest 83 s,
  PeepholePassTest 58 s, RouterTest's two 35 s).
- **The documentation**: the examples page shows pico-vga where blinkSP1 was (`docs/examples/pico-vga.svg`, drawn by
  `BoardPicture` from the reference run); `tools/docs-check.sh` passes. The tables of `docs/switches/` keep the old
  boards' names: they record what was measured then.
- **km11g's licence**: the GPL version 3 (the user, 15:33).

## 2026-12-22, 15:50: T42 prepared, the inventory of `build/eval-2026-11-17`

Counted, nothing moved. The directory is 124 GB in 327 entries at its top.

| Kind | Files | Size |
|---|---|---|
| patches (`.patch`, `.diff`) | 118 | 6.3 MB (44 of them the nightly tree patches in `brk/`, about 190 kB each) |
| shell scripts | 323 | 0.4 MB |
| Python | 114 | 0.2 MB |
| Java (scratch tools) | 125 | 1.3 MB |
| `kicad_check.out`, `props.txt`, `time.txt`, `summary.md` | 462, 236, 638, 21 | 1.0 MB together |
| nets files | 50 | small |
| sessions | 18 398 | 2.3 GB |
| run dumps and other JSON | 18 781 | 2.0 GB |
| logs | 46 965 | 0.7 GB |
| KiCad boards (copies with a session read in) | 57 032 | 12.0 GB |
| jars | 1042 | 3.3 GB |

The bulk by directory: `night15` 58.5 GB, `day17` 24.2, `day14` 21.4, `pw` 6.8, `night16` 5.0; the rest under
2 GB each.

- **The 680 scripts and patches**: 661 distinct contents, 544 distinct names (`run.sh` in 23 places,
  `night.sh` 13, `bench.sh` 11, `tree.patch` 10, `RouteSome.java` 6). Named in `CLAUDE.md`, `DEVELOPMENT.md`,
  `review-3.md` or the notes by a path: 322; by their bare name: 153; not named: 205.
- **What they hold that a public repository would show**: the home path with the login name in 299 files, the
  machines' names in 76, a path into a personal skill directory in 4 (`kicad_check.sh`'s pad census,
  `~/.claude/skills/kicad-verify/scripts/conn.py`, 41 lines), CPArti's name in 18 (its name only). No password,
  key, token or mail address: the three matches of those words are Java identifiers in a patch.
- **The instruments** (`tools/` there, 51 files, and the run scripts `notes/boards.md` names): `kicad_check.sh`
  finds the repository as three directories above itself and the board only in `boards-large`; `mbeval.sh` the
  same, with the mainboard's plane nets written in it.
- **The baselines `notes/state.md` names**: `day18/mbg-s*`, `mbt-s*`, `ulc-s*`, `ult-s0`, `ulp-s*`, `day17/mb4-s*`,
  `u4-s0`, `glasgow-ow-s0..s2`, `cparti-c0..c2`, `day19/gl-ot`, `night15` to `night17`, `day21/t38`, `day22/t38`,
  and on the second machine only: `day17/glasgow-os-s*`, `glasgow-arcs-s0`, `day18/mba-s0`, `mbp-s0..s2`. The
  second machine's name does not resolve today, so those cannot be copied yet. A baseline run's directory is
  25 MB (`day18/mbg-s0`: session 1.9 MB, dump 2.5 MB, `gc.log` 2.0 MB, the KiCad copy the rest); its small
  files are under 20 kB.
- **The jar holds no licence text**: its libraries are JTS 1.20.0, Tinfour 2.2.0 and Gson 2.13.2, and with Gson the
  errorprone annotations (`com/google/errorprone` is in the jar); Tinfour's jar holds a package
  `org.tinfour.vividsolutions`. None of the libraries' jars carries a licence file: each licence is to be read at
  its source.
- **The disks**: `/` 896 GB free of 1.9 TB; a second disk at `/d2`, 870 GB free, empty.

## 2026-12-22, 16:20: the perturbed baseline of the nine boards

`bench.Perturb --jobs 5 --heap 6g` with `-Dwe.pairs.stop=false` for every run, the jar of the reference run
(`day22/perturb/nine/rr.jar`, the same checksum as `day22/bench/nine2/rr.jar`): 81 runs, 15:43 to 16:18, 35
minutes; all ended, none out of memory. In `build/eval-2026-11-17/day22/perturb/nine` (48 MB, `summary.md`).
Five at once because the user gave 40 GB and the set's own budget would have taken 45.

| Board | Routed (median, range) | Vias | Copper mm (median, range) | Session's check | Open over a run's variants (median, range) | Wall s (5 at once) |
|---|---|---|---|---|---|---|
| pic-programmer | 124 of 124 | 0 | 1906.6 (1901.3 to 1923.5) | 9 of 9 | 0 | 6 |
| pico-vga | 92 of 92 | 64 (64 to 65) | 1104.8 (1052.9 to 1104.9) | 9 of 9 | 0 | 10 |
| juno-chorus | 297 of 297 | 7 (3 to 7) | 4226.7 (4190.5 to 4233.2) | 9 of 9 | 1 (0 to 2) | 17 |
| rp2040-minimal | 79 of 79 | 24 | 1024.0 (1014.4 to 1040.3) | 9 of 9 | 0 (0 to 1) | 32 |
| lily58-pro | 317 of 319 | 61 (59 to 67) | 4646.5 (4562.1 to 4647.0) | 9 of 9 | 0 | 40 |
| km11g-small | all (241 to 246 of as many) | 213 (207 to 223) | 4892.3 (4822.2 to 4962.8) | 9 of 9 | 0 (0 to 3) | 94 |
| rp2350-pico2-bb48 | 129 (125 to 132) of 145 to 149 | 115 (110 to 118) | 1715.2 (1605.8 to 1758.9) | **5 of 9** | 138 (135 to 150), 8 variants | 205 |
| ulx3s | 219 (219 to 220) of 607 | 159 (156 to 159) | 1640.2 (1577.5 to 1695.7) | 9 of 9 | 1121 (1119 to 1128), 8 variants | 288 |
| km11g-big | 396 of 396 | 281 (268 to 284) | 10400.2 (10043.5 to 10773.9) | 9 of 9 | 2 (0 to 5) | 392 |

- **Six boards are complete in every run** (km11g-small's count of connections moves with how its pour's pads are
  joined).
- **lily58-pro's two open connections are the same in all nine runs and in every raced variant**: "2 pads cannot
  be reached by any trace under these rules" (they sit closer to other copper than the clearance and the
  narrowest trace allow). So it is not a board that sometimes completes: it tells versions apart by vias and
  copper only. What it adds is its 68 keepouts and two pours at 40 s.
- **The cheap board whose variants do move is juno-chorus**: 8 of its 36 raced variants leave one or two open
  (17 s a run). km11g-big 11 of 36, km11g-small 5 of 36, rp2040-minimal 1 of 36.
- **rp2350-pico2-bb48 is the board that moves most**: 16 to 20 open in the kept result, every variant incomplete,
  and in 4 of the 9 runs the session breaks a rule at the USB-C connector (three times /USB_D+ against /USB_D-
  at one place, once /USB_CC1 against /USB_D-). Its open nets: /+1V1 in every run (18 lines), the GPIO at the
  QFN in 3 to 5 runs each.
- Wall times with five runs side by side are 1.4 to 1.7 times a run alone (km11g-big 392 s where 243).

## 2026-12-22, 16:22: what of the 124 GB is needed

The user: "what do we really need? Because that seems a large amount of largely historic data no one really
needs anymore." Counted by kind of file:

| Kind | Files | Size | Needed? |
|---|---|---|---|
| checkpoints (`.ckpt`) | 320 | 111.5 GB | no: `day17/gb` 24.1 GB, `day14/base` 22.9, `night15/s0` to `s4` 59.8, `night16/mb-on-s4` 4.7; written by the jars of 2026-12-14 to 17. A checkpoint names its program, `--go-on` refuses another's, and `--go-on-from` would go on from state laid by older code under older defaults |
| KiCad copies of routed boards (`.kicad_pcb`, `.kicad_pro`, `.kicad_prl`) | 143 000 | 12.7 GB | no: made again from the session and the board by `kicad_check.sh` in a minute |
| jars | 1042, 539 distinct | 3.3 GB | the baselines' only; another is built again from its commit and patch |
| sessions, dumps, logs | 84 000 | 4.8 GB | the baselines' and the pictures'; the older ones' figures are in the journal |
| profiles (`.jfr`) | 13 | 0.3 GB | no |
| scripts, patches, small result files | 2100 | 11 MB | yes: into git (T42) |

Without the checkpoints and the KiCad copies the directory is 9.2 GB. A baseline's run directory without its KiCad
copy and `gc.log` is 4 to 6 MB (`day18/mbg-s0` 4.5 MB, `day18/ulc-s0` 1.6, `day19/gl-ot` 4.5); the perturbed
baseline of the nine 46 MB, the bench's reference run 5 MB. `day17/mb4-s0`, which `notes/state.md` names, is
not on this machine. The router is deterministic, so an older run can be made again from its commit, switches and
board; what that costs is the time (the mainboard three to four hours a seed).

`RouteSome` is in the tree (the user): `src/main/java/to/etc/rr/bench/RouteSome.java`, the copy of 2026-12-08
with a description; it compiles against today's code unchanged. Six nets of pico-vga: 51 of 51, the session's
check passes.

## 2026-12-22, 16:28: the bulk deleted, the baselines copied out

The user: "Yes, delete what is not needed." First the baselines copied to `baselines/` at the repository's root
(in `.gitignore`; 396 MB, 4674 files; `rsync` without `*.ckpt`, `gc.log`, the board files of `kicad/` and
`kicad0/`): `day18/mbg-s0..s3`, `mbt-s0..s4`, `ulc-s0..s4`, `ula-s3`, `ult-s0`, `rr-o1.jar`; `day17/glasgow-ow-s0..s2`,
`u4-s1`, `pics`, `cparti-c0..c2`; `day19/gl-ot`, `mba-s0`; `day16-pairs/glasgow-s1`; `night16/ulx3s-on`, `glasgow-on`,
`cparti-on`, `chatelet`; `pbt/f-d40`; `pw/d18-tidy`, `pw/n16-on`; `day22/bench/nine2`, `bench/arcsdef`, `perturb/nine`,
`newboards` (with the source files of coldfire and discretesim-hwtest), `testcard`; `perturb/P-rs` from
`build/perturb`. A session compared byte for byte with its source (`day18/mbg-s0`). Not on this machine, so not
copied: `day18/mbg-s4`, `day17/mb4-s0`, `night17/cparti-on`, `night17/glasgow-on`, and the second machine's
`day17/glasgow-os-s*`, `glasgow-arcs-s0`, `day18/mbp-s*`.

Then deleted from `build/eval-2026-11-17`, each class counted before:

| What | Files | Size |
|---|---|---|
| checkpoints (`*.ckpt`), and the 112 links to them in `day14/t9` and `day15/t9` | 320 | 111.5 GB |
| board files (`.kicad_pcb`, `.kicad_pro`, `.kicad_prl`, `fp-info-cache`) in directories named `kicad` and `kicad0` | 1645 | 6.2 GB |
| the PCBWorld runs' board copies (`pw/*/x`, `pw/*/r`; not `d18-tidy`, `n16-on`); the source boards are in the benchmark's own tree | 138 587 | 4.8 GB |
| the scripted board copies of `day21/t38` (the spoke traces tried by script before they were built) | 332 | 1.2 GB |
| profiler recordings (`*.jfr`) | 13 | 0.3 GB |

The directory is 9.1 GB where 124; the disk has 1010 GB free where 895. Left there: every session (18 472), dump
and log, the 680 scripts and patches, the 462 `kicad_check.out` with their `drc.json` and `conn.txt`, 933 board
files that are not a check's copy (0.4 GB: sources and scratch), the jars.

## 2026-12-22, 16:35: the archive built

The user: "The scripts and patches move into the public repo." `archive/eval-2026-11-17/`, made by
`archive/mkarchive.py` from `build/eval-2026-11-17` with its directories kept: 3853 files, 20.0 MB (730 scripts,
patches and nets lists; 1367 result files `kicad_check.out`, `props.txt`, `time.txt`, `summary.md`,
`results*.txt`; 1288 other `*.out`, `*.txt`, `*.md` under 200 kB; 468 ends of logs, the last 40 lines of each log
of a run that KiCad checked). In the copies the repository's path reads `REPO`, the home directory `/home/USER`,
the login name `USER`; searched after that: no home path, no login name, no mail address, no network address.
A second build into the scratchpad gave the same files. git's ignore rules hide none of them. Not committed.

## 2026-12-22, 16:47: pushed, the remainder removed

The user: "Push, then remove the remainder". `main` pushed (0fade49 to 5dc9037: the review, the bench's boards, the
archive). Then: `ref/` (the designers' routed boards, 34 MB) copied to `baselines/ref/`; each old perturbed set's
`summary.md` (74) and printed log (56) saved as `archive/perturb/` (1.4 MB, the same replacements, not committed);
`build/perturb` removed (2.9 GB); in `build/eval-2026-11-17` every file removed that the archive's rule does not
take (103 798 files, 9.21 GB: sessions, dumps, logs, jars, board files, classes, pictures). Left there: 4685
scripts and small text files, 42 MB on disk, with their real paths. `baselines/` is 429 MB. The disk has 1022 GB
free where 895 this afternoon.

## 2026-12-22, 17:00: the licences into the jar, the instruments into `tools/`, the second machine

The user agreed the licence texts, then: "move the instruments under tools and finish" T42.

**The licences.** Read in each library's project file on Maven Central and at its source: JTS core 1.20.0 the
Eclipse Public License 2.0 or the Eclipse Distribution License 1.0 ("Copyright (c) 2016 Vivid Solutions" in its
sources); TinfourCore 2.2.0 the Apache License 2.0 ("Copyright 2014 Gary W. Lucas"), with one class of JTS in it,
`org.tinfour.vividsolutions.jts.math.DD` ("Copyright (c) 2016 Martin Davis", EPL 1.0 and EDL 1.0); Gson 2.13.2
("Copyright (C) 2008 Google Inc.") and error_prone_annotations 2.41.0 ("Copyright 2015 The Error Prone Authors")
the Apache License 2.0. None has a `NOTICE` file at its tag (Gson, Error Prone) or its root (Tinfour). In the
jar now, `META-INF/`: `LICENSE` (the GPL 3, taken from the repository's root by `processResources`),
`licenses/EDL-1.0.txt` (from JTS's repository), `licenses/Apache-2.0.txt` (apache.org; Gson's, Tinfour's and Error
Prone's own copies are the same text), `THIRD-PARTY.txt`. In the plugin's zip: `plugins/LICENSE` and
`plugins/THIRD-PARTY.txt`, with the plugin and not at the zip's top, since KiCad installs only the zip's known
directories; the other two texts are inside the jar the zip holds.

**The instruments** (`tools/README.md`): `kicad_check.sh` (a board of `boards-large/` or `boards/` or a path; the
pad census is `tools/conn.py`, no longer a file outside the repository), `import_ses.py`, `fill.py`, `pairs.py`,
`names/`; `run_board.sh` (new, from the run scripts of 2026-12-07 to 18: the jar copied, the switches, the commit
with what is changed in the tree, time and memory, then KiCad's check and one line); `pw.sh` (no time limit on a
board any more); `mbeval.sh`, `stages.py`, `psum.py`, `pall.py`, `diag.py`, `cell.py` (a run is its directory, a
set its directory; `rundir.py` finds the dump); `exits.py`, `starved.py`, `grp.py`, `zoneclr.py`, `thermals.py`,
`ball.py`, `near3.py`, `lens.py`, `detour.py`, `wound.py`, `round.py`, `hops.py`, `look.py`. In the tree:
`bench.BoardText names|pads BOARD.dsn`, which writes what the scratch tools `NetNames` and `PadsOf` wrote.

Tried on the baselines:

| Tool | On | Result |
|---|---|---|
| `kicad_check.sh` | `baselines/day18/mbg-s0` (the mainboard) | the stored `kicad_check.out` line for line (11 open of 2358, pairs coupled 93 %) |
| `kicad_check.sh` | `baselines/day18/ulc-s0` (ulx3s) | the stored one line for line (6 open of 831) |
| `kicad_check.sh` | the reference run's pico-vga | 0 open of 229 |
| `run_board.sh` | pico-vga, `runs/day22/try-pico` | 92 of 92, the session's checksum the bench reference's, KiCad 0 open |
| `pw.sh` | `runs/day22/pw-tools`, 4 at once | 98 of 99 and 10 of 10 clean, as `pw/d18-tidy`; 0086 two unconnected |
| `BoardText names` | the mainboard | the stored `names/omnibone-mainboard.txt` byte for byte |
| `mbeval.sh`, `stages.py`, `exits.py`, `wound.py`, `round.py`, `look.py`, `hops.py`, `lens.py`, `detour.py` | `mbg-s0`, `mbg-s1`, the designers' board | ran, figures as the notes have them (128 a variant, KiCad 11 open) |
| `psum.py`, `pall.py` | `baselines/perturb/P-rs`, `day22/perturb/nine` | ran |
| `starved.py` | the ulx3s check | failed on KiCad's other wording of the error ("N spokes connected to isolated island"); mended, then ran |
| `grp.py`, `zoneclr.py`, `thermals.py`, `ball.py`, `near3.py` | the designers' boards, a session | ran |
| `diag.py`, `cell.py` | | **not tried**: no diagnostic run exists any more |

**The second machine** answers again (the user). The baselines that existed only there are fetched into
`baselines/`: `day17/glasgow-os-s0..s2`, `glasgow-ot-s0..s2`, `glasgow-arcs-s0`, `mb4-s0..s4`, `day18/mba-s0`,
`mbp-s0..s2`, `mbg-s4`, `night17/cparti-on`, `glasgow-on`; `baselines/` (501 MB, 4866 files) is copied to it. Its
run directory held 313 scripts and result files and 78 checked runs' logs that this machine did not (the runs
made there, `day17`, `day18`, `night16` to `night19`): added to `archive/eval-2026-11-17/` with the same
replacements (4376 files, 40 MB on disk now; no home path, login name, mail or network address). Its perturbed
sets are the ones already in `archive/perturb/`. Its checkout could not be brought to `main` from here (no access
to the repository from that machine in this session; it is at 0ca681a).

**17:05, the second machine's run directory pruned** (the user: "Delete chatelet's obsolete data in run"). First
the 19 fetched runs' sessions, dumps, logs and KiCad results compared there with `baselines/` (76 files, none
differs; `ref/` the same). Then the rule used here: everything deleted but the scripts, patches and small result
files: 227 345 files, 117.8 GB; 3953 files, 19 MB left; no checkpoint left; 228 GB free became 338 GB. Its
`build/perturb` (2.7 GB, 65 old perturbed sets) went after it (the user: "If perturb files on chatelet is no
longer needed you can delete those too"): its 118 summaries and set logs compared first with `archive/perturb/`,
all the same; `P-rs`, the one set a baseline, is in `baselines/` on both machines.

**Here** what was left of `build/eval-2026-11-17` (42 MB) is removed: all of it is in `archive/` but 1300 `drc.out`,
`conn.txt` and `routes.txt` files, left out of the archive on purpose (those of the baselines are in
`baselines/`). `DEVELOPMENT.md` and three switch pages named paths under it: now `archive/...`, `tools/` and
`runs/`; `tools/docs-check.sh` passes. The suite with `bench.BoardText` and the licence resources: 412 tests, none
failed. The bench check with that jar (`runs/day22/bench-t42`, `tools/bench.sh`): the nine sessions the
reference's, byte for byte.

## 2026-12-22, 17:14 to 17:36: T44, the safety net

Built as `todo.md` T44 lists it. What it found and what was decided on the way:

- **Exit statuses**: 5 a variant failed and was left out (the result is clean; it stands behind 3 and 4, before 1), 6 an
  input that cannot be used, 7 out of memory, 8 a fault, with its stack trace. `DumpRoute` ends with 0 when the board was
  routed and the dump written, as before, else with these. Tried by hand on the jar: 2 (a mistyped switch), 6, 7.
- **The stricter undo checker fails at once on two tests of `PlanTest`** ("stored gate path differs after undo: layer 1
  wire 7", from `Ripup.untangle`): the fault `we.x.paths` was made for, now shown on a small board. With
  `-Dwe.x.paths=true` both pass. The switch stays off (T46 decides); those two tests compare the stored paths only with it.
- `we.peephole.say` was in no switch page; `SwitchesTest` now holds the code, the list and the page together.
- **The suite**: six ball-grid tests were 380 of `RouterTest`'s 393 s; they are in three classes of their own, unchanged.
- **The check** (`tools/check.sh`, `runs/day22/check-t44`): 423 tests, none failed; the nine sessions the reference's byte
  for byte, no variant left out; 9:19 in all.

## 2026-12-22, 17:28 on: T43, the wide set measured once at today's defaults

On the second machine (`~/git/routing/rr-t43`), all six at once, `-Xmx8g`, 4 workers, portfolio 8, with T42's jar
(`runs/day22/bench-t42/rr.jar`, bff4456e). Fetched from the pinned sources of the benchmark collection, exported by
`tools/export_dsn.py`: zones kept, the designers' own rules (cm5io: the upstream project, not the collection's changed
one). No board has a locked track. Chosen: rp2040-devboard (2 layers), seven (4, a rule file), cm5io (4, 32 pairs),
stm32h7-hdmi-sodimm (6, a rule file), buildbotics-controller (4, motor drivers), kintex-pcie (8, 38 pairs).

| Board | Routed | Vias | Wall | Open by variant | KiCad, against the unrouted board |
|---|---|---|---|---|---|
| rp2040-devboard | 96 of 103 | 65 | 61 s | 12, 10, 8, 11, 8, 10, 9, 7 | 7 open of 139; no error added |
| stm32h7-hdmi-sodimm | 278 of 278 | 349 | 256 s | 0, 1, 0, 5 | 0 open of 567; **199 `track_width` errors added** |
| seven | 132 of 138 | 145 | 369 s | 11, 8, 8, 12, 6, 7, 12, 8 | 6 open of 240; no error |

- **stm32h7-hdmi-sodimm: a rule's greatest width is neither kept nor measured** (for T48, a warning for T45). Its rules ask
  0.102 mm on the inner layers (least and greatest) and 0.18 on the outer; the log lists them as taken, the traces on
  In2.Cu and In3.Cu are 0.18, and the router says "widths as ruled -> OK". Its rule for the edge clearance at the card
  connector is not used and the log does not say so (C5).
- seven: both its rules are `memberOfFootprint()`, not supported, and the log says so; they ask 0.10 mm at U3 and U5 where
  the board's 0.2 is kept. Whether the six open ones are there is not looked at.

## 2026-12-22, 17:42: T43, the reader's fixtures

`src/test/resources/kicad/`: four small boards built by KiCad itself (`make.py`, pcbnew 10.0.9), each with its DSN, and
`truth.json`, what KiCad makes of them. `KicadFixturesTest` (5 tests) reads them. **Nothing is mended**: where the reader is
wrong the test holds what it does today, on a line marked FAULT with the review's code and what is right.

| Fixture | KiCad | The reader today |
|---|---|---|
| `rules`: a rule file with ten constraint kinds | | takes `clearance` and `track_width`; names the two rules whose condition it does not know; **passes over eight rules without a word** (C5) |
| `offset`: a drill offset | **the copper moves, the hole stays** (C19, until now from memory) | the hole put in the middle of the copper: wrong |
| `zonehole`: a hole in a zone's outline | not filled; one zone | **the pour is taken to fill the hole, and the hole's outline is read as a second zone** (F3) |
| `areas`: 65 rule areas | | refused with T44's message (C17) |
| a zone written `(layers "F&B.Cu")` | two layers | one zone on a layer of that name, so its settings are lost (F9) |

- **On the real boards**: the drill offsets there are (the mainboard's 144 edge fingers, 43 pads of pico-vga, 2 of
  rp2040-minimal) are all of pads without a hole, so C19 touches none of them. Zones with a hole: pocketbeagle 2,
  pico-vga, rp2040-minimal and cm5io 1 each.
- **Files of KiCad 6, 7, 8 and 9**: the originals of kintex-pcie, buildbotics-controller, rp2040-devboard and cm5io read
  beside the same boards saved by KiCad 10: pads, holes, clearances, courtyards, rule areas and layers alike in all
  four; the only difference is `F&B.Cu` (kintex-pcie one zone, rp2040-devboard its ground pour). Not compared: arcs in the
  old form, padstacks by layer.

## 2026-12-22, 17:46: T43, a board with locked tracks kept

- **`tools/export_dsn.py` has `--keep-locked`** (the locked copper stays, in the DSN as wiring of type "fix") and
  `--lock-nets FILE` (first locks, on the copy, all copper of the nets named). The vias the router may use are written as
  the board without tracks has them (KiCad's export names a kept via's padstack among them). `tools/import_ses.py` puts
  locked copper back should an import take it away, and says so; KiCad 10.0.9 leaves it.
- **Tried whole on rp2040-devboard**, four nets locked (49 tracks, 8 vias; `runs/day22/lock-rp`): 57 locked before the
  import and 57 after; 86 of 95 routed, KiCad 9 open (without locked copper 7: one run each, no comparison), the
  errors those of the unrouted board; two warnings of a dangling GND via that the run without had not (not looked at).
- **The mainboard with the designers' nine pairs locked**: from `baselines/ref/mainboard-designers`, 455 tracks and no via kept
  (441 wires in the DSN). With no nets named the same export gives the test board's DSN but for KiCad's version and the
  rounding of a pad's name (the start of the difference was read, not all of it). Running on chatelet since 17:45
  (`~/git/routing/rr-t43/lock/run-s0`, seed 0, heat 8, 16 GB, T44's jar from before its commit). To be read against the locked
  runs of 2026-12-11 (mean 19.0 open in KiCad, older code) and `day18/mbg-s*` (its own pairs, 11.2).
- **17:47, buildbotics-controller** (wide set, seed 0): 473 of 506, 330 vias, 1115 s, by variant 8, 10, 5, 6, 10, 6, 5, 5 (55); KiCad
  33 open of 890, no error the unrouted board had not (its 3 starved thermals now 2). The 33 are **28 pads no trace can reach**
  under the board's rules, in the motor drivers' fine rows (U1, U11 and others; the variants' counts leave them out), and 5
  routed for and left open: pin 5 (GND) of each of the four drivers, walled in by the router's own vias, and U1-8.
  The one pair (rs485) is no pair to lay (its pads 30 mm apart). As with lily58-pro, the unreachable pads
  hide in the total what moves: read the variants.

## 2026-12-22: T45 (2), a warning for every custom rule not kept

- A line for each kind of constraint the router does not keep to, with the rules that ask it; one for each rule whose
  condition it does not know (both were a part of the long "from X.kicad_pcb" line, or not said); one for a track width
  rule that holds for no net. Silkscreen, texts and courtyards are not named. Tests in `KicadFixturesTest`, whose C5 line is turned round.
- **Corrected: "a rule's greatest width is neither kept nor measured" (17:28 above) is wrong.** The router does keep a
  trace to a rule's `max` (`Locals.width`). On stm32h7-hdmi-sodimm the eight rules hold for **no net**: its nets' class is
  `55Ohm-se_ADDR,Default` (KiCad joins a class that sets no width of its own with Default), and the router
  compares `A.NetClass == '55Ohm-se_ADDR'` with the whole name. **KiCad 10.0.9, asked on a board of three nets**: `== 'X'`,
  `== 'X*'` and `== 'Default'` hold for the net of X and Default, `!= 'X'` does not: as `hasNetclass`. Not mended yet (T48).
- **17:57, cm5io** (T43's wide set, seed 0): **stopped after the pairs, 19 of 32 laid**, 28 minutes; by variant 12, 13, 12, 14, 12,
  14, 13, 11 (101). KiCad: no error the unrouted board had not. Ten of the 13 pairs left meet no room in the gaps, most at the module's
  connector (Module1); two (PCIE_RX, PCIE_TX) cannot leave an end; J12's rows are too narrow for a pair (said before the
  routing). The second run, with `-Dwe.pairs.stop=false`, started by itself (`cm5io-nostop`). **To look at**: the router's own
  measure says a trace of DPHY0_D2_P is 0.744 mm *inside* a pad of TR1_TAP at (149.157, -148.608), and KiCad finds no such error: one
  of the two is wrong about that pad.

## 2026-12-22, 18:08: the net class matching mended; a pair keeps the clearance of another net's class

- **`A.NetClass == 'X'` now holds for a net with X among its classes** (`Dru.hasClass`, in `Kicad.compile` and `truth`; the
  user: "Fix class matching"). `KicadFixturesTest` asks eight conditions with KiCad's answers. **stm32h7-hdmi-sodimm again**
  (chatelet, `rr-t43/runs-cls`, seed 0): **KiCad's 199 width errors 0, no new error**; 276 of 278 where 278, KiCad 2 open in one net
  where 0, vias 343 where 349, by variant 5, 2, 8, 2, 2, 7, 2, 10 (38) where 0, 1, 0, 5 (the race had ended early), 255 s. One seed.
- **cm5io's clearance: the router was wrong, not KiCad.** Traces of the pair DPHY0_D2 run 0.13 to 0.53 mm from pads of the class
  "POE TAPS" (U3-11, U3-12), which asks 1 mm. KiCad gives them as 93 *warnings* (the project sets `clearance` to
  "warning"; some are pads against pads, the designers'), and `run_board.sh` told only errors: it now names copper findings of any
  severity, and the router's own VIOLATIONS. No other board measured has copper clearances below "error".
  **The cause**: in the pairs' first stage the pads of all other nets are copper of no net, and lost their class's clearance
  with it (`PairsFirst`). A pad now asks its class's clearance there where that is more than the pairs keep themselves (only
  there: a pad's own clearance holds inside a rule area too, where a custom rule may allow less). `PairClearanceTest`: a pair
  between two such pads goes round; it fails without the mend. By their DSN the mainboard, Glasgow and ulx3s have no such class.
  cm5io runs again with it (`rr-t43/runs-pc`, the stop off).
- Not mended, the same place: a custom rule that names a class or a net does not see it in the first stage either.
- **18:01, kintex-pcie** (wide set, seed 0): **stopped after the pairs, 36 of 38 laid**, 33 minutes, by variant 7, 7, 8, 6, 7, 7, 7, 8 (57);
  KiCad no error. The second run (the stop off) started by itself.

## 2026-12-22, 18:10: T45, more of the quick wins

(3), (5), (7), (9), (10) and the grid warning of (8), as `todo.md` T45 lists them; `CliTrapsTest`, and `KicadFixturesTest`
for the drill's offset (its C19 line turned round). rp2040-minimal byte for byte the reference. **The gate count (1)**: a line in
each variant's stages, after `negotiated` and after `settled`; rp2040-minimal has at most 9 to 11 wires on a gate, none full at 15.
- **Later that evening**: (4), the rest of (8), (11) and half of (12), as `todo.md` lists them (`CarryTest`, `IoTest`,
  `kicad-plugin/test_core.py`). P9's some 70 assertions on exact text and the memory of the test forks are left as they are.
- **(6) taken out again**: with `corridorCap`'s triangles in a `TreeSet` km11g-big's session differs from the reference (396 of 396,
  276 vias where 283); the eight other boards are the same (`runs/day22/check-t45-5`; 435 tests pass).
- **The gate count on the bench boards** (the same run, by variant, "settled" and "negotiated" together): **gates are full at 15 wires**
  on km11g-big (one variant), km11g-small (one) and lily58-pro (two); most of km11g-big's variants have 13 or 14 on their fullest. ulx3s at
  most 12, the others 11 or fewer. So the limit is met on boards far smaller than the mainboard (T50).
- **A trace's width is never rounded down in the session** (`Ses.w`; coldfire's 0.19812 mm written as 0.1981, 199 errors): up by less
  than 0.1 um, within the margin. coldfire itself not run again.
- **The whole check of all this** (`runs/day22/check-t45-7`, 18:34): 436 tests, the plugin's, the nine bench sessions the reference's.
- **T46 begun (18:35, commit `a573bb5`, jar `runs/day22/rr-t45.jar`): the undo checker (`RR_CHECK_UNDO=1`) on the bench boards at the
  defaults.** pic-programmer passes; pico-vga, juno-chorus and lily58-pro stop at once with "stored gate path differs after undo"
  (`Ripup.untangle`). With `-Dwe.x.paths=true` those three pass, and km11g-small and rp2040-minimal too (not run without it), and all
  five sessions are the reference's byte for byte. rp2350-pico2-bb48, ulx3s and km11g-big with it are running. The checker
  compares the state after an undone try only: it says nothing of the five other corrections by itself.
- **coldfire with the width fix** (`runs/day22/coldfire-w`, 838 s): 326 of 327, 254 vias, KiCad **no error** (199 width errors before), 1 open: the
  routing as before.
- **kintex-pcie with the pairs' stop off** (chatelet, T42's jar, 2470 s): 223 of 232, 494 vias, KiCad no error, 23 open in 5 nets; all eight
  variants end with 9 unrouted (the first two, DDR_DQ2 and DDR_DM at U1: "no way at all", a keepout round them; not looked into).
- **T46, `we.x.paths` on the whole bench** (18:49): with it on and the undo checker, rp2350-pico2-bb48, ulx3s and km11g-big pass too and are the
  reference's byte for byte. So eight of the nine boards were run with it, all clean and unchanged; pic-programmer passes without it. The fault
  is shown on three boards at the defaults. Owed before it is the default: the suite with it on, and a mainboard run.
- **T46, the suite with the corrections on** (19:00, `runs/day22/suite-x`): `x.paths` alone 436 of 436; all six 435, the one that fails
  (`RouterBgaTest.theDeepBallsOfABgaAreRoutedFromTheirDogbones`, line 71) fails with `x.hist` alone too and not with the five others. The
  board is routed whole there; the test looks up a second-ring ball's way out that is not in the result (not looked into further).
- **How often each fault occurs at the defaults** (a scratch jar that counts, the routing the same: nine sessions the reference's;
  `runs/night22/xcount.patch`, logs in `runs/day22/xcount`): **`paths`**: every wire an undo moved back had a stale stored path (pico-vga 47,
  lily58-pro 1360, ulx3s 1150, rp2350 6280). **`hist`**: new via sites that start with an old site's price: rp2350 87 046 of 184 105, ulx3s
  1009 of 20 810, lily58-pro 448 of 6494. **`hold`**: ulx3s, 4 connections held open, all 4 placed. **`viaApart`**: rp2350 and ulx3s have vias
  smaller than the largest. **`catchUp`**: transitions behind at 6067 of 73 269 routes read back on rp2350, 184 of 13 067 on ulx3s, never
  another route for it. **`restore`**: sites do get another net, but the cache was never served stale.
- **The night of 2026-12-22 to 23 on pere** (the user: until 9:00; `runs/night22`, `queue.txt`, `results.txt`, the counting jar, heat 8, 16 GB, two
  at a time, about 2:40 each): the mainboard at the defaults, seed 0 (`c-s0`: against `mbg-s0`, the counts, the gate count of T45);
  the five corrections without `hist`, seeds 0 to 4 (`five-s*`); `x.hist`, seeds 0 to 3 (`hist-s*`). What they decide: whether the corrections do
  harm on the mainboard, by KiCad's open connections against `mbg-s*` (11, 11, 12, 11, 11); a set stops when it is plainly a loss.
- **cm5io whole, the two versions** (chatelet, stop off, seed 0): T42's jar (`runs/cm5io-nostop`, 3642 s) 232 of 256, 411 vias, 19 of 32 pairs laid first,
  variants [24, 25, 25, 32, 20, 24, 23, 23], KiCad 16 open, 95 clearance findings (a warning in that project); with the class clearance kept in
  the pairs' first stage (`runs-pc`, 3031 s) 199 of 245, 341 vias, 18 pairs, variants [44, 48, 51, 48, 44, 50, 56, 51], **43 open**, 25 clearance (24 pad
  against pad, the board's own; one the router's: /USB3-0-RX's P to N 0.1274 where 0.13 is asked, drawn 2.6 um short). The pairs laid are others,
  and shut in the SD connector (54.9 mm2) and the GPIO lines. Chance or not: seeds 1 and 2 of both are running (`rr-t43/runs-seeds`). **The
  wide set is measured.**
- **"Round it a keepout" was often untrue**: at the rim of a pocket of free space the diagnosis said "a keepout" without looking (cm5io has no
  rule area at all). `Diagnosis.Who.rim` names the nearest pad, kept copper or keepout, the connection's own net left out
  (`RouterTest.aPadShutInByPadsIsSaidToBe`). Only the report; ulx3s' session the reference's (`runs/day22/rim`).
- **The bench's ulx3s is an old export**: its DSN has 41 full keepouts, of which 32 are rule areas that forbid only copper pours (8 keepouts in
  `boards-large/ulx3s.dsn`), and no `.kicad_pcb` beside it to say so: 254 pads lie "inside a keepout" and cannot be reached, hence 219 of 607. As
  a check for the same bytes it works; as a measure of the router it does not. **For the user: replace it by the right export, or leave it.**
- **The whole check of the report's fix** (`runs/day22/check-rim`): 437 tests, the nine sessions the reference's.
- **19:15: the five corrections (without `hist`) stop the mainboard after its pairs** (`runs/night22/five-s0`, 932 s): 8 of 9 laid,
  /mpu/ETH_TRD1 "no room in 1 gap" at J1603 (between J1603-4/6 and J1603-3/5); `mbg-s0` to `-s4` lay all nine, the same way on every seed.
  Seeds 1 to 4 taken out of the queue; `viaApart` and the four others are tried apart on the pairs' stage alone (`-Dwe.pairs.only=true`,
  `runs/night22/stage.txt`), and the night goes on with the four and with `hist`, a seed each in turn.
- **20:11: it is `viaApart` that loses the pair** (`runs/night22/stage.txt`, the pairs' stage alone, seed 0): none 9 of 9 (1098 s), `viaApart` 8 of 9
  (ETH_TRD1, as with the five; 1472 s), the four others together 9 of 9 and **the same session byte for byte as with none** (992 s). So
  `paths`, `hold`, `restore` and `catchUp` do nothing to the mainboard's pairs, though 491 stored paths were stale there; `viaApart` lets vias
  stand nearer, another way is taken at J1603, and the stage has nothing that gets the ninth pair through (the kind of T37). It is no
  candidate for the default as it is. The queue goes on with the four and `hist`.
- **cm5io, seed 1** (chatelet, `runs-seeds`): before the clearance fix 218 of 240, variants 201, KiCad 22 open (4239 s); after it 219 of 251,
  variants 254, 24 open (2473 s). Clearance findings 29 and 26, of which 24 the board's own pads: 5 of a pair at a 1 mm pad before, none
  after; after it 2 of 0.127 between the two nets of a pair, as in seed 0, with the same piece lengths (0.1966 and 0.6363 mm): a fault that repeats. Seed 0 was 16 against 43. Seed 2 of both is running.
- **Two teardrops side by side came nearer than the clearance** (cm5io's Module1, pads 0.4 mm apart, USB3-0-RX and PCIE_TX: 0.127 where 0.13 is
  asked): a teardrop was tested against pads, copper and the other traces, never against the teardrops given before it. Now it is
  (`Teardrop.Fits.clearOfGiven`, the plain clearance of the two nets; shorter or narrower where that fits).
  `RouterTest.teardropsSideBySideKeepTheClearanceFromEachOther` gives 0.12696 without it, KiCad's figure. The check: `runs/day22/check-tear`.
- **20:12: the mainboard with the designers' nine pairs locked** (chatelet, `rr-t43/lock/run-s0`, T44's jar, seed 0, heat 8, 8723 s): 1217 of 1226,
  variants 120 [18, 11, 18, 25, 13, 17, 11, 7], 1794 vias, **KiCad no error, 8 open in 8 nets**, 455 locked pieces kept, none put back. The
  same on 2026-12-11: 19.0 open over five seeds; the router's own pairs today 11.2 (`mbg-s*`). One seed. **T43 is complete.**
- Seeds 3 and 4 of the four corrections run on chatelet (`rr-t43/night`), seeds 0 to 2 and `hist` 1 to 3 stay in pere's queue.
- **The check of the teardrop fix** (20:42): 438 tests; eight sessions the reference's; rp2350-pico2-bb48 differs by nine lines, one teardrop of
  /USB_D- left out, and with it its standing violation goes (trace to trace 0.1231 where 0.127 is asked, now 0.1276 and OK). KiCad on both:
  `runs/day22/tear-kc`. **The bench's reference for that board is to be recorded anew: for the user.**
- **A pad's own clearance lost to the hole in its middle** (KiCad on rp2350-pico2-bb48: 25 clearance errors, all of /GPIO44's trace 0.146 from U3-81,
  which asks 0.254, while the router said OK): a DSN pin was matched to the KiCad pad of its number nearest its centre, and of two on one
  centre, a thermal pad and its plated hole, the first in the file won. Now the one of the pin's size (`Kicad.smallerSide`,
  `IoTest.twoPadsOfOneNumberOnOneCentreAreToldApartBySize`). Of all pads of `boards/` and `boards-large/` three change: rp2350's U3-81 (0.254),
  rp2040-minimal's U3-57 and cparti's U5-11 (each lost a value that was the hole's). The mainboard, Glasgow and ulx3s: none.
  **Worth a look: the bench is not checked by KiCad, only for the same bytes; this fault had been there from the board's first day.**
- **cm5io, three seeds: with T45's jar the loss is real** (KiCad open, seeds 0, 1, 2): before 16, 22, 21; after 43, 24, 35; sum of the variants 196, 201,
  170 against 392, 254, 330. But as many pairs are laid (19, 17, 17 against 18, 19, 17) at about the same length, so whether it is the pairs'
  clearance is not shown: T42's and T45's jars differ in more. Being run: T45's jar with only that fix taken out (`rr-nofix.jar`,
  `runs-seeds/nofix-s*`), the same three seeds.
- **21:16: the whole check with both fixes** (`runs/day22/check-pads`): 439 tests; eight sessions the reference's (rp2040-minimal's too, its pad's
  change moves nothing); **rp2350-pico2-bb48: KiCad's clearance errors 28 to none, 19 open for 21**, 125 of 144, 114 vias, variants [19, 21, 20,
  15, 17, 22, 16, 20] for [18, 18, 16, 18, 17, 17, 16, 17]. Not committed: the reference for that board is the user's to record.
- **KiCad on the bench's other boards that have their KiCad file** (`runs/day22/bench-kc`, against the bare board): juno-chorus, lily58-pro,
  pic-programmer, pico-vga and rp2040-minimal have no finding the bare board has not (silkscreen left out); open 0, 2, 0, 0, 0. km11g-small,
  km11g-big and the bench's ulx3s have no `.kicad_pcb` beside them, so KiCad cannot say.
- **21:54: the mainboard at the defaults with the counting jar** (`runs/night22/c-s0`, seed 0, 10 504 s beside other runs): 1231 of 1243, 1891 vias,
  variants 128, KiCad no error, 11 open: `mbg-s0`'s figures one by one (the session's text differs: arcs and spoke traces are newer defaults).
  So nothing of 2026-12-19 to 22 has moved the mainboard's routing.
  - **The gates (C4, T11; T45's last count)**: after the negotiation or the settle **seven of eight variants have gates full at 15 wires**, 1 to 9
    each, on the LED, DBG, MA/MD and FPGA control lines; the eighth has 13 at most. The limit bites on the mainboard: part of T50.
  - **The faults**: `paths` 1 177 602 of 1 177 776 wires moved back had a stale path; `hist` 1 021 477 of 3 625 509 new sites (28 %) began with an
    old price; `hold` 38 connections held open, all 38 placed; `catchUp` 9437 of 1 578 753 routes read with transitions behind and **660 of them
    another route when caught up** (none on the bench); `restore` never stale; `viaApart` nearly every via is smaller than the largest.
  - Checked variant by variant: `c-s0` and `mbg-s0` have the same open counts and not one differing line in the 1167 stage lines of the eight variants
    (the gate line, which is new, left out).
- **22:13: `hist` alone, the mainboard, seed 0** (`runs/night22/hist-s0`, 10 691 s): 1227 of 1243, 1830 vias, variants 140 [14, 19, 18, 22, 14, 17, 18,
  18], KiCad no error, **14 open for the control's 11** (variants 128). One seed.
- **cm5io without the pairs' stage clearance fix** (`nofix-s0`, `-s2`; s1 still runs): 16 and 21 open, variants 196 and 170: T42's figures. **The
  fix is the cause of the loss** (43 and 35 with it), not another change of T45.
  - What the fix changes: eight of the 271 foreign pads, J9's and U3's four taps each (their class asks 1.0). The seeds 0 and 2 look different
    from the first round on: other pairs' ways shut other nets in (with the fix, seed 0: all of the card connector J7 in a room of 54.86 mm2 with no
    way on). **The eight variants of a run share one pairs' stage, so three seeds are three samples, not 24.** Seeds 3 to 5 of both follow on
    chatelet (`seeds2.sh`, about three hours). They decide whether the loss is the fix's or the layout's chance; the fix itself stays either way,
    it is what the board's rules ask (5 findings of KiCad to 0 on seed 1).
  - 22:16: seed 1 without the fix 22 open (24 with it). **All three sessions without the fix are T42's jar's byte for byte**: on cm5io nothing else
    of T43 to T45 moves the routing. Seeds 3 to 5 run.
- **22:34: the four corrections (`paths`, `restore`, `hold`, `catchUp`), the mainboard, seed 3** (`chatelet:rr-t43/night/four-s3`, 8357 s): 1230 of 1244,
  1893 vias, variants 152 [22, 26, 13, 20, 12, 16, 18, 25], KiCad no error, 11 open in 9 nets; the baseline's seed 3: 1230, 1893 vias, 151 [21, 26,
  13, 19, 12, 16, 18, 26], 11 open in 9 nets. A draw; three variants differ by one connection each.
- **2026-12-23 00:24: `four-s0`** (the mainboard, the four corrections, 8972 s): 1231 of 1243, 1891 vias, variants 133 [19, 13, 19, 20, 15, 10, 17, 20]
  for the control's 128, KiCad no error, 11 open in both. Two seeds, two draws in KiCad.
- **An arc too flat for KiCad: 64 shorts reported on cm5io** (`rr-t43/runs-seeds/t45-s4`; found by KiCad only, the router's own check saw nothing). Two
  pair traces bend by 0.1 degree twice within 4.6 mm; `io.Arcs` (`ses.arcs`, the default since 2026-12-22) took that for a curve of 1147 mm. KiCad
  holds an arc's radius at 2^30 nm, 1073.74 mm (tried: 1070 right, 1080 wrong) and takes the copper to be elsewhere. **Mended**: a curve flatter
  than 100 mm stays as drawn (`Arcs.MOST_RADIUS`, `ArcsTest.aLineAllButStraightIsNoArc`). The same session with the two arcs as straight lines: no
  short, the rest as before. The 22 other sessions in `rr-t43` and pere's of these two days have no arc near the limit (largest 101 mm). **The
  fault is in the pushed `main`.** Being checked: `runs/day22/check-arcs`.
- cm5io, seeds 3 and 4, open in KiCad: with the clearance fix 21, 46; without 22, 20 (variants 207, 405 against 286, 180). Seed 5 runs.
- **00:37: `hist-s1`** (8531 s): 1226 of 1243, 1911 vias, variants 156 [23, 20, 19, 15, 24, 20, 16, 19] for the baseline's 128, KiCad no error, **16 open for 11**.
  With seed 0 (14 for 11) two losses of two, the baseline being 11 or 12 over five seeds: **the set is stopped** (seed 2 after a minute, seed 3 not
  begun): two draws more would not make it a default. `hist` stays off: that a new via site begins with an old site's price is plainly not meant,
  but on the mainboard and by December's runs it does no harm, rather the contrary.
- **00:53: the whole check with the three fixes** (`runs/day22/check-arcs`): 440 tests, the plugin's, eight sessions the reference's, rp2350-pico2-bb48
  as in `check-pads` (the arc's limit moves no bench board). Not committed; the user's word on the reference is awaited.
- cm5io with the clearance fix, seed 5: 198 of 244, variants 404, 43 open. Six seeds with it: 43, 24, 35, 21, 46, 43.
- **Why cm5io loses with the clearance fix** (01:00, eleven runs read): in five of six runs with it and one of five without, **nine connections are
  shut into one room of 54.86 mm2 at the card connector J7** ("no way at all"). In all six the pair PCIE_CLK runs along J7's row of pins on F.Cu, on to
  J11's side; in the five others it is on B.Cu there, at least partly. Between the pair and the board's edge the row's pins have no room for
  their vias. So it is not the fix that is at fault but what the pairs' stage does not see: **that a pair shuts in a row of pins of a plain part**
  (`pairs.leaveWays` looks at the balls of grids only). The fix makes the F.Cu way the likelier one. More is lost at J5, J10 and J11 in the same runs,
  not looked into.
- **`pairs.leavePads` was made for this** (2026-12-17; taken out on 2026-12-19: Glasgow 13.0 open against 10.3, three seeds). Put back in a scratch
  copy (`rr-t43/rr-leavepads.jar`, HEAD with `day19/leavePads.patch`) and run on cm5io, seeds 4, 5, then 0, 2, then 1, 3, against 46, 43, 43, 35, 24,
  21. It decides whether the idea is worth building anew; not whether this code comes back: Glasgow's loss stands.
- 00:54: cm5io without the fix, seed 5: 229 of 243, variants 134, 12 open; J7 not shut in. **Six seeds, KiCad open: with the fix 43, 24, 35, 21, 46, 43
  (mean 35.3), without 16, 22, 21, 22, 20, 12 (18.8).** J7 shut in: five of six with it, one of six without. The trial `pads-s*` first ended
  at once (T44's check refuses a switch taken out; the scratch copy's list changed) and was started again.
- **01:01: `four-s4`** (chatelet, 8778 s): 1231 of 1243, 1891 vias, variants 140 [17, 22, 14, 21, 15, 10, 28, 13] for the baseline's 137, KiCad no error,
  11 open in both. Three seeds of five in: 11, 11, 11 against 11, 11, 11 in KiCad, 425 against 416 over the variants.
- **01:47: `pairs.leavePads` does not act on cm5io**: seeds 4 and 5 give the same sessions as without it, byte for byte (46 and 43 open; the KiCad shorts of
  seed 4 are the flat arc's, the scratch jar is without that fix). No round was begun: `shutPads` found no pin that lost its place to the pairs. It
  asks for each pin alone whether a place for a via is within 2 mm (or whether there was none on the board without the pairs either); not whether
  a way leads on from there, nor whether the nine have places at once. The other four seeds stopped or not begun: the switch cannot answer the question.
  **What it would take** (not built; for the user, beside T50): after the pairs are laid, ask for every other connection whether it has a way at all
  on the board with the pairs kept (what `Diagnosis` says at the end as "no way at all", at the start instead), and where a pair takes the last
  way of several, lay that pair again with the place dearer or shut. Odds not known; the most to win on cm5io is about the 16 open between the means
  (35.3 and 18.8). The mainboard's pairs are few and shut in little: hardly a gain there.
- **2026-12-23 02:56: `four-s1`** (the mainboard, the four corrections, 9066 s): 1231 of 1243, 1891 vias, variants 124 [12, 14, 11, 18, 16, 10, 16, 27]
  for the baseline's 128, KiCad no error, 11 open in both. Four seeds of five in: KiCad 11, 11, 11, 11 against the same; the variants 549 against
  544. Seed 2 runs.
- **03:10: the bench with the four corrections on** (`runs/night23/bench-four`, the jar of `check-arcs`): all nine sessions byte for byte as without
  them.
- **03:12: `four-s2`** (9234 s): 1231 of 1243, 1875 vias, variants 137 [18, 10, 22, 11, 17, 20, 18, 21] for the baseline's 143, KiCad no error, 11 open in
  8 nets for 12. **The five seeds of the four corrections are whole:**

  | Seed | KiCad open, the four | Baseline `mbg-s*` | Variants, the four | Baseline |
  |---|---|---|---|---|
  | 0 | 11 | 11 | 133 | 128 |
  | 1 | 11 | 11 | 124 | 128 |
  | 2 | 11 | 12 | 137 | 143 |
  | 3 | 11 | 11 | 152 | 151 |
  | 4 | 11 | 11 | 140 | 137 |
  | mean | 11.0 | 11.2 | 137.2 | 137.4 |

  No error of KiCad in any. A draw: "not worse", not "better". The time: 8357 to 9234 s, the control without them 10504 s (one run, other load beside it:
  no claim of a gain).
- **T46, the conclusion, for the user to decide.** With the four on, the counters say: `paths` mends the stored path of nearly every wire moved back (1 134 296 of
  1 134 309 on seed 1; the counter counts them before the mend); `catchUp` never behind (without: 9437 times, 660 of them another route); no held connection placed
  (without: all 38). Proposed: **`paths`, `restore`, `hold`, `catchUp` the default**: the faults of `paths`, `hold` and `catchUp` do occur, `restore`'s was never
  seen (0 stale in every run counted) and goes along as a guard, measured with the others and at no cost. **`hist` stays off**: its fault occurs (28 % of
  the new sites), but mending it loses on the mainboard (14 and 16 open for 11). **`viaApart` stays off**: it loses /mpu/ETH_TRD1 on the mainboard.
- **2026-12-23 08:17: T46 done** (the user, "Yes to all 3 questions"): `x.paths`, `x.restore`, `x.hold`, `x.catchUp` the default; `x.hist` and `x.viaApart`
  stay off, "out" in the documentation. The whole check (`runs/night23/check-x`): 440 tests, the plugin's, all nine sessions the new reference's.
- **2026-12-23 08:35 to 08:55: the test boards rounded off** (the user asked whether anything was missing; "Yes" to the list):
  - **KiCad's check of the bench** (`tools/bench_kicad.sh`, the last step of `tools/check.sh`, about 14 s): routed against bare, the reference
    `tools/bench-kicad.txt`. Tried on the session that was rp2350-pico2-bb48's reference until this morning: 29 clearance errors added, 21 open,
    `WORSE`. At the record no board has an error added but lily58-pro (2 starved thermals). km11g-small, km11g-big and ulx3s have no KiCad files.
  - **Three boards more on the bench, twelve now**: rp2040-devboard (MIT; 96 of 103, 7 open, the USB pair laid and kept), stm32h7-hdmi-sodimm (Apache 2.0;
    276 of 278, 2 open, six layers, its rule file), both from the wide set, and **rp2040-devboard-locked** (six nets, 80 tracks and vias of the designer
    locked; 88 of 93, 5 open; all 80 the same after the import). The nine others byte for byte as before; the three give the same session on
    every run (two runs each). Their DSNs name themselves `boards/NAME.dsn`.
  - **The wide set**: four boards, `tools/wide.sh`; fetched anew into a scratch directory, all four DSNs as measured (but the first line, a path). The runs of
    2026-12-22 copied to `baselines/wide/` on pere, the small files in `archive/wide-2026-12-22/`.
  - `tools/check.sh` with `TOGETHER=1`: the suite and the bench side by side.
  - Running on chatelet (`~/git/routing/rr-wide`), T46's jar: kintex-pcie, buildbotics-controller and seven, seeds 0 to 4, three at a time since 08:43;
    the perturbed baseline of the three new bench boards (27 runs, `perturb-three`), two at a time since 08:50.
  - 09:00: the whole check so (`runs/night23/check-boards`, `TOGETHER=1`, 10 minutes): 440 tests, the plugin's, twelve sessions the reference's, KiCad as
    recorded.
  - 09:02: **km11g-small and km11g-big with their KiCad files** (from the user's `~/hobby/git/km11-2/kicad`, copies; "Yes, you can commit them"), exported
    anew: the same placement, nets and rules, the rounded pads drawn some micrometres otherwise by KiCad 10.0.9. The router now reads their hole and edge
    clearances, so both references change, by the board and not by the program: km11g-big 396 of 396, 274 vias (283), KiCad 0 open, nothing added;
    km11g-small 245 of 245, 220 vias (242, 207), KiCad 1 open: J1-AC2 of GND, cut off from the pour, which the router's report says too.
    `min_resolved_spokes` in their rule file is not kept to, and said so. The perturbed runs of both on chatelet (`rr-wide/perturb-km`); **`day22/perturb/nine`
    no longer holds for these two**. `BENCH_ONLY` in `tools/bench.sh` routes only the boards named.
    Routed a second time through the bench (09:05): both the same.
- 2026-12-23, the user: runs on pere may take 33 GB together "for the coming period".
- **2026-12-23 09:07 to 09:45: the bench's ulx3s was the whole board with the wrong rules** (the user: "The ulx3s board should have kicad files too"). The
  DSN from the Python project has the same 235 parts, 329 nets and 1160 pins in the same places as `boards-large/ulx3s`, but 0.2 mm / 0.2 mm and vias of
  0.6 mm (KiCad's defaults, no project file found) for 0.127 and 0.419, and 41 keepouts for 8: so 219 of 607 routed. "A part of the board" in
  the notes was wrong. `boards-large/ulx3s` comes from emard/ulx3s 6a92cec, still its newest (the board file the same blob).
  - Now the full board with its KiCad files, **one variant** (`boards/ulx3s.args`, read by `tools/bench.sh` and `bench.Perturb`): 429 s, 483 of 491, 528 vias, KiCad 7
    open; with two variants 632 s and the same routing (the file differs: a few vias in another order, one trace by nanometres; without a race the
    map is prepared otherwise).
  - `BenchBoardsTest`: every bench board has its KiCad files and its DSN its project's width, clearance and via; the script, both references
    and `boards/` name the same boards. By the same comparison all the other test boards (large and wide too) agree with their projects.
  - `tools/bench_kicad.sh` compares place by place, not totals: totals had hidden a starved ground pad on pico-vga and six on ulx3s. Of the solder mask only what a trace or
    via does counts: 3 on ulx3s, at the jumpers D9, RP2 and RP3, whose opening covers both pads by design. The faulty session of rp2350-pico2-bb48: 28 clearance, `WORSE`.
  - **The whole check** (`runs/night23/check-set`): 442 tests, twelve sessions the same a second time, the plugin's, KiCad as recorded; 10:30 side by side.
  - The perturbed baseline of the three new boards (`baselines/day23/perturb/perturb-three`, T46's jar): rp2040-devboard 94 (90 to 101) of 108,
    57 vias; the locked one 85 (83 to 88) of 95, 49; stm32h7-hdmi-sodimm 278 (276 to 278) of 278, 346; no violation in 27 runs.
  - kintex-pcie, seeds 0, 1, 2: 223 of 232, KiCad 23 open, no error, all three; variants 72, 73, 72.
- **2026-12-23 09:45 to 10:15: T47, one set-up of the rules** (C20). `SetUp` holds what was in `Cli.prepare`; the command line and the window
  (`Settings.applyRules`) both call it. What differed, found by comparing every field of the board, the rules and the options (`SetUpTest`):
  - **the edge clearance the project ignores**: the command line kept the copper on the board (0.001 mm), the window kept the net clearance (0.15 on
    rp2040-minimal); the window follows now.
  - **`--ignore-keepouts`** left the areas that keep traces off the plane layers, and the count of trace keepouts, in the window.
  - **a board or project file that cannot be read**: the window warned and routed on other rules; now it refuses as the command line does, and the window's
    message is the input's, not a stack trace. The ways round it are settings (`dsn_alone`, the edge clearance).
  - **not reachable from the window**: `--pair`, `--heat`, `--no-breakout`, `--dsn-alone`; settings now (`pair_width`, `pair_gap`, `heat`,
    `breakout_bgas`, `dsn_alone`). The pairs' note, the tight pairs and the forbidden areas are said in the window too.
  - The router's prices, seed and rounds the window gives are the defaults (tested).
  - Seen by the way: a part's courtyard made of lines started at another corner at every reading (JTS's polygonizer goes by object identity);
    given a fixed order in `Kicad.enclosed`.
  - The window's self-test on pic-programmer and rp2040-minimal: the bench's sessions byte for byte.
  - The whole check (`runs/night23/check-t47`): 449 tests, twelve sessions the same, the plugin's, KiCad's; passed.
  - **KiCad's count of a kind that reaches 199 is chance**: the same ulx3s session gave 3 solder-mask findings of a trace or via, then 2. `tools/bench_kicad.sh` names such a kind and
    counts it no more (the solder mask on ulx3s and lily58-pro).
  - The perturbed baseline of the km11g boards with their KiCad files (`baselines/day23/perturb/perturb-km`): km11g-big 396 of 396 in all nine runs, 281 vias (272 to 303);
    km11g-small 245 (244 to 257) of 257, 220 vias; no violation in 18 runs. buildbotics-controller, seed 0: 473 of 506, KiCad 33 open.
- **2026-12-23 10:00 to 10:30: T48, rule fidelity** (C5, C6, F1 to F3, F5, F6, F9). KiCad 10.0.9 was asked first, on small boards (`kicad-cli pcb drc`), and the
  reader follows its answers:
  - **A custom rule takes the place of the project's value, up and down**: asked for the edge, the holes, hole to hole and the track width; it holds with A and B
    either way round. `memberOfFootprint` holds for pads only, with wildcards. `inDiffPair('x')`: the name up to the side, the underscore before it or not (`/X`, `/X_`; not `/X_P`).
    A condition KiCad cannot read takes the whole file with it: no rule of it is used.
  - **Pair names**: the rule given from memory in the review is right: `DP0`/`DN0`, `D1P`/`D1N` and `P1_P`/`P1_N` are pairs to KiCad.
  - **Built (1)**: a function or comparison that is not known is an `Unknown` in the condition, so its clearance is kept wherever the rest may hold, as the larger, with a warning.
    New: `memberOfFootprint`, `inDiffPair`, `isCoupledDiffPair`, `isPlated`, `isMicroVia`, `isBlindBuriedVia`.
  - **(2)** `io.Limits`: `edge_clearance`, `hole_clearance` (a via's hole and a pad's apart), `hole_to_hole`: one value for the board, the most that may be asked, a warning where only a
    part of the board asks it; `annular_width`, `hole_size`, `via_diameter`: net by net.
  - **(3)** the log names the nets KiCad pairs and the router does not; `--pair-names 'SRX*'` (window: `pair_names`) takes them.
  - **(4)** a hole in a zone is no copper, and no second zone (F3); a pad with `zone_connect 0` is not taken as joined by the fill round it, and a pad's own way of being joined counts in the
    estimate of the fill; `F&B.Cu` is two layers (F9); arcs in zone outlines are followed; a class below the least track width is raised to it (F2); a drill that is not
    known is said (F1); an outline of several pieces, and an inner layer that is nearly all one zone but called a signal layer, are said (F6); `qarc` is read (F5).
  - **Found: KiCad's DSN has a locked arc as the straight line between its ends**, and says nothing of it: the router kept clear of the chord and not of the copper. The arc is taken from the
    `.kicad_pcb` now. A board of three parts with such an arc: 2 clearance errors in KiCad before, none now.
  - A board with a fab house's kind of rule file, routed and checked in KiCad: 54 edge errors before, 6 now, the six pads that stand too near the edge themselves.
  - Not read: `polyline_path` (said, as before): what its numbers mean differs between programs (points, or lines that cross at the corners), and no board here has one to tell by.
  - **What the reader makes of the boards, before and after** (17 boards, every rule, pad, pour and obstacle summed): only three differ. rp2040-minimal's pour 5073 to 4090 mm2, 7 pads more that no plane
    reaches (they lie in the zone's hole); pocketbeagle 8192 to 6104 mm2, 2 pads more; pico-vga 18440 to 18335 mm2, no pad.
  - **The whole check** (`runs/day23/check-t48`): 461 tests, the plugin's, KiCad's check of the bench as recorded on all twelve; nine sessions the same, three not: rp2350-pico2-bb48, rp2040-minimal and
    pico-vga, by the traces into the fill (5 to 3, 2 to 1, 17 to 18: pads joined solid by their own setting, the holes in the zones) and, on the first, two runs the tidying no longer puts back. The same
    connections, vias and pairs on all three.
  - The mainboard was not
    run whole: its rules, pads and pours are read as before, but for two pads joined solid by their own setting, which counts in the traces into the fill only.
- **2026-12-23 10:35 to 11:05: `seven`, and a rule below the board's minimum** (chatelet, `rr-wide`, five seeds each, one program against the other seed by seed):
  - Its two rules (0.1 mm round U3 and U5, `memberOfFootprint`) were read since T48, and the result was that of before (`runs-t48` against `runs`: KiCad 6, 6, 6, 6, 7 open in both, every variant
    the same; the sessions differ in points on straight pieces). The reason: the board's minimum clearance, 0.2 mm, was a floor under the custom rules (`Locals.floor`).
  - **KiCad has no such floor** (10.0.9, small boards): two traces 0.15 mm apart, the minimum 0.3: an error; with a custom rule of 0.1, or of 0, with or without a condition or a layer: none.
  - The floor is taken out for custom rules; it stays for the net classes. The 17 boards of `boards/` and `boards-large/` are read as before.
  - **`seven` then** (`runs-t48b`): KiCad 4, 4, 4, 5, 5 open for 6, 6, 6, 6, 7, no error in any. The kept result gains; the sum over the variants does not move (371 for 366 over the five seeds).
  - The whole check (`runs/day23/check-t48b`): 462 tests, the twelve sessions the same, KiCad as recorded.
- **2026-12-23 11:03 to 13:24: T49, a rule check after the last two passes and their plane guard** (C7, C15):
  - **Measured first**: a check of its own (`realize.LastCheck`) before and after the passes. **Neither broke a rule or parted a plane on any board**: seven boards routed (pic-programmer,
    pico-vga, juno-chorus, lily58-pro, rp2040-minimal, rp2040-devboard, km11g-small) or tidied by `PeepholeRun` from stored runs (the mainboard `mb4-s1`, `mb4-s2`, `mbg-s1`; Glasgow
    `glasgow-on`, `glasgow-os-s0`; CPArti `cparti-on`, `cparti-c0`; ulx3s `u4-s1`). The review had both effects as suspected: they are not shown.
  - **True of the code all the same**: the pass took the planes' state after its changes of layer (`Peephole.hops`), so a plane parted by one was not seen. The mainboard has 2 or 3 such runs.
  - **A fault of the tool**: `bench.PeepholeRun` gave the vias without what their hole asks beyond the ring, and so made 154 rule breaks on Glasgow and 129 on CPArti that the router does not
    make. Mended; figures of 2026-12-18 made by it on boards whose hole clearance goes beyond the clearance are to be read with that in mind.
  - **Built**: `PeepholePass.guarded` (what is broken that was not before: the pass made again with those nets left alone; a plane parted: again without changes of layer, then with the nets in its
    pours left alone; after three times more the routing stays untidied, with a warning); `SpokeTraces.guarded` (a trace that breaks a rule or lies in the pour of a net whose plane is parted is
    taken out). The planes by the stricter of the two estimates (`Planes.strict`), the counts and the pass's own guard as they were. `LastCheckTest`, six tests.
  - **The cost**: a rule check 0.02 to 2 s, a count of the planes 0.1 to 10 s, each two to four times a run.
  - **Inside the router**: the whole check (`runs/day23/check-t49`: 468 tests, the twelve sessions the same, KiCad as recorded), and Glasgow and the mainboard, one variant each
    (`chatelet:rr-wide/runs-t49`): the guard found nothing to do. KiCad 16 and 20 open (one variant: not to be read against the baselines).
  - **Found on the way: T62.** That Glasgow has two pairs of vias with holes 0.230 and 0.239 mm apart where 0.25 is asked. `LastCheck` sees both in the result and had nothing new to report after the
    tidy pass: the routing made them.
- **2026-12-23, 11:25: T50, the odds counted from stored runs (no run).** From each run's `why`: the signal connections open at the end, and where a plane via or a dog-bone stands in the way.
  "All" is every tight gap on the way (cause CHANNEL) beside such a via; "refused" is a via that does not fit (cause VIA) with such a via among its blockers.

  | Board, runs | Open signals | One named or beside a gap | All | Refused |
  |---|---|---|---|---|
  | The mainboard, `mbg-s1`, `-s2`, `-s3` | 33 | 9 | 3 | 3 |
  | Glasgow, `glasgow-ot-s0` to `-s2` | 22 | 6 | 3 | 3 |
  | ulx3s, `ulc-s0` to `-s4` | 14 | 3 (one run, one place) | 0 | 3 |
  | CPArti, `cparti-c0` to `-c2` | 188 | 80 | 35 | 0 |

  - **The mainboard**: "all" and "refused" together at most 1 to 3 a run of 10 to 12, and other things stand there too (traces in the gaps, routed vias, pads).
  - **CPArti**: 27 of its 35 have a plane via at a gap (8, 9, 10 a run), all but one with traces in the gaps as well; the other 8 are gaps between two dog-bones of the lattice.
  - **The mainboard's five seeds are three results**: `mbg-s1` and `-s4` are the same session byte for byte, `-s0` has the same connections open for the same reasons. "11, 11, 12, 11, 11" is three
    draws, not five.
  - **The gates' limit**: no tight gate on the way of any of these 257 connections holds 15 wires (the most on the ways listed is 7). Full gates exist (T45's count), but they do not show in what is
    left at the end; whether they cost anything earlier is not measured.
  - What the count does not see: a way the diagnosis did not choose, and what one via lifted does to the connections after it (T10's ceiling was from routing without any plane via).
- **2026-12-23, 11:34 on: T50, the trial** (`GiveWay`, `-Dwe.giveWay=planes|wires|all`, off; the user: "Build the trial"). A plane via is a pad of the maps and cannot be taken out of them, and a routing
  is only gone on from on the same maps. So: the finished routing kept as locked copper but for what is taken off (`PairsFirst.Copper`), the board routed once more, the two put together.
  - **All open connections at once, traces and all: worse** (rp2040-devboard 7 to 12 or 13, rp2350-pico2-bb48 19 to 30). A trace taken off often finds no way back even to its own place: between kept traces
    there is exactly the room the rule asks, which the maps call too little. So one open connection at a time, the plane vias first, and a trace that finds no way is put back as it was.
  - **Faults of the trial that KiCad's count and a control (nothing taken off, nothing may change) found**: pads shut in by the kept copper not counted as open; a plane net's open join forgotten; the via
    of a kept dog-bone left out of the copper that joins (ulx3s: 112 connections asked for again; `GiveWayTest`).
  - **A fault of the router, mended, on by default**: two pads that locked copper joins were counted as unreachable when no new trace could leave them (`Context.decompose`; stm32h7: 16). The bench the same.
  - **The bench** (KiCad): rp2040-devboard 7 to 5, both by plane vias; rp2040-devboard-locked 5, rp2350-pico2-bb48 19: nothing gained (stm32h7-hdmi-sodimm 2, by the router's count).
  - **CPArti's control** (`runs-t50/cparti-c`, today's defaults, checkpoints in `ckpt-cparti`): 441 of 512, KiCad 62 open, 3898 s. The first trial from its checkpoints took 300 s a turn: `Diagnosis.Who` went
    through every piece of fixed copper for every point; now by an index.
    The same session and the same 63 causes as the control's; a turn 155 s where it was 300.
  - **CPArti, the trials** (`runs-t50/cparti-planes`, `cparti-all`, from the control's checkpoints; one routing, one seed): **`planes` 0 of 26 tries kept, KiCad 62 open as the control's (the same session byte for
    byte), 67 minutes more; `all` 1 of 45 kept (DAC_D4, four traces off), KiCad 61 open, 130 minutes more, two starved thermals more.** The odds had said 8 to 10 a run at most: a plane via named in the way is
    seldom all that is in the way. With it off the connection still finds no way, or (`all`) another one is opened for it. **Not worth keeping by this**; Glasgow, the mainboard and other seeds are not tried.
  - **Taken out** (the user, "Yes", 15:56 on; `notes/tried.md`, `archive/eval-2026-11-17/day23/giveWay.patch`). Kept of it: the pads kept copper joins no longer counted as unreachable (`Context.decompose`,
    `ContextTest`), and the diagnosis by an index of the fixed copper.
  - **The whole check on what is committed** (`runs/day23/check-t49b`): 469 tests, the twelve sessions the same, KiCad as recorded, the guard of T49 without a line in any log.
- **2026-12-23, 16:00 on: T62, the two causes** (mended; the reference recorded anew the same evening, the user: "commit t62 and the new bench ref").
  - **0.230 mm**: a GND plane via beside a via of the pair `/FPGA/RAM + LVDS/Z11`. The vias of pairs laid first are kept as `Obstacle`s, and nothing that placed a via read their drill
    (`Obstacle.viaDrill`); so a locked via of a user's board was not kept from either. Mended in `Room` (plane vias, dog-bones, tidy) and `Legal` (routed vias).
  - **0.239 mm**: `/ADC/DRDY` beside `+3V3`. `Slide.nearAny`, which takes a slid via back, looked at copper only; now at the holes too. Confirmed by a run with that part alone and a print.
  - Three tests more in `HolesApartTest`, failing without the change. The whole check (`runs/day23/check-t62`): 472 tests, 0 failed; eleven of the twelve boards the same; **ulx3s differs** (491 / 497,
    529 vias; KiCad 6 open where it was 7, starved thermals 8 where 6). That is the new reference.
  - **Glasgow, one variant, seed 0** (`chatelet:rr-wide/runs-t62`; before: `runs-t49/glasgow`):

    | | `hole_to_hole` | KiCad open | Pairs laid | Routed |
    |---|---|---|---|---|
    | before | 2 | 16 | 23 | 1316 / 1333 |
    | the part in `Slide` alone | 1 | 16 | 23 | 1316 / 1333 |
    | the whole change | 0 | 28 | 22 (Z13 lost) | 1310 / 1341 |

  - **The pairs' stage alone with the change** (`runs/day23/t62/pairs`): seed 0 lays 22, seeds 1 and 2 lay 23.
  - **Seeds 0 to 2 whole** (seeds 1 and 2: `runs/day23/t62/whole`, four at once under 7 GB heaps, 77 to 99 minutes):

    | Seed | Before: KiCad open, `hole_to_hole`, pairs | With the change |
    |---|---|---|
    | 0 | 16, 2, 23 | 28, 0, 22 |
    | 1 | 24, 0, 22 | 14, 0, 23 |
    | 2 | 18, 3, 23 | 22, 0, 23 |
    | mean open | 19.3 | 21.3 |

    No sign that the change costs pairs (one lost on one seed on either side); the open connections go either way, by more than the means differ. Seeds 3 and 4 are still to be run.
- **2026-12-23: T60 counted, and J7's real cause.** "No way at all" connections in stored runs: the mainboard (5 runs) and ulx3s (5) 0; Glasgow 2 to 4; kintex-pcie 4 to 9; cm5io 2 to 27, the
  nine at J7 in five of eleven seeded runs; CPArti 15 and 16; buildbotics 4; rp2040-devboard 2. Whether pairs cause those of Glasgow and kintex-pcie is not established.
  - **At J7 it is not the pair alone.** `Legal` (where a via may stand) and the edge clearance take the widest clearance of any class for every net. cm5io has a class of four nets that asks 1 mm, so every via keeps
    1 mm. By the router's own `Legal`, J7's strip has 0 mm2 for vias in seed 3 and 8.8 with the classes capped at 0.13; in another run 9.8 and 18.8. Of the unrouted board a via may stand on
    68 % and 81 % (kintex-pcie 65 and 66, the mainboard 83 and 83, stm32h7 58 and 58).
- **2026-12-23: T63, a net's own clearance** (`-Dwe.ownClearance`, and with it `-Dwe.ownClearance.vias`; both off; on top of T62, not committed). Each net's vias keep that net's clearance (the map already
  grows each item by what its own class asks); the edge keeps the project's value, at least the board's normal clearance. `.vias`: two vias keep what their two nets ask.
  - 476 tests, 0 failed, with both off and with both on. The bench off: as T62 alone. On: ten boards as off; pic-programmer (124 / 124 still) and rp2350-pico2-bb48 (109 vias for 114, 126 / 145 for 125 / 144,
    KiCad 19 open as recorded) differ; no new KiCad error.
  - **cm5io, six seeds of each** (`chatelet:rr-t43/runs-own`, `own.sh`, `own2.sh`; done 21:15), KiCad open. No KiCad error or clearance or hole warning that is not there with it off:

    | Seed | 0 | 1 | 2 | 3 | 4 | 5 | Mean | Pairs laid |
    |---|---|---|---|---|---|---|---|---|
    | off | 43 | 24 | 35 | 21 | 46 | 43 | 35.3 | 15 to 19 of 32 |
    | `ownClearance` | 18 | 23 | 20 | 18 | 21 | 21 | 20.2 | 19, 20 |
    | with `.vias` | 7 | 7 | 17 | 7 | 17 | 7 | 10.3 | 21, 22 |

    With `.vias` the worst seed (17) is better than the best with it off (21). The six come in two groups, 7 (21 pairs) and 17 (22 pairs): nearer two draws than six. Next the mainboard, several seeds.
  - **The off side was known already**: seeds 0 and 1 are the stored runs again, variant for variant (`runs-pc/cm5io`, `runs-seeds/t45-s1`). Seeds 2 to 5 are therefore read from `t45-s2` to
    `-s5` (35, 21, 46, 43; the six: mean 35.3) and `off` was not run further (seeds 2 and 3 stopped, `runs-own-stopped`).
  - **Why seeds differ so much (43 and 24)**: not the race. Within a run the eight variants lie close (off seed 0: 44 to 56, seed 1: 28 to 35); between runs they do not overlap. What the variants share is the
    pairs' laying. In seed 0, 9 signal connections are stopped at one place: B.Cu between the kept copper of DPHY1_D1_N and the plane via of Module1-192; in seed 1 that pair is not laid and none is.
  - **A pattern, not a proof**: of the six off seeds the two best (24, 21) are the two that lay DPHY1_D2, the others (43, 35, 46, 43) do not. One pair picked afterwards from 32.
  - **Layings repeat**: by each pair's length, layers and vias, off seeds 0 and 5 have the same laying (43 and 43), and so have `ownClearance` seeds 0 and 1 (18 and 23). Six seeds are fewer than six draws.
- **2026-12-23, 22:00: T36, which parts stand in the way, and would moving them help** (the user's question).
  - **Counted from stored runs** (each open connection's `why`: the gaps too narrow, what stands on each side). Connections a run with a small part (C, R, RN, Q ...) named, and with one at *every* blocked gap:
    CPArti 49.0 and 31.3 of 71.7; the mainboard 5.4 and 1.4 of 10.6; rp2350-pico2-bb48 11 and 1 of 15; Glasgow 7.5 and 0.5 of 25.2; cm5io 2.7 and 0 of 15.7; ulx3s 0.8 and 0 of 2.8; rp2040-devboard 4 and 0 of 7.
  - **Tried by taking the part away, the most a new place could win**: rp2350-pico2-bb48 without C4, C16, C17 (the three named most), three seeds (`runs/day23/parts`, eleven minutes):

    | | Open a variant, mean of 24 | GPIO signals open, best variant | KiCad open |
    |---|---|---|---|
    | all parts | 17.2 | 13, 10, 9 | 19, 15, 17 |
    | without C4 | 16.0 | 11, 10, 11 | 18, 16, 17 |
    | without C16 | 15.2 | 9, 11, 9 | 19, 16, 17 |
    | without C17 | 17.0 | 7, 14, 8 | 18, 19, 16 |
    | without all three | 13.7 | 7, 9, 9 | 15, 15, 15 |

    Without all three the board also asks six connections fewer in KiCad's count. No single part matters; the signals left open are others on every seed.
  - **What recurs over the seeds** (signal nets open in every run, and in any): rp2350-pico2-bb48 1 of 25 (three seeds), the mainboard 0 of 27 (four), Glasgow 8 of 44 (four runs, with and without
    T62), CPArti 26 of 74 (three).
  - **CPArti's parts over its three runs** (`baselines/day17/cparti-c0` to `-c2`): C51 against U1 at a gap of the same four nets each time; C23 with C49, and C29 with C32, narrow a channel in every run (3 to 6 connections).
    C84, the most named of all (27), is at none in one run and has a via on the other side each time; Q6 is in one run only: chance. The three capacitors C51, C23, C49 stand in a column at x 192.5, C32 and C29
    above it, on the left of the FPGA.
- **2026-12-23, 22:20: can a bad laying of the pairs be told early?** (cm5io, from stored runs; `runs/day23/score`, `Score.java`, kept in `archive/eval-2026-11-17/day23/score`: the board with a stored laying as kept copper, then the second
  stage's own start on one thread: each connection asked alone, the first commitment, five rounds of negotiation, the settle.)
  - **The laying decides the end.** The 24 stored runs hold 15 different layings (compared by their copper); runs of one laying end within 1.5 open a variant of each other (49.0 and 50.5; 21.0 and 22.5; 26.8 to 27.9;
    9.0 to 10.0), different ones from 9 to 51. Six seeds are five layings with the switches off, two with `ownClearance`, two with `.vias`.
  - **The score that tells them apart is what is open after the settle**: "real" is the full runs' open a variant.

    | Laying | Real | Score | Pairs | | Laying | Real | Score | Pairs |
    |---|---|---|---|---|---|---|---|---|
    | vias-s0 | 9.4 | 5 | 21 | | own-s2 | 26.8 | 26 | 19 |
    | nofix-s5 | 16.8 | 15 | 19 | | own-s0 | 27.2 | 15 | 20 |
    | nofix-s2 | 21.2 | 18 | 17 | | off-s1 | 31.8 | 21 | 19 |
    | vias-s2 | 21.8 | 22 | 22 | | nofix-s3 | 35.8 | 28 | 18 |
    | nofix-s4 | 22.5 | 25 | 18 | | off-s2 | 41.2 | 32 | 17 |
    | nofix-s0 | 24.5 | 13 | 19 | | off-s0 | 49.8 | 36 | 18 |
    | nofix-s1 | 25.1 | 25 | 17 | | off-s4 | 50.6 | 38 | 17 |
    | off-s3 | 25.9 | 21 | 15 | | | | | |

    Of two layings whose real figures differ by more than 5 it orders 67 of 75 rightly (rank correlation 0.76); of the 11 under the same rules (`off`, `nofix`) 38 of 42 (0.84). The four worst are the four highest.
    Among the good ones it does not find the best. After the negotiation alone: 65 of 75. The other seven tried are worse: no way with nothing else routed 52, the first commitment 55, over-full gates 47,
    violations 51, the pairs laid 46, shut in 33, over-full after the commitment 34 (chance is 37). Lines crossed (what the log prints) 70 to 76 in good and bad alike.
  - **Its cost**: 90 to 170 s a laying on one thread with eight at once; laying the pairs takes 18 to 30 minutes.
  - **Limits**: one board; nine scores tried on the same 15 layings, so the figures flatter the best of them. The laying with the fewest pairs (off-s3, 15) is among the good ones: a choice by this score alone would give
    up pairs for connections.
  - **Do other boards' layings differ as much? No** (stored runs, compared by the kept copper):

    | Board | Runs | Layings | Open a variant, by laying |
    |---|---|---|---|
    | the mainboard, `mbt`, `mbg` (ten runs, five seeds) | 10 | 1 | 16.0 to 19.6 |
    | the mainboard, `mb4` (five seeds) | 5 | 1 | 17.5 to 24.0 |
    | ulx3s, `ulc` | 5 | 2 | 4.6 to 8.0 and 7.4 |
    | Glasgow, `os` (three seeds, eight variants) | 3 | 3 | 13.4, 12.2, 12.2 |

    So nothing to choose from there, and the score was not run on them. Glasgow with one variant: the same laying (`before-s2`, `t62-s2`) ends 18 and 22 open in KiCad; the two runs of 22 pairs 24 and 28, the
    four of 23 pairs 14 to 22: one variant each, no more than a hint.
  - **What it says of our measuring**: seeds do not vary the pairs' laying on the mainboard. Five seeds of a change that alters the laying are five draws of the routing after it and one draw of the laying.
- **2026-12-23 22:30 to 2026-12-24 10:00: T17, one more try for what is open, at the very end** (`runs/day23/t17`; tools in `archive/eval-2026-11-17/day23/t17`). The finished
  copper is held fixed, a new map is built round it, and only the open connections are asked for (`Ripup.fill`, drawn by `Router.realize`); KiCad checks before and after.
  - **More tries for a via do not help**: 300 instead of 8 won one connection over 22 stored runs.
  - **By the router itself**, one variant with all copper locked (`go.sh`), KiCad open: the mainboard seed 0 11 to 11, Glasgow (one variant, `t62-s1`) 14 to 13, CPArti `c1` 60 to 58; no new kind of error. On
    the mainboard that run laid the planes' vias anew (1891 vias before, 2593 after), so it does not show what the last try alone would do.
  - **Only the open connections added** (`Fill.java`), ten stored runs, KiCad open before and after:

    | Run | Before | After | Laid |
    |---|---|---|---|
    | the mainboard `mbg-s0`, `-s1`, `-s4` (one case: the same copper added) | 11 | 10 | /mpu/SD_CLK |
    | the mainboard `mbg-s2` | 12 | 11 | /mpu/SD_3V3 |
    | the mainboard `mbg-s3` | 11 | 11 | /power/EN_EXT, but its trace cuts the pour of /power/EXT_IN, which opens at U10.5 |
    | Glasgow, one variant, `t62-s1`, `before-s2` | 14, 18 | 13, 18 | /USB/VBUS, none |
    | CPArti `c0`, `c1`, `c2` | 61, 60, 63 | 61, 59, 63 | none, Net-(BTN1-Pad2), none |

    No new KiCad error. (The first time /mpu/SD_CLK stood 0.1991 mm from a via where 0.2 is asked: the tool drew vias as polygons inside their circle. Drawn round it, the five
    cases that laid something, one of each kind, lay the same and the error is gone.)
  - **So**: at most one connection a run: of the eight different cases four gain one, `mbg-s3` gains none net, three lay nothing. A pass of it needs a guard for the pours, as `LastCheck` has. Not built.
- **2026-12-24 09:50: T63, the mainboard started** (`chatelet:rr-t43/runs-mbown`, `mbown.sh`): `ownClearance` with `.vias`, seeds 0 to 4, five at once at heat 4 under 8 GB heaps, against T46's
  `four-s0` to `-s4` (KiCad 11 open on each). They decide whether it does the mainboard no harm. The jar has T62 as well, which those runs do not: a loss would need a run with the switches off first.
- **2026-12-24 10:00 on: T17, the last try built** (the user: yes; `-Dwe.lastTry`, off; `LastTry`, `bench.LastTryRun` does it to a stored session; not committed). After the tidy pass, before the spoke
  traces: the finished copper held, a new map round it, `Ripup.fill` on the open connections of routed nets (not the planes', not the pairs'), then `LastCheck`: what breaks a rule or parts a pour is taken off and the
  rest tried without it. The nets that got a trace are tidied and given teardrops (`PeepholePass.only`).
  - **On the stored runs** (`runs/day24/lasttry`, the traces there not tidied): KiCad as the trial's table above in all eight cases; at `mbg-s3` the guard takes /power/EN_EXT off again, /power/EXT_IN stays whole, 11 open.
    No new KiCad error. 13 to 46 s a board, five at once.
  - **How the held copper is drawn decides it.** With the copper the pairs' stage keeps (`PairsFirst.Copper`: a shape a segment, vias of 16 corners round the circle) the mainboard's map took 92 s, and /mpu/SD_CLK did not fit:
    those corners stand out 8 um on a via of 0.8 mm. A shape a trace (parted where the rule areas change) made it 45 s and changed nothing else; vias of 32 corners (2 um) let /mpu/SD_CLK in. Glasgow's `before-s2` went the other way:
    /USB/VBUS laid with the coarse shapes, not with the fine. These are fits by a hair.
  - **The whole check, off and on** (`runs/day24/check-off`, `check-on`): 481 tests, 0 failed, both ways; the twelve sessions the reference's byte for byte both ways, KiCad as recorded. On, the five boards with something
    open got nothing (15, 7, 4, 3 and 2 connections asked for, 0.4 to 3.6 s). So no whole run has laid anything with it yet: putting a new trace into a finished result, with the tidying, is shown by `LastTryTest` only.
- **2026-12-24 11:25: whole runs with `lastTry` on queued** (`chatelet:rr-t43/runs-lasttry`, `lasttry-whole.sh`, the jar of bc7fca3), after T63's set: the mainboard seeds 0 to 4, then Glasgow and CPArti seeds 0 to 2. The last
  try moves nothing and logs what it laid, so each run is its own control: looked for are a new KiCad error and what it wins. The mainboard's five are also T63's runs with its switches off, with T62 in them.
- **2026-12-24, 12:50 to 13:10: seven electrical findings on the mainboard** (`mainboard-findings-1.md`, by the session that works on that board; answers and evidence in it). No run made, nothing changed. Two faults found in the code:
  `Router.branches` narrows every plane join of a net to its narrowest one (U1304-8's 0.35 mm pin gives the buck's inductor L3-2 0.335 mm on `+3V3`), and a pour with one pad of its net, or with other nets' pads in it, is no
  target for a trace (U10-6 of `EXT_5V`, open in KiCad in `mbg-s0`; U10-5 is called unreachable though its pour joins it). The pairs' laying changes with small changes of the board (9, 8 and 7 of 9 on three versions).
  A third case of the narrowing, found by the reviewer and confirmed by the geometry: `Router.ends` merges end areas less than a class width apart at the narrowest, so R27-1 (a divider resistor's 0.8 mm pad) makes `BUS_5V_F` 0.81 mm
  between F1 and Q2, the board's whole current. No finding is disputed any more; the acceptance measures are in the file.
- **2026-12-24, 13:00 to 13:15: a rule that keeps nets off a layer** (the user: "Let's do both", the rule into the omnibone board's own `.kicad_dru` and its support here; MF3). `(constraint disallow track)` is read
  into `Rules.netClosed` (net -> layers); `Board.traces(layer, net)` asks it in the searches, the escapes, the pairs' ends and ports, and the tidy pass; `LastCheck` and `io.Check` find a trace that breaks it. Not kept to, and
  said: one that holds only in places, and what else a rule forbids. No board of the bench or the wide set has such a rule. Tests: `ClosedLayerTest`.
  The mainboard's pair stage with the rule, seed 0 (`runs/day24/fcu/s0`, 5:50): **8 of 9 on F.Cu alone**, no via, KiCad no error with the rule in its file. Open: PCIE_REFCLK, six rows inside U1: its balls got a dog-bone
  to B.Cu, which leads nowhere (now left out, `Dogbone.leads`). The price is length: MPU_PCIE_RX 321 mm (64 in `mbg-s0`), ETH_TRD3 156 (72), ETH_TRD2 130 (92).
  The second run, with `Dogbone.leads` (`s0b`, 5:36): the same eight pairs, the same lengths; PCIE_REFCLK open still, now walled in by plane vias alone (U1-F5, E7, G6, G7, E5). Against the reference routing (all nine on F.Cu):
  its refclk runs down the column between the balls at x = 143.5 and 144.5 at 0.1 mm, and no via stands in that column above row G: the dog-bones of the plane balls beside it all stand in the next columns. The router puts its
  plane vias without asking what a pair that cannot go down needs; `pairs.moveVias` moves the fan-out's vias only, not the dog-bones. MPU_PCIE_RX is 64.4 mm in the reference (321 here): one layer does not force the detour.
  Here it goes round the Ethernet pairs by x = 28, where the reference passes beside the connector. Not yet done: the whole check of the change (`tools/check.sh`), after the reviewer's run.
- **2026-12-24, 13:50: the whole check of the layer rule** (`runs/day24/check-fcu`): 487 tests, the plugin, the twelve bench boards byte for byte, KiCad as recorded: all passed.
- **2026-12-24, 13:55: T65, the reports** (nothing in the routing changes). `run_board.sh`'s result line says "STOPPED after the pairs (status 4)" (tried on the stored
  `runs/day24/fcu/s0b`; `mbg-s0`'s line as it was). A pad no trace can reach is named with its net, "U10-6 (EXT_5V)". New `plan.Splits`: where a pair runs over the
  edge of the plane beside its layer, by the pours' outlines, every 0.1 mm of the drawn traces; in the log, the notes and the dump (`pairs_over_splits`).
  On stored results: `mbg-s0` five pairs (PCIE_MPU_TX, PCIE_REFCLK with N only, ETH_TRD0, TRD1, TRD3), the same five the reviewer counted (MF3); `s0-goon` five,
  PCIE_MPU_TX_P three times and its N once, as R5 says; the pairs on F.Cu alone (`fcu/s0b`) none; ulx3s two (USB_FPGA_PULL_D with P only, USB_FTDI_D at the end of the plane);
  km11g-big and stm32h7-hdmi-sodimm none. Not seen by it: a pour cut by traces, the holes round vias.
- **2026-12-24, T17's queue on chatelet started anew as `lasttry-resume.sh`**, before any of its runs had begun: the same runs with checkpoints (every 5 rounds); started again after a
  stop, it leaves what is finished and goes on with the rest.
- **2026-12-24, 14:03: the whole check of T65** (`runs/day24/check-t65`): 491 tests, the plugin, the twelve boards byte for byte, KiCad as recorded: all passed.
- **2026-12-24, 14:07: T66, the report half** (nothing in the routing changes). New `plan.Thin`: for every net whose class is wider than the default, each run of trace narrower
  than the class that joins what no copper of full width joins; those that end at a lone pad only where narrower than the pad (0.03 mm allowed), not the ways to balls, not under 0.3 mm.
  In the log (four a net, those that several pads hang on first), all of them in the notes and the dump (`narrower_than_class`). Tried on stored results, the widths taken from
  the session: `mbg-s0` 0.2 s. It names every place of the reviewer's list (`ev/pw_rr0`) but the ones they withdrew or that are as wide as the pad (`+5V` at U3, U5, and Q2 at 0.61):
  `BUS_5V` 5.6 mm and 2.2 mm at 0.80 to F1-1, `BUS_5V_F` 0.81, `+3V3` at L3, C37 and C38 0.335, `MGTAVCC`, `MGTAVTT`. On `s0-goon` also `+5V` at Q2-1, -2 and -3 at 0.16, and `BUS_5V_F` 0.5 mm wide for 4.1 mm on B.Cu.
  A first form looked at each run by itself (is it the only way?) and missed L3: two narrow ways side by side, each excused by the other. ulx3s and km11g-big: none.
- **2026-12-24, 14:18: the whole check of T66's report** (`runs/day24/check-t66r`): 496 tests, the plugin, the twelve boards byte for byte, KiCad as recorded: all passed. In a run: pic-programmer names one place (VCC, 0.25 mm wide for 1.1 mm at JP1-1).
- **2026-12-24, 14:27: T66, the width half: `we.ends.own` (off).** Which pads set the widths on the mainboard (`Router.ends`): F1-2 (1.26 x 1.76), R27-1 and R26-1 one area at 0.81; the joins of `+3V3` all at U1304-8's 0.335; in `s0-goon`
  Q2's 0.16 the same way. With the switch each pad has an area of its own width, areas of one width are one area (fewer of the 62), and a via's holds only to where the wide trace's round end reaches it.
  The power nets alone (`RouteSome`, `runs/day24/ends`, 72 and 98 s): `BUS_5V` 7.3 mm at 0.80 to 1.4 mm, `BUS_5V_F` gone from the list (F1-2's own 1.26), `+3V3` at L3, C37, C38 the class's 0.6. **But `EXT_IN` three connections open**:
  among its small parts it went through only because one pin (U10-5) held the whole area at 0.29 (0.5 by the board's rule). Hence the trial (`endsOwn`): each net the switch makes a difference to is laid alone on the empty board both ways (`Ripup.fill`), and keeps
  the common width if more is open with its own. The whole mainboard: `EXT_IN` 4 open against 1, so as it was; about 12 s. In the cut-down run of the power nets the trial does not see it (1 against 1: the other nets' pads have no net there, so no clearance of
  a class), and three stay open there still: such a run cannot judge this switch, whole boards must.
- **2026-12-24, 14:59: the checks of `we.ends.own`.** Off (`runs/day24/check-own-off`): 500 tests, the plugin, the twelve boards byte for byte, KiCad as recorded: all passed. On: the suite 500 tests, all passed
  (`runs/day24/suite-own-on.txt`); the twelve boards the same sessions as with it off (`runs/day24/check-own-on`): none has a net the switch makes a difference to, so the bench shows no harm and no gain. (The bench with it on was
  started twice into one folder by mistake; the table is mixed, the sessions were compared after the second had ended.) Only whole mainboards can judge it.
- **2026-12-24, 15:05: a short piece between a long track and its arc** (seen by the user on km11g-big, routed through the plugin; T70). /I08_1 round the via of /I28_1 (283.14, 233.08), F.Cu: a straight track of 24.97 mm ends 0.158 mm before the arc's
  first corner, and turns 18 degrees there; it passes the via's middle at 0.733 mm where the arc's radius is 0.726. From the code, not yet tried: a straight piece must save 0.02 mm (`Peephole.LEAST`), here it would save about 0.008; the second
  rounding takes corners over 30 degrees only (`SHARP`). /I06_1, one track further out: a curve of 4 mm radius in steps of 4.7 degrees stays five segments, its corners 0.003 mm off the arc (`Arcs.MOST_OFF` 0.001). Counted in the bench's sessions
  (a piece under 0.4 of the arc's radius at an arc's end, turned over 1 degree from a piece over three times as long): km11g-big 46 of 1006 arcs, ulx3s 40 of 807, stm32h7 14, juno-chorus 13, km11g-small 13, pic-programmer 10, both devboards 8, lily58 and
  rp2040-minimal 6, rp2350 3, pico-vga none.
- **2026-12-24, 14:32 to 15:18: T67, a lane kept free for a ball that cannot change layer** (branch `t67`, not finished; `Dogbone.lanes`, `kept`). For a deep ball of a net with layers closed to it, the straight lane to the array's edge that costs the
  other balls least is kept clear of vias. The mainboard's pair stage, seed 0, with the rule "Pairs on F.Cu" (`runs/day24/fcu/t67`, 332 s): eight of nine still, no KiCad error; PCIE_REFCLK's P and N each get a lane, and P's lane is taken by
  PCIE_MPU_TX_P. The two in one lane need 0.5 mm, and the balls leave 0.5 mm: the router keeps 0.001 mm over each clearance, so it does not fit. Tried: 0.09 mm in the neck areas on a copy of the rules (`fcu/board09`, `fcu/t67-09`): **all nine laid
  on F.Cu**, seen from the run going on past the pairs' stage; it routes the whole board now (the user: let it finish). 0.09 mm is a choice for the board, and its maker's limits decide.
- **2026-12-24, 15:20: T69, `we.pours.join` (off).** D5's cause put right: `EXT_5V pour` too has other nets' pads in it, U10-4, -5 and -7, as `EXT_IN pour` has U10-1, -6 and -10, each 0.036 to 0.045 mm2 over the border (0.06 mm for the small pins);
  one such pad makes a pour a flood. With the switch, pads whose centre is outside the pour are cut out of it with their clearance (the zone's own if that is more), and each piece left at a surface pad of its net is an island, also with one pad
  (`Board.loosePours`). Boards it changes (`Pours.sort` off and on): the mainboard (both pours), cparti (+5V, SW_5V, VDC), rp2350-pico2-bb48 (one of 0.6 mm2 at C11); no other. The two nets routed alone on the mainboard
  (`runs/day24/pours`, 81 and 71 s): KiCad has `EXT_5V` open at U10-6 with it off, joined with it on; `EXT_IN` joined both ways; the same errors and warnings. Whole boards are to come.
  In the same check: what the files ask and the router does without (a custom rule not kept to, a file not read) is a remark in the notes, and the plugin's window says so when there are none (the user's km11g-big, whose notes were empty and rightly so).
  The whole check (`runs/day24/check-t69`): 499 tests, the plugin, the twelve boards byte for byte, KiCad as recorded: all passed.
- **2026-12-24, 16:00: the mainboard's computing time** (T72). Seed 4 on chatelet, `night/four-s4` (heat 8, 8 workers, 16 GB, 2026-12-23) and `runs-mbown/s4` (T63, heat 4, 4 workers, 8 GB, five at once): 8 778 and 21 634 s; user time 88 659 and 138 272 s;
  1014 and 642 % of a core; rounds 63 and 64; the pairs alone 896 and 1170 s; the collector's pauses 144 and 345 s, its concurrent cycles 3 833 and 7 975 s by the clock (on several threads). The later run also had `we.check.local` on, by mistake for a timing.
  chatelet has 24 cores of two threads: five runs at 6.4 threads each are more than one a core, and two threads on a core each count full time for less work. Which of these makes the 56 % is not known yet.
- **2026-12-24, 16:17: T70 done.** Three causes: a straight piece ended only at stops of 0.25 mm or corners, and never past `LOOK` (25 mm); corners under 12 degrees were never rounded (`Smooth.MIN_TURN`; /I08_1's came from the drawing, not from the pass);
  wide curves stood more than 0.001 mm off their arc. Now `Peephole.touch` finds the end to 0.001 mm, `soften` takes corners over 1.5 degrees that are no curve's, `finer` cuts wide curves anew (clearance checked). Found by the suite on the way: the new
  arcs were measured on their chords, the session's arc lies up to 0.001 mm further in, and the margin went (juno-chorus 0.6348 at a rule of 0.635); now measured on the true arc too. `RouterTest.aPlaneViaIsPlaced...` measures to the via's circle, not its polygon.
  Tried and out: a straight piece run on where it saves nothing (stm32h7 10 corners over 8 degrees where 1).
  The whole check (`runs/day24/check-t70b`): 505 tests; the twelve boards the same routed and vias, the least gaps as before, KiCad as recorded; the sessions differ, the reference recorded from that run. Turns over 8 degrees between a long piece and an arc:
  22 to 7 (km11g-big 4 to 0, stm32h7 5 to 1, ulx3s 12 to 6). The pass on ulx3s 33.0 to 44.6 s; 4 % more wires.
- **2026-12-24, 16:00: T72, the collector.** By the threads of the four T63 runs still going, 43 to 45 % of the computing is G1's concurrent marking (s0: 61 580 of 142 584 s). A humongous allocation (over half a region, 2 MB at 8 GB) starts a cycle whenever the heap is over
  45 % full; the mainboard holds 5.7 to 6.7 of 8 GB from its second eighth on: 6 663 cycles (2 657 in `four-s4` at 16 GB). The pairs' stage hardly has it (3 %). Being measured on ulx3s at 4 GB (`chatelet:rr-t43/runs-t72`): regions of 32 MB, the parallel collector, two marking threads. T17 waits for it (the user).
- **2026-12-24, 16:30: T71, the test.** Four boards routed with `--no-ses-teardrops` (`runs/day24/t71`; wires in the session: pic-programmer 337 for 1209, juno-chorus 1075 for 2186, km11g-small 1691 for 5270, rp2040-minimal 277 for 1358), KiCad's own teardrops drawn by the
  editor on an offscreen display (a plugin of the test's own, `t71/tool/td.py`). `SetTeardropsEnabled` on a pad draws nothing by itself; KiCad draws with the next edit through its own tools. Three ways: pads on, then the session imported: the pads' only (km11g-small 446 areas), the
  imported vias have the flag off; KiCad's window "Set Teardrops": pads and vias (863); **the session imported, pads and vias on, then the menu's "Fill All Zones": the same 863**. KiCad's check, no teardrops against its own: the same violations and open connections, pads' only on all four,
  pads and vias on km11g-small and rp2040-minimal. Not tried: a board without zones, undo.
- **2026-12-24, 16:31: T63's mainboards, three of five** (`chatelet:rr-t43/runs-mbown`): s0 15 open (1227 of 1245, variants 156, 23 431 s), s3 15 (1227 of 1243, 142, 23 796 s), s4 14 (1228 of 1243, 126, 21 634 s); KiCad no error; `four-s0` to `-s4` 11 each. s1 and s2 stopped after
  6 h 39 min: for "no worse" they would have had to come in at about 5 open. `we.ownClearance.vias` is no default as it stands. Whether T62 has a part in it (these runs have it, the `four` runs do not) T17's seeds 0, 3 and 4 tell.
- **16:33: T17's and T66's mainboards: seeds 0, 3 and 4 first** (the user), 1 and 2 only when those look good; a default still takes all five. The scripts take `SEEDS="1 2"`. They wait for T72's measurements.
- **2026-12-24, 16:47: T71 built** (the plugin's dialog, "Teardrops": KiCad's own, the default; as short tracks; none). After the import the plugin turns the teardrops on (the pads only where no pad has them yet) and sends KiCad's own "Fill All Zones"; the window takes `--no-ses-teardrops` and
  `--ses-teardrops`, its setting untouched. Found on the way: **KiCad's DSN export writes every teardrop area as a plane** (km11g-small 865 for 2), so a board with KiCad's teardrops was read wrongly by the plugin until now; `prepare.py` takes them out of the copy (the DSN then the same line for line).
  Driven in the editor offscreen, the real plugin with its two dialogs answered: km11g-small 863 areas, again 863, undo 0; KiCad's to none 0, to short tracks 0; juno-chorus (no zones) 565, then another routing 570, the same as that routing fresh. KiCad's check: only what is there without teardrops. `board.Remove` of
  the old areas inside the editor breaks its Python ("SwigPyObject"): KiCad's own command takes them away.
- **16:48: T72's first measurement was no measure**: ulx3s holds 1 GB of 4 (the collector 10 %); stopped after 18 minutes. Again in 1.5 GB, eight settings at once, the shares over six minutes (`chatelet:rr-t43/runs-t72b`).
- **16:40: T70 again** (the user: segments still at /I08_1 and /I06_1 of km11g-big, 283.1, 233.1). Two arcs where one fits, and a turn of 9 degrees at the other end of the same track (296.6, 256.8); the count of 16:17 looked only at pieces beside an arc and missed those. `Peephole.gather`: the pieces between two straight ones of
  0.3 mm or more replaced by the widest one arc that fits, or by one of the arcs that are there, tangent from both ends; repeated near what changed. Three things in its way: a search by steps misses an arc held on both sides (so the arcs there are tried); the chords stand up to 0.001 mm outside their arc (`Arcs.exact` draws
  them within 0.00005 first); a tenth of the margin is given (`SLIP`). Every bend counted now (`bends.py`).
- **16:54: T72, eight settings, six minutes** (ulx3s, 1.5 GB, seconds of the router / of background marking / of the collector's pauses): G1 as it is 592 / 42 / 33, regions of 16 MB 598 / 24 / 27, two marking threads 592 / 38 / 34, marking from 80 % full on 596 / 1 / 29 (2 cycles for 83), 3 GB 591 / 33 / 31; the
  parallel collector 605 / 0 / 38, with 8 threads 603 / 0 / 21, and 3 GB 589 / 0 / 17. No more than a direction: the board held 0.55 GB, far from the mainboard's fullness. So T17's mainboards measure it (three at once, 12 GB each; the settings do not touch the routing): seed 0 G1 as it is, seed 3 G1 marking from
  75 % on, seed 4 the parallel collector with 8 threads. T17 started 16:55.
- **17:03: T70's second part checked** (`runs/day24/check-t70c`): 506 tests; the twelve boards the same routed and vias, the least gaps at the rule or over, KiCad as recorded (lily58-pro one starved thermal fewer, 1). Bends with no arc in them, all twelve: over 3 degrees 16 403 (before T70), 15 288 (its first part), 10 853; at tracks over
  2 mm 2 284, 1 889, 1 440; over 8 degrees 11 360, 11 253, 7 891. The pass on ulx3s 44.6 to 38.8 s, km11g-big 3.3 to 3.9 s. The reference recorded from that run.
- **2026-12-24, after 17:10: T70 and T71 tried by the user in the editor**, by hand, with the plugin of `d31fcc0`: the teardrops work, the traces are clean.
- **17:26: the suite with `we.pours.join` on**: 506 tests, 1 failed: `PoursTest.aWalledInPadIsRoutedThroughItsPour`, whose first half wants the pad unreachable without the switch. That is now asked only with it off; the class passes both ways. Whole boards still owed.
- **2026-12-24, 17:46: `we.pours.join` on rp2350-pico2-bb48** (`runs/day24/pours`). One run against the same jar without (`check-t70c`): KiCad 19 to 17 open, no error, vias 114 to 107; two pours of +3.3V copper to end on where one was. Nine perturbed runs against `day22/perturb/nine`: the router's open 18.0 (16 to 20) to 17.2 (16 to 18)
  on average, 6 better, 1 the same, 2 worse; the 72 variants 17.60 to 16.61 (each set spread 2.3, so a standard error of 0.4 on the difference). The stored set is of 2026-12-22 and its code routes this board a little otherwise (145 connections for 144), so the gain is not proven the switch's.
- **17:45: T72**, the collector for 100 s of the router on T17's mainboards after 50 minutes: G1 as it is 30, from 75 % on 9, the parallel collector 3.
- **17:40: the placement mode merged** (`rr --place`, `notes/19-placement.md`; the user; from another working copy, fast-forward to 786b1d6).
- **18:03: the same nine without `we.pours.join`, today's jar** (kept as `baselines/day24/perturb/rp2350`, in place of `day22/perturb/nine` for this board): the router's open 19.0 (17 to 20) without, 17.2 (16 to 18) with; 8 better, 1 the same, 0 worse; the 72 variants 18.04 to 16.61. A gain on this board. The mainboard and cparti are owed.
- **2026-12-24, 18:35: T72, the mainboard after 1 h 40 min** (T17's three, 12 GB, heat 4, three at once; seconds of the router / marking / the collector's workers): seed 0, G1 as it is 19 706 / 7 790 / 1 470 (47 for 100 of the router's); seed 3, G1 marking from 75 % 19 619 / 79 / 1 612 (9); seed 4, the parallel collector with 8 threads
  19 729 / 0 / 502 (3). The router got equally far in each: with cores to spare the collector costs no time, only computing. T66's three take 12 GB and the parallel collector.
- **18:40: `tools/run_board.sh` with the parallel collector** (8 threads; `GC` overrides, or a collector named in PROPS), the mainboard in 12 GB (the user). pic-programmer the same session either way, the reference's.
- **2026-12-24, 19:06: T68, where the detours come from** (`runs/day24/fcu`; the pairs' stage alone, seed 0, pairs on F.Cu, the board with 0.10 mm necks). The price on the other nets' lines (`we.pairs.others`), one run each:

  | price | pairs laid | MPU_PCIE_RX | ETH_TRD3 | ETH_TRD2 | lines crossed |
  |---|---|---|---|---|---|
  | 10 (`t67`, stored) | 8 of 9 | 326 mm | 182 | 140 | 66 |
  | 3 (`others3`) | 7 | 64 | 107 | 112 | 59 |
  | 0 (`others0`) | 5 | 43 | 71 | 86 | 42 |

  The board's own routing: 64, 78, 95 mm. The price makes the detours. MPU_PCIE_RX's way round crosses 22 lines, the board's own way 17 lines, 21 times: the long way does not even save crossings. A lower price laid fewer pairs (one run each: chance is not ruled out), and 0 lost on the
  whole mainboard on 2026-12-13 (28.8 open for 18.0). So not a lower price for all, but perhaps a second laying of a pair that came out far longer than it need be.
- **19:06: T67, the mainboard whole with nine pairs on F.Cu** (`t67-09`: 0.09 mm in the neck areas, heat 4, 8 workers, 4:09): all nine laid, none with a via, skew 0; **KiCad no error, 22 open** (`mbg-s*`: 11, with six pairs partly on B.Cu); the pairs 839 mm a net together. 12 of the 22 are at J1603, 11 "walled in": ETH_TRD3 runs
  between its two rows of pads, and pads 21, 25, 41, 45, 57, 61, 63, 67 are open though nothing stands before their outer side in the drawing. Not understood yet; a small version (the pairs locked, the 29 nets of J1603) is running (`fcu/j1603`). KiCad's check was run by hand: `run_board.sh` was edited while the run was
  using it, and bash reads a script as it goes.
- **2026-12-24, 19:14: J1603's shut-in pins** (T67; `fcu/j1603`, the nine pairs locked and the 29 nets of J1603, 7:52): the same twelve open, so it is no matter of chance. No fault in the search: each shut-in pin stands beside a ground pin whose plane via is 0.05 mm (`Fanout.GAP`) from its pad on the outer side, and past it a trace of at most
  0.235 mm fits by exact geometry (0.2 needed, and the map's margins); nearly every pin that did get out has 0.245 or more. The inner side, their usual way, is taken by ETH_TRD3. With the vias 0.1 mm further out: 0.28.
- **19:14: five findings from a first run through the plugin on another board** (from the session that works on it; `runs/day24/hpbone`). **Confirmed: 44 vias of 0.45/0.25 in the session are 0.45/0.30 in KiCad**, a ring of 0.075 where 0.1 is asked. KiCad's import leaves a via's drill unset, and it then takes its net class's; a ball's via
  is the board's smallest whatever its class. `tools/import_ses.py` sets the drills from the padstack's name, so none of our checks showed it; the plugin does not. The others, not looked into: a pad 14 mm from its plane joined over 280 mm with no remark; 17 open in the notes where KiCad has 14; wide nets narrowed at small pads (T66 again); a
  ball that stays open keeps its dog-bone's via.
- **19:16: T73, the holes of the vias after the plugin's import** (the user: yes). The plugin gives every via whose drill KiCad left unset the one the session names at its place (`core.via_drills`, `plugin.set_drills`). 419 of that board's 862 were unset, all of 0.45; 44 of them came out wrong. Through the real plugin in the editor, offscreen:
  annular_width 44 to 0, 419 vias of 0.45/0.25. The other findings are T74 to T76, and T66 (a second case: EXT_F and +5V_EXT at that board's U5).
- **19:18: the same for an import by hand** (the user asked). KiCad leaves a hole unset only where it is exactly the class Default's: named 250.001 um it is kept, 249.999 breaks the least drill, 250 gives the 44 errors. The session now names it so for a default via on a net whose class has another hole (`Ses.holeKept`; no ring or drill error in KiCad). Imported by hand,
  the drill file lists 0.250 twice; the plugin sets 0.25 exactly.
- **2026-12-24, 19:22: J1603 in small, the plane vias further from their pads** (`Fanout.GAP`, `fcu/j1603/gaps.sh`, two variants each): 0.05 mm (as it is) 61 of 77 routed, 11 open at J1603; 0.10 mm 68 of 76, 3; 0.15 mm 73 of 80, 5. Every plane pad has its via or stub in all three. The pins shut in were that: past a via at 0.05 mm no trace fits. At 0.10 a via
  is also far enough from its pad for some solder mask (E5, T4).
- **2026-12-24, 19:36: T68, `we.pairs.shorten` on the mainboard's pairs** (`fcu/t68/on`, seed 0, as `t67`): 8 of 9 as without; ETH_TRD3 182 to 78 mm (the board's own way: 78), 22 lines crossed to 20. MPU_PCIE_RX 326 to 323: locked, another pair stands in the short way; by the drawing MPU_PCIE_CLK, whose bend near C13 leaves no gap beside the row of
  capacitors there. MPU_PCIE_CLK by itself does not move (59.6). ETH_TRD0 94 to 77 refused, 2 lines crossed to 10. 979 s for eleven layings of one pair each, too much: 1500 s in all where 332.
- **19:40: the whole check of T73**: the suite 522 tests, the plugin's, the twelve boards byte for byte and KiCad as recorded (no board of the bench has a default via on a net of another hole).
- **19:44: the order on chatelet** (the user: yes): one script, `rr-t43/queue.sh`: T17's three mainboards (under way), T66's three, T69's three (`rr-pours.jar`, 09f77d9: before T70, so it reads against the same baseline) and cparti; the plane vias at 0.10 mm after that if the bench is no worse. T17 on glasgow and cparti only if the last try
  gains on the mainboard.
- **19:41: the placement mode's work merged** (b07ed7e; the user).
- **19:45: b07ed7e pushed** (the user): T73 and the placement mode's work; the suite 527, all passing. From here each piece of work has a worktree of its own: `../rr-t67` (branch t67: the lanes at a ball), `../rr-gap` (t67-gap: `we.planes.viaGap`), `../rr-t68` (t68: `we.pairs.shorten`); `main` stays clean.
- **19:49: `we.planes.viaGap=MM` built** (0.05, as it was; `rr-gap`): a plane pad's via at least that far from the pad where it has a place, else nearer, so that no pad loses its via. The twelve boards at 0.1 are running (`runs/day24/gap/bench10`), then the perturbed runs.
- **19:52: T68, a long pair laid again with the pairs in its way** (`rr-t68`, `aLongPairIsLaidAgainWithThePairInItsWay`): it is first routed as if no other were laid; no shorter: left; the pairs whose copper stands there are laid again with it, else the pair by itself. Two variants a laying, not eight. The mainboard's pairs are running (`fcu/t68/two`).
- **20:02: the twelve boards with `we.planes.viaGap=0.1`, one run each** (`gap/bench10`): four byte for byte the same (km11g-big, lily58-pro, juno-chorus, pic-programmer). KiCad open: stm32h7-hdmi-sodimm 2 to 0, rp2040-devboard 7 to 6, rp2040-devboard-locked 5 to 6, rp2350-pico2-bb48 19 to 20, ulx3s 6 to 8; pico-vga 1 starved thermal to 6, ulx3s 8 to 6. No other
  error. Within one run's noise; the nine perturbed runs a board (`gap/pt`) decide, then ulx3s (against `perturb-ulx`, now in `baselines/day23/perturb`).
- **20:19: T68, the mainboard's pairs with the blocking pairs laid again too** (`fcu/t68/two`, without T67's lanes, so the first laying is not that of `on`): 8 of 9. MPU_PCIE_CLK 60 to 48 mm together with MPU_PCIE_RX, and in the second round **MPU_PCIE_RX 322 to 69** (the board's own way 64); ETH_TRD2 130 to 102, ETH_TRD3 156 to 107; 61 lines of other nets crossed
  where 72 (`on`). KiCad no error. 1258 s for some twenty layings beside other runs. ETH_TRD3 156 to 78 was refused for one line crossed more, 19 to 20. So now judged by the router's own measure, length and the full price of a line together, at least 2 mm gained; and a pair whose free way is not a tenth shorter is left alone.
  With T67's lanes as well, and a recording of where the time goes: `fcu/t68/three`.
- **20:23: `we.planes.viaGap=0.1`, nine perturbed runs a board** (`gap/pt`, open connections summed over the nine, against the stored sets, which are of 22 to 24 December): rp2040-devboard 68 to 61, stm32h7-hdmi-sodimm 3 to 0 (complete in all nine), rp2350-pico2-bb48 171 to 170, rp2040-devboard-locked 54 to 61; km11g-small, pico-vga and rp2040-minimal complete with both.
  Together 296 to 292: a draw. No violation. KiCad on the nine of pico-vga: starved thermals 3 to 8 a run, seven runs of nine; two of the pads are listed twice (U2-23, U2-28: a hole and a pad on it), so 3 places to 6. Not the vias themselves: /GPIO5 and /GPIO19 settle on a way between those pads on F.Cu, and four pads have no room for a spoke trace. ulx3s
  is running (`gap/pt-ulx`); three mainboards stand last in chatelet's queue (`runs-gap`, the patch on 09f77d9, against the same baseline).
- **20:45: `we.planes.viaGap=0.1` on ulx3s, nine perturbed runs** (`gap/pt-ulx`): open 62 to 75, better in 3, worse in 5, one run with 18. All boards together 358 to 367. So as a general distance it gains nothing on the bench; the three mainboards in the queue tell whether it does at rows of pins, and then it belongs there only.
- **20:41: T68 with T67's lanes** (`fcu/t68/three`): 8 of 9; ETH_TRD3 182 to 78 mm, ETH_TRD0 and ETH_TRD1 93 to 83, MPU_PCIE_CLK 60 to 48, but MPU_PCIE_RX still 323: laid with MPU_PCIE_CLK it gained 2 mm, that was kept, and it was not tried by itself after, which in `two` gave 69. Now a pair still long after such a laying is tried by itself too (`four`, running). 877 s for eighteen layings. By the
  recording (`rec.jfr`) half of all computing is building the map of the board, anew for every laying (`PlanarMap.build`, of which the ways out of the pads two thirds). PCIE_REFCLK stays open: it needs 0.09 mm between U1's balls (`t67-09`).
- **20:46: T77, vias kept on the board** (from the hpbone session, `runs/day24/hpbone/2-locked-vias`; `rr-t77`): a kept via counted as another piece of copper on each layer, so a pour on the front and the plane under it, joined by locked vias, were in pieces, and `planes.join` laid a trace to mend it (300 mm there). Now one piece on all layers (`Planes.count`), and
  a pad that meets such a via, itself or by kept traces, needs none of its own (`Fanout.covered`; balls too). On that board before any routing: +5V_SLOT 5 groups to 4, +5V_SYS 17 to 15, pads that want a via 516 to 502. `aKeptViaJoinsAPourToThePlaneUnderIt`; the suite passes; the twelve boards are running. Left: a small zone round one pad only (F3-1, J1-39,
  J1-40 there) is not among the net's pours at all, so those still count as cut off; `pours.join` does not change that (T35's second flaw of `Planes.count`).
- **20:50: the reviewer's R6 (`mainboard-findings-1.md`), two gaps in the pours of T69, mended** (`../rr-t69`): a narrow trace that ends in a pour round a single pad led "to no pad" and was not told (`Thin` now looks at `loosePours` too); what a cut leaves narrower than the zone's least width counted as copper (`Pours.cut` opens it by half that width; a pour of one pad now has its zone's fill settings,
  which it did not). `aNarrowWayIntoAPourOfOnePadIsTold`, `aNeckNarrowerThanTheZonesLeastWidthIsNoCopper`. chatelet's `rr-pours.jar` has both, before T69's turn. Still open of R6: a single via that carries all of a net's current is not named (T4, E2); the joins of `Router.branches` have no trial.
- **20:50: T77, the small zone too**: a pour round a single pad counts in `Planes.count`, and with a kept via in it its pad needs no other (F3-1 there: joined). J1-39 and J1-40 stay: their zones are smaller than twice the pad and the DSN reader leaves them out. Both fixes together through the bench, KiCad and the suite: `runs/day24/fixes`.
- **21:07: T77 and T69's two gaps checked** (`runs/day24/fixes`): the suite 530, the twelve boards byte for byte, KiCad as recorded.
- **21:09: T68 with a pair still long tried by itself** (`fcu/t68/four`, T67's lanes in it): 8 of 9, KiCad no error; **MPU_PCIE_RX 326 to 69 mm (the board's own 64), ETH_TRD3 182 to 78 (78), MPU_PCIE_CLK 60 to 48**; 65 lines crossed where 72. ETH_TRD2 stays at 140 (95): alone and with the three others it comes out the same. 872 s, of which the second round only repeated what
  had been refused; now a pair is left alone when nothing in its way has moved since its last try. Two whole mainboards with the board of `t67-09` started (`runs/day24/all/queue.sh`, resumable): `near`, and `far` with `we.planes.viaGap=0.1`; `t67-09` has 22 open.
- **21:39: T17, `we.lastTry` on the mainboard, seeds 0, 3, 4** (`chatelet:rr-t43/runs-lasttry`): it lays 3 of 11, 2 of 12 and 3 of 12 of what is open, in 93, 100 and 151 s of 4:17 to 4:43 h; KiCad no error, **8, 12 and 10 open** (`four-s0`, `-s3`, `-s4`: 11 each). In each run one more, /power/EN_EXT, was taken off again: it parts the pour of /power/EXT_IN (the guard at work).
  Before the last try these are T63's runs with its switches off, with T62 in them: 11, 12 and 12 open by the router, as before T62. So **T62 is not the cause of T63's loss (15, 15, 14): `ownClearance.vias` is.** The gain holds, so seeds 1 and 2, Glasgow and CPArti stand last in the queue.
- **T72 on whole mainboards:** the computing time 93 552 s with G1 as it comes (seed 0, 4:43 h), 56 440 s with marking from 75 % (seed 3, 4:24 h), 56 432 s with the parallel collector (seed 4, 4:16 h).
- **T66's three mainboards started 21:39** on chatelet, resumable.
- **22:45: T77 and T69's two gaps committed and pushed** (the user), as checked at 21:07.
- **22:46: the reviewer's R7** (`mainboard-findings-1.md`): both gaps of T69 verified as mended (f443396). Left, small, not seen on a real board: the opening by half the least width is done only where a pad was cut out, so a pour drawn with a too narrow strip stays one island. To mend before `we.pours.join` becomes a
  default; the runs in chatelet's queue do not wait for it.
- **22:48: PCIE_REFCLK does not need 0.09 mm; the entries of 15:05 on that call it the board's choice are wrong.** The board's own routing (`mainboard-routed-1.kicad_pcb`, read only) takes P and N to U1's E6 and F6 together through one lane between the balls, on F.Cu, no via: x 143.9 and 144.1, then 144.9 and 145.1; 0.1 mm wide, 0.1 between them,
  0.1 to the ball on either side (pitch 1.0, balls of 0.5): 0.5 mm, all of it, and no rule broken. The router does not find it because it keeps 0.001 mm over each clearance. So what is to be mended is the router's margin where a lane fits exactly, not the board's rule.
- **2026-12-25, 00:01: all runs stopped by hand, whole and resumable; no result yet of any.** pere, `runs/day24/all`: `near` in routing 20, `far` in routing 14. chatelet, T66: seeds 0, 3 and 4 all in routing 6. To go on: pere `nohup setsid bash runs/day24/all/queue.sh > runs/day24/all/queue.out 2>&1 < /dev/null &`;
  chatelet, in `~/git/routing/rr-t43`: `nohup setsid bash queue.sh > queue.out 2>&1 < /dev/null &`. Not started: the pairs' stage with a margin of 0 for PCIE_REFCLK; the checks of T67 and T68 with their switches off.
- **2026-12-25, 11:53: both queues started again** with the commands above, nothing changed: pere `near` and `far`, chatelet T66 seeds 0, 3 and 4, all five with `--go-on`; then chatelet's queue goes on with T69, T67 and the rest of T17.
- **12:07: T67, PCIE_REFCLK and the margin** (`runs/day25/margin`, the mainboard's pairs alone, seed 0, pairs on F.Cu, 0.10 mm necks, T67's and T68's jar without `shorten`). With `--margin 0`: **PCIE_REFCLK laid** (22.06 mm each, F.Cu, KiCad no error), 8 of 9 all the same: /mpu/ETH_TRD1 is
  left open, its two sides 0.0794 mm apart. With 0.0001 (`chatelet:rr-t43/runs-margin/m0001`): 8 of 9, PCIE_REFCLK's N reaches its ball, its P not. The cause in small: a pair is routed as one wide wire with its gap *and the margin* in it; `we.atRule` takes the margin off at the copper
  either side, not inside the pair, so a neck of 0.1 mm asks 0.501 where the balls leave 0.500. Lanes of 0.498 to 0.502 on a small board: laid from 0.501 on before; with the neck's own gap at the rule itself (`PairNets.necks`) from 0.500 on, not at 0.4995. `aNeckPassesALaneThatIsExactlyTheRule`
  (fails on the old code); the pairs' tests pass. The mainboard with that and the usual margin is running (`exact`).
- **T69, the reviewer's last gap mended** (`../rr-t69`, not committed): a pour drawn with a strip narrower than its least width, nothing cut from it, is two pieces (`aStripDrawnNarrowerThanTheZonesLeastWidthIsNoCopper`). The suite and the bench are owed.
- **T7 taken up again: the mainboard's narrowed traces marked for the user** (`runs/day25/t7`: `marked/` the board of `chatelet:rr-t43/runs-lasttry/mb-s0` with circles on User.Eco1 and User.Eco2, `narrow-places.md` the list; `narrow_check.py --json` is new). By the draft definition 32.3 mm refused and 4.1 mm
  a second way round, in 27 runs (twelve of them pin 1 of a level shifter); 412 mm ends, 53 mm in rule areas, 14 mm to small loads.
- **12:14: the neck at the rule does not lay PCIE_REFCLK** (`runs/day25/margin/exact`, the usual margin, 331 s): the same eight pairs, the same lengths as `fcu/t67`; so the cause given at 12:07 holds for a neck in a lane (the small board), not for this pair. What stays open here are its two leads, from the balls to the
  port outside: two traces of their own through one lane. Measured in small (`margin/lane/gen2.py`, two single nets of 0.1 with 0.1 clearance): with a margin of 0.001 both pass from 0.501 mm on, with 0.0001 and 0 from 0.500, none at 0.4995. A gate's capacity counts the margin between its wires (`PlanarMap.pitch`); `we.atRule`
  takes it off at the copper only: "gates of several wires at the rule", left open in T18. A lane of 1.0 mm pitch, balls of 0.5 and rules of 0.1 / 0.1 is exactly two traces, so such a fit is no rare chance. The neck's patch: `runs/day25/margin/neck-exact.patch` (on T67's and T68's), its test passes, not needed for the mainboard.
- **12:25: T18, several traces in a gate at the rule: `we.atRule.gates` built** (`../rr-t18`, off, not committed; the user: not a smaller margin, which never fits, but the rule itself, "for n traces, not just 2"). The drawing already shared a gate's room out between n traces (`Relax.marginAt`); only the counting had
  the margin between them (`Rules.gatePitch`: the capacity of a gate, the weight of a wide net, the local rules' room, the cuts). One to five traces of 0.1 / 0.1 through one lane: with it on each number passes the lane of exactly 0.2 n + 0.1 mm, none 0.5 um narrower, KiCad's distances 0.1000; off, n traces need n - 1 margins
  more. A lane 10 um wider: 0.1010 everywhere, as before. With a wider trace of more clearance in the row the same (`GatesAtRuleTest`). The mainboard's pairs with it, T67's lanes and the neck are running (`chatelet:rr-t43/runs-margin/gates`). Owed: the suite with it off and on, the bench off, the perturbed runs, the mainboard over seeds.
- **T7, the user's findings on the marked mainboard (`runs/day25/t7`), one by one.** **No. 1** (F1-2, R27-1): the narrow trace to R27 (10k, a divider to ground) "can never be an issue". "But around that area are two bigger issues, at both pads of F1. This is a high current path, and it narrows [to] hit the fuse's rather
  wide pads both in- and outgoing" (No. 4 is the other pad). Measured: F1's pads are 1.25 x 1.75 mm, the traces 0.81 mm from F1-2 to 1.5 mm before Q2 (2.6 mm) and 0.80 from F1-1 (2.8 mm), then 2.0. 0.81 is the width of R27's and R26's pads (`Router.ends`, one area), 0.80 the class's via. The tool put the branch to R27 and
  the way from F1 to Q2 in one run. With `we.ends.own` (the power nets alone, 2026-12-24) 1.26 and 1.4: better, the pad's narrow side, though the trace comes in at its 1.75 side and has the room for 2.0. That is T16 ("only if a needless narrowing shows", 2026-11-23): one shows now.
- **12:32: the mainboard's pairs with `we.atRule.gates`** (`chatelet:rr-t43/runs-margin/gates`, seed 0, with T67's lanes and the neck, 547 s): **7 of 9**, KiCad no error. PCIE_REFCLK's P gets out through the lane (22.4 mm), its N does not: "no way but across other traces" (its own pair's and PCIE_FPGA_TX's); PCIE_FPGA_TX, laid in the other
  runs, loses its N the same way. So the width no longer shuts it; which lead takes which way does. One laying is one draw (MF1): this switch is judged on perturbed runs, not on this. `far` on pere has gone on from its checkpoints (12:28).
- **T7, finding 2** (EXT_IN at C52, R24, R43: 0.5 of 2 mm, a second way round beside the pour): the user: "seems to be fine".
- **12:42: the suite with `we.atRule.gates` off and on** (chatelet, `rr-t18`, three forks): 532 tests each time, none failed, none skipped. All five mainboards have gone on from last night's checkpoints (a new one each: near 20, far 14, T66's three 6). Next: the bench with it off (`chatelet:rr-t18/bench-off`).
- **T7, finding 3** (BUS_5V at C77, (259.2, 223.0)): the user, after first reading it as C77's own branch: "Yes, that is a pretty large fault." The strip of BUS_5V on PWR gets its supply from J1's three fingers (AA2, BA2, CA2, one via each) and leaves it for F1 through one via only, C77's (0.4 mm drill), then 2.4 mm of 0.8 mm on F.Cu, then 2.0
  with three vias at each change of layer. Measured on the marked board: with the 0.8 mm piece taken out F1-1 is joined to none of the 33 pads it was; of the net's vias that touch the strip's fill it is the only one towards F1. The mark stood beside C77 and did not tell the two pieces apart (1.0 mm on B.Cu to C77, which is fine).
- **T7, finding 5** (EXT_5V at C54, (240.6, 62.0)): the narrow piece goes to C54 only (with it taken out U10-6 still reaches Q3) and is fine. The fault is beside it, how the zone is connected: "EXT_5V pour" (F.Cu, from the eFuse U10) ends at (241.4, 62.7), the 2 mm trace to Q3 has its end at (240.77, 63.23), beside the zone, and
  its round end overlaps the zone's corner by 0.22 x 0.25 mm (0.028 mm2): some 0.3 mm of copper for all the current of the external supply. KiCad says nothing (they touch), nor did `narrow_check.py` (it looks at the widths of traces). The run has `pours.join` off, so the zone was no target.
- **T7, findings 6 and 7.** 6 (+3V3 at L3-2, (212.7, 144.4)), the user: a large fault ("yes"). L3's pad is 0.8 x 2.0 mm; the trace leaves it at 0.335 mm for 1.4 mm (U1304-8's pin, 95 mm off), then 0.6 mm for 10.75 mm to one via of 0.3 mm drill at (203.94, 152.85) in the PWR plane. With that via's end cut L3-2 reaches C37, C38 and R38 only, of 255 pads:
  the whole rail passes it. C37 and C38 (22 uF, the output capacitors) hang on 0.335 mm too. 7 (+3V3 at C57, R35, the feedback): fine ("yes"). T4 moved up to right after T16 (the user).
- **T7, findings 8 to 25** (short ends at one capacitor, resistor or pin, about as wide as it): the user: "look fine".
- **T7, findings 26 and 27** (the pairs at the Ethernet jack J1601; picture `runs/day25/t7/jack.png`). The user: where ETH_TRD1 enters "it necks down for nothing, then one pair grows again, then narrow, and both follow a very convoluted path to the end. The TRD0 pair also narrows down apparently for nothing, and its path could easily be straight." Measured:
  - **TRD1** (B.Cu) is 0.1 from (54.4, 69.9) on, 5 to 6 mm before its pads, with nothing near. The log: necked "at J1601 and J1603"; that J1601's neck was not needed is a guess, no laying without it was made. P is 0.205 again for 2.2 mm because it runs up to 0.1 mm over the top edge of the rule area NECK_JACK (y 68.88), outside which the board's rule asks 0.2; N, 0.4 mm lower, stays inside and thin.
  - **TRD0** (F.Cu): the pair ends at a port at (53.0, 73.7), from there two leads at 0.1: N 6.1 mm, P 10.9 mm, below pads 12 and 11, N into 10 and P round pad 10 into 11 from behind. Between the two rows of pads there is 1.02 mm; the pair takes 0.605. That way P meets 11 first and N goes on to 10: straight, at full width, no loop (the traces
    of J1601-6 and -12 that are there now were laid after the pairs).
- **T7, a1** (+5V at J1603, (108.7, 99.4)): the user: "yes, that is a fault too". The six +5V pins 77 to 87 share one via of 0.4 mm drill at (109.22, 98.8), by copper 0.19 mm wide: the compute module's whole supply. The check had allowed it as an end inside the part's own courtyard. With this the user has been through all the marks (1 to 27) and a1.
- **13:09: the bench with `we.atRule.gates` off: the twelve boards byte for byte the reference** (`chatelet:rr-t18/bench-off`); with it on is running.
- **13:07 and 12:36: pere's two mainboards** (nine pairs on F.Cu, `runs/day24/fcu/board09`, seed 0, T67's lanes, `pairs.shorten`), gone on from last night's checkpoints: `near` 22 open in KiCad, 1835 vias; `far` (`planes.viaGap=0.1`) **13 open**, 1798 vias; no KiCad error in either, nine pairs laid in both. `fcu/t67-09`, without `pairs.shorten`, had 22. One seed each.
- **T7: `tools/narrow_check.py` rewritten to the agreed definition** (three seconds a mainboard). On `mb-s0` it finds every fault the user named (F1's two pads, BUS_5V's one via, EXT_5V's corner, L3's width and via, J1603's via, TRD0 and TRD1 at the jack) and none of the places they called fine. Results in `runs/day25/t7/check-*.txt`. The designer's own
  board (a copy) shows where the definition is stricter than their hand: supply pins of small chips fed by 0.3 mm where the pin is 0.4 and the class 0.6, and two such pins on one trace. Not eased for them (the user; `decisions.md`).
- **13:17: the bench with `we.atRule.gates` on** (`chatelet:rr-t18/bench-on`, one run each, off = the reference): routed ulx3s 489 of 499 (491 of 497), stm32h7 278 of 278 (276), rp2350-pico2-bb48 128 of 144 (125), rp2040-devboard 94 of 102 (96 of 103), km11g-small 248 of 248 (245 of 245); the other seven as before. One run is no verdict: the perturbed set decides.
- **13:30: the perturbed bench with `we.atRule.gates` on started** (`chatelet:rr-t18/perturb-gates`, 12 boards x 9, two at once). The stored baselines give today's completion on ten boards; ulx3s (483 of 491, today 491 of 497) and rp2350-pico2-bb48 (125 of 145, today 125 of 144) need their nine runs with it off as well.
- **13:41: T16 built as a pass after the routing, `we.widen` (off)** (`../rr-t16`, branch `t16`, `Widen`, `plan.Draws`, `Thin.enough`; not committed). Not a narrower rule for `Router.ends`: that narrowing is
  decided before the routing, and 220eda2 showed that leaving it out where the gaps have room breaks the drawing. So the routing keeps it, and when all copper lies each quarter of a millimetre of a wide net's narrowed trace gets the class's width,
  or what the copper, the edge and the rules there leave (steps of 0.05). Nothing moves. The result goes through `LastCheck`; a trace that breaks a rule or parts a plane goes back. Pairs left alone.
  - Tried on two finished mainboards (`bench.WidenRun`, 14 s; `runs/day25/t16`), KiCad and `narrow_check` before and after: `mb-s0` 8 open and 8, `far` 13 open and 13 (with its own rule file, `fcu/board09`), no error in any, one copper sliver fewer in each.
    **Rule 2's faults 16 to 0 and 17 to 0**; F1 has 2 mm at both pads (`f1-l3.png`, `f1-bga.png`). Left: rule 4 (4 and 2: T4), rule 5 (1 and 1, U10-6: T69), rule 6 (18 and 10: T68). (19 to 18 in rule 6 on `mb-s0`: a neighbour of the pair got wider, not the pair.)
  - The first version widened everything: 2 mm round the divider's 10 k at F1 and round small capacitors, no fault to any check, seen only in the picture. Now a branch to nothing but parts that draw little stays as it is, by reference and value
    (the DSN's `PN`: a resistor from 100 ohm, a capacitor under 4.7 uF, a test point; a value it cannot read counts as much). A ball of an area array gets the ball's width. A chip's single pin had its own width for one version: that held U10-6,
    the output of a power switch, at 0.33 mm, so it is the class's width now.
  - **A fault in two replay tools:** `WidenRun`, copied from `LastTryRun`, gave each via its drill, which the session's writer reads as "the default via": every via came out 0.45/0.25, and KiCad judged smaller vias than the board has. Mended in both.
    `LastTryRun`'s sessions of 2026-12-24 have it too (`runs/day24/lasttry`: seen in the files): their open counts stand, their "no new KiCad error" was found with vias that were too small. The router itself does not do this: the whole runs
    with the last try have their true vias, and `mb-s0` of them, looked at again today, has no error.
- **14:08: T16's checks** (`rr-t16/runs`). `we.widen` off: 536 tests, 0 failed; the twelve bench boards byte for byte the reference. On: the bench routes the same (same connections, same vias), KiCad's report line for line that of off. **The bench says little here:** eleven
  boards have no narrowed trace of a wide net, pic-programmer 1.1 mm. The suite with it on had two failures, both tests that name the exact widths of a narrowed end; those assertions now go by the switch, the clearance checks after them hold both ways.
  - The pass now comes after the spoke traces (it came before, and they did not see what it had widened). So a replay of a finished run is what the router would have written.
  - **Four more finished mainboards** (`runs/day25/t16/mbs3`, `mbs4`, `four3`, `four4`), so six in all: rule 2's faults 18, 16, 19, 12 to 0, 0, 0, 0; open in KiCad 12 to 11, 10 to 10, 11 to 11, 11 to 11; no error. The one fewer: J1603-77 (+5V), which lay just beside the
    0.19 mm trace of its net and is covered by the wider one.
  - pere: this check was started beside the placement session's bench, over the 33 GB together (31 GB really in use): its bench was stopped and run again later. The run list has to be read before the start, not in the same command.
- **14:32: T16's last suite run, with `we.widen` on and the pass at the end: 536 tests, 0 failed.** The default and the commit wait for the user.
- **14:32: T4, first trial** (`../rr-t4`, branch `t4`, on top of T16's changes; not committed, not in the router yet: `bench.WidenRun ... stitch` does it to a finished run). `plan.Stitch` gives a wide trace more vias where it changes layer and counts a plane as a layer,
  but it runs while the traces still have their narrow ends, so there is no copper for them. Asked again after `Widen`, with: main paths only (`Thin.main`, by `Draws`); all of the net's joined copper on the layer to stand in; along the trace where the other side is a plane;
  never on a pad of its own net; at least two vias where a fuse's, coil's, bead's or shunt's whole current goes into a plane, however narrow the trace (L3: trace and via both 0.6).
  - **Six finished mainboards** (`runs/day25/t4`): 25 to 32 vias more a board; rule 4's faults 4, 2, 3, 3, 3, 2 to 1, 0, 0, 0, 0, 1; no KiCad error, the same open as with T16 alone (8, 11, 10, 11, 11, 13). Left: L3 on `mbs0` (not looked into) and J1603 on `far` (pads and /mpu/LED_nPWR in the way: no room).
  - `narrow_check.py` mended twice: it stopped on a via that no trace ends at, and did not count a via in a trace's round end or beside its middle (C77 with three vias was still called a fault). T16's six boards read again with it: the same counts as before.
  - Not checked yet: what the extra vias do to the other planes (each makes a hole in GND), the solder mask between a via and a pad (0.05 mm kept, E5).
- **14:35: `we.widen` the default** (the user). The bench's reference anew for pic-programmer only: with the default turned round its session is byte for byte that of the runs with the switch on. The other eleven have nothing to widen, so theirs stand. A whole check started for this was stopped (the user: it had been made).
- **14:45: T4 in the router behind a switch, `we.planes.mainVias` (off)** (`../rr-t4`, uncommitted): `MainVias`, after `Widen`; `bench.WidenRun BOARD.dsn RUN.ses OUT.ses vias` does both to
  a finished session. Beyond the trial made earlier today: places in the middle of the traces that go on from the via are tried too (L3 of mb-s0 has its second via so: its trace bends, and the rays from the
  via missed it), 0.1 mm from the net's own pads where 0.05 (solder mask between), and an added via that breaks a rule or parts a plane is taken out (`LastCheck`).
  The six finished mainboards (`runs/day25/t4/v6`, after T16's pass): 33, 25, 31, 28, 29, 26 vias more; `narrow_check`'s rule 4 faults 17 to 1 (J1603-77 of `far`: no room); KiCad no
  error more, open 8, 11, 10, 11, 11, 13 as before. GND's fill 0.04 % smaller and one piece, PWR's pieces as many as before, on all six.
  **It acts on the mainboard only**: replayed on the twelve bench boards and on one finished session each of seven, kintex-pcie, buildbotics-controller, cm5io, cparti and glasgow
  (`runs/day25/t4/others`) it adds nothing. The six have no net class wider than its via (0.09 to 0.4 mm; the power is in pours), so nothing there asks for it: they say that it does no harm, not that it helps.
- **15:00: T4 counted too few of the vias that were there.** The suite with the switch on: 540 tests, one failed (`StitchTest`: a change of layer that had its four got three more). Mended: the vias of the net that stand
  in the same copper count, also those the pass has just added at the via next to it; and none is added with the stitching off. After it 541 tests, 0 failed with the switch on; the bench with it off byte for byte the reference on all twelve (run
  before the mend, which only touches what the switch turns on). The six mainboards anew (`runs/day25/t4/v7`; the figures above, 33 to 25 vias, are the faulty pass's): **20, 20, 26, 22, 24, 22 vias more**, rule 4's faults 17 to 1 as
  before, KiCad no error, open 8, 11, 10, 11, 11, 13, GND in one piece and PWR in as many as before.
- **15:00: T66's three mainboards (`we.ends.own`, `chatelet:rr-t43/runs-endsown`, seeds 0, 3, 4): no gain.** KiCad 13, 11, 15 open, no error; the baseline (`runs-lasttry`) 8, 12, 10, but that had the last try on and
  these had not. With the last try done to the finished sessions (`runs/day25/t66`): **11, 11, 13 against 8, 12, 10** (35 to 30 together). Main paths too narrow (`narrow_check` rule 2): 16, 18, 16 without it, 11, 11, 10 with it;
  T16's pass makes them 0, 0, 0 without it. So what T66 was for is done by T16, and it does not route better.
- **15:00: from the placement session: one end area per net at an upright fine-pitch chip makes the router crawl** (`../rubberrouter-placement/runs/place-8/devboard-slow/finding.md`): rp2040-devboard with U1 turned from -135 to
  -90 degrees and nothing else is not done with one variant in 50 s (26 s as it was). `Router.ends` measures a pad by its upright box, so the turned 0.2 mm pins are left out and the upright ones taken: 43 areas of about 1570 points each, on top of
  each other, and the time goes into cutting by them (`Locals.split`, `Locals.overlay`). With `--no-ends` 24 s. T78.
- **`we.planes.mainVias` the default** (the user). No new reference: replayed on the bench's twelve finished boards it adds nothing. Only the tests the change touches were run again.
- **15:18: `we.ends.own` taken out** (T66 closed; the user). The code is as before 71fcea6 there: 537 tests, 0 failed, six bench boards (pic-programmer, pico-vga, rp2040-minimal, lily58-pro, juno-chorus,
  km11g-small) byte for byte the reference; the other six not run.
- **15:18: T78 tried** (scratch copy, `runs/day25/t78`, `-Dwe.ends.shared=true`): a net whose end area is the same as one there already to 90 % (same width, same layers) is added to that one. rp2040-devboard with U1 upright: 43 areas to 1.
  Turned board, one variant 60 s (not done in 50 s without), eight variants 115 s, 86 of 99, KiCad 13 open; with `--no-ends` 74 s, 88 of 100, 12 open. The placed board, eight variants: 170 s, 84 of 98, 14 open (stopped after
  56 minutes without); with `--no-ends` 52 s, 88 of 101, 13 open (the placement session's run). One seed each, and the times with other runs beside them. The pair D: not laid as a pair on the placed board either way.
  KiCad's errors (courtyards, two hole clearances) are the same with and without the areas: from the placing.
- **15:20: where things stand, for going on after a restart.** Next is **T78** (the user). Its trial is `runs/day25/keep/wt-t78.patch` against d7bad57 (it has T66's removal in it, committed since); results in `runs/day25/t78`.
  - On chatelet, running by themselves: T18's perturbed set (`rr-t18/perturb-gates`, 82 of 108; the end file is `rr-t18/PERTURB-END`; then its line in the run list goes, and ulx3s and rp2350-pico2-bb48 need nine runs with it off) and the queue
    `rr-t43/queue.sh` (T69's mainboards in `runs-pours`, then cparti, then `runs-gap`); after a stop of the machine: `nohup setsid bash queue.sh > queue.out 2>&1 < /dev/null &` in `rr-t43`.
  - Not committed: T18 (`../rr-t18`), the fix of T69 (`../rr-t69`), T67 with T68 and the neck; all four as patches in `runs/day25/keep` (`wt-refclk.patch` is T67, T68, the neck and T18 together, against 793ac66).
- **16:45: T78, `we.ends.shared` built, and why the trial was slower than `--no-ends`** (worktree `../rr-t78`, branch `t78`; runs in `rr-t78/runs/t78`, the jar `rr-e.jar`).
  - **The switch** (off): in `Router.ends` an area that lies for 90 % of the larger in one made before it by this call, same width and layers, is not made; its net is added to that one, whose shape becomes the
    two together (the trial kept the first net's shape). `EndsSharedTest`. What it joins: turned rp2040-devboard 43 areas to 1, lily58-pro 2 to 1, seven 7 to 3, cparti 8 to 6, the mainboard 29 to 17 (of all its areas 43 to 31);
    the other eleven bench boards, glasgow, pocketbeagle, ulx3s, buildbotics-controller, cm5io, kintex-pcie have no end area.
  - **Where the time went** (flight recordings of one variant of the turned board, `p1`): with one shared area 3933 samples against 2110 with `--no-ends`; 956 of them in one line of `Locals.split`, the overlay of each
    trace segment with the area's whole outline (1562 points), called from `Drc.pieces`; 233 in `Router.ends`, 160 of those in `endZone`'s distance of each pin to the whole area so far, each round.
  - **Mended, for speed only**: `Locals.Area.crossings` finds the cuts among the outline's segments near the trace (an index of them, made with the area); a segment's own end on the outline and a doubled point are no cut; only a
    segment that runs along the outline still goes to the overlay. `AreaCrossingsTest`: the overlay's points exactly on 60 000 random segments and their pieces. `endZone` measures a pin against the pieces the round before
    added. The end areas of 23 boards (bench, large, wide, cparti, the turned one) are the same shapes before and after, shared and not (`ends-c-*.txt`, `ends-d-*.txt`). `split` 968 samples to 3. **The bench with the switch off:
    all twelve byte for byte the reference** (`bench-off.txt`). The suite: 544 tests, with the switch off and with it on, failed only `SwitchesTest` for the row not yet written; it passes since.
  - **The turned board, one variant** (final jar, `p4`): shared 21 s, 86 of 99, the session byte for byte that of before the speed changes; one area a net 192 s, 84 of 102 (before the mend not done in 12 minutes). What the
    43 areas still cost is the cutting of every pad by each (`Locals.parts` 41 % of the samples) and of the drawn traces: that comes with 43 areas, and is not mended.
  - **Perturbed, nine runs a set** (`perturb/`, KiCad's count by `kc.sh`, `ksum.sh`; a run's time with four at once, the unshared sets with nine at once):

    | Board | End areas | KiCad open, median (range), sum | Router's open, median | A run |
    |---|---|---|---|---|
    | turned | one a net (the default) | 13 (11 to 14), 116 | 13 | 535 to 1088 s |
    | turned | shared | 13 (11 to 13), 114 | 13 | 55 to 156 s |
    | turned | `--no-ends` | 12 (12 to 15), 117 | 12 | 40 to 71 s |
    | placed | one a net (the default) | 15 (13 to 15), 130 | 15 | 240 to 1609 s |
    | placed | shared | 15 (14 to 17), 135 | 15 | 49 to 147 s |
    | placed | `--no-ends` | 13 (12 to 13), 115 | 13 | 40 to 56 s |
    | lily58-pro | off and on | the nine sessions byte for byte the same; the plain one is the bench's reference | 2 | 34 to 59 s |

    KiCad's errors are the same in every run of a board: courtyards that overlap, and J1's own pads at its holes. No violation in any run.
  - **So:** against an area a net sharing is a draw in connections (run by run, KiCad: the turned board 3 fewer open, 3 the same, 3 more; the placed one 3 fewer, 1 the same, 5 more; 249 open against 246 over the eighteen) and
    takes the time back, seven to fifteen times. **With the switch on the bench's reference holds for all twelve.** Owed before it can be the default: seven, cparti and the mainboard with it on.
  - **What the placed board's two more than `--no-ends` are** (not the switch's: an area a net has them too): the 43 nets end at 0.185 mm in the ring (`ends`: pin 0.2, pinched by 0.001). Without the end areas U1's pads count as shut in and
    `neckShut` necks everything inside its courtyard to 0.16 mm, also under the chip between the pins and the middle pad, where the vias stand; with them no pad is shut in and no neck is made. The open ones name gaps at U1-57, the middle pad.
    **That is what measuring a turned pad by its own width (T78's second step) will bring to the bench's rp2040-devboard**, whose U1 stands at 45 degrees and is necked today: to be judged there.
  - **Found on the side: `endZone`'s "beside the pad" falls by rounding where a row's gap is the trace's width exactly** (`q.shape.distance(pad.shape) < width`; 0.2 mm pins at 0.4 mm, trace 0.2): on a test board six of eight
    pins got only their own pad's surroundings and two the whole row. The turned board's 43 all got the ring. Not mended; `EndsSharedTest` stands at 0.38 mm for it.
- **17:35: T78's second step tried and taken out: `we.ends.turned`, a turned pad measured across itself** (`MinimumDiameter` of a pad that is not round and is a hundredth or more narrower than its box). With `we.ends.shared`,
  it changes the end areas of the two rp2040-devboards only (43 nets in one area at 0.185 mm; lily58-pro, glasgow, buildbotics-controller and kintex-pcie have turned pads and no area for them). Nine perturbed runs a board
  on chatelet, two at a time in 2 GB, at the defaults and with both switches (`runs/t78/chatelet/dev-off`, `dev-turned`, fetched from `chatelet:rr-t78/perturb`; the jar `rr-f.jar`):

  | Board | Open at the defaults, median (range) | With `ends.turned` and `ends.shared` | Run by run: fewer open / same / more |
  |---|---|---|---|
  | rp2040-devboard | 7 (7 to 9) | 9 (7 to 11) | 0 / 2 / 7 |
  | rp2040-devboard-locked | 6 (5 to 7) | 8 (7 to 12) | 0 / 0 / 9 |

  No violation. **A no after eighteen runs, none better.** It is the placed board's difference again: the end areas at 0.185 mm take the place of the neck inside U1's courtyard at 0.16 mm. Taken out of the worktree (`tried.md`; the patch
  `runs/t78/keep/t78-with-turned.patch`); the worktree's `Router.class` is the one of `rr-e.jar` again, the jar all of the first step was measured with.
  **What it says beyond the switch:** at a chip whose pins are only pinched (as wide as the trace, the neighbours at the clearance exactly), the neck inside the courtyard routes more than the end areas do, upright too
  (the turned board 12 open against 13, the placed one 13 against 15, KiCad). An end area for a pad that is only pinched and stands in a part `neckShut` would neck may be the wrong one of the two. Not tried: on the
  mainboard the pinched ends were what joined 18 of 20 plane pads where 14 (2026-11-22).
- **18:00: T78, `we.ends.toNeck` (off): a part most of whose pads are only pinched is left to the neck inside its courtyard** (the user, "Yes", to trying it as a switch of its own). `Router.leftToNeck`: the pads as wide as their trace or wider that
  the copper beside them leaves less than that (`endWidth`), of the parts with a courtyard half or more of whose pads with a net are such (`NECK_SHARE`); `ends` makes no area for them, `neckShut` then finds them shut in and necks the part. After it
  `notNecked`: a pad no area of its net covers at its end's width or less gets its end area after all. The part is judged by all its pads, those of the plane nets and of the nets a stage leaves alone too: the first version went by the nets the run
  routes, and in the pairs' first stage (two nets) judged U1 by two pads of 56.
  **What it touches** (`EndsDump`, 25 boards: the bench's twelve, glasgow, the mainboard, pocketbeagle, ulx3s, the wide set's six, cparti, the turned and the placed devboard; `runs/t78/ends-g-false.txt`, `ends-h-true.txt`): the two devboards with the chip
  upright only, 43 areas to none. On the mainboard two of 29 end areas are of pads only pinched (J1603, NT1), no part reaches the half: its routing cannot change.
  Nine perturbed runs a board, four at a time (`runs/t78/perturb/turned-toneck2`, `placed-toneck2`, the jar `rr-h.jar`), KiCad's count beside the sets of 16:45:

  | Board | End areas | KiCad open, sorted | Sum | A run |
  |---|---|---|---|---|
  | turned | one a net (the default) | 11 12 12 13 13 13 14 14 14 | 116 | 535 to 1088 s |
  | turned | shared | 11 12 13 13 13 13 13 13 13 | 114 | 55 to 156 s |
  | turned | `--no-ends` | 12 12 12 12 12 13 14 15 15 | 117 | 40 to 71 s |
  | turned | `ends.toNeck` | 12 12 13 13 13 13 14 14 15 | 119 | 44 to 75 s |
  | placed | one a net (the default) | 13 13 14 15 15 15 15 15 15 | 130 | 240 to 1609 s |
  | placed | shared | 14 14 14 14 15 15 16 16 17 | 135 | 49 to 147 s |
  | placed | `--no-ends` | 12 12 13 13 13 13 13 13 13 | 115 | 40 to 56 s |
  | placed | `ends.toNeck` | 12 12 13 13 13 13 13 13 13 | 115 | 50 to 75 s (the merge's check beside it) |

  No violation; KiCad's errors the footprints' own, the same in every set. **The placed board: all nine sessions byte for byte those of `--no-ends`, two connections fewer open a run than with end areas. The turned board: a draw whichever way**
  (114 to 119 over nine); its sessions are not those of `--no-ends`, because in the pairs' first stage no neck comes (no pad shut in there) and the pair's pads get their end areas back. So what was written at 17:35, that the neck routes more on the
  upright boards "too", holds for the placed one and not for the turned one. The crawl is gone with this switch alone on these boards (no area is left), without `ends.shared`; `ends.shared` is what answers it where the pads are narrower than the trace.
  Three tests (`EndsToNeckTest`). The whole check on the final code and the suite with both switches on: see the next entry.
- **18:10: the placement mode's five commits merged into `main`** (556b8c7 to a31eafb; the user: "OK to merge after the test passes"; the merge is 8e0003d, not pushed). What touches the router's own code is 556b8c7, the reading of the
  pair names out of `SetUp` and `io.Dsn` into `io.PairNames`. `tools/check.sh` on the merged version: 541 tests, the plugin's, the bench byte for byte the reference on all twelve, KiCad's part as recorded (`runs/day25/check-merge-placement`).
- **18:30: T78, seven with `we.ends.shared`, and the whole check of the final code.** seven (7 end areas, 3 when shared), nine perturbed runs each way on chatelet, two at a time in 8 GB, `-Dwe.pairs.stop=false`
  (`runs/t78/chatelet/seven-on`, `seven-off`, the jar `rr-e.jar`), KiCad's count of every session against `baselines/wide/boards/seven.kicad_pcb`:

  | | Routed, median (range) of 138 | KiCad open: base, g1.425, g1.575, h0.95, h1.05, m0.0011, m0.0012, m8e-4, m9e-4 | Sum | A run |
  |---|---|---|---|---|
  | off | 132 (130 to 133) | 4 8 7 5 6 6 6 6 6 | 54 | 320 to 558 s |
  | on | 132 (132 to 134) | 6 6 4 6 5 6 6 4 4 | 47 | 422 to 566 s |

  Five runs fewer open, two the same, two more; no violation, no KiCad error. No loss, and not a gain that nine runs prove.
  **The final code** (both switches, the quick `split`, `endZone`; `runs/t78/check-final`, `suite-both.txt`): `tools/check.sh` with the switches off 548 tests, 0 failed, the plugin's tests, the bench's twelve boards byte for byte the
  reference, KiCad's part as recorded; the suite with `-Dwe.ends.shared=true -Dwe.ends.toNeck=true` 548 tests, 0 failed. `tools/docs-check.sh` OK.
- **18:20: the reviewer's second findings on the mainboard** (`runs/day25/findings-2/mainboard-findings-2.md`, on `runs/day25/t4/v7/mbs0`; MF9 to MF16). Read, not answered yet: MF13 (the benchmark has no "Pairs on F.Cu" rule and the
  placement of before 2026-12-24) is the user's to decide first.
- **18:31: cparti with `we.ends.shared` on and off started on chatelet**, seeds 0, 1 and 2, one run at a time in 8 GB beside the queue (`chatelet:rr-t78/cparti.sh`, `cparti/on-s*`, `off-s*`, the jar `rr-h.jar`, heat 4; checkpoints, the script
  started again goes on). It decides whether sharing costs connections on cparti (8 end areas to 6), by KiCad's count over the three seeds; six runs of about an hour.
- **18:50: MF13 decided: the benchmark mainboard stays as it is** (`decisions.md`). The reviewer is told; a board of its own it routes itself. A scratch export of the omnibone board of c5f8aad, made before the user's word was clear
  (`runs/day25/mf13`), is deleted; nothing in `boards-large/` was touched. MF9 to MF12 and MF14 to MF16 are not answered yet.
- **18:50: the second findings answered** (the user: "Do 1, then 2"), in the reviewer's file (the table and D9 to D16). From the log of the run the reviewed board comes from (`chatelet:rr-t43/runs-lasttry/mb-s0`): of the nine
  open connections six say "it has room by the count of the gaps, but its trace broke a rule there", short by 0.012 to 0.064 mm (Q-S5-7 twice, G-S6-8, DBG6: spacing 0.3385 to 0.3389 where 0.351; SB15 0.2909 where 0.316; EN_EXT 0.2374
  where 0.301 with pad U10-5, then laid by the last try and taken off for parting EXT_IN's pour); two have no room between vias at J1603. New items T80 (MF9), T81 (MF10), T82 (MF16's holes: `tools/import_ses.py` sets a hole only where
  the import left none, and KiCad now carries the marked one); MF11 is T69's "also", MF12 T68's, MF14 T79's measure, MF15 T58 and T26. No place set for the new ones.
- **18:50: T78 into `main`** (the user: "Yes", to committing it on `t78`, merging the day's `main` into it and bringing it in once the check passes; not pushed). The code is 42599bd, the merge with the placement's work 9df7676. `tools/check.sh`
  on the combined version (`runs/t78/check-merged`): 552 tests, 0 failed, the plugin's tests, the bench's twelve boards byte for byte the reference, KiCad's part as recorded. The notes written after it change no code.
- **19:05: T69's "also", MF11: `we.pours.overlap` (off), a trace that only touches a zone of its net goes on into it** (the user: "Do 1, then 2"; worktree `../rr-t69b`, branch `t69-overlap`, not committed). `PourEnds`, the last
  pass on a finished board, after `MainVias`: for every pour on a layer with traces (`pours` and `loosePours`) an estimate of its fill (the outline inside the edge clearance, less the no-fill areas, less other nets' pads, vias, fixed
  copper and traces with the larger of the zone's and the two classes' clearance, opened by the zone's least width); where the traces of its net have only pieces in common with a part of the fill that are smaller across than the trace
  is wide (the box's diagonal under the width less 0.05 mm: `narrow_check`'s rule 5), and no trace of the net overlaps that part well, a straight piece of the trace's width from the trace's line to the nearest place where that width lies
  wholly in the fill; three quarters and half the width where it has no room, nothing narrower than what is in common already; `LastCheck` as in the other passes. `bench.WidenRun BOARD.dsn RUN.ses OUT.ses vias pours` replays it.
  **The place on the mainboard:** the 2 mm trace from Q3 ends at (240.774, 63.230) and goes on at 0.5 mm to C54-1; EXT_5V's zone has its corner at (241.4, 62.7), so only the round end of the trace is in it. The router did not lay it there:
  to it U10-6 is open, and KiCad's fill makes the join.
  **The six finished mainboards** (`runs/day25/t69/NAME`, from `runs/day25/t16/NAME/was.ses`, beside `runs/day25/t4/v7/NAME`; `replay.sh`):

  | Board | The pass | Rule 5 faults | KiCad open, errors |
  |---|---|---|---|
  | `mbs0` | 0.30 mm in common; 2.55 mm of trace 2.0 mm wide added | 1 to 0 | 8 and 8, none |
  | `mbs3` | nothing to do | 0 | 11 and 11, none |
  | `mbs4` | nothing to do | 0 | 10 and 10, none |
  | `four3` | 0.17 mm; 2.63 mm at 2.0 | 1 to 0 | 11 and 11, none |
  | `four4` | nothing to do | 0 | 11 and 11, none |
  | `far` | 0.13 mm; 2.65 mm at 2.0 | 1 to 0 | 13 and 13, none |

  KiCad's report line for line that of before but for one track more where a piece was added; the other rules' faults as they were (rule 6: 18, 18, 18, 19, 19, 10; rule 4: 1 on `far`).
  **Other boards** (`runs/day25/t69/others`, `bench`): of one finished session each of buildbotics-controller, cm5io, cparti, glasgow, kintex-pcie and seven only cm5io gets a piece (GND on F.Cu, 0.07 mm in common, 0.11 mm at 0.13); of the
  bench's twelve rp2350-pico2-bb48 one (/GPIO23's zone on In1.Cu, 0.04 mm in common, 0.16 mm at 0.13), and lily58-pro a line: a GND trace 0.50 mm wide has 0.44 mm in common with its pour and is left so (first it got a piece 0.05 mm
  long at half its width, taken for a trace's width from the tracks that fill its teardrop; mended: the trace's own width, and no piece narrower than what is in common). Four tests (`PourEndsTest`).
  **The whole check** (`runs/t69/check`, `suite-on.txt`): `tools/check.sh` with the switch off 556 tests, 0 failed, the plugin's tests, the bench's twelve boards byte for byte the reference, KiCad's part as recorded; the suite with
  `-Dwe.pours.overlap=true` 556 tests, 0 failed. `tools/docs-check.sh` OK; the sketch is `docs/switches/planes/sw-pours-overlap.svg`. The reviewer has `runs/day25/t69/mbs0` to check (D11 of the second findings).
- **19:35: the reviewer verified MF11 on `runs/day25/t69/mbs0`** (R9 of the second findings): one track more and nothing else differs, the eight zones' fills the same in area and pieces; EXT_5V from U10-6 to Q3's four pins 21.2 mOhm by its
  `dcres.py` (the reference 20.8; on `v7/mbs0` no resistance, the two not joined to it); KiCad's counts type for type as before, 8 open. `four3` and `far` not measured by it. Owed still: a board laid with `we.pours.join` on, where the
  router makes the join. D9 to D16 agreed; its note on T79's measure: `via_in_pad.py` counts a via whose ring crosses the pad's outline, so a plane via 0.05 mm from its pad always counts, and with the gap at half the ring or more it would not.
- **20:40: `we.pours.overlap` committed and into `main`** (the user: "yes"), off, not pushed.

- **20:55: T69, `we.pours.join` on the mainboard, seeds 0, 3, 4** (`chatelet:rr-t43/runs-pours/mb-s*`, the jar of 09f77d9 with T69's fix, 4:17 to 4:29 h; the sessions and logs here in `runs/day25/t69/join/sN`). **A draw on the whole board, worse at the chip it was made for.**
  KiCad no error, **14, 13, 12 open**; the baseline (`runs-lasttry`) 8, 12, 10, but that had the last try on and these had not. With the last try done to the finished sessions (`join/sN/lt`, `lt.sh`, `bench.LastTryRun`): **12, 12, 8 against 8, 12, 10** (32 to 30 together).
  Both zones are kept as copper in all three ("2 kept as their nets' copper: /power/EXT_5V, /power/EXT_IN").
  **At U10** (KiCad's pieces after the last try; without: `runs/day25/t4/v7/mbsN`):

  | Seed | Without | With `pours.join` |
  |---|---|---|
  | 0 | EN_EXT 1 (U10-1) | EXT_IN 3 (four pieces: R24-1 R43-1; J3-1 U10-5; R41-1; C52-1), OVLO_EXT 2 |
  | 3 | EN_EXT 1, EXT_5V 1 (U10-6 cut off from Q3) | EXT_IN 3 (the same four pieces), EXT_PRESENT 1 (U10-3) |
  | 4 | EN_EXT 1, EXT_5V 1 (U10-6) | OVLO_EXT 1 (U10-2) |

  So it does what it was for: U10-6 is joined to EXT_5V in all three, where KiCad's fill left it cut off in two of three (and joined by a sliver in the third, MF11). But in two of three the input side falls apart: C52-1, 0.42 mm from the
  corner of EXT_IN's zone, does not reach it ("no room in 12 gaps on its way, 12 too narrow for its trace with nothing in it, the first between pad C52-2 and pad R41-2"; in the way "the plane via of C52-2"), nor R41-1. Without the switch
  the net was whole: its trace ran from C52-1 through that corner and on through the zone's area, narrowed. The last try takes OVLO_EXT off again on seeds 0 and 4: it parts the zones.
  **The nets at the chip alone** (`bench.RouteSome`, 9 nets, and the 14 with a pad within 9 mm, seeds 0 and 3; scratch): one connection open either way, EN_EXT to U10-1 without the switch (its trace 0.237 mm from pad U10-5 where
  0.301 is asked), EXT_PRESENT to U10-3 with it ("no way but across other traces"). So the corner is one connection short by itself, and the loss of EXT_IN shows only on the whole board; no cause yet.
  **The join the router lays is full width:** the last passes replayed on the three sessions without and with `we.pours.overlap` (`join/sN/before`, `after`; `join.sh`): no rule 5 fault before, and the pass adds nothing; KiCad 14, 13, 12 both ways.
- **20:57: T78, CPArti whole with `we.ends.shared`, seed 0** (`chatelet:rr-t78/cparti/on-s0`, `off-s0`, the jar `rr-h.jar`): on 439 of 513, the eight variants 553 together, KiCad 65 open, 5013 s; off 441 of 512, 543, KiCad 62 open, 3677 s. KiCad's errors
  the same but for the pairs' skew (65 and 68) and the starved thermals (26 and 19); hole_clearance 4 both ways. One seed, and the run with it on had the queue's three mainboards beside it, the other not: the times say nothing. Seeds 1 and 2 go on.
- **21:05: the reviewer's R10 on the three `we.pours.join` boards** (second findings): the join of EXT_5V verified on seeds 0, 3 and 4, 21.4 mOhm each by `dcres.py` (the reference 20.8). EXT_IN in four pieces on seeds 0 and 3 as measured here, the gaps
  2.65 to 4.16 mm: not laid, nothing lost in the drawing. What it breaks: with R41-1 off the input the chip's enable has no top and it never turns on, so the external supply is dead on those two boards; no over-voltage cut-off (R43-1),
  EXT_PRESENT stays low (R24-1), no input capacitor (C52-1). "Worse for the board than the touch was"; agreed that the switch is no default as it is. Its remark: R41, R43 and R24 are 365 kOhm divider tops carrying microamps, on one net
  with J3 and U10-5, so the board cannot give them a narrower class; the log's reason is "too narrow for its trace" at the class's 2.0 mm.
- **21:25: the reviewer's findings on today's omnibone board** (`~/rr-omnibone/day25/review/today-findings-1.md`, TF1 to TF5; routed by the reviewer itself with main 8e0003d, seed 0, 2 h 36 min; **not the benchmark, nothing of it is compared with
  the baselines**: the user, `decisions.md`). 24 open of 2346 by KiCad, no error; the log: 1218 of 1245, of the 25 open 14 "no way at all, even across other traces", 3 that lost their way in the drawing; "at J1603: 12 connections open, 11 walled in";
  eight of nine pairs, PCIE_REFCLK walled in at U1 as on the benchmark with the rule (T67); MPU_PCIE_RX 313.5 mm; "main vias: 0 vias added beside 3". Answered in its file (the table, D17 to D21), on the log and the to-do list only, no code looked
  into: TF1 accepted (T83, new: a plane via that closes a neighbour pad's way out), TF2 known (T67; the exit status 0 is `bench.DumpRoute`'s, `rr` gives 4), TF3 known and the warning accepted (T68's first step), TF4 accepted (with T81), TF5 known
  (T79, T58, T26) and two small ones to T80. The places in the order are the user's.
- **21:40: T4, the main-vias pass skipped every pad's own plane via inside a run (TF4; the reviewer's R1 pointed at its two lines).** On the reviewer's run the pass said "0 vias added beside 3 ... +3V3 0 of 1, BUS_5V 0" and left the feed on one via
  where it enters its strip on PWR, at (259.166, 223.000), with open board round it. The cause: `Stitch.stitch` takes only vias with `boneOf < 0`, right while the board is drawn (a pad's own via, the dog-bone's or the plane via the fan-out
  gave it, is left alone then), but `MainVias` calls the same code, and the way of a main path into its plane is most often exactly such a via. **T4 was judged on replays** (`bench.WidenRun` on finished sessions, the six mainboards of
  `runs/day25/t4/v7`), and a via read from a session has no such mark: there the pass saw them all. So the replays showed what the pass should do, and a run did less.
  Shown small (scratch; `bench.RouteSome` of BUS_5V and BUS_5V_F on the reviewer's board, with the plane pads' vias): in the run "0 vias added beside 2 ... BUS_5V 0"; the pass done again to that finished session adds 2 at the strip's entry and 2
  at each of two fingers. A debug jar: the via is in `Thin.main` with its 2.0 mm trace as carrying all the net's current, and never reaches the loop. **Mended** (`../rr-t69b`, not committed): with the main paths given the mark is not asked.
  The same small run then: "21 vias added beside 27 (22 of 27 as many as their width asks, the rest have no room): +1V0 0 of 1, +3V3 0, +5V 9 of 13, BUS_5V 12"; the strip's entry 4 vias within 2.5 mm where 2, each finger 3 where 1, the
  socket's +5V pins 3 where 2; the session measures clean. `MainViasTest.aPadsOwnViaCountsToo` fails without it.
- **21:50: the fix to the main-vias pass, the whole check** (`runs/t69/check-bone`): 557 tests, 0 failed, the plugin, the bench's twelve boards byte for byte the reference, KiCad's part as recorded. No bench board has a wide net's main path on a pad's own via, so
  the bench could not have shown the fault either.
- **21:56: T69, why EXT_IN falls apart with `we.pours.join`: an island's ways out are judged from its middle** (the user: "Agreed, start on those"). Not the widths: the net's end area is the same with the switch on and off (one area for R41-1, R24-1,
  R43-1, C52-1 and U10-5, 2.0 to 0.285, routed at 0.5; scratch `EndsLook`), and the trace is 0.5 mm at C52-1 and at the zone's corner both ways. The cause is `geom.Exits.exitWindows`: a pad's edge is a wall when no straight stub from the pad's
  anchor to that edge keeps clear of foreign copper, at the width the net has **at the anchor**. Right for a pad; the island's anchor is its inner point, 8 mm north of U10 and outside the end area, so the stub is 2.0 mm wide and 8 mm long, and
  every edge of the island beside U10's pins is a wall. A trace can come in only higher up; in the small run (`bench.RouteSome`, the 14 nets with a pad within 9 mm of U10) C52-1 is joined to the island by way of R43-1, R24-1, two vias and
  25 mm round the west, ending on the anchor at (243.20, 46.90); on the whole board that way is taken by others and the net stays in four pieces.
  **Tried** (`../rr-t69b`, not committed, behind the switch): a pad that is an island (`Pad.island`) has its edges judged where the trace comes in, by a stub of four half-widths at the width of that place. The same small run, seeds 0 and 3: C52-1 goes
  straight into the zone's corner, (240.25, 54.70) to (241.31, 53.45), R41-1 and R24-1 on the front without a via, **EXT_IN whole**; the session measures clean. But two connections open where one: EN_EXT to U10-1 ("narrowed after a rule was broken
  there, between pad C52-1 and pad U10-1") as without the switch, and EXT_PRESENT to U10-3 ("no way but across other traces") as with it.
  **What is left is not a fault but the switch's own cost:** with both zones hard copper, the lane west of EXT_5V's zone (0.42 mm between R43-2 and the zone's border) is shut, by which EXT_PRESENT reached U10-3 without the switch, and three traces
  (EN_EXT, OVLO_EXT, EXT_PRESENT) are left the one lane between C52-1 and R43-2, 1.3 mm wide where they need 1.4. KiCad's fill gives way to a trace through a zone's outline; the island does not. Also seen: a trace that ends on an island is still
  drawn on to its anchor through the zone, 2 mm wide beyond the end area.
- **21:58: T18, the perturbed bench with `we.atRule.gates` on, read** (`chatelet:rr-t18/perturb-gates`, 12 boards x 9, ended 16:05, 10022 s; no violation, every check ok; `tools/psum.py` against the stored baselines, open summed over the nine runs,
  the summary and six boards' runs here in `runs/day25/t18`):

  | Board | Baseline | Without | With |
  |---|---|---|---|
  | juno-chorus, km11g-big, km11g-small, pic-programmer, pico-vga, rp2040-minimal | `day22/perturb/nine`, `day23/perturb/perturb-km` | 0 | 0 |
  | lily58-pro | `day22/perturb/nine` | 18 | 18 |
  | rp2040-devboard-locked | `day23/perturb/perturb-three` | 54 | 56 |
  | rp2040-devboard | the same | 68 | 71 |
  | stm32h7-hdmi-sodimm | the same | 3 | 5 |
  | rp2350-pico2-bb48 | `day24/perturb/rp2350` | 171 | 155 |
  | ulx3s | `chatelet:rr-wide/perturb-ulx` | 62 | 97 |

  Seven boards the same, three a little worse (2, 3 and 2 over nine runs), rp2350-pico2-bb48 better by 16, ulx3s worse by 35. **The last two are no verdict:** their baselines are of older code and another count of connections (ulx3s 491 then, 497
  today), which is why their nine runs with the switch off at today's jar were owed from the start. Those eighteen runs are what T18 still needs (about an hour and a half on chatelet, two at once at 6 GB; not beside tonight's runs, which fill it).

- **21:43: CPArti with `we.pours.join`, three seeds** (chatelet's queue, `rr-t43`): KiCad 64, 66 and 65 open, no new kind of error. Without it the nearest figure is 62, one seed of another jar (`rr-t78/cparti`, the off side of `ends.shared`): no gain there, and no more can be said of it.
- **22:02: the comparison session's two commits into `main`** (the user: "Yes, merge please"): 143c5ff (lily58-pro's least via ring 0.05 mm, its bench reference anew) and 662a40a (the documentation's comparison page and its tools), a fast-forward from 908012b, not pushed. Checked first in a worktree of its own (`runs/day25/check-merge-comparison`): 556 tests, the plugin, the twelve boards byte for byte, KiCad as recorded, the docs check OK. The header of `tools/bench-reference.sha256` says "Recorded at commit 793ac66", which holds for no line as a whole; the lines themselves are right.
- **22:10: three report lines and the import tool's mark** (the user: "Agreed, start on those"; `../rr-t69b`, not committed):
  - **A pair laid a long way round** (`Cli.pairLong`, T68's first step, TF3): its line ends "WARNING, a long way round: 313.5 mm between pads 37.7 mm apart, 8.3 times" when the longer of its nets is three times the shortest tree over
    that net's pads or more, and at least 10 mm longer. Tried on finished runs by a scratch tool: the reviewer's run gives that one line (its other eight pairs 1.0 to 1.6 times); eight benchmark mainboards of `baselines/day18` none, the
    worst 1.71 (MPU_PCIE_RX); ulx3s none (USB_FTDI_D 80.7 over 42.8; /usb/FPD is 2.5 mm over 0.5, five times, kept quiet by the 10 mm); the two Pico boards 1.05 and 1.45. `PairLongTest`.
  - **Pins left with nothing joined** (`Cli.aloneNotes`, MF9's "if the report could say which open ones leave a pin with no other connection at all"): one line after the open connections. A pin counts as joined by a routed connection
    of its net, by touching a pad of its net, or by the board's kept tracks (`Context.keptGroups`); nets with a plane are left out. The small run at U10: "1 pin of an open connection has nothing joined to it (floating; look at these
    first): /power/EN_EXT: U10-1", with `we.pours.join` U10-1 and U10-3. `AloneNotesTest`.
  - **The main-vias line** says "where a main path goes into its plane or changes layer" (`Stitch`'s own line, while the board is drawn, is as it was).
  - **T82:** `tools/import_ses.py` takes the session's mark off a via's hole (a hole 1 nm over a whole micrometre gets that micrometre). `runs/day25/t69/mbs0` through `tools/kicad_check.sh` again (`../rr-t69b/runs/t82/mbs0`): the 65 holes
    of 0.250001 mm are 0.25, 1569 vias of 0.45/0.25 in one tool; KiCad's counts, the 8 open and the pairs' line as before.
  - The documentation: the pair's warning on `docs/using/pairs/`, the pins' line on `docs/using/`; `tools/docs-check.sh` OK. **The whole check, 22:27** (`../rr-t69b/runs/t69/check-rep`, with the main-vias fix and the trial for `pours.join` in it): 559 tests, 0 failed, the plugin, the bench's twelve boards byte for byte, KiCad's part as recorded (so the import tool's change moves no count there).

- **22:35: committed and in `main`** (the user: "And you can commit"): 0a80d62 (the main-vias fix, the two report lines, the wording, the import tool, the trial behind `we.pours.join`) and the notes; `main` not pushed. The reviewer has the commit.
- **22:42: T18's off side started on pere** (the user: "We still have more than an hour. What can we check here?"; `runs/day25/t18/perturb-off`, the jar of T18 copied from chatelet, `-Dwe.pairs.stop=false` as the on side, `--jobs 5 --heap 6g`,
  18 runs, about 35 minutes). **It decides** whether `we.atRule.gates` gains or loses on ulx3s and rp2350-pico2-bb48, by the connections left open summed over the nine perturbed runs, the same jar on both sides. The on side: rp2350-pico2-bb48
  155, ulx3s 97.

- **22:48: `main` pushed** (the user: "Push."): 15dcd23 to f6c2d77 on GitHub. The site is the user's to rebuild.
- **22:50: two mainboards with `we.pours.join` and the trial, checkpointed** (the user: "Can we not start the mainboard checkpointed so they can be restarted tomorrow?"; `runs/day25/isle`, `go.sh 0 3`, the jar of main 0a80d62; the switches,
  heat 4, 12 GB and the collector as `chatelet:rr-t43/runs-pours/mb-s*`). They start when T18's set ends (it holds 30 GB of pere's 33; `go.sh` waits for its pid) and stop with the machine. **To go on:** from the repository's root,
  `nohup setsid bash runs/day25/isle/go.sh 0 3 > runs/day25/isle/go.out 2>&1 < /dev/null &`. Seed 4 has no room on pere beside them; chatelet has 18 GB available tonight beside its four runs, too little for a fifth.
  **They decide** whether the trial keeps EXT_IN whole on the whole board and what it costs: KiCad's open against `runs-pours` (14, 13, 12; 12, 12, 8 with the last try), the pieces of EXT_IN, EN_EXT, OVLO_EXT and EXT_PRESENT at U10. They
  also show the main-vias fix in a run from the start (the "main vias" line, `narrow_check`'s rule 4).

- **23:10: T18's off side is in** (`runs/day25/t18/perturb-off`, 18 runs in 28 minutes, every check ok; the same jar both sides, `Perturb --compare` and `tools/psum.py`):

  | Board | Open over nine runs, off | On | On routed more / the same / fewer | Median open, off | On |
  |---|---|---|---|---|---|
  | rp2350-pico2-bb48 | 171 | 155 | 7 / 2 / 0 | 19 (17 to 20) | 17 (16 to 19) |
  | ulx3s | 71 | 97 | 1 / 2 / 6 | 8 (5 to 11) | 10 (9 to 14) |

  With the ten boards of 21:58 (seven the same, three 2, 3 and 2 worse): **`we.atRule.gates` gains on one board and loses on four**, 16 connections better and 33 worse over the twelve boards' 108 runs. ulx3s, the largest board of the
  bench, is worse in six of nine. Not a default; no mainboard is owed for it. Why ulx3s loses (more passes at exactly the rule let more through a gate, and the last ones then find none) is not looked into.
- **23:10: the two mainboards started** (`runs/day25/isle/mb-s0`, `mb-s3`) when the set ended. **Seed 3 stopped after a minute:** the omnibone session has a whole run of its own board on pere since 22:44 (12 GB, in the run list), and three would be 36 GB where 33 is allowed. Seed 0 runs; seeds 3 and 4 are to start where there is room (`go.sh 0 3` starts 3 fresh and takes 0 on from its checkpoint).

- **23:26: T18, why ulx3s loses with `we.atRule.gates`** (the user, 23:17: "we must find out why", `decisions.md`). From the eighteen runs' own files (`runs/day25/t18/perturb-off`, `perturb-gates`):
  - **Most of the loss is one place.** The two +3V3 balls U1-P9 and U1-P10, deep in the FPGA's array, have no room for a plane via and are joined to their plane by a trace to a new via ("plane pads with no place for a via",
    `plan.PlaneStubs`). Each failure is three open connections. With the switch off they stay open in 3 of the 9 runs (the margins 0.0008, 0.0009 and 0.0011; not the base, not 0.0012), with it on in 8 of 9: 9 open against 25, **16 of
    the 26**. The run says "its way has room, but the via it needs does not fit (no via may stand there)", beside the plane vias of U1-P8, U1-U8, U1-U7 and the dog-bone of U1-T5. So the place is on a knife's edge without the switch
    too, and the switch tips it.
  - **The other 10** are spread: FPDI_CEC to U1-A18 4 times to 8 ("between the way out of U1-B18 and fixed copper of FPDI_D0-"), the rest one or two a connection either way. By cause over the nine runs: no room in a gap 22 to 33, via
    does not fit 15 to 33 (16 of those the two balls), walled in 18 and 18, a broken rule 2 and 2. **Not the cause:** traces counted into a gate that then break a rule when drawn (that count does not rise).
  - **Not reproduced small:** +3V3 alone, the four supply nets, and the sixteen nets with a ball within 4.5 mm of U1-P9 (`bench.RouteSome` with the fan-out) join both balls with the switch off and on. It needs the signals' traces.
  - **The change read again:** every gate's capacity, a wide net's weight and its share are counted with the pitch less the margin, alike; a via's room (`Kernel.viaPoints`, `rooms`) still with the whole pitch, as the drawing keeps it.
    No place found where the one is loosened and the other not.
  - **Running:** ulx3s whole, the base run, with the switch on and then off and `-Dwe.planes.stubs.debug=true` (`runs/day25/t18/dbg`), for what each try of those two stubs says.

- **23:30: pere is free for use, and the memory allowed is written in the run list** (the user: "We should store info on how much mem is available for use in runs.md too, so when I tell somewhere how much can be used others will get that
  info too."; "When I say free for use I mean all memory and cpu available can be used, until a given time."). `~/RUNS.md` has a section with a row a machine and what "free for use" means. **Seed 3 started again** beside seed 0
  (`runs/day25/isle/mb-s3`, by `tools/run_board.sh` with the same arguments, since `go.sh` holds its lock for seed 0; tomorrow `go.sh 0 3` takes both on).

- **23:33: both machines are shut down at about 0:00** (the user: "I will have to shut it down around 0:00 today, both chatelet and pere. The laptop (cite) I will leave running"). Nothing of mine is stopped by hand: every run under way
  writes checkpoints. **To go on when they are back:**
  - pere, from the repository's root: `nohup setsid bash runs/day25/isle/go.sh 0 3 > runs/day25/isle/go.out 2>&1 < /dev/null &` (the two mainboards with `we.pours.join` and the trial; 24 GB, so within 33 only with nothing else of 12 GB
    beside them).
  - chatelet, in `~/git/routing/rr-t43`: `nohup setsid bash queue.sh > queue.out 2>&1 < /dev/null &` (the three mainboards with `we.planes.viaGap=0.1`, then the last try's rest).
  - chatelet, in `~/git/routing/rr-t78`: `nohup setsid bash cparti.sh > cparti.out 2>&1 < /dev/null &` (CPArti with `we.ends.shared` on and off, seeds 1 and 2).
  - Seed 4 of the `pours.join` set is not started: it goes after chatelet's queue, or on pere when it is free for use again. cite runs the comparison session's timed runs: nothing beside them.

- **23:38: the short loose traces in the comparison page's picture of rp2040-devboard** (the user: "It shows what looks like leftover traces (small ones) in several places"). They are the spoke traces (`planes.spokeTraces`, a default):
  the run says "spoke traces: 15 pads short of spokes on a layer; 9 traces laid at 9 pads, 12.1 mm", and the nine pieces of GND of 0.99 to 1.70 mm in the run's file (12.1 mm together) are at the places of the picture's stubs: three square
  pads of the pin rows, the two round test pads, four pads at the regulator and the flash. Each goes from a ground pad into the ground zone, which the picture does not draw. Not leftovers. The caption says so now (`docs/comparison/index.md`,
  not committed; `tools/docs-check.sh` OK). Better still would be a picture that draws the zone, or these traces in another shade.
- **23:40: T18, the traced run** (`runs/day25/t18/dbg/ulx3s-true.log`, the base run with the switch on, 9 minutes): the two balls are open as in the set, so the case is reproduced by one whole run. `-Dwe.planes.stubs.debug` printed nothing: these
  two are not `PlaneStubs`' (a trial, off) but the pads "with no place for a via ... joined to their plane by a trace", a connection from the ball to the plane via of U1-M6 (`Router`, "branched"). Its refusal "no via may stand there" is
  `Context`'s, where the place of the via the plan asks for is outside the map or not legal for the net. **Next:** in a whole run each way, what place that is and what stands on it: one print at that refusal, ten minutes a run.

- **23:42: T84, the zones in the pictures, begun** (the user, on drawing the fill as an option and the comparison's four pictures again: "Yes, let's do that"). `BoardPicture --zones`: a zone's outline inside the board as one path a net
  and layer, behind a mask that is black where another net's traces (their width and twice the clearance), pads and vias stand. rp2040-devboard from the bench's session: the nine spoke traces end in visible copper, the ground pads sit
  in it, every other net has its gap; 78 kB against 43. Not finished and not committed: `todo.md` T84.

- **23:46: T18, the second traced run** (`runs/day25/t18/dbg/ulx3s-false.log`, the base run with the switch off): the two balls are joined, as in the set. One whole run each way is the case to work on: with the switch on U1-P9 and U1-P10
  open, with it off joined, the same margin and the same jar.

- **From 2026-12-26 the journal goes on in `20-days-from-2026-12-26.md`.**

## 2026-12-25: lily58-pro's ring rule

- **Found by the comparison with Freerouting** (`tools/compare.sh`, on the laptop): KiCad gave its lily58-pro 149 `annular_width` errors, one a via. Every net class of the board asks for a via of
  0.4/0.3 mm, a ring of 0.05, and `min_via_annular_width` was 0.1. The designer's file (KiCad 5.1.6, `Pro/PCB/Lily58_Pro.kicad_pcb`) has no ring rule, and 149 vias, all 0.4/0.3; so the 0.1 came with
  the conversion, almost certainly KiCad 10's default (not checked in its source). No fault of a program: Freerouting takes the via the DSN names, this router reads the ring and made its vias 0.5/0.3.
  Of the bench and the wide set no other board's class via breaks its own ring rule.
- **Set to 0.05** through pcbnew on a copy: one value of the `.kicad_pro` changed, the `.kicad_pcb` byte for byte the same. Routed once (793ac66): 317 of 319 as before, vias 61 to 64, now of 0.4/0.3;
  KiCad 2 open as before, no ring error, starved thermals 2.
- **The bench's reference recorded anew** (`tools/bench.sh --record`, 793ac66): of the twelve boards only lily58-pro's session changed, and in KiCad's part only its starved thermals (1 to 2).

## 2026-12-25: compared with Freerouting

- **The page: `docs/comparison/`** (the user asked for it). Ten bench boards (not rp2040-devboard-locked, not ulx3s), one run each, by `tools/compare.sh` on a laptop (i7-10875H), one program at a time on
  cores 0-3, 8 GB of heap; `rr` at 793ac66, Freerouting 2.6.0 with the limits of the board's project (`fr`) and at its defaults (`frd`). lily58-pro with its corrected ring rule. Results and tables:
  `runs/freerouting/cite/` (`bench.json`, `ring.json`; not in git); every figure is on the page.
- **Over the ten, `rr` / `fr`:** open in KiCad 31 / 165 of 2955, on nets without a zone 30 / 109 (devboard 7 / 16, pico2 19 / 93, lily58-pro 2 / 0, stm32h7 2 / 0); time 23 / 90 minutes; errors 0 on every board /
  on four (stm32h7's custom widths 199+, pico2 27, 26 of them at the fiducials' own clearance, lily58-pro 10 at the mounting holes, pic-programmer 3 at copper text).
- **To learn from:** Freerouting completes the signals of lily58-pro and stm32h7 (there without knowing the widths) where `rr` leaves 2 each; km11g-big takes it 2 minutes and `rr` 7 (8.8 GB against 2.1);
  its traces are shorter on lily58-pro by 8 %, on pico-vga by 3 % (nets both complete, no zone).
- **Freerouting narrows whole traces** to the least width it is given: 7 to 42 % of the length on seven boards, 287 mm of juno-chorus' supply nets at 0.25 mm for 1.5.
- **Owed:** five boards more, `rr` and `fr`: ulx3s and the wide set's four (never tuned on, so the fairer half); the queue goes on on the laptop (`runs/freerouting/all.sh`).
