# RubberRouter

RubberRouter (`rr` for short) is a PCB autorouter. It reads a board as a Specctra DSN file, routes it, and
writes the traces back as a Specctra session (SES) that KiCad, or any tool that
speaks Specctra, imports.

**Not ready for production use.** RubberRouter is work in progress: it changes from day to day, its
options and switches may change or go without notice, and its results are still being measured against
real boards. Check whatever it gives you with KiCad's design rules check before you have a board made.

## Features

- **[KiCad plugin](https://etc.to/software/rubberrouter/using/kicad-plugin/)**: routes the open board from the PCB
  editor and brings the traces back into it.
- **[A window of its own](https://etc.to/software/rubberrouter/using/window/)**, in which you watch the routing, and
  a **[command line](https://etc.to/software/rubberrouter/using/reference/)** for scripts and long runs.
- **[Topological routing](https://etc.to/software/rubberrouter/routing-explained/)**: it first plans which way every
  trace goes, and then works out the exact lines, pulled taut, with rounded corners and teardrops.
- **[Differential pairs](https://etc.to/software/rubberrouter/using/pairs/)** are laid side by side at their gap,
  change layer together, and get meanders to make their lengths equal.
- **[Ball-grid arrays](https://etc.to/software/rubberrouter/using/bga/)** get dog-bone vias and ways out between the
  balls before the routing starts.
- **[Planes and pours](https://etc.to/software/rubberrouter/using/planes/)**: the pads of a plane net are joined to
  their plane by vias, and the priorities of overlapping zones are kept.
- **[KiCad's design rules](https://etc.to/software/rubberrouter/using/rules/)**: it reads net classes, hole
  clearances, local clearances and custom rules from the KiCad files.
- **[Several variants at once](https://etc.to/software/rubberrouter/using/long-runs/#variants-raced)**: it routes
  the board in several ways side by side and keeps the best.
- **[Repeatable](https://etc.to/software/rubberrouter/using/long-runs/#variants-raced)**: the same board, settings
  and seed always give the same result.
- **[Checkpoints](https://etc.to/software/rubberrouter/using/long-runs/#checkpoints)**: a long run can be stopped
  and gone on with later.
- **[Notes on what is left](https://etc.to/software/rubberrouter/using/kicad-plugin/#the-notes)**: it says why a
  connection stayed open, and the plugin takes you to each one.
- **[Placing parts](https://etc.to/software/rubberrouter/using/placing/)** (a first version): it puts the parts that
  lie beside the board on it, close to what they connect to, with the chips in one direction.

## How it works

RubberRouter plans the routing as topology first (which side of
each pad and trace every connection passes, in a triangulation of the board),
so traces never cross and always fit, and only then works out the geometry:
each trace pulled taut like a rubber band (hence the name), with the design
rules' clearances, rounded corners and teardrops. In detail:
[how the router routes](https://etc.to/software/rubberrouter/routing-explained/).

RubberRouter began as a port of the Python WeaveEngine and has been developed on its
own since November 2026. The two route the same boards to the same standard,
not in the same way.

## What it routes

Real boards as the router leaves them, drawn from the session files it wrote (the top layer red, the bottom blue); more,
with the figures, on [the examples page](https://etc.to/software/rubberrouter/examples/).

![km11g-big: 396 of 396 connections, 311 vias](docs/examples/km11g-big.svg)

*km11g-big*, a dense two-layer board: 396 of 396 connections, 311 vias, 3 and a half minutes, the session clean.

![The omnibone mainboard's BGA: ways out between the balls, and dog-bone vias](docs/examples/mainboard-bga.svg)

*The 484-ball BGA of the omnibone mainboard*, the board the router is being made for and does not finish yet
(1240 of 1245 connections, its differential pairs laid as pairs; KiCad finds 2 to 4 open).

## Documentation

The documentation of the router, how it is used and how it works, is published at
**[etc.to/software/rubberrouter](https://etc.to/software/rubberrouter/)**. Read it there: the site is kept up to date with this repository
and shows the diagrams, pictures and notes, which GitHub does not. Its source is [`docs/`](docs/), a directory
with an `index.md` a page.

| Document | What it is for |
|---|---|
| [Using the router](https://etc.to/software/rubberrouter/using/) | getting started, the KiCad plugin, the window, pairs, planes, BGAs, the rules, long runs, every option, the library (a page each) |
| [Examples](https://etc.to/software/rubberrouter/examples/) | routed boards: pictures of real boards as the router leaves them, with their figures |
| [How the router routes](https://etc.to/software/rubberrouter/routing-explained/) | how the router routes, step by step, with pictures |
| [Architecture](https://etc.to/software/rubberrouter/architecture/) | how the code is put together: packages, the pipeline, data flow, threads |
| [Switches](https://etc.to/software/rubberrouter/switches/) | the `-Dwe.*` switches, by group, with drawings: what each does, its default, where it stands |
| [Mathematics](https://etc.to/software/rubberrouter/mathematics/) | the mathematics behind it: whose work each step of the router rests on |

For working on the router:

| Document | What it is for |
|---|---|
| [`DEVELOPMENT.md`](DEVELOPMENT.md) | how to change the router: measuring, parity tests, fixtures, style |
| [`notes/state.md`](notes/state.md) | where the work stands: each board's baseline, the candidate switches; with `todo.md`, `decisions.md`, `tried.md`, `boards.md` beside it |
| [`notes/`](notes/README.md) | the journal: every measurement, night by night |

## Releases

**0.2.0** is the newest release, **for testing and experimenting only** ([what has changed](https://etc.to/software/rubberrouter/changes/)): the router does not yet finish the
hardest boards, and what it routes should be checked with KiCad's design rule check before a board is made.
On [the releases page](https://github.com/fjalvingh/rubberrouter/releases) are the program (`rr-0.2.0-all.jar`, run with `java -jar` on Java 25) and the
KiCad 10 plugin (`rubberrouter-kicad-0.2.0.zip`, installed with the Plugin and Content Manager's
**Install from File...**; the jar is inside it).

## Building

Java 25 (see [what you need](https://etc.to/software/rubberrouter/using/#what-you-need)); Gradle fetches a matching
toolchain by itself to build with.

```
./gradlew installDist                  # build/install/rr/bin/rr
./gradlew fatJar                       # build/libs/rr-0.2.0-all.jar
./gradlew run --args='boards/pic-programmer.dsn -o out.ses'
./run [boards/pic-programmer.dsn]       # builds what changed, opens the application (with the board)
```

How to run it, and what it does with a board: [Using the router](https://etc.to/software/rubberrouter/using/).

### The KiCad plugin

```
./gradlew fatJar
python3 kicad-plugin/package.py        # build/kicad-plugin/rubberrouter-kicad-0.2.0.zip, the jar inside it
```

Install that zip as [the plugin's page](https://etc.to/software/rubberrouter/using/kicad-plugin/#installing) says.

To work on the plugin itself, link its folder into KiCad's plugin folder instead (on Linux), with the router's jar in
its `jar` folder:

```
ln -s "$PWD/kicad-plugin/rubberrouter" ~/.local/share/kicad/10.0/scripting/plugins/rubberrouter
mkdir -p kicad-plugin/rubberrouter/jar && cp build/libs/rr-0.2.0-all.jar kicad-plugin/rubberrouter/jar/
```

Then **Tools → External Plugins → Refresh Plugins** in the PCB editor. What each file is:
[`kicad-plugin/README.md`](kicad-plugin/README.md).

## Tests

```
./gradlew test                         # everything but the tests tagged slow or app (a few minutes)
./gradlew test -PincludeSlowTests      # also the tests tagged slow
./gradlew testSlow                     # only the slow ones: a real board, end to end
./gradlew testApp                      # the application in a real window (needs a display)
```

The tests build small boards and check what the router must do with them;
`plan.PlanTest` checks that the planning phases decide the same whatever the
number of worker threads; a few compare the reader and the geometry with
stored results. See
[`DEVELOPMENT.md`](DEVELOPMENT.md).

## Benchmarks

```
java -cp build/libs/rr-0.2.0-all.jar to.etc.rr.bench.Run [--experiments] [--write]
java -cp build/libs/rr-0.2.0-all.jar to.etc.rr.bench.Perf
java -cp build/libs/rr-0.2.0-all.jar to.etc.rr.bench.DumpRoute out.json board.dsn [options]
java -cp build/libs/rr-0.2.0-all.jar to.etc.rr.bench.Perturb [--out DIR | --compare A B]
```

`Run` routes every board of `boards/` and records completion, length ratio,
vias and time (`--experiments` runs the design's E1 to E5 comparisons);
`Perf` measures the performance targets; `DumpRoute` routes one
board and writes what came out as JSON beside the SES, the tool behind every
measurement; `Perturb` routes every board over nine small perturbations in
parallel and compares two such sets, which is how a change of the routing is
judged (`DEVELOPMENT.md`). Where each board stands is in
`notes/state.md`, and every measurement in the journal, `notes/`.

## Using it as a library

See [the reference](https://etc.to/software/rubberrouter/using/reference/#using-it-as-a-library).

## How this was made

Most of RubberRouter was written by large language
models (Anthropic's Claude, in Claude Code), directed, reviewed and tested by
the project's author. Every change was checked against real boards and
KiCad's own design rules check, but you should know how it was made when you
decide how far to trust it: run KiCad's DRC before you send a board to be
made.

## License

RubberRouter is free software under the GNU General Public License, version 3:
see [LICENSE](LICENSE).
