---
menu:
  sort: 30
---
# Widths

[All switches](../index.md)

A net keeps its class's width, with a few exceptions where a trace must be narrower to reach its pad. The rule
the user set (2026-11-22): a trace is narrowed only as a single trace to a single component, or as part of a
rule; narrowing inside a courtyard is fine as long as it ends in there. The command line has the coarse
controls (`--no-ends`, `--no-narrowing`, `--narrow-nets`; see [the command line options](../../using/reference/index.md#command-line-options), and [trace widths](../../using/bga/index.md#trace-widths)); these switches are the finer ones.

| Switch | Default | Status | What it does |
|---|---|---|---|
| `we.branches.viaEnd` | on | default | The area in which a plane pad's trace to a via of its net stays narrow reaches over the foreign pads beside that via, as the area at a pad does ([below](#we-branches-viaend)). Off: the via grown by the trace's width, no more. |
| <a id="we-ends-shared"></a>`we.ends.shared` | on | default | Nets whose end areas are nearly the same, as those of a row of fine pins are, share one area ([below](#one-area-for-a-row-of-pins-endsshared)). |
| <a id="we-ends-onmiddle"></a>`we.ends.onMiddle` | on | default | A pad gets a narrow end also where its box is as wide as the trace but the trace at its full width, ending on the pad's middle, would stand too near the copper beside it: a pin of a chip that stands at an angle ([below](#a-pin-at-an-angle-endsonmiddle)). Not for a differential pair routed as one, whose own two pads lie under its joined end, nor for the two points where its leads meet it, which stand at the pair's gap. Off: a pad was judged by the narrower side of its box alone. |
| <a id="we-ends-rowbeside"></a>`we.ends.rowBeside` | on | default | What fits on a pin's middle is also what the end on the pin beside it leaves, where that pin is one of a row of its own net's pins: two rows of two nets side by side share the room between their pins ([below](#pins-of-one-net-side-by-side-endsrowfits)). Off: only the pin's copper counted, and the two ends stood too near each other. |
| <a id="we-ends-rowfits"></a>`we.ends.rowFits` | on | default | A pin in a row of its own net's pins keeps the trace's full width only where a trace that wide, ending on that pin's middle, keeps its clearance from the foreign pin beside the row; else it gets an end as wide as fits there ([below](#pins-of-one-net-side-by-side-endsrowfits)). Off: no pin of such a row got an end area. |
| <a id="we-ends-toneck"></a>`we.ends.toNeck` | on | default | A part with a courtyard, half or more of whose pads are as wide as the trace and only pinched by their neighbours, gets no end areas; the neck inside its courtyard does it ([below](#a-chip-left-to-its-neck-endstoneck)). |
| <a id="we-endsalways"></a>`we.endsAlways` | on | default | A trace wider than the pad it ends on is narrowed near the pad (`Router.ends`) also on a board whose KiCad files hold no local rules. Off: there the end kept its width up to the pad's middle (PCBWorld 0045: a 1.07 mm trace on pads of 0.6 and 0.5 mm, its neighbours drawn into its end). |
| <a id="we-endsleast"></a>`we.endsLeast` | on | default | Such an end may be as narrow as the board's least width, not only down to the board's own trace width (PCBWorld 0071: every trace 2 mm, a pad of 1.9 mm). |
| <a id="we-endsbeside"></a>`we.endsBeside` | on | default | An end is narrow enough for the end on the pad beside it: where two pads of different nets stand nearer than two traces may come, each end is narrower than its pad by what the two lack between them. The stub from a plane's pad to its via likewise. [More](#the-end-on-the-pad-beside-it). |
| `we.widthBeside` | on | default | The most a custom rule lets a track be wide in an area or a courtyard holds beside it too, as far as a track's copper reaches. [More](#we-widthbeside). `io.Kicad`. |
| <a id="we-neckshut"></a>`we.neckShut` | on | default | Where a part's pads cannot be reached at the default width, the nets that end inside its courtyard are narrowed there: halfway to the board's least width if that reaches them, else to it (PCBWorld 0024). `Router.neckShut`. |
| <a id="we-ringapart"></a>`we.ringApart` | off | out | With `neckShut`: the pads of one net on such a part are each joined from outside it, not to each other (0024's ring of four ground bars). The pairs change, the routes still run bar to bar. Not solved. |
| <a id="we-viawideend"></a>`we.viaWideEnd` | on | default | A via keeps other nets' traces as far off as the trace of its net that ends on it needs, where that trace is wider than the via (PCBWorld 0099: a 2.06 mm trace on a 0.889 mm via). `topo.Sites.keepOff`. |
| <a id="we-widen"></a>`we.widen` | on | default | When the board is finished, the narrowed traces of the wide nets are made as wide as there is room for ([below](#wide-again-where-there-is-room-widen)). |
| `we.wideNarrow` | 0 | knob | K > 0: a trace wider than the board's base trace pays K times the highest price of an over-full gate for each gate that a base trace fits and it does not. K = 1 is the candidate (PCBWorld 0044; the perturbed bench routes the same). `topo.Search`. |

## The ends of a wide trace

![The end on a pad, the end on a via, and the neck inside a courtyard](sw-ends.svg)

**On a pad** (left). A trace keeps its full width to the pad's middle and ends in a round cap. Where the trace is
wider than the pad, the cap stands out of the pad on both sides, and a trace that passes the pad at its
clearance from the *pad* is too near the *cap*. `Router.ends` narrows the trace near the pad to the pad's width.
`endsAlways` does that on every board; `endsLeast` lets the end go below the board's normal trace width.

#### The end on the pad beside it

A board may hold a rule that lets copper come nearer to the pads of one fine part than the clearance of its classes:
0.1 mm to the pads of a package with 0.35 mm between its pins, say, on a board whose traces keep 0.2 mm from each
other. The pads are 0.2 mm wide and 0.15 mm apart, which that rule allows. But the rule speaks of the pads only: two
*traces* still keep 0.2 mm, and an end as wide as its pad on each of two neighbouring pads lies 0.15 mm from the other.
The router's own measure of the finished board reported it, and KiCad lists it as a clearance error between two tracks.

With `endsBeside` the width of an end also looks at the pad beside it. Where that pad is of another net and gets a
connection of its own, and the two pads are nearer than a trace of the one net may come to a trace of the other, each
end is narrower than its pad by the difference, a step of 5 um under what fits exactly, and never under the board's
least width (where that does not fit, the end keeps its width as before). The two ends above become 0.145 mm wide and
lie 0.205 mm apart. The same width holds for the short stub that joins a pad to the via of its plane, and for the stub
the tidy step lays when it moves a via off its pad.

!i On the board it was found on (a tracker with such a package, three clearance errors by KiCad at that part) no
!i error is left; its test is `LocalRulesTest.twoEndsOnPadsNearerThanTracesMayCome`.

### Wide again where there is room: `widen`

The narrowing at a pad is decided before the routing, when nobody knows what will come to lie there. While the routing
is on it is needed: what passes the pad must not count on room that the wide end takes. When the board is finished it
mostly is not: beside a fuse's pad there may be nothing at all, and the whole board's current goes through a
neck for no reason.

So the narrowed traces of the wide nets are looked at once more when all copper lies (`-Dwe.widen=false` leaves them
as they were routed). Each quarter
of a millimetre gets the class's width, or as much of it as the other nets' copper, the board's edge and the rules there
leave. Nothing moves, so no connection can be lost by it. Three things are not made wide:

- a branch to nothing but parts that draw little (a resistor of 100 ohm or more, a capacitor under 4.7 uF, a test
  point), as their references and values tell. A part whose value cannot be read counts as one that draws much;
- a branch to one ball of a BGA gets the ball's width, not more. Any other pin of a chip gets the class's width: one
  pin of a power switch may carry all of its net's current;
- the pairs, whose width is their impedance.

The result is checked as a whole. A trace that breaks a rule or parts a plane is left as it was.

On six finished mainboards KiCad reports no error and no more open connections than before, and both pads of the fuse at the
power input are reached at the full 2 mm, where it was 0.8 mm. The bench boards route the same; hardly any of them has a
wide net with a narrowed end.

**On a via** (middle). At a via the trace keeps its width, because `plan.Stitch` sets more vias beside it where
it changes layer. So it is the via that keeps other traces off, as far as the wide trace needs (the dashed
circle), not only as far as the via's own copper needs.

**Inside a courtyard** (right). When no trace at the class's width reaches some of a part's pads, every net
that ends in the part is narrowed from the courtyard's edge in, and nowhere else.

### One area for a row of pins: `ends.shared`

The area in which a trace stays narrow runs on along the row of pins its pad stands in: where the trace has its full
width again it must not stand beside the next pin. At a chip with fine pins on all four sides the area of one pin is
therefore the ring round the whole chip, and every net of the chip that needs a narrow end gets that ring, each its own.
At a chip of 56 pins 0.2 mm wide and 0.4 mm apart, with a trace and a clearance of 0.2 mm, that is 43 areas of about 1570
points each on top of each other. Every pad and every trace near the chip is then cut by each of them, and a board
that routes in under a minute takes many times as long.

![The end areas at a chip of 56 fine pins: one a net, 43 nearly the same on top of each other (left), and the one area the 43 nets share with ends.shared (right).](sw-ends-shared.png)

With `ends.shared` an area that lies for nine tenths in one made before it, of the same width and on the same
layers, is not made: its net is added to the other, whose shape becomes the two together. Every net is still narrow
wherever its own area would have made it narrow, and at the same width; areas of different widths stay apart. It also
saves areas: the router keeps 64 apart, the board's rule areas and courtyards among them, and a net that comes after
the last gets none.

On two boards with such a chip standing upright (nine perturbed runs each way, checked by KiCad): 13 connections open at
the median with the areas shared and 13 with one a net on the first, 15 and 15 on the second, no rule broken either way.
One variant of the first routes in 21 s where it took 192 s. A larger board with seven such areas, three when shared: 6 open at the median either way. Of the bench boards one has end areas that are joined, two into one, and its sessions are the same byte for byte in
all nine perturbed runs; the other eleven have none.

On the mainboard (three whole runs each way, seed by seed) the best result of a run has as many connections open either way, 37 over the
three; over all the variants 18 % fewer are open, 388 against 472, and a run takes 8 % less computing. **On by default since
2026-12-26**; `-Dwe.ends.shared=false` is the way back.

!i A pin turned by another angle than a quarter turn is measured by its upright box and looks wider than it is, so a
!i chip that stands at 45 degrees gets no end areas for being narrow. It gets one where the trace at its full width
!i does not fit on the pin's middle ([`ends.onMiddle`](#we-ends-onmiddle)); where its pins cannot be reached at all,
!i the neck inside its courtyard does it.

### Pins of one net side by side: `ends.rowFits`

Several pins of one part that belong to one net and stand side by side (the drain pins of a power transistor) are a
row: a wide trace lies across them as across one pad, and gets no narrow end there. That holds where the trace has the
row to itself. On a fine chip two supply pins often stand side by side with a pin of another net next to them: two
pins 0.25 mm wide at 0.5 mm, a supply trace of 0.5 mm. The trace ends on the middle of one pin, not on the middle of
the two, so half of it stands out towards the foreign pin: 0.13 mm from it where the board asks 0.15. The check
found that in every drawing, and the connection was taken off.

With `ends.rowFits` a pin of such a row is asked one thing more: whether a trace of the full width, ending on this
pin's middle, keeps its clearance from the foreign pads and other copper beside it. Where it does, nothing changes.
Where it does not, the pin gets an end area like any pad narrower than its trace, as wide as fits on its middle (a
step of 5 um under what fits exactly, and never narrower than the pin's own end would be).

!i On the board it was found on (a synthesiser's controller: two such pins at a regulator, 6 or 7 connections open
!i over five seeds) 4 are open with it on every seed. Thirteen other small boards route as before, run for run. Its
!i test is `LocalRulesTest.aRowOfPinsBetweenForeignPinsIsNarrowedToWhatFitsOnOnePin`.

Two such rows can stand side by side: pins 12 and 13 of one output, 14 and 15 of the next, each 0.25 mm wide at
0.5 mm, with traces of 0.4 mm that keep 0.2 mm from each other. By the other net's pin alone an end of 0.345 mm fits
on pin 13, and as much on pin 14; the two ends are then 0.155 mm apart. With `ends.rowBeside` a pin of a row of its
own net counts as carrying an end as wide as this one, so the two share what is between the pins' middles: 0.295 mm
each. Its test is `LocalRulesTest.twoRowsOfTwoNetsSideBySideShareWhatIsBetweenTheirPins`.

### A pin at an angle: `ends.onMiddle`

Whether a pad is narrower than the trace that ends on it was read from the pad's box: the narrower of its width and
height. For a pad that stands upright that is the pad's width. For a pin of a chip that stands at 45 degrees it is
not: a pin 0.25 mm wide and 0.7 mm long has a box 0.7 mm square, a supply trace of 0.6 mm counted as narrower than
the pin, and no end was made. The trace ended on the pin at its full width, 0.39 mm from the pin beside it where
0.5 mm is asked, and the connection was taken off for it.

With `ends.onMiddle` every pad is asked what a pin of a row is asked by [`ends.rowFits`](#we-ends-rowfits): whether a
trace of the full width, ending on the pad's middle, keeps its clearance from the foreign copper beside the pad.
Where it does not, the pad gets an end as wide as fits there, whatever its box says. For an upright pad the two
measures agree, so nothing changes there.

!i On the two boards of the collection it was found on (a security key with its FPGA at 45 degrees; a radio board) 1
!i or 2 connections are open where 3 to 5 were, and 2 where 7 were, on each of five seeds; twelve other small boards
!i route as before, run for run. Its test is `LocalRulesTest.aPinAtAnAngleGetsAnEndWhereTheTraceDoesNotFitOnItsMiddle`.

### A chip left to its neck: `ends.toNeck`

A pin exactly as wide as the trace, with its neighbours at exactly the clearance, is pinched: by the routing's margin a
trace of the full width does not quite fit beside them, so the pin gets an end area a few hundredths narrower than the
trace (0.185 mm where 0.2). That reaches the pin, and it has a price. With every pin of the chip reached, the
[neck inside the part's courtyard](#we-neckshut) is not made, and that neck is the better of the two at such a chip: it
is narrower (halfway down to the board's narrowest trace, 0.16 mm here) and holds everywhere inside the courtyard, also
under the chip, where the vias of its nets stand.

With `ends.toNeck` a part that has a courtyard, and half or more of whose pads are as wide as their trace and
only pinched, gets no end areas for those pads. The neck comes in their place. A pad that no neck narrows enough after
all (no pad of the part turned out to be shut in, or the neck is wider than the pad's end needs) gets its end area
then, so no pad is worse off than without the switch. A pad narrower than its trace keeps its end area whatever the
part.

On the two boards with a chip of 56 fine pins standing upright (nine perturbed runs each, checked by KiCad): on one 13
connections open at the median (12 to 13) where 15 (13 to 15) with an area a net and 15 (14 to 17) with the areas
shared; on the other 13 (12 to 15) where 13 (11 to 14) and 13 (11 to 13), a draw. No rule broken. The 43 areas being
gone, a run takes about a minute as it does with `--no-ends`. Of the other 23 boards tried none has such a part: the
switch changes nothing there. **On by default since 2026-12-26**; `-Dwe.ends.toNeck=false` is the way back.

### <a id="we-branches-viaend"></a>The end at a via, beside another pad: `branches.viaEnd`

A pad of a plane net that has no place for a via of its own is joined to its plane by a trace to the nearest via of its
net, which often is the via of a capacitor a few millimetres away. That trace has the class's width and is narrowed
near both its ends, as every wide trace is near a narrow pad.

Near the pad the narrow area reaches over the foreign pads beside it, as far as the trace at its full width must keep
from them: where the full width begins, it is clear of them. Near the via the area was the via grown by the trace's
width and no more. A via of a capacitor stands a millimetre from the capacitor's other pad, which is of another net: a
2 mm trace that came to the via past that pad was still 2 mm wide there, 1.185 mm from the pad where its width and the
clearance ask 1.201. The check found it, the repairs could not move a trace that wide by what was missing, and the
connection was dropped: the same fault, to the last digit, in 5 of the 40 variants of five runs of the large test board.

With `branches.viaEnd` the area at the via is made by the rule of the area at a pad. None of the twelve bench boards
changes. **On by default since 2027-01-01**; `-Dwe.branches.viaEnd=false` is the way back.

## <a id="we-widenarrow"></a>A wide trace through narrow gates: `wideNarrow`

The first search prices no room, so it may lay a wide trace through gates that only a base trace fits. Such a
gate leaves the connection open whatever is ripped, but the negotiation stalls before its price reaches a
detour's (PCBWorld 0044: a 0.5 mm trace through seven such gates). With `wideNarrow=K` each such gate costs
K x `presCap` from the first search on. At 4 it costs more than two vias. On the bench it touches only the
boards with wide nets, which stay fully routed with more vias or copper (km11g-small 219 vias at 0, 230 at
K = 1, 239 at K = 4); on the mainboard, with the corner cut, it is not worse and gains nothing.

## <a id="we-widthbeside"></a>The most width of an area, beside the area: `widthBeside`

A custom rule can say how wide a track may be at most in a rule area or inside a part's courtyard
(`A.intersectsCourtyard('U7')` with `track_width (max 0.4mm)`: the pads of a fine part take no wider trace). KiCad
counts a track as in the area when its **copper** touches it. The router gives a trace the width of the areas its
**centre line** is in, so a trace of 1 mm that runs 0.4 mm outside the courtyard, or comes up to its edge before it
becomes narrow, has copper in the courtyard at 1 mm, and KiCad reports each such piece: 26 on one board, on the
layer under the part as well, for a courtyard holds on every layer.

With `we.widthBeside` (on) such a rule also holds in its areas grown by half the widest trace of the board: nearer
than that, a wider trace's copper is in the area. Only the rule's most width holds there, not its least or its best
width, and only for a rule that names an area and has no "not" in its condition. A trace no wider than the rule's
most is not changed.

!i `-Dwe.widthBeside=false` gives the earlier reading.
