---
menu:
  title: Routing
  sort: 40
---
# Routing: the search, the negotiation and the settle

[All switches](../index.md)

Each variant of the race routes the whole board in four phases ([how the router routes](../../routing-explained/index.md), section 9): candidates
and selection, commit, negotiate (over-full gates priced up round by round, their wires ripped and searched
again), settle (no gate over capacity, then refine, fill, untangle, unvia, replan, rescue). Most switches here
are experiments of to-do item T1, results that jump between runs: all measured, none kept. They are listed so
that a later change can be measured against them again.

| Switch | Default | Status | What it does |
|---|---|---|---|
| <a id="we-neg-stall"></a>`we.neg.stall` | 8 | default | The main negotiation stops after this many rounds without a better state. 40, with `t1.cap=1000`: PocketBeagle settled a quarter fewer open, the mainboard no gain and 2.5 to 4 times slower. `plan.Ripup`. |
| <a id="we-neg-longfirst"></a>`we.neg.longFirst` | off | out | The main negotiation reroutes the longer connections first. PocketBeagle 172 open over three seeds against 153. |
| `we.ripup.viaOwners` | on | default | A via in the way of an open connection gives way with every connection routed through it; before, with one of them, and the via stayed ([see below](#we-ripup-viaowners)). |
| `we.holesApart` | on | default | A via's hole keeps the hole-to-hole distance from the holes of other nets' vias, where their rings are so narrow that the copper's clearance does not ([see below](#we-holesapart)). |
| `we.holesMoved` | on | default | A routed via that is moved keeps its hole from the other routed vias' holes as a new via does ([see below](#we-holesmoved)). |
| `we.ownClearance` | on | default | Where a net's via may stand goes by the net's own clearance, and the distance to the board's edge by what the project asks, not by the largest clearance of any net class ([see below](#we-ownclearance)). |
| `we.ownClearance.vias` | on | default | Two routed vias keep the clearance their two nets ask, not the largest of any net class ([see below](#we-ownclearance)). |
| `we.viaPoints.exact` | on | default | The search is offered a place for a via only where a via may stand: a point near other copper is judged itself, not by the 0.25 mm cell it lies in ([see below](#we-viapoints-exact)). |
| `we.gateOnce` | on | default | A search takes no way that crosses one gap twice: such a way cannot be laid, and the search ended with nothing for it. `=hard` keeps that to the searches that lay a route to stay, `=false` goes back ([see below](#we-gateonce)). |
| `we.neg.onePlan` | on | default | In the negotiation a connection gets one plan a round; when a via of it does not fit, the connection waits and takes its next plan in the next round ([see below](#we-neg-oneplan)). |
| <a id="we-t9-ownvias"></a>`we.t9.ownVias` | on | default | A plan's new vias keep the hole-to-hole distance between each other (a route went down and up again with its two vias 0.176 mm apart, the holes overlapping). `plan.Context`. |
| `we.pairs` | on | default | Differential pairs are routed as pairs: each pair as one wide trace, laid afterwards as its two traces at the gap. See below. |
| <a id="we-pairs-loose"></a>`we.pairs.loose` | off | knob | With `pairs`: a pair that cannot be routed as one (its pads not side by side at both ends) is routed as two nets by themselves instead of being left open. |
| `we.pairs.short` | 5 | default | With `pairs`: a pair that cannot be laid as one, all of whose pads lie within this many mm of each other, is routed as two loose nets with a warning instead of being left open (0: never). See below. |
| `we.pairs.alone` | on | candidate | With `pairs`: the pairs are laid first, alone on the board, and kept; the rest is routed round them ([see below](#we-pairs-alone)). Off, the pairs are routed among the other nets. |
| `we.pairs.stop` | on | candidate | With `pairs.alone`: a pair that cannot be laid stops the run after the pairs, saying which, where and why ([see below](#we-pairs-stop)). |
| <a id="we-pairs-only"></a>`we.pairs.only` | off | tool | With `pairs.alone`: the run ends after the pairs are laid, its SES the laid pairs alone, to compare ways of laying them in minutes. |
| `we.pairs.others` | 10 | default | With `pairs.alone` (0: off): while the pairs are laid, a gate costs this many median pad pitches for each straight line of the other nets that crosses it on a layer both ends of the line are on ([see below](#we-pairs-others)). |
| <a id="we-pairs-leftloose"></a>`we.pairs.leftLoose` | off | out | Taken out on 2026-12-17: no gain on whole boards. It was: with `pairs.alone`, a pair left out of the laying (its ends too far apart, more than two) was routed as two loose nets while the pairs were laid, so that they left it a way. On three seeds the FPGA board with 29 pairs ended with 13, 20 and 23 connections open in KiCad against 15, 22 and 13 without it, ulx3s with 7, 5 and 7 against 6, 7 and 6. |
| `we.pairs.channel` | on | default | With `pairs`: a pair whose pads stand in the far row of a two-row connector starts under the near row, by a via pair in the channel beside its pads ([see below](#we-pairs-channel)). |
| `we.pairs.rowsTwoByTwo` | on | default | With `pairs.channel`: a part that is several two-row connectors in one footprint counts as those connectors ([see below](#we-pairs-rowstwobytwo)). |
| `we.pairs.channelVias` | on | default | With `pairs`: a pair in the far row of a two-row connector gets its two vias between the rows, and the short traces from them to its pads, before anything else is placed there ([see below](#we-pairs-channelvias)). |
| `we.pairs.outward` | on | default | With `pairs`: where a pair's two ways tie, an end that would face into its own part goes last, and a port may stand behind the other end's start where nothing else serves ([see below](#we-pairs-outward)). |
| `we.pairs.portLeads` | on | default | With `pairs`: the port of an end with more pads of its nets is placed where its leads to those pads are shortest and do not cross ([see below](#we-pairs-outward)). |
| `we.pairs.leadsFree` | on | default | With `pairs.others`: the leads from a pair's port to its pads do not pay for the other nets' lines they cross ([see below](#we-pairs-leadsfree)). |
| `we.pairs.leadsWide` | on | default | With `pairs.neckNeeded`: the single traces from a pair's port to its pads take a rule area's narrow width only at a part where the pair was given a neck; elsewhere they have the pair's width. |
| `we.pairs.moveVias` | on | default | With `pairs.alone`: a pair not laid because one of the router's own vias to a plane left a gap too narrow is laid again with the vias to the planes kept off that gap ([see below](#we-pairs-movevias)). |
| `we.pairs.takeBack` | off | candidate | With `pairs.neckNeeded`: when a pair is still not laid at the end of the pairs' stage, the necks that laid pairs were given for another pair's sake are taken back and the pairs laid once more; that laying is kept if it lays more pairs ([see below](#we-pairs-takeback)). |
| `we.pairs.shorten` | off | candidate | With `pairs.alone`: a pair that came out far longer than the way between its ends is laid once more, with the pairs that stand in its short way, at a lower `pairs.others`; kept if it gains by length and lines crossed ([see below](#we-pairs-shorten)). |
| `we.pairs.cleanup` | on | default | With `pairs.neckNeeded`: once the pairs are laid, each pair that was given a neck is laid once more by itself without it, the others standing; kept if it is laid so and is no worse ([see below](#we-pairs-cleanup)). |
| `we.pairs.cleanup.slack` | 10 | knob | With `pairs.cleanup`: by how many mm a pair may come out worse with less neck and be kept so. A large figure leaves a neck only where the pair cannot be laid without it. |
| `we.pairs.neckPitch` | on | default | A pair's trace is narrow in a neck's area only where the pair has its narrow pitch, so both traces are narrow over the same stretch ([see below](#we-pairs-neckpitch)). |
| `we.pairs.branches` | `shut` | default | With `pairs.alone`: the traces that join a pair's further pads at an end stay as they were laid with the pair, but are routed with the rest of the board where the laid pairs shut a pad in and none is without them; `=true`: they always stay; `=false`: they never do ([see below](#we-pairs-branches)). |
| `we.pairs.leaveWays` | on | default | With `pairs.alone`: a ball of another net that the laid pairs shut in has the place of its way out kept free, and the pairs are laid again round it ([see below](#we-pairs-leaveways)). |
| `we.pairs.leaveWays.slack` | 10.0 | knob | mm by which the longer net of a pair may come out longer where the pairs are laid again to free a pad; 0: no such limit ([see below](#we-pairs-leaveways-slack)). |
| `we.pairs.leaveWide` | on | default | With `pairs.leaveWays`: a pad of any part that the laid pairs leave too little room for a trace of its own width keeps that much room round it, and the pairs are laid again ([see below](#we-pairs-leavewide)). |
| `we.pairs.leaveWide.loose` | on | default | `pairs.leaveWide` also on a board where another pair is routed as two loose nets; only a pair left out stops it ([see below](#we-pairs-leavewide-loose)). |
| <a id="we-pairs-leavepads"></a>`we.pairs.leavePads` | off | out | Taken out on 2026-12-19: no gain on the whole board. It was: with `pairs.leaveWays`, also a pad of a part that is no ball grid (a pin in a row before a large pad) had a place for a via kept free, when the laid pairs left it none. On Glasgow's pairs laid first the three pins it was made for had their places again; the whole board, three seeds, ended with 13.0 connections open in KiCad on average against 10.3 with `pairs.leaveWays` alone. |
| `we.inPadVias` | on | candidate | A pad that no trace can leave on its own layer (the large pad in the middle of a part, its pins all round it) gets a via inside itself before the routing, which stands for the pad. See [below](#we-inpadvias). `plan.InPad`. `=false` to go back. |
| `we.viaInPad` | not said | candidate | A via on a small pad that no trace can leave and no via fits beside (a ball of a fine ball grid): `true` makes them, `false` leaves such pads open, and with neither the router ends before it routes a board that has such pads and names them; `all` gives every small pad one: [below](#we-viainpad) |
| `we.boneOffMiddle` | on | default | A ball of a ball grid that gets no dog-bone, the middle of each gap round it being taken, gets one beside a middle ([see below](#we-boneoffmiddle)). |
| <a id="we-keptnobone"></a>`we.keptNoBone` | off | out | Taken out on 2026-12-19: worse on two boards of three. It was: a ball of an area array whose net is joined already by kept copper (a pair laid first, a locked trace) got no way out and no dog-bone, where it otherwise gets them and has them taken out again at the end (on Glasgow 17 second vias under U8). With `pairs.leaveWays` and `boneOffMiddle` on, the mainboard, five seeds, ended with 13.6 connections open in KiCad on average against 11.6 without it, worse on four seeds and better on none; Glasgow, three seeds, with 9.7 against 7.0; ulx3s, five seeds, with 4.6 either way. |
| <a id="we-pairs-fan"></a>`we.pairs.fan` | on | knob | With `pairs`: an end whose pads are not side by side with a clear way out is fanned in (see below); off, such a pair is left out. |
| <a id="we-pairs-ports"></a>`we.pairs.ports` | on | knob | With `pairs`: an end that no straight way out or fan-in serves, or with more pads of the pair's nets near it, starts at a port (see below); off, such a pair is left out. |
| <a id="we-pairs-portreach"></a>`we.pairs.portReach` | 8 | knob | With `pairs`: mm past an end's pads a port is looked for. |
| <a id="we-pairs-tune"></a>`we.pairs.tune` | on | knob | With `pairs`: the shorter trace of a pair over its skew limit is lengthened by a meander (see below). |
| <a id="we-pairs-tune-high"></a>`we.pairs.tune.high` | 1.0 | knob | With `pairs.tune`: mm, the highest bump of a meander. |
| `we.pairs.tune.low` | on | default | With `pairs.tune`: a meander has low and long bumps, and stands where the two lengths come apart ([see below](#we-pairs-tune-low)). |
| `we.pairs.tune.round` | on | default | With `pairs.tune`: a meander's corners are quarter circles, its tops and turns half circles ([see below](#we-pairs-tune-round)); off: square bumps. |
| `we.pairs.swap` | off | knob | With `pairs`: where it lets a pair's two ends face each other better, P and N change places at a connector's end (a part J, P, X, CN or CON and a number, its two pins near each other). The routing cannot change the netlist: P's trace ends on the connector's N pin, and the pair's report says to swap them there. |
| `we.pairs.startTurn` | -0.5 | knob | With `pairs`: a route that leaves its end within this (a cosine; -0.5 is 120 degrees) of the end's facing and swings back behind the pads more than a pitch beyond them goes round the end, not across it ([see below](#we-pairs-startturn)). |
| `we.pairs.wayOn` | on | default | With `pairs`: a fanned-in pair does not meet at a place shut in by gaps the pair cannot pass ([see below](#we-pairs-wayon)). |
| `we.pairs.turn` | off | candidate | With `pairs`: a trial. Where a fanned-in end's pads stand in the other order than the pair asks there, one lead goes round the other net's pad ([see below](#we-pairs-turn)). |
| `we.pairs.turnSide` | 6 | knob | With `pairs.turn`: how many steps of 0.25 mm to either side of the line out of the middle of the two pads the turned end's place is looked for. |
| `we.pairs.fanExit` | 1.0 | knob | With `pairs`: how far ahead of a fan-in place the way must be free for the wide trace, in its width (was 0.5; at 1.0 mainboard ETH_TRD0 no longer faces the 0.74 mm gap between two pins of the jack's next row). |
| `we.pairs.fanTurn` | on | default | With `pairs`: a fan-in place whose way ahead is not free that far serves too where the pair can turn off at once: half that way ahead free, and to one side the whole of it ([see below](#we-pairs-fanturn)). |
| `we.pairs.check` | on | default | With `pairs`: a pair's copper as it will be drawn is measured against all other copper by the rules where it is (the custom rules, the classes) before the pair is kept; a pair that breaks one is left open and reported. |
| `we.pairs.locals` | on | default | With `pairs`: the nets made for the routing of a pair (its wide net, the leads to its ports) are to the custom rules of the class and name of the net they stand for (mainboard: a pair's leads keep the pairs' 0.2 mm in the U1 escape area, where every other net may come to 0.15). |
| `we.pairs.noTurnBack` | on | default | With `pairs`: a pair's route may not turn by more than 90 degrees at a via (the sharpest turn its two vias are spaced for), judged by the trace pulled taut through the route's gates; the search plans again without that via. |
| `we.pairs.again` | off | candidate | With `pairs`: where pairs routed as one wide net stay open, the board is routed again with those pairs as two loose nets each, and the routing with the fewest connections open is kept. |
| <a id="we-pairs-again-passes"></a>`we.pairs.again.passes` | 2 | knob | With `pairs.again`: at most N further routings ([see below](#we-pairs-again)). |
| `we.pairs.boneFirst` | on (since 2026-12-12) | candidate | With `pairs`: an end of a pair whose balls lie in a ball array, one of them three rings deep or more, starts at a port on a layer below, and both balls get a dog-bone; the lead-ins run from the dog-bones' vias to the port. |
| `we.pairs.viaAhead` | -0.5 (since 2026-12-12; NaN: off) | candidate | With `pairs`: COS (-1 to 1) keeps the search from offering a pair's wide net a via point at which the straight way in from its pad and the straight way on to the goal turn sharper than that cosine, so that fewer plans are made only to be refused by `pairs.noTurnBack`. |
| `we.pairs.faceApart` | off | out | Taken out on 2026-12-09: it changed no routing. It was: with `pairs`, K (in widths across of the pair) keeps a pair's ends from facing another pair's end straight across within K widths, where the other way serves ([see below](#we-pairs-faceapart)). |
| `we.pairs.neck` | off | candidate | With `pairs`: inside a rule area whose custom rules let the pair's traces be narrower or closer together (the mainboard's `NECK_*`), the pair is routed and drawn narrower there ([see below](#we-pairs-neck)). |
| `we.pairs.neckNeeded` | on | candidate | With `pairs.alone` and without `pairs.neck`: a pair that cannot be laid at its full width is laid again, narrowed at one end only, inside that part's pin field, where a rule area lets it; pairs in its way there too ([see below](#we-pairs-neckneeded)). |
| `we.pairs.turnNeeded` | on | candidate | With `pairs.alone` and without `pairs.turn`: a pair that cannot be laid is laid again with a lead turned round the other net's pad at a fanned-in end; so on until no pair left open was laid without the turn ([see below](#we-pairs-turnneeded)). |
| `we.pairs.waysFirst` | off | out | Taken out on 2026-12-13: Glasgow's stage 1 laid 20 of the 29 pairs with it, in both its forms, against 22 without, and took twice as long. It was: with `pairs.alone`, the ways out and dog-bones of the area arrays are laid on the whole board first, and the pairs laid first leave the other nets' ones their room ([see below](#we-pairs-waysfirst)). |
| `we.pairs.wrap` | on | default | With `pairs`: where a pair turns at a via, the side on the outside of the turn, which passes the other net's via, is bent round that via at the clearance. |
| `we.pairs.joinNear` | on | default | With `pairs`: a port's lead left open whose two ends lie at most 1 mm apart is joined by a straight piece where that keeps the clearance (see below). |
| `we.pairs.keepExits` | on | default | With `pairs`: the vias to the planes, placed on the empty board, keep out of the way the pair's trace leaves each end (its width, as far as its width), else no trace could leave a fanned end among ground pins. |
| <a id="we-pairs-first"></a>`we.pairs.first` | off | candidate | With `pairs`: a pair's connection is placed and routed again before those of single nets; one run of the whole mainboard laid fewer pairs with it (4 of 9, 7 without). |
| `we.pairs.trimVia` | on | default | With `pairs`: where a piece of the pair starts or ends at a via, its line is taken straight from the via's centre to its first point outside the via before the two traces are offset from it. |
| `we.pairs.viaEnd` | on | default | With `pairs`: a trace of the pair that would run past its own via and come back to it is cut at the via's ring and goes from there straight to the centre. |
| <a id="we-pairs-debug"></a>`we.pairs.debug` | off | tool | With `pairs`: where a pair's two traces could not be laid, where and how much of a trace left the room of the wide one. |
| `we.replan.more` | 0 | knob | N > 0: a connection the settle plans again may take N more vias than it has, each only where it saves `replan.worth` pitches of trace; one without a via that is over 1.25 times its straight line is planned again too. See below. |
| <a id="we-replan-worth"></a>`we.replan.worth` | 30 | knob | With `replan.more`: what each added via must save, in pitches of trace. At 0 a board with no need of vias gets dozens, each for a millimetre or two (ALU 2 -> 55 vias for 8 % less copper). |
| `we.viaPitches` | 46 | default | A via costs N median pad pitches of trace in every search; 0: 170 pitches, the price before 2026-12-07. See below. |
| <a id="we-viapitches-late"></a>`we.viaPitches.late` | 0 | out | Taken out on 2026-12-08: it no longer gained anywhere. It was: K > 0, with `viaPitches`: the dear via (170 pitches) for the first routes and the first K rounds of the negotiation (or all of it, when it ends sooner), the cheap one for everything after. See below. |
| `we.layerDir` | 0 | out | K > 0: each routed layer gets a direction (across or up and down, alternating, or as `we.layerDir.layers` names them), and a millimetre a search moves across it costs K more. See below. |
| <a id="we-layerdir-layers"></a>`we.layerDir.layers` | (alternate) | knob | With `layerDir`: `F.Cu:h,B.Cu:v`; h across, v up and down, - none. |
| <a id="we-t9-settlelegal"></a>`we.t9.settleLegal` | `rip` | out | `try`: before the settle rips an over-full gate's wires, each is tried elsewhere with room on every gate. Finds little to do (PocketBeagle 201 against 188). The repair does it instead ([`t9.repLegal`](../drawing/index.md)). |
| <a id="we-t1-cap"></a>`we.t1.cap` | 0 | out | The main negotiation's price cap, in crossing penalties (0: as the cost parameters say). At 100: the negotiation ends with fewer open, the end result does not follow. |
| <a id="we-t1-hist"></a>`we.t1.hist` | 0 | out | The main negotiation's history step (0: as the cost parameters say). Tried at 3 times, with `t1.cap`; as above. |
| <a id="we-t1-judge"></a>`we.t1.judge` | 0 | out | N > 0: every N rounds the negotiation's state is judged by legalising it, and the best judged is kept. Worse on three subsets, slower. |
| <a id="we-t1-judgestall"></a>`we.t1.judgeStall` | off | out | With `t1.judge`: the stall counts rounds without a better judged one. |
| <a id="we-t1-ripexcess"></a>`we.t1.ripExcess` | off | out | An over-full gate loses only as many wires as it is over by, not all. Worse on the union subset. |
| <a id="we-t1-blockers"></a>`we.t1.blockers` | 0 | out | When what blocks an open connection is ripped: 0 always, 1 not in the repair's negotiations, 2 only when no gate is over-full. Worse. |
| <a id="we-t1-squeeze"></a>`we.t1.squeeze` | 0 | out | N > 0: a via that squeezes a wire alone on a gate under one trace wide for N rounds has its connection ripped. The bench a little better, the mainboard over three seeds 321 per variant against 317, a quarter slower. |
| <a id="we-t1-viaroom"></a>`we.t1.viaRoom` | 0 | out | N > 0: a via keeps room for N wires from each corner of its triangle. A subset better (29 -> 13), the perturbed bench worse (km11g-big 225 -> 284). `topo.Kernel`. |
| `we.wideNarrow` | 0 | knob | A price in the search for a wide trace in a narrow gate: see [widths](../widths/index.md). |
| `we.planes.dear` | 1 | candidate | A price in the search for a trace on a plane's only layer: see [planes](../planes/index.md). |

The evidence for the `t1` switches: `notes/07-night-2026-11-22.md`, from "The night of 2026-11-23 to 24"; all
of them as one patch in `archive/eval-2026-11-17/t1/night-t1-all.patch`.

## <a id="we-replan-more"></a>A via where it saves a long way round: `replan.more`

![replan.more: two vias in place of a long way round](sw-replan.svg)

The negotiation prices a via above anything an over-full gate ever costs, so that a connection does not change
layer before its own layer is sorted out. The settle's `Ripup.replan` plans connections again afterwards, but
it gave a connection no more vias than it had, and skipped those with none. So a connection that went round a
field of parts on its layer stayed there, where the designers drop to an inner layer and go straight (Glasgow:
48 mm for 23; 24 nets at 1.5 times the designers' length or more). With `replan.more=N` a replanned plan may add
up to N vias, and is kept only if it has less copper, each via counted at its worth plus `replan.worth` pitches.
One run each: km11g-small 220 vias, length ratio 1.079 (was 223, 1.118); ALU 33 vias, 1.088 (2, 1.156). Whether
the trade is wanted is the user's to say. The mainboard's long detours are not for want of a via (69 and 80
traces cross MEM-START-L's straight line), so this reaches few of them.

## <a id="we-layerdir"></a>A direction per layer: `layerDir`

![A trace that crosses a bundle by changing layer, where each layer runs one way](sw-layerdir.svg)

Many designers and routers give each layer a main direction: on one layer the traces run across, on the next
up and down, and a trace that must go both ways changes layer at the corner. A bundle on one layer then never
blocks a trace on the other, which crosses it at right angles. The mainboard's designers routed it so: of the
trace on F.Cu 57 % runs across and 15 % up and down, on B.Cu 38 % up and down and 7 % across. The router's
traces ran every way on both layers, and a long net that came last met walls on both: MEM-START-L's straight
line is crossed by 69 traces on F.Cu and 80 on B.Cu, and it went round the whole board (597 mm, where the
designers have 213 mm with 5 vias).

The search does not count a via cheaply either: a via costs as much as 170 times the board's median pad pitch
of trace (`viaCost`, below; 110 mm on the mainboard), so that a connection does not change layer before its
own layer is sorted out, and a connection takes at most 4 (`maxVias`). A way of 5 vias, or of one via for
less than 110 mm saved, is never found; a long way round on one layer is cheaper.

With `layerDir=K` each layer that carries traces gets a direction, and a step of a search on it pays K times
its move across that direction on top of its length: a trace on an across layer that runs up and down for 10
mm pays for 10 + 10 K. The directions alternate over the routed layers in board order, the first across
(the mainboard: F.Cu across, B.Cu up and down, as its designers have it), or as `layerDir.layers` names them.
A layer named `-` has none.

On the mainboard (seed 0, 2026-12-05) directions at K = 1 made the copper tidier (B.Cu 31 % up and down, 6 %
less trace, 3 traces wound round something against 14) but left more open: 320 open a variant against 246, and
276 with a via at 30 mm. The search pays for every turn. Off; a smaller K is untried.

## <a id="we-viapitches"></a>The price of a via: `viaPitches`

![A route that changes layer twice against one that goes round on its layer](sw-viapitches.svg)

!v Since 2026-12-07 a via costs 46 median pad pitches by default; `-Dwe.viaPitches=0` gives the 170 pitches
!v described first below, the price before.

At 170 median pad pitches a via was priced so that a connection stays on its layer while the negotiation sorts
that layer out (`viaCost`, below). But every search pays it, the first and the last: on the mainboard a via
counts as 110 mm of trace, so any way round on one layer up to that much longer wins, on every net. The board
fills both layers with long one-layer traces that run every way, and the nets that come late find walls on
both.

`-Dwe.viaPitches=N` prices a via at N pitches of the board's median pad pitch instead, so that it scales with
the board. On the mainboard `--cost viaCost=30` (30 mm, 46 pitches) over three seeds, against the defaults of
the time:

| | Without | A via at 30 mm |
|---|---|---|
| Open, the eight variants summed (seeds 0, 1, 2) | 246, 240, 248 | **227, 217, 203** |
| The worst variant of the 24 | 47 open | 35 open |
| KiCad's open connections (mean) | 25.0 | 23.0 |
| Vias | 1904 | 1932 (+1.5 %) |
| Trace length | 32118 mm | 31948 mm |
| Traces more than twice their straight line | 47.7 | 40.0 |

3.6 fewer open a variant, 2.45 standard errors. The night of 2026-12-05 to 06, at 46 pitches against the
defaults of that evening:

| | Without | 46 pitches |
|---|---|---|
| Mainboard seed 0: open (eight variants summed), KiCad open | 236, 20 | **216, 18** |
| Mainboard seed 1 | 287, 28 | **195, 16** |
| Glasgow | 269, KiCad 25 | **247, KiCad 19** |
| CPArti | 549, KiCad 61 | 556, KiCad 61 |
| ulx3s | 494 of 494, KiCad 2 | 488 of 488, KiCad 1 |
| PCBWorld, 108 boards | 108 clean | 108 clean |

On the perturbed bench 30, 46 and 70 pitches all save copper (2 to 9 % on most boards), and km11g-big completes
in 14 of 40 variants against 3 of 64. **blinkSP1 loses at every price**: 8 of 64 variants complete against 14
of 40, and one run of nine leaves a connection open. Its negotiation reaches a round with nothing open in
nearly every variant, but with the cheap via it stalls sooner (19.5 rounds against 23.4), and the round it
keeps holds 2.3 open connections a variant against 1.1: connections change layer in the first rounds, before
the layers are sorted out, which is what the dear via was for.

**`viaPitches.late=K`** keeps the dear via for the first routes and the first K rounds of the main negotiation,
then makes it cheap. A negotiation that ends before round K makes it cheap at its end, so that every step after
the negotiation searches with the cheap via, whichever round the variant got to, and the steps that follow the
race on the result it kept do so too. (Until 2026-12-06 a variant that ended before round K kept the dear via
to its end, and the steps after the race always had it; the figures below were measured so.) On blinkSP1 at 46 pitches, K = 8 gives 12 of 36 variants complete and 1.17 open a variant
at the end (the dear via: 14 of 40 and 1.10), every run complete; K = 4: 10 of 60 and 1.53. Under the default of 46 it
lost its reason: the mainboard was undecided against the plain 46, Glasgow and blinkSP1 came out worse, and it
was **taken out on 2026-12-08** (the user).

## <a id="we-holesapart"></a>Holes apart where the rings are narrow: `holesApart`

Two vias of different nets keep the clearance between their copper. With rings of ordinary width that
keeps their holes apart as well. With narrow rings it does not: a via of 0.3 mm with a hole of 0.2 has a
ring of 0.05, and two of them at a clearance of 0.1 stand with their holes 0.2 mm apart, where a
hole-to-hole rule of 0.25 asks their centres 0.45 mm apart and not 0.4.

With `holesApart` (on) a via may not stand where its hole would be nearer than the hole-to-hole rule to
the hole of a via that is on the board already (a dog-bone's, a plane via, a routed one of another net).
The rule is applied only between via sizes for which the holes ask more than the copper does; a board
whose vias all have wider rings is routed exactly as before (the nine bench boards give the same result
byte for byte).

It was found on Glasgow routed with the via its designers used, 0.3 / 0.2 mm under a hole-to-hole rule of
0.25: a routed via stood 0.443 mm from a plane via, their holes 0.243 apart. `-Dwe.holesApart=false`
gives the old behaviour.

Since 2026-12-23 the vias that are kept from the start count too: those of the pairs laid first, and locked vias
of the board. Their holes were not looked at before, and a plane via stood with its hole 0.230 mm from a pair's.
The router's own plane vias and dog-bones keep from them whatever this switch says.

<a id="we-holesmoved"></a>**`holesMoved` (on): a via moved keeps its hole apart too.** A new via is placed by
the rule above, but the routing also moves vias that stand (to give a trace room, to set a pair's vias for its
turn), and that move kept only the copper apart: the two radii, the widest clearance and 0.02 mm. For two of
Glasgow's pairs, whose vias are a wide via each, that let the centres come to 0.891 mm where the holes ask 0.912:
Z3_P's via and Z1_N's in the channel of the connector J6, their holes 0.23 mm apart where 0.25 is asked
(2026-12-13). With `holesMoved` a move is refused where a new via would be. On a board whose vias have rings wide
enough the routing is the same byte for byte. `-Dwe.holesMoved=false` gives the old behaviour.

Since 2026-12-23 the step that slides a via along to straighten its traces looks at the holes as well when it
decides whether the via must go back; it had looked at the copper only (two of Glasgow's holes 0.239 mm apart).

## <a id="we-viapoints-exact"></a>A place for a via judged where it is: `viaPoints.exact`

Where a via may stand is an area: the free room of every layer, drawn in by the via's radius and clearance, less the
areas that forbid vias and the room round other vias' holes. The search does not ask that area for every point it
considers. It has a grid of 0.25 mm over the board, each cell marked by what its middle is, and takes a point as its
cell says. When a plan is laid on the board, the via's place is asked exactly.

Between the pads of a fine array the two disagree. A cell whose middle is free can lie half under a pad's clearance, and
a point in that half is offered to the search, chosen because it is the shortest way, and refused when the plan is laid.
The point is then struck out and the search runs again, to choose the next point of the same cell. The other way round, a
cell whose middle is not free can hold the only place between four balls where a via fits, and that place is never
offered.

!w With the switch off, a connection can stay open with "no via may stand there" although a place for its via exists.

With `viaPoints.exact` the cells are of two kinds. A cell that no edge of the area passes through is free or not as a
whole, and is taken by its middle as before. A cell that an edge passes through keeps the pieces of edge that lie in it,
and a point of it is judged itself: it is on the same side as the middle unless the straight line between the two crosses
those pieces an odd number of times. The answer is the one that laying the plan gives, so a point that is offered is not
refused for this reason, and a place in a cell with a blocked middle is found. The cost is a few comparisons for the
points of the cells at the edges; the cells in the open, which are most, cost what they did.

It was made for the bench's ulx3s, where two supply balls deep in the array stayed open because every plan of theirs went
to a place where no via may stand. It is judged together with [`ownClearance`](#we-ownclearance).

## <a id="we-inpadvias"></a>A via inside a pad no trace can leave: `inPadVias` (a candidate, on)

The large pad in the middle of a part, the exposed pad of a QFN, has the part's pins all round it. The pins stand
closer together than a trace with its clearances is wide, so the pad and the room between it and the pins are a
pocket: a trace from the pad ends there, and a via does not fit in the pocket beside the pad. Where the pad's net has
a plane, the pad gets its via from the fan-out ([`planes.inPad`](../planes/index.md#we-planes-inpad)). Where the net is
routed by traces, every connection of the pad stayed open, reported as walled in or as a pad that cannot be reached.

A designer joins such a pad by a via in the pad itself. With this switch the router does too, before anything is
routed, the way a ball of a ball grid gets its via: the via stands for the pad in its net's connections, so the
routing starts from it on any layer, and it is left off again when no trace ends on it. A pad gets one only where all
of this holds:

- it is a pad of a routed net on one layer, and the whole via fits inside it;
- it is more than three via diameters across, or it lies in the middle of its part (inside the box of at least four
  of the part's other pads);
- no trace can leave it: the part of its layer that a trace of its net reaches from the pad, past the pads of other
  nets with the clearance and half the trace's width round each, ends within 3 mm of the pad;
- that pocket holds no other pad of its net. A trace on the pad's own layer cannot end on a via that lies inside
  the pad, so such a neighbour would lose its way to it.

The log names each: `a via inside U1-49 (no trace can leave it between the part's pins)`.

!i Found on 2027-01-01 on four small boards of other designers with a ground pad of this kind on a net without a
!i plane. Each left one to three connections open at that pad; with the switch all four are complete, by the router's
!i count and by KiCad's. On each the designer had put a via in the same pad. None of the twelve bench boards has such
!i a pad, so they route as before.


## <a id="we-viainpad"></a>A via on a small pad: `viaInPad` (a candidate, not said)

A ball grid of 0.4 or 0.5 mm pitch leaves no room between its balls for a trace with its clearances, and none for a
via beside a ball. A ball in the middle of such a grid can then be joined in one way only: by a via on the ball's own
pad. A designer does this where the board's maker fills and caps such vias, so that the solder of the ball does not
run off into the hole. That costs more and not every maker does it, and nothing in the board's files says whether it
is allowed. So the router does not decide it: **the board's owner says it**, with this switch.

| `-Dwe.viaInPad=` | What the router does |
|---|---|
| not given | a board that has such pads is **not routed**: the run ends before anything is routed, names the pads, and asks which it is to be |
| `true` | each such pad gets a via on its middle before the routing, where a via may stand there; the via stands for the pad in its net's connections, as a dog-bone's via does for its ball |
| `false` | the board is routed without them, and the connections of these pads stay open, reported as walled in |
| `all` | every small pad gets a via on itself before the routing, whether a trace can leave it or not: [see below](#we-viainpad-all) |

!w A via on a pad that a pin is soldered to must be **filled and capped** by the board's maker. Ask for it when you
!w order a board routed with `-Dwe.viaInPad=true`; the report and the notes name every such via.

The run ends at once, and not with the pads reported open after an hour of routing, because nothing the routing does
can change it: such a pad is shut in by the pads round it, which do not move. The message is the run's whole output,
and the exit status is 6:

```
rr: error: 2 pads of this board can be joined only by a via on the pad itself: no trace can leave them between
the pads round them, and no via fits beside them (U1: 2 (U1-B2, U1-D3)). A via on a pad that a pin is soldered to
must be filled and capped by the board's maker. Say which it is to be: -Dwe.viaInPad=true makes these vias;
-Dwe.viaInPad=false routes the board without them, and the connections of these pads stay open. (Or change the
board: a narrower trace or a smaller clearance for these nets in its rules may let a trace through.)
```

The third way is often the right one. Whether a trace can leave a pad is judged by the rules of the pad's own net: a
supply ball whose net class asks 0.2 mm of trace and 0.2 mm of clearance is shut in between balls that a signal's
finer class gets through. Give such a net the finer class, or a rule area under the part, and the pad needs no via.

!v Of 95 boards (the twelve bench boards, four large ones and 79 small ones collected from public designs) three
!v have such pads: two of one design with a 0.4 mm ball grid, and one whose supply balls are of a class too wide to
!v pass between the balls. Routed with the vias, KiCad counts 53, 37 and 18 connections open on them for 58, 39 and
!v 20 without, and no error either way. The other 92 boards are routed as without the switch.

In the KiCad plugin the choice is the setting **Vias on pads**
([the plugin](../../using/kicad-plugin/index.md#when-the-board-needs-vias-on-pads)).

A pad counts where all of this holds:

- it is a pad on one layer, too small for [`inPadVias`](#we-inpadvias) (the whole via does not fit inside it, or it
  is neither large nor in the middle of its part), and no dog-bone, way out or place for a plane via was found for
  it;
- no trace can leave it: the part of its layer that the narrowest trace of its net reaches from the pad (the width
  the router ends a trace with at a pad that small, down to the board's least width), past the pads of other nets
  with their clearance, ends within 3 mm of the pad, and holds no other pad of its net;
- it is the **board's own pads** that shut it in. A pad shut in by what the router placed itself (a neighbour's
  dog-bone via, a way out of the array) does not count: that is the router's to do better, not the board owner's
  to pay for;
- a via on its middle is legal: on the board, clear of the copper and the holes of other nets on every layer. Its
  hole may stand at exactly the distance the rules ask from the pads round it, without the router's margin: the
  place is the pad's own middle, as exact as the pads are, and a ball grid at the very pitch its rules allow is the
  case this is for.

A pad where the last does not hold is not counted and gets no via: it stays open with or without the switch. With
`true` the log names the vias: `2 vias on pads that no trace can leave, to be filled and capped (-Dwe.viaInPad):
U1-B2, U1-D3`, and each is in the notes as a via that stands on a pad.

A plane net's pad in such a place is treated the same, by the fan-out that gives the plane pads their vias
([planes](../planes/index.md)): left without a via and listed for the stop where nothing is said, given a via on its
middle with `true`. There the pocket may hold other pads of the net, since each pad of a plane net needs its own way
to the plane.

### <a id="we-viainpad-all"></a>A via on every small pad: `viaInPad=all`

A maker that fills and caps vias does it for the whole board, so once one via stands on a pad the next costs nothing
more. On a board so full of parts that no via fits anywhere beside a pad, the pads' own places are the only ones there
are, and a designer uses them: on the 7 by 3 mm board this was made for, 43 of the designer's 46 vias stand on a pad.
With `true` the router makes only the vias it cannot do without, lays the other pads' ways out on their own layer, and
those then shut each other in.

With `all`, before any way out is laid, each pad too small to hold a whole via inside gets one on itself where the
rules allow it:

- first the balls of the ball grids, the inner rings before the outer; then the pads of the nets with a plane, each via
  going down to the plane; then the other pads;
- on the pad's middle, or where that is not free as near to it as can be, the via's centre always on the pad;
- by the rules themselves, without the small margin the router adds elsewhere, and with round pads measured as the
  circles they are: the balls of a fine grid stand at exactly the distance the rules ask between two vias.

A via that no trace uses on another layer is left off again when the routing is done.

!v On two boards of one design with a 0.4 mm ball grid, routed whole by its designer with such vias, KiCad counts 10 and 15
!v connections open for 37 and 53 with `true`, and no error.

!w Use it only for a board that is to be made with filled and capped vias. Where there is room beside the pads it
!w gains nothing: on two looser boards it left about as much open as `true`.

## <a id="we-ripup-viaowners"></a>A via gives way with all that pass through it: `ripup.viaOwners`

**The problem.** When the settle finds no room for an open connection, its rescue takes out what stands in the
way, lays the connection, and puts the rest back where it then fits. A via in the way cannot be moved by itself: it
goes when the connection routed through it is taken out. A net with several connections often passes two or three
of them through one via (a signal that branches at the via, a supply that feeds three pins from it). The rescue
held one connection for each via, whichever came last in its list. It took that one out, the via stayed for the
others, the place was as full as before, and the try failed for a reason that was not the board's.

**What it does.** Every connection through the via is taken out with it. The same holds where the rescue looks at
what stands beside a via that did not fit.

**What it did.** Of the 79 small boards of the test collection, a via carries more than one connection at such a
moment on 27, and the result changes on 6. Over nine perturbed runs of each of those six: one board better in 7 of
9 (3 open connections to 2), three the same in every run, one level (251 open over the nine runs against 252).
On the sixth the differential pair, which was given up before and routed as two loose nets, is now laid as a
pair; it shuts in three pads beside it, and four connections more stay open for that.

!i A net's connections through one via are lifted together, so a rescue moves more at once than before and stops
!i sooner at its limit of twelve connections moved.

`-Dwe.ripup.viaOwners=false` is the earlier way.

## <a id="we-gateonce"></a>A way that crosses a gap once: `gateOnce`

A route is kept as the list of gaps it passes, in order, and a gap can be in that list once. The search knew no such
limit. Where a trace ends on a pad, the search could go in through a gap on one side of the trace, round the pad, and out
through the same gap on the trace's other side. That is a real way on the board, but it cannot be kept, so when the
search's cheapest way to its goal was one of these, it ended with no route at all, though a dearer one that can be kept
lay beside it. And a search does not only find a route: what it reached is where the search of the next layer starts its
vias from. The places behind such a turn were reached by a way that cannot be kept, so a plan with a via there was
offered at a price it could not be had for, and came to nothing when it was read back.

!i On the two bench boards that leave connections open, 6 % of what a search reached lay behind such a turn, and
!i 1.5 to 4 % of the finds ended with nothing though a route had been found.

With `gateOnce` a search takes no step through a gap its way already passes. What it reaches can then all be led to,
and it ends with nothing only when there is no way.

It came in two steps. First (2026-12-30) for the searches that keep to the room there is, the kind that lays a route to
stay: the settle, the repairs, the last tries (`=hard` is that step alone). Over the twelve bench boards, each routed
nine times with small changes of its settings, the result was better on 12 runs, the same on 90 and worse on 6, with no
error and every board that routes in full still doing so. Then (2026-12-31) for the searches of the negotiation as
well, which may overfill a gap for a round: there the limit by itself makes the negotiation end with more gaps too
full, and [`neg.onePlan`](#we-neg-oneplan) came with it (`=false` goes back to the search without the limit).

The switch it replaces, [`x.readable`](#we-x-readable), only took the next route that could be kept when the best one
could not; it left the search as it was.

## <a id="we-neg-oneplan"></a>One plan a round: `neg.onePlan`

[`gateOnce`](#we-gateonce) mends every search, those of the negotiation too. In the negotiation that mend by itself
makes things worse. A plan over two layers that is refused, because a via of it does not fit
after all, is followed at once by the next plan, up to eight in a round. With the flaw the search for the next plan
often ended with nothing, and the connection waited a round. With the limit it finds a second and a third plan every
time: those have two to three times the vias of a first one, nine in ten of them are taken out again by the next
round, and the negotiation ends with twice the gaps too full.

`neg.onePlan` says in the open what the flaw did by accident, without what it lost. In the negotiation a
connection gets one plan a round. When that plan is refused, the connection stays open for the round and keeps the via
places that did not fit; in the next round it takes its **next** plan, not the same one again, until it is laid, no
plan is left, or eight plans were refused (then it begins anew). The plans tried in one round elsewhere are so spread
over as many rounds, with the other connections laid between them.

The rule does not hold where there is no crowd to wait for: the pairs laid alone first, and the few rounds of a
design-rule repair. There a connection gets its plans in the round it has, with the mended search (`=false` is without
the rule everywhere).

!i Over the twelve bench boards, each routed nine times with small changes of its settings, the two together are level
!i with the search as it was: the kept result is better on 17 runs, the same on 76 and worse on 15, with no error, and
!i 63 of the 108 runs route in full where 55 did. rp2040-minimal's pair, which was laid with two vias that then did not
!i fit, is laid on one layer in nine runs of nine. The bench takes a tenth more time. On the large test board, five
!i whole runs: level in the connections left open (0.3 more a variant, inside what such runs differ by), 15 open by
!i KiCad's count over the five results where 23 were, and no more work for the routing.

## <a id="we-ownclearance"></a>One strict net class and everyone's vias: `ownClearance`

A net class may ask far more room than the rest of the board: on one of the test boards four nets of a
power-over-Ethernet part ask 1 mm where the others ask 0.13. That holds between those four nets and all other
copper. The router works out beforehand where a via may stand, one map for every net whose via has the same size,
and draws it for the strictest class, so on that board the vias of *all* nets are kept 1 mm from all fixed copper: they may
stand on 68 % of the board where by their own clearances it is 81 %. The strip between a card connector's pins and a
differential pair, wide enough for vias, has no place left for one. The copper's distance to the board's
edge is taken the same way: 1 mm there, where the project asks 0.01.

With `ownClearance` each class has a map of its own, drawn for its own clearance. What a strict net asks still
holds: its copper is that much larger in every map, and its own vias have the map of 1 mm. The edge keeps what the
project asks, and at least the board's ordinary clearance.

Where the board has custom rules the map of each class is drawn from the copper itself, with what the rules ask of a
via of that class and each piece of copper at that place. The free space the traces are routed in cannot say it there:
near an area whose rules let traces be narrower or nearer, the copper is drawn smaller for those traces, and a via drawn
from it came out up to 0.08 mm too near.

<a id="we-ownclearance-vias"></a>**`ownClearance.vias`** does the same between two routed vias: they keep the larger of their two
nets' clearances (or what the hole clearance or a custom rule asks, if that is more), not the largest of any class.
And each via there counts by its own size, not by the largest via of any net (as [`x.viaApart`](#we-x-viaapart) does).

`ownClearance`, `ownClearance.vias` and [`viaPoints.exact`](#we-viapoints-exact) do not act in [the pairs laid
first](#we-pairs-alone). That stage finds a way for the last pair only at its last resort, and any change of the search
there can cost one: with the three, a large board had six of its nine pairs.

On a board whose classes all ask about the same, neither changes much.

Judged together with `viaPoints.exact` on five routings of the mainboard, eight variants each: 596 connections open for
707, KiCad counts 38 for 43 on the five results and finds no error; about 8 % more processor time. On the bench boards
KiCad counts 14 open for 20 on rp2350-pico2-bb48, 6 for 7 on rp2040-devboard, and 9 for 7 on ulx3s, whose cause is being
looked for. All three are on since 2026-12-29.

## <a id="we-pairs"></a>Differential pairs as pairs: `pairs`

!i On by default since 2026-12-16: a board with pairs cannot do without them. `-Dwe.pairs=false` routes
!i each net of a pair by itself, and only reports on it as a pair.

What it did on the boards when it became the default (2026-12-16, seed 0 each, but the mainboard; the next day's
[four switches](#we-pairs-movevias) improved on it):

| Board | Pairs | Laid as pairs | Routed as pairs, against each net by itself |
|---|---|---|---|
| The omnibone mainboard | 9 | all 9, on five seeds | KiCad 14.2 open on average (its baseline has the pairs on) |
| ulx3s, from its KiCad source | 13 | 8; 5 routed as loose nets (two short USB pairs, two at the FPGA's balls, one with three ends) | KiCad 6 open against 2; 21 min against 13.5 |
| An FPGA board with 29 pairs | 29 | 22; the run stops after the pairs (one pair open, Z11) | the pairs alone in 16 min, nothing else routed |
| A small USB board (PCBWorld 0316) | 1 | 1: coupled 97 %, lengths 0.002 mm apart (each net by itself: 1 %, 3.7 mm) | KiCad clean either way; 3 vias against 1 |
| The other bench boards | none | | the same session byte for byte |

A run in which a pair was not laid as asked ends with status 4, also when the pair was routed as two loose
nets and everything else is routed (ulx3s: three such pairs; its two short USB pairs are only a warning); see [when a pair cannot be laid](../../using/pairs/index.md#when-a-pair-cannot-be-laid).

A pair whose two nets each join two pads, the pads of P and N at each end sharing a layer traces are
routed on and at most 3 mm apart, is routed as one net: one trace as wide as
the pair (two traces and the gap), with its own clearance, and vias as wide as two vias side by side. Each end
is a pad of that net: the hull of the two pads and the short way out of them straight ahead, on the side that
keeps P on the left of the way (so P and N are not swapped; the map's edges behind the end are walls). After
the routing the wide trace is laid as the pair: each trace leaves its pad straight out, turns to the pair's
pitch, and follows the wide trace at half the pitch to its side; at a change of layer the wide via becomes two
vias side by side.

Where the two pads of an end are not side by side with a clear way out ahead (a pin between them, as
a connector's ground pin; another pad ahead; more than 1.5 mm apart), the end is **fanned in**
(`pairs.fan`, on): the pair meets at a free place near the pads, at its pitch, and each net reaches it by a
short lead of its own: straight, with one bend, or across to a lane, out along it and across (between the
balls of a grid). Where no place is found at the pair's width, the leads are necked down to the nets' own
width, and where that does not fit either, to the width of the narrower pad less the margin (a connector's
pins as narrow as the gaps between them); a lead's copper on its own pad counts as pad. The end and the way on from it must leave the wide trace room to start. The end's pad is then the two pads, the two leads and the
start of the pair, so a pin between them stays outside it. Which of P and N runs on the left is chosen for
the whole pair, preferring the side that needs fewer fanned ends.

Where neither serves, and where a net of the pair has more than two pads (a protection diode, a termination,
two pins of a part), an end **starts at a port** (`pairs.ports`, on). The two ends are the two places where a
pad of P and the nearest pad of N lie farthest apart; every other pad belongs to the end it is nearer. At a
port end the pair starts at a free place up to 8 mm past those pads (`pairs.portReach`), as a short rectangle at its pitch, with one
clearance behind it a small pad for P and one for N where their traces leave the pair. The routing joins each
net's pads of that end to its port by traces of their own, through vias where need be, as any net; afterwards
each trace of the pair runs on across the clearance to its port. A port is placed once the other end is
made: it faces that end's start, which faces it in turn, with room for the wide trace between; where the
wide trace starts it keeps out of the pin field (the hull of the pads) of its own part. The pairs that need
no port are made first,
and a port keeps out of the room between the ends of a short one (less than 8 mm), and the clearance round
it. An end whose P and N pads are more than 8 mm apart is not an end of a pair. A port is placed before the
ways out of a ball grid are made; where a ball's way out then ends a little beside its port, the routing's
map sees the two as one piece of copper with no passage between them, and that lead stays open. After the
routing such a lead, its ends at most 1 mm apart, is joined by a straight piece where that keeps the
clearance from all other copper and from the pair's other trace (`pairs.joinNear`, on).

**The skew** (`pairs.tune`, on): where the two traces of a pair of two pads a net differ in length by more
than the pair's limit (the fan-in of an end, a bend), the shorter gets a meander on a straight stretch of it:
bumps outward, away from its partner, as many as needed (at most 1 mm high, `pairs.tune.high`; none
lower than 0.1 mm), each as high as makes the two lengths equal. A skew too small for one bump of 0.1 mm (under
0.2 mm) gets one bump of 0.1 mm where what it adds too much stays within the limit (since 2026-12-12: before,
a skew just over the limit was never tuned). A meander goes only where its copper keeps
the clearance from all other copper of the finished routing (traces, teardrops, pads, vias, keepouts, the
board's edge), and off the net's own pads and vias (KiCad measures a trace inside them straight from
their centre, so a bump there would not count); where no stretch has the room, the skew stays and is reported. The pair's line then says
"tuned".

<a id="we-pairs-tune-round"></a>**Round meanders** (`pairs.tune.round`, on, 2026-12-06): a square bump has
sharp corners, which look poor and which a designer would round by hand. Now each of a bump's four corners is a
quarter circle of radius half the legs' pitch (the trace's width and its clearance), so a bump's top and the turn
between two bumps are each a half circle; a bump lower than that pitch gets corners of half its height, a soft
wave. The SES carries no arcs, so a quarter circle is drawn in 8 straight pieces. The arcs cut off length, so the
bumps are made that much higher (solved exactly from the drawn pieces: the skew is as before). On the
mainboard's nine pairs alone, seed 0, round against square: the same 7 pairs laid and tuned, skew 0.00 by KiCad,
no clearance error. `-Dwe.pairs.tune.round=false` gives the square bumps back.

![A meander on MPU_PCIE_CLK_P of the mainboard, round (left) and square (right): the same place, the same length.](sw-meander-round.svg)
![](sw-meander-square.svg)

<a id="we-pairs-tune-low"></a>**Low meanders in their right place** (`pairs.tune.low`, on, 2026-12-31): the bumps
were as few and as high as fit, up to 1 mm, on the first straight stretch with the room; `-Dwe.pairs.tune.low=false` gives those back. In a high bump the trace is
alone, far from its partner, and the pair's impedance rises there; and a meander at the wrong end lets the two
signals run apart over the whole way in between. For fast pairs (PCIe, USB 3) the usual advice is the other way
round, and the router follows it:

- **the shape**: so many bumps that none is higher than about twice the pair's gap, each three trace widths long, and
  as far from each other. Only where these find no room, the same with the legs nearer to each other, then fewer
  and higher ones;
- **the place**: of all places with the room, the one where the two traces run most level: the router reckons at
  every point of the way how much longer the one side is up to there, and takes the place at which the sum of
  those differences is least.

![One pair of the mainboard, its shorter trace orange: before, one bump 0.8 mm high near one end.](sw-meander-high.svg)
![With low meanders: two bumps 0.44 mm high, nearer to the end where the lengths come apart.](sw-meander-low.svg)

On the pairs of four boards, laid alone, every pair as before within its limit, and nothing new in KiCad's check (the
mean over the pairs with a meander; the difference is that of the two lengths up to a point, over the whole way):

| Board | Meanders | Height of a bump, before and with it | Difference along the way |
|---|---|---|---|
| the mainboard | 9 | 0.68, 0.46 mm | 0.93, 0.62 mm |
| a carrier board (HDMI, USB 3, PCIe) | 23 | 0.47, 0.25 mm | 0.49, 0.29 mm |
| an FPGA board with PCIe | 28 | 0.59, 0.30 mm | 0.59, 0.62 mm |
| Glasgow | 24 | 0.64, 0.28 mm | 1.54, 1.55 mm |

On the last two most pairs are short: the longer meander finds its room a little further off, which the better choice
of the place makes up for.

Over five whole mainboards the rest of the board routed as well as before (a connection fewer open in each of the raced
variants on average, which is within what chance does), in the same time, with every pair laid and no error in KiCad's check.

In the negotiation a pair counts for more than a single net: where a gate has more than room for, the
connections of other nets are taken out first. To route a pair's connection before the others as well, in
the first placing, in each round and in the last fill, is a switch (`pairs.first`, off).

Where the route turns sharply at a change of layer, the two vias are set farther apart (up to twice), and
where a side leaves the room the routing kept, it is still laid if it keeps the clearance from all other
copper as routed. A route that turns back at a via cannot be laid as a pair.

Routed among the other nets (`pairs.alone` off; with it on, [the run stops](#we-pairs-stop)), a pair that cannot be laid is left open, both nets, and said why (unless it is short, below): its pads at an end too far apart, no place
near an end (unless `pairs.loose`), its two ends too near to lay a pair between them (where they share no
layer, too near for a pair of vias), the wide route open, or the two traces not fitting where the wide
one turns tighter than half the pitch (round its own end, or back at a via, where P and N would otherwise
cross). After the routing each pair's line
says how it came out, the skew against the limit (0.13 mm where the board gives none, with a warning), and
the share of its length at the gap (coupled) and within five gaps (together).

PCBWorld 0316 (one pair, USB): routed in full, KiCad no error, the pair 97 % at its gap, the two lengths 0.001
mm apart; without it 7 % and 2.48 mm. ulx3s, its 13 pairs alone: 11 laid (the four HDMI pairs fanned in
past the connector's ground pins, two at the FPGA's balls with a necked lead between them, one from a port in
front of the balls, a USB pair of six pads a net from ports at both ends), four of them tuned from skews of
0.6 to 2.1 mm to 0.000, KiCad no error from them (FPDI_CLK, laid from a port in front of the balls at one
stage, is not laid now: its port finds no place); not
laid: one whose diodes at the far end lie 15 mm apart, and two USB pairs 3 mm and 0.4 mm long between a
connector on the front and resistors on the back. The traces of a pair are written at the pair's width (`diff_pair_width`), not the net's.

### <a id="we-pairs-alone"></a>The pairs laid first: `pairs.alone` (on with `pairs`, 2026-12-11)

**What it answers.** Routed among the other nets, the pairs lose: on the whole mainboard 5 to 9 of its 9 were
laid, run by run, and a pair left open is of no use. Laid alone first they all are, and the question becomes
what they cost the rest, which can be measured and worked on.

**What it does.** The run has two stages. Stage 1 routes the pair nets alone: every other net's pads are
copper of no net (the plane nets stay, so the pairs leave room for their vias). A pair laid whole and clean is
kept: its traces and vias become locked copper of its nets, as a DSN's wiring of type fix is, its vias with
what the hole clearance asks of a narrow ring. Its traces are kept a track at a time and at the widths stage 1
laid them at, as KiCad has them: a custom rule for an area (a pair's neck-down at the pins) then holds for the
tracks in the area only, as KiCad checks it, and not for a whole trace that ends there. Stage 2 routes the rest of the board round it, the pairs no
longer pairs. Nothing else of stage 1 is kept: the plane vias and dog-bones are laid again in stage 2. The SES
holds both stages, and each laid pair's line says "laid alone first and kept".

```plantuml title="The two stages, and where a run stops"
start
:Stage 1: the pair nets alone;
if (every pair laid whole and clean?) then (yes)
elseif (a pair tried and not laid,\nand pairs.stop on?) then (yes)
  :STOPPED: the SES holds the laid pairs;
  :exit status 4;
  stop
else (no)
endif
:the laid pairs kept as locked copper;
:Stage 2: the rest routed round them\n(pairs not laid: two loose nets);
if (every pair laid?) then (yes)
  :exit status 0, 1 or 3 as before;
else (no)
  :FAILED: the pairs named;
  :exit status 4;
endif
stop
```

<a id="we-pairs-stop"></a>**A pair that cannot be laid** (`pairs.stop`, on). A pair that was tried and could not be laid (its
route open, its pieces not joined, a rule broken, P and N crossing at an end) stops the run after stage 1. The
SES then holds the pairs that were laid and nothing else, and the lines under `STOPPED` say for each pair that
was not which it is, its pads, why, and where its routing stayed open: lay it by hand (or change the
placement), lock it with the others, and route again. With `-Dwe.pairs.stop=false` the rest is routed all the
same, such a pair as two loose nets, and the run has failed. A pair the router does not lay as one (more than two
ends, its ends not side by side) does not stop the run: its nets are routed in stage 2 as two loose nets and the
lines under `FAILED` name it. Either way the exit status is 4 (the KiCad plugin offers the import). A pair too
short to need coupling (`pairs.short`) is routed as two loose nets with a warning only (the lines under
`WARNING`), and the run does not fail for it (since 2026-12-16).

<a id="we-pairs-others"></a>**What the pairs leave the rest, and a price for it** (`pairs.others`, 10, the default since 2026-12-13;
added 2026-12-12). Laid alone, a pair sees the other nets' pads as copper of no net and takes the shortest way,
across the places the rest will need. What that costs the rest is seen in a simple measure: for every other
net, the straight lines of the shortest tree over its pads; a line that crosses a pair on a layer both its
ends are on needs a via or a way round there. Every run with the pairs laid first counts these lines after
stage 1 and says so on the pairs' line of the log ("66 of 1220 lines of the other nets cross a laid pair, 54 on
a layer of both their ends; by pair: ..."). On the mainboard the measure ranks the placements of the nine pairs
as the open counts of whole runs do (the designer's pairs 38, the router's 54).

With `-Dwe.pairs.others=W` the pairs pay for those lines while they are laid: each gate of a layer's map costs
W median pad pitches for every line that crosses it on that layer where both ends of the line are on it. A
pair then goes round the ends of the lines, or changes layer, where the way across them is dear.

!i On the mainboard's nine pairs (stage 1 alone, the same on every seed): 54 lines across the pairs on a layer
!i of both ends at 0, 27 at 10, and 22 with `pairs.boneFirst` and `pairs.viaAhead` as well (about the same
!i from 3 to 20); the designer's pairs have 38. All nine are laid, every skew within its limit; five or six pairs
!i then change layer by a pair of vias, against two. On the whole mainboard at 10 (two seeds so far) KiCad finds
!i 22 and 24 connections open against 30 and 35 at 0; with the designer's pairs locked, 22 and 18. Glasgow's stage 1 at 10
!i lays one pair more (21 of 29). On the code of 2026-12-13, five seeds a side on the whole mainboard: 18.0
!i connections open at 10 against 28.8 at 0, fewer on every seed. 10 is the default; other prices were not run
!i on whole boards.

!i A run that stopped, or a `pairs.only` run, cannot be gone on from (the window's "go on"): route the board
!i again.

**On the boards.** The mainboard, seed 0: stage 1 lays all nine pairs in 133 s, the same copper, byte for byte,
as the pair nets routed alone before. The locked form measured by hand on the night of 2026-12-10, five seeds a
side: with the router's own pairs kept KiCad finds 29.8 connections open, with the designer's 19.0. The two stages in the
router, the whole mainboard, seeds 1 and 2: KiCad finds no error, and 35 and 30 connections open, against 33 and
35 with the router's pairs locked by hand (the same seeds); a run takes 1:24. Where the router lays the pairs is what is to be
worked on next.

### The pair's other switches, one by one

Each of these answers a way a pair went wrong on the mainboard's or ulx3s's pairs. The ones marked on are
defaults with `pairs`; they do nothing without it.

<a id="we-pairs-fanexit"></a>**`pairs.fanExit` (1.0): the room ahead of a fan-in.** A fanned-in pair meets at a place near its pads and
starts there as the wide trace. That place must have the way free ahead of it, or the wide trace has nowhere
to go. At half a width ahead (the first value), ETH_TRD0's place on the mainboard faced a pin of the
Ethernet jack's next row 0.85 mm ahead and the route could not leave. At a whole width the place is chosen
past the row.

<a id="we-pairs-fanturn"></a>**`pairs.fanTurn` (on): a pair that comes out before a wall may turn off there.** The width ahead that
`pairs.fanExit` asks is asked straight ahead. A connector with two rows of pins has a space between the rows: a pair may come out of
its pins into it and turn along it at once, and needs no more than its own width there. The mainboard's ETH_TRD1 has its
pins, the second and the third of a row, on such a space of 1.43 mm, where the pair needs 1.02; but ETH_TRD3 comes out of the row
across, and stood in the width ahead. So ETH_TRD1 met past the end of the row, one trace on each side of the
ground pin that stands there, and that pin had neither a trace nor a via left.

With the switch such a place serves too where half that way is free ahead, and the whole of it to the left or to the right, at the
wide trace's width. Of the places that serve, the one with the shortest leads is taken as before.

Together with [`pairs.cleanup`](#we-pairs-cleanup), [`pairs.leadsFree`](#we-pairs-leadsfree) and
[`pairs.leadsWide`](#we-pairs-leadswide) it leaves the mainboard's Ethernet pairs no trace at 0.1 mm, where they had 53.5 mm.
Over five whole mainboards the four leave as many connections open as before (378 for 366 over 40 variants, within the
noise; 18 for 22 by KiCad), and laying the pairs takes about 16 minutes longer. `-Dwe.pairs.fanTurn=false` is the way back.

<a id="we-pairs-wayon"></a>**`pairs.wayOn` (on): a fan-in place must not be shut in.** `pairs.fanExit` looks one width ahead of the place
where a fanned-in pair meets. Among the balls of an array that is not enough: a place between two columns of
balls has the room for the pair to start and the width ahead of it free, and every gap round it may still be
too narrow for the pair. On Glasgow (a ball grid of 0.8 mm with pads of 0.32 mm: 0.48 mm between two pads,
where a pair of 0.09 mm traces with a gap of 0.1 and its clearance asks 0.483) the pair Z10 met at such a
place, 4 mm inside the array, and stayed open: "no room in 7 gaps on its way". Its two lead-ins, laid along
the array's edge to that place, also stood in front of two other pairs' ends, which then had no way out at
all ("no trace can leave an end of it").

With `pairs.wayOn` the room that all other copper leaves the pair's trace is worked out round the two pads
(as far as the fan-in looks, and 3 mm more), and a place is taken only where the pair can get from it to
the rim of that room. A place that is shut in is refused and the next best is taken; where none is left
the end starts at a port, as an end deep in the array does. On a board smaller than that reach nothing is
refused.

On Glasgow's 29 pairs routed alone at the sizes its designers used, of the 16 pairs of the FPGA 12 were
laid as pairs without it and 16 with it (15 of them whole, one with a lead-in to a ball left open). The
mainboard's nine pairs alone are laid byte for byte as before.

<a id="we-pairs-turn"></a>**`pairs.turn` (off, a trial): a pair turned at an end.** A pair is routed as one wide
trace, and that trace keeps P on the same side from one end to the other. Where the pads of the two ends
stand in the other order (P above N at one end, below it at the other, as seen along the way the pair
runs), the pair must change sides somewhere. On one layer two traces can do that only where one of them
goes round an end of the other: round the other net's pad. So the turn belongs at an end, and the wide
trace can stay as it is.

Without the switch the fan-in's two leads are straight or have one bend, and where the order is wrong they
would cross: the end is then started at a place facing away from the other end (which the pair cannot be
laid from) or at a port whose two lead-ins cross, one of them left open. On Glasgow the pair Z6 goes from
two balls of the FPGA, P above N, to two pins of a connector where P is below; its designers laid P out of
its ball, down the channel between the first and second column of balls and round the lower side of N's
ball:

![Glasgow's pair Z6 as its designers laid it: P (red) goes round N's ball at the FPGA.](pairs-turn-designers.png)

With `pairs.turn`, where the fan-in finds no place, or only one facing away from the other end, it is tried
once more: one lead may go round the other net's pad, behind it (on the side away from the way the pair
leaves) and past its far side, keeping its clearance from it; and the place where the pair starts may
also lie to one side of the line out of the middle of the two pads (`pairs.turnSide`), beyond the pad it
goes round. Places facing away from the other end come after all others. A single lead passes between two
balls where the pair cannot: on Glasgow 0.09 mm with 0.1 on each side is 0.29 mm, the gap 0.48.

![Glasgow's pair Z6 laid by the router with pairs.turn, alone on the board: N (blue) goes round P's ball.](pairs-turn-router.png)

!i On Glasgow's 29 pairs routed alone at the sizes its designers used (seed 0), Z6 and Z10 are laid whole
!i as pairs with a turned lead and no vias, where without it Z6 had a lead-in left open and Z10 two pairs of
!i vias. But Z11, Z9 and Z8 are then left open, their way to the connector taken: 191 of 205 connections
!i routed against 197 of 206. With the switch off the routing is byte for byte as before. It stays a trial
!i until the pairs are routed first on their own (T8), where a pair that cannot be laid stops the run.

<a id="we-pairs-turnneeded"></a>**`pairs.turnNeeded` (on with `pairs.alone`): the turn only where a pair needs
it.** Given to every pair, the turn changes the ends of pairs that need none: on Glasgow with the pairs laid first
(2026-12-12) Z6 and both banks' Vin were laid, but Z13 and Z1 were lost at the connector's ends, whose room the
changed pairs took first. With `pairs.turnNeeded` the pairs are laid first with no lead turned. A pair that is not
laid may then turn a lead at a fanned-in end, and the pairs are laid again; a pair still not laid, or newly not
laid, gets the turn in the next round, until every pair left open has had it. Stage 1's line says which pairs were
turned, whether each was laid, and how many times the pairs were laid again.

On Glasgow (seed 0, 2026-12-13) the first round gives the turn to Z6 (twisted between U8 and J6) and to both
banks' Vin; Z6's turned lead then takes the way out of Z10's ball beside it, and Z10, which is twisted the same
way, gets the turn in the second round. Both are laid on the front layer with no via, as the designers laid them,
and all 16 of the FPGA's pairs are laid: 22 of the 29 pairs, against 21 without the turn and 21 with it everywhere.
The two further rounds cost 10 minutes there (stage 1 853 s against 240).

<a id="we-pairs-waysfirst"></a>**`pairs.waysFirst` (out, taken out on 2026-12-13): the pairs were to leave the ball
arrays' ways out their room.** The pairs are laid first on a board where the other nets' pads are copper of no net: their
balls in an area array have no ways out and no dog-bones yet, and a pair that enters the array takes the channels
between the balls it passes. The rest is routed after, and the balls whose channels are taken have no way out:
on Glasgow (seed 0) 76 of U8's 88 ways out are laid with the pairs first against all 88 without pairs, and some
ten of the 18 connections open in KiCad are U8's balls shut in, where the designers' pairs locked leave 10 open
and no pairs 3. With `pairs.waysFirst` the ways out and the dog-bones are laid on the whole board first, as the
routing lays them, and stage 1 has those of the other nets (not the pairs', not the planes') as copper of no
net: the pairs go round them.

!x It did not answer. On Glasgow's stage 1 it laid 20 of the 29 pairs against 22 without it (an FPGA pair lost),
!x and with only the ways out kept clear (the dog-bones left out, so that a pair may still pass under them) 20 as
!x well; the stage took twice as long. The cost the pairs put on Glasgow's other nets stays where it is; on the
!x mainboard the pairs cost nothing that can be measured.

<a id="we-pairs-locals"></a>**`pairs.locals` (on): the custom rules for the nets a pair is made of.** For the routing a pair becomes a
wide net, and an end at a port gets lead nets. Those nets did not exist when the board's custom rules were
read, so to the rules they were of no class and no name. On the mainboard the rule "U1 escape area" lets
every net but the DiffPair-100 class come to 0.15 mm, so a pair's lead came 0.151 mm from a ground pad where
its class asks 0.2. With `pairs.locals` the made nets are of their pair's class and name for every rule.

<a id="we-pairs-check"></a>**`pairs.check` (on): the pair measured as it will be drawn.** Before a pair is kept, its copper as it will
be written (both traces by their parts, the leads at their widths, the vias, the port leads) is measured
against all other copper by the rules where each stretch lies. A pair that breaks a rule is left open and
reported, for example "its copper comes 0.1510 mm from pad C40-1 where the rules ask 0.2000". It is the last
safety net. Since the rules were fixed (`pairs.locals` above) it has found nothing on the mainboard.
It measures as KiCad does: a round pad or via by its circle (the router's own shape for one is a 16-gon round
the circle, up to 4.4 um wider at a 0.45 mm via, which made four mainboard pairs fail by 3.4 um where copper
lay exactly at the rule, 2026-12-06), and a stretch of trace in a rule area if its copper touches the area.

<a id="we-pairs-noturnback"></a>**`pairs.noTurnBack` (on): no sharp turn at a via.** At a change of layer the wide via becomes two vias side
by side, set for the turn the route makes there. Past a quarter turn (90 degrees) the two traces cannot pass
each other's via without crossing: MPU_PCIE_CLK turned back at its via and its sides came too near. With this
switch the search does not keep a pair's route that turns more than that at a via. The turn is judged by the
trace pulled taut through the route's gates, and the search plans again without that via. ETH_TRD3 on the
mainboard finds no route without such a turn, and stays open.

<a id="we-pairs-again"></a>**`pairs.again` (off): a pair that finds no way is routed as two nets.** A pair joined into one wide net
needs a way of its whole width from end to end: on Glasgow two traces of 0.2 mm and a gap of 0.25 mm, where a
single trace is 0.09 mm. In a dense corner there is no such way for every pair, and a pair that finds none stays
open, though its two nets by themselves would have been routed; what it did lay (ports, lead-ins, vias) stands in
the way of the rest. With the switch the board is routed a second time when a routing leaves joined pairs open:
those pairs are two loose nets from the start, the pairs that were laid stay pairs. If that routing opens other
pairs it is done once more; of the routings the one with the fewest connections open is the result. The report
says of each such pair "routed as two loose nets, a warning: as a pair it stayed open in a first routing". In the
corner of Glasgow at U8 (16 pairs, with `pairs.boneFirst`, one seed): 3 connections open, the same three as without
pairs, against 34; three pairs laid as pairs and thirteen as loose nets; the time 1610 s against 1444 s.

!w The result does not get worse than the first routing, but the time can double or triple: every further
!w routing is a whole one. Not yet judged over perturbed runs or on a whole board.

`pairs.again.passes=N` (2) sets how many further routings there may be. Each is a whole routing, and the best
result so far is kept in memory beside it: the whole mainboard with `pairs.again` at `--heat 8` ran out of an 8 GB
heap in its third routing; under `-Xmx20g` it took 22.6 GB of memory. With 1 a board takes about
twice the time of one routing, not three times; what it gives up are the pairs that open only in the second routing
(the mainboard, seed 0: MPU_PCIE_CLK, open as a pair in the routing that was kept).

<a id="we-pairs-bonefirst"></a>**`pairs.boneFirst` (on with pairs since 2026-12-12): a pair leaves a ball array as a ball does.** A ball three rings deep in
an array leaves through a dog-bone: a via in the gap beside it, put there before the routing, and a trace from
the via on a layer below. A pair whose balls lie that deep was nevertheless brought out on the balls' own layer:
fanned in to a spot outside the array, or by two lead-ins to a port there. On that layer one trace fits between two
balls, and every pair of a corner wants the same few gaps; the leads fanned in also stood where the other balls'
vias belong. In the corner of Glasgow at U8 (16 pairs), 18 of the 20 lead-ins stayed open and the pairs' balls
had 4 dog-bones where they have 18 without pairs. With the switch such an end starts at a port on a layer the
balls are not on (of the layers traces run on, the one with the fewest such ports so far, the farthest first), and
both its balls get a dog-bone whatever their ring. The lead-ins run from the two vias to the port, the pair from
the port, and it comes up by a via pair where its other end is on top. In that corner, one seed: 34 connections
open against 36 and three pairs laid whole against one, in half as much time again.

!w A first trial: the corner without pairs has 3 open. Ten of the sixteen pairs still do not get from their
!w port to the connector; the ports stand close together at the array's corner.

!i On by default since 2026-12-12, with `viaAhead` at -0.5, from the mainboard's pairs laid alone first (three
!i seeds alike): 22 lines of the other nets across the pairs on a layer of both ends against 27 (with
!i `pairs.others` at 10), all nine laid, every skew within its limit, and PCIE_REFCLK coupled 80 % against 36 %.
!i Without the switch that pair's port stood on the balls' layer while its balls are reached through their
!i dog-bones on the layer below, so each lead changed layer by a via of its own, one of them 15 mm round. Whole
!i mainboard runs with both are still owed. `-Dwe.pairs.boneFirst=false` gives the old way.

<a id="we-pairs-viaahead"></a>**`pairs.viaAhead=COS` (-0.5 with pairs since 2026-12-12): no via point behind the pad.** The rule above is tested when a plan is
placed, on the trace pulled taut through its gates. A plan that fails it is refused and planned again without that
via point, eight plans at most, and where a pair leaves a crowded array most of them fail in turn: in the corner
of Glasgow at U8 (50 nets, 16 of them pairs) 12 229 of the 14 626 refused plans of the pairs were refused for
turning back, and making them was 58 % of the run's time. With the switch the search is not offered such a via
point in the first place. It cannot know the routes yet, so it takes the straight line from the connection's own
pad to the via point and the straight line on to the goal, and leaves the point out when the turn between them is
sharper than COS (the cosine: 0 is a quarter turn, -0.5 allows 120 degrees, -1 leaves nothing out). The test at
placing stays, since a route may bend where the straight line does not. In that corner, one seed: the plans
refused for turning back fell to 2102 (COS 0) and 3386 (COS -0.5), the run took 64 % and 56 % of the time, and the
result stayed where it was (158 of 194 routed against 159, 35 and 36 open against 37, 6 and 7 pairs laid against 5).

!i One corner on one seed: it is not judged yet over perturbed runs, and the corner still loses more with pairs
!i than without, for another reason. On by default at -0.5 since 2026-12-12 with `pairs.boneFirst` (see there);
!i `-Dwe.pairs.viaAhead=NaN` turns it off.

<a id="we-pairs-faceapart"></a>**`pairs.faceApart=K` (taken out): no end facing another pair's end.** A pair's two ends face
one side or the other of the line through their pads, both turned together, so that P stays on the left; of the
two ways the router tries first the one whose ends face each other more, and the other where an end's way out is
blocked. Each pair chooses by itself. On a connector of two columns of pins with a channel between them, two pairs
on opposite pins can both face into the channel, and the one made first stands in the way the other needs. On the
mainboard's J1603 (columns 3.08 mm apart, a channel 2.4 mm wide) ETH_TRD3 on pins 3 and 5 and ETH_TRD1 on pins 4
and 6, straight across, both faced into it, ETH_TRD1's end in the mouth of the only way ETH_TRD3 has: ETH_TRD3
stayed open in 6 of 8 whole runs and in every run of the pairs alone. The designers lead ETH_TRD1 out the other
way. With the switch, of the two ways the one that turns no end towards another pair's end goes first. An end
faces another where the other's middle lies ahead of it, at most K times the wider pair's width across (both
traces and the gap) ahead and at most that width to either side, with its two pads across the same line (so that
it may face back, whichever way its own pair goes). Neighbours in a row of pins do not count: the magjack's pairs
stand 1.01 mm to the side of each other, where a pair is 0.613 mm across. The test looks at the pads alone,
before any end is made, so the order in which the pairs are made does not change it. With K 8 it turns ETH_TRD1
on the mainboard (and ETH_TRD0, to the way it took anyway), seven of the pairs at Glasgow's U8 (ends facing each
other across rows of the ball array) and two of ulx3s's.

On the mainboard's nine pairs alone and on a part of the board round J1604 (51 nets), three seeds each, the
routing came out the same byte for byte with K 8 as without: the way it put first for ETH_TRD1 was the one the
router took first anyway, and where ETH_TRD3 was lost at J1603 the cause was not the facing of the ends (`pairs.neck`
lays it). It was **taken out on 2026-12-09** (the user).

<a id="we-pairs-neck"></a>**`pairs.neck` (off): a pair narrows where the rules let it.** Custom rules may give a pair's
traces another width and gap inside a rule area: the mainboard's `NECK_M1_ETH`, `NECK_M1_PCIE`, `NECK_U1` and
`NECK_JACK` let a trace of the class DiffPair-100 be 0.1 mm wide and 0.1 mm from the other, where it is 0.205 mm
and 0.203 mm apart elsewhere, so that a pair can reach pins at a 0.4 mm pitch. A pair routed as one wide net kept
its full width there, 0.614 mm, where the rules would let it be 0.301. Those areas are where the mainboard's pairs
are lost: J1603 lies in `NECK_M1_ETH`, J1604 in `NECK_M1_PCIE`.

With the switch, for each such area the router takes the width and the clearance the rules give the pair's two
nets there, and where that makes the pair narrower it shrinks the area by a band (as deep as each side moves in,
plus a trace's width) and routes the wide net at the narrow width inside what is left, the core. When the pair is
drawn, each side keeps its pitch up to the band, moves in at 45 degrees in the band and runs at the narrow pitch
in the core; it is drawn narrow from the area's edge on, so the area's rules hold wherever the side is narrow or
close to the other. The way out of the core is the same, the other way round. The meanders that tune the skew go
only on the stretches at the full width. A route narrowed so can go round its own end closer than a full one
(the magjack J1601, 1 mm beyond a pad at a 2 mm pitch); with the switch such a route counts as going round the end
when it crosses the line of the two pads beyond them, not a pitch beyond the outer pad as otherwise.

![A pair entering a neck-down area, to scale: the sides narrow at the area's edge, move in at 45 degrees in the band, and keep the narrow pitch in the core](sw-pairs-neck.svg)

!i On the whole mainboard, with the pairs routed among the other nets (five seeds, 2026-12-09), it laid ETH_TRD3
!i at J1603 in every run, against none without it, and cost about two connections a run, all of plain nets at U1;
!i without the neck in `NECK_U1` alone that cost was gone. With the pairs laid first (`pairs.alone`) all nine are
!i laid at full width, and the switch then narrows every pair wherever it crosses an area, 3 to 26 mm of each.
!i The ends of a pair are still made at the full pitch: an end inside a core has its sides move in from the pads.

<a id="we-pairs-neckneeded"></a>**`pairs.neckNeeded` (on with `pairs.alone`): the neck only where a pair needs
it.** At the pins themselves a pair seldom needs it: the stretch from its two pins to where the pair begins is
drawn as two leads, and a rule area narrows each lead as a trace of its own. Where it is needed is where pairs
crowd: two or three pairs leaving a fine-pitch connector side by side, through room that holds them narrowed but
not at their full width (the mainboard's ETH_TRD1 and ETH_TRD3 at J1603 on 2026-12-08). With the pairs laid first,
every pair is laid at its full width. A pair that is not gets a neck at one of its ends: the end nearest where its
routing stayed open, of those whose part lies in one of the pair's rule areas. The neck holds only inside that
part's pin field (the hull of its pads, grown by twice the pair's width) within the area, and the pairs are laid
again. If the pair is still not laid there and another pair's trace stood in its way, that pair narrows at the same
part too. So on until every pair is laid or nothing is left to narrow. Stage 1's line says which pair was narrowed
where, and how many times the pairs were laid again.

![Three pairs leave a row of pins at a 0.5 mm pitch through a 2.3 mm channel: the outer two narrow from their pins to past the channel, the middle one keeps its full width, as does every pair beyond; the magenta lines are the edges of the rule areas, the lowest that of the area round the pins](sw-pairs-neckneeded.png)

!i On the mainboard no pair needs it (all nine are laid at full width), so a run there is the same as without any
!i neck. It acts only where the pairs are laid first; `pairs.neck` narrows every pair in every area instead.

<a id="we-pairs-takeback"></a>**`pairs.takeBack` (off, a trial): a neck given for another pair's sake is taken
back when a pair fails.** `pairs.neckNeeded` narrows a pair for another pair's sake where pairs crowd at a part:
the pair named in a necked pair's way narrows there too. Which pair is named hangs on how the laying before
ended, and that laying is the best of eight variants of the negotiation, by the fewest connections open, then the
fewest vias, then the least copper: often a fraction of a millimetre decides. And a neck once given stayed. On
the mainboard a change far from every pair (a plane via in another place, at the other side of the board) so gave
the pair ETH_TRD3 a neck at the connector J1601 for ETH_TRD1's sake, in four layings of seven. Narrowed there it
took another way, 94 mm on the top layer where it had 72 mm with a via pair, and ETH_TRD2 then found no way: eight
pairs of nine, and the run stopped after its pairs.

With the switch, when a pair is still not laid after the necks, the turns and the plane vias moved, every neck that
a pair which is laid got for another pair's sake is taken back, and the pairs are laid once more. That laying is
kept only if it lays more pairs, so the stage never ends with fewer pairs than without the switch. A pair's own
necks stay, and so do those of a pair that is not laid itself. It costs one laying more, and only when a pair was
not laid. Stage 1's line says which necks were taken back, how many pairs were laid without them and with them, and
whether the laying was kept.

**On the boards.** In both losing layings of the mainboard that were tried again, the neck of ETH_TRD3 at J1601 is
taken back and all nine pairs are laid, in about two minutes more; one of the two is then byte for byte the laying
of the run that never lost a pair. Where no pair fails, or no neck was given for another pair's sake, nothing
changes: the bench boards are byte for byte the same with it, and Glasgow and ulx3s give no neck at all.

!i It is off. It was made for [`planes.offPads`](../planes/index.md#we-planes-offpads), with which the mainboard
!i lost a pair and stopped. In three runs of the whole mainboard with the two together it took the neck back each
!i time and all nine pairs were laid. Without that switch no board tried gives it anything to do, so it stays a trial.

<a id="we-pairs-cleanup"></a>**`pairs.cleanup` (on): a neck the pairs no longer need is taken off.**
A pair is given a neck at a part when a pair could not be laid there at its full width: the pair itself, and each pair
that stood in its way ([`pairs.neckNeeded`](#we-pairs-neckneeded)). A neck once given holds over the part's whole pin
field inside the rule area, and it stays when the next laying takes another way. So a finished board can show a pair
that runs narrow for millimetres with nothing near it.

With the switch, once the pairs are laid, each laid pair that has a neck is laid once more by itself, among the copper
of the other pairs as it stands, without its necks; where it has necks at several parts and that laying is not kept,
without each of them in turn. A neck that cannot come off is then made short: the pair is laid with its necks
reaching no farther than 2 widths of the pair from its own pads (the two traces and the gap: 1.2 mm on the
mainboard), then 4, then 8, and the shortest that is kept stays. A neck belongs at the very end of a pair, where the
pins are; along its way through a part's field the pair is to have its full width.

A laying is kept if the pair is laid, is not more than 10 mm worse (its length, and for each line of another net it
crosses three tenths of the usual price, 3 mm on the mainboard; `-Dwe.pairs.cleanup.slack` sets the 10 mm), shuts in no more
balls, and leaves every pin of the other parts a way out: a trace, or a via to its plane. The limit is in millimetres and not a part of the pair's length, because what a longer way costs, delay and
loss, goes by its millimetres: 10 mm is some 65 ps. A pair that cannot be laid with less
neck keeps what it has, so no pair is lost. The pairs are taken in the board's order: of two that crowd at a
connector, the first laid at its full width leaves the other its neck. The line on the pairs in the report says what
was tried and what was kept.

While a pair is laid again, the place its copper had is kept free of new vias to the planes. Those are placed before the
pair is routed, and one of them took the place the pair had just left: the mainboard's ETH_TRD0 could then not be laid
again even with nothing changed, and its neck looked needed when it was not.

!i A pair laid again this way keeps from the other pairs' copper what the rule area lets it keep (on the
!i mainboard 0.1 mm), where the first laying of all pairs together keeps its class's clearance (0.2 mm) between two
!i pairs at full width. That is why pairs that did not fit at full width the first time can fit now.

On a test board (three pairs through a channel 2.3 mm wide at a connector) the two necks given both come off and all
three pairs are laid at full width. On the mainboard's nine pairs, laid by themselves, three had necks: two come off
altogether (one pair so loses 7.5 mm of trace at 0.1 mm and 0.8 mm of length); the third loses them too and is then 6.8 mm longer, for 9.1 mm less trace at 0.1 mm on each
side. What it did on whole boards: [`pairs.fanTurn`](#we-pairs-fanturn). `-Dwe.pairs.cleanup=false` is the way back.

<a id="we-pairs-neckpitch"></a>**`pairs.neckPitch` (on): both traces of a pair are narrow over the same stretch.**
In a neck's area the wide trace that stands for the pair is routed narrow only in the area's core, a band's depth inside
its edge; in the band the pair keeps its full pitch, and its two traces move in to the narrow pitch at 45 degrees just
before the core. A trace used to be drawn at the neck's width wherever it lay inside the area, band included. A pair
that ran along the band so had one trace inside the area, drawn thin, and the other just outside it, drawn at its
full width, 0.4 mm apart: on the mainboard 2.2 mm of ETH_TRD1 at the Ethernet jack. Now a trace is narrow only where
the pair has its narrow pitch, the core and the move in and out, which is the same stretch for both. The band was
routed at the pair's full width, so the room is there. `-Dwe.pairs.neckPitch=false` is the way back.

<a id="we-pairs-leadsfree"></a>**`pairs.leadsFree` (on): the leads of a pair do not pay for the lines they cross.**
While the pairs are laid first, every way pays for each line of another net it crosses
([`pairs.others`](#we-pairs-others)), so that a pair does not shut the other nets in. The two leads from a pair's
port to its pads are routed in that same stage and pay the same. But a lead is a few millimetres among the pins of
its own part, where every way crosses the lines of the neighbouring pins, and the price of two such lines is more
than the lead is long. So a lead takes a long way round to cross fewer: on the mainboard's Ethernet jack both leads
of ETH_TRD0 went under a row of pads and one of them round a pad, 10.9 mm, where the way between the two rows of
pads is 3.8 mm. The leads are the part of a pair where its two traces do not run together, and their difference
in length has to be made up with bumps elsewhere.

With the switch the leads are routed without that price; the pair itself pays as before. On the mainboard's pairs,
laid by themselves, the loop round the pad is gone: one lead goes between the two rows of pads and the other under
one pad, the pair is 3.5 mm shorter, and as many lines of the other nets cross each pair as without the switch.
`-Dwe.pairs.leadsFree=false` is the way back.

<a id="we-pairs-leadswide"></a>**`pairs.leadsWide` (on): the single traces of a pair are narrow only where the pair is.**
A pair that ends at a port has a single trace from each side of the port to its pad. For the routing each is a net
of its own with the pair's rules, and so far it also took the pair's place in the rule areas: wherever it lay inside
an area that lets the pair's class be narrow, it was drawn narrow, room or no room. On the mainboard one Ethernet
pair that was never given a neck so had 8 and 11 mm of its two traces at 0.1 mm, all of it these single traces, at
both of its connectors.

With the switch such a trace takes the area's width only at a part where the pair was given a neck
([`pairs.neckNeeded`](#we-pairs-neckneeded)); elsewhere it is routed at the pair's own width, and if it cannot be,
the pair is not laid there and gets its neck as any pair does, at the end where the single trace stayed open. The
necks are given once more after the leads turned and the plane vias moved, for a pair lost by those. Only
the width is its own: whatever else the area's rule says, the smaller clearance first, holds for it as for the pair.
`-Dwe.pairs.leadsWide=false` is the way back.

<a id="we-pairs-shorten"></a>**`pairs.shorten` (off, a trial): a pair that went far round is laid again.**
While the pairs are laid first, [`pairs.others`](#we-pairs-others) makes them pay for each line of the other nets
they cross. That keeps ways free for the rest, and it lays more pairs, but it can send a pair far round: with the
pairs of the mainboard on the top layer only, MPU_PCIE_RX became 326 mm long where 64 mm would do, and crossed more
lines on its way round than the short way does.

With the switch, once the pairs are laid, each pair more than 1.3 times as long as the straight way between its ends is
looked at once more, the longest way round first, with the lines at 0.3 of their price. It is first routed as if no other pair
were laid. If that way is no shorter, the pair stays. Otherwise the pairs whose copper stands in that way are laid
again together with it, the others standing as locked copper; and if that leaves the pair as long, or none stands in it, the
pair by itself. The new ways are kept if all of these pairs are laid, gain taken together (their length, plus the full price for
each line crossed) and shut in no more balls; so no pair is ever lost by it. Two rounds at most, since one pair laid shorter may
make room for the next. The line on the pairs in the report says what was tried, with the lengths, and what was kept.

<a id="we-pairs-wrap"></a>**`pairs.wrap` (on): the outer side round the inner via.** At a turn the side on the outside passes the other
net's via. The spacing of the two vias keeps that clear only up to about 53 degrees: at PCIE_MPU_TX's
62-degree turn the outer side came 0.013 mm too near. Spreading the vias further put them into other copper.
With `pairs.wrap` the outer side is bent round that via at the clearance.

<a id="we-pairs-keepexits"></a>**`pairs.keepExits` (on): the plane vias keep out of a pair's way out.** The vias that join pads to the
ground and supply planes are placed on the empty board, before the routing. Placed without regard to the
pairs, they buried ETH_TRD2 and ETH_TRD0 in front of their pins on the Ethernet jack J1603: "no trace can
leave an end". With this switch the plane vias keep out of the strip where a pair's trace leaves each end
(its width wide, and as long as its width). On the mainboard both pairs were laid after it.

<a id="we-pairs-trimvia"></a>**`pairs.trimVia` (on): a side starts at its via's centre.** Where a piece of the pair starts or ends at a via,
the routed line inside the via can carry a tiny bend (a few micrometres of the taut string round the via).
Offset to the two sides, that bend turned the start of each side, and ETH_TRD1's two sides came 0.19 mm apart
where they should have been at the gap. The line is now taken straight from the via's centre to its first
point outside the via before the sides are offset. KiCad measures a trace inside a via from its centre
anyway.

<a id="we-pairs-viaend"></a>**`pairs.viaEnd` (on): a side ends at its via.** The two traces of a pair are drawn beside the middle line of the wide
trace the router laid, and that line ends halfway between the pair's two vias. Where the pair turns at the vias, the
two do not stand square to the line: one stands further back. Its trace ran past it, up to 0.2 mm on the
mainboard, and came back to the via's centre: a stub of copper that sticks out of the via. Where the stub's tip lay
outside the via's ring it also counted as length, for the router and for KiCad, though the signal does not go through it:
the mainboard's PCIe clock was made equal with a stub in, and its two traces really differed by 0.78 mm (the limit is
0.13 mm). Now the trace is cut where it comes to the via's ring and goes from there straight to the
centre. Where that would break a rule, the piece is laid as before. `=false` goes back to the stubs.

<a id="we-pairs-swap"></a>**`pairs.swap` (off): P and N exchanged at a connector.** A pair whose two ends face each other the wrong way
round must turn round itself to keep P on P's pin, and often cannot. On a connector the two pins can often be
swapped in the schematic instead. With `pairs.swap`, an end on a connector (reference J, P, X, CN or CON and
a number) is made with P's place on N's pin where that lets the two ends face each other better. The routing
cannot change the netlist: the pair's report says "P and N swapped at J1: swap them there in the netlist",
and until that is done KiCad reports a short there. Off by default (the user, 2026-12-03).

<a id="we-pairs-startturn"></a>**`pairs.startTurn` (-0.5): a route that goes round its end does not cross.** Whether P and N would
cross at an end is judged from where the route is a little way along (twice the pitch plus the lead): in
front of the pads, P is on the side it should be; behind them, the route arrived from the wrong side. A route
can also leave an end forward or sideways and then swing back behind the pad row, past the outer pad: the
leads still reach round the trace's start, and P is on the outer side of the turn. Such a route was taken for
a crossing (mainboard ETH_TRD1 at the magjack J1601, 2026-12-06: it leaves eastwards, then turns south 3.7 mm
beyond N's pad). Now a route whose first heading, 0.2 mm out, lies within 120 degrees of the end's facing
(the cosine -0.5) and that crosses the pads' line at least a pitch beyond the outer pad counts as leaving
forward. A tighter turn round the end still counts as a crossing: there the sides have no room. On the
mainboard's pairs alone, with the next fix, 8 of 9 pairs laid on three seeds (7 before), KiCad no error.

The last check of a pair's copper (`pairs.check`) puts each stretch of a side in the rule areas its copper
touches, at its width, as KiCad's `intersectsArea` does; before, a stretch's middle decided. ETH_TRD1's first
stretch lay on the edge of NECK_JACK, 0.02 mm outside by its middle, its copper inside: the full clearance
was asked where KiCad asks the neck-down's.

<a id="we-pairs-short"></a>**`pairs.short` (5 mm): a pair too short to need coupling is routed as two nets.** Some pairs are only a few
millimetres long. On ulx3s, /usb/FTD runs 2.8 mm from a connector on the front to its series resistors on
the back, /usb/FPD 0.4 mm, and FPDI_CLK 2 mm from its balls to the coupling capacitors beside the FPGA. Such a
pair has no room to be laid as one: the two ends' ways out overlap and leave no room for a pair of vias, or
no place is left near the pads for the pair to start. By the rule for pairs ("not routed but reported") it
stayed open. Over a few millimetres coupling and skew matter little, so now such a pair is routed as two
ordinary nets. Its report line says "routed as two loose nets, a warning: a pair this short (its pads within
5.0 mm) is not coupled", followed by why it could not be laid as a pair. The test is that every pad of each
net lies within `pairs.short` mm of that net's other pads. A pair that cannot be laid and is longer stays
open and reported, as before (`pairs.loose` routes those as two nets too). Since 2026-12-16, with pairs on by
default, a short pair is only a warning: the run does not fail for it (status 0 if all else is well).

<a id="we-pairs-channel"></a>**`pairs.channel` (on since 2026-12-17): the far row of a two-row
connector starts in the channel.** At a connector of two rows (Glasgow's J6, a 2 x 30 at 0.5 mm, 16 pairs to the
FPGA), a pair whose pins are in the row away from its other end has two ways past the near row: under it, or round
an end of it. The designers take every one of the eight under: down by a via pair in the channel between the rows,
beside its own pins, and on an inner layer to the FPGA. The router chose otherwise: alone, round the end is far the
cheaper (a few millimetres of trace against two layer changes), and on the whole board, where few went round, it put
a pair's via pair in the channel before a neighbour's pins, or brought a pair up again before the near row; one J6
pair was lost on two seeds of three. With the switch such an end starts at a port on a layer its pins are not on, in
the channel beside them, facing across the near row; the port goes on the layer of the pair's other end where that
is free (then no via pair is needed between them), and P's port is on P's side, so the lead-ins do not cross. They
come down by a via each. Glasgow's pairs laid first: every J6 pair on every seed (15, 15, 16 before), none round an
end, 12 to 14 vias in the channel; the copper is longer (271 to 290 mm a side against 226 to 260): several pairs run
on the bottom layer, the FPGA end's, in wide loops. The two-row detection: the pads of a part in exactly two parallel
rows of four or more on one layer (four pads more allowed, the mounting pads).

Where no place in the channel serves (on the mainboard, J1603's far row, where ETH_TRD1 starts, has none), the pair
is not left out for it: its ends are chosen once more as without the switch, and it is laid the ordinary way.
Without that fallback the mainboard's stage stopped on every seed with 6 of its 9 pairs laid.

!w `pairs.channel` needs [`pairs.moveVias`](#we-pairs-movevias): with it alone the mainboard lays 7 of its 9 pairs
!w and the run stops, with both all 9. Turn them off together.

<a id="we-pairs-rowstwobytwo"></a>**`pairs.rowsTwoByTwo` (on since 2027-01-01): two connectors in one part.** A compute
module sits on two connectors of two rows each, and its footprint has them as one part of four rows. `pairs.channel` looks for a
part of just two rows, so at such a module it did nothing. On a carrier board with 32 pairs, nine have to get to the
other side of their connector, and all that was left for them was the 2.4 mm between the rows, where two pairs fit: 19 of the
32 were laid. With the switch a part whose rows stand two by two, the rows of one connector at most half as far apart as
they are from the next one's, counts as several connectors, each with a far row and a near row of its own. The rows of a ball grid
are all as far apart, so a grid is not taken for one.

By itself it lays 27 of the 32, but the last bits from the pair's end to the pins then run on under the pair's own row to
vias outside the connector. With [`pairs.channelVias`](#we-pairs-channelvias) those vias stand between the rows, and 29 of the 32
are laid. KiCad finds no new error in either. A board without such a part is routed as before.

![One of the module's two connectors: before, only two pairs come through between the rows; with the switch the others pass under the near row; with `channelVias` too their vias stand between the rows](sw-pairs-rowstwobytwo.png)

<a id="we-pairs-channelvias"></a>**`pairs.channelVias` (on since 2027-01-01): the two vias between the rows.** With
`pairs.channel` the pair ends between the rows, and its two nets still have to come up to their pins. Those last
bits were routed as nets of their own, after the vias to the planes had been placed. Where the ground vias of the
pins beside it had taken the channel, there was no room left between the rows, and both traces went on under the far row to a via outside
the connector and back to the pin from there: on the mainboard's Ethernet connector (J1603, ETH_TRD0), 2 mm beyond
the row, narrow and apart. With the switch the router looks for the places of both vias as soon as it chooses where
the pair ends, by all the rules, and puts them and their traces to the pins down at once, at the pair's full width
or the pin's; the vias to the planes find their places round them. Of all places it takes the shortest with the
least difference between the two sides. Where nothing fits, the end is made as without the switch.

On the mainboard's pairs alone, ETH_TRD0's two vias stand between the rows, the pair stays together up to them, and each side is
3.6 mm shorter (71.7 mm for 75.3). All nine pairs are laid, their lengths equal, and KiCad reports no error. The
ground pin beside it, J1603-13, then has no place for a via of its own, and depends on a trace to its plane. On the bench
nothing changes.

<a id="we-pairs-outward"></a>**`pairs.outward` and `pairs.portLeads` (on since 2026-12-17): out of
the part, and a port by its leads.** On Glasgow each I/O bank has a pair from a sense amplifier (U58 for bank C, two
rows of five pins at 0.5 mm on the bottom) to a capacitor and two resistors 14 mm to its side. The pair's pins, 9 and
10, stand side by side at the end of one row, so the pair can leave them two ways: outward, or into the part,
between its two rows. With the other end to the side, both ways are as good by the measure the router uses, and it
took the inward one: the pair ran under the part, and on the whole board came round the end of the row and arrived
crossed, so it was not laid on two seeds of three. The designers leave the part outward and run along its top.

`pairs.outward` makes that choice: where the two ways tie and one has an end facing into its own part, that way is
tried last. The outward way then needs a port by the resistors, and none was allowed: a port had to stand ahead of
the other end's start along that end's facing, which here leaves only the board's edge. So, after the two passes
there were, a third allows a port behind it, as long as it is well away from it (six pair widths or more), no
farther from it than the end's own pads, and not more than 120 degrees from the way that end faces. A pair whose ends
face away from each other (ulx3s FPDI_CLK, ends 2 mm apart) is not laid round through such a port.

A port of an end with more pads (here P goes on to a capacitor and a resistor, N too) was placed by its distance from
the pads and how much it faced the other end, not by where its leads go. North of the resistors, N's port stood on
the side away from N's pads, and its leads looped round them (skew 4.7 mm). With `pairs.portLeads` a place costs the
straight lengths of its leads to the end's pads, 4 mm more for each lead of P that crosses one of N. The port then
stands east of the capacitor, facing the part, as the designers end their pair there.

![Bank C's Vin: above, the pair leaves U58 into the part and runs under it; below, with both switches, out of the part, along its top and into a port by the capacitor](sw-pairs-outward.png)

Glasgow's pairs laid first, with `pairs.channel`: every pair that can be laid on both seeds tried (23 of 29; 23 and
22 without), so the run goes on past its pairs; the banks' Vin pairs 78 % coupled, skew 1.3 mm. ulx3s's pairs: as
without `pairs.outward` byte for byte; `pairs.portLeads` moves the ports of USB_FPGA_D (41.9 mm against 39.3).

<a id="we-pairs-movevias"></a>**`pairs.moveVias` (on since 2026-12-17): the router's own vias give
way to a pair.** The vias that join pads to the planes are placed on the empty board, before anything is routed,
each as near its pad as it fits. On CPArti one of them, for a ground pin of the capacitor C4, stood where the USB
pair has to pass on its way to the microcontroller's pins 6 and 7: the gap between it and the next capacitor's pad
held 4.18 traces' worth of room where the pair needs 4.29, 0.05 mm short. The pair was not laid, and the run stopped
after its pairs. The designers have a row of ground vias there too, just beside the pair.

With the switch, a pair that is not laid for a gap too narrow at one of the router's own plane vias gets, for the
next round, a disc of the pair's width and clearance at that gap, which the vias to the planes keep clear of as
they would of the pair's copper; the pairs are then laid again (at most three rounds). On CPArti the via moves a
little, and the pair is laid at once, on the top layer, coupled 86 % and tuned.

On Glasgow and ulx3s no pair fails so, and nothing changes. On the mainboard two pairs do once `pairs.channel` is on,
and with the vias moved both are laid.

**The four together (the default since 2026-12-17).** `pairs.channel`, `pairs.outward`, `pairs.portLeads` and
`pairs.moveVias` became the default together. The connections open in KiCad, seed by seed:

| Board | Without the four | With them | The pairs |
|---|---|---|---|
| The omnibone mainboard, five seeds | 11, 16, 15, 13, 16 (14.2 on average) | 11, 11, 12, 13, 14 (12.2) | all 9 laid either way, 513 mm a side against 530, coupled 93.0 % of their length against 94.4 |
| ulx3s, three seeds | 6, 7, 6 | 4, 3, 8 | |
| CPArti, three seeds | 61, 60, 63 | 63, 60, 59 | its USB pair laid, which was not |
| An FPGA board with 29 pairs, three seeds (without `moveVias`) | 15, 22, 13 | 19, 17, 12 | every pair that can be laid (23) on each seed, so the run goes on past its pairs |

`=false` on each turns it off.

<a id="we-pairs-leaveways"></a>**`pairs.leaveWays` (on since 2026-12-19): the pairs leave the other
balls a way out.** A ball deep in a ball grid leaves through a via in one of the four gaps round it. The pairs are laid
first, on a board where nothing else is routed yet, and nothing tells them that a gap they pass is the last one some
other ball has. On Glasgow the pairs' vias, and their traces on the inner layers, filled all four gaps round several
balls of the FPGA (U8). Three of those balls, K1, K3 and P7, stayed open in each of eight whole runs with pairs, and
in neither of two without.

After laying the pairs the router looks which balls of other nets have neither a way out nor a
dog-bone any more, though they had one on the board without the pairs. The place each of them had is kept free, and
the pairs are laid again round it. A pair that can then no longer be laid may first have a lead turned; if it could
already, it gets back the kept place nearest to where it is stuck. There are at most six such rounds, and the one
with the fewest balls shut in counts, if it lays every pair that was laid before.

A ball near the edge of the grid leaves by a straight way out instead, and those of one side all end on one line. A
pair that passes just in front of that line can close such an end in, between itself and the end beside it. So the
place kept for a way out reaches past its end by a trace and its clearance: enough for the ball's trace to go on past
the next end.

On Glasgow's pairs laid first (one seed) 12 balls were shut in, and 4 with the switch, with the same 23 pairs laid and
their traces 7 % shorter (504 mm a side against 540). It takes time: the six rounds took 17 minutes, on top of 9.

On ulx3s two balls are freed, and the ball beside one of them is then open instead, as there is no room for all their
traces between the pair and the ends. Where the pairs shut in no ball, as on the mainboard, nothing changes. The whole
boards are in [the table below](#we-leaveways-boards), measured together with `boneOffMiddle`.

`-Dwe.pairs.leaveWays=false` turns it off.

<a id="we-pairs-leavewide"></a>**`pairs.leaveWide` (on since 2027-01-01): room for a wide trace.** `pairs.leaveWays` asks
only about the balls of a ball grid. But the pairs can also shut in a pad of any other part, and most easily one whose
net has wide traces: where a thin trace still slips out between the pair and the next pad, a supply trace of 0.6 mm does
not. On the benchmark mainboard one laying of the pairs passed close round a resistor's pad (R50-1) and left some 4 % too
little. Both connections of that pad then stayed open in every one of the forty variants, because all of them start from
the same laid pairs.

With this switch the router looks, after laying the pairs, for each pad that a trace of its own width could leave on the
board without the pairs and can leave no more with them. The vias down to the planes, which go in right after the pairs,
are counted: on the mainboard a pair once hooked round a connector's pin, and two such vias closed the last gap. A pad
whose plane can still be reached by a via beside it does not count, nor does a pad with nothing to connect to. Round
each pad found, the width of its trace is kept free, and the pairs are laid again in the rounds of `pairs.leaveWays`.
Where that room costs a pair its way, it is given back, and the pad's own connection is laid together with the pairs
instead: that asks for one way out, not for room on all sides. When the pairs are tidied up afterwards, a laying that
shuts such a pad in is refused as well. Where no pad is shut in, the laying stays as it was.

Each round lays all pairs again, which takes its time. Two rounds in a row that bring nothing are therefore the end of it, and where
the first laying already left a pair out there are none at all: there is no room to give, and the run ends after the pairs
anyway unless it is told to go on. `-Dwe.pairs.leaveWide=false` turns it off.

<a id="we-pairs-leavewide-loose"></a>**`pairs.leaveWide.loose` (on since 2027-01-02): a pair routed as two loose nets is not a pair left out.**
Some pairs of a board cannot be laid as a pair: their pads stand too far apart, or more pads of the same nets are in the way, or the pair
is too short to need it. Their two nets are routed after the pairs, like any other net. `pairs.leaveWide` took such a pair for
one that was left out, and then looked at no pad but the balls of a ball grid, on the whole board. On a small radio board one pair was
laid all round a chip and walled in two of its pins, which belonged to just such a loose pair: five connections stayed open. With this
switch only a pair that should have been laid and was not stops the rounds. `-Dwe.pairs.leaveWide.loose=false` turns it off.

<a id="we-pairs-branches"></a>**`pairs.branches` (`shut` since 2027-01-02): the branches of a pair's end are left to the rest where they shut a pad in.**
A net of a pair can have more than two pads: a USB-C socket has each signal on two pins, and a protection part beside it has four
pins on the two nets. The pair runs to one place at that end, and plain traces of one net each join the other pads to it. These
branches are laid together with the pairs, when no other net has a trace on the board yet, and stay as they were laid. So they take the
shortest way for themselves, round the pads of other nets if need be. On a small keyboard one branch went all round a fuse and a
protection chip, and another round the chip's other side: the fuse's pad and the chip's supply pin had no way out any more.

So where the laid pairs shut a pad in, and none would be shut in without the branches, only the pair itself stays as laid, with the
shortest way from its end to one pad of each net. The other joins are routed with the rest of the board, where they compete for the room
like any other trace. On the small keyboard two connections are open instead of four, and another small
board comes out complete. Where the branches shut nothing in, or are not the whole cause, they stay: freed on every board
(`-Dwe.pairs.branches=false`) they cost connections on boards where they had done no harm. `-Dwe.pairs.branches=true` keeps them always.

!w The branches can become longer so, since nothing but the usual price of a trace keeps them short. A branch can also stay open, as any
!w connection can; the pair's line in the log then says so. Its lengths are those of all that is drawn in the end.

<a id="we-pairs-leaveways-slack"></a>**`pairs.leaveWays.slack` (10 mm, since 2027-01-02): a pair does not pay for a freed pad with a long way round.**
When the pairs are laid again to free a pad, each of them may still be laid, and yet be worse. On a small FPGA board the room kept
round three pads sent one trace of the USB pair 56 mm round where it had taken 17, and eighteen connections stayed open instead of six.
So a pair now counts as lost to the kept room where the longer of its two traces comes out more than this many millimetres longer than it
was first laid, or where its two lengths were within the pair's limit and no longer are. The room is then given back, and the milder ways
of `pairs.leaveWide` are tried; if the pair stays worse, the laying is not taken. 0 turns both conditions off.

<a id="we-boneoffmiddle"></a>**`boneOffMiddle` (on since 2026-12-19): a via a little beside the middle of
its gap.** A ball deep in a ball grid gets its via in the middle of one of the four gaps round it, where it is as far
as can be from the balls. A part on the other side of the board can cover such a middle. Round two balls of Glasgow's
U8, N9 and P9, two resistors cover all four middles, so neither ball got a via and both stayed open in every run. They
cover them by very little: P9 has a place 0.02 mm beside a middle, and N9 one at 0.07 mm.

Once every ball has had its turn at the middles, a ball of a routed net that is still without a via is
tried beside them, the nearest place first, up to 0.3 of the distance between two balls away. The via and its stub keep
every clearance, as always. A ball of a plane's net is left out, since a trace can join it to its plane.

On Glasgow three balls more get a via (N9, P9 and J6); on the other boards tried nothing changes. In whole runs of
Glasgow without pairs, 1 and 0 connections stayed open against 3 and 4: the first time the board was routed whole.
`-Dwe.boneOffMiddle=false` turns it off.

<a id="we-leaveways-boards"></a>**The two together (the default since 2026-12-19).** `pairs.leaveWays` and
`boneOffMiddle` became the default together. The connections open in KiCad, seed by seed:

| Board | Without the two | With them |
|---|---|---|
| Glasgow, three seeds | 16.7 on average | 9, 5, 7 (7.0) |
| The omnibone mainboard, five seeds | 11, 11, 14, 11, 11 (11.6) | 11, 11, 14, 11, 11: the same routing on every seed |
| ulx3s, five seeds | 4, 3, 8, 5, 5 (5.0) | 6, 5, 5, 3, 4 (4.6) |

The nine bench boards are routed byte for byte the same with them, and so are the small boards of the PCBWorld set.

!i Glasgow's figure without the two is from the runs of two days before, on the code as it then was; the others are
!i on one build.

<a id="we-pairs-joinnear"></a>**`pairs.joinNear` and `pairs.first`** are explained above, with the ports and with the negotiation.

## <a id="we-x"></a>Corrections of stale state: six of `x.*`

!i Six corrections from the code review of 2026-12-06. Four are the default since 2026-12-23 (`=false` goes back);
!i `x.hist` and `x.viaApart` stay off, because the routing is worse with them.

The review found places where the router's state is not what the code believes. Mending one changes the
routing, so they were judged before they were let in. `x.paths`, `x.restore`, `x.hold` and `x.catchUp` together
leave every bench board's session as it was, and on a large four-layer board, five seeds, KiCad counts 11.0 open
connections where it counted 11.2. `x.hist` left 14 and 16 open there where 11 were (two seeds), and with
`x.viaApart` one of that board's nine differential pairs is no longer laid.

| Switch | Default | Status | What it does |
|---|---|---|---|
| <a id="we-x-hist"></a>`we.x.hist` | off | out | A new via site's gates start without the history price of the site that had their numbers before (T1). |
| <a id="we-x-hold"></a>`we.x.hold` | on | default | The settle's first legalising leaves the connections it was told to hold open too (N1) (the default since 2026-12-23). |
| <a id="we-x-paths"></a>`we.x.paths` | on | default | Undoing a commit that made a via works out again the stored gate paths of the other wires that via had moved (C1) (the default since 2026-12-23). |
| <a id="we-x-readable"></a>`we.x.readable` | off | out | The finder took a route as its best only when the whole way to it could be put into the board. A route over several layers is found from its end; on an earlier layer its way may cross one gap twice (along one side of a trace, round its end and back along the other), and such a way cannot be laid. Without the switch a search whose cheapest route has one ends with no route at all, though it had found a dearer one that could be laid. On two of the bench's boards 3.6 and 4 % of the searches end so (2026-12-27); on the large test board it leaves more connections open (five runs, 13 % more over all variants), since the routes it saves are laid over others and the negotiation ends with more gaps too full. Taken out 2026-12-30: [`gateOnce`](#we-gateonce) mends the search itself, where a route is laid to stay. |
| <a id="we-x-restore"></a>`we.x.restore` | on | default | A restore that gives a via site another net counts as a change of the map, for the caches kept by that count (C5) (the default since 2026-12-23). |
| <a id="we-x-catchup"></a>`we.x.catchUp` | on | default | A route read back from an earlier search's reach first brings the map's transitions up to date (T5) (the default since 2026-12-23). |
| <a id="we-x-viaapart"></a>`we.x.viaApart` | off | out | A new via keeps from each via there is by that via's own size, not by the largest via of any net (X2). |

- **`x.hist`**: the history price of a gate lives in a table by edge number. A via site that is taken out
  gives its nine edge numbers back, and the next site made anywhere on the board takes them, with the price
  the old site's gates had earned: a search then pays for congestion that was never at that place.
- **`x.hold`**: the settle after a repair is told which connections to leave open, and its filling and
  refining do; its first step, which takes over-full gates apart and places what fits, did not.
- **`x.paths`**, **`x.restore`**, **`x.catchUp`**: three places where something kept beside the state went
  stale: the gate paths of bystander wires after a commit with a via is undone (the barrier and the choice
  of a gate to narrow read them), the pads-by-net caches after a restore that changes a sleeping via's net,
  and the transition table when a route is read back from an earlier search.
- **`x.viaApart`**: a new via is kept from every via there is by its own radius and that of the *largest*
  via of any net. With `pairs` the wide net of a joined pair has a via of about twice the default, and from
  then on every net's vias stand as far apart as if all were wide. With the switch each via counts by its
  own size. It changes nothing where all vias have one size. On Glasgow's corner at U8 with pairs it moved
  two connections of 194 in one run: not the cause of that corner's loss.

## <a id="we-x-less"></a>Less work in a run: `unvia.limit`, `x.viaKeeps`, `viaRoom`

!i Three switches of 2026-12-27 and 28. Each was made to make a run shorter, and changes the routing. `unvia.limit` is the default at
!i `1:4` since 2026-12-28; `viaRoom` is on since 2026-12-29, and `x.viaKeeps`, its first half, is off. None acts in
!i [the pairs laid first](#we-pairs-alone): that stage stays as it is.

A variant of a large board spends its time in three places: the negotiation, the settling after it, and up to
eight repairs after the drawing, each of which negotiates a few rounds and settles again. These switches cut
into the first two. They were measured on a large four-layer board (nine differential pairs)
over five seeds, eight variants a run, against the routing with neither (`unvia.limit` at `3:12`; about 1240 connections to route): a run's eight variants there leave 139
connections open together, and KiCad counts 8.2 open in the variant the run keeps.

| Switch | Default | Status | What it does |
|---|---|---|---|
| <a id="we-unvia-limit"></a>`we.unvia.limit` | `1:4` | default | `SWEEPS:MOST`: the settle's pass that takes vias out goes over the connections at most SWEEPS times and tries only where at most MOST wires are in the way. `3:12` is the pass as it was before 2026-12-28. |
| <a id="we-x-viakeeps"></a>`we.x.viaKeeps` | off | candidate | A point is offered for a via only if the wires round a corner of its triangle still fit when that corner is itself a via. |
| <a id="we-viaoffpads"></a>`we.viaOffPads` | on | default | A custom rule that asks a distance between a via's hole and a pad whatever their nets (`physical_hole_clearance`: "no via in or against a surface-mount pad") is kept: the pads it holds for keep every via off, a via of their own net too. The router's own distances are between copper of different nets, so a pad's via to its plane stood against the pad, and the board's own check called each an error (40 on one board with such a rule). Not where the project sets its hole clearance check to be ignored: the board's own check then lets every such via pass, and the router does not forbid itself what the designer allowed (a ball grid with such a rule cannot be left by vias between its balls; the log says the rule is not kept). Off: the rule is named as not kept to. `io.Kicad`, `Board.viaOffPads`. |
| <a id="we-viaroom"></a>`we.viaRoom` | on | default | A point is offered for a via only if the gates from it to its triangle's corners will hold the wires there, reckoned as the commit reckons them. In the place of `x.viaKeeps`. |

- **`unvia.limit`**: the settle tries, connection by connection, a way with fewer vias, lifting the wires that
  are in its way and laying them again; it keeps the try if nothing is lost. The pass is a fifth of a variant's
  time at three sweeps and twelve wires (`3:12`), and nearly all it keeps comes from its first sweep and from
  tries that move a few wires. With `1:4` a
  variant takes 13 % fewer instructions (10 to 17 % over four seeds). The five runs' variants left 714
  connections open where 695 were, and KiCad counted 44 open over the five kept variants where it counted 41:
  no difference that five seeds can show. The boards keep about 3 % more vias. All of the gain is in the
  first settling, the one after the negotiation: the same limit in the repairs' settlings alone saved nothing.
  A tenth less time for a few more vias was taken as the better trade, so `1:4` is the default. SWEEPS is a
  cap on the cost parameter `unviaSweeps` (the table below), which still says how many sweeps the pass may make at
  most; the pairs laid first keep that parameter's sweeps and twelve wires whatever this switch says.
- **`x.viaKeeps`**: the search offers a via point when the wires that pass the corners of its triangle have
  room beside the new via. It counted only the new via's keep-off; when the corner is a via too, the gate
  between the two loses that via's keep-off as well, the plan is refused when it is placed, and the
  connection is searched again without any via. On the large board 3958 of a variant's 6721 refusals were of
  that kind. With the switch the search takes off exactly what the gate will lose there: on two of the bench's
  boards those refusals went from 4899 to 0 and from 260 to 1 (the one under a local rule, where the search
  stays an approximation). It is half of the correction. The search still counts every wire that passes a
  corner, where the gate counts none of a via's own net beside that via and neighbours of one net once; so of
  the points the switch takes away a seventh to a third are points a via would fit at. Over five seeds of the
  large board the runs' variants left 684 open where 695 were, and KiCad counted 62 open over the five kept
  variants where it counted 41. It stays off until the count is the gate's too.
- **`viaRoom`**: the whole of that correction. For each corner of the triangle the search works out what the gate
  from the via to that corner will carry and what it will hold, as the commit does when the via is there. What it
  carries: neighbours of one net count once, as the widest of them; a wire of the via's own net beside the via, or of
  the net of a via at the corner beside that one, counts nothing but for what of a wide one does not fit in the via's own
  keep-off; a wide wire counts as wide as it is. What it holds:
  the way to the corner, or to the copper the corner belongs to where that is nearer, less the keep-off of both vias,
  in wires as the local rules at that place count them. Asked in the middle of two boards' routing, one point in 3000,
  with the via made there and its gates looked at: 12 721 points offered, none over; 3998 refused rightly, 12 refused that
  would have held by less than a fiftieth of a wire. On a large board with many rule areas 2878, 197 and 4. It is
  asked very often: a search asks it of five points in every triangle it reached, on the large board about 145,000 for
  every via that is made. So the answers are kept, a word a triangle with its five, and whatever changes a wire or a via
  clears the words round it ([`check.viaRoom`](../tools/index.md#we-check-viaroom) works every kept answer out again); a
  point known to have no room is passed over before anything else is asked of it. A variant of the large board then takes
  about as much processor time as without the switch (3 % less on the one measured side by side), where it took 1.8 times
  as much at first. With it on, `x.viaKeeps` has no effect. On five routings of the mainboard 23.8
  connections a variant are open after the negotiation for 28.3 without it; at the end 565 for 598 over the forty variants,
  which is inside the chance of such runs. It is the default because the search was wrong without it: a
  plan offered in error is refused, the places of its vias are struck out, also those that would do, and after eight such
  plans the connection is given up for the time being.

A shorter negotiation was tried as well and saves nothing: stopped after four rounds without a better state
instead of [`neg.stall`](#we-neg-stall)'s eight, the settling and the repairs that follow work longer from the
worse state, and three runs left 461 connections open where 401 were.

!w Judge these on whole boards over several seeds. The bench's small boards, perturbed, do not tell them from
!w no change at all: a set of runs with nothing changed but the seed differed from its twin by as much.

## The cost parameters: `--cost NAME=VALUE`

The search's and the negotiation's numbers are fields of `topo.CostParams`. Only the
bench program takes them: `bench.DumpRoute ... --cost maxRounds=200 --cost viaTries=4` (the names written with
underscores, `pres_fac`, work too). They are the defaults below, but four are scaled by the board's median pad pitch
(`CostParams.forMap`), and `viaCost` follows from them.

| Parameter | Default | What it is |
|---|---|---|
| `presFac` | 0.5 | weight of a gate's present over-use |
| `presGrowth` | 1.5 | multiplied in per negotiation round (the variants race with different values) |
| `histInc` | 1.0 | history added per unit of over-use and round |
| `wD` | 0.5 | weight of demand |
| `lambdaX`, `lambdaSever`, `lambdaConf` | 2, 50, 5 x pitch | per air-wire crossing, per severed net, per crossing of two candidates (selection) |
| `crossPenalty` | 10 x pitch | per crossing in the relaxed search; `presCap` = 10 x this is the most an over-full gate ever costs |
| `viaCost` | 1.7 x `presCap` | per via: more than an over-full gate ever costs |
| `K`, `kReroute`, `alpha` | 6, 2, 0.5 | candidates per connection, per reroute, and their cost slack over the shortest |
| `maxRounds` | 100 | the main negotiation's round limit (the stall ends it sooner) |
| `restarts` | 3 | random restarts of the selection |
| `hWeight` | 1.0 | the A* heuristic's weight (the variants race with different values) |
| `batch` | 1 | connections rerouted against one snapshot, in parallel (larger: no gain) |
| `maxVias`, `viaTries` | 4, 8 | vias a connection may take; plans per placement (one more each time its via did not fit) |
| `unviaSweeps`, `unviaTrade` | 3, 10 | sweeps of `Ripup.unvia` per settle at most (outside the pairs laid first [`unvia.limit`](#we-unvia-limit) caps them at 1), and the copper it may pay per via taken away, in via worths |

`DumpRoute --race-all` races every variant to its end instead of stopping at the first heat that connects all.
