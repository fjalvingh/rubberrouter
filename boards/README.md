# The bench boards

The boards the router is checked on at every change: each is routed with the old and the new program and the
two results are compared (`DEVELOPMENT.md`). Beside a board's `.dsn` lie its `.kicad_pcb` and `.kicad_pro` where
there are any; the router reads from them what a DSN leaves out.

| Board | Layers | Pins | Connections | What it is there for |
|---|---|---|---|---|
| pic-programmer | 2 | 236 | 125 | through-hole, wide traces and large vias; routes in seconds |
| pico-vga | 4 | 301 | 229 | four layers with planes inside; routes in seconds |
| rp2040-minimal | 2 | 217 | 165 | a QFN, a differential pair, pours on the routed layers (routed with `-Dwe.pairs.stop=false`) |
| lily58-pro | 2 | 495 | 438 | a keyboard: 68 keepouts, two pours |
| juno-chorus | 2 | 408 | 301 | through-hole, wide rules, large nets drawn as traces |
| km11g-small | 2 | 453 | 323 | both kinds of pad, one pour |
| rp2350-pico2-bb48 | 4 | 364 | 269 | a QFN, a USB-C connector, two pairs, three net classes (routed with `-Dwe.pairs.stop=false`) |
| rp2040-devboard | 2 | 197 | 139 | a small microcontroller board, dense for two layers, with a USB pair that is laid; does not complete |
| rp2040-devboard-locked | 2 | 197 | 139 | the same with six nets of its designer's routing locked (the USB pair, the crystal, two flash lines: 80 tracks and vias), which the router has to keep and go round |
| stm32h7-hdmi-sodimm | 6 | 789 | 567 | six layers, a card edge, and its own custom rules (`.kicad_dru`): trace widths by layer for four net classes |
| ulx3s | 4 | 1160 | 831 | an FPGA in a ball grid at 0.8 mm, 13 pairs, planes and pours, rules at 0.127 mm (one variant: `ulx3s.args`) |
| km11g-big | 2 | 529 | 399 | as km11g-small, without the pour |

## Where they come from

These files are **not** under the router's licence: each keeps the licence of the design it was taken from.

| Board | By | Source | Licence |
|---|---|---|---|
| pic-programmer | the KiCad developers | KiCad's `demos/pic_programmer`, tag 10.0.4 | CC BY-SA 4.0 (`pic-programmer.LICENSE.md`) |
| pico-vga | Raspberry Pi | the VGA, SD card and audio demo board for Pico, REV2 | Raspberry Pi's terms for its design files (`raspberrypi.LICENSE.md`) |
| rp2040-minimal | Raspberry Pi | the RP2040 minimal design example, REV2 | the same |
| lily58-pro | Naoki Katahira | github.com/kata0510/Lily58, `Pro/PCB` | MIT (`lily58-pro.LICENSE.md`) |
| juno-chorus | gligli | github.com/gligli/juno-chorus-clone | GPL version 3 (`juno-chorus.LICENSE.md`) |
| rp2350-pico2-bb48 | Olimex | github.com/OLIMEX/RP2350-PICO2-BB48 | MIT (`rp2350-pico2-bb48.LICENSE.md`) |
| rp2040-devboard, rp2040-devboard-locked | acon | github.com/acornitum/fucked-up-rp2040-devboard | MIT (`rp2040-devboard.LICENSE.md`) |
| stm32h7-hdmi-sodimm | Antmicro | github.com/antmicro/stm32h7-hdmi-board-sodimm | Apache 2.0 (`stm32h7-hdmi-sodimm.LICENSE.md`) |
| ulx3s | EMARD | the ulx3s project | its own terms (`../boards-large/ulx3s.LICENSE.md`) |
| km11g-small, km11g-big | this project's author | the km11-2 project | GPL version 3 (`../LICENSE`) |

The exact file and commit of each source, with its checksum, is in the board's licence file.

**What was changed, in every board taken from another's design:** the routed board was loaded and saved once by
KiCad 10 (which brings an older file to today's format, and for the three boards of KiCad 5 and before, pico-vga,
lily58-pro and juno-chorus, makes the `.kicad_pro` from the rules the board file held); then all tracks and
vias were removed and the DSN exported by `tools/export_dsn.py`. The rules are the designers' own: where the
source has a `.kicad_pro` it is that file, unchanged but for its name. Nothing else was changed, but that
ulx3s has the hole
clearance its designer meant, 0.2 mm (`../notes/boards.md`), that lily58-pro has a least ring of 0.05 mm at its vias, and `rp2040-devboard-locked` keeps the copper of the nets D+, D-, XIN, XOUT, QSPI_SCLK and QSPI_SD3, locked
(`tools/export_dsn.py --lock-nets`). The files were renamed to the board's name here.

**A converted board can carry rules nobody chose.** KiCad 5 and before had fewer rules, and KiCad 10 fills in its own
defaults for the rest. In lily58-pro that was a least ring of 0.1 mm, where its designer's vias, 0.4 mm with a hole of 0.3,
have 0.05: every via the board asks for broke it, and the router made them larger. It was set to 0.05 through pcbnew (2026-12-25).
Not looked at yet: whether the hole and edge clearances of pico-vga, lily58-pro and juno-chorus are such defaults too.

Thanks to their authors for publishing them.
