---
menu:
  sort: 50
---
# Drawing and repair

[All switches](../index.md)

Routing ends with a topology: which way round each obstacle every wire goes. The drawing (`realize.Relax`) gives
each wire coordinates by pulling it taut against discs at the map's vertices it passes ([how the router routes](../../routing-explained/index.md),
section 10). The traces are then checked (`realize.Drc`). What breaks a rule is mended in two loops: the
drawing's own (more discs, drawn again) and the router's repair (the gates at the violations narrowed, the
wires negotiated and legalised again, drawn again). What still breaks a rule after that is dropped and left
open. This is where to-do item T9 ("the drawing") works, and where most of the spread between runs arises.

![The drawing, the repair, and the switches at each step](sw-repair.svg)

## The drawing

| Switch | Default | Status | What it does |
|---|---|---|---|
| <a id="we-t1-relaxrounds"></a>`we.t1.relaxRounds` | 4 | knob | The drawing's own repair rounds: after a drawing of a layer, discs are added where it broke a rule and the layer is drawn again, at most this many times. |
| `we.t1.corridor` | on | default | A disc the drawing's repair adds is a wish, held only as far as the wire's corridor lets it move. See below. (`=true` or unset: on; anything else: off.) |
| <a id="we-t1-corridorempty"></a>`we.t1.corridorEmpty` | 3 | knob | With `t1.corridor`: how many empty triangles beyond its corridor a trace may bulge into. |
| <a id="we-t9-guardonward"></a>`we.t9.guardOnward` | on | default | A wire is kept off the point where another net's wire leaves its pad only where its own way goes by that point. Off: a trace ending on the pad next door was given the point too, and wound 300 degrees round it (PCBWorld 0090: 12 violations after the first drawing, now 0). |
| `we.cutBones` | on | default | A BGA's way out whose ball is joined by a trace ending on the way out's side, not at its end, is drawn only as far as the farthest such trace meets it: the rest would lead nowhere (mainboard PCIE_MPU_TX_P at U1-B8: 1.07 mm, a dangling track in KiCad). A dog-bone keeps its stub whole: its via stays. |
| `we.cutBones.whole` | on | default | A way out whose routes join it only at its ball (a trace straight onto the ball) is left out: none of it leads anywhere (mainboard PCIE_MPU_TX_P at U1-B8, 1.5 mm dangling). |
| `we.tidy` | on | default | The finished board is tidied. Round the balls of a ball grid: a way out or dog-bone of a connected ball that nothing uses is left out, as is a dog-bone's via used on one layer only; a trace that turns back at the end of a way out is pulled straight. Then all of the board, a small place at a time: ends that lead nowhere and vias that join nothing go, a stretch between two vias is laid on the layer of its ends where it fits there, vias are moved off the pads of their own net, traces are pulled straight and their corners rounded. Default since 2026-12-18; `=false` to go back. [Explained below](#we-tidy). |
| <a id="we-tidy-pass"></a>`we.tidy.pass` | on | knob | With `we.tidy`: `=false` leaves out the last pass over all of the board, and keeps what is tidied round the balls while the routing is drawn. To tell the two apart. |
| `we.lastTry` | on | default | When the board is finished and tidied, each connection still open is tried once more round the copper as it is drawn; nothing moves for it. [Explained below](#we-lasttry). |
| `we.ses.arcs` | on | default | The curves of the traces are written to the session as arcs, a quarter turn at most each, where the drawing holds them as short straight pieces. The routing is the same. Default since 2026-12-22; `=false` writes straight pieces only ([see below](#we-ses-arcs)). |
| <a id="we-t1-withdraw"></a>`we.t1.withdraw` | off | out | A wire that a repair round made worse loses the repair's discs, for good. Drawings a fifth cleaner and the mainboard over three seeds 293 per variant against 317, but decided: "its effect seems to be marginal" (the user, 2026-11-25). |
| <a id="we-t1-withdrawlast"></a>`we.t1.withdrawLast` | off | out | With `t1.withdraw`: only the discs the last round added are taken back. |
| <a id="we-t1-near"></a>`we.t1.near` | 0 | out | Discs from the map's corners near a trace that its own triangles do not give it. 1: in place of the repair's discs from the check; 2: both. Worse: the pull follows any disc it is given. |
| <a id="we-t1-nearexits"></a>`we.t1.nearExits` | off | out | With `t1.near`: the near discs also where other traces leave their pads. Worse. |
| <a id="we-t1-apex"></a>`we.t1.apex` | off | out | Each wire keeps clear of the far corner beyond the side of each of its triangles that it does not cross. Worse. |
| <a id="we-t1-portal"></a>`we.t1.portal` | off | out | A trace the repair's discs push out of its corridor loses the nearest such disc. Worse. |
| <a id="we-t1-cutcap"></a>`we.t1.cutCap` | off | out | The repair passes a disc on along the gate only to wires that come within it, never past one a wire has there. Worse. |
| <a id="we-t1-cutroom"></a>`we.t1.cutRoom` | off | out | A repair disc only where the corridor has room for it. Worse. |
| `we.t9.cutOpposite` | off | candidate | A disc the drawing's repair gives a wire is made no larger than leaves room between it and the discs the wire's trace touches on its other side; with no room left it is not given. See below. |
| <a id="we-t9-cutbeyond-row"></a>`we.t9.cutBeyond` | off | candidate | A repair disc round a corner another trace bends round is made larger past every other trace that bends round the same corner where it would come within their spacing. [Explained below](#we-t9-cutbeyond). |
| `we.t9.cutCopper` | on | default | The drawing's repair also gives a disc to a trace too near a pad or other fixed copper; off, only a via and another trace get one. [Explained below](#we-t9-cutcopper). |
| `we.openAgain` | on | default | A drawing that breaks no rule and has connections open gets the rounds of negotiation a repair would have given it, kept where fewer are open afterwards. [Explained below](#we-openagain). |
| `we.exact.early` | on | default | The small shortfalls mended right after each drawing of a layer, before it is judged: see [exact](../exact/index.md). |

The evidence for the disc experiments: `notes/08-drawing.md`, 8.3 to 8.11; the patch
`archive/eval-2026-11-17/draw/night-draw-all.patch`.

### <a id="we-t1-corridor"></a>The corridor: `t1.corridor`

![A disc held only as far as the corridor lets the wire move](sw-corridor.svg)

A wire's corridor is the chain of the map's triangles its topology passes through. Its sides are walls and the
gates it does not cross: on the far side of those lie other wires' corridors. The drawing's repair puts a disc
where the check found the trace too near something; a disc held in full can push the trace out of its corridor,
over a pad's corner and into a neighbour's room, where it breaks the next rule (red). With the cap the disc
moves the trace only up to the side of its corridor, less what the trace keeps from it (blue). The first
drawing a third cleaner on the `level` subset (717 against 1051 violations).

### <a id="we-t9-cutopposite"></a>A repair disc no larger than the room beside the trace: `t9.cutOpposite`

Where the check finds a trace too near a via, the drawing's repair gives the trace a disc round that via to keep
off, and passes it on along the gate to every wire beyond, a spacing larger for each (`Relax.cutAll`). Far from
the gate such a disc can grow larger than the room the trace has. On the mainboard (seed 0, its first drawing)
LE_S4 kept FPGA-INTER-IO-L's via on its right, at 0.476 mm, and was given a disc of 3.28 mm on its left whose
centre stood 3.50 mm from the via's: the two reach into each other by 0.26 mm, no line passes between them, and
the pull went square across both, into the via. Four traces beside it did the same.

With `t9.cutOpposite` a repair disc is made no larger than leaves room between it and every disc the trace
touches on its other side, and is not given where that leaves the trace no room to move at all. On that
drawing: 44 violations against 50, the five traces round the via 7 against 2, nothing new.

But the room was not there. Nine traces pass between that via and LE_S3's, 3.50 mm apart, where eight fit; no
gate of the map measures that gap, because the triangulation's edge there runs between two free via sites. The
disc that was too large was the repair asking for room the routing never had, and the cap only moved the
violations to the traces beside (`t1.splitPairs` in [Test aids](../tools/index.md#we-t1-splitpairs) finds such
gaps; `notes/16-drawing.md`, 2026-12-14).

!i Off by default. On whole runs (the mainboard, seeds 0 and 1, the rest of routing 2 from the same checkpoints)
!i it left 454 connections open over the sixteen variants against 447: no gain.

### <a id="we-t9-cutcopper"></a>A repair disc for a pad and other fixed copper too: `t9.cutCopper`

A trace is pulled taut against the corners of the triangles its way goes through. Now and then a corner of copper
that belongs to none of those triangles stands close enough to be in the way, and the taut trace passes it too near.
The check finds that, and the repair gives the trace a disc to go round; but it did so only where the copper was a via
or another trace. Beside a pad, a ball's way out or any other fixed copper no disc was given, the repair ended, and
the connection could be lost for a few hundredths of a millimetre with free board beside it.

With `t9.cutCopper` the trace gets a disc there too, at the copper's point nearest to it. On ulx3s the pair FPDI_D0
came 0.017 mm too near the way out kept free for the ball beside it (`we.pairs.leaveWays`) and was refused; with the
switch the first repair round mends it, and both fit. On 2000 small random boards the repair leaves 37 violations
where it left 53.

On fourteen small boards with fine-pitch parts, each routed with five seeds, it mends the trace that leaves a pin at a
slant past the corner of the pin beside it: one board is complete on every seed. Alone it left 579 connections open
where 590 were, with eight runs worse; the cause of those was not the disc but what follows below, and with both the
same runs leave 565 open, twenty of the seventy better and one worse.

### <a id="we-openagain"></a>The repair's rounds for a drawing without a fault: `openAgain`

When a drawing breaks a rule, the repair does more than mend it: its rounds of negotiation route again what broke the
rule, and they take up the connections that were still open as well. Some of those get laid then, since the board
has settled and a few traces have moved. A drawing that broke no rule never came to those rounds, so its open
connections stayed open. A board could lose connections by drawing cleanly: on a small watch board the disc for a pad
above mended the one fault of the drawing, the repair was not needed any more, and two connections that the repair's
rounds used to lay stayed open.

With `openAgain` a drawing without a fault that has connections open gets the same rounds once. The result is kept
where fewer connections are open afterwards, counting as open what the new drawing would lose for a broken rule;
otherwise the routing stays as it was drawn. Alone it changes none of the seventy runs above by KiCad's count; with
the disc for a pad it turns that switch's eight worse runs into one.

### <a id="we-t9-cutbeyond"></a>A repair disc past the traces between: `t9.cutBeyond`

Where a trace comes too near another, the repair gives it a disc round the corner the other bends round, at the
other's radius and the spacing between the two. A trace has discs only from the corners of its own triangles, so
it may know nothing of a third trace the count put between the two round that corner. On the mainboard
FPGA-INTER-IO-L came too near a trace that bent round a corner at 2.231 mm, and was given 2.231 + 0.351 = 2.582;
FPGA-INT-RQST-L bent round the same corner at exactly 2.582. The repair laid the one on the other, and the two
crossed.

With `t9.cutBeyond` such a disc is pushed past every other trace that bends round the same corner where it would
come within their spacing. A trace the count put beyond it stands further out by its width and is not reached.
On that drawing the crossing went (the disc 2.933), and 49 violations were left against 50: 24 traces were drawn
otherwise, and small spacings came elsewhere on the same layer for those that went.

!i Off by default. On a whole run (the mainboard, seed 0, the rest of routing 2 from the same checkpoints) it
!i left 221 connections open over the eight variants against 219: no gain.

### <a id="we-cutbones-whole"></a><a id="we-cutbones"></a>Ways out that lead nowhere: `cutBones`, `cutBones.whole`

Before the routing, every ball of a ball grid gets its way out: a short trace from the ball into the channel
between the balls, ending where a dog-bone via or a route can take it on. The routes are searched afterwards,
and do not always use the way out to its end: a trace may come along the channel and join the way out
halfway, or run straight onto the ball itself. The rest of the way out is then copper that leads nowhere: KiCad
reports it as a dangling track, and it is an antenna on a fast signal.

`cutBones` (on) draws such a way out only as far as the farthest route that joins it: on the mainboard
PCIE_MPU_TX_P's way out at U1-B8 lost 1.07 mm that led nowhere. A dog-bone keeps its stub whole, because its
via stands at the end. `cutBones.whole` (on) handles the case where a route joins only at the ball: the
farthest join is then at the way out's start, nothing of it is used, and the whole way out is left out (the
same ball in another run: 1.5 mm, dangling). Both act on any net. The bench boards came out byte-identical
with them, because there every route uses its way out to the end.

### <a id="we-tidy"></a>The finished board tidied: `tidy`

A routing that is complete and keeps every rule can still look unfinished: a stub that ends in nothing, a via that
joins nothing, a trace that wanders where a straight one fits, a via half on a pad. None of it costs a connection, and a
designer would clean each of them up at sight. The router does that in two places (the default since 2026-12-18;
`-Dwe.tidy=false` leaves the routing as it was drawn).

**Round the balls, while the routing is drawn.** The ways out and the dog-bones are laid before the routing and do not
move. `cutBones` cuts a way out back to where a route joins it; three kinds of leftover remain:

1. **A way out or a dog-bone of a connected ball that nothing uses.** The trace reached the ball another way, and
   what was laid for it stayed as long as the ball itself was in use. It is left out. What belongs to an *open*
   connection stays: routing by hand starts there.
2. **A dog-bone's via used on one layer only.** The trace ends at the via and goes on on the ball's own layer, so the
   hole joins nothing. The via is left out and the trace kept; not where the net has a plane or a pour, or other
   copper of the net touches the via.
3. **A hook.** The trace comes to the end of the way out from the side or from behind, and turns back there (by more
   than 45 degrees). The way out and the trace are taken as one line, and the straight piece that saves the most
   length and keeps every clearance replaces the hook. Two connections of a net that share their first stretch
   are pulled together. At a pair this is done before its lengths are made equal, so the meander fits the new
   lengths.

On the mainboard PCIE_MPU_TX shows the first and the third side by side: P's way out at U1-B8 runs up the left
channel to nowhere while the pair comes in on the right, and N's, at U1-A8, runs past the end of the pair, which has to
curve back to it:

![The top of the mainboard's ball grid without the tidying and with it: the unused way out of U1-B8 (second row) up the left channel and the hook of U1-A8's way out are gone, and each ball's neck runs straight to its side of the pair.](tidy-before.svg)
![](tidy-after.svg)

In the runs of 2026-12-17 a mainboard session holds one way out of the first kind (others belong to open
connections), 8 to 16 vias with traces on one layer only, some of those too at open connections, and about six hooks at the BGA.

**Then all of the board, as the last thing done to it.** Nothing is routed again: every step looks at one small place,
makes a change only where the result keeps every rule exactly, and leaves the place as it was otherwise. The traces
are first taken apart into *runs*: the copper two connections of a net share counts once, a run goes from one pad, via or
branch to the next, and the pieces a trace was drawn in (a way out, the route, a stub) are one run. Then, in this order:

1. **Ends that lead nowhere** are left out, and vias whose copper is all on one layer. Not on a net that still has a
   connection open (what ends there is where routing by hand starts), and not a via that joins a plane or a pour.
2. **A run between two vias** is laid on the layer its two ends are on already, where it fits there as it lies or as a
   straight piece; the two vias go.
3. **A via that overlaps a pad of its own net** from the side (solder would run off into its hole) is moved to the
   nearest place off every pad of the net, at most 1.5 mm away, where it has room with everything else left as it is. A
   straight piece joins it to each trace that ended on it, and to the pad. A via wholly inside a pad several times
   its size stays: that is a thermal pad's via, put there on purpose.
4. **Traces are pulled straight.** Any stretch of a run, up to 25 mm long, is replaced by a straight piece where that
   fits and is shorter. This also takes the kinks where two pieces of a trace met. The piece runs on, past those
   25 mm too, to where it touches what is in its way, so that it leads into the arc round it.
5. **Corners are rounded**, as after the routing, and now also where the joints were, and the gentle ones (from 1.5
   degrees) that are not a curve's own. A wide curve drawn in coarse steps is cut finer, so that it is written as an arc.
   Where a turn between two straight pieces was drawn in several small arcs and pieces, one arc takes their place
   if one fits.
6. **No plane may come apart.** A straight trace can cut the fill of a plane or pour between two of its pads, which
   the board's rules do not show. The fill is estimated before and after; where a net has more connections open after,
   the runs that did it are found and put back as they were.

The two nets of a differential pair are left alone by this pass, as their lengths were made equal; so are traces drawn
at a width of their own, and a wide trace where it changes layer through more vias than one, with those vias. A place
the routing kept free for a way out stays free of other nets.

!w A via that stays on a pad of its own net is legal only where the board is made with such vias **filled and capped**:
!w solder runs off into an open one. The router does not forbid it, as there may be no other place, but it warns: the
!w report has a line `WARNING: 4 vias stand on a pad of their own net: they need filling and capping, or moving by hand`,
!w followed by a line a via with its net, the pad, the place and why it was not moved (`GND: a via on C54-2 at (169.16,
!w -94.70) (no free place within 1.5 mm: pads of its net lie all round)`). Each is also a note of the routing, so that
!w the KiCad plugin's window can go to it. The warning is given with the tidying off as well. A via wholly inside a
!w thermal pad is not warned of.

!i What the pass does to the mainboard (five runs of 2026-12-18; on the four where KiCad counted before and after it,
!i the open connections are the same, 11, 11, 14 and 11, with no clearance error either way; the fifth ends with 11):
!i 2 to 5 runs laid on the layer of their ends, 44 to 53 of 68 vias moved off a pad of their net, 785 to 1040 straight
!i pieces that make the traces 147 to 217 mm shorter, and four of every five corners rounded. On a run of the day before, of the corners that turn by more than
!i 60 degrees within 0.2 mm, outside the pads, 2 were left of 23. It takes 23 to 39 seconds there; on the bench boards
!i between 0.2 and 6 seconds.
!i
!i On ulx3s, three runs: the same connections open, no via left that joins nothing, 6 or 7 of 22 vias moved off
!i their pad (the others are dog-bone vias under a capacitor on the back, with no free place near), and one thermal
!i relief more that KiCad reports as starved, at a pad whose own traces the pass laid anew.

### <a id="we-lasttry"></a>One more try round the finished copper: `lastTry` (the default)

**The problem.** While it routes, the router does not know where a trace will lie, only which gaps it goes through
and how many traces a gap can take. A connection that finds no gap with room stays open. When the traces are
drawn and tidied, there may be room after all: a via has moved, a trace was pulled straight.

**What it does.** All the copper of the finished board is held where it is, as a locked trace
is (since 2026-12-26 the default; `-Dwe.lastTry=false` leaves the step out). A new map is made round it, and each connection still open is laid if it fits, the shortest first. Nothing that
was there moves. Then the board is checked: a new trace that breaks a rule, or that cuts a zone
so that a pad of it loses its connection, is taken off again and the others are tried without it. The
new traces are tidied and get their teardrops as the others did. The nets of planes and of differential pairs are left
alone.

**What to expect.** A few connections, cheaply. Over five whole routings of the mainboard it laid 2 or 3 of the 10 to
15 connections that were open at the end of each, 12 of 60, in one and a half to two and a half minutes of a run of
hours; no new trace broke a rule, and the one that would have cut a zone was taken off again each time. On another
hard board it laid none, and none on the five test boards that end with something open (1 to 10 seconds each). On a
board that is routed in full it has nothing to do.

### <a id="we-ses-arcs"></a>Curves written as arcs: `ses.arcs` (the default)

**What it answers.** A trace's curve, a rounded corner or the turn round a pad or a via, is drawn as short
straight pieces that each turn at most 6 degrees: fifteen pieces for a quarter turn. The session holds every piece,
and the editor that reads it makes a track of each: more than half the tracks of a routed board are such pieces. They
look like a curve, but they cannot be dragged or edited as one.

**What it does.** The writer of the session finds each curve again (since 2026-12-22 the default; `-Dwe.ses.arcs=false`
writes the straight pieces as before): two or more corners
in a row that turn the same way by the same angle, with pieces of the same length between them. The pieces of a
curve touch its arc at their middles, and the straight piece before and after touches it half a piece from the
corner; that gives the arc's centre, its radius and its two ends. The arc is written as `(wire (qarc ...))` from
end to end, in parts of at most a quarter turn, and the straight pieces before and after end on it. Nothing of
the routing or of the drawing changes, and the window shows the board as before; only the session differs.

The arc lies a little inside the pieces it replaces, by as much as their corners stand off it. A curve is taken only
where that is 1 µm or less, the precision the router works to; a wider curve cut so coarsely that its corners stand
off more stays as pieces, and so does a hair's turn with a radius under 0.05 mm.

!i An arc of more than a half turn is read the short way round by KiCad's import; that is why an arc is written in
!i parts of a quarter turn at most. KiCad 10 makes an arc track of each part, on its layer, at its width and net.

**On the boards.** The routing is the same with it, on every board, and the written session keeps the rules by the
router's own measure. The tracks a session makes (a third to a half of them are single straight pieces, most of those the
teardrops', which stay as they are):

| Board | Tracks without | With | Arcs among them |
|---|---|---|---|
| blinkSP1 | 3129 | 2084 (67 %) | 153 |
| km11g-small | 10 648 | 7159 (67 %) | 520 |
| km11g-big | 18 964 | 12 117 (64 %) | 999 |
| RAM Selector Tree | 23 323 | 17 363 (74 %) | 1788 |
| ALU | 13 097 | 11 573 (88 %) | 612 |
| omnibone-bareboard | 1281 | 1163 (91 %) | 19 |
| ulx3s (the bench's part of it) | 6079 | 5692 (94 %) | 246 |
| Word of RAM | 2460 | 2336 (95 %) | 80 |
| Micromouse2026PCB | 2134 | 2104 (99 %) | 30 |
| ulx3s, the whole board | 22 050 | 19 222 (87 %) | 820 |
| The omnibone mainboard | 63 008 | 38 780 (62 %) | 4127 |
| Glasgow, the whole board | 47 412 | 40 908 (86 %) | 2119 |

The whole ulx3s (two runs) and the mainboard read into KiCad and checked there: the arcs arrive as arc tracks, and
KiCad's report is the same as without the switch, count for count (the same connections open, the same errors and
warnings, none of them at an arc). Glasgow's report has the same connections open and the same errors, and one
warning more: a second sliver of copper in a zone's fill on the bottom layer.

!i It is off: a trial. A wide rounded corner is drawn in pieces of 6 degrees whatever its radius, so above a radius
!i of 0.7 mm its corners stand off the arc by more than 1 µm and it stays as pieces; that is why some boards gain
!i little.

## The repair

| Switch | Default | Status | What it does |
|---|---|---|---|
| <a id="we-t1-drcrounds"></a>`we.t1.drcRounds` | 8 | default | Rounds of the router's repair after a drawing broke a rule (was 4 until 2026-11-26; rounds 5 to 8 take the last violations away and open nothing). |
| <a id="we-t1-penload"></a>`we.t1.penLoad` | on | default | `penalise` narrows only a gate the wires take room on. Off: it also narrowed gates between two pads of the wire's own net, which moved nothing; the 23 violations that stood through every repair round were of that kind. (`=true` or unset: on; anything else: off.) |
| <a id="we-t9-replegal"></a>`we.t9.repLegal` | `try` | default | How the repair legalises. `try`: each wire of an over-full gate is first tried elsewhere with room on every gate, short wires and wires in no violation first; the first that fits stays. `rip`: ripped at once. The default is `rip` with `--fast`. Mainboard over three seeds 280 per variant against 299. `Ripup.tryLegalise`. |
| <a id="we-t9-repsettle-row"></a>`we.t9.repSettle` | on (off with `--fast`) | default | A repair round ends with the whole settle (refine, untangle, vias planned again, rescue) in place of the plain legalise, so what the round rips is placed again where there is room before it is drawn. Default since 2026-12-16; `=false` to go back. [Explained below](#we-t9-repsettle). |
| `we.repair.negotiate` | `adapt` | default | Which repair rounds negotiate. `adapt`: every one until a negotiation of the variant ends no better than it began, after that only a round that begins with at most two connections open. `always`: every one (as it was until 2026-12-28). `clean`: only a round that begins with nothing open. `never`: none. [Explained below](#we-repair-negotiate). |
| `we.keepFits` | on | default | A trace whose distance to a corner leaves it no place in the gap beside it keeps the distance the rules ask in the gap itself: a net that is narrow near a pad and wide further on is then not held as wide in the gap ([below](#we-keepfits)). |
| `we.keepEach` | on | default | Of several traces side by side past a corner each keeps what the rules ask where it runs itself, not what they ask where the farthest of them runs ([below](#we-keepeach)). |
| `we.keepParted` | on | default | Where two traces part, each keeps its distance from the point where the other reaches its pad just beyond ([below](#we-keepparted)). |
| `we.capPiece` | on | default | How far a mend may move a trace towards the side of its corridor is reckoned to that side itself, from corner to corner, not to the endless line it lies on ([below](#we-mendplaces)). |
| `we.mendPlaces` | on | default | What the drawing's repair rounds mended is kept place by place, not by the best round of the whole layer ([below](#we-mendplaces)). |
| <a id="we-capownnet"></a>`we.capOwnNet` | on | default | A gate beside the trace's way that only traces of its own net cross holds a push no more than an empty one ([below](#we-capempty)). Off: the trace kept half a pitch from it, as from a foreign trace. |
| `we.capEmpty` | on | default | A trace pushed away from something may go on until something real is in its way, not only past three empty gates ([below](#we-capempty)). |
| `we.cutLine` | on | default | Of two traces too near each other, where neither bends round anything that pushes the other, one is pushed away from the other's line itself ([below](#we-cutline)). |
| `we.cutWiden` | on | default | A trace beside one that an area holds narrow (a wide net's end on a small pad) keeps its distance from the point where that one takes its whole width again. ([below](#we-cutwiden)). |
| `we.repair.floor` | on | default | The repair narrows a gap to nothing at the least, not below ([below](#we-repair-floor)). |
| `we.repair.holds` | on | default | A gap the repair narrowed stays narrowed until the repairs are over ([below](#we-repair-holds)). |
| <a id="we-t9-reprip"></a>`we.t9.repRip` | `all` | out | `excess`: an over-full gate in the repair's negotiation loses only its excess, the neighbours before the violators. No effect on the mainboard. |
| <a id="we-t9-reporder"></a>`we.t9.repOrder` | `as` | out | `viol`: the repair's negotiation routes the connections in a violation first. The union subset 205 -> 150, the mainboard identical. |
| <a id="we-t9-repblk"></a>`we.t9.repBlk` | `all` | out | `new`: the repair rips the blockers only of what it opened itself, not of what the routing had left open. `level` worse, the mainboard byte-identical. |
| <a id="we-t9-repold"></a>`we.t9.repOld` | `route` | out | `skip`: the repair's negotiation leaves alone what was open before the drawing. PocketBeagle the same and faster, `level` 29 open against 16. |
| <a id="we-t1-repairorder"></a>`we.t1.repairOrder` | off | out | In the repair's negotiations, the wires just ripped are placed before the connections that were open. |
| <a id="we-t1-gentle"></a>`we.t1.gentle` | off | out | The repair does not negotiate: the gates narrowed at the violations are legalised, and nothing else moves. Worse. |
| <a id="we-t1-bestrepair"></a>`we.t1.bestRepair` | off | out | The repair round that would leave fewest open, once what breaks a rule is dropped, is the one gone on from. The bench loses on km11g-big. |
| `we.giveBack.drawn` | on | default | After the narrowed gates get their room back (`Router.giveBack`), the board is drawn again, and the room stays given back only if that drawing is clean. See below. Default since 2026-12-05; `=false` to go back. |
| `we.giveBack.rest` | on | default | Where that drawing breaks a rule, only the narrowed gates on the traces concerned stay narrow; the others get their room back, and the board is drawn again. [Explained below](#we-giveback-rest). |

With `--fast` the repair's negotiation has no rounds (`Options.repairRounds`, 5 otherwise) and legalises by
`rip`. On the mainboard no repair negotiation round ever beat its round 0 (`notes/08-drawing.md`, section 11):
there the repair is `penalise` plus `legalise`.

### <a id="we-giveback-drawn"></a>Drawn again after the room is given back: `giveBack.drawn`

When a drawing breaks a rule, the repair narrows the gates at the violation (`penalise`), so that the next
negotiation moves a wire away from there. A narrowed gate stays narrowed for the rest of the pass. By the end,
connections were open for want of room in gaps that had room to spare once the wires that caused the
narrowing had gone. So before the last fill the gates get their room back (`Router.giveBack`).

The trouble was that the drawing in hand was made with the narrow gates: after the room was given back it no
longer belonged to the state, and the last fill judged new traces against a drawing the state would not give
again. On km11g-small, in 3 variants of 8, the state drawn again as it stood broke a rule, and the last fill
could keep nothing. With `giveBack.drawn` the board is drawn again right after the room is given back, and the
room stays given back only if that drawing is clean; otherwise the narrow gates are put back.

Measured on the night of 2026-12-04: no change on the 9 bench boards over 9 perturbations, on PCBWorld or on
PocketBeagle. On the mainboard, three seeds, 242 open per variant against 252, fewer in 13 variants of 24 and
more in none. Default since 2026-12-05.

### <a id="we-giveback-rest"></a>The room back for the rest: `giveBack.rest`

With `giveBack.drawn` the room is given back to every narrowed gate or to none. On a large board a single rule broken
anywhere then refuses it to all of them. On the mainboard that happened in 39 of 40 variants (five seeds), in 32 of them
for one broken rule. Over the eight variants of one seed it was always the same place, or its like 15 mm further on: a
wide supply trace that bends round the corner of a resistor's pad, 0.010 mm too near.

With `giveBack.rest` (on since 2026-12-19) only the narrowed gates that a trace of the broken rule passes
stay narrow. The others get their room back and the board is drawn again, up to five times in all. If no drawing is
clean, all stay narrow, as without it.

On that seed's eight variants, gone on from the end of the repair, the second drawing was clean each time: one or two
gates stayed narrow and 23 to 54 got their room back. Over the eight variants 173 connections were left open against
183, fewer in four of them and more in none. The best variant, the one that is kept, stayed at 11.

On whole runs of the mainboard, five seeds, KiCad counts 11, 11, 12, 11 and 11 connections open (11.2 on average)
against 11, 11, 14, 11 and 11 (11.6): no seed worse and one better. Over the eight variants of each seed fewer
connections are left open on every seed (687 in all against 738). The nine bench boards and ulx3s are routed byte for
byte the same with it: on a board where the drawing with the room given back is clean, or no gate was narrowed, there is
nothing for it to do. `-Dwe.giveBack.rest=false` turns it off.

### The replay

`-Dwe.t9.replay=NAME:KEY=VALUE,...;NAME:...` is a tool for the repair. After the first drawing each variant saves
its state and runs everything after the drawing once for each configuration given, on exactly that input, going
back to the saved state each time; then the normal run goes on as if nothing had happened. Each configuration's
stages are in the stage log as `replay NAME ...`. Its keys hold only while it runs (`Context.exp`):

| Key | Values | As the switch |
|---|---|---|
| `drcRounds` | a number | `we.t1.drcRounds` |
| `negRounds` | a number; 0: none | the repair's negotiation rounds (5; 0 with `--fast`) |
| `penLoad` | 1, 0 | `we.t1.penLoad` |
| `repLegal`, `repRip`, `repOrder`, `repBlk`, `repOld`, `repSettle` | as the switches | `we.t9.*` |
| `dropPick` | `most` | of a violation's wires, the one in most violations is dropped (default: the highest id) |
| `stop` | `dropped` | stop after the drop: only the repair and the drop are studied |

For example `-Dwe.t9.replay='rip:repLegal=rip;try:repLegal=try;r8:drcRounds=8'`. Checked exact for all but one
variant of 24 (`notes/08-drawing.md`, 9.4).

### <a id="we-t9-repsettle"></a>A repair round that settles: `t9.repSettle`

A drawing that breaks a rule is repaired in rounds: the gates where it broke are narrowed, the connections
through them negotiate again for five rounds, and what is still over-full is made legal, then drawn again.
Until 2026-12-16 the round ended there: the making legal rips the wires of an over-full gate (after trying each
elsewhere first) and fills what it can, but does not do what the routing itself does once its negotiation ends:
refine, untangle, plan the vias again and rescue what is open. On the mainboard (five runs, 40 variants) the
repair then opened about 7.5 connections a variant and the settle after it won 3 of them back.

With `t9.repSettle` each repair round ends with that whole settle in place of the making legal, so each round
works as one more round of improvement, and every variant then uses all eight repair rounds.

| Board | Without | With |
|---|---|---|
| The mainboard, five seeds: open summed over the eight variants | 1081 | 862 (better in 28 of 40 variants) |
| The mainboard, five seeds: KiCad's open, on average | 18.2 | 14.2 (21, 19, 14, 19, 18 to 11, 16, 15, 13, 16) |
| A 1960-connection FPGA board, KiCad's open (two seeds; with its pairs laid first, one seed) | 5, 6; 17 | 3, 4; 13 |
| The perturbed bench (9 boards, 9 runs each) | | no board worse; vias fewer (km11g-big 326 to 281 a run) |
| 109 small boards | | KiCad's check the same on every one |

KiCad found no new error, and the mainboard's nine pairs came out as before. The price is time: about 1.2 to
1.3 times as long on the large boards and the bench (the mainboard 1.25 alone, 1.55 with two routed at once on
the same machine). With `--fast` it stays off.

!v The default since 2026-12-16; `-Dwe.t9.repSettle=false` goes back to the plain legalise
!v (`notes/16-drawing.md`, 2026-12-15 and 16).

### <a id="we-repair-negotiate"></a>A repair that does not negotiate in vain: `repair.negotiate`

Each repair round begins with a negotiation of five rounds: the gates where the drawing broke a rule have been
narrowed, and the connections through them look for other ways. The negotiation keeps its best state, so one
that only makes things worse ends where it began, and its time is lost. How often that happens depends on the
board:

| Board | Negotiations in repairs that ended better than they began | That ended where they began |
|---|---|---|
| A board that routes in full or nearly (km11g-big, 9 perturbed runs) | 221 | 10 |
| The same: km11g-small, juno-chorus, stm32h7-hdmi-sodimm | 164, 58, 18 | 9, 13, 8 |
| A board that leaves connections open whatever is done: rp2040-devboard, the locked one | 12, 1 | 213, 222 |
| The mainboard, five seeds, 40 variants | 2 | 300 |

On the mainboard those 300 took 13 % of the variants' time. Where connections are open that cannot be routed,
the negotiation rips what stands in their way, fails to route them, and is put back.

What is open at the start does not tell the two kinds of board apart (stm32h7 keeps negotiations that begin
with nine connections open), so the rule that separates them learns from the variant itself. With
`-Dwe.repair.negotiate=adapt`, the default, a variant's repair rounds negotiate until one of its negotiations
ends no better than it began; after that a round negotiates only when at most two connections are open.
`always` negotiates in every round, as the router did until 2026-12-28. The other values are for comparison:
`clean` negotiates only with nothing open, `never` not at all.

| Board | `adapt` against `always` |
|---|---|
| The perturbed bench, 7 boards, 63 runs | 59 results the same file, byte for byte: all of km11g-big, km11g-small, juno-chorus, stm32h7-hdmi-sodimm and ulx3s |
| rp2040-devboard, rp2040-devboard-locked | 4 of 18 results differ; open over the nine runs 64 to 62, and 57 to 57; about two thirds of the negotiations left out |
| One mainboard variant, from the state at its first repair | the same routing, every wire; the time after the drawing 24:22 to 19:09, 11.5 % of the whole variant |
| The mainboard, five seeds, each variant gone on from the state at its first repair | all five results the same file, byte for byte; 39 of the 40 variants the same routing, one with 12 connections open for 10 |
| The same, the time of what follows the first repair's start (one seed, both run side by side) | 22 % less; 29 % less processor time |

The one variant that differs is the cost of the rule: there a late repair's negotiation, after an earlier one
had been put back, did end better than it began, and `adapt` no longer tries it.

`clean` loses on the boards that route nearly in full: their variants leave more open (km11g-big 15 to 40 over
36 variants, stm32h7 114 to 128, juno-chorus 9 to 16), and where a first heat then no longer completes the
board a second is raced, so the run takes longer.

!v The default since 2026-12-28: `adapt`. `-Dwe.repair.negotiate=always` gives the repairs as they were. It was
!v tried under the name `we.x.repNeg`.


### <a id="we-keepeach"></a>Each trace by the rules where it runs (`we.keepEach`)

A trace that passes a corner keeps a distance from it, and runs up to that distance away from it. Other rules may hold
there than at the corner: at the edge of a ball grid the traces are narrow inside its courtyard and wide outside. So
the drawing asks which areas lie within the distance kept, and goes by the largest width and clearance any of them gives.

Where several traces pass the corner side by side, it asked that once, for the farthest of them, and held all of them to
the answer. Where only the fourth trace from the corner comes near the edge, the first and the second, well inside,
were drawn 0.351 mm apart where the rules ask 0.316. Beside a ball of a grid there is no room for that: the
second trace was drawn in a hook round the end of its own way out, too near to the first.

With `keepEach` the question is asked for each trace in turn, with its own distance from the corner. And where its own
place is known and no copper stands near it, the rules of that place hold. The first drawings of forty variants of the
mainboard have 1561 faults for 1659. It is on since 2027-01-01; `-Dwe.keepEach=false` turns it off.

### <a id="we-keepparted"></a>Two traces that part (`we.keepParted`)

Two traces run side by side through a gap, and behind it each turns off to its own pad. In the gap they keep their
distance. Past it, a trace was kept away from the point where the other reaches its pad only if it also passed a corner
of that pad. One that turned off before it was drawn straight on, past that point. Beside ball M2 of the mainboard's FPGA
it passed at 0.258 mm where 0.316 is asked, though there were 0.339 mm of room. The repair then took one of the two out, and
the connection to M2 stayed open in 23 of forty variants.

With `keepParted` a drawn trace that passes such a point too near is drawn again, kept away from it. If that brings it no
farther from the point, or costs it a detour, the first drawing stays. In sixteen first drawings of the mainboard the
fault at M2 went from seven to none, and all faults from 627 to 611. It is on since 2027-01-01; `-Dwe.keepParted=false` turns it off.

### <a id="we-keepfits"></a>A net that is wide a little further on (`we.keepFits`)

A power net of 2 mm is narrowed where it reaches the pads of a small chip. Whether a trace fits beside it in a gap
there is counted with the narrow width. The drawing asks more: it takes the widest a net may be anywhere within the
distance kept from the corner, and that distance grows with the width it finds. Near the edge of the narrowed area
it reaches the area where the net is 2 mm wide, and the trace beside it is held 2.25 mm from a corner in a gap of
1.3 mm. There is no such place, and the trace is drawn over the pads on the other side. The repair then takes it out.

With `keepFits` a distance that leaves a trace no place in a gap, by more than 0.05 mm, gives way to
what the rules ask in the gap itself, if there is room for that. Gaps at the same corner that do have the room keep
the large distance.

On the mainboard, drawn again from kept states of five seeds: the enable signal of the power switch is drawn without
a fault on the four seeds that had it over the pads; all faults together 369 to 343, none new. What the three
switches of this and the next section do to a whole routing is told there.

A trace that keeps its distance in the gap may still come too near just past it, where the net is wide again. The
repair then narrowed the gate nearest to that place, in the open, which sends no wire another way, and the same rule
stood broken round after round. <a id="we-repair-tightest"></a>`we.repair.tightest` (off) narrows, of the
gates near the place that both wires pass, the one with the least room left. On a small board made for this case, in 77
shapes, 49 kept a connection open without it and 5 with it. On a full board it costs more than it gives: the tightest gap
is the one other connections need as well.

### <a id="we-capempty"></a>A push that stops only at something real (`we.capEmpty`)

The drawing's repair pushes a trace away from what it is too near to, as far as [its corridor](#we-t1-corridor) lets it
go. Beyond the corridor lie triangles no wire crosses, and the trace may bulge into those, but only past three of the
edges between them (`t1.corridorEmpty`). At the next one it kept half its width and spacing from the edge, as if a trace
ran there. For a wide trace that is much: the mainboard's 2 mm trace of `BUS_5V` was held 0.23 mm too near a foreign
via, with free board beside it, in every drawing of every repair round.

With `capEmpty` the push goes on through such triangles until a wire, copper or the board's edge is in the way, or the
trace has all the distance it asks.

A gate that only traces of the trace's own net cross is as good as empty for this: copper of one net may lie on
itself. With `capOwnNet` the push goes on past such a gate too. Where two branches of a net leave one via, the one ran
along the gate the other leaves through, 0.16 mm too near a foreign via on its other side; the disc that would move it
off was refused in every round, and the connection was taken off (a ball grid board of the collection, on every
seed). Its test is `ContextTest.aGateOnlyTheTracesOwnNetCrossesDoesNotHoldAPush`.

!v The default since 2026-12-30, with the three below it; `=false` gives each as it was. [What they did](#we-repair-holds).

### <a id="we-cutline"></a>A push from the other trace itself (`we.cutLine`)

Where two traces are drawn too near each other, the drawing's repair pushes each away from what the other bends round:
that is where the other will stay. A trace that runs straight into its pad bends round nothing there. The one beside it
keeps its distance from the corner of the pad's opening, the first runs a hundredth of a millimetre beside that corner,
and the two are that much too near. There was nothing to push from, so no push was made, and the fault stood through every
round of the repair.

With `cutLine`, where that rule pushes neither of the two, one of them is pushed away from the nearest point of the other's
line, as far as [its corridor](#we-t1-corridor) lets it go. Only in the first round, and only where the two lack 0.05 mm
or less: the other's line moves from round to round, and pushing from it in each of them gave more faults every round,
up to thousands. In the first drawings of five mainboards 229 faults for 257.

On five mainboards (40 variants), with [`we.repair.floor`](#we-repair-floor), [`we.capEmpty`](#we-capempty) and
[`we.repair.holds`](#we-repair-holds) on: 366 connections open for 418 without the push, and 565 with none of the four; KiCad
counts 22 open on the kept boards for 28 and 33. Connections left open because two traces were less than 0.03 mm too near
each other: 8 for 52.

!v The default since 2026-12-30.

### <a id="we-cutwiden"></a>Beside a wide trace's narrow end (`we.cutWiden`)

A wide net that ends on a small pad is drawn narrow round that pad and takes its whole width a little way off (the
[narrowed ends](../widths/index.md#we-endsalways)). A thin trace that passes the pad beside it was spaced, at the corners
there, for the narrow trace: that is right inside the area. From there it ran straight on to the next corner both go
round, and so stayed as near as that where the wide trace is wide again: 0.57 mm between their middles on one board
where 1.3 is asked.

The drawing's repair pushes a trace away from what the other bends round. Here that lies inside the area, too far from
the fault for a push from it to reach, so none was made and the fault stood through every round, with free board beside
the thin trace. The routing then took the thin trace away and often found no other way for it.

With `cutWiden`, a trace that got no push for a spacing fault is pushed away from the point near the fault where the
other changes its width, as far as the check asks there. It acts only on a board with areas of their own rules, and only
where the other pushes did nothing.

On a board made for it (a 2 mm trace from a pad of 0.96 mm, a thin one beside it for 19 mm) the drawing has two faults
without it and none with it.

### <a id="we-repair-floor"></a>A gap narrowed to nothing at the least (`we.repair.floor`)

The repair narrows a gap to one trace less than it carries. A trace a little narrower than the usual counts for 0.9,
and a gap with that one trace was left with a room of -0.1. The trace went elsewhere, and the empty gap still counted
as over-full, in every round after. That did more harm than it seems: planning a connection again, one of the steps
that place what is open, accepts nothing while any gap of the board is over-full.

With `floor` the least a gap is narrowed to is nothing.

!v The default since 2026-12-30.

### <a id="we-repair-replan"></a>No planning again between two repairs (`we.repair.replan=false`)

Each repair round ends with a settling, and one of its steps plans connections again: it places some that are open, and
moves many that stand. Every trace that moves can break a rule in the next drawing, so the repairs chase new faults
instead of finishing the old. With `=false` that step waits: the settling after the last repair, when the board is
clean, does it. On (as it was): it is being judged.

### <a id="we-repair-holds"></a>A narrowed gap that stays narrow (`we.repair.holds`)

After a drawing that breaks a rule, the repair narrows a gap at that place by one trace, so that a trace goes another
way. The narrowing was forgotten as soon as anything reckoned the gap's room anew: a via at one of its ends that is
put, moved, taken into use or left. The settling at the end of the same round then found the gap wide open and laid the
trace back where it had just been moved from. On the mainboard the same faults stood in the same places in all eight rounds.

With `holds` a narrowed gap keeps its narrowing for as long as it is the same gap (the same two ends, in the same place), until
the last repair is done.

On five mainboards (40 variants), open connections and what KiCad counts open on the kept boards:

| On | Open | KiCad |
|---|---|---|
| none of the four | 565 | 33 |
| `repair.floor`, `capEmpty` | 606 | 39 |
| those and `repair.holds` | 418 | 28 |
| those and `cutLine` | 366 | 22 |

So holding the narrowed gaps is what gains; the first two mend mistakes of their own. The faults left after the last repair
went from 9.8 a variant to 2.8. On the twelve bench boards KiCad counts 36 open for 36.

!v The default since 2026-12-30.

### <a id="we-mendplaces"></a>Mends kept place by place (`we.mendPlaces`, `we.capPiece`)

After a layer is drawn, up to four rounds mend it: where two traces came too close, each is told to stay clear of what
the other bends round, and the layer is drawn again. Of these drawings the one with the fewest faults over the whole
layer is kept. A round mends some places and spoils others, and on a full board the spoiled ones weigh more: a front
layer of the mainboard had 61, 75, 118, 170 and 120 faults in its five drawings, so the first one was kept and every
mend was lost.

With `mendPlaces` the best drawing is still the start, but for each fault left in it the traces concerned are
taken from another round, together with those that are then in their way (at most 12), where that leaves fewer faults.
The whole layer is checked at the end, and the result is used only if it has fewer faults than the best round.

`capPiece` corrects how far a mend may move a trace. The limit is the side of its corridor, and it was
reckoned to the endless line that side lies on. Where a trace goes past the corner of a via at a slant, the line is much
nearer than the copper, and a mend with room enough was refused.

The mainboard drawn again from kept states of five seeds, with `we.keepFits` on: 343 faults to 235 with `mendPlaces`,
234 with both.

!v The three are the default since 2026-12-29; `=false` gives each as it was.

Over whole routings of the mainboard the first drawing has 57 faults a variant for 93. After all the repairs about one
connection fewer is open a variant (over fifteen boards, a likely gain and not a proven one), and KiCad counts 120 open
for 127. The two connections the mends were made for do get drawn: the enable signal failed in 3 of 40 variants for 23,
the other in none for 15. On the twelve bench boards KiCad counts 36 open for 38, and the first drawings have a seventh
fewer faults.

!w On the small board the switches of the section before were made for, `keepFits` leaves more connections open unless
!w `repair.tightest` is on. That switch gains nothing on the mainboard (586 open for 565 over five boards, KiCad 51 for
!w 33) and is off.
