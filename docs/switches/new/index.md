---
menu:
  title: New switches
  sort: 5
---
# New switches, newest first

[All switches](../index.md)

Every `-Dwe.*` switch by the day it first appeared in the code, the newest at the top, so that a new one need not
be looked for in the list by name. Each links to its explanation on its group's page; the status is as on
that page (default, candidate, out, knob, tool: see [the status](../index.md#status)). The day is that of the
first commit that reads the switch (`git log -S`); this Java version began on 2026-11-07.

A new switch gets its line here, under its day, as well as its row and explanation on its group's page.

## 2027-01-02

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pairs.branches`](../routing/index.md#we-pairs-branches) | on | candidate | `=false`: of a pair laid first only the pair itself stays as laid; the other joins of its pads at a part with more of them are routed with the rest of the board; `=shut`: only where they are what shuts a pad in. |
| [`we.viaInPad=all`](../routing/index.md#we-viainpad-all) | not said | candidate | A new value of the switch of 2027-01-01: every small pad gets a via on itself before the routing, for a board so full that no via fits beside a pad. |
| [`we.pairs.leaveWide.loose`](../routing/index.md#we-pairs-leavewide-loose) | on | default | The pairs are laid again for a pad they shut in also on a board where another pair is routed as two loose nets. |
| [`we.pairs.leaveWays.slack`](../routing/index.md#we-pairs-leaveways-slack) | 10.0 | knob | Laying the pairs again to free a pad may not make a pair more than this many mm longer, nor take it out of its length limit. |
| [`we.tieHoles`](../pads/index.md#we-tieholes) | on | default | The hole of a via keeps the hole clearance from all of a net tie's copper, the part inside its pads too, whatever the via's net. |
| [`we.planes.stubFits`](../planes/index.md#we-planes-stubfits) | on | default | A plane pad that finds no place for its via with a stub as wide as itself is tried once more with the stub a step narrower, where the pins beside it stand at exactly the clearance. |
| [`we.ripup.viaOwners`](../routing/index.md#we-ripup-viaowners) | on | default | A via in the way of an open connection gives way with every connection routed through it, not with one of them. |
| [`we.openAgain`](../drawing/index.md#we-openagain) | on | default | A drawing that breaks no rule and has connections open gets the rounds of negotiation a repair would have given it. |

## 2027-01-01

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.ends.onMiddle`](../widths/index.md#we-ends-onmiddle) | on | default | A pad whose box is as wide as the trace (a pin at an angle) gets a narrow end where the full-width trace on its middle would stand too near the copper beside it. |
| [`we.capOwnNet`](../drawing/index.md#we-capownnet) | on | default | The repair's push goes on past a gate that only traces of the trace's own net cross. |
| [`we.ends.rowBeside`](../widths/index.md#we-ends-rowbeside) | on | default | Two rows of two nets side by side: each pin at the seam gets an end that leaves room for the other's. |
| [`we.ends.rowFits`](../widths/index.md#we-ends-rowfits) | on | default | A pin in a row of its own net's pins gets a narrow end where the full-width trace, ending on that pin's middle, would stand too near the foreign pin beside the row. |
| [`we.slotBare`](../pads/index.md#we-slotbare) | on | default | A plated slot longer than its pad's copper, on a pad without a net, is kept clear of as a hole is, along all its length. |
| [`we.viaOffPads`](../routing/index.md#we-viaoffpads) | on | default | A custom rule's distance between a via's hole and a pad whatever their nets (`physical_hole_clearance`) is kept: those pads keep every via off. |
| [`we.edgeArcs`](../pads/index.md#we-edgearcs) | on | default | A round cut-out or notch of the board's edge is the circle or arc of the board file itself, not the DSN's straight pieces, which lie in the cut. |
| [`we.customHeld`](../pads/index.md#we-customheld) | on | default | A custom pad whose DSN shape falls short of its copper (round corners written as two straight pieces) takes the board file's own shape. |
| [`we.widthBeside`](../widths/index.md#we-widthbeside) | on | default | The most width a custom rule allows in an area or courtyard holds beside it as far as a track's copper reaches, as KiCad counts it. |
| [`we.drawnStroke`](../pads/index.md#we-drawnstroke) | on | default | The copper of a drawing's line on a copper layer is held whole: straight sides exactly, round corners as a polygon drawn round the true circle (they lay inside it as a buffer, and a trace rounding one came 0.9 um too near). |
| [`we.branches.viaEnd`](../widths/index.md#we-branches-viaend) | on | default | The area in which a plane pad's trace to a via of its net stays narrow reaches over the foreign pads beside that via, as the area at a pad does. |
| [`we.padArcs.sides`](../pads/index.md#we-padarcs-sides) | on | default | With `padArcs`: a pad is grown where the file's polygon falls short of an arc and nowhere else; its straight sides, and an oval the reader rounds itself, stay as they are. |
| [`we.atRule.exits`](../pads/index.md#we-atrule-exits) | on | default | A way out of a pad that keeps exactly the rule is one, for a trace that cannot be narrower (at the board's least width): the stub is held to the rule as the map is, not to the rule and the margin. |
| [`we.endsBeside`](../widths/index.md#we-endsbeside) | on | default | The end of a trace on a pad, and the stub from a plane's pad to its via, is narrow enough for the end on the pad beside it where a rule lets two pads of a part stand nearer than two traces may come. |
| [`we.outerPower`](../planes/index.md#we-outerpower) | on | default | An outer layer that the design types as power and that carries surface-mount pads is routed as a signal layer; `=false` keeps every layer typed power free of traces. |
| [`we.cutWiden`](../drawing/index.md#we-cutwiden) | on | default | A trace beside one that an area holds narrow (a wide net's end on a small pad) keeps its distance from the point where that one takes its whole width again. |
| [`we.keepEach`](../drawing/index.md#we-keepeach) | on | default | Of several traces side by side past a corner each keeps what the rules ask where it runs itself, not what they ask where the farthest of them runs. |
| [`we.keepParted`](../drawing/index.md#we-keepparted) | on | default | Where two traces part, each keeps its distance from the point where the other reaches its pad just beyond. |
| [`we.planes.keptOut`](../planes/index.md#we-planes-keptout) | on | default | A rule area that keeps zone fills out is left empty in every count of a plane's pieces, so that a plane cut at such an area is not called joined. |
| [`we.pairs.leaveWide`](../routing/index.md#we-pairs-leavewide) | on | default | With `we.pairs.leaveWays`: a pad that the laid pairs leave too little room for a trace of its own width keeps that much room round it, and the pairs are laid again. |
| [`we.inPadVias`](../routing/index.md#we-inpadvias) | on | candidate | A pad that no trace can leave on its own layer (the large pad in the middle of a part, on a net routed by traces) gets a via inside itself before the routing. |
| [`we.viaInPad`](../routing/index.md#we-viainpad) | not said | candidate | A via on a small pad that no trace can leave and no via fits beside (a ball of a fine ball grid) is the board owner's choice: `true` makes them, `false` leaves the pads open, and with neither the router ends before it routes and names the pads. |
| [`we.planes.inPad`](../planes/index.md#we-planes-inpad) | on | candidate | A large pad of a plane net with no place for its via beside it (a part's thermal pad, its pins all round it) gets the via inside itself. |
| [`we.planes.joinBeside`](../planes/index.md#we-planes-joinbeside) | on | candidate | After the routing, a plane pad still not joined to its plane is joined by a straight stub to a pad of its net right beside it that has its via or its plane. |
| [`we.planes.arraySites`](../planes/index.md#we-planes-arraysites) | on | default | The middles between the balls of an area array are places for a plane pad's via too: one is taken where the rays from the pad find no place. |

## 2026-12-31

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pairs.rowsTwoByTwo`](../routing/index.md#we-pairs-rowstwobytwo) | on | default | A part that is several two-row connectors in one footprint (a compute module) counts as those connectors for `pairs.channel`. |
| [`we.pairs.tune.low`](../routing/index.md#we-pairs-tune-low) | on | default | A pair's meander has low and long bumps and stands where the two lengths come apart, not one high bump on the first stretch with room. |
| [`we.neg.onePlan`](../routing/index.md#we-neg-oneplan) | on | default | In the negotiation a connection gets one plan a round, and its next plan in the next round. It came with [`gateOnce`](../routing/index.md#we-gateonce) for every search, the negotiation's too (`-Dwe.gateOnce=hard` is the day before's). |

## 2026-12-30

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pairs.fanTurn`](../routing/index.md#we-pairs-fanturn) | on | default | A pair may come out of its pins before a wall where it can turn off at once: into the space between a connector's two rows. |
| [`we.gateOnce`](../routing/index.md#we-gateonce) | on | default | A search takes no way that crosses one gap twice: such a way cannot be laid, and the search ended with nothing for it. First for the searches that lay a route to stay; since 2026-12-31 for those of the negotiation too. |

## 2026-12-29

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.mendPlaces`](../drawing/index.md#we-mendplaces) | on | default | What the drawing's repair rounds mended is kept place by place, not by the best round of the whole layer. |
| [`we.capPiece`](../drawing/index.md#we-mendplaces) | on | default | How far a mend may move a trace is reckoned to the side of its corridor itself, not to the line it lies on. |
| [`we.capEmpty`](../drawing/index.md#we-capempty) | on | default | A trace pushed away from something may go on until something real is in its way, not only past three empty gates. |
| [`we.cutLine`](../drawing/index.md#we-cutline) | on | default | Of two traces too near each other, where neither bends round anything that pushes the other, one is pushed away from the other's line itself. |
| [`we.repair.floor`](../drawing/index.md#we-repair-floor) | on | default | The repair narrows a gap to nothing at the least, not below: an empty gap no longer counts as over-full. |
| [`we.repair.replan`](../drawing/index.md#we-repair-replan) | on | candidate | Whether a repair round plans connections again; with `=false` that waits until the repairs are over. |
| [`we.repair.holds`](../drawing/index.md#we-repair-holds) | on | default | A gap the repair narrowed stays narrowed until the repairs are over, also when a via beside it changes. |
| [`we.areaEdge`](../exact/index.md#we-areaedge) | on | default | An item is in a custom rule's area only where KiCad has it in: from 0.5 um on for a rule area, 5 um for a part's courtyard. |
| [`we.check.viaRoom`](../tools/index.md#we-check-viaroom) | off | tool | Every kept answer of `viaRoom` a search uses is worked out again; one that differs stops the run. |

## 2026-12-28

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.viaPoints.exact`](../routing/index.md#we-viapoints-exact) | on | default | The search is offered a place for a via only where a via may stand: a point near other copper is judged itself, not by the 0.25 mm cell it lies in. |
| [`we.keepFits`](../drawing/index.md#we-keepfits) | on | default | A trace whose distance to a corner leaves it no place in the gap beside it keeps the distance the rules ask in the gap itself. |
| [`we.repair.tightest`](../drawing/index.md#we-repair-tightest) | off | candidate | After a drawing that breaks a rule, the repair narrows the tightest gate near the place, not the nearest. |
| [`we.repair.negotiate`](../drawing/index.md#we-repair-negotiate) | `adapt` | default | Which repair rounds after the drawing negotiate. `adapt`: every one until a negotiation of the variant ends no better than it began, after that only a round that begins with at most two connections open. `always`: every one, as before; `clean`: only with nothing open; `never`: none. (Tried as `we.x.repNeg`.) |

## 2026-12-27

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pairs.channelVias`](../routing/index.md#we-pairs-channelvias) | on | default | With `pairs`: a pair in the far row of a two-row connector gets its two vias between the rows, and the short traces from them to its pads, before anything else is placed there. |
| [`we.unvia.limit`](../routing/index.md#we-unvia-limit) | `1:4` | default | `SWEEPS:MOST`: the settle's pass that takes vias out goes over the connections at most SWEEPS times and tries only where at most MOST wires are in the way. The default since 2026-12-28; `3:12` is the pass as it was. |
| [`we.x.viaKeeps`](../routing/index.md#we-x-viakeeps) | off | candidate | A point is offered for a via only if the wires round a corner of its triangle still fit when that corner is itself a via. |
| [`we.viaRoom`](../routing/index.md#we-viaroom) | on | default | A point is offered for a via only if the gates from it to its triangle's corners will hold the wires there, reckoned as the commit reckons them. In the place of `x.viaKeeps`. |
| [`we.pairs.viaEnd`](../routing/index.md#we-pairs-viaend) | on | default | With `pairs`: a trace of the pair that would run past its own via and come back to it is cut at the via's ring and goes from there straight to the centre. |
| [`we.x.readable`](../routing/index.md#we-x-readable) | off | out | The finder took a route as its best only when the whole way to it could be put into the board. Taken out 2026-12-30: [`gateOnce`](../routing/index.md#we-gateonce) mends the search itself. |

## 2026-12-26

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pairs.cleanup`](../routing/index.md#we-pairs-cleanup) | on | default | Once the pairs are laid, each pair that was given a neck is laid once more by itself without it; kept if it is laid so and is no worse. |
| [`we.pairs.cleanup.slack`](../routing/index.md#we-pairs-cleanup) | 10 | knob | By how many mm a pair may come out worse with less neck and be kept so. |
| [`we.pairs.neckPitch`](../routing/index.md#we-pairs-neckpitch) | on | default | A pair's trace is narrow in a neck's area only where the pair has its narrow pitch: both traces narrow over the same stretch. |
| [`we.pairs.leadsFree`](../routing/index.md#we-pairs-leadsfree) | on | default | The leads from a pair's port to its pads do not pay for the other nets' lines they cross. |
| [`we.pairs.leadsWide`](../routing/index.md#we-pairs-leadswide) | on | default | The single traces from a pair's port to its pads are narrow only at a part where the pair was given a neck. |

## 2026-12-25

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.ends.shared`](../widths/index.md#we-ends-shared) | on | default | The nets of a row of fine pins, whose end areas are nearly the same, share one area. |
| [`we.ends.toNeck`](../widths/index.md#we-ends-toneck) | on | default | A part most of whose pads are only pinched gets no end areas: the neck inside its courtyard does it. |
| [`we.planes.mainVias`](../planes/index.md#we-planes-mainvias) | on | default | When the board is finished, a main path that goes into a plane gets as many vias as its width asks. |
| [`we.pours.overlap`](../planes/index.md#we-pours-overlap) | on | default | When the board is finished, a trace that only touches a zone of its net goes on into it, until the two overlap over the trace's width. |
| [`we.widen`](../widths/index.md#we-widen) | on | default | When the board is finished, the narrowed traces of the wide nets are made as wide as there is room for. |

## 2026-12-24

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pours.join`](../planes/index.md#we-pours-join) | off | candidate | A zone that a neighbour's pads only stick into, or that holds one pad of its net, is that net's copper: a trace may end anywhere on it. |
| [`we.lastTry`](../drawing/index.md#we-lasttry) | on | default | When the board is finished and tidied, each connection still open is tried once more round the copper as it is drawn. |
| [`we.pairs.shorten`](../routing/index.md#we-pairs-shorten) | off | candidate | A pair that came out far longer than the way between its ends is laid once more, with the pairs that stand in its short way; kept if it gains by length and lines crossed. |

## 2026-12-23

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.ownClearance`](../routing/index.md#we-ownclearance) | on | default | Where a net's via may stand goes by the net's own clearance, and the distance to the board's edge by what the project asks, not by the largest clearance of any net class. |
| [`we.ownClearance.vias`](../routing/index.md#we-ownclearance-vias) | on | default | Two routed vias keep the clearance their two nets ask, not the largest of any net class. |

## 2026-12-21

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.planes.spokeTraces`](../planes/index.md#we-planes-spoketraces) | on | default | A pad that its zone's fill will join by fewer spokes than KiCad asks gets short traces of its net into the fill, which KiCad counts as spokes; nothing of the routing moves (the default since 2026-12-22). |

## 2026-12-19

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.ses.arcs`](../drawing/index.md#we-ses-arcs) | on | default | The curves of the traces are written to the session as arcs where the drawing holds them as short straight pieces; the routing is the same (the default since 2026-12-22). |
| [`we.pairs.takeBack`](../routing/index.md#we-pairs-takeback) | off | candidate | When a pair is still not laid at the end of the pairs' stage, the necks that laid pairs were given for another pair's sake are taken back and the pairs laid once more; kept if more pairs are laid. |

## 2026-12-18

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.planes.offPads`](../planes/index.md#we-planes-offpads) | off | out | A pad's via down to its plane goes to the nearest place clear of every other pad of its net, and onto such a pad only where there is no other place. On the mainboard 3 to 6 connections more stay open for 4 or 5 vias fewer on a pad. |
| [`we.tidy.pass`](../drawing/index.md#we-tidy-pass) | on | knob | With `we.tidy`: `=false` leaves out the last pass over all of the board (ends that lead nowhere, vias off pads, traces pulled straight, corners rounded). |
| [`we.peephole.say`](../tools/index.md#we-peephole-say) | off | tool | The last tidying of the finished board says what it did and what it left. |

## 2026-12-17

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pairs.leftLoose`](../routing/index.md#we-pairs-leftloose) | off | out | Taken out the same day. A pair left out of the laying was routed as two loose nets while the pairs were laid, so that they left it a way. |
| [`we.pairs.channel`](../routing/index.md#we-pairs-channel) | on | default | A pair in the far row of a two-row connector starts under the near row, by a via pair in the channel beside its pins. |
| [`we.pairs.outward`](../routing/index.md#we-pairs-outward) | on | default | Where a pair's two ways tie, an end facing into its own part goes last; a port may stand behind the other end's start where nothing else serves. |
| [`we.pairs.portLeads`](../routing/index.md#we-pairs-outward) | on | default | The port of an end with more pads is placed by its leads to them. |
| [`we.pairs.moveVias`](../routing/index.md#we-pairs-movevias) | on | default | A pair not laid for a gap at one of the router's own plane vias is laid again with those vias kept off it. |
| [`we.pairs.leaveWays`](../routing/index.md#we-pairs-leaveways) | on | default | The balls the laid pairs shut in have their way out kept free, and the pairs are laid again round it (the default since 2026-12-19). |
| [`we.pairs.leavePads`](../routing/index.md#we-pairs-leavepads) | off | out | Taken out on 2026-12-19. With `we.pairs.leaveWays`: the same for the pins of other parts that the laid pairs leave no place for a via. |
| [`we.boneOffMiddle`](../routing/index.md#we-boneoffmiddle) | on | default | A ball that finds the middle of every gap round it taken gets its via beside a middle, where one fits (the default since 2026-12-19). |
| [`we.keptNoBone`](../routing/index.md#we-keptnobone) | off | out | Taken out on 2026-12-19. A ball whose net is joined already by copper that is kept got no way out and no dog-bone. |
| [`we.t9.cutCopper`](../drawing/index.md#we-t9-cutcopper) | off | candidate | The drawing's repair also gives a disc to a trace too near a pad or other fixed copper. |
| [`we.tidy`](../drawing/index.md#we-tidy) | on | default | The finished board is tidied: ways out and dog-bone vias that nothing uses are left out, traces that turn back at the end of a way out are pulled straight; and, since 2026-12-18, over all of the board ends that lead nowhere go, vias are moved off pads, traces are pulled straight and corners rounded. The default since 2026-12-18. |
| [`we.giveBack.rest`](../drawing/index.md#we-giveback-rest) | on | default | One broken rule no longer keeps every narrowed gate narrow at the end: only those its traces pass (the default since 2026-12-19). |

## 2026-12-15

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.t9.repSettle`](../drawing/index.md#we-t9-repsettle) | on (off with `--fast`) | default | A repair round ends with the whole settle, not the plain legalise (the default since 2026-12-16). |

## 2026-12-14

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.t9.redraw`](../tools/index.md#we-t9-redraw) | off | tool | A run gone on from a repair round's checkpoint draws its routing again, lists the violations, and ends. |
| [`we.t9.redraw.net`](../tools/index.md#we-t9-redraw-net) | off | tool | With `t9.redraw`: the gates of one net's wires. |
| [`we.t9.redraw.out`](../tools/index.md#we-t9-redraw-out) | off | tool | With `t9.redraw`: the drawing written to a file. |
| [`we.t1.splitPairs`](../tools/index.md#we-t1-splitpairs) | off | tool | With `t1.split`: cuts between two pieces of copper near a violation, to find gaps no gate measures. |
| [`we.t9.discs`](../tools/index.md#we-t9-discs) | off | tool | A wire's discs at each pull of the drawing, and what its trace touched. |
| [`we.t9.cutOpposite`](../drawing/index.md#we-t9-cutopposite) | off | candidate | A repair disc no larger than leaves room between it and the discs the trace touches on its other side. |
| [`we.t9.cutBeyond`](../drawing/index.md#we-t9-cutbeyond) | off | candidate | A repair disc pushed past the other traces that bend round the same corner. |

## 2026-12-13

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pairs.waysFirst`](../routing/index.md#we-pairs-waysfirst) | off | out | Taken out the same day. With `pairs.alone`: the ways out and dog-bones of the area arrays laid on the whole board first, and the pairs laid first leave the other nets' ones their room. |
| [`we.pairs.turnNeeded`](../routing/index.md#we-pairs-turnneeded) | on | candidate | With `pairs.alone`: a pair that cannot be laid is laid again with a lead turned round the other net's pad at a fanned-in end, until no pair left open was laid without the turn. |
| [`we.holesMoved`](../routing/index.md#we-holesmoved) | on | default | A routed via that is moved keeps its hole from the other routed vias' holes as a new via does. |

## 2026-12-12

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pairs.others`](../routing/index.md#we-pairs-others) | 10 (the default since 2026-12-13) | default | With `pairs.alone`, a trial: the pairs, laid first, pay for each straight line of the other nets they cross on a layer both its ends are on. |
| [`we.pairs.neckNeeded`](../routing/index.md#we-pairs-neckneeded) | on | candidate | With `pairs.alone`: a pair not laid at its full width is laid again narrowed at one end only, inside that part's pin field; pairs in its way there too. |

## 2026-12-11

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pairs.alone`](../routing/index.md#we-pairs-alone) | on | candidate | With `pairs`: the pairs are laid first, alone on the board, and kept; the rest is routed round them. |
| [`we.pairs.stop`](../routing/index.md#we-pairs-stop) | on | candidate | With `pairs.alone`: a pair that cannot be laid stops the run after the pairs, saying which, where and why. |
| [`we.pairs.only`](../routing/index.md#we-pairs-only) | off | tool | With `pairs.alone`: the run ends after the pairs are laid, its SES the laid pairs alone. |

## 2026-12-10

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.holesApart`](../routing/index.md#we-holesapart) | on | default | A via's hole keeps the hole-to-hole distance from the holes of other nets' vias, where their rings are so narrow that the copper's clearance does not. |
| [`we.pairs.wayOn`](../routing/index.md#we-pairs-wayon) | on | default | With `pairs`: a fanned-in pair does not meet at a place shut in by gaps the pair cannot pass. |
| [`we.pairs.turn`](../routing/index.md#we-pairs-turn) | off | candidate | With `pairs`, a trial: where a fanned-in end's pads stand in the other order than the pair asks there, one lead goes round the other net's pad. |
| [`we.pairs.turnSide`](../routing/index.md#we-pairs-turn) | 6 | knob | With `pairs.turn`: how far to either side the turned end's place is looked for, in steps of 0.25 mm. |
| [`we.planes.stubs`](../planes/index.md#we-planes-stubs) | off | candidate | A trial, with `--fanout-last`: the vias that join pads to their net's plane are laid in the routing when a variant has routed, each with a short trace from its pad. |
| [`we.planes.stubs.debug`](../planes/index.md#we-planes-stubs-debug) | off | tool | With `planes.stubs`: each round's line as it happens, with the pads without a place counted by reason. |
| [`we.planes.stubs.first`](../planes/index.md#we-planes-stubs-first) | off | tool | With `planes.stubs`: `=FILE` of pad names; those pads get their via before the routing. |
| [`we.planes.stubs.near`](../planes/index.md#we-planes-stubs-near) | 1.0 | knob | With `planes.stubs`: mm by the round; a violation that names no stub is laid to every stub this near a trace it names. |
| [`we.planes.stubs.reach`](../planes/index.md#we-planes-stubs-reach) | 3.0 | knob | With `planes.stubs`: mm from the pad within which a place for its via is looked for. |
| [`we.planes.stubs.rounds`](../planes/index.md#we-planes-stubs-rounds) | 4 | knob | With `planes.stubs`: rounds in which a pad whose via broke a rule is tried at another place. |
| [`we.planes.stubs.tries`](../planes/index.md#we-planes-stubs-tries) | 8 | knob | With `planes.stubs`: places tried for one pad in one round. |

## 2026-12-08

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.pairs.again.passes`](../routing/index.md#we-pairs-again) | 2 | knob | With `pairs.again`: at most N further routings (1 halves the time beyond the first routing). |
| [`we.pairs.faceApart`](../routing/index.md#we-pairs-faceapart) | off | out | Taken out on 2026-12-09. With `pairs`: K; of the two ways a pair's ends may face, the one that turns no end towards another pair's end straight across within K widths goes first. |
| [`we.pairs.neck`](../routing/index.md#we-pairs-neck) | off | candidate | With `pairs`: inside a rule area whose custom rules let the pair's traces be narrower or closer together, the pair is routed and drawn narrower there. |

## 2026-12-07

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.viaPitches`](../routing/index.md#we-viapitches) | 46 | default | Now the default (it was 0, a via at 170 pitches): a via costs 46 median pad pitches of trace in every search. |
| [`we.pairs.again`](../routing/index.md#we-pairs-again) | off | candidate | With `pairs`: where pairs routed as one wide net stay open, the board is routed again with those pairs as two loose nets each, and the routing with the fewest connections open is kept. |
| [`we.pairs.boneFirst`](../routing/index.md#we-pairs-bonefirst) | on (since 2026-12-12) | candidate | With `pairs`: an end of a pair whose balls lie in a ball array, one of them three rings deep or more, starts at a port on a layer below, and both balls get a dog-bone; the lead-ins run from the dog-bones' vias to the port. |
| [`we.pairs.viaAhead`](../routing/index.md#we-pairs-viaahead) | -0.5 (since 2026-12-12) | candidate | With `pairs`: COS (-1 to 1) keeps the search from offering a pair's wide net a via point at which the straight way in from its pad and the straight way on to the goal turn sharper than that cosine, so that fewer plans are made only to be refused by `pairs.noTurnBack`. |

## 2026-12-06

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.x.hist`](../routing/index.md#we-x-hist) | off | out | A new via site's gates start without the history price of the site that had their numbers before (T1). |
| [`we.x.hold`](../routing/index.md#we-x-hold) | on | default | The settle's first legalising leaves the connections it was told to hold open too (N1) (the default since 2026-12-23). |
| [`we.x.paths`](../routing/index.md#we-x-paths) | on | default | Undoing a commit that made a via works out again the stored gate paths of the other wires that via had moved (C1) (the default since 2026-12-23). |
| [`we.x.restore`](../routing/index.md#we-x-restore) | on | default | A restore that gives a via site another net counts as a change of the map, for the caches kept by that count (C5) (the default since 2026-12-23). |
| [`we.x.catchUp`](../routing/index.md#we-x-catchup) | on | default | A route read back from an earlier search's reach first brings the map's transitions up to date (T5) (the default since 2026-12-23). |
| [`we.x.viaApart`](../routing/index.md#we-x-viaapart) | off | out | A new via keeps from each via there is by that via's own size, not by the largest via of any net (X2). |
| [`we.placeLog`](../tools/index.md#we-placelog) | off | tool | Counts what becomes of every plan given to be placed (placed at which plan, refused and why, given up), printed at the end. |
| [`we.pairs.startTurn`](../routing/index.md#we-pairs-startturn) | -0.5 | knob | With `pairs`: a route that leaves its end forward and swings back behind the pads beyond the outer pad goes round the end: not taken for P and N crossing. |
| [`we.pairs.tune.round`](../routing/index.md#we-pairs-tune-round) | on | default | With `pairs.tune`: a meander's corners are quarter circles (its tops and turns half circles), not square. |
| [`we.viaPitches.late`](../routing/index.md#we-viapitches-late) | 0 | out | Taken out on 2026-12-08. K > 0, with `viaPitches`: the dear via for the first routes and the first K rounds of the negotiation (or all of it, when it ends sooner), the cheap one for everything after. |

## 2026-12-05

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.tieDeclared`](../pads/index.md#we-tiedeclared) | on | default | Copper of a footprint that joins two pads of different nets is a net tie only where the footprint declares one (`net_tie_pad_groups`), as in KiCad; else it stays whole, copper of no net that the pads' own traces keep clear of too. |
| [`we.viaPitches`](../routing/index.md#we-viapitches) | 0 | candidate | N > 0: a via costs N median pad pitches of trace in every search, in place of 170. |
| [`we.cutBones.whole`](../drawing/index.md#we-cutbones-whole) | on | default | A way out whose routes join it only at its ball (a trace straight onto the ball) is left out: none of it leads anywhere (mainboard PCIE_MPU_TX_P at U1-B8, 1.5 mm dangling). |
| [`we.layerDir`](../routing/index.md#we-layerdir) | 0 | out | K > 0: each routed layer gets a direction (across or up and down, alternating, or as `we.layerDir.layers` names them), and a millimetre a search moves across it costs K more. |
| [`we.layerDir.layers`](../routing/index.md#we-layerdir-layers) | (alternate) | knob | With `layerDir`: `F.Cu:h,B.Cu:v`; h across, v up and down, - none. |
| [`we.pairs.first`](../routing/index.md#we-pairs-first) | off | candidate | With `pairs`: a pair's connection is placed and routed again before those of single nets; one run of the whole mainboard laid fewer pairs with it (4 of 9, 7 without). |
| [`we.pairs.keepExits`](../routing/index.md#we-pairs-keepexits) | on | default | With `pairs`: the vias to the planes, placed on the empty board, keep out of the way the pair's trace leaves each end (its width, as far as its width), else no trace could leave a fanned end among ground pins. |
| [`we.pairs.short`](../routing/index.md#we-pairs-short) | 5 | default | With `pairs`: a pair that cannot be laid as one, all of whose pads lie within this many mm of each other, is routed as two loose nets with a warning instead of being left open (0: never). |
| [`we.pairs.trimVia`](../routing/index.md#we-pairs-trimvia) | on | default | With `pairs`: where a piece of the pair starts or ends at a via, its line is taken straight from the via's centre to its first point outside the via before the two traces are offset from it. |

## 2026-12-04

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.cutBones`](../drawing/index.md#we-cutbones) | on | default | A BGA's way out whose ball is joined by a trace ending on the way out's side, not at its end, is drawn only as far as the farthest such trace meets it: the rest would lead nowhere (mainboard PCIE_MPU_TX_P at U1-B8: 1.07 mm, a dangling track in KiCad). |
| [`we.pairs`](../routing/index.md#we-pairs) | on | default | Differential pairs are routed as pairs: each pair as one wide trace, laid afterwards as its two traces at the gap (the default since 2026-12-16). |
| [`we.pairs.check`](../routing/index.md#we-pairs-check) | on | default | With `pairs`: a pair's copper as it will be drawn is measured against all other copper by the rules where it is (the custom rules, the classes) before the pair is kept; a pair that breaks one is left open and reported. |
| [`we.pairs.debug`](../routing/index.md#we-pairs-debug) | off | tool | With `pairs`: where a pair's two traces could not be laid, where and how much of a trace left the room of the wide one. |
| [`we.pairs.fan`](../routing/index.md#we-pairs-fan) | on | knob | With `pairs`: an end whose pads are not side by side with a clear way out is fanned in (see below); off, such a pair is left out. |
| [`we.pairs.fanExit`](../routing/index.md#we-pairs-fanexit) | 1.0 | knob | With `pairs`: how far ahead of a fan-in place the way must be free for the wide trace, in its width (was 0.5; at 1.0 mainboard ETH_TRD0 no longer faces the 0.74 mm gap between two pins of the jack's next row). |
| [`we.pairs.joinNear`](../routing/index.md#we-pairs-joinnear) | on | default | With `pairs`: a port's lead left open whose two ends lie at most 1 mm apart is joined by a straight piece where that keeps the clearance (see below). |
| [`we.pairs.locals`](../routing/index.md#we-pairs-locals) | on | default | With `pairs`: the nets made for the routing of a pair (its wide net, the leads to its ports) are to the custom rules of the class and name of the net they stand for (mainboard: a pair's leads keep the pairs' 0.2 mm in the U1 escape area, where every other net may come to 0.15). |
| [`we.pairs.loose`](../routing/index.md#we-pairs-loose) | off | knob | With `pairs`: a pair that cannot be routed as one (its pads not side by side at both ends) is routed as two nets by themselves instead of being left open. |
| [`we.pairs.noTurnBack`](../routing/index.md#we-pairs-noturnback) | on | default | With `pairs`: a pair's route may not turn by more than 90 degrees at a via (the sharpest turn its two vias are spaced for), judged by the trace pulled taut through the route's gates; the search plans again without that via. |
| [`we.pairs.portReach`](../routing/index.md#we-pairs-portreach) | 8 | knob | With `pairs`: mm past an end's pads a port is looked for. |
| [`we.pairs.ports`](../routing/index.md#we-pairs-ports) | on | knob | With `pairs`: an end that no straight way out or fan-in serves, or with more pads of the pair's nets near it, starts at a port (see below); off, such a pair is left out. |
| [`we.pairs.swap`](../routing/index.md#we-pairs-swap) | off | knob | With `pairs`: where it lets a pair's two ends face each other better, P and N change places at a connector's end (a part J, P, X, CN or CON and a number, its two pins near each other). |
| [`we.pairs.tune`](../routing/index.md#we-pairs-tune) | on | knob | With `pairs`: the shorter trace of a pair over its skew limit is lengthened by a meander (see below). |
| [`we.pairs.tune.high`](../routing/index.md#we-pairs-tune-high) | 1.0 | knob | With `pairs.tune`: mm, the highest bump of a meander. |
| [`we.pairs.wrap`](../routing/index.md#we-pairs-wrap) | on | default | With `pairs`: where a pair turns at a via, the side on the outside of the turn, which passes the other net's via, is bent round that via at the clearance. |

## 2026-12-03

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.asDrawn`](../tools/index.md#we-asdrawn) | off | tool | At six points after the first drawing, the state is drawn again from a copy and compared with the drawing in hand: is the drawing still the state's? The state is put back. |
| [`we.atRule`](../map/index.md#we-atrule) | on | default | A passage exactly as wide as the rules ask takes its trace: the map, the capacity, the drawing and the routed vias at the rule itself. |
| [`we.atRule.open`](../map/index.md#we-atrule-open) | 0.0005 | knob | With `atRule`: by how much (mm) the map's copper is grown less than the rule. |
| [`we.giveBack.drawn`](../drawing/index.md#we-giveback-drawn) | on | default | After the narrowed gates get their room back (`Router.giveBack`), the board is drawn again, and the room stays given back only if that drawing is clean. |
| [`we.planes.count`](../planes/index.md#we-planes-count) | on | default | At the end of every run, a report of what the routing leaves of each plane net that has a pour: the pour's fill (its outline less every other net's copper grown by the clearance, less what is narrower than the zone's least width), each pad joined to it directly or by the thermal spokes that are left, the pads in groups, the pads cut off named. |
| [`we.planes.dear`](../planes/index.md#we-planes-dear) | 1 | candidate | K > 1: on a layer that holds the only pour of a plane net, over half the board, another net's trace counts K times its length in every search. |
| [`we.planes.debug`](../planes/index.md#we-planes-debug) | off | tool | `=NET`: each piece of that net's fill, with its area and bounds, printed. |
| [`we.planes.join`](../planes/index.md#we-planes-join) | on | default | A group of a plane net's pads that the routing has cut off is a connection to route. |
| [`we.planes.joinNear`](../planes/index.md#we-planes-joinnear) | 3, 6, on | knob | With `planes.join`: besides the spanning tree's joins, each pad has a waiting join to this many nearest pads of its net. |
| [`we.planes.joinRescue`](../planes/index.md#we-planes-joinrescue) | 3, 6, on | knob | With `planes.join`: a join for which no way had room is given one by `Ripup.rescue` (what of the router's own is in its way goes out, the join goes in, they are put back where they fit), kept only if the board then draws clean and nothing is open that was not. |
| [`we.planes.joinRounds`](../planes/index.md#we-planes-joinrounds) | 3, 6, on | knob | With `planes.join`: rounds of counting and placing, at most. |
| [`we.replan.more`](../routing/index.md#we-replan-more) | 0 | knob | N > 0: a connection the settle plans again may take N more vias than it has, each only where it saves `replan.worth` pitches of trace; one without a via that is over 1.25 times its straight line is planned again too. |
| [`we.replan.worth`](../routing/index.md#we-replan-worth) | 30 | knob | With `replan.more`: what each added via must save, in pitches of trace. |

## 2026-12-02

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.arrayMarks`](../pads/index.md#we-arraymarks) | on | default | A ball-grid part is taken for an array also where its footprint has pads of no net off the lattice of its balls (corner marks). |
| [`we.endsLeast`](../widths/index.md#we-endsleast) | on | default | Such an end may be as narrow as the board's least width, not only down to the board's own trace width (PCBWorld 0071: every trace 2 mm, a pad of 1.9 mm). |
| [`we.grownBase`](../map/index.md#we-grownbase) | on | default | Near the edge of a rule area, a gate's room, and what a drawn wire keeps from a vertex, are counted for the trace width the copper there was in fact grown for. |
| [`we.grownSites`](../map/index.md#we-grownsites) | off | out | With `grownBase`: a via site's vertices carry the board's base width. |

## 2026-12-01

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.bridge.merged`](../pads/index.md#we-bridge-merged) | on | default | Two pads of one net so near that the map merges their grown copper are joined by a straight trace before routing, where the trace lies within what the two pads shut off already (PCBWorld 0034). |
| [`we.cornerCut`](../map/index.md#we-cornercut) | on | default | A square corner of a grown shape is cut where the true, round offset is, not a tenth of the growth outside it. |
| [`we.endsAlways`](../widths/index.md#we-endsalways) | on | default | A trace wider than the pad it ends on is narrowed near the pad (`Router.ends`) also on a board whose KiCad files hold no local rules. |
| [`we.mitreLimit`](../map/index.md#we-mitrelimit) | 1.1 | knob | With `cornerCut=false` only: how far a grown corner may stand out, in growths, before it is cut flat. |
| [`we.neckShut`](../widths/index.md#we-neckshut) | on | default | Where a part's pads cannot be reached at the default width, the nets that end inside its courtyard are narrowed there: halfway to the board's least width if that reaches them, else to it (PCBWorld 0024). |
| [`we.ringApart`](../widths/index.md#we-ringapart) | off | out | With `neckShut`: the pads of one net on such a part are each joined from outside it, not to each other (0024's ring of four ground bars). |
| [`we.roundPads`](../pads/index.md#we-roundpads) | on | default | A round pad's 16-sided polygon lies with a side, not a corner, towards its neighbours in a row, a column or a diagonal. |
| [`we.t9.guardOnward`](../drawing/index.md#we-t9-guardonward) | on | default | A wire is kept off the point where another net's wire leaves its pad only where its own way goes by that point. |
| [`we.t9.repOld`](../drawing/index.md#we-t9-repold) | `all`, `as`, `all`, `route` | out | `skip`: the repair's negotiation leaves alone what was open before the drawing. |
| [`we.viaWideEnd`](../widths/index.md#we-viawideend) | on | default | A via keeps other nets' traces as far off as the trace of its net that ends on it needs, where that trace is wider than the via (PCBWorld 0099: a 2.06 mm trace on a 0.889 mm via). |
| [`we.wideNarrow`](../widths/index.md#we-widenarrow) | 0 | knob | K > 0: a trace wider than the board's base trace pays K times the highest price of an over-full gate for each gate that a base trace fits and it does not. |

## 2026-11-29

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.bridge`](../pads/index.md#we-bridge) | on | default | A pad no trace can leave is joined by a straight trace at its net's width to the nearest pad of its net, where that keeps every clearance (blinkSP1 58 of 58). |
| [`we.edgeAnchor`](../pads/index.md#we-edgeanchor) | on | default | A pad that lies across the board's edge (an edge connector's contact) is joined in the middle of its copper on the board, not at its centre, from which every stub crosses the edge. |
| [`we.exact`](../exact/index.md#we-exact) | off | candidate | The step on the kept routing, after smoothing. |
| [`we.exact.chain`](../exact/index.md#we-exact-chain) | on | knob | A trace squeezed between one that cannot move and a third: the push passed on along the chain. |
| [`we.exact.debug`](../exact/index.md#we-exact-debug) | off | tool | Each edge violation seen, with the trace's corners near it, printed. |
| [`we.exact.early`](../exact/index.md#we-exact-early) | on | default | The step after each drawing of a layer, inside the drawing's rounds. |
| [`we.exact.earlyMost`](../exact/index.md#we-exact-earlymost) | 0.005, 0.02 | knob | mm: the most the early step pushes. |
| [`we.exact.live`](../exact/index.md#we-exact-live) | on | knob | The check's indexes kept between pushes (`Drc.Live`). |
| [`we.exact.local`](../exact/index.md#we-exact-local) | on | knob | A push measured from the trouble near the violation only. |
| [`we.exact.most`](../exact/index.md#we-exact-most) | 0.005, 0.02 | knob | mm: the most a trace may be short and still be pushed by the late step; deeper is the repair's matter. |
| [`we.exitEdge`](../pads/index.md#we-exitedge) | off | candidate | The windows of a pad's edge from which a stub may leave keep the board's edge as well. |
| [`we.inflateOutside`](../map/index.md#we-inflateoutside) | on | knob | With `inflateRound`: the corners round the true offset (outside it). |
| [`we.inflateRound`](../map/index.md#we-inflateround) | 0, off | out | N > 0: round corners of N segments a quarter in place of cut ones, the corners on the true offset (8 was measured). |
| [`we.inflateRoundAll`](../map/index.md#we-inflateroundall) | 0, off | out | With `inflateRound`: every item round, not only where two corners close a passage. |
| [`we.inflateRoundMap`](../map/index.md#we-inflateroundmap) | off | tool | Measurements of where round corners count: only the map's items round, or only the other grown shapes (anchors, teardrops). |
| [`we.inflateRoundOther`](../map/index.md) | off | tool | Measurements of where round corners count: only the map's items round, or only the other grown shapes (anchors, teardrops). |
| [`we.inflateTangent`](../map/index.md#we-inflatetangent) | on | knob | With `inflateRound`: a convex polygon offset by hand, its sides at exactly the growth and only its corners standing out. |
| [`we.padArcs`](../pads/index.md#we-padarcs) | on | default | A pad with rounded corners is as large as its copper, not as the polygon the DSN gives. |
| [`we.severity`](../pads/index.md#we-severity) | on | default | A rule the KiCad project sets to "ignore" in its rule severities is not kept, as KiCad does not check it: the hole clearance not at all, the edge clearance at 0.001 mm (copper stays on the board), the solder-mask bridge check not either. |

## 2026-11-28

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.neg.longFirst`](../routing/index.md#we-neg-longfirst) | off | out | The main negotiation reroutes the longer connections first. |
| [`we.neg.stall`](../routing/index.md#we-neg-stall) | 8 | default | The main negotiation stops after this many rounds without a better state. |
| [`we.negLog`](../tools/index.md#we-neglog) | off | tool | Each round of the main negotiation writes its over-full gates to `DIR/neg-v{variant}.txt`, one line a round: `round R`, then `layer:gate:x:y:load:cap:wires` per gate. |
| [`we.oldText`](../pads/index.md#we-oldtext) | off | out | Copper text boxed as before: every character as wide as one fixed figure. |
| [`we.stageTimes`](../tools/index.md#we-stagetimes) | off | tool | Each stage line ends with the seconds since the JVM started; a run of one variant, which is in no race, says its stages on the error stream at its end. |
| [`we.stopAt`](../tools/index.md#we-stopat) | off | tool | The first drawing is the result: no repair, no drop, no refine, no last fill; the SES may break rules. |
| [`we.t9.ownVias`](../routing/index.md#we-t9-ownvias) | on | default | A plan's new vias keep the hole-to-hole distance between each other (a route went down and up again with its two vias 0.176 mm apart, the holes overlapping). |
| [`we.t9.repBlk`](../drawing/index.md#we-t9-repblk) | `all`, `as`, `all`, `route` | out | `new`: the repair rips the blockers only of what it opened itself, not of what the routing had left open. |
| [`we.t9.repLegal`](../drawing/index.md#we-t9-replegal) | `try` (`rip` with `--fast`) | default | How the repair legalises. |
| [`we.t9.repOrder`](../drawing/index.md#we-t9-reporder) | `all`, `as`, `all`, `route` | out | `viol`: the repair's negotiation routes the connections in a violation first. |
| [`we.t9.repRip`](../drawing/index.md#we-t9-reprip) | `all`, `as`, `all`, `route` | out | `excess`: an over-full gate in the repair's negotiation loses only its excess, the neighbours before the violators. |
| [`we.t9.settleLegal`](../routing/index.md#we-t9-settlelegal) | `rip` | out | `try`: before the settle rips an over-full gate's wires, each is tried elsewhere with room on every gate. |

## 2026-11-26

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.check.vias`](../tools/index.md#we-check-vias) | off | tool | After every change, two vias of different nets nearer than their clearance are printed once, with the change that brought them there. |
| [`we.t1.apex`](../drawing/index.md#we-t1-apex) | off | out | Each wire keeps clear of the far corner beyond the side of each of its triangles that it does not cross. |
| [`we.t1.corridor`](../drawing/index.md#we-t1-corridor) | on | default | A disc the drawing's repair adds is a wish, held only as far as the wire's corridor lets it move. |
| [`we.t1.corridorDebug`](../tools/index.md#we-t1-corridordebug) | off | tool | Each disc the corridor cap held back, and why (a gate not crossed, a gate crossed beyond the way, copper). |
| [`we.t1.corridorEmpty`](../drawing/index.md#we-t1-corridorempty) | 3 | knob | With `t1.corridor`: how many empty triangles beyond its corridor a trace may bulge into. |
| [`we.t1.cutCap`](../drawing/index.md#we-t1-cutcap) | off | out | The repair passes a disc on along the gate only to wires that come within it, never past one a wire has there. |
| [`we.t1.cutRoom`](../drawing/index.md#we-t1-cutroom) | off | out | A repair disc only where the corridor has room for it. |
| [`we.t1.drawDump`](../tools/index.md#we-t1-drawdump) | off | tool | Pictures of the first violations with room, for reading. |
| [`we.t1.drawDumpMost`](../tools/index.md#we-t1-drawdumpmost) | off | tool | With `t1.drawDump`: at most N pictures (16). |
| [`we.t1.drcRounds`](../drawing/index.md#we-t1-drcrounds) | 8 | default | Rounds of the router's repair after a drawing broke a rule (was 4 until 2026-11-26; rounds 5 to 8 take the last violations away and open nothing). |
| [`we.t1.gentle`](../drawing/index.md#we-t1-gentle) | off | out | The repair does not negotiate: the gates narrowed at the violations are legalised, and nothing else moves. |
| [`we.t1.near`](../drawing/index.md#we-t1-near) | off | out | Discs from the map's corners near a trace that its own triangles do not give it. |
| [`we.t1.nearExits`](../drawing/index.md#we-t1-nearexits) | off | out | With `t1.near`: the near discs also where other traces leave their pads. |
| [`we.t1.penLoad`](../drawing/index.md#we-t1-penload) | on | default | `penalise` narrows only a gate the wires take room on. |
| [`we.t1.portal`](../drawing/index.md#we-t1-portal) | off | out | A trace the repair's discs push out of its corridor loses the nearest such disc. |
| [`we.t1.relaxRounds`](../drawing/index.md#we-t1-relaxrounds) | 4 | knob | The drawing's own repair rounds: after a drawing of a layer, discs are added where it broke a rule and the layer is drawn again, at most this many times. |
| [`we.t1.relaxWhy`](../tools/index.md#we-t1-relaxwhy) | off | tool | Why the drawing's repair left what it left. |
| [`we.t1.repairOrder`](../drawing/index.md#we-t1-repairorder) | off | out | In the repair's negotiations, the wires just ripped are placed before the connections that were open. |
| [`we.t1.split`](../tools/index.md#we-t1-split) | off | tool | For each violation of the first drawing: is the room there? A straight cut is laid through the place, from copper to copper; if more traces cross it than it holds, the topology cannot be drawn (`noroom`, the count was wrong); otherwise the drawing failed to find room that is there (`room`). |
| [`we.t1.splitAll`](../tools/index.md#we-t1-splitall) | off | tool | The room check at every repair round too, and how many of a round's violations were in the first drawing already. |
| [`we.t1.splitList`](../tools/index.md#we-t1-splitlist) | off | tool | With `t1.split`: up to N violations listed one by one. |
| [`we.t1.splitStuck`](../tools/index.md#we-t1-splitstuck) | off | tool | With `t1.splitAll`: for a violation that stood since the first drawing, which gate `penalise` would narrow and where that stands. |
| [`we.t1.viaBlame`](../tools/index.md#we-t1-viablame) | off | tool | For each open connection whose way is shut at a gate with one of the router's vias at an end: would it go in if that via's connections were lifted and put back? Tried on a copy, by count only; nothing is drawn. |
| [`we.t1.withdraw`](../drawing/index.md#we-t1-withdraw) | off | out | A wire that a repair round made worse loses the repair's discs, for good. |
| [`we.t1.withdrawLast`](../drawing/index.md#we-t1-withdrawlast) | off | out | With `t1.withdraw`: only the discs the last round added are taken back. |
| [`we.t9.newOpen`](../tools/index.md#we-t9-newopen) | off | tool | Per repair round: how many connections it opened, how many of them were in a violation, how many it routed again. |
| [`we.t9.replay`](../drawing/index.md#the-replay) | off | tool | After the first drawing, the repair and the steps after it are run again with other switch values, each variant, and the results compared. |

## 2026-11-24

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.t1.bestRepair`](../drawing/index.md#we-t1-bestrepair) | off | out | The repair round that would leave fewest open, once what breaks a rule is dropped, is the one gone on from. |
| [`we.t1.blockers`](../routing/index.md#we-t1-blockers) | off | out | When what blocks an open connection is ripped: 0 always, 1 not in the repair's negotiations, 2 only when no gate is over-full. |
| [`we.t1.cap`](../routing/index.md#we-t1-cap) | off | out | The main negotiation's price cap, in crossing penalties (0: as the cost parameters say). |
| [`we.t1.dump`](../tools/index.md#we-t1-dump) | off | tool | At the end of the main negotiation, each gate still over-full in the stage log: its layer, middle, load and capacity, its nets, and what its two ends belong to. |
| [`we.t1.hist`](../routing/index.md#we-t1-hist) | off | out | The main negotiation's history step (0: as the cost parameters say). |
| [`we.t1.judge`](../routing/index.md#we-t1-judge) | off | out | N > 0: every N rounds the negotiation's state is judged by legalising it, and the best judged is kept. |
| [`we.t1.judgeStall`](../routing/index.md#we-t1-judgestall) | off | out | With `t1.judge`: the stall counts rounds without a better judged one. |
| [`we.t1.kinds`](../tools/index.md#we-t1-kinds) | off | tool | Each stage line with a drawing says its violations by kind and by how short they are (under 5 um, 30 um, 100 um, more) and between whom. |
| [`we.t1.ripExcess`](../routing/index.md#we-t1-ripexcess) | off | out | An over-full gate loses only as many wires as it is over by, not all. |
| [`we.t1.squeeze`](../routing/index.md#we-t1-squeeze) | off | out | N > 0: a via that squeezes a wire alone on a gate under one trace wide for N rounds has its connection ripped. |
| [`we.t1.viaRoom`](../routing/index.md#we-t1-viaroom) | off | out | N > 0: a via keeps room for N wires from each corner of its triangle. |

## 2026-11-21

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.check.locate`](../tools/index.md#we-check-locate) | off | tool | After every update the cells of the point index are compared with a fresh sort of all triangles. |

## 2026-11-10

| Switch | Default | Status | What it does |
|---|---|---|---|
| [`we.check`](../tools/index.md#we-check) | off | tool | After each step, every layer's state is compared with its map; a state that has come apart throws. |
| [`we.check.local`](../tools/index.md#we-check-local) | off | tool | The wires on the map's edges that changed since they were last checked are checked again. |
