---
menu:
  title: Reference
  sort: 80
---
# The reference: options, settings, library

Everything the command line takes, for the routing and for the placing, the switches behind it, the settings file,
and the router as a library.
The pages before this one say when you would want which.

[TOC hierarchy]

## Command line options

```
rr board.dsn [-o board.ses] [options]
```

Options may be abbreviated to a unique prefix and written `--opt=value`. The exit status is explained under
[reading the result](../index.md#reading-the-result).

| Option | What it does |
|---|---|
| `-o, --output FILE` | the SES to write (default: the input's name with `.ses`) |
| `--layers L [L ...]` | layers to use (default: all in the DSN) |
| `--route-power-layers` | route traces on the layers the DSN declares as power planes too (default: vias pass through them and planes lie on them, but no trace) |
| `--svg FILE` | also write an SVG picture of the result |
| `--notes FILE`, `--no-notes` | where the notes on the result go, or no notes at all (default: beside the session, its name with `.notes.json` for `.ses`). The notes are JSON, for a program to show beside the board (the plugin's window of notes) and for looking into a run afterwards: a summary (routed, connections, vias, the exit status and what it means) and one note each for a rule the result breaks, an open connection (its net, its two pads, why it is open, the router's explanation, and where its trace broke a rule if that is why), a ball left to finish by hand, a plane pad or plane not joined, a differential pair, and a remark on one net, part or place (its net, pads, parts or place where it has them). Each note has an id made of its kind, net and pads (a remark's also of what it is about), the same from one routing to the next Where a differential pair could not be laid, a page with a picture of each such pair is written beside them (`.pairs.html`) |
| `--no-vias` | every connection stays on one layer |
| `--no-teardrops`, `--no-ses-teardrops`, `--ses-teardrops` | no teardrops at all; teardrops drawn but kept out of the SES; or written to it whatever the board's rules say (default: written, as fans of short tracks, but not on a board with a custom rule on the angle between joined tracks, `track_angle`, which every such fan breaks: there KiCad can draw its own) |
| `--one-via` | one via where a trace wider than its via changes layer (default: one more for each via's width the trace has, at most four in all, beside it in the copper of both traces where they fit; and [where a main path enters a plane](../../switches/planes/index.md#we-planes-mainvias)) |
| `--no-fanout`, `--fanout-last` | no vias joining pads to their net's plane, or those vias placed only when the board is routed (default: before the routing, and after it for the pads that had no place) |
| `--no-breakout` | no ways out laid before routing at a BGA (default: a stub from each ball of the outer rows, between the balls outside it, to past the outer row, from which it is routed). They leave what stays open easy to finish by hand; where the router gets the balls out by itself, fewer may stay open without them (PocketBeagle: about 7 open instead of 30) |
| `--breakout-back` | also a way out on the far layer from the via of a dog-bone, laid before routing (default: off) |
| `--pours-as-planes` | every zone is a plane that joins what it reaches (default: on a layer that carries traces, a zone round other nets' pads is a flood that joins nothing for certain, and one round two or more of its own pads and nothing else is an island of its net that other nets keep out of; a net with islands only is routed as traces, its islands pads of it) |
| `--no-ends` | a trace wider than a pad it ends on keeps its width up to the pad (default: near the pad it is no wider than the pad) |
| `--no-branches` | a pad of a plane net that no via can join to its plane is left open (default: a trace joins it to a via or pad in the plane) |
| `--no-escape` | a BGA ball whose connection stays open gets no trace out of the array to a via (default: it gets one where there is room) |
| `--no-dogbone`, `--dogbone-depth N` | no dog-bone vias under BGAs before routing, or the ring of the array from which balls get one (default 3) |
| `--no-narrowing` | every trace at its class's width: no neck inside a BGA for the nets that end there, no narrower end on a small pad |
| `--narrow-nets` | a net whose width cannot reach one of its pads is routed narrower all along (default: a trace is narrowed only where it ends; such a pad is left open) |
| `--edge-clearance MM`, `--kicad-pro FILE` | the copper-to-edge clearance, or the KiCad project to take it from |
| `--trace-width MM`, `--clearance MM`, `--via DIAMETER DRILL` | override the DSN's rules (`--clearance` sets one clearance for every net, its class's or not) |
| `--pair WIDTH GAP` | the trace width and the gap of every differential pair, in place of the net class's (a gap that a custom rule sets inside a rule area stays) |
| `--ignore-keepouts` | drop the DSN's keepout areas (holes, and texts and drawings on copper, stay) |
| `--pair-names NAMES` | route as pairs nets that are a pair to KiCad by name and not to the router, which names them in its first lines: names with `*` and `?`, separated by commas ([which nets are pairs](../pairs/index.md#which-nets-are-pairs)) |
| `--dsn-alone` | where the `.kicad_pcb` beside the DSN cannot be read: route on the DSN alone, without the board's holes, own clearances, zones and custom rules (default: the run stops, status 6) |
| `--margin MM` | extra clearance routed with, so nothing sits on a limit (default 0.001) |
| `--workers N` | threads (default: all cores, at most 12; 1 = no parallelism). The routing is the same with any number: fewer workers take longer |
| `--portfolio N` | routing variants raced per pass, the best kept (default 8, whatever the machine; 1 = off). The workers decide how many run at once, not how many are raced: with one worker the eight are routed one after the other |
| `--heat N` | variants raced at once (default 4), never more than there are workers: `--workers 4 --heat 8` runs a heat's eight four at a time. Each works on one thread and holds a routing of the whole board, so a larger heat is faster on a machine with cores to spare and takes that much more memory (a large board: about 2 GB of heap per variant). A board the first heat connects completely ends there, so on such a board a larger heat lets more variants compete and the result can differ |
| `--fast` | quicker and less thorough: what costs most time for what it gains is left out (at most 2 variants raced unless `--portfolio` says otherwise; the repair rips a wire of an over-full gap without first trying it elsewhere, and does not negotiate again after a rule was broken), and more connections may stay open. Without it the router does all it can |
| `--quiet`, `--seed N` | no progress bar; the seed of the router's random draws (the restarts of its first choice of plans; each raced variant takes the seed plus its number). The same seed gives the same result |
| `--checkpoints DIR`, `--checkpoint-every N`, `--go-on`, `--go-on-from DIR` | write checkpoints of the run to DIR (every N rounds of the negotiation, default 10, at each round of the repair after the drawing and after the last), and go on from them, or from another run's with other settings: see [a long run stopped and gone on](../long-runs/index.md#checkpoints) |
| `--checkpoint-keep-repair` | with `--checkpoints DIR`: also keep each variant's checkpoint from where its repairs begin, in `DIR/at-repair`, to try a change of the repair from there: see [trying a change from where a run stood](../long-runs/index.md#keep-repair) |
| `--checkpoint-keep-settle` | with `--checkpoints DIR`: also keep each variant's state as its negotiation left it, in `DIR/at-settle`, to try a change of the settling or the drawing from there: see [trying a change from where a run stood](../long-runs/index.md#keep-settle) |
| `--pairs-from DIR` | take the differential pairs as another run laid them, from that run's checkpoints in DIR, and route the rest from the start: for a run that tries a change which leaves the pairs as they were. Only the board must be the same; what differs is said: see [the pairs of another run](../long-runs/index.md#pairs-from) |

What fewer variants cost, measured on a dense four-layer board with a BGA (1245 connections; five runs each, five side by side on a server):

| | Left open, a run | Time |
|---|---|---|
| the default, eight variants | 4.2 | 1:42 |
| `--portfolio 4` | 5.4 | 1:10 |
| `--portfolio 2` | 7 | 0:59 |
| `--fast` | 10.4, and a pair out of its length limit | 0:45 |

So for a quicker look take `--portfolio 4`.

## Placing: `rr --place`

```
rr --place [--list] [--move REFS] [--only REFS] [--pair-names NAMES] [-o OUT.ses] BOARD.kicad_pcb
```

With `--place` as its first argument the program places parts instead of routing, and takes these options and no
others. They are explained on [the page about placing](../placing/index.md#from-the-command-line).

| Option | What it does |
|---|---|
| `--list` | only tell which parts stay and which would be placed; nothing is written |
| `--move REFS` | place these too although they are on the board (`R1,C*`); a locked part stays |
| `--only REFS` | of the parts to place, only these |
| `--pair-names NAMES` | as for the routing: nets to take as differential pairs |
| `-o OUT.ses` | the session to write (default: `BOARD-placed.ses` beside the board) |

## The switches: `-Dwe.*`

Further behaviours are set by Java system properties, `-Dwe.NAME=VALUE` (through `RR_OPTS` for the start script,
before `-jar` for `java`, or in the plugin's **More options**). Some hundred switches:

- most are **on by default**, with `=false` as the way back (`we.padArcs`, `we.cornerCut`, `we.atRule`, ...);
- some are **off and still being judged** (`we.pairs.first=true`, `we.wideNarrow=1`, `we.replan.more=N`, ...);
- some were measured and are kept only to repeat the measurement, and some are tools that change no routing.

A switch that is off is turned on by `=true` only. All of them, grouped by the step of the router they change,
with what each does, its default and what it did on the boards, are in [the router's
switches](../../switches/index.md).

## The settings file

[The window's](../window/index.md#the-settings) settings are kept in `settings.json`: beside `settings.gradle`
when run from the build, beside the installed program's `lib/` or jar, else in your configuration folder
(`Settings.defaultPath`). It is plain JSON and may be edited by hand: a key it does not know is ignored, a
missing one takes its default. `timings.json` beside it remembers how long each board took, for the estimate of
the time left. The command line does not read them.

## Using it as a library

```java
Design design = Dsn.readDsn("board.dsn");             // the board, rules, nets
Kicad.apply(design, Kicad.readKicad("board.dsn"));    // what the .kicad_pcb/.kicad_pro beside it add
Settings settings = Settings.load();
RoutingResult result = Router.routeBoard(design.board,
    Router.args().options(new Options()).workers(8));
Ses.writeSes(design, result, "board.ses");
Check.Measured m = Check.measure(design, "board.ses"); // the written file against the rules
```

`Cli.prepare` and `Cli.route` do exactly this with the command line's options and notes; `Session.Job` runs it
on a thread with live events and cancel, for a front end. `Router.Args.stop` stops a run at its next progress
report without changing its result; `Router.Args.resume` goes on from an earlier result's `kept` routing.
Progress and events arrive through `plan.Progress` and `plan.Events`. The classes and their roles are in [the
architecture](../../architecture/index.md).
