# The placement mode (from 2026-12-24)

`rr --place`: a board with some parts placed and the others not; rr places the others so that the routing is expected
to work. Worked on in its own checkout, `~/git/routing/rubberrouter-placement`, beside the router's work in the
original one: so its decisions and its steps are kept in this file, not in `decisions.md` and `todo.md`, until it is merged.

## Decided (the user, 2026-12-24, "Yes" to both)

1. **What is placed already is read from the KiCad board**, without a file of its own. In this order: a **locked** part
   stays, always; a part **named** by an option (or selected in the plugin) is placed; a part that **touches the board**
   stays (a connector may stand over the edge); a part **wholly outside** the outline is placed.
2. **The first version requires a board outline** (Edge.Cuts), and refuses a board without one. Later a size may be given
   (`--board 100x80`; only locked parts then count as placed). A size rr finds itself is a project of its own.

Mine, not asked: a part **without pads** (a logo) is never placed, and stays wherever it is.

## The steps

1. *Done:* the initial set (`io.KicadParts`, `place.InitialSet`, `place.PlaceCli`): `rr --place --list [--move R1,C*] BOARD.kicad_pcb`
   tells which parts stay and which are to be placed.
2. *Next:* what belongs together. A decoupling capacitor is on 3V3 and GND: the nets do not say which chip it serves.
3. The placing itself, and the session that carries it back.
4. The measure: parts taken off the boards we have, placed again, routed with rr, and read against the designer's placement.

## Journal

### 2026-12-24: what KiCad 10.0.9 carries, tried on copies of rp2040-devboard

- **The DSN does not say which parts are locked**: five parts locked, nothing in the export. The `.kicad_pcb` does.
- **A board without Edge.Cuts is exported all the same**, with the box round everything as its boundary, and only a warning on
  the console. From the DSN it cannot be told from a real outline: hence the reading of the `.kicad_pcb`.
- **The session import moves parts**: a `(placement (component IMAGE (place REF X Y front|back ROT)))` moved, turned and flipped
  the three parts named, and left the others. So a SES carries a placement back. **It moves a locked part too**: only the parts rr
  placed may be named. A part sent to the back at 45 degrees is at -135 in KiCad: the convention is to be matched in step 3.
  *Not tried:* what a session with only a placement does to tracks on the board (the test board has none).
- Three board files of sixteen have any locked part, so "not locked" cannot mean "to be placed".
- In `io.Dsn` the pads are made at their final places while reading, and a net counts as a plane net by the pads its pour
  touches: both are to be done again after parts have moved.

### 2026-12-24: step 1

- The outline's area is KiCad's own (`GetBoardPolygonOutlines`) on the twelve bench boards, Glasgow, PocketBeagle and the mainboard.
- On a copy of each, every third part that can be placed put 200 mm beside the board: exactly those are told as "to place" (12 to 261 parts).
- On the boards as they are, none is.
- The router is untouched by it: the suite 510 tests, all passing; the twelve bench boards the reference's sessions byte for byte; KiCad's
  check as recorded on all twelve (`runs/place-1`).
