---
menu:
  title: What has changed
  sort: 15
---
# What has changed

The program and the plugin of every release are on
[the releases page](https://github.com/fjalvingh/rubberrouter/releases).

!w Every release so far is **for testing and experimenting only**. Check what the router lays with KiCad's design rules
!w check before you have a board made.

[TOC hierarchy]

## 0.2.0

2026-12-31. In short: the hardest board gets much closer to complete, differential pairs are laid better, the plugin tells you
clearly what is left to do and can show it, and there is a first version of placing parts.

**The result**

- **The omnibone mainboard**, the hardest board the router is tried on (a 484-ball BGA, 2358 connections as KiCad counts
  them), ends with 2 to 4 connections open over five runs. With 0.1.0 it was about 14.
- **KiCad's rules are read more exactly**: a custom rule that keeps nets off a layer, a clearance smaller than the board's
  minimum, where a rule's area begins, and the clearance of each net's own vias.

**Differential pairs**

- A pair is narrowed only where it has to be, and gets its full width and gap back after that.
- The meanders that make its two lengths equal are low, and stand where the lengths come apart.
- A pair can leave a connector through the space between its two rows of pins.
- When a pair cannot be laid, the notes show you why, with [a picture of the place](../using/pairs/index.md): the way the
  pair would take, what is in its way, and how much room there is. Whether the routing then stops, so that you can lay
  the pair by hand, or goes on with the rest of the board is a tick box in the plugin's dialog.

**Planes and wide traces**

- A pad with too few spokes to its plane gets a short trace into the copper of the fill.
- A wide trace keeps its full width up to the pad, and gets as many vias into a plane as its width asks for.

**The KiCad plugin**

- A third button [places parts](../using/placing/index.md).
- The [notes](../using/kicad-plugin/index.md#the-notes) count only what there is to do. What is only good to know stands
  apart, and is ticked already.
- KiCad can draw its own teardrops, in place of the router's short tracks.
- The progress bar and the messages say what is really going on, also when the routing stops early.

**Placing parts** (new, a first version)

- `rr --place`, or the plugin's button, puts the parts that have no place yet on the board, close to what they connect
  to, with room left for the traces. See [placing parts](../using/placing/index.md).

**Good to know when you come from 0.1.0**

- The router now writes its notes in a file beside the session (`board.notes.json`). `--no-notes` leaves it out.
- Curves are written as true arcs.
- The same board gives another routing than with 0.1.0. Within one version the same board, settings and seed still give
  the same result.

## 0.1.0

2026-12-16. The first release: the router with its command line and window, and the KiCad plugin with its buttons for
routing and for the notes.
