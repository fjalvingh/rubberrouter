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

## 2026-12-15, evening: the router's window writes the notes; the window is the default

The user's first try in the editor (km11g-big, then 0086 from `t34/try-0086`) showed no notes: both were routed
in the router's window (`rubberrouter.json`: `"window": true`; the log: `--app`), which wrote none. km11g-big
would have none anyway: 396 of 396 routed, 0 notes (`rr --notes` on the plugin's export, 196 s). The user: the
window should write them, and "Showing the window should also be the default; not showing it hides all progress
information which is unacceptable for large boards."

- `rr --app board.dsn --ses board.ses --notes FILE` (`App`, `MainWindow.useNotes`): the notes are written when
  the routing is brought back to the session file (`exportSes` to `sesPath`), by `Notes.write` as the command
  line's (`Notes.write` takes the DSN's name in place of `Cli.Args`; the exit status moved to `Notes.exit`).
  `--notes` without `--ses` is a wrong command (2).
- The plugin: `window_command(..., notes)` passes `board.notes.json`; `DEFAULTS["window"]` is True; the tick's
  tooltip and `docs/using` say so.
- Tested: `AppTest.withASessionFileTheWindowRoutesBringsBackAndCloses` checks the notes file (headless, as the
  test task runs); the real window on an offscreen display driven by a scratch `t34/drv/Drive.java` (presses the
  bring-back question's first button): 0086 11 of 13, the two opens and the remark, as from the command line.
  The zip rebuilt (`package.py`), to be installed again.


**19:06, KiCad crashed** on a double click on a note (the user). The core dump's stack (`coredumpctl info`):
SIGSEGV in `libwx_gtk3u_core` under `wxDataViewCheckIconTextRenderer::ActivateCell` → `wxDataViewModel::ValueChanged`,
no Python frame: a click had ticked a box. wx sends `EVT_TREELIST_ITEM_CHECKED` from inside its setting of the value
and reports the change for that item afterwards; `on_tick` had built the list anew in between (`fill`,
`DeleteAllItems`), so wx went on with a freed item. Not reproduced offscreen (a simulated click with
`wx.UIActionSimulator`, scratch `t34/click.py`, on the box, a double click on the box and on the text, also with
`MALLOC_PERTURB_`: no crash; the same wx 3.2.9 as KiCad's, so the freed memory happened not to be reused). Fixed:
`on_tick` marks and saves at once and builds the list after the event (`wx.CallAfter`, through `later`, which does
nothing once the window has closed); a double click's show is put after its event too. A double click on a box now
ticks and unticks (it used to hit the list built anew). The zip rebuilt.

**19:30, the remark "1 net ends no wider than the pads they end on" said nothing usable** (the user: "quite
cryptic, and clicking it does not go anywhere"). `Router.ends` knew the nets, pads and widths and returned only the
count. Now it returns them too (`Necked.ends`, a `Router.EndNarrowed` a place: net, class width, width drawn,
pads; `stats.endsNarrowed`), and `Notes` writes one remark a net in place of the count (its places together, at the
narrowest): title `NET: 0.55 mm wide at pad U1-3`, net and pads set, so **Show on board** lights the net and goes to
each pad; the text says the class width, the width drawn and that the narrow stretch's current is to be checked.
0086's SES byte for byte as before (only the report changed); `LocalRulesTest.aWideTraceIsNoWiderThanThePadItEndsOn`
checks the note (one note for the net's two ends); the whole suite 366, all passing. Not yet so: the other remarks
(the nets routed narrower than their class, the parts necked inside, the pours) are still one line each without a
net or pad to go to.

**19:35 to 19:50, every remark on one net, part or place** (the user: "please do"). The report's remark lines
stay as they were; beside them the router keeps them one by one (`RoutingResult.Remark`: topic, severity, net,
pads, parts, place, title, text; `stats.remarks`), and `Notes` writes those in place of the line they detail:
the pours (`Pours.Sorted.remarks`, a net each: kept as copper, left to the fill, routed as traces), the power
balls joined from outside their array (a net each, a warning where it is drawn narrower than its class, with how
much), the vias added where a wide trace changes layer (a net each, at its first such via), the parts necked
inside (`Necked.remarks`, `NeckedShut.remarks`, a part each), the plane pads joined by a trace (a net each, with
its pads), the ways out and the dog-bones (`partRemarks`, with the parts), and the nets routed narrower than their
class (a net each, from `stats.narrowed`). A remark's id has its topic (two remarks on one net). The plugin: a note
with `parts` shows them in its place line and **Show on board** goes to the part (`Board.part`; a note with no net
turns the lit net off). Mended on the way (ulx3s): a plane pad had two notes with one id ("not joined to the plane"
with why, and "not reached by its plane"): the second is left out for a pad the first has; the plane notes have
the pad's place (the router's own "bridge" pads are not on the board by name); a repeated id is numbered. Tested:
ulx3s routed with notes, 246 notes, ids unique, SES byte for byte night15's; tests for the stitching, the necked
part and the dog-bones check their remarks; a made-up part note in the window offscreen (place line "Part: U1",
Show finds U1); the suite 366, all passing. Not seen yet on a board that has them all (the mainboard).
