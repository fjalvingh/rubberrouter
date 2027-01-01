---
menu:
  sort: 10
---
# Using the router

RubberRouter (`rr`) takes a placed board and lays its traces. It reads the board as a Specctra DSN file, routes
it, and writes the traces back as a Specctra session (SES) that KiCad, or any tool that speaks Specctra, imports.
You can drive it three ways:

- **From KiCad**, with the plugin: press a button in the PCB editor, watch the routing, and the traces land on
  your board. A window of notes then walks you through whatever is left to do by hand.
- **In the router's own window**: open a DSN, press **Route**, watch it work, export the session.
- **From the command line**, for scripts and very long runs: `rr board.dsn`.

This page gets you started and tells you how to read what the router says. The pages under it go into the
details: the plugin, the window, differential pairs, planes, ball-grid arrays, the design rules, long runs, and
every option. The same program can also [place the parts](placing/index.md) of a board that has only some of them
placed, as a start for the routing.

![The router's window while it routes a two-layer board: the traces are still rough sketches of their way, the panel on the right shows how far each variant has got.](router-window.png)

[TOC hierarchy]

## What you need

- **Java 25** or later. The program runs with whatever `java` is on the path or in `JAVA_HOME`; an older one
  stops at once with `UnsupportedClassVersionError ... class file version 69.0`. Point `JAVA_HOME` at a Java 25.
- **Memory**: a small board routes in a few hundred MB; a large one with a big BGA wants 8 GB or more, about
  2 GB for each variant routed at once (see [large boards](long-runs/index.md)).
- **KiCad 10** for the plugin. The command line and the window need no KiCad at all, but they do better with
  the board's KiCad files beside the DSN ([why](rules/index.md)).
- No native code. The dependencies are JTS 1.20 (geometry), Tinfour 2.2 (constrained Delaunay triangulation)
  and Gson 2.13 (settings files).

The program and the plugin are on [the releases page](https://github.com/fjalvingh/rubberrouter/releases): 0.2.0, the newest
([what has changed](../changes/index.md)), is for testing and experimenting only. How to build them yourself is in the repository's README.

## Quick start: from KiCad

1. Install the plugin from its zip in KiCad's **Plugin and Content Manager** (**Install from File…**).
2. Open your board in the PCB editor, save it, and press the **RubberRouter** button on the toolbar.

   ![The plugin's two buttons on the PCB editor's toolbar: route the board (left), and the notes of the last routing (right).](kicad-plugin/buttons.png)

3. Check the settings (Java, memory, threads) and press **Route**. The router's window opens on your board and
   starts routing after a five-second countdown.
4. When it is done it asks whether to bring the routing back. Say yes: the window closes, the traces are
   imported into the editor, and the window of notes opens.
5. Fill the zones (**B**) and run KiCad's design rules check.

Everything about the plugin, step by step and with pictures, is on [its own page](kicad-plugin/index.md).

!w The plugin replaces every track and via on the board that is **not locked**. Lock what you laid by hand and
!w want to keep (a differential pair, a clock) before you route; the router routes round it.

## Quick start: the command line

The one program is the command line, the window and the window's self-test, chosen by its arguments:

```
rr board.dsn [-o board.ses] [--svg board.svg]        # route, write the session and the notes on it
rr                                                   # the window
rr --app board.dsn                                   # the window with a board open
rr --app board.dsn --ses board.ses                   # ... routing it, bringing the routing back to board.ses
rr --self-test board.dsn [--ses out.ses] [--screenshot out.png]
java -jar rr-0.2.0-all.jar board.dsn                 # the same without the start script
```

`rr --help` lists every option, `rr --version` prints the version. The options are explained in [the
reference](reference/index.md). With `--place` first the program places parts instead of routing: `rr --place
board.kicad_pcb` ([placing parts](placing/index.md)).

### By hand, with KiCad

1. In the PCB editor: **File → Export → Specctra DSN…**. Save the `.dsn` **next to the `.kicad_pcb` and
   `.kicad_pro`, with the same name**: the router then also reads what a DSN leaves out (hole clearances, the
   custom rules, the true shape of custom pads, which zone has the copper; [the full list](rules/index.md)).
2. Route: `rr board.dsn`, or **Open DSN…** and **Route** in [the window](window/index.md).
3. In KiCad: **File → Import → Specctra Session…**, refill the zones (**B**) and run the design rules check.

!i The drill file may list the same hole twice, 0.250 mm and 0.250 mm. KiCad's import gives a via with exactly the
!i hole of the class `Default` the hole of its own net's class instead, so for a net whose class has another one the
!i session names a hole a millionth of a millimetre larger. [The plugin](kicad-plugin/index.md) sets the exact hole.

!w **A sheet whose name ends in a line break** gives its nets a name with a line break in it. Such a design is
!w routed (the router says so at the start), but KiCad's import of the session finds no net by such a name and leaves
!w their tracks without one, which the design rules check then reports as shorts. [The plugin](kicad-plugin/index.md)
!w gives those tracks their net; by hand, rename the sheet and export again.

## Reading the result

When the routing is done the router measures the session it wrote against the rules, and says so. A run on a
small board ends like this:

```
rules: trace 0.3048 mm, clearance 0.2 mm, via 0.6/0.4 mm; 2 layers, 29 pads
from board.kicad_pro: edge clearance 0.001 mm
11/13 connections routed (F.Cu: 20, B.Cu: 2; 0 vias), length ratio 1.056, 0.5s -> board.ses
  unrouted: net Net-(C2-Pad2): C2-2 -> R1-2: its way has room, but the via it needs does not fit (no room
    beside the via): beside it a trace of GND, a keepout
  unrouted: net Net-(C1-Pad1): U1-1 -> U1-4: its way has room, but the via it needs does not fit (no via
    may stand there): beside it a keepout, pad Ref**_2-0
  what is open, by the part in its way:
    at C2: 1 connection open, 1 whose via does not fit. In the way: traces of GND
    at U1: 1 connection open, 1 whose via does not fit. In the way: the board's own: pad Ref**_2-0, a keepout
  1 net ends no wider than the pads they end on
measured from board.ses: smallest gap trace-pad 0.2069, trace-trace 0.3921 (rule 0.2), trace-edge 0.2479
  (rule 0.001) mm; 0 crossings; widths as ruled -> OK
```

(The long lines are wrapped here; the router writes each on one line.) First the rules it took, so you can
check them against what the board is meant to be made with; then the count; then the open connections.

What you get:

- **How much is routed**, by layer, with the vias and how much longer the traces are than straight lines.
- **Every connection left open, and why**: no room in a gap on its way (and between what), traces across its
  way, no way at all, a via that does not fit, a trace that broke a rule, no copper of its plane within reach.
- **Pins left with nothing joined to them**, in one line: `1 pin of an open connection has nothing joined to
  it (floating; look at these first): /power/EN_EXT: U10-1`. Most open connections part a net in two pieces
  that each still hold several pins; these leave a pin on its own, which is the kind that makes an input float.
- **What is in the way, part by part**: the router's own traces and vias (which it could have put elsewhere),
  or the board's own pads, copper and edge (which only a change of the board moves). That second kind is a hint
  to move a part.
- **Pads no trace can reach at all**, each with its net and the reason.
- **Pairs that run over a split in the plane beside them**, [each with the place](pairs/index.md#over-a-split).
- **The measurement**: every trace and via against other nets' copper, the keepouts and the board edge, the
  widths, anything off the board. A gap that breaks a rule is given with its two nets, its layer and its place.
- **Traces narrower than their net's class**, for every net whose class is wider than the default: [each place, and what
  it carries](#narrower-than-the-class).
- **Remarks** on what the router did that you should know: a net drawn narrower near a small pad, traces
  necked inside a fine-pitch part, plane pads joined by a trace.

The exit status says how the run ended, for scripts:

| Status | Meaning |
|---|---|
| 0 | every connection routed, every pad reached, and the written SES measured clean |
| 1 | the SES is clean, but a connection is open or a pad cannot be reached |
| 2 | a wrong command line, or a `-Dwe.*` switch the router does not have |
| 3 | the written SES breaks a rule (the last line says `VIOLATIONS`): not to be used as it is |
| 4 | the SES is clean, but a differential pair is not laid as asked: see [differential pairs](pairs/index.md#when-a-pair-cannot-be-laid) |
| 5 | the SES is clean, but one of the routings it was chosen from failed and was left out (a line `WARNING: variant ...` says which): a fault of the router to report, with the log. Something may be open too |
| 6 | no result: the board or a file with it could not be read, written or used, and the message says why |
| 7 | no result: the router ran out of memory (give Java more, `-Xmx`) |
| 8 | no result: the router failed, a fault of its own to report, with the stack trace |

Status 1 with no session written comes from Java itself, which could not start the router (more memory asked for
than there is, for example).

<a id="narrower-than-the-class"></a>

### Traces narrower than their class

A net class's width is a default to KiCad, not a rule: its design rules check does not tell that a 2 mm supply
is drawn 0.8 mm wide somewhere. The report does:

```
narrower than the net's class asks, where no copper of that width joins the same (...):
  BUS_5V, 2 mm by its class: 0.8 mm wide for 5.6 mm, 3 milliohm, 2.03 A, on B.Cu at (257.03, -143.00), the only
    way to F1-1; 0.8 mm wide for 2.2 mm, 1 milliohm, 2.03 A, on F.Cu at (259.97, -220.74), the only way to F1-1; ...
```

The current is the one that warms the stretch by 10 C on copper of 35 um (IPC-2221), not what the net carries: the
router does not know that. Look at the stretches that many pads hang on first (they come first), and at those to
a pad that carries much, a fuse or a regulator. The log says four of a net, the notes (`board.notes.json`, written beside the session) all of them.

!i Not told: a stretch with copper of full width beside it, a trace as wide as the pad it ends at, stretches under 0.3 mm,
!i and the ways to the balls of a BGA, which have a line of their own.

!w **Before you have a board made**, import the session into KiCad, refill the zones and run KiCad's design
!w rules check. The router measures its own result, but KiCad's check is the one that counts.

### Fewer vias than a wide trace asks

One via carries about what a trace as wide as itself does, so a 2 mm supply that changes layer, or goes down into its
plane, wants three. The router adds them where they fit. Where they do not, the place is left with what it has, and
the report says so, a line a place:

```
WARNING: 2 places have fewer vias than the width of their trace asks: add vias by hand, or give the place more room and route again:
  +5V at J3-77, J3-79, J3-81 (109.22, -98.80): 1 via where its 2 mm width asks 3; no room beside it (a trace of ETH_N on F.Cu, a trace of MODE on B.Cu)
  VCC at JP2-2 (100.37, -68.80): 1 via where its 0.5 mm width asks 2; its own copper has no place for another there
```

Each names the net, the pads the via is at, the place, the vias there against the vias asked, and what keeps more out:
copper of other nets beside it (the nearest are named), or the net's own trace being too short or too narrow there to
hold a second. All the current of the trace passes those vias. Look at these places on a supply before the board is
made: add vias by hand, or move what is named and route again. The notes have each as a warning of its own, with its
place, so the plugin's window of notes can take you there.

!i The router does not know what current a net carries: it tells every place that is short by the trace's width, also
!i one where little flows.

## What the router does with your board

A board is more than nets from pad to pad. In short (each has a page of its own):

- **[Differential pairs](pairs/index.md)** are recognised by their names and reported on. They are routed as
  pairs, side by side at their gap with their lengths matched.
- **[Planes and pours](planes/index.md)** are left to KiCad's fill: their nets get vias down to the plane, not
  traces. After the routing the router counts what the fill will leave joined.
- **[Ball-grid arrays](bga/index.md)** get their dog-bone vias and their ways out between the balls before the
  routing starts, as a designer lays them.
- **[Trace widths](bga/index.md#trace-widths)** follow the net classes, narrowed where a trace must pass
  between fine pads or ends on a small one.
- **[The design rules](rules/index.md)**: the net classes, the custom rules of the `.kicad_dru`, rule areas,
  keepouts, and the tracks you locked.
- **[Large boards](long-runs/index.md)** take hours: how to spend cores and memory, and how to stop a run and
  go on with it later.

## Where to go next

- [The KiCad plugin](kicad-plugin/index.md): installing, routing, watching, importing, the notes.
- [The router's window](window/index.md): watching a routing, stopping and improving it, the settings.
- [Differential pairs](pairs/index.md), [planes and pours](planes/index.md), [ball-grid arrays and trace
  widths](bga/index.md), [the design rules](rules/index.md).
- [Large boards: time, memory and checkpoints](long-runs/index.md).
- [Placing parts](placing/index.md): a board with only its connectors placed, and the rest put on it.
- [The reference](reference/index.md): every option, the settings file, the router as a library.
- [Routed boards](../examples/index.md): what it makes of real boards.
