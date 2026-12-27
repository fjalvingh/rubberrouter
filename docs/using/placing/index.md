---
menu:
  title: Placing parts
  sort: 75
---
# Placing parts

`rr --place` takes a board on which some parts have their place and puts the others on it. You place what must be
where it is, the connectors, the mounting holes, a switch the case decides; the placing arranges the rest, drawn
together by the nets between them, with room left for the traces. From KiCad it is the plugin's second button.

!w **A first version** (new on 2026-12-24): it gives an arrangement to go on from, not a finished one. Expect to
!w move parts afterwards, and check the result with KiCad's design rules check before you route.
!w 
!w It is newer than release 0.1.0: build the program and the plugin from the source to have it.

![Before: the green board on the left has only its connectors and mounting holes in place; the other 54 parts, with an orange edge, lie beside it.](placing-before.svg)

![After: the same board a few seconds later. The 54 parts (orange edge) each have a place, clear of the others and of the board's edge. The chips lie in one direction, U1 to U12 each with a small capacitor beside the supply pin; the connectors (grey edge) stayed where they were.](placing-after.svg)

![Then routed: the same placement with its traces, red on the top and blue on the bottom; no trace may enter the dark red areas. All 396 connections, with 284 vias. The designer's own placement of this board routes completely too, with 274.](placing-routed.svg)

[TOC hierarchy]

## Which parts are placed

What has its place already is read from the board itself. For each part the first of these that holds decides:

| The part | What happens |
|---|---|
| is **locked** | it stays, always, also when you name it |
| has no pads (a logo) | it stays: nothing says where it should go |
| is **named** by `--move`, or selected in the plugin | it is placed |
| **touches the board**, be it partly over the edge | it stays (a connector may stand over the edge) |
| lies **wholly outside** the outline | it is placed |

So the usual way is the one KiCad leaves you in after the schematic is brought to the board: the parts lie in a heap
beside it. Drag the ones whose place you know onto the board, and let the rest be placed.

- **The board needs its outline**, closed, on the layer `Edge.Cuts`: the parts are placed inside it. A board without
  one is refused.
- **A part keeps the side of the board it is on.** Put a part on the back before the placing if it belongs there.
- **Every part to place needs a reference of its own**: several named `REF**` are refused.
- **Tracks are not looked at.** Place first, then route.

## From KiCad

Press **RubberRouter place parts**, choose between the parts outside the board and the ones you selected, and the
parts are moved in the editor, with one **Undo** for all of them. [The plugin's page](../kicad-plugin/index.md#placing-parts)
has the dialog and what it asks.

## From the command line

```
rr --place [--list] [--move REFS] [--only REFS] [--pair-names NAMES] [-o OUT.ses] BOARD.kicad_pcb
```

It reads the KiCad board file, not a DSN: only the board file says which parts are locked and where the outline is.
The project file (`.kicad_pro`) beside it gives the clearances. The board file is not changed: the placement is
written as a Specctra session that names the placed parts and nothing else.

| Option | What it does |
|---|---|
| `--list` | only tell which parts stay and which would be placed; nothing is written |
| `--move REFS` | place these too although they are on the board: references separated by commas, `*` for any characters (`R1,C*`). A locked part stays all the same |
| `--only REFS` | of the parts to place, only these; the others are left where they are |
| `--pair-names NAMES` | take as differential pairs nets that are a pair to KiCad by name and not to the router: whole names with `*` and `?`, separated by commas ([which nets are pairs](../pairs/index.md#which-nets-are-pairs)) |
| `-o OUT.ses` | the session to write (default: `BOARD-placed.ses` beside the board) |

Look first, then place:

```
$ rr --place --list board.kicad_pcb
board: 131.7 x 113.1 mm, 14593 mm2; 64 parts
stay, locked: 0
stay, on the board: 9 (H1 H2 H3 H4 J1 J4 J2 J3 J5)
stay, without pads: 1 (G***)
to place, outside the board: 54 (R9 Q5 U10 U6 RN1 C9 Q3 ...)
to place, named: 0
note: stay, though partly past the edge: 1 (J1)
signal nets now: 20573 mm (half the box round each net's pads, summed)

$ rr --place board.kicad_pcb
...
placed: 54 (U1 C2 U7 C9 U10 C3 U11 C4 U2 C5 U3 C6 U4 ...)
signal nets placed: 7898 mm
chips with pin 1 bottom left, seen from their side of the board: 21
small capacitors placed beside their chip: 12 (C2 C17 C3 C4 C5 C6 C7 C8 C9 C10 C11 C12)
wrote board-placed.ses
```

Then, in KiCad's PCB editor: **File → Import → Specctra Session…** with the written file. The parts move to their
places. Run the design rules check, look the arrangement over, move what you would have put elsewhere, and
[route](../index.md).

!w **KiCad's import of a session removes every track and via that is not locked**, also when the session only
!w places parts. On a board that has routing you want to keep, lock it first, or place before you route.

!i Fill the zones again (**B**) after the placing: the old fill does not know where the parts are now.

The exit status is 0 when every part found a place, 1 when a part found none (the session then places the others),
2 for a wrong command line, and 6 to 8 when there is no result, [as for the routing](../index.md#reading-the-result).

## Reading what it says

- **`stay, ...` and `to place, ...`**: every part of the board is in one of these lines, with the reason. Read them
  before you trust the rest: a part you meant to have placed that touches the outline with a corner stays, and is
  named in `note: stay, though partly past the edge`.
- **`signal nets now` and `signal nets placed`**: the measure the placing works on. For every signal net, half the
  way round the box that holds its pads; all of them summed, in mm. It says how far apart the placing left what
  belongs together, not how long the traces will be. **Shorter is not better by itself**: a board placed as short
  as could be has no room left for its traces.
- **`not placed, no room found`**: the parts for which there was no free place of their size, the large ones
  mostly. They are left where they lie. Make room (a larger outline, fewer fixed parts in the middle) or place
  them by hand.
- **`not placed, no net says where`**: parts whose nets say nothing of where they belong: no signal net, and no
  pin of their supply on the board to lie beside.
- **`chips with pin 1 top left`** (or another corner): how many chips lie in the common direction, those that stay
  counted too. `chips placed otherwise` names those the placing turned another way because their nets would have become
  much longer, or because there was no room; `chips that stay and lie otherwise` those that were there already.
- **`small capacitors placed beside their chip`**: the capacitors of 1 uF or less that lie within 5 mm of a supply pin of
  the chip they were given to. `small capacitors further from their chip, for want of room` names those that do not: look at
  them first.
- **`pairs, named`**: the pairs `--pair-names` took. And a line `N pairs of nets are differential pairs to KiCad by
  the names alone, and not placed as such`, with the names: [which of them truly are
  pairs](../pairs/index.md#which-nets-are-pairs) is yours to say, with `--pair-names`.
- **`note: the board is full`**: see [below](#a-full-board).

## How the parts are arranged

In short; [how the placing works](../../placing-explained/index.md) has the steps.

- **By their signal nets.** Parts that share nets are drawn together. Power nets do not pull: a ground joins
  everything and says nothing about where a part belongs. A power net is a ground, or a net of five pads or more
  that has a zone, a power pin or a supply's name.
- **With room for the traces.** Each part gets free room round it by the number of its signal pins. The room is
  made as large as the board allows, until parts and room together take 70 % of the free area.
- **The chips in one direction**, pin 1 of all in the same corner, seen from the side of the board they are on. Of the
  four directions the one is taken that suits the nets best. Chips that stay where they are count, so to choose the direction
  yourself, place a chip or two by hand as you want them. A chip lies otherwise only where nearly all its nets would have
  to go round it, or where it has no other room; it is named then.
- **The large parts first.** When the parts take their final places the largest chooses first, and small parts
  fill in round it.
- **A chip keeps room on all sides.** A part with thirty or more signal pins, all on its own side of the board,
  gets 3 mm free round it however full the board is, and parts with signal nets keep out from under it on the other
  side, where its traces come down by vias. Both only while the parts have another place to go.
- **A small capacitor beside each chip.** A capacitor of 1 uF or less over a supply, usually 100 nF, goes right beside
  a supply pin of a chip and moves with it. Each supply of each chip gets one first; what is left goes to the chips
  with the most supply pins. Capacitors drawn on the chip's own sheet are taken first. For this the capacitor's value has
  to be filled in, such as `100nF`, `0.1u` or `4n7`. On a full board, where a chip with its capacitors finds no room, each
  goes as near its pin as there is place.
- **A capacitor under a chip.** One on the other side of the board than its chip goes under it. It keeps its pads off
  the places where the vias of the chip's signal pins come, so under a ball-grid array it lies below the balls of
  the supply and not below the rows of signal balls.
- **Other parts on power nets last.** A larger capacitor, or another part with nothing but power pins, goes beside a
  supply pin it may belong to, when all others have their place.
- **Differential pairs.** The two equal parts on a pair (its series resistors, its coupling capacitors) are placed
  as one, side by side. The parts at the two ends of a pair are turned to face each other where they can, and
  other parts keep out of the way just before the pads the pair leaves by.
- **At the rules' distances.** Pads are kept apart, and off text on copper, by the clearance of the *Default* net
  class, but at least 0.25 mm; from the edge by the board's own rule. Both come from the project file as last saved.
- **The same every time.** The same board gives the same placement: nothing in it depends on chance or on time.

<a id="a-full-board"></a>

## A full board

The placing wants room for traces round every part. A board made as small as its parts allow has none to give, and
that is more than the placing can do well:

```
note: the board is full: with little room for their traces the parts need 139 % of the free area, and the
placing aims at 70 %. Take this placement as a start only: it may not route as well as one made by hand
```

The figure is how much of the free area the parts would take with only a little room each. Up to 70 % nothing is
said. Above it the placement is still written, and the plugin waits for you to press **Move the parts** instead of
moving them by itself.

## What to expect

Measured by placing finished boards anew (every part but the connectors, switches and mounting holes), routing the
placement, and counting what KiCad finds open, against the same board as its designer placed it:

| Board | Open, the designer's placement | Open, placed by `rr` |
|---|---|---|
| pic-programmer, pico-vga, juno-chorus, rp2040-minimal | 0 | 0 |
| km11g-small | 1 | 4 |
| ulx3s, with a ball-grid array of 381 balls | 6 | 28 (the mean of three arrangements) |
| rp2350-pico2-bb48, a full board (139 %) | 19 | 23 (the mean of five) |

The board of the pictures above, placed from its connectors alone, routed completely, as its designer's placement
does. (The table's figures are of 2026-12-25. Since then capacitors are kept off the places of a chip's vias, and the
chips are laid in one direction, each with its small capacitors beside it.)

A board of some tens of parts is placed in a few seconds, one of 700 parts takes some minutes.

!w **What it does not do.** The chips lie in one direction, but not in rows, and there are no groups to the eye: parts
!w lie where their nets pull them. Small parts, transistors among them, are turned either way. Which
!w capacitor belongs to which chip is a guess by the nets and the sheets. Net classes other than *Default* and the custom rules are not read, so a part that needs more
!w clearance than the default does not get it. Nothing is known of heat, of height or of the case.
!w 
!w Take care with a large ball-grid array. The one board tried that has one, ulx3s in the table above, routes worse
!w from this placing: 28 connections stayed open, where the designer's placement leaves 6.

- A large part for which there is no room is left where it lies and named; the other parts are placed round the
  place it does not have. Look for `not placed, no room found` before you route.
- Two equal parts of a differential pair that find no room together are both left off.
- A pair is known by its names (`_P` and `_N`, `+` and `-` at the end) or by `--pair-names`.
