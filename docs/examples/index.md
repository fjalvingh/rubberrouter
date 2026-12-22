---
menu:
  title: Routed boards
  sort: 20
---
# Routed boards

What the router makes of real boards, as it leaves them: drawn from the session file it wrote, every trace and via at
its true size. The top layer is red, the bottom blue, inner layers green and yellow; pads are gold, darker where they
are on the bottom only. The pictures are vector drawings: open one to zoom in as far as you like. Each is one run with
the defaults of 2026-12-19; the caption gives its figures. The sessions were written with their curves as arcs
([`ses.arcs`](../switches/drawing/index.md#we-ses-arcs), the default since 2026-12-22, which changes nothing of the routing), so a curve is
round here at any size. Every session shown checks clean against its board's rules
by the router's own check; what KiCad finds is said where it was asked.

## Boards that route in full

![km11g-big, a dense two-layer board of the km11-2 project: 396 of 396 connections, 283 vias, 4 minutes.](km11g-big.svg)

![pico-vga, Raspberry Pi's VGA, SD card and audio board for the Pico, four layers of which the two inner are planes: 92 of 92 connections, 64 vias, 7 seconds (a run of 2026-12-22; the planes are not drawn).](pico-vga.svg)

KiCad finds nothing open of pico-vga's 229 connections, the planes' included, and no error that the unrouted board
does not have.

## Boards that do not, yet

### ulx3s

![ulx3s, a four-layer FPGA board with a 381-ball BGA at 0.8 mm pitch: 493 of 495 connections, 528 vias, 23 minutes.](ulx3s.svg)

ulx3s is an open-source ECP5 board ((c) EMARD, MIT licence) with 13 differential pairs. Eight are laid as pairs and
two are so short that they are routed as two loose nets. The other three cannot be laid as pairs: two have
no place near their balls where a pair could start, and one has an end whose two pads are 15 mm apart.

KiCad counts 3 of its 831 connections open: two at the BGA (balls A18 and B11) and one joint in the 3.3 V supply. The
run shown is the best of five seeds; the others leave 4 to 6 open. KiCad also finds 48 pads with too few spokes to
their plane. The 12 clearance errors and shorts it lists are the
board's own: in six of its footprints (RP1 to RP3, D9, D51 and D52) drawn copper lies on or against the part's own
pads.

![ulx3s's BGA (U1): the outer rings leave between the balls, the inner ones through vias to the inner layers and the back.](ulx3s-bga.svg)

### The omnibone mainboard

The board the router is being made for: four layers (two of them planes), 3400 pads and a 484-ball BGA at 1.0 mm pitch
(U1, an FPGA). The run shown routes 1231 of 1243 connections with 1891 vias. KiCad counts 11 of its 2358 connections
open and finds no error. Over five seeds KiCad counts 11 or 12 open. It took 2 h 42 min, with other runs beside it on
the same machine.

![The omnibone mainboard, with its nine differential pairs: 1231 of 1243 connections.](mainboard.svg)

The BGA close up: the balls of the outer rings leave between their neighbours; the inner ones, and the power
balls, go down through dog-bone vias (a short trace from the ball to a via beside it), the signals to leave on
the other layer, the power balls to reach their plane. Inside the part the traces are necked to the board's
escape rule.

![The mainboard's BGA (U1): ways out between the balls, and dog-bone vias.](mainboard-bga.svg)

#### The differential pairs

All nine pairs are laid as pairs, each with its two lengths equal to the micrometre. Measured on the
board in KiCad they are coupled over 93 % of their length. A pair is routed as one wide trace and then laid as its two traces at the gap
its class asks for; where the lengths differ, the shorter one gets a meander.

![Ethernet pairs from the jack J1601 (left) to the connector J1603 (right): three run side by side on the bottom layer, the fourth goes round above the picture on the top layer. At the jack each pair fans out to its two pins.](mainboard-eth.svg)

![The PCIe pairs above the BGA: two part round their two coupling capacitors and join again, with meanders that make their lengths equal.](mainboard-pcie.svg)
