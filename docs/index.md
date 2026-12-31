---
menu:
  title: RubberRouter
---
# RubberRouter, a topological PCB autorouter

RubberRouter (`rr` for short) is a PCB autorouter. It reads a board as a Specctra DSN file, routes it, and writes the traces back
as a Specctra session (SES) that KiCad, or any tool that speaks Specctra, imports. With the board's KiCad files
beside the DSN it also keeps what a DSN leaves out: hole clearances, local clearances, the custom design rules,
copper text, the true shapes of pads, which zone has the copper.

It plans the routing as topology first: which side of each pad and trace every connection passes, in a
triangulation of the board. A topology can be changed cheaply and never holds two traces that cross, and
whether everything fits is judged by counting how many traces each narrow place takes. Only then is the
geometry worked out: each trace pulled taut like a rubber band, at the design rules' clearances, with rounded
corners and teardrops. That is where its name comes from.

!w **Not ready for production use.** RubberRouter is work in progress: it changes from day to day, its
!w options and switches may change or go without notice, and its results are still being measured against
!w real boards. Check whatever it gives you with KiCad's design rules check before you have a board made.

## Features

- **[KiCad plugin](using/kicad-plugin/index.md)**: routes the open board from the PCB editor and brings the traces
  back into it.
- **[A window of its own](using/window/index.md)**, in which you watch the routing, and a
  **[command line](using/reference/index.md)** for scripts and long runs.
- **[Topological routing](routing-explained/index.md)**: it first plans which way every trace goes, and then works
  out the exact lines, pulled taut, with rounded corners and teardrops.
- **[Differential pairs](using/pairs/index.md)** are laid side by side at their gap, change layer together, and get
  meanders to make their lengths equal.
- **[Ball-grid arrays](using/bga/index.md)** get dog-bone vias and ways out between the balls before the routing
  starts.
- **[Planes and pours](using/planes/index.md)**: the pads of a plane net are joined to their plane by vias, and the
  priorities of overlapping zones are kept.
- **[KiCad's design rules](using/rules/index.md)**: it reads net classes, hole clearances, local clearances and
  custom rules from the KiCad files.
- **[Several variants at once](using/long-runs/index.md#variants-raced)**: it routes the board in several ways side
  by side and keeps the best.
- **[Repeatable](using/long-runs/index.md#variants-raced)**: the same board, settings and seed always give the same
  result.
- **[Checkpoints](using/long-runs/index.md#checkpoints)**: a long run can be stopped and gone on with later.
- **[Notes on what is left](using/kicad-plugin/index.md#the-notes)**: it says why a connection stayed open, and the
  plugin takes you to each one.
- **[Placing parts](using/placing/index.md)** (a first version): it puts the parts that lie beside the board on it,
  close to what they connect to, with the chips in one direction.

## The steps

![The router's steps, from the board to the session file.](overview.svg)

RubberRouter began as a port of the Python WeaveEngine and has been developed on its own since November 2026.

The source code and the releases are on GitHub:
[github.com/fjalvingh/rubberrouter](https://github.com/fjalvingh/rubberrouter).

## The documentation

- [Using the router](using/index.md): getting started, reading the result; and under it the KiCad plugin,
  the router's window, differential pairs, planes, ball-grid arrays and widths, the design rules, large boards,
  placing parts, and the reference of every option.
- [What has changed](changes/index.md): the releases, and what is new in each.
- [Routed boards](examples/index.md): pictures of real boards as the router leaves them, with their
  figures, among them a 484-ball BGA.
- [Compared with Freerouting](comparison/index.md): fifteen boards routed by both programs, with what each leaves open, the
  errors, the time, the vias and the length.
- [How the router routes, step by step](routing-explained/index.md): the map, capacity, the search, vias, the
  negotiation, the drawing, with pictures made by the router's own code.
- [How the placing works, step by step](placing-explained/index.md): the measure, the room for traces, the
  shaking into place, chips, pairs and capacitors.
- [The architecture](architecture/index.md): how the code is put together, the pipeline in detail, the data a
  connection lives in, threads and determinism.
- [The router's switches](switches/index.md): the `-Dwe.*` settings, by the step of the router they change,
  with what each does, its default and where it stands.
- [The mathematics behind it](mathematics/index.md): the mathematicians and computer scientists whose work
  each step of the router rests on.

How the router is built, tested and measured, and the journal of the work, are in
[the source repository](https://github.com/fjalvingh/rubberrouter) (its README, `DEVELOPMENT.md`, `notes/`).

## How this was made

Most of RubberRouter was written by large language models (Anthropic's Claude, in Claude Code), directed,
reviewed and tested by the project's author. Every change was checked against real boards and KiCad's own
design rules check, but you should know how it was made when you decide how far to trust it.

RubberRouter is free software under the GNU General Public License, version 3.
