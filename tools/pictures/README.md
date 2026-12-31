# How the pictures were made

The pictures of `docs/routing-explained/` and `notes/img/` were not drawn by hand. Each small program here builds a test board, runs the
router's own code on it (`PlanarMap.build`, `Search.route`, `Sites`, `Relax.realize`), and writes an SVG of what
came out. The diagrams `pipeline.svg`, `corners.svg` and `docs/overview.svg` (the root page's) are the exception: they are drawn by hand and can be
edited as text. So are all the `sw-*.svg` of `docs/switches/` (2026-12-03): sketches, not to scale, with the
micrometre effects drawn large.

**The colours are for the site's dark page** (since 2026-12-27; before, black on white): the page's ground `#201c17`, text `#e2dbd0`,
a step's box `#23505b` with a `#71bccb` edge, what draws or repairs `#5e2b2b` with `#ec7f74`, a decision `#6b3a20` with `#ff9260`,
a frame round several steps `#2e2820`; a pad's copper `#d98c2b`, or `#8f6226` where text stands on it. A new picture takes these, on a ground of
its own: a page shows it as an image, which the site's stylesheet does not reach. `MissingPicture`, for the notes only, still draws on white.

| Picture (in `docs/routing-explained/` or `notes/img/`) | Program | Arguments |
|---|---|---|
| `map.svg` | `MapPicture` | `map.svg` |
| `route.svg` | `RoutePicture` | `route.svg` |
| `via.svg` | `ViaPicture` | `via.svg 2.263 1.511` (the via's point; `scan` lists the points where a via fits) |
| `relax.svg` | `RelaxPicture` | `relax.svg` |
| `missing-disc.svg` | `MissingPicture` | `missing-disc.svg 1 14 1 4 33` (seed, pads, the two wires, the vertex) |
| `untouched-gate.svg` | `MissingPicture` | `untouched-gate.svg 88 14 3 4 17` |

`FindMissing` and `FindMissing2` search random boards for drawing violations next to a vertex outside one
trace's triangles (`FindMissing2` only where the two wires share gates). `CountMissing` counts how often a
within-capacity topology is drawn with violations. All of them were run on 2026-11-24 against the jar of
e3c97a9 plus the measurement switches in the tree; a later router may draw the same boards differently.

To run one (the jar is built for Java 25):

```
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin
JAR=build/libs/rr-0.2.0-all.jar
mkdir -p /tmp/pics && $J/javac -cp $JAR -d /tmp/pics tools/pictures/*.java
$J/java -cp $JAR:/tmp/pics MapPicture docs/routing-explained/map.svg
```

## The routed boards

The pictures of `docs/examples/` are drawn by `BoardPicture` from a board (DSN) and what the router made of it (SES): a
whole board, a part with some mm round it, or an area in mm (the DSN's coordinates). They are kept small: the mainboard
is 700 kB. The runs of 2026-12-31, release 0.2.0's routing: km11g-big, pico-vga and ulx3s from the bench, the mainboard seed 2 of the baseline.

`BoardPicture --zones board.dsn routed.ses out.svg ...` draws the zones too (off unless asked for; no picture of `docs/` is
drawn with it): each layer's under the traces, faint in the layer's colour, open round every pad, trace and via of
another net by the board's clearance. It shows where a trace or a via ends in a zone's copper, such as the short
traces the router lays into a fill at a pad short of spokes. The pads of the zone's own net are drawn joined all
round, keepouts and holes are not cut out of it, and the picture is about twice as large.

```
BP="$J/java -cp $JAR:/tmp/pics BoardPicture"
$BP boards/km11g-big.dsn routed.ses docs/examples/km11g-big.svg 1400
$BP boards-large/ulx3s.dsn routed.ses docs/examples/ulx3s-bga.svg 1400 U1 1.5
$BP boards-large/omnibone-mainboard.dsn routed.ses docs/examples/mainboard.svg 2000
$BP boards-large/omnibone-mainboard.dsn routed.ses docs/examples/mainboard-bga.svg 1400 U1 2.5
$BP boards-large/omnibone-mainboard.dsn routed.ses docs/examples/mainboard-eth.svg 1400 33 -106 119 -62
$BP boards-large/omnibone-mainboard.dsn routed.ses docs/examples/mainboard-pcie.svg 1200 133 -140 163 -105
$BP boards-large/omnibone-mainboard.dsn routed.ses docs/using/pairs/pcie-pairs.svg 1000 136 -139 156 -114
$BP boards-large/omnibone-mainboard.dsn routed.ses docs/using/pairs/eth-pairs.svg 1000 100 -97 120 -75
$BP boards-large/omnibone-mainboard.dsn routed.ses docs/using/bga/bga-whole.svg 1000 U1 1.2
$BP boards-large/omnibone-mainboard.dsn routed.ses docs/using/bga/bga-corner.svg 1000 138.3 -149.3 150.3 -137.3
```

## The placing's before and after

`placing-before.svg` and `placing-after.svg` of `docs/using/placing/` are drawn by `placement_picture.py` (KiCad's Python,
`pcbnew`) from two KiCad board files: the parts beside the board, and placed. The parts beside the board have an orange
edge in both. The boards are km11g-big's, placed on 2026-12-27 with its chips in one direction and their capacitors beside them (`runs/place-align/big2`, not in git); work on copies.
`placing-routed.svg` is `BoardPicture` of the same placement routed (396 of 396, 284 vias), 1200 wide.

```
python3 tools/pictures/placement_picture.py 1-unplaced/km11g-big.kicad_pcb 2-placed/km11g-big.kicad_pcb \
    docs/using/placing/placing-before.svg docs/using/placing/placing-after.svg
```

## The windows

`windows.py` draws the plugin's windows offscreen (`xvfb-run`), the notes of a routed board or the routing of one; how it is called stands at
its head. The router's window: `rr --self-test boards/km11g-small.dsn --live-shot live.png --live-after 7 --screenshot done.png`, with the KiCad files
beside the DSN; it leaves the settings' tabs as `done_settings1.png` to `5` (cut off below the last field).
