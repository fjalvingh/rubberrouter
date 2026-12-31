---
menu:
  sort: 30
---
# Differential pairs

A differential pair is two nets that carry one signal between them: Ethernet, USB, PCIe, LVDS. Their two traces
should run side by side at a fixed gap, change layer together, and arrive with the same length. The router
recognises pairs by their names, reports on every one of them, and can lay them as pairs.

![The PCIe pairs of a four-layer board above its 484-ball BGA (the balls along the bottom), laid by the router: two pairs each part round their two coupling capacitors and join again, with meanders (the bumps on the left one) that make the two lengths of a pair equal; two more run straight down to the balls in the middle.](pcie-pairs.svg)

!i **Routing as pairs is on by default** (since 2026-12-16). `-Dwe.pairs=false` (in the plugin: **More
!i options**) routes each net of a pair like any other net, and only reports on it as a pair.

[TOC hierarchy]

## Which nets are pairs

Two nets whose names differ only in a trailing `_P`/`_N` or `+`/`-` are a pair: `ETH_TRD0_P` and `ETH_TRD0_N`,
`USB_D+` and `USB_D-`.

KiCad takes more names than that: it passes over digits and underscores at the end, and then `P` and `N` (or `+`
and `-`) are the two sides, so `USB_DP` and `USB_DN`, `SRXP00` and `SRXN00`, but also `GP0` and `GN0` of a row of
plain I/O pins, or the supplies `+15` and `-15`. The router does not route those as pairs by itself; it names them:

```
33 pairs of nets are differential pairs to KiCad by the names alone, and not routed as such: GP9 and GN9, ...
```

`--pair-names 'SRX*,CLK_P0'` takes the ones that are pairs (in the window **Settings, Rules, More differential
pairs, by name**): names with `*` and `?`, separated by commas; one that fits either net takes the two. It is the
whole name that has to fit, a sheet's path included: `*SRX*` for `/serdes/SRXP00`.

With the KiCad files beside the DSN, the pair's sizes come from the board:

- the **width and gap** from its net class (`diff_pair_width`, `diff_pair_gap` in the `.kicad_pro`);
- a **narrower gap inside a rule area** from the custom rules (`diff_pair_gap` in the `.kicad_dru`): KiCad's
  neck-down at fine pins;
- the **skew limit**, how far the two lengths may differ, from a custom rule (`skew` with `within_diff_pairs`);
  0.13 mm where the board gives none, with a warning.

`--pair WIDTH GAP` gives every pair another width and gap for one run. The line after the rules says what was
taken:

```
9 differential pairs (gap 0.203 mm, 0.1 mm in 4 rule areas; width 0.205 mm; skew limit 0.13 to 0.15 mm):
  routed as pairs; reported on after the routing
```

!w Check the pair's width and gap against what the board is meant to be made with. A net class often asks
!w more than the designer used: on one board the class said 0.2 mm traces at a 0.25 mm gap, the designer laid
!w 0.09 mm, and only the latter passes between two balls of its BGA. The router warns where pairs start among
!w the balls of an array and cannot pass between them, with the figures. Set the class before the export.

## How a pair is laid

On a board with pairs the run has **two stages**:

1. **The pairs alone.** Only the pairs are routed, on the board with every other net's pads in place. Each
   pair is routed as **one wide trace**, as wide as its two traces and the gap, and then split into its two
   traces at the pair's gap; at a change of layer the wide via becomes two vias side by side. A pair laid whole
   and clean is **kept**, locked as if you had laid it by hand.
2. **Everything else**, routed round the kept pairs.

![A pair as routed and as drawn, to scale: the grey wide trace and via are what the router routes; the red and blue traces drawn inside them are the pair, changing layer through two vias side by side.](../../routing-explained/pair-split.svg)

Laying the pairs first matters: routed among the other nets, the pairs lose (they are wide and stiff), and a
pair left open is of no use. Laid alone they all fit, and the question becomes what they cost the rest. So
stage 1 also **counts the other nets' lines across each pair**, and a pair pays for crossing the places other
nets will need. That steers the pairs round where they would block, and the log says how it went:

```
9 differential pairs routed as pairs; laid alone first (56.3 s) and kept: 9 of 9; 57 of 1220 lines of the
  other nets cross a laid pair, 22 on a layer of both their ends (priced at 10.00 pitches a line); ...
```

What the router does at the ends:

- **Pads side by side** (a connector's two pins): the pair leaves them straight out.
- **Pads not side by side** (a ground pin between them, two balls of a grid): the pair **fans in**. It meets at
  a free place near the pads, and each net reaches it by a short lead of its own, necked down where the pins
  are fine.
- **Deep inside a ball array**: the balls get dog-bones, as single balls do, and the pair starts from a port
  on a layer below the array, so it leaves through one pair of vias.
- **More than two pads a net** (a protection diode, a termination resistor): the pair starts at a **port** a
  little way in front of the part, and the pads are joined to it as ordinary traces.
- **Crowded pins**: where a pair does not fit at its full width, it is laid again **necked down** inside that
  part's pin field, as the custom rules allow; where P and N would cross at an end, one lead is **turned**
  round the other's pad.

![The Ethernet pairs at a 0.4 mm-pitch board-to-board connector: three arrive on the bottom layer (blue) from the left and come up through a via for each of their two traces, one arrives on the top layer (red) from above. A pair stays together up to the connector and parts only there, each trace to its own pin; the thin stretches are traces necked down among the pins.](eth-pairs.svg)

## Equal lengths: the meanders

Where the two traces of a pair differ in length by more than the skew limit (a fan-in at one end, a bend),
the shorter one gets a **meander**: round bumps outward, away from its partner, on a straight stretch, as
many and as high as make the two lengths equal. The bumps are kept low, about twice the pair's gap where there is room for it,
and the meander stands as near as it can to where the two lengths come apart. The lengths are measured as KiCad measures them, and a meander goes only
where it keeps its clearance from everything else. A pair laid as a pair gets no teardrops (KiCad would count
their tracks in the length).

![A meander on the mainboard's PCIe clock pair, drawn large: round bumps on the shorter side make up the length the other side has.](../../switches/routing/sw-meander-round.svg)

## Reading the pair's report

After the routing each pair has a line:

```
/mpu/MPU_PCIE_RX: routed as a pair, 2 via pairs, laid alone first and kept; P 44.315 mm on F.Cu and B.Cu,
  2 vias; N 44.398 mm on F.Cu and B.Cu, 2 vias; lengths differ by 0.084 mm (limit 0.13); coupled 96 %,
  together 99 %
```

- **how it was laid**: as a pair, with how many via pairs, from a port, tuned (it got a meander);
- **each net's length**, layers and vias;
- **the skew**, against its limit;
- **coupled**: the share of its length at exactly its gap; **together**: within five gaps. A pair coupled less
  than about 80 % runs apart somewhere: worth a look.
- **`WARNING, a long way round`**, when the pair is three times as long as the shortest way between its pads,
  or more, and at least 10 mm longer: `313.5 mm between pads 37.7 mm apart, 8.3 times`. Such a pair is whole,
  coupled and within its skew, so nothing else in its line shows that it has several times the loss and the
  delay it need have. Look at where it runs; most often something stands in its straight way.

<a id="over-a-split"></a>

### A pair over a split plane

The return current of a pair runs in the plane beside its layer. Where that plane ends, or goes over from one
net's copper to another's, the return current has no straight way: the pair radiates there and its impedance
jumps. The router does not keep pairs from such places, but it says where they are:

```
1 pair runs over the edge of the plane beside its layer, where the return current has no straight way:
  PCIE_MPU_TX: over the edge of a plane at 1 place: from +5V to +3V3 on PWR, on B.Cu at (149.78, -118.03)
```

`(P only)` or `(N only)` after a place: only that one of the two runs over it there. To keep the pairs off the
layer, give the board a custom rule with [`disallow track`](../rules/index.md), or move the split.

!i A plane is a power layer, or a layer that pours cover for more than half. The pours are taken as the board
!i draws their outlines: the holes round vias, and a pour cut in two by traces, are not looked at.

## When a pair cannot be laid

Sometimes a pair finds no way as a pair: its ends too close together, P and N that would cross, no room at
its width. The run then **stops after stage 1**, with exit status 4. The session holds the pairs that were
laid and nothing else, and the lines under `STOPPED` say for each pair that was not which it is, its pads, why,
and where its routing stayed open:

```
STOPPED. Routing stopped after the differential pairs, because 1 of the 9 could not be laid. The rest of the
  board was not tried: all its connections are still open. Lay this pair by hand (or change the
  placement), lock it, and route again; or route the whole board all the same, with a pair that cannot be
  laid as two loose traces: -Dwe.pairs.stop=false
  PCIE_REFCLK (P C13-2, U1-F6; N C14-2, U1-E6): not laid as a pair: routed as a pair, open; open where: no
    room in 1 gap on its way (1 narrowed after a rule was broken there, the first on B.Cu between pad
    C1556-1 and pad C1555-1)
```

The router also draws where the trouble is. For each pair not laid there is a picture: on the left the whole way it
wanted, with what went wrong in words under it, on the right the place where it went wrong, drawn large. From the command line they are on one page
beside the session, `board.pairs.html` for `board.ses`, which the log names; in KiCad the plugin's
[window of notes](../kicad-plugin/index.md#the-notes) shows them, and takes you to the place on the board.

![A pair that could not start at a ball grid: its two balls (green P, blue N) stand diagonally, with a ball of another net in their way out and no place near them for the two traces to meet.](pair-trouble.svg)

How to read it:

- **Green and blue** are the pair's own pads, P and N, and what there is of its traces. The pair itself is mostly not
  in the picture: it was not laid.
- **The white line** is the way the router looked for, not a trace: it goes through the middle of each gap it had to
  pass. The band round it is as wide as the pair is. Dashed, it runs on another layer; a white ring is where it changes.
- **The pink line** is the gap where it went wrong, drawn from the copper at its one end to that at its other, with
  the room that is free in it and the room the pair needs, its clearance included. "But counted full"
  says that the gap is wide enough as drawn, but the router counted with more room for what is in it: look there
  whether it can be laid by hand.
- **The other bright colours** are the traces in the way, each pair or net with its name in its own colour; faint where
  they run on another layer. All that is grey does not matter here.
- **A dashed pink line** joins two pads that the pair cannot reach side by side.

If the pink line has other pairs across it, those took the room: lay this pair before them. If it has nothing
across it, the gap itself is too narrow for the pair, and only a change of the placement or of the pair's width helps.

That is your cue: **lay that pair by hand** (or move a part), lock it together with the pairs the router laid,
and route again. Locked pairs are kept as they are, and the router routes the rest round them. With
`-Dwe.pairs.stop=false` (in the KiCad plugin: **Stop when a differential pair cannot be laid** unticked) it carries on instead, the pair routed as two loose nets, and the run counts as failed
(status 4 all the same).

Pairs the router does not try to lay as one do not stop the run; their nets are routed as two loose nets, and
the lines under `FAILED` name them:

- a pair with more than two ends;
- a pair whose P and N pads at an end are more than 8 mm apart.

A pair whose pads all lie within 5 mm of each other is routed as two loose nets too, but only with a
**warning** (the lines under `WARNING`): coupling does not matter over so short a way, and it does not fail
the run.

```
WARNING: 2 pairs are too short to need coupling, routed as two loose nets:
  /usb/FTD (P US1-3, R50-2; N US1-2, R49-2): routed as two loose nets: a pair this short (its pads within
    5.0 mm) is not coupled; it cannot be laid as a pair: too short to be laid as a pair: ...
```

!i **You can always lay pairs yourself.** Lock them, and the router treats them as fixed copper: their pads
!i count as joined, nothing is routed between them a second time, and the other nets go round them. On the
!i board below this was the measure the router's own pairs were judged against.

## What it does on real boards

- **The omnibone mainboard** (four layers, nine pairs: Ethernet and PCIe; 1243 connections): all nine pairs
  laid on every seed, coupled 93 % of their length. With the rest routed round them KiCad
  finds 12.2 connections open on average over five seeds. (When the router's pairs were compared with the
  designer's own, locked in their place, an earlier version had 18.0 open and the designer's pairs 19.0.)
- **An FPGA board with 29 pairs**, 16 of them at the FPGA's fine-pitch balls: 23 of the 29 laid as pairs, all
  16 of the FPGA's among them, on each of three seeds; the other six have ends too far apart, or more than two, and
  are routed as loose nets. The rest of the board pays for them: KiCad finds 12 to 19 connections open, against 3
  and 4 with each net by itself.
- **ulx3s** (13 pairs, a BGA at 0.8 mm): 8 laid as pairs, 5 routed as loose nets (two short USB pairs, two at
  the FPGA's balls, one with three ends); KiCad finds 4, 3 and 8 open on three
  seeds, against 2 with each net by itself.
- **A small USB board**: the one pair 97 % at its gap, its lengths 0.001 mm apart; without pairs, 7 % and
  2.48 mm.

The switches behind all this, each with what it answers and what it did on the boards, are in [the routing
switches](../../switches/routing/index.md#we-pairs).
