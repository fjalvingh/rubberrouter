---
menu:
  sort: 10
---
# Pads and exits

[All switches](../index.md)

How the board's files are read, how large a pad is taken to be, and where a trace may leave a pad. All of these
act before routing starts, so they change every variant alike.

| Switch | Default | Status | What it does |
|---|---|---|---|
| <a id="we-severity"></a>`we.severity` | on | default | A rule the KiCad project sets to "ignore" in its rule severities is not kept, as KiCad does not check it: the hole clearance not at all, the edge clearance at 0.001 mm (copper stays on the board), the solder-mask bridge check not either. `io.Kicad`. |
| `we.padArcs` | on | default | A pad with rounded corners is as large as its copper, not as the polygon the DSN gives. See below. `io.Dsn`. |
| `we.roundPads` | on | default | A round pad's 16-sided polygon lies with a side, not a corner, towards its neighbours in a row, a column or a diagonal. See below. `board.Pad`. |
| <a id="we-arraymarks"></a>`we.arrayMarks` | on | default | A ball-grid part is taken for an array also where its footprint has pads of no net off the lattice of its balls (corner marks). Off: such a part is no array, and gets no dog-bones, no ways out and no power-ball joins (ulx3s's FPGA, 2026-12-02). `plan.Dogbone`. |
| <a id="we-oldtext"></a>`we.oldText` | off | out | Copper text boxed as before: every character as wide as one fixed figure. The default boxes a text by KiCad's stroke-font advance per character ("AC_IN" was boxed at 1.7 times its width and buried a pad). `io.Kicad`. |
| `we.tieDeclared` | on | default | Copper of a footprint that joins two pads of different nets is a net tie only where the footprint declares one (`net_tie_pad_groups`), as in KiCad; else it stays whole, copper of no net that the pads' own traces keep clear of too. See below. `io.Kicad`. |
| `we.edgeAnchor` | on | default | A pad that lies across the board's edge (an edge connector's contact) is joined in the middle of its copper on the board, not at its centre, from which every stub crosses the edge. Off: such a pad is unreachable. `geom.Exits`. |
| <a id="we-edgearcs"></a>`we.edgeArcs` | on | default | The board's edge where it is round is the circle or the arc of the board file itself. A DSN has them as straight pieces between points on the curve; where the curve bends into the board (a round cut-out, a notch) those pieces lie in the cut, and a trace at the edge clearance from them was too near the true edge by their sag (0.198 mm where 0.2 is asked at a cut-out of 3 mm radius, by the board's own check). What lies between the pieces and the true curve is taken off the board; a rounded corner, whose pieces lie inside the board, is left as it is. `io.Kicad`. |
| <a id="we-exitedge"></a>`we.exitEdge` | off | candidate | The windows of a pad's edge from which a stub may leave keep the board's edge as well. Measured beside `padArcs`: it adds nothing (2026-12-01). `geom.Exits`. |
| `we.bridge` | on | default | A pad no trace can leave is joined by a straight trace at its net's width to the nearest pad of its net, where that keeps every clearance (blinkSP1 58 of 58). `geom.Exits`. |
| `we.padArcs.sides` | on | default | With `padArcs`: only the arcs of a pad's polygon are grown; straight sides and the ovals the reader rounds itself are left as they are. [More](#we-padarcs-sides). `io.Dsn`. |
| `we.atRule.exits` | on | default | A way out of a pad at exactly the rule is one, for a trace that cannot be narrower. [More](#we-atrule-exits). `geom.Exits`. |
| <a id="we-drawnstroke"></a>`we.drawnStroke` | on | default | The copper of a drawing's line (a rectangle, polygon or line on a copper layer, a custom pad's primitive) is held whole: its straight sides exactly, its round corners and ends as a polygon drawn round the true circle. Off: as a buffer, whose corners lay inside the true arc by up to 2 % of half the line's width; a trace that rounds such a corner at its clearance was that much too near (0.0991 mm where 0.1 is asked, 28 times on one board, by the board's own check). `io.Kicad`. |
| <a id="we-slotbare"></a>`we.slotBare` | on | default | A slot with plating that is longer than its pad's copper, on a pad without a net (a switch's mounting slot drawn as a plated pad smaller than its hole), is kept clear of as a hole is, along all its length and on every layer. A pad's hole is otherwise kept clear of through its pad, by what the ring lacks of the hole clearance, which goes by the slot's smaller side: a track passed such a slot's ends at 0.05 mm where 0.2 is asked. `io.Kicad`. |
| <a id="we-tieholes"></a>`we.tieHoles` | on | default | The hole of a via keeps the board's hole clearance from the copper of a net tie, whatever the via's net, and from the part of that copper that lies inside the tie's pads. To KiCad a net tie's copper has no net: the copper of the nets it ties may touch it, and the hole of a via of those nets is held to it as any other hole is. The router cuts the pads out of a tie's copper, so where a tie reaches into a large pad of one of its nets (a sense line tied to the pad of a shunt resistor) a via of that net inside the pad stood against copper the router no longer had: on one board a ground via's hole 0.2 mm from the tie where 0.25 is asked, the only copper error KiCad found in that result. The whole of the tie's copper is now an area vias stay out of, grown so that the hole is the hole clearance off. Not where the project sets its hole clearance check to be ignored. Off: only the copper outside the pads keeps vias off. `io.Kicad`, `Board.viaOffPads`. |
| <a id="we-customheld"></a>`we.customHeld` | on | default | A custom pad whose shape in the DSN falls short of its copper takes the board file's own shape. A DSN has a custom pad as the hull of its copper with each round corner as two straight pieces, up to 8 % of the corner's radius inside the true arc (3.8 um for a drawn line of 0.1 mm); a trace that rounds the corner at its clearance was that much too near (0.1972 mm where 0.2 is asked, by the board's own check). Off: only a pad whose copper is clearly less than its hull (a bent one) takes its own shape. `io.Kicad`. |
| `we.bridge.merged` | on | default | Two pads of one net so near that the map merges their grown copper are joined by a straight trace before routing, where the trace lies within what the two pads shut off already (PCBWorld 0034). A bridge gets no teardrops. `geom.Exits`. |

## <a id="we-roundpads"></a><a id="we-padarcs"></a>A pad's shape: `padArcs` and `roundPads`

![padArcs and roundPads](sw-pads.svg)

**`padArcs`.** The DSN gives a pad with rounded corners as a polygon whose corners lie on the arcs. Its sides lie
inside the arcs, a few micrometres. Taken as the polygon, the pad is that much too small, and a trace drawn at
its clearance from the polygon is that much too near the copper. With a margin of 0.01 mm nobody noticed; at
0.001 mm KiCad's DRC found it on five PCBWorld boards. With the arcs held, the margin 0.001 passes. The tests
that compare the reader with stored results can read the pads as the plain polygons too (`Dsn.readDsn(path, layers, heldArcs, flatOnAxes)`).

**`roundPads`.** A round pad is a 16-sided polygon drawn just outside its circle (its sides touch the circle).
With a corner on each axis, two balls of a row face each other corner to corner. Each corner stands 2 % of the
radius out of the circle, so the gap between two balls is measured that much narrow on both sides: 7.7 um a
side between ulx3s's 0.4 mm balls, of 19 um to spare. Turned by half a side, a side faces the neighbour and the
gap is measured as it is.

## <a id="we-padarcs-sides"></a><a id="we-atrule-exits"></a>A part whose pitch is exactly the rule: `padArcs.sides` and `atRule.exits`

A QFN with pads 0.2 mm wide at a pitch of 0.4 mm, on a board whose rules are a 0.2 mm trace and a 0.2 mm clearance,
leaves each pad exactly one way out: a trace straight out of it, with exactly the clearance to the pad on either
side. Boards are drawn so, and the design check passes them. The router called every such pad unreachable ("sit
closer to other copper than the clearance and the narrowest trace allow") and left the part's connections open.
Three things each shut that one way out, by micrometres:

- **An oval pad was grown twice.** The DSN gives an oval as a line with a width. The reader rounds its ends with a
  polygon that lies just outside the true copper, and `padArcs` then took those ends for arcs of the file and grew
  the whole pad again, by 3 um on every side.
- **A rounded rectangle was grown on its straight sides.** `padArcs` grew the whole polygon by what its corners
  need (2 um here). The straight sides are exact in the file; only the corners can fall short.
- **The margin.** The map's copper is grown by the rule itself ([`atRule`](../map/index.md#we-atrule)), but the
  short stub that tests whether a trace can leave a pad was held to the rule and the margin (0.001 mm).

With `we.padArcs.sides` (on) a pad is grown where the file's points fall short of an arc and nowhere else: an oval,
which the reader rounds itself, is not grown, and the growth of a convex polygon is cut back to the lines of its
straight sides. A short straight side between two rounded corners is told from a piece of the arc by its two
ends: it leaves each corner along it, so it turns there half as much as the arc does between two of its own
pieces. With `we.atRule.exits` (on) the stub of a way out is held to the rule as the map is, for a trace that cannot be
narrower: one at the board's least width, or on a board whose least width is not known.

Only for such a trace, because the margin is worth keeping where it can be kept. Where the board allows a narrower
trace, a pad shut in at its own width is the sign by which the router necks the traces down inside the part, or
narrows the end a step under its pad ([widths](../widths/index.md)), and the narrower copper then keeps the rule and
the margin both. Letting every trace out at the rule took that sign away: on a board with such a QFN and a least width
under its pads' the traces left at the pads' width, lay at exactly the rule from each other, and 17 connections stayed
open for 6.

On a board with two such parts (an ESP32-S3 module's QFN-56 turned by 45 degrees and a 28-pad charger, 0.4 mm
pitch, rules 0.2 and 0.2) the router had 60 pads it could not reach and laid 123 of 186 connections; with the two
switches no pad is out of reach and 160 are laid, and the design check finds no clearance error in the result.

!i `-Dwe.padArcs.sides=false` and `-Dwe.atRule.exits=false` give the earlier reading, each by itself.

## Bridges and anchors

![bridge, bridge.merged and edgeAnchor](sw-bridge.svg)

<a id="we-bridge-merged"></a>**`bridge.merged`.** Two pads of one net 0.4 mm apart are one obstacle in the map. Their connection is then a
hop out of the merged shape and back in, a loop that the drawing cannot pull tight beside another trace. A
straight trace between them, laid before routing, takes no room the two pads do not take already. Where it would
take room it is not laid (a bridge is rigid; across room that a routed hop could bend out of, it costs more than
it gains: PCBWorld 0054).

<a id="we-bridge"></a>**`bridge`.** A pad that no trace can leave at all: its same-net neighbour is so near that the map merges them,
and the way out is shut on every other side. A straight trace to the nearest pad of its net joins it, if every
clearance holds.

<a id="we-edgeanchor"></a>**`edgeAnchor`, `exitEdge`.** A trace starts from a pad's anchor, which is its centre unless that is unusable.
A pad half off the board has its centre on or beyond the edge; its anchor is moved to the middle of its copper
on the board, as is done for a pad whose centre lies in a keepout. `exitEdge` was tried for 0086's trace drawn
over the board edge: it does not mend it.

## <a id="we-tiedeclared"></a>A solder jumper's bridge: `tieDeclared`

![A solder jumper: its bridge reaches into both pads; cut out of it, the strip inside the pads is not seen](sw-tiedeclared.svg)

A normally closed solder jumper (ulx3s's RP1 to RP3) is two pads of different nets with a strip of copper
between them, drawn in the footprint, that reaches 0.13 mm into each pad. The router took every such copper for
a net tie: it cut the pads out of it and let the two nets touch what was left. KiCad has a net tie only where
the footprint says so (`net_tie_pad_groups`). Otherwise the strip is copper of no net, measured whole, and a
trace or teardrop of either pad's net must keep the clearance from it, inside the pad as well. On every whole
ulx3s run KiCad found 11 to 20 such clearance errors at the three jumpers, and up to 3 shorts. They were
teardrops: drawn in from the side of the pad, they filled it up to the strip the router did not see.

Two changes answer it:

- **Always on:** a teardrop takes as the pad's own copper only the part of the pad that lies away from foreign
  copper by the clearance. What it would add nearer is checked like any added copper, and the teardrop is
  shortened, made narrower or left out. On a board without copper that reaches into a pad nothing changes (the
  bench: byte-identical sessions).
- **`tieDeclared`:** the copper is a net tie only in a footprint that declares one. Otherwise it stays whole,
  of no net, and the router's own check measures the traces of both nets against it, as KiCad does.

On ulx3s (2026-12-06, seed 0) the routing is the same, 494 of 494 connections and 514 vias, and KiCad's errors
of traces and teardrops at the three jumpers went from 11 clearance errors and 1 short to none. What KiCad
still finds there is the footprints' own: their pads overlap the bridge.

!v **On by default since 2026-12-06**; `-Dwe.tieDeclared=false` is the way back.

