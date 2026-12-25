---
menu:
  sort: 50
---
# Ball-grid arrays and trace widths

A big BGA is where a board is won or lost. Hundreds of balls on a 1 mm or 0.8 mm grid, and every one of them has
to get out: the outer rings between the balls, the inner ones through vias to the layers below. The router lays
that fan-out **before the routing starts**, the way a designer does, and then routes from the ends it made.

![A 484-ball BGA at 1 mm pitch after the routing: the outer rings leave between the balls on the top layer (red), every ball further in drops through its dog-bone via to the bottom (blue) or the inner layers.](bga-whole.svg)

[TOC hierarchy]

## Dog-bones

Each ball from the array's **third ring** inward whose net is routed, and each ball of a plane net that its
plane does not reach on the ball's own layer, gets a **dog-bone**: a via in one of the gaps between the balls
round it, joined to the ball by a short trace. The router picks the gap pointing away from the middle of the
array where it is free and legal; a plane ball's via goes only where it lands in the plane. The ball's
connections are then routed from the via, on any layer.

![A corner of the same BGA: dog-bones (a ball, a short diagonal, a via) on most balls; along the edge, the outer rings leave straight out between the balls.](bga-corner.svg)

A dog-bone of a routed net that no trace ends at is left off the board. `--dogbone-depth N` sets the ring from
which balls get one, `--no-dogbone` turns them off.

## Ways out

A ball of the **second ring** can leave only between the balls outside it, one trace to a channel. Its way out
is laid before the routing too: a short trace from the ball diagonally into a channel and straight out along it
to a pitch past the outer row, each ball with a channel of its own, turned towards where its net goes. The balls
of the **outer row** get a trace straight out to the same line. So every ball out to the dog-bone depth has
copper outside the array before the routing starts, and the dog-bones and plane vias keep clear of the channels
in use. `--no-breakout` turns it off.

With `--breakout-back` the via of a dog-bone gets a way out as well, on the far layer: between two columns of
vias and straight out past the outer row, where nothing on that side (the capacitors under the part) is in the
way. It is off by default: on the board it was measured on, the router did better finding its own way from
those vias.

## A ball left open still gets out

A ball whose connection stays open still gets **a trace out of the array**: from the ball (or its dog-bone's via)
through gaps that have room, to a via just outside the array. From there you finish the connection by hand, on
any layer, without having to thread anything between the balls yourself. Where every gap on its way out is full,
the traces in them give way if they can be put back elsewhere. The report and the notes name the balls that got
such a trace, and those that have no way out, with the reason. `--no-escape` turns it off.

## Trace widths

A trace keeps the width of its net class, with three exceptions, each where it ends on a single part or where
a rule of the board says so:

- **Inside a fine-pitch part.** Where a BGA's pads are too close for a trace of the default width to pass between
  them, but not for one the board's minimum width allows, the traces of the nets that have a pad inside its
  courtyard (the part's own, or a capacitor's under it) are **necked down** in there. A trace of another net
  keeps its width there, so no trace narrows, passes through and widens again.
- **At a small pad.** While the board is being routed, a trace is no wider than the pad it ends on while it is near it
  (a 2 mm supply trace on a 0.6 mm resistor pad), as a designer necks the last stretch down. When the board is finished
  it gets its full width back, or as much of it as there is room for; only a branch to a small part (a resistor of
  100 ohm or more, a capacitor under 4.7 uF, a test point) stays narrow ([how](../../switches/widths/index.md#wide-again-where-there-is-room-widen)). Where a pad stands at exactly its class's
  clearance from its neighbours (a fine-pitch pin), the end is a little narrower still, by the routing margin.
- **A plane pad joined by a trace** ([planes](../planes/index.md)) is no wider than that pad near it.

The board's own minimum widths still hold, by place, as its rules give them. The notes list every net drawn
narrower, with where and how narrow: check that the narrow stretch carries its current.

| Option | What it does |
|---|---|
| `--no-narrowing` | every trace at its class's width: no neck inside a BGA, no narrower end on a small pad |
| `--no-ends` | no narrower end on a small pad; the neck inside a BGA stays |
| `--narrow-nets` | a net whose width cannot reach one of its pads is routed narrower all along (down to the board's minimum). Without it, such a net keeps its width, and that pad is left open and named |

All three need the KiCad board beside the DSN.
