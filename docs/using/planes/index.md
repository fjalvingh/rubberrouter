---
menu:
  sort: 40
---
# Planes, pours and rule areas

Copper pours are KiCad's business: the router does not draw them, KiCad fills them after the import. What the
router does is make sure every pad of a plane net can reach its plane, and keep the pours in mind while it
routes: where they are, which one wins where two overlap, and what the traces will cut out of them.

![A ground plane on an inner layer (green) after KiCad's fill. The router's vias join the plane where they stand (the small ones with no dark ring); every other net's via gets a clearance ring cut into it.](gnd-plane.png)

[TOC hierarchy]

## Plane nets get vias, not traces

A net that has a zone is not routed as traces. Instead, each of its pads that the pour does not reach on the
pad's own layer gets a **via beside it down to the plane**, or a short trace to a via of its net that stands in
the plane already.

- These vias are placed **before the routing**, while there is room for them, and the traces go round them.
  A pad that had no place then is tried again when the board is routed. With `--fanout-last` all of them wait
  until then, where the traces left room.
- A pad no via can serve on the empty board (no copper of its plane within reach, or no place beside the pad)
  is **joined to its plane by a trace**: to the nearest via or pad of its net that stands in the plane, routed
  with the signals at the width of the net's class, and narrower near the pad and the via it ends on. The result
  names the pads joined this way. `--no-branches` leaves such pads open.
- The balls of a BGA that belong to a plane get their via as a dog-bone between the balls, where it lands in the
  plane ([ball-grid arrays](../bga/index.md)).

Where zones of different nets overlap on a layer, **the one with the higher priority has the copper**, as KiCad
fills them: a plane does not count where another net's zone lies over it, and no via is put there for it. The
priorities are in the `.kicad_pcb`, not in the DSN: one more reason to keep the KiCad files beside it.

Layers that the DSN declares as power planes carry no traces at all; vias pass through them. `--route-power-layers`
routes traces on them too. **One exception:** the top or the bottom layer, when it is typed power and carries
surface-mount pads, is routed as a signal layer, since such a pad can be reached on its own layer only; the log
says so ([`we.outerPower`](../../switches/planes/index.md#we-outerpower)).

## Pours on signal layers

A zone on a layer that also carries traces is a different animal: the traces cut it. The router decides per
zone what it is:

- a zone round its own pads and nothing else is an **island** of its net, which other nets keep out of;
- a zone round other nets' pads is a **flood** that joins nothing for certain;
- a net with islands only is routed as traces, its islands counting as pads of it.

`--pours-as-planes` treats every zone as a plane that joins what it reaches.

## What the fill will leave

After the routing the router counts what is left of each plane net, **as KiCad will count it once it fills the
zones**: each zone's fill is its outline less the clearance round every trace, via and pad of another net, less
what is narrower than the zone's least width; a pad on a thermal relief is joined by the spokes that are left;
the net's pads then fall into groups, all but one of them open. The zone's clearance, least width and thermal
relief come from the `.kicad_pcb`. On four boards this count is within a few connections of KiCad's own.

A group that the traces cut off from the rest is then **routed back to it as one more connection**, a trace from
the group to the main body of the plane (`planes.join`, on).

!w A pour that the traces cut into pieces with no way left between them stays open. The report says so ("the
!w plane nets as the routing leaves them"), and the notes name it: check such a pour in KiCad after the import,
!w with the zones filled.

## Rule areas and keepouts

- A rule area that **forbids vias and allows tracks** takes no via of any kind; traces pass through it.
- A rule area that **forbids tracks and allows vias** is a keepout on the layers traces are routed on: no trace
  enters it. On a power-plane layer, where no trace is routed, it is left out. The vias the router places before
  the routing (a pad's via to its plane, a dog-bone) may stand in it, as it allows.
- A rule area that **only names a place** for custom design rules (a neck-down area, a high-voltage zone) is not
  a keepout at all: the router reads it from the board file for the rules that name it ([design
  rules](../rules/index.md)).

!i A via the routing itself puts down, to change layers, still keeps out of an area that forbids tracks: no
!i trace on that layer could reach it there anyway, but its copper may not overlap the area's edge either, which
!i is more than KiCad asks.

`--ignore-keepouts` drops the DSN's keepout areas for one run.

!w A rule area that forbids tracks over a whole layer leaves the router nothing to route on there. It then stops
!w before it starts, with an error that names the layer ("layer F.Cu has no room for a trace anywhere") and the status
!w of an input that cannot be used. Some designs carry such an area and are routed all the same; for those,
!w `--ignore-keepouts` is the way.
