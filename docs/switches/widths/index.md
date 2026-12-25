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
| <a id="we-endsalways"></a>`we.endsAlways` | on | default | A trace wider than the pad it ends on is narrowed near the pad (`Router.ends`) also on a board whose KiCad files hold no local rules. Off: there the end kept its width up to the pad's middle (PCBWorld 0045: a 1.07 mm trace on pads of 0.6 and 0.5 mm, its neighbours drawn into its end). |
| <a id="we-ends-own"></a>`we.ends.own` | off | candidate | Each pad narrows the wide trace that ends on it for itself; no other pad of the net does ([below](#each-pad-its-own-width-endsown)). |
| <a id="we-endsleast"></a>`we.endsLeast` | on | default | Such an end may be as narrow as the board's least width, not only down to the board's own trace width (PCBWorld 0071: every trace 2 mm, a pad of 1.9 mm). |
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

### Each pad its own width: `ends.own`

Where two pads of a net stand near each other, `Router.ends` takes their two areas as one, at the width of the
narrower pad. "Near" grows with the trace: on a 2 mm supply a fuse's pad of 1.26 mm got the 0.81 mm of a
divider's resistor 4 mm beside it, and the whole board's current went through that. The joins of a plane net were
worse: every one of them had the width of the net's narrowest pad, wherever on the board that is (a
regulator's output on the mainboard 0.335 mm wide, for a pin 95 mm away), and at most its via's diameter.

With `-Dwe.ends.own=true` each pad narrows the trace for itself, and a via only right beside it. In a tight place
the common narrow width can be what lets a net through at all, so each net it makes a difference to is laid
alone on the empty board both ways first, and keeps the common width if more of it is open with its own.

On the mainboard's power nets routed alone: the fuse's feed from 7.3 mm at 0.8 mm wide to 1.4 mm (what is left is at its
via), the fuse's other side at the fuse's own width, the regulator's output at its class's 0.6 mm. Whole boards are still to be run.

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

## <a id="we-widenarrow"></a>A wide trace through narrow gates: `wideNarrow`

The first search prices no room, so it may lay a wide trace through gates that only a base trace fits. Such a
gate leaves the connection open whatever is ripped, but the negotiation stalls before its price reaches a
detour's (PCBWorld 0044: a 0.5 mm trace through seven such gates). With `wideNarrow=K` each such gate costs
K x `presCap` from the first search on. At 4 it costs more than two vias. On the bench it touches only the
boards with wide nets, which stay fully routed with more vias or copper (km11g-small 219 vias at 0, 230 at
K = 1, 239 at K = 4); on the mainboard, with the corner cut, it is not worse and gains nothing.
