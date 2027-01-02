---
menu:
  sort: 70
---
# Planes

[All switches](../index.md)

A plane net (ground, a supply) is joined through its pours: a pad of it counts as joined once it lies in the
pour or has its via to the plane layer. Where the pour shares its layer with traces, other nets' traces cut it,
and before 2026-12-03 the router did not see that (to-do item T24): ulx3s with every signal routed had its +3V3
plane in 21 to 27 pieces. These switches count the pieces as KiCad does, and join what is cut off.

![A plane cut into groups, counted and joined](sw-planes.svg)

| Switch | Default | Status | What it does |
|---|---|---|---|
| `we.outerPower` | on | default | An outer layer that the design types as power and that carries surface-mount pads is routed as a signal layer, its zones pours among the traces; inner layers typed power stay planes. `=false`: no layer typed power gets a trace. [More](#we-outerpower) |
| <a id="we-planes-count"></a>`we.planes.count` | on | default | At the end of every run, a report of what the routing leaves of each plane net that has a pour: the pour's fill (its outline less every other net's copper grown by the clearance, less what is narrower than the zone's least width), each pad joined to it directly or by the thermal spokes that are left, the pads in groups, the pads cut off named. Agrees with KiCad's count on Glasgow, CPArti and the mainboard on every net, ulx3s within one to four connections. Changes no routing. `plan.Planes`. |
| `we.planes.join` | on | default | A group of a plane net's pads that the routing has cut off is a connection to route. See below. `Router.joinPlanes`. Default since 2026-12-05; `=false` to go back. |
| <a id="we-planes-joinnear"></a>`we.planes.joinNear` | 3 | knob | With `planes.join`: besides the spanning tree's joins, each pad has a waiting join to this many nearest pads of its net. |
| <a id="we-planes-joinrounds"></a>`we.planes.joinRounds` | 6 | knob | With `planes.join`: rounds of counting and placing, at most. They go on while a join between two groups is left to try. |
| <a id="we-planes-joinrescue"></a>`we.planes.joinRescue` | on | knob | With `planes.join`: a join for which no way had room is given one by `Ripup.rescue` (what of the router's own is in its way goes out, the join goes in, they are put back where they fit), kept only if the board then draws clean and nothing is open that was not. |
| `we.planes.dear` | 1 | candidate | K > 1: on a layer that holds the only pour of a plane net, over half the board, another net's trace counts K times its length in every search. On ulx3s (K = 2) a third less trace on that layer, but the traces cut the other plane instead, and the end is no better and slower. Stays off. |
| <a id="we-planes-mainvias"></a>`we.planes.mainVias` | on | default | When the board is finished, a main path that goes into a plane or changes layer gets as many vias as its width asks ([below](#more-vias-where-a-main-path-enters-a-plane-planesmainvias)). |
| `we.planes.arraySites` | on | default | The middles between the balls of an area array are places for a plane pad's via too: one is taken where the rays from the pad find no place. Under an array a via fits only there. See [below](#we-planes-arraysites). `Fanout.siteSpot`. `=false` to go back. |
| `we.planes.inPad` | on | candidate | A pad of a plane net several times a via across that has no place for its via beside it gets the via inside itself: a part's thermal pad, with its pins all round it. See [below](#we-planes-inpad). `Fanout.inPadSpot`. `=false` to go back. |
| `we.planes.stubFits` | on | default | A plane pad that finds no place for its via with a stub as wide as itself is tried once more with the stub a step narrower ([see below](#we-planes-stubfits)). |
| `we.planes.joinBeside` | on | candidate | After the routing, a pad of a plane net that is still not joined to its plane (left without a via, or its trace to the plane could not be laid) is joined by a straight stub to a pad of its net within 1 mm that has its via or that its plane reaches. See [below](#we-planes-joinbeside). `Fanout.fanout`. `=false` to go back. |
| `we.planes.offPads` | off | out | A pad's via down to its plane goes to the nearest place clear of every other pad of its net, and onto such a pad only where there is no other place. On the mainboard 3 to 6 connections more stay open for 4 or 5 vias fewer on a pad. See [below](#we-planes-offpads). |
| `we.planes.spokeTraces` | on | default | After the routing, a pad that its zone's fill will join by fewer spokes than KiCad asks gets short traces of its net from its middle into the fill, which KiCad counts as spokes. Nothing of the routing moves. On ulx3s, five runs, KiCad's starved thermals 206 to 51; on Glasgow, three runs, 279 to 152. The default since 2026-12-22 (`=false` turns it off). See [below](#we-planes-spoketraces). `SpokeTraces`, `Planes.starved`. |
| `we.pours.join` | off | candidate | A zone that a neighbour's pads only stick into, or that holds one pad of its net, is that net's copper: a trace may end anywhere on it. See below. `plan.Pours`. |
| `we.pours.overlap` | on | default | When the board is finished, a trace that meets a zone of its net by a touch gets a piece of its own width into the zone ([below](#we-pours-overlap)). `PourEnds` |
| `we.planes.keptOut` | on | default | A rule area that keeps zone fills out is left empty in every count of a plane's pieces, as KiCad's fill leaves it. Before, the count the routing goes by had fill there, and a plane cut at such an area was called joined. See [below](#we-planes-keptout). |
| <a id="we-planes-debug"></a>`we.planes.debug` | off | tool | `=NET`: each piece of that net's fill, with its area and bounds, printed. |
| `we.planes.stubs` | off | candidate | A trial, with `--fanout-last`: the vias that join pads to their net's plane are laid in the routing when a variant has routed, each with a short trace from its pad, and the board is drawn with them. See below. `plan.PlaneStubs`, `Router.planeStubs`. |
| <a id="we-planes-stubs-reach"></a>`we.planes.stubs.reach` | 3.0 | knob | With `planes.stubs`: mm from the pad's centre within which a place for its via is looked for. |
| <a id="we-planes-stubs-tries"></a>`we.planes.stubs.tries` | 8 | knob | With `planes.stubs`: places tried for one pad in one round, the cheapest first. |
| <a id="we-planes-stubs-rounds"></a>`we.planes.stubs.rounds` | 4 | knob | With `planes.stubs`: rounds in which a pad whose via broke a rule when drawn is tried at another place; after them it is given up and left to the vias placed after the drawing. |
| <a id="we-planes-stubs-near"></a>`we.planes.stubs.near` | 1.0 | knob | With `planes.stubs`: mm by the round; a violation of the drawing that names no stub (traces a stub pushed aside) is laid to every stub whose via stands this near a trace it names. |
| <a id="we-planes-stubs-first"></a>`we.planes.stubs.first` | off | tool | With `planes.stubs`: `=FILE`, a file of pad names (`REF-PIN`, one a line); those pads get their via before the routing, as every pad does without the trial. For the pads whose room the traces took in an earlier run. |
| <a id="we-planes-stubs-debug"></a>`we.planes.stubs.debug` | off | tool | With `planes.stubs`: each round's line (laid, without a place, given up, violations) on the error output as it happens, with the count of pads without a place by reason. |

## <a id="we-pours-join"></a>A zone at a crowded pin: `pours.join`

A chip that switches a supply often has a small zone at each of its power pins, drawn to carry the current away.
The pins stand too close for a trace to leave them; the zone is their way out. But the router took a zone on a
layer with traces for copper of its net only when nothing else was in it and it held two pads of its net. A
neighbouring pin that stuck 0.06 mm over the zone's border was enough to leave the zone out, and the pin behind
it was then "a pad no trace can reach", though KiCad's fill does reach it.

With `-Dwe.pours.join=true` pads of other nets that only reach over the border are cut out of the zone with their
clearance, as KiCad does when it fills it, and what is left at a pad of the zone's own net is that net's copper,
also where it is one pad. Traces of the net may end anywhere on it, and those of other nets keep out. A zone with
the centre of another net's pad in it is left to the fill, as before.

!w The zone must be filled in KiCad after the routing for the connection to exist, as with every zone.

## <a id="we-pours-overlap"></a>A trace that only touches its zone: `pours.overlap`

KiCad fills a zone on a layer with traces after the routing, and joins it to every trace of its net that the fill
touches. Where that is the round end of a trace that lies beside the zone, the join is a sliver of copper: the net
counts as joined, KiCad reports nothing, and all the current between the trace and the zone passes a few tenths of a
millimetre. On the mainboard the 2 mm trace of the external 5 V supply ended beside the corner of that supply's zone
and shared 0.13 to 0.30 mm with it, on three of six finished boards.

![The round end of a wide trace shares a sliver with the corner of its net's zone (left); with pours.overlap a piece of the trace's width is added to where its whole width lies in the fill (right).](sw-pours-overlap.svg)

With `pours.overlap`, when the board is finished, each zone on a layer that carries traces is looked at:
where the traces of its net have only pieces in common with its fill that are smaller across than the trace is wide,
a straight piece of the trace's own width is added, from the trace to the nearest place in the fill where that
width lies wholly inside. Nothing moves. Where the fill has no room for the full width, three quarters and half of
it are tried, and no piece is added that is narrower than what the two have in common already. The piece is
checked as every last pass is: one that breaks a rule or parts a plane is not added, and the place is said with a
warning instead.

On the six finished mainboards: the three touches mended with 2.55 to 2.65 mm of trace 2 mm wide, the other three
boards untouched; KiCad's report the same line for line but for one track more, the open connections as before, no
error. Of eighteen other finished boards two get a piece of a tenth of a millimetre or so, and one a line that
says a trace 0.50 mm wide shares 0.44 mm with its zone and is left so. **On by default since 2026-12-26**;
`-Dwe.pours.overlap=false` is the way back.

!i The fill is the router's estimate: the zone's outline less what other nets' copper and the board's edge ask.
!i The zone must be filled in KiCad after the routing, as with every zone.

## <a id="we-planes-join"></a>Joining the groups: `planes.join`

The joins wait while the variant routes: each is a connection of the plane net (the spanning tree over the
net's pads and vias, and the nearest pads, `joinNear`), set aside. At the end of each variant the planes are
counted, the joins that bridge two groups become connections and are placed by the last fill, and it is counted
again, for up to `joinRounds` rounds; a join with no place stays open. The routed count includes them, so with
the joins a run's open count has the plane groups in it and an older run's does not: compare signals, and
KiCad's count.

Measured on 2026-12-03 with `atRule` and `giveBack.drawn`: ulx3s 489 of 490 on seed 0, every plane net joined by
our count, KiCad 4 open (one signal, and three pads where KiCad's own fill stops the spokes short, on the
designers' board too); km11g-small 247 of 247, its GND whole (it was in 11 groups). PCBWorld has no plane net
with a pour and does not change.

On the night of 2026-12-04 (with `atRule` and `giveBack.drawn`, against runs without the three), KiCad's open
count came down on every board with planes: ulx3s from 25 to 26 to 1 to 2 on three seeds, PocketBeagle from 8,
8, 6 to 3, 4, 1, CPArti from 79 to 63, Glasgow from 31 to 25, and the mainboard's open signals from 25.0 to
22.0 (a mean over three seeds). Default since 2026-12-05.

## <a id="we-planes-keptout"></a>An area that keeps the fill out: `planes.keptOut` (the default)

A board may have rule areas that keep zone fills out: under an antenna, round a crystal, beside a part that must
not stand on copper. KiCad leaves the fill empty there. The router reads these areas, but the count of a plane's
pieces that the routing goes by (`planes.count`, and with it `planes.join`) had fill in them; only the count of a
pad's spokes left them empty. Where such an area and a few traces together cut a piece of the fill off, the router
called the plane joined, did nothing for the pads on the island, and KiCad reported them open.

With the switch every count leaves these areas empty. The island is then a group that is cut off, and
`planes.join` routes a join for it as for any other. `-Dwe.planes.keptOut=false` gives the count as it was.

!i Found on ulx3s, which has 32 such areas. In one routing of it five ground pads (U3-2, three capacitors and
!i RB1-1) stood on an island beside an area on the back: two pieces of fill that the area parts were counted as
!i one, the report said "GND: 246 pads, joined", and KiCad counted 7 connections open. With the switch the run has
!i one connection more to route, routes it, and KiCad counts 6.
!i
!i Of the twelve bench boards five have such areas (ulx3s, pico-vga, rp2350-pico2-bb48 and the two km11g
!i boards); only ulx3s is routed differently with the switch, and KiCad's count of it stays 6.

## <a id="we-planes-dear"></a>Keeping traces off a plane's layer: `planes.dear` (tried, off)

The joins mend what the traces cut. The other way is to cut less: on a layer that holds the only pour of one
or more plane nets, over half the board, a millimetre of another net's trace counts K millimetres in every
search, so a route goes there only where the other layers have no room (`PlanarMap.dear`, used in the A*
search). Of our boards only ulx3s has such a layer (In1.Cu: +3V3, 2V5_3V3, +1V1).

It does what it says. On ulx3s at K = 2 there is a third less trace on In1.Cu (two thirds less at K = 4), the
+3V3 fill comes in fewer pieces (48 against 77 on average), and fewer groups are cut off before the joins. But
the end is no better: KiCad open 2, 3, 6 against 4, 1, 3 on three seeds, and up to twice as slow. The traces
kept off In1.Cu go to In2.Cu, which carries the GND pour, so the cutting moves to the other plane, and the
signals lose a layer's worth of room. With the joins in place the cuts were mended already. It stays off.

## <a id="we-outerpower"></a>An outer layer typed power that carries parts: `outerPower` (the default)

A board file gives every copper layer a type, and a layer typed *power* is a plane's: the router lays no trace on it,
vias pass through it, and its zones join their pads. For an inner layer that is what the type means. On an outer
layer it goes wrong as soon as parts are soldered there: a surface-mount pad has copper on its own layer only, so
with no trace allowed on that layer nothing can leave the pad, and each of its connections stays open. The type is a
label the designer sets in the board's setup; it forbids nothing in the editor, and boards are made with the top or
the bottom typed power, a ground zone over it, and the signal traces drawn through that zone.

With `we.outerPower` (on), the reader looks at the top and the bottom layer: one that is typed power **and carries
at least one surface-mount pad** is taken as a signal layer. Traces are routed on it; a zone on it is a pour among
the traces, handled as on any signal layer (see [Pours on signal layers](../../using/planes/index.md)); an area
that keeps traces out of it counts. An outer layer typed power without surface-mount pads stays a plane's, and so
does every inner layer. The log says which layers were taken so:

```
layer B.Cu is typed power and carries surface-mount pads: traces are routed on it as on a signal layer, a zone there is a pour among them
```

Four small boards whose designers typed an outer layer power and routed on it all the same show what it does. Without
the switch the router laid 52 of 132, 3 of 84, 7 of 56 and none of 87 connections, and called the pads unreachable;
with it 132 of 132, 131 of 131, 55 of 56 and 88 of 91, in 15 to 45 seconds each, and KiCad finds nothing open on the
first two. Of 757 collected boards 19 type an outer layer so. The bench boards have no such layer and route as
before.

!i `--route-power-layers` goes further: it routes on every layer typed power, inner ones too, and joins no plane.
!i `-Dwe.outerPower=false` gives the earlier reading: no trace on any layer typed power.

## <a id="we-planes-arraysites"></a>A plane via between the balls of an array: `planes.arraySites` (the default)

A pad of a plane net that its plane does not reach gets a via beside it, at the nearest place a via may stand. The
places are tried on 24 rays from the pad, 0.1 mm apart along each, the nearest first, and each is tested against
everything on the board. That finds the nearest place, near enough, wherever there is some room.

Under an area array there is none to spare. A via through the board must keep its distance from four balls on the
other side, and it fits only in the middle between them: a 0.6 mm via between 0.5 mm balls at 1.0 mm pitch has
0.157 mm to each ball where 0.15 is asked, so the place where it may stand is less than 0.01 mm across. No ray's step
comes by such a place. A pad under the array was then told to have **no place for a via**, with free middles right
beside it, and was joined by a trace to a via of its net elsewhere, through the field of the balls' own vias, where it
competes with every signal that leaves the array.

With this switch the middles between the balls of every area array within reach of the pad (2 mm) are places as well,
tested as the others are. The nearest of them is taken where the rays found no place. Every other via stands where it
stood: a pad with a place on a ray keeps it, also where a middle is nearer. (Taking the nearer middle was tried. It
puts vias into the ball field that need not be there, and on ulx3s, over its perturbed set, 71 connections stayed open
where 52 did.)

!i Found on 2027-01-01 on the mainboard, at the capacitors on the back under the FPGA. C1507 (+1V0) was one of 17
!i plane pads without a place, and its trace to the next capacitor was left open in 7 of 40 runs' variants, which cuts
!i the capacitor off from its plane; with the switch it has its via in the middle next to its pad. None of the twelve
!i bench boards has a pad that gains a place, so they route as before.
!i 
!i `-Dwe.planes.arraySites=false` gives the earlier behaviour.


## <a id="we-planes-inpad"></a>A via inside a part's thermal pad: `planes.inPad` (a candidate, on)

A pad of a plane net that its plane does not reach gets a via **beside** it: the places tried start where a via is
clear of the pad and go outwards, up to 2 mm. For most pads that is right, since a via in a pad that a pin is soldered
to must be filled and capped.

The large pad under a part (the exposed pad of a QFN or a QFP, a regulator's tab) has nothing beside it but the part's
own pins, all round. No via fits among them, and the stub from the pad could not get through them to a place beyond.
Such a pad was told to have **no place for a via**. It then got a trace to a via of its net elsewhere instead, and
that trace cannot be laid either: between the pins there is no way out of the pad on its own layer. The pad stayed
cut off from its plane, and its connection was reported as walled in.

A designer joins such a pad by vias in the pad itself. With this switch the router does too, where nothing else is
left: a pad whose narrower side is more than three via diameters, and that found no place beside it and none at the
middle between an array's balls, gets its via inside itself. The place is the one nearest the middle of the pad at
which the whole via lies in the pad and keeps every distance a via keeps, on every layer. Every other pad is treated
as before: a pad with a place beside it keeps that place, and a small pad never gets a via in it.

!i Found on 2027-01-01 on small boards of other designers, 18 of them with connections reported as walled in. With
!i the switch five of the 18 leave fewer connections open, none more, and the other thirteen route exactly as before;
!i three of the five are then complete by KiCad's count. On those boards the designers had put six to nine vias in
!i the same pad.

## <a id="we-planes-joinbeside"></a>Two pins of a plane net side by side: `planes.joinBeside` (a candidate, on)

A part often has two or three pins of one supply net side by side, and a ball grid has supply balls next to each
other. Among pads that close there is seldom room for a via a pad: one gets a via, and for its neighbour there is no
place left. The neighbour then gets a trace to its plane, to a via or pad of the net elsewhere. Where that trace
cannot be laid either, the pad stayed open, reported as walled in, with a joined pad of its own net right beside it.

With this switch such a pad is joined the way a designer joins it: by a straight stub from pad to pad. This is done
after the routing, when it is known which pads are still open: a pad left without a via, or one whose trace to its
plane could not be laid, looks for a pad of its net on its layer within 1 mm that has a via of its own or that its
plane reaches, and for a via of its net that close. The nearest to which a straight stub keeps every clearance among
all that is routed is taken. This is repeated until no pad is joined any more, so a third pad in a row is joined by
way of the second. A pad that is itself joined by a trace is no pad to join to: its trace may end at the very pad
that asks.

The routing is the same with and without the switch, but for these stubs.

!v On 79 small boards collected from public designs the stubs close four connections on two boards by KiCad's count
!v (25 open to 22 on one, 27 to 26 on the other) and KiCad finds no error at them. No bench board gets a stub.

Done before the routing, it was worse: the stub is then copper in the way of the pad's neighbourhood, and on one
board it cost two thirds of a connection a run over nine perturbed runs.

## <a id="we-planes-stubfits"></a>A stub a step narrower than its pin: `planes.stubFits` (the default)

**The problem.** A pad of a plane net gets a via beside it and a short straight stub to it, as wide as the net's
trace but no wider than the pad. On a part whose pins are as wide as that trace and stand apart by exactly the
clearance (0.3 mm pins at 0.5 mm under a clearance of 0.2 mm), the stub in line with the pin is then exactly as
near to the two pins beside it as the pin itself: 0.200 mm. The routing keeps a safety margin of 0.001 mm on every
clearance, so that stub was refused, every other stub crosses a neighbour, and the pin got no via at all, with room
for one on every side. It was then left to a trace to another pad of its net, which takes room and is not always
found.

**What it does.** A pad that finds no place with the full stub is tried once more with the stub narrower by twice
what the copper beside the pad stands too near, rounded down to 0.005 mm: 0.295 mm for the pins above. Only where
the board's least track width is known and allows it. A pad that has a place with the full stub keeps it.

**What it did.** On the 79 small boards of the test collection six pins on three boards get their via by it. Over
nine perturbed runs of each of the three: one the same in every run; one with 2 connections more open in 7 of 9
(its ground pin, open before, is joined, and the via, in line with the pin in a row at 0.4 mm, stands in the way
out of the pins beside it: three signal connections there are lost); and on the third the differential pair,
given up before, is laid as a pair and shuts in pads beside it (2 more open in 9 of 9).

!w A via in line with its pin, in a row whose pitch is finer than the via, stands in the straight way out of the
!w pins on both sides. This switch does not mend that; it only no longer hides it behind a pin without a via.

`-Dwe.planes.stubFits=false` is the earlier way.

## <a id="we-planes-offpads"></a>A plane via kept off the pad's neighbours: `planes.offPads` (a trial, off)

A pad of a plane net that its plane does not reach gets a via beside it, at the nearest place a via may stand. The
copper of the pad's own net is not in a via's way, so between pads of one net at a fine pitch the nearest place is
often **on the next pad**: at a row of ground pins 0.5 mm apart the place diagonally off the end of one pin, 0.05 mm
from it, lies on its neighbour. A via on a pad is legal only where it is filled and capped, and the router
[warns of each](../drawing/index.md#we-tidy) that the last pass could not move off again.

With `-Dwe.planes.offPads=true` the places are tried in two rounds: first only those that are 0.05 mm clear of every
other pad of the net on that side of the board, nearest first; and only if none of them will do, the others. No pad
loses its via by it: a via goes onto a pad where that is the only place. A pad more than three vias across is not
kept clear of: that is a part's thermal pad, which is joined by a via in it, often the via of the pin beside it standing
in its edge.

!i Tried on 2026-12-18. Placing the vias alone, before anything is routed: the mainboard has 72 vias on a pad of their
!i net without the switch and 28 with it (those left are at capacitors under its large array, whose pads cover the
!i place of a ball's via, and three more), for 8 vias more of 924. On the bench seven boards route the same; ulx3s has
!i 2 vias on a pad at the end where it had 11, with 3 vias more; km11g-small has none where it had 1, with 18 vias and
!i 3 % of trace more in that one run. Over runs with their input stirred km11g-small is routed in full with and without
!i it (6 vias more) and ulx3s leaves as many open; a set of 109 small boards passes the same, board by board.
!i 
!i On the mainboard the [pairs laid first](../routing/index.md#we-pairs-alone) come out one pair short with it, and
!i the run stops there. No via stands in that pair's way: the laying of the pairs is chosen among eight variants by a
!i narrow margin, and a plane via moved anywhere on the board is enough to change the choice.
!i [`pairs.takeBack`](../routing/index.md#we-pairs-takeback) mends that: with the two together all nine pairs are laid.
!i 
!i **It stays off (2026-12-19).** The whole mainboard with the two, three runs: 17, 17 and 15 connections open where
!i the same runs without have 11, 11 and 12, for 16 or 17 vias left on a pad at the end where 21. Fewer vias start on a
!i pad (26 where 68), but the last pass, which moves most of them off without it, then finds little to move. ulx3s
!i whole, five runs: 23 connections open in all with it and without, 13 or 14 vias left on a pad where 14 or 15.

## <a id="we-planes-spoketraces"></a>Traces into the fill for a pad short of spokes: `planes.spokeTraces` (the default)

A pad of a zone's net is joined to the fill by a thermal relief: a gap round the pad and spokes across it. KiCad
lays a spoke only where it reaches copper of the fill, and where the routing's traces and vias take the room round a
pad, fewer spokes reach it than the zone asks for (two, by default). KiCad's check then reports the pad as a
*starved thermal*: an error, which a designer has to clear by hand. ulx3s has 34 to 48 of them a run, mostly
capacitors and connector pins on the outer layers. KiCad counts a track of the pad's net that runs from the pad
into the fill as a spoke too, so a short trace mends one.

By default (since 2026-12-22; `-Dwe.planes.spokeTraces=false` turns it off), as the last thing done to a result (after the [last pass](../drawing/index.md#we-tidy)),
the router estimates each zone's fill and its spokes the way KiCad makes them, and finds the pads with at least one
spoke and fewer than two. Each gets a straight trace of its net, as wide as the net's traces, from the pad's middle
into the fill, on each layer where it is short of spokes, one for each spoke it lacks:

- one of 24 directions, ending 0.1 mm inside the fill at most 1.5 mm beyond the pad's edge; first the ways whose end
  then lies at least 0.05 mm inside the fill every way (where it lies near the fill's edge from the side, KiCad's fill
  may end a little sooner and the trace not count), the shortest first, then the others;
- across at least 0.1 mm of the gap, so that it adds copper and does not run along a spoke the pad has;
- into a piece of fill of at least 1 mm^2^ (a smaller piece in the estimate may not be in KiCad's fill: KiCad takes away a
  piece in which no trace of the net ends and no via of it stands);
- clear of every other net's copper, holes and the board's edge by the router's own check, its safety margin and the
  vias' hole clearance included;
- two traces of one pad at least 40 degrees apart, and at least 25 degrees from a trace the pad has already (closer,
  the copper between them is a sliver to KiCad).

Nothing else of the routing changes. The estimate follows KiCad where it matters here:

- a spoke is laid where its end lands in the fill or in another pad's spoke (a row of pads closer together than
  their gaps is joined spoke to spoke);
- the spokes go at the angle the pad gives in the board file, or KiCad's default: 45 degrees for a round pad,
  along the sides for any other;
- a spoke goes only a little way into its pad, so two spokes of a pad are not joined through it;
- a spoke into a piece of fill that joins nothing but the pad itself counts only when the pad has no other spoke;
- a trace of the net from the pad into the fill counts as a spoke, when the spokes fall short;
- the fill keeps off another net's via as far as its hole asks (the board's hole clearance from the drill's wall,
  where that is more than the clearance from the via's ring);
- a rule area that keeps the fill out is left empty.

It does not read a rule that asks for another number of spokes.

![Before and after on ulx3s (seed 3, B.Cu): pad 2 of C5, ground, has one spoke up into the fill and a trace to its via; the switch adds a trace up and to the right into the fill. Green the fill, blue the ground pads, orange ground's traces and vias, purple other nets.](sw-spoketraces.png)

!i Tried on 2026-12-21 and 22 on ulx3s, Glasgow and CPArti. On ulx3s the estimate names 83 % of the pads KiCad reports, on Glasgow
!i 95 %; some of the pads it names did not need a trace. Every trace given to a pad that KiCad reported mended it, and
!i none made another pad starved. ulx3s, five runs routed whole with the switch: KiCad's starved thermals 34, 43, 43,
!i 48, 38 to 9, 10, 9, 15, 8, every other count the same, and the same routing and traces as when the traces are added
!i to the finished runs. Glasgow, the traces added to three finished runs: 109, 99, 99 to 52, 50, 61; three runs routed whole: 82, 100, 97 to 43, 57, 52,
!i the routing to the nanometre that of the same seeds without it, with only the traces added;
!i most of the rest are capacitors under the ball grids, where the routing's own copper leaves no room. No trace laid
!i gave a sliver, a dangling track or a clearance error. CPArti, the traces added to five finished runs: 51, 54, 50,
!i 45, 47 to 25, 27, 29, 25, 26, every trace counted. It takes about 5 s on ulx3s, 8 s on CPArti, 20 s on Glasgow.

## More vias where a main path enters a plane: `planes.mainVias`

One via carries about what a trace as wide as itself does. Where a wide trace changes layer the router puts more vias
beside the one it has, while it draws the board. At that moment the ends of the wide traces are still narrow, so
where one goes down to its plane there is often no copper to put them in: a regulator's whole output, or the
feed of the board's fuse, went into the plane by a single via.

By default (since 2026-12-25; `-Dwe.planes.mainVias=false` turns it off) they are asked for again when the board is finished and
[the ends are wide](../widths/index.md#we-widen):

- as many as the trace's width asks (a 2 mm trace with vias of 0.8 mm: three), four at most;
- at least two where all of a net's current goes into the plane: at a fuse, a coil, a bead or a resistor under 100 ohm, also
  where the trace is no wider than its via;
- none more on a branch to parts that draw little (a resistor of 100 ohm or more, a capacitor under 4.7 uF, a test point)
  or to one ball of a BGA;
- beside the via or further on along the trace, which has its plane under it there too; never closer than 0.1 mm to a
  pad of the net, so that solder does not run off into it.

Nothing moves. Where there is no room the path keeps what it has, and [the report and the notes warn of the
place](../../using/index.md#fewer-vias-than-a-wide-trace-asks), with what is in the way. A via that breaks a rule or parts another net's plane is
taken out again.

On six finished mainboards 17 main paths went into a plane by one via; with it one does, where there is no room. 20 to 26
vias more a board, no error in KiCad and no more open, the ground plane in one piece.

## <a id="we-planes-stubs"></a>Plane vias laid when the signals are routed: `planes.stubs` (a trial, off)

A pad of a plane net that its plane does not reach needs a via down to the plane. By default those vias are
placed before anything is routed: each pad finds the place nearest to it on the empty board, and the vias then
stand as pads of the board that every trace goes round and nothing can ask to move. With `--fanout-last` they
are placed when the board is drawn, among copper that does not move either.

!i The mainboard routed with `--fanout-last` (two seeds, 2026-12-09) shows what the vias placed first cost the
!i signals: the best of eight variants left 2 and 4 signal connections open against 17 and 16 with the vias
!i first, the median variant 17 and 10 against 27 and 22. But 157 and 161 pads of plane nets then found no room
!i for a via among the drawn traces.

The trial is the middle. With `--fanout-last -Dwe.planes.stubs=true` no plane via stands while the signals
route. When a variant has routed and drawn clean:

1. Each pad without its plane gets a connection of its own: a search from the pad through gaps with room, as
   far as `planes.stubs.reach` lets it; of the points it reached where a via may stand, those inside a plane of
   the net are tried, the cheapest first (`planes.stubs.tries`). The via is put in the routing as a routed
   via is, with one trace from the pad to it.
2. The board is drawn with them. The traces beside a new via are drawn where the gaps leave them room, so they
   move aside as they do for a routed via.
3. A stub whose drawing breaks a rule is taken out and its place barred, and the pads are tried again, for
   `planes.stubs.rounds` rounds; then the pad is given up. Where the traces a stub pushed aside break a rule
   between themselves, the check does not say which stub it was, and the place may be far from the via (a
   trace that goes round a via lies differently all along): it is laid to every stub whose via stands within
   `planes.stubs.near` millimetres times the round of one of those traces. They are tried at another place
   in the first round and given up from the second. If the drawing is still not clean eight rounds after
   `planes.stubs.rounds`, no stub is kept.

A pad that has no place for a via on the empty board (no copper of its plane near it, mostly) will have none
later: it gets a trace to copper of its net, routed with the signals, as it does by default. The pads that get
no stub are left to the vias placed after the drawing. A stub is no connection of the board: the counts of
routed and open leave them out, and the result says how many pads were joined this way.

On a part of the mainboard (the nine pairs' nets, 1011 pads of plane nets without their plane) 720 to 730 pads
get their stub, the vias placed after the drawing serve 145 more, 16 are joined by a trace, and 3 pads stay
without their plane where the default leaves none: a trace runs where their via would stand, and the trial
does not take a trace out for a via. A round of stubs draws with 4 to 14 violations and the second or third
round is clean.

!w On the whole mainboard (one seed, 2026-12-10) the trial routes the signals better and the board worse: 6
!w connections open in signal nets against 18 at the defaults, but 81 plane pads left without a via (56
!w connections open in plane nets) where the defaults leave none, and three times the time. It is not a gain
!w as it stands. It places more vias than the default (every pad its own, where the vias placed first let pads
!w share one).

