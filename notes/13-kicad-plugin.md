# The KiCad plugin

## 2026-12-08, 19:05 to 19:25: a first version (the user: "we need to have a Kicad plugin ... That should not require tests to run")

`kicad-plugin/` (the user's guide: `docs/using/`, "The plugin"). A SWIG action plugin (`pcbnew.ActionPlugin`,
present and used by other plugins on KiCad 10.0.8): a toolbar button and Tools > External Plugins.

**How it routes** (`core.py`, `prepare.py`, `plugin.py`):

1. `pcbnew.SaveBoard(work/board.kicad_pcb, board, True)`: the board as in the editor, unsaved changes
   included, without saving project settings. Tried on a loaded copy: it writes the file and leaves
   `GetFileName()` as it was. The `.kicad_pro` and `.kicad_dru` beside the board file are copied as
   `board.*` (the router reads them by the DSN's stem).
2. `prepare.py` in a Python of its own (`find_python`: KiCad's, else one on the path that can import
   pcbnew): loading a board inside the editor would load its project there. It takes out the rule areas
   that forbid neither tracks, vias nor pads and exports the DSN: `ExportSpecctraDSN` writes every rule area
   as an unnamed keepout (the mainboard: 58 keepouts with them, 40 without, the same 40 as `tools/export_dsn.py`),
   so they cannot be told apart in the DSN afterwards. Tracks stay in: the router discards those not
   `protect`/`fix` ("existing traces ... routed afresh") and keeps the rest as obstacles; `Kicad.java` reads no
   tracks from the board file.
3. Java (25 or later, checked: `java -version`) runs the jar with `-Xmx`, `--workers`, and the options typed:
   `-D`/`-X` to Java, the rest to the router. The dialog shows the output as it comes (a timer flushes the
   lines every 200 ms), Stop terminates it, the exit status gives the verdict (0 all routed clean, 1 open, 3
   breaks a rule: "Import anyway").
4. `pcbnew.ImportSpecctraSES(board, ses)` (KiCad replaces the tracks and vias that are not locked), the zones
   filled if asked (`ZONE_FILLER`), `pcbnew.Refresh()`.

**Tried outside the editor** (scratch `scratchpad/plug/drive.py`: the same calls on a board loaded with
`LoadBoard`): PCBWorld's c-trigger (8 parts, routed, its 17 tracks not locked): 9/9 routed in 0.7 s, 15
existing traces discarded and routed afresh, the import 134 tracks (teardrops as fans), KiCad DRC **0 errors,
0 unconnected**. The mainboard: the export (577 parts, 3401 pads; the seven scoping area names left out).
The dialogs built without being shown, on stand-in commands: open (import offered), an export failing (none
offered, the log named), a result breaking a rule ("Import anyway"). Registering outside the editor fails
(`PgmOrNull` assertion, `SystemError`): caught in `__init__.py`. `swig/python ... memory leak of type 'ZONE *'`
lines at `prepare.py`'s exit (the areas taken out): it ends by `os._exit`.

**Not tried:** inside KiCad's editor (the user's to try), Windows and macOS (`find_python` looks beside
KiCad's executable and on the path), KiCad 9, the manager's install of the zip (`package.py`:
`build/kicad-plugin/rubberrouter-kicad-1.0.0.zip`, 3.0 MB with the jar), undo after the import.

## 2026-12-08, 19:45: the router's window (the user asked)

A tick in the dialog, **Watch the routing in the router's window**: step 3 runs `java -Xmx.. [-D/-X] -jar JAR
--app board.dsn` instead of the command line; the user routes there and exports the session under the name the
window offers (`stem(dsnPath) + ".ses"`, the work folder's `board.ses`, as `MainWindow.saveDialog` shows it) and
closes it; the plugin then offers the import if `board.ses` is there, and says so if not. Tried with stand-in
commands (the dialogs not shown): with and without the file. Not tried with the real window (it would open on
the user's screen). The window keeps its settings in `settings.json` beside the jar (`Settings.defaultPath`), in
the plugin's `jar` folder: a reinstall through the manager loses them. Next: `--ses PATH` for the window (T29, the user,
2026-12-08), so that it writes there itself, asks on closing, and on opening asks whether to start routing
(started unanswered after 5 seconds), and when the routing is done asks whether to bring it back and close.

## 2026-12-09, 11:00: `--ses` for the window (T29, done)

`rr --app board.dsn --ses PATH` (`App.main`, `MainWindow.useSes`, `sesPath`): Export SES writes PATH without
asking (the button reads "Export SES"); once the board is open the window asks "Route board.dsn now?" with a line
counting down ("Route now in 5 s", `COUNTDOWN`) and routes when unanswered (`offerToRoute`; "Not now" leaves it
unrouted); when a routing finishes or is stopped it asks "Bring this routing back to the board and close the
window?" ("Bring back and close" / "Keep the window open", `offerToBringBack`); the close button with a routing not
yet written to PATH asks "Bring back and close" / "Close without" / "Cancel" (`closeAsked`). The questions go
through `MainWindow.asker`, which the tests answer for a person: `AppTest.withASessionFile...` (two tests: route,
bring back, close, the file read back; "Not now", "Keep the window open", "Cancel", "Close without", no file).
`--ses` without a board is a wrong command line (2). The plugin passes `--ses board.ses` (`core.window_command`)
and imports at once when the window has closed and `board.ses` is there (the window asked already); its status
and the tick's tip say what the window will ask. `docs/using/`: "The window with a session file".
Tried in a real window on a virtual display (Xvfb, `RAM Selector Tree`): the question with its countdown, the
routing starting unanswered after 5 s, and after it (3:26, 400 of 400) the question "Finished: 400 of 400
connections routed. Bring this routing back to the board and close the window?". The buttons answered by the
tests only (no click on the virtual display). Not yet tried inside KiCad.

## 2026-12-15: the window of notes (T34)

Agreed with the user (`decisions.md`): a window of the plugin only, no markers on the board; it can be opened
again in a later session; a note can be marked done.

**The router**: `--notes FILE` (`cli.Notes`, written at the end of `Cli.route`): JSON with `format` 1, the
router's version, when, the DSN and SES, a `summary` (routed, connections, vias, seconds, the exit status and
what it means) and `notes`, one each: `rule` (the result breaks a rule; a variant that failed), `open` (an
open connection: net, its two pads by name, `cause` in one word, the router's explanation, `at` where its trace
broke a rule; the pads no trace can reach as one note), `hand` (a ball with a trace out to a via, or none),
`plane` (a plane pad not joined, a pad its plane does not reach, a plane in pieces), `pair` (not as asked, and
each pair's report), `remark` (narrower than the class, pours, power balls, stitching, necks, branches, ways
out). The id is kind:net:pads (the title where those are empty), the same from one routing to the next. Places
are in mm in the DSN's frame: KiCad's x and the negated y (C1602 at (82750, -63000) um in the DSN, (82.75, 63.0)
mm on the board). Test: `RouterTest.theNotesHoldEveryOpenConnection` (bareboard; the summary as the result,
one open note an open connection, ids distinct).

**The plugin**: `--notes board.notes.json` in the work folder (not with the router's window, which writes
none); after the import `core.keep_notes` keeps them beside the board as `BOARD.rubberrouter-notes.json`, with
`board` and an empty `done` (a new routing starts a new list: every track not locked is laid afresh), and
`notes.show` opens the window (`notes.NotesFrame`, a frame floating on the editor, at most one a notes file): a
head (routed, what the status means, a gauge of what is done), the notes by kind in a `TreeListCtrl` with tick
boxes, the note in full below with **Show on board** (`pcbnew.FocusOnItem` on its pads in turn, its net lit;
a place: the item of its net nearest to it), **Mark done**, **Previous**, **Next open**; **Check the board**
(also when the window opens) ticks off an open connection whose pads are joined now
(`CONNECTIVITY_DATA.GetConnectedItems(pad)`, after `BuildConnectivity`), and unticks one it ticked so that is no
longer; **Hide what is done**, **Save as text...** (`core.report_text`). Every tick is written at once. A second
action plugin, **RubberRouter notes** (`notes_24x24.png`, from `resources/notes.svg`), opens the window again
from the file. Pads by name: `core.split_pad` tries each '-' until the part is on the board.

**Tried outside the editor** (scratch `t34/drive.py`, `docshot.py`; the modules loaded without the package's
`__init__.py`, whose registration takes the process down outside the editor): 0086 routed with `--notes` (11
of 13, the two vias' opens and one remark), the session imported into a loaded copy, the window built: ticks and
**Mark done** written at once, **Next open** steps, a made-up open note between two pads the routing joins ticked
off by the check, **Show on board** without a view does nothing (caught). **Windows of tests on an offscreen
display** (`xvfb-run -a`): the first runs used the user's display and took the focus of what they typed (the
user, 2026-12-15). The window: `docs/using/notes-window.png`. **Not tried**: inside KiCad's editor (the focus, the
net lit, the second button), with the mainboard's notes (about 20 open and the remarks).
