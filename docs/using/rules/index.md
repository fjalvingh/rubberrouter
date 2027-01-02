---
menu:
  sort: 60
---
# The design rules

A Specctra DSN carries the board's nets, pads, layers and basic rules, but much of what KiCad checks is not in
it. So the router reads the KiCad files too, when they sit **beside the DSN with the same name**
(`board.dsn`, `board.kicad_pcb`, `board.kicad_pro`, `board.kicad_dru`). The plugin does this for you; by hand,
export the DSN next to the board.

[TOC hierarchy]

## What the KiCad files add

From the `.kicad_pcb` and `.kicad_pro`:

- the **hole clearance** and the drill sizes;
- **local clearances** of pads and parts;
- **text and drawings on copper**;
- the **true shape of custom pads** (a DSN has only the hull of their outline);
- solder-mask openings that reach further round their pad than the clearance;
- the board's **minimum clearance and track width**, and the **copper-to-edge clearance** (no DSN carries it);
- **which of two overlapping zones has the copper**, the holes drawn in a zone, and each zone's clearance, least
  width and thermal relief; the pads that are **not to be joined by their zone**, which get a trace or a via;
- the net classes' **differential pair** width and gap.

A project file that holds no board settings at all (one written before the board was set up: only its libraries and
sheets) gives the rules KiCad takes for a new board: 0.5 mm from copper to the edge, 0.25 mm hole clearance, a least
track width of 0.2 mm, a least via of 0.5 mm with a 0.3 mm drill.

## Custom rules

From the `.kicad_dru` the router takes the **custom design rules**. As in KiCad, the last rule that holds counts,
and it takes the place of the net class's or the project's value, whether it asks more or less, also less than
the board's minimum clearance.

| Constraint | How it is kept |
|---|---|
| `clearance`, `track_width` | item by item and place by place |
| `edge_clearance`, `hole_clearance`, `hole_to_hole` | one value for the whole board: the most any rule may ask of a trace or via (the clearance to a via's hole and to a pad's are two values) |
| `annular_width`, `hole_size`, `via_diameter` | each net's via is made at least that large |
| `disallow track` | the nets it holds for get no trace on its layers; their vias and pads may be there |
| `physical_hole_clearance` between a via and pads ("no via in or against a surface-mount pad") | the pads it holds for keep every via that far off with its hole, a via of their own net too |
| `diff_pair_gap`, `skew` within pairs | for the [differential pairs](../pairs/index.md) |

A condition may name rule areas, courtyards, net classes, net names, layers, the kind of copper, the pads of a
part (`memberOfFootprint`, by its reference or by its library name, `Library:Foot*`) and the nets of a pair (`inDiffPair`, `isCoupledDiffPair`).

**A condition the router cannot tell** (`A.Width > 0.5mm`, `fromTo`, two properties compared) counts as one that
may hold: the clearance is kept wherever the rest of the condition allows it, where it is the larger. So the
result keeps to the rule, and may keep more room than it asks.

**To keep nets on certain layers**, forbid their tracks on the others. Differential pairs that must run over an
unbroken ground plane, on a board whose bottom layer faces a split supply plane:

```
(rule "Pairs on F.Cu"
	(layer "B.Cu")
	(condition "A.hasNetclass('DiffPair-100')")
	(constraint disallow track))
```

KiCad's check holds the board to the same rule. Fewer layers are fewer ways: a pair or a net that finds none stays
open.

!w A rule for a part of the board that asks much of the edge or the holes is kept on the whole board, which can
!w cost connections: the router warns of it ("the clearance to the board's edge is 3 mm on the whole board: the
!w router has one value for it, and custom rule 'HV' asks that much for a part of it"). `--edge-clearance MM`
!w sets the edge's by hand.

!w What the router does not keep to is named in a line starting `WARNING:`, and only KiCad's check of the
!w result tells whether the board has it:
!w 
!w - every other constraint (`disallow` of anything but tracks, `physical_clearance`, `creepage`, lengths and so on), with the rules that
!w   ask it. Constraints on the silkscreen, on texts and on where the parts stand are not named: no routing
!w   changes them;
!w - a `disallow track` that holds only in places (in a rule area, a courtyard);
!w - a rule whose condition cannot be told, with what is made of it, and one whose condition is no condition at
!w   all, which is not used (KiCad then uses none of the file's rules);
!w - a greatest via size, hole or ring that the net's via is over;
!w - a track width rule that holds for no net of the board.

The first lines of a run say what was taken:

```
rules: trace 0.3048 mm, clearance 0.2 mm, via 0.6/0.4 mm; 2 layers, 29 pads
from board.kicad_pro: edge clearance 0.001 mm
```

and on a larger board, for example: "from omnibone-mainboard.kicad_pcb/.kicad_pro: the shapes of 8 custom pads
(a DSN has only their outline's hull), local clearances on 8 pads, ..., the hole clearance, 0.2 mm, kept from
vias, 17 holes, 1 texts and drawings on copper, 6 custom rules for clearances and track widths ...".

!w A KiCad file beside the DSN that is there **and cannot be read** is named in a line starting `WARNING:`,
!w with what the board is then routed without. Such a routing is on other rules than the board's own: mend
!w the file and route again. A board or project file that cannot be read stops the command line (status
!w 6; `--dsn-alone` goes on without the board file), as does a `--kicad-pro FILE` that is not there (status 2).

## Net classes

The router keeps each net class's clearance (the larger of two where two classes meet, as KiCad checks it), and
takes each class's trace width and via. A class whose width is less than the board's minimum track width is routed
at that minimum.

!w The trace width, the via and the size of a differential pair come from the **net class**, not from the
!w sizes picked by hand in the editor. A board whose class says a via of 0.45 mm, and whose designer laid
!w nearly every via at 0.3 mm from the board's list of sizes, is routed with the 0.45 mm via: between the balls
!w of a fine array that can be the difference between a board that routes and one that does not. Check the
!w "rules:" line against what the board is meant to be made with, and set the class before the export.
!w `--via DIAMETER DRILL`, `--trace-width MM` and `--pair WIDTH GAP` override the class for one run.

## Tracks already on the board

- **Locked** tracks and vias are kept. The router routes round them, and the pads they join count as joined, so
  no connection is made between them a second time. This is how you keep what you laid by hand: a differential
  pair, a clock, an analog net.
- **Unlocked** tracks and vias are left out, and their connections routed afresh. The router says how many it
  left out ("52 existing traces and vias that are not marked fixed are discarded and routed afresh").
- A locked via whose ring is narrower than the hole clearance less the clearance (a 0.3 / 0.2 mm via under a
  hole clearance of 0.16 mm) is kept as far from other nets' tracks as the hole clearance asks, as the router's
  own vias of that size are. This needs the `.kicad_pro` beside the DSN.

- A locked **arc** is kept along its arc. KiCad's DSN has only the straight line between its ends, so this needs
  the `.kicad_pcb` beside the DSN.

## A margin on every rule

The router routes with a small extra clearance, 0.001 mm by default (`--margin MM`), so that nothing sits
exactly on a limit.

## Known limits

- Without the KiCad files beside the DSN, the router does not know the hole clearances, local clearances,
  copper text or the custom rules, and may route closer than KiCad's check allows.
- Drawings on the Margin layer are not taken as board edge: many boards draw things there that are not an edge,
  closer to their own pads than the edge clearance. Only the vias and traces that join pads to planes keep
  clear of them.
- Length and matched-length rules other than a pair's skew are not routed to; KiCad's check reports them.
- **What no rule of the board asks, the router does not know**, and KiCad's check does not report it either:
  - traces run side by side at the least clearance, also where there is room for more (crosstalk);
  - a pair or a fast net that changes layer gets no ground via beside it, and a trace may run over a gap in the
    plane beneath it. For a pair the report says where ([a split plane](../pairs/index.md#over-a-split)); for other nets nothing tells;
  - the order of the pads of a net (a terminated bus, a decoupling capacitor between its supply and the pin) is
    not kept: a net is joined the shortest way.

  Lay such nets by hand and lock them before routing: locked tracks are kept.

!w **Before you have a board made**, import the session into KiCad, refill the zones and run KiCad's design
!w rules check. The router measures its own result, but KiCad's check is the one that counts.
