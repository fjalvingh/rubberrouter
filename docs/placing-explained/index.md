---
menu:
  title: How it places
  sort: 35
---
# How the placing works, step by step

This explains what `rr --place` does to a board, in the order it does it. [Placing parts](../using/placing/index.md)
says how it is used and what to expect of it; this page is for understanding why a part ends up where it does.

The placing is a program of its own beside the router, in the package `place`. It shares the reading of KiCad's
files and the names of differential pairs with the router, and nothing of the routing: no map, no search. The names
in `code type` below are the constants and methods of `place.Placer`, so that what is said here can be found there.

[TOC hierarchy]

## 1. The idea in one paragraph

Parts that share nets belong near each other, and traces need room. So the placing looks for the arrangement in
which the signal nets are shortest while every part keeps free room round it by the number of its pins. It does
that in two steps. First all parts are shaken into place together, loosely, overlaps allowed at a price that
rises. Then each part, the largest first, takes the nearest place where it really fits. Parts with nothing but
power pins come last, beside a pin of their supply.

```plantuml title="The steps of a placing"
start
:read the board file: parts, outline, pads, nets, clearances;
:tell which parts stay and which are placed;
:join each chip and its small capacitors into one part;
:join the two equal parts on a differential pair into one;
:set each part's room for traces,\nas large as the board allows;
partition "four directions for the chips, then three more starts in the best" {
  :shake all signal parts into place together\n(simulated annealing);
  :each part, the largest first, to the nearest place where it fits;
  :parts left without a place push others aside;
  :small moves and turns that shorten the nets;
}
:keep the arrangement with the least left off, then the cheapest;
if (a part left off, and the chips' rules on?) then (yes)
  :once more without the chips' rules,\nkept if less is left off;
else (no)
endif
:parts on power nets only that are left, each beside a pin of its supply;
:write the session;
stop
```

## 2. What is read

The board comes from the KiCad board file and not from a DSN (`io.KicadParts`), for two things a DSN does not say:
which parts are locked, and that a board has no outline.

- **The outline** is what the layer `Edge.Cuts` encloses, less its cutouts; a board drawn in pieces is several
  areas. Line ends within 0.01 mm of each other are one point.
- **A part's body** is the room it takes: its courtyard where it has a closed one, else the hull of its pads and of
  its drawings on the fabrication and silkscreen layers. `rr --place` names the parts it had to size that way.
- **Its pads**, each with its net, its place and its box, and whether it is on the front, the back or both. A
  part's text and drawings on copper count as pads of no net: other pads keep clear of them.
- **The clearances**: between pads the *Default* net class's, at least 0.25 mm (`GAP`); to the edge the board's own
  rule. A fiducial keeps the clearance it asks for itself.
- **The power nets**: the grounds, and every net of five pads or more that has a copper zone, a pin that takes or
  gives power, or a supply's name. A smaller one, such as a regulator's switched output, counts as a signal: it
  does say where its parts belong.

Which parts stay and which are placed is decided next (`place.InitialSet`), by the rule on [the page about using
it](../using/placing/index.md#which-parts-are-placed). The parts that stay are from here on part of the board:
obstacles, and fixed ends of the nets.

## 3. The measure: the length of the signal nets

For every signal net, take the smallest upright box that holds all its pads, and add its width to its height (half
the way round it). The sum over all signal nets is the length the placing works on, and what `rr --place` prints as
`signal nets now` and `signal nets placed`. It is cheap to keep up to date when one part moves, which the next
steps do hundreds of thousands of times, and it follows what a routing will need well enough to compare two
arrangements of the same board.

Power nets are left out of it. A ground has a pad on nearly every part, so its box is the whole board wherever the
parts lie; counting it would only pull everything to the middle.

## 4. Room for the traces

Shortest is not best. The first version kept the parts as close as they would go: one board came out a third
shorter than its designer's arrangement, and the router left 48 of its 258 connections open where the designer's
placement routes completely. Traces need room between the parts.

So every part gets free room round its body: a quarter of a millimetre, and on top of that 0.025 mm for each of its
signal pins (`PIN_ROOM`). That is the least. The part by the pins is then multiplied by one factor for all parts,
as large as the board allows, up to 5 mm a part: starting at twelve times (`WIDEST`) and made smaller in steps until the parts with their room take no more than 70 % of the free
area (`FULL`), on the fuller of the board's two sides. The parts that stay get the same room, so that nothing is
pushed up against a connector.

How much of the free area the parts take with the least room is the figure of the note [`the board is
full`](../using/placing/index.md#a-full-board): above 70 % there is no factor that fits, and the placing goes on
with what room there is.

## 5. Shaking the parts into place

All parts with a signal net start at random places on the board, at random quarter turns, the chips in their common
direction (section 8). Then they are moved, many times over (`anneal`): one move in seven exchanges two parts; the
others shift a part by a random step, turn it by quarters, or both. After each move the price of the arrangement is taken again:

- the length of the signal nets (section 3),
- plus what the differential pairs cost (section 10),
- plus what a chip costs that lies in another direction than the others (section 8),
- plus the area by which the part overlaps others or what is taken already, each with its room, times a price.

A move that makes the arrangement cheaper is kept. One that makes it dearer is kept now and then, less often the
dearer it is and the later it comes. This is simulated annealing, in 120 rounds. From the first round to the last
the step a part may take shrinks from the board's size to a 250th of it, the chance of keeping a worse move falls
to nearly nothing, and the price of overlap rises a hundredfold. So at first the parts pass through each other
freely and sort themselves by their nets; at the end they have settled side by side, and overlap is all but
forbidden.

Overlap is measured on boxes, on each side of the board for itself. What is taken already (the parts that stay,
the edge, closed areas, text on copper) is kept as a map of cells of 0.25 mm, summed so that the taken area of any
box is read in four look-ups.

## 6. Every part to a place where it fits

The shaking leaves the parts nearly right and slightly overlapping. Now each takes a real place (`settle`), **the
largest first**: a large part has few places it can go, and a small one fits in what is left.

A part looks for the free place nearest to where the shaking left it (`fit`), in rings of half a millimetre round
that point, at all four turns (a chip only in the common direction, or as the shaking left it), and takes the one with
the shortest nets. It asks less each time it finds nothing:

1. with all its room for traces, within 10 mm;
2. with 40 % of it, within 10 mm;
3. without room, anywhere on the board;
4. up against the edge and the parts that stay, by the true shapes of the bodies instead of their boxes, so that a
   part fits into a corner another leaves.

**A part that still has no place pushes others aside** (`push`). It takes the place where the least is in its way;
what lay there looks for a new place, and may push in its turn. A part that was pushed before costs more to push
again, so the pushing does not go round in circles, and it ends after 150 turns at most. The arrangement with the
least area left without a place is the one kept.

Last, six passes of small corrections: each part tries the places up to 3 mm round its own (then up to 0.9 mm, in
finer steps) at every turn, and moves where its nets get shorter without overlap.

A part that has no place after all this is left where it lies on the board file and named in `not placed, no room
found`.

## 7. Several starts, the same every time

Steps 5 and 6 are done from four random starts (`STARTS`), side by side on the machine's threads; the first of them once for
each of the four directions the chips may lie in (section 8), the other three in the direction that came out best. Kept
is the arrangement with the least area of parts left off, and among equals the cheapest by the prices of section 5
without that of overlap. On a board with fewer than two chips there is no direction to choose, and all four starts are free.

The random numbers come from fixed seeds, one for each start, and no step looks at the clock. So the same board
gives the same placement every time, however many threads the machine has.

## 8. The chips lie in one direction

A designer lays the chips of a board in one direction, with pin 1 of all in the same corner: it is easier to solder,
to check and to measure. The length of the nets knows nothing of that, and the first version turned every chip as its
own nets liked best. The gain was small: with all 21 chips of [the board in the pictures](../using/placing/index.md) laid one way its nets
are 0.8 % longer.

**Which parts these are** (`PinOne.is`): those named `U` or `IC` with three pins or more, and those with five pins or
more that are a resistor network (`RN`, `RP`) or a transistor array (`Q`), or whose footprint is a chip's package by its name
(`DIP`, `SOIC`, `TSSOP`, `QFN`, `BGA` and their like). Connectors, switches and parts of two pins are not among them.

**The direction** is the corner pin 1 is in, seen from the side of the board the chip is on. Chips are numbered against
the clock, so with pin 1 in the same corner their rows of pins run the same way too. Where pin 1 is in the middle of a side,
as with a PLCC, or its pins are in one row, the footprint's angle in KiCad says the direction.

**A chip that lies otherwise costs** (`ASKEW`) 0.6 of the way a turn moves all its signal pads, and 25 mm at least
(`ASKEW_LEAST`). That way is about the most a turn can shorten its nets. So a chip leaves the direction only where nearly all its
nets would have to go round it; one of few pins never does for its nets. A chip that has no free place anywhere on the board in
the common direction takes one in another.

**All four directions are tried**, and the chips that stay count too: a direction in which they lie wrong costs as much
as for a chip that is placed. So chips you placed or locked yourself give the direction to the others, unless
that makes the nets much longer. `rr --place` prints the corner, and names the chips that lie otherwise.

## 9. A chip with many pins has rules of its own

A part with thirty or more pins on signal nets, all on its own side of the board, is meant here (`CHIP_PINS`). Its
traces leave it on all four sides, and many of them go down by vias under it. Two rules follow:

- **It keeps 3 mm free round it** (`CHIP_ROOM`), however small the factor of section 4 has become.
- **No part with a signal net lies under it** on the other side of the board, as long as that part has another
  place within 10 mm (the first two askings of section 6).

On a board with a ball-grid array of 381 balls this halved what the router left open (52 connections to 28, over
three arrangements; the designer's placement leaves 6). On a full board the two rules can cost a part its place.
The whole placing is then done once more without them, and that result is taken if less is left off.

## 10. Differential pairs

A pair's two traces must run side by side from one part to the next. Three things are done for that:

- **Twins.** The two equal two-pad parts on the nets of a pair (its series resistors, its coupling capacitors)
  are joined into one part before anything is placed (`place.Twins`): side by side and turned alike, so that the
  pair passes through them with both traces together and equally long. Which of the two lies on which side is
  tried both ways. Placed each for itself, such parts lay up to 35 mm apart.
- **Ends that face each other.** A pair leaves a part across the line between its two pads. An arrangement pays
  for every millimetre by which the other end of the pair lies beside that way out, and more when the two ends
  are the wrong way round, so that the traces would have to cross.
- **Nothing before the pads.** The 2.5 mm before the two pads a pair leaves by (`BEFORE`) are kept free: a part
  lying there pays by the area it covers. Balls deep inside an array have no such room: their pair leaves by a via.

A pair is known by its names, as in the routing, or by `--pair-names` (`place.Pairs`).

## 11. The small capacitors, and the other parts on power nets only

A decoupling capacitor has no signal net, so nothing so far says where it goes. A designer puts one right beside each
supply pin, or as near as there is room. The placing does it in the same way (`place.Decoupling`), before anything else is placed:

1. **Which capacitors.** Those of 1 uF or less, by the value on the board, between a supply and the ground. A supply is here
   any net with a power pin, a zone or a voltage in its name, however few pads it has.
2. **Which chip.** Every supply of every chip gets one, the chips with the most pins first: of the chip's own schematic
   sheet if there is one, else of another; of those one on the chip's side of the board, and of those the one nearest
   100 nF. What is left goes to the chips with the most supply pins for the capacitors they have. Those that already
   lie within 5 mm of a chip's supply pin count.
3. **Where.** Beside the chip, with the capacitor's pad as near the supply pin as it goes and the other near a
   ground pin. Lying just before a signal pin costs 1 mm (`BEFORE_PIN`), so that the pin keeps its way out. Making the
   box round the chip and its capacitors larger costs 0.1 mm for each square millimetre (`GROWS`): room the board loses. So a capacitor lies along
   the end of a chip sooner than past its corner.
4. **One part.** The chip and its capacitors are one part from then on. They are moved and turned together, and equal chips
   have theirs in the same place. The capacitors of a chip that stays are put beside it, and stay there.

This takes more room than each part by itself. Where some part gets no place that way, on a full board, the
placing is done again with the capacitors by themselves: each goes, when the others have their place, to the free place
nearest its own pin. A capacitor on the other side of the board than its chip is always placed so, and comes under it.
`rr --place` names the capacitors that are more than 5 mm from their chip's pin.

The other parts on power nets only, such as the large capacitors, come last, the largest first (`beside`): each to the free
place nearest a pin on its supply, of its own sheet if there is one, and of the part that has the fewest such
neighbours for its supply pins.

The schematic is not read, so all this is a guess: a capacitor meant for one chip may land at another on the same
supply.

**Under a chip a capacitor keeps off the vias.** The via of a chip's signal pad comes within three quarters of the
chip's pitch of the pad's middle (`VIA_REACH`), on the other side of the board, and takes 0.35 mm round itself
(`VIA_ROOM`). No pad of a part on power nets only is put there while it has another place. Under a ball-grid array of
0.8 mm that closes the rows of signal balls and leaves the room under the supply's balls, which is where a
designer puts these capacitors.

## 12. The result

The placement is written as a Specctra session with a placement section and no routes (`place.PlacementSes`): for
each placed part its reference, its place, its side and its angle. It names the placed parts **and no other**,
because KiCad moves every part a session names, a locked one too. The board file is never written.

[The plugin](../using/kicad-plugin/index.md#placing-parts) runs the same program on a copy of the board as it is in
the editor and moves the parts itself, in one step that **Undo** takes back.

## 13. What it does not know

- **The schematic**: which capacitor belongs to which pin, which parts form a group, what a designer would put in
  a row.
- **Net classes other than *Default*, and the custom rules**: every pad is kept at the default clearance.
- **Tracks and zones**: a board is placed as if it had none.
- **Whether the result routes.** The length of the nets and the room are stand-ins for that. The only proof is to
  route the placement, and on boards with a large ball-grid array, or made as small as their parts allow, it
  routes worse than the designer's ([the figures](../using/placing/index.md#what-to-expect)).
