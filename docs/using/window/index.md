---
menu:
  sort: 20
---
# The router's window

`rr` with no arguments opens the router's window; `rr --app board.dsn` opens it on a board. It is the same
router as the command line, with a view of the board that changes as the routing goes: you see the traces find
their way, the router's variants race each other, and the open connections go down.

![The window when the routing is done: 248 of 248 connections routed in a minute. A part (the mounting hole H1, top left) is selected, and the panel says what it is.](router-window-done.png)

[TOC hierarchy]

## Routing a board

| Button | What it does |
|---|---|
| **Open DSN…** | open a Specctra DSN. Keep the board's KiCad files beside it, with the same name ([why](../rules/index.md)) |
| **Route** | route the board. Once it is routed the button reads **Improve**, and goes on from the routing shown |
| **Restart** | take every trace out and route the board from nothing |
| **Stop** | stop the routing; the best result so far is kept |
| **Export SES…** | write the routed traces as a Specctra session, for KiCad's **File → Import → Specctra Session…** |
| **Export SVG…** | save a picture of the result |
| **Settings…** | the settings, below |
| **Zoom to Fit** | the whole board in view; scroll to zoom, drag with the right button to pan |

While it routes, the traces are drawn as rough sketches of their way: the router works on the topology first
(which side of each pad and trace every connection passes) and makes the geometry only at the end. Then they
straighten out into proper traces, with rounded corners and teardrops.

## What the panel tells you

- **The progress**: the stage the variants are in (candidates, global selection, rip-up, refinement, geometry,
  ...), the time gone, and an estimate of the time left. A board with differential pairs starts with **laying the
  pairs**, sometimes several times over (the number behind it): the bar then stays in its first fifth and no time
  left is given, as the board itself is routed after them. The estimate learns from earlier runs of the same
  board (`timings.json` beside the settings), and says how much longer it may take if no variant connects
  everything.
- **Connections routed, still open, vias, rip-up rounds, over-full gates**: the state of the variant shown.
  An over-full gate is a narrow place with more traces through it than fit; the negotiation's work is to bring
  them to zero.
- **Showing**: which variant you are looking at (the current best, while the routing goes) and **Variants
  (open)**, how many connections each variant still has open. The router routes several variants of each pass
  at once and keeps the best ([why](../long-runs/index.md)).
- **The layers**, the outlines and the names, each to switch on and off.
- **Click a trace, a pad or a part** to see what it is: a trace's net, layer, length and width, and its net's
  total length; a pad's net and size; a part's footprint, side, position and pads.
- **The log** at the bottom: the rules taken from the board, the warnings, and the report at the end, as the
  command line gives it ([reading the result](../index.md#reading-the-result)).

## The settings

**Settings…** shows every setting with a line on what it does, in five tabs: Speed, Routing, Rules, Teardrops
and View. The Rules tab also shows what was found in the board, and warns about what it does not give:

![The Rules tab: in green what was found for this board, from the DSN and, for the copper-to-edge clearance, from the KiCad project beside it. Each value can be set by hand instead.](settings-rules.png)

![The Speed tab: how many cores, how many variants raced, the seed, "fast, not thorough", and how many variants are routed at once.](settings-speed.png)

The settings are kept in `settings.json`: beside `settings.gradle` when run from the build, beside the
installed program's `lib/` or jar, else in your configuration folder. The file is plain JSON and may be edited by
hand: a key it does not know is ignored, a missing one takes its default.

The command line takes its own options and does not read the window's settings; the routing is the same for
the same settings and seed, whichever way it is started: both set the board's rules up by the same code.

!w A KiCad board or project file beside the DSN that is there **and cannot be read** stops the routing, as it
!w does on the command line: the message names the file. Mend or remove it. To route without a board file that
!w cannot be read, switch on **Route without a board file that cannot be read** in the Rules tab; in place of a
!w project file that cannot be read, give the copper-to-edge clearance there.

## With a session file to bring back

`rr --app board.dsn --ses board.ses [--notes board.notes.json | --no-notes]` opens the window on the board with a file to
bring the routing back to. This is how [the KiCad plugin](../kicad-plugin/index.md) uses it, and any other
program can too:

- once the board is open, a question whether to route it, counting down five seconds; unanswered, it routes
  (**Not now** leaves the board open, to route with **Route** later);
- when a routing finishes or is stopped, a question whether to bring it back: **Bring back and close** writes
  `board.ses` and closes the window, **Keep the window open** keeps it (to **Improve**, to look, or to bring
  it back later);
- **Export SES** writes `board.ses` without asking for a name;
- bringing the routing back writes the notes on it too, as `rr` does: to the file `--notes` names, else beside
  `board.ses` as `board.notes.json`; `--no-notes` leaves them out;
- `--no-ses-teardrops` leaves the teardrops out of `board.ses`, `--ses-teardrops` writes them as short tracks, whatever
  the setting *Write teardrops to the SES* says (which stays as it is). Without either, the setting holds, but a board with a
  custom rule on the angle between joined tracks (`track_angle`) gets none: as short tracks they break it;
- closing the window with a routing not yet brought back asks whether to bring it back first, close without,
  or stay.

The caller reads `board.ses` once the window has closed: it is there only if a routing was brought back, and
holds the last one brought back.

## The self-test

`rr --self-test board.dsn [--ses out.ses] [--screenshot out.png]` drives the window without a person: it opens
the board, routes it, exports the session, checks it, clicks round the view, and saves pictures of the window.
It runs without a display too. The screenshots on these pages were made that way.
