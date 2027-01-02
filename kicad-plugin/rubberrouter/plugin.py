"""The RubberRouter plugin inside KiCad's PCB editor: buttons and menu entries (Tools > External
Plugins) that route the board in the editor with RubberRouter and bring the traces back, that place its
parts, and that show the notes of the last routing.

The work outside the editor is in `core.py`; here are the two dialogs: the settings before a routing
(`SettingsDialog`), and the routing itself with the router's own report as it runs (`RunDialog`), from
which the traces are imported into the board; and for the placing `PlaceDialog` and `PlaceRunDialog`.
"""
import math
import os
import subprocess
import threading

import pcbnew
import wx

from . import core
from . import notes
from . import teardrops


def _vias(board):
    return [t for t in board.GetTracks() if t.GetClass() == "PCB_VIA"]


def teardrops_on(board):
    """Turns KiCad's teardrops on for every via, and for every pad unless some pad has them: then the board
    has a choice of its own, which stays. KiCad draws them with its next command that changes the board.
    Turned off again are those that would reach into an area closed to tracks (`teardrops.py`: KiCad draws
    them all the same, and its check objects); gives the pads and vias they were left off."""
    pads = list(board.GetPads())
    if not any(p.GetTeardropsEnabled() for p in pads):
        for p in pads:
            p.SetTeardropsEnabled(True)
    for v in _vias(board):
        v.SetTeardropsEnabled(True)
    off = teardrops_into_closed(board)
    for p in off:
        p.SetTeardropsEnabled(False)
    return off


JOINED = 10000  # nm: two tracks whose ends are this near join, as KiCad takes it for a teardrop


def _xy(p):
    return (p.x, p.y)


def _outlines(poly):
    return [[_xy(o.CPoint(i)) for i in range(o.PointCount())] for o in (poly.Outline(k) for k in range(poly.OutlineCount()))]


def teardrops_into_closed(board):
    """The pads and vias with a teardrop turned on that would reach into an area closed to tracks."""
    closed = [z for z in list(board.Zones()) + [z for f in board.GetFootprints() for z in f.Zones()] if z.GetIsRuleArea() and z.GetDoNotAllowTracks()]
    closed = [(z, z.GetBoundingBox(), _outlines(z.Outline())) for z in closed]
    if not closed:
        return []
    tracks = {}  # (the tracks of a net on a layer)
    for t in board.GetTracks():
        if t.GetClass() != "PCB_VIA":
            tracks.setdefault((t.GetNetCode(), t.GetLayer()), []).append(t)
    off = []
    for item in list(board.GetPads()) + _vias(board):
        if item.GetTeardropsEnabled() and any(_reaches(item, layer, tracks.get((item.GetNetCode(), layer), []), closed) for layer in item.GetLayerSet().CuStack()):
            off.append(item)
    return off


def _reaches(item, layer, tracks, closed):
    """Whether a teardrop of `item` (a pad or via) at one of `tracks` would reach into an area of `closed`."""
    if not tracks:
        return False
    if item.GetClass() == "PCB_VIA":
        least = item.GetWidth(layer)
    else:
        least = min(item.GetSize(layer).x, item.GetSize(layer).y)
    length = least * item.GetTeardropBestLengthRatio()
    width = least * item.GetTeardropBestWidthRatio()
    if item.GetTeardropMaxLength() > 0:
        length = min(length, item.GetTeardropMaxLength())
    if item.GetTeardropMaxWidth() > 0:
        width = min(width, item.GetTeardropMaxWidth())
    box = item.GetBoundingBox()
    box.Inflate(int(length + width))
    closed = [(z, polys) for z, b, polys in closed if z.IsOnLayer(layer) and b.Intersects(box)]
    if not closed:
        return False
    shape = pcbnew.SHAPE_POLY_SET()
    item.TransformShapeToPolygon(shape, layer, 0, pcbnew.FromMM(0.005), pcbnew.ERROR_INSIDE)
    near = [t for t in tracks if t.GetBoundingBox().Intersects(box)]
    place = item.GetPosition()
    round_pad = item.GetClass() == "PCB_VIA" or item.GetShape(layer) == pcbnew.PAD_SHAPE_CIRCLE or (item.GetShape(layer) == pcbnew.PAD_SHAPE_OVAL and item.GetSize(layer).x == item.GetSize(layer).y)
    for t in near:
        path = _path(t)
        first, last = shape.Contains(t.GetStart()), shape.Contains(t.GetEnd())
        if first and last:
            continue
        if first or last:
            ways = [path if first else path[::-1]]
        elif t.HitTest(place):  # (a track that runs across the pad: a teardrop each way)
            ways = [[_xy(place), path[0]], [_xy(place), path[-1]]]
        else:
            continue
        for way in ways:
            more = [_path(u) for u in near if u is not t]
            more = [m if math.dist(m[0], way[-1]) <= JOINED else m[::-1] for m in more if min(math.dist(m[0], way[-1]), math.dist(m[-1], way[-1])) <= JOINED]
            more = max(more, key=lambda m: math.dist(m[0], m[-1]), default=[])  # (the longest, as KiCad takes it)
            for pad in _outlines(shape):
                drop = teardrops.outline(pad, _xy(place), way, more, t.GetWidth(), length, width, least, round_pad)
                if drop and any(teardrops.area(teardrops.common(p, drop)) > 1e-6 * pcbnew.FromMM(1) ** 2 for _, polys in closed for p in polys):
                    return True
    return False


def _path(track):
    """The points of a track from its start to its end, an arc's by eight pieces."""
    if track.GetClass() != "PCB_ARC":
        return [_xy(track.GetStart()), _xy(track.GetEnd())]
    c, r, a, d = track.GetCenter(), track.GetRadius(), track.GetArcAngleStart().AsRadians(), track.GetAngle().AsRadians()
    return [_xy(track.GetStart())] + [(c.x + r * math.cos(a + d * i / 8), c.y + r * math.sin(a + d * i / 8)) for i in range(1, 8)] + [_xy(track.GetEnd())]


def teardrops_off(board):
    for p in list(board.GetPads()) + _vias(board):
        p.SetTeardropsEnabled(False)


def _menu_item(menu, names):
    for i in menu.GetMenuItems():
        if i.GetItemLabelText().rstrip(".\u2026") in names:
            return i
        found = _menu_item(i.GetSubMenu(), names) if i.GetSubMenu() else None
        if found:
            return found
    return None


def fill_all_zones(frame):
    """KiCad's own command "Fill All Zones" (Edit menu): it fills the zones and draws the teardrops, which
    `pcbnew.ZONE_FILLER` does not."""
    names = ("Fill All Zones", wx.GetTranslation("Fill All Zones"))
    bar = frame.GetMenuBar() if frame else None
    for menu, _ in bar.GetMenus() if bar else []:
        item = _menu_item(menu, names)
        if item:
            item.GetMenu().ProcessEvent(wx.CommandEvent(wx.wxEVT_MENU, item.GetId()))
            return
    wx.MessageBox("Press B (Fill All Zones) to fill the zones and draw the teardrops.", "RubberRouter", wx.ICON_INFORMATION, frame)


class SettingsDialog(wx.Dialog):
    """What to route with: memory, threads, further options; last, as optional, another Java or router jar."""

    def __init__(self, parent, s):
        super().__init__(parent, title="RubberRouter", style=wx.DEFAULT_DIALOG_STYLE | wx.RESIZE_BORDER)
        self.s = dict(s)
        grid = wx.FlexGridSizer(cols=3, vgap=6, hgap=6)
        grid.AddGrowableCol(1)

        def number_row(label, value, most, tip):
            grid.Add(wx.StaticText(self, label=label), 0, wx.ALIGN_CENTER_VERTICAL)
            spin = wx.SpinCtrl(self, min=1, max=most, initial=int(value))
            spin.SetToolTip(tip)
            grid.Add(spin)
            grid.Add((0, 0))
            return spin

        self.memory = number_row("Memory (GB)", s["memory_gb"], 256, "The most memory the router may take; a large board with a BGA needs 8 or more")
        self.workers = number_row("Threads", s["workers"], 256, "Threads the router uses")
        grid.Add(wx.StaticText(self, label="More options"), 0, wx.ALIGN_CENTER_VERTICAL)
        self.options = wx.TextCtrl(self, value=s["options"])
        self.options.SetToolTip("For example: --heat 8 -Dwe.tidy=false. -D and -X options go to Java, the rest to the router (rr --help)")
        grid.Add(self.options, 1, wx.EXPAND)
        grid.Add((0, 0))
        grid.Add(wx.StaticText(self, label="Teardrops"), 0, wx.ALIGN_CENTER_VERTICAL)
        self.teardrops = wx.Choice(self, choices=[label for _, label in core.TEARDROPS])
        self.teardrops.SetSelection([key for key, _ in core.TEARDROPS].index(s["teardrops"]))
        self.teardrops.SetToolTip(
            "KiCad's own: KiCad draws them on the pads and vias once the traces are in; the zones are then always filled.\n"
            "As short tracks: the router's, as fans of short tracks, which count as tracks and add to a net's length.\n"
            "None: the pads' and vias' teardrops are turned off."
        )
        grid.Add(self.teardrops)
        grid.Add((0, 0))
        grid.Add(wx.StaticText(self, label=core.VIA_IN_PAD_LABEL), 0, wx.ALIGN_CENTER_VERTICAL)
        self.via_in_pad = wx.Choice(self, choices=[label for _, label in core.VIA_IN_PAD])
        self.via_in_pad.SetSelection([key for key, _ in core.VIA_IN_PAD].index(s["via_in_pad"]))
        self.via_in_pad.SetToolTip(
            "A pad that no trace can leave and no via fits beside (a ball of a fine ball grid) can be joined only by a via\n"
            "on the pad itself. Such a via must be filled and capped by the board's maker: ask whether yours does that.\n"
            "Stop and say so: the router ends before it routes, and names the pads. Make them: it places these vias.\n"
            "Never: the board is routed without them, and the connections of those pads stay open."
        )
        grid.Add(self.via_in_pad)
        grid.Add((0, 0))
        self.fill = wx.CheckBox(self, label="Fill the zones after the traces are in")
        self.fill.SetValue(bool(s["fill_zones"]))
        self.stop_at_pairs = wx.CheckBox(self, label=core.STOP_LABEL)
        self.stop_at_pairs.SetValue(bool(s["stop_at_pairs"]))
        self.stop_at_pairs.SetToolTip(
            "The differential pairs are laid first. With the tick the routing ends there if one of them cannot be laid,\n"
            "so that you can lay it by hand, lock it, and route again; the rest of the board is not routed then.\n"
            "Without the tick the whole board is routed, and such a pair as two loose traces."
        )
        self.window = wx.CheckBox(self, label="Watch the routing in the router's window")
        self.window.SetValue(bool(s["window"]))
        self.window.SetToolTip(
            "Opens the router's own window on the board. It starts routing unless you say no within 5 seconds;\n"
            "when the routing is done it asks whether to bring it back: yes closes the window, the traces\n"
            "are imported and the notes shown. Threads and further router options are then the window's own\n"
            "settings; -D and -X options still go to Java. Without the tick the router runs unseen."
        )

        # last, and named for what they are: the plugin finds both by itself, and most users leave them alone
        optional = wx.StaticBoxSizer(wx.VERTICAL, self, "Optional: leave empty to use what the plugin finds itself")
        frame = optional.GetStaticBox()
        paths = wx.FlexGridSizer(cols=3, vgap=6, hgap=6)
        paths.AddGrowableCol(1)

        def path_row(label, value, wildcard, unset, tip):
            paths.Add(wx.StaticText(frame, label=label), 0, wx.ALIGN_CENTER_VERTICAL)
            text = wx.TextCtrl(frame, value=value, size=(360, -1))
            text.SetHint(unset)
            text.SetToolTip(tip)
            paths.Add(text, 1, wx.EXPAND)
            browse = wx.Button(frame, label="...", size=(32, -1))

            def pick(_):
                with wx.FileDialog(self, label, wildcard=wildcard, style=wx.FD_OPEN | wx.FD_FILE_MUST_EXIST) as fd:
                    if fd.ShowModal() == wx.ID_OK:
                        text.SetValue(fd.GetPath())

            browse.Bind(wx.EVT_BUTTON, pick)
            paths.Add(browse)
            return text

        self.java = path_row("Override Java", s["java"], "*", "JAVA_HOME's, else the one on the path", "Another java executable, %d or later" % core.JAVA_NEEDED)
        self.jar = path_row("Override router jar", s["jar"], "Java archives (*.jar)|*.jar", "the one that came with the plugin", "Another build of the router: rr-...-all.jar")
        optional.Add(paths, 1, wx.EXPAND | wx.ALL, 6)

        note = wx.StaticText(
            self,
            label="The board is routed as it is now in the editor, its net classes and custom rules as last saved in\n"
            "the project. Locked tracks and vias stay; all other tracks and vias are replaced by the router's.",
        )
        box = wx.BoxSizer(wx.VERTICAL)
        box.Add(grid, 1, wx.EXPAND | wx.ALL, 10)
        box.Add(self.fill, 0, wx.LEFT | wx.RIGHT, 10)
        box.Add(self.stop_at_pairs, 0, wx.LEFT | wx.RIGHT | wx.TOP, 10)
        box.Add(self.window, 0, wx.LEFT | wx.RIGHT | wx.TOP, 10)
        box.Add(note, 0, wx.ALL, 10)
        box.Add(optional, 0, wx.EXPAND | wx.LEFT | wx.RIGHT, 10)
        buttons = self.CreateStdDialogButtonSizer(wx.OK | wx.CANCEL)
        self.FindWindowById(wx.ID_OK, self).SetLabel("Route")
        box.Add(buttons, 0, wx.EXPAND | wx.ALL, 10)
        self.SetSizerAndFit(box)

    def values(self):
        s = dict(self.s)
        s.update(
            java=self.java.GetValue().strip(),
            jar=self.jar.GetValue().strip(),
            memory_gb=self.memory.GetValue(),
            workers=self.workers.GetValue(),
            options=self.options.GetValue().strip(),
            teardrops=core.TEARDROPS[self.teardrops.GetSelection()][0],
            fill_zones=self.fill.GetValue(),
            stop_at_pairs=self.stop_at_pairs.GetValue(),
            via_in_pad=core.VIA_IN_PAD[self.via_in_pad.GetSelection()][0],
            window=self.window.GetValue(),
        )
        return s


class RunDialog(wx.Dialog):
    """Runs the steps (title, command) one after the other in `work`, showing what they print, and ends
    with the router's verdict; its result is ID_OK where the traces are to be imported."""

    TITLE, LAST, BUSY, TAKE = "RubberRouter: routing", "Routing", "Routing ...", "Import the traces"

    def __init__(self, parent, steps, work, ses, window=False):
        super().__init__(parent, title=self.TITLE, size=(900, 560), style=wx.DEFAULT_DIALOG_STYLE | wx.RESIZE_BORDER)
        self.steps, self.work, self.ses, self.window = steps, work, ses, window
        self.proc = None
        self.stopped = False
        self.pending = []
        self.lock = threading.Lock()
        self.log = open(os.path.join(work, "rubberrouter.log"), "w", encoding="utf-8")

        self.out = wx.TextCtrl(self, style=wx.TE_MULTILINE | wx.TE_READONLY | wx.TE_DONTWRAP)
        self.out.SetFont(wx.Font(9, wx.FONTFAMILY_TELETYPE, wx.FONTSTYLE_NORMAL, wx.FONTWEIGHT_NORMAL))
        self.status = wx.StaticText(
            self,
            label="Routing in the router's window; when it asks, bring the routing back (or close the window to leave the board as it is)."
            if window
            else self.BUSY,
        )
        self.stop = wx.Button(self, label="Stop")
        self.take = wx.Button(self, wx.ID_OK, label=self.TAKE)
        self.take.Disable()
        self.close = wx.Button(self, wx.ID_CANCEL, label="Close")
        self.close.Disable()
        self.stop.Bind(wx.EVT_BUTTON, self.on_stop)
        self.Bind(wx.EVT_CLOSE, self.on_close)

        row = wx.BoxSizer(wx.HORIZONTAL)
        row.Add(self.status, 1, wx.ALIGN_CENTER_VERTICAL)
        for b in (self.stop, self.take, self.close):
            row.Add(b, 0, wx.LEFT, 6)
        box = wx.BoxSizer(wx.VERTICAL)
        box.Add(self.out, 1, wx.EXPAND | wx.ALL, 8)
        box.Add(row, 0, wx.EXPAND | wx.LEFT | wx.RIGHT | wx.BOTTOM, 8)
        self.SetSizer(box)

        self.timer = wx.Timer(self)
        self.Bind(wx.EVT_TIMER, self.flush, self.timer)
        self.timer.Start(200)
        threading.Thread(target=self.run, daemon=True).start()

    # (the thread: the steps, their output collected for the timer to show)
    def say(self, line):
        with self.lock:
            self.pending.append(line)
        self.log.write(line + "\n")

    def run(self):
        rc = -1
        for title, cmd in self.steps:
            if self.stopped:
                break
            self.say("== " + title)
            self.say("   " + subprocess.list2cmdline(cmd))
            try:
                self.proc = subprocess.Popen(
                    cmd, cwd=self.work, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace", bufsize=1, **core.no_window()
                )
            except OSError as e:
                self.say("could not start: %s" % e)
                wx.CallAfter(self.finished, title, None)
                return
            for line in self.proc.stdout:
                self.say(line.rstrip("\n"))
            rc = self.proc.wait()
            if rc != 0 and title != self.LAST:
                wx.CallAfter(self.finished, title, rc)
                return
        wx.CallAfter(self.finished, self.LAST, rc)

    def flush(self, _=None):
        with self.lock:
            lines, self.pending = self.pending, []
        if lines:
            self.out.AppendText("\n".join(lines) + "\n")

    def finished(self, title, rc):
        self.flush()
        self.timer.Stop()
        self.log.close()
        self.stop.Disable()
        self.close.Enable()
        if self.stopped:
            self.status.SetLabel("Stopped. Nothing was changed on the board.")
        elif title != self.LAST or rc is None:
            self.status.SetLabel("%s failed (exit status %s); nothing was changed. Log: %s" % (title, rc, os.path.join(self.work, "rubberrouter.log")))
        elif self.window:
            if os.path.isfile(self.ses):
                self.status.SetLabel("The router's window brought the routing back.")
                self.take.Enable()
                self.EndModal(wx.ID_OK)  # (the window asked already: import at once)
                return
            if rc == 6 and core.refused_text(self.log_text()):
                self.verdict(rc)  # (the router took no board, and said why)
                self.Layout()
                return
            if rc != 0:
                self.status.SetLabel("The router's window failed (exit status %s); nothing was changed. Log: %s" % (rc, os.path.join(self.work, "rubberrouter.log")))
                self.Layout()
                return
            self.status.SetLabel("The router's window was closed without bringing the routing back; nothing was changed.")
        else:
            self.verdict(rc)
        self.Layout()

    def log_text(self):
        """The run's log as written so far ("" if it cannot be read)."""
        try:
            with open(os.path.join(self.work, "rubberrouter.log"), encoding="utf-8", errors="replace") as f:
                return f.read()
        except OSError:
            return ""

    def verdict(self, rc):
        self.status.SetLabel(core.verdict(rc, os.path.isfile(self.ses), os.path.join(self.work, "board.notes.json"), self.log_text()))
        self.status.Wrap(max(300, self.GetClientSize().width - 360))
        if rc in core.WITH_RESULT and os.path.isfile(self.ses):
            self.take.Enable()
            if rc == 3:
                self.take.SetLabel("Import anyway")

    def on_stop(self, _):
        self.stopped = True
        if self.proc and self.proc.poll() is None:
            self.proc.terminate()

    def on_close(self, event):
        if self.close.IsEnabled():
            event.Skip()
        else:
            self.on_stop(None)  # (closed while running: stop first; the dialog closes when the step ends)


class PlaceDialog(wx.Dialog):
    """Which parts to place: those outside the board, or those selected in the editor; and, where KiCad takes
    more nets for differential pairs than the router does (`loose`), which of those are pairs."""

    def __init__(self, parent, outside, selected, unnamed, loose="", pair_names=""):
        super().__init__(parent, title="RubberRouter: place parts")
        self.outside = wx.RadioButton(self, label="The parts outside the board (%d)" % len(outside), style=wx.RB_GROUP)
        self.selected = wx.RadioButton(self, label="The selected parts, wherever they are (%d)" % len(selected))
        self.outside.Enable(bool(outside))
        self.selected.Enable(bool(selected))
        (self.selected if selected else self.outside).SetValue(True)
        box = wx.BoxSizer(wx.VERTICAL)
        for button, names in ((self.outside, outside), (self.selected, selected)):
            box.Add(button, 0, wx.LEFT | wx.RIGHT | wx.TOP, 10)
            if names:
                some = " ".join(names[:40]) + (" ..." if len(names) > 40 else "")
                text = wx.StaticText(self, label=some)
                text.Wrap(520)
                box.Add(text, 0, wx.LEFT | wx.RIGHT | wx.TOP, 10)
        self.pairs = None
        if loose:
            text = wx.StaticText(
                self, label="Pairs to KiCad by their names, and not to the router: " + (loose if len(loose) <= 500 else loose[:500] + " ..."))
            text.Wrap(520)
            box.Add(text, 0, wx.LEFT | wx.RIGHT | wx.TOP, 10)
            row = wx.BoxSizer(wx.HORIZONTAL)
            row.Add(wx.StaticText(self, label="More differential pairs, by name"), 0, wx.ALIGN_CENTER_VERTICAL)
            self.pairs = wx.TextCtrl(self, value=pair_names)
            self.pairs.SetToolTip("Those of them to place as pairs: whole names, as above, with * and ?, separated by commas,\nsuch as *SRX*,CLK_P0; one net of a pair is enough")
            row.Add(self.pairs, 1, wx.LEFT, 6)
            box.Add(row, 0, wx.EXPAND | wx.LEFT | wx.RIGHT | wx.TOP, 10)
        note = (
            "The parts are drawn together by their signal nets, with room for traces: a first arrangement to go\n"
            "on from. All other parts stay where they are, and so does a locked part, selected or not. Tracks\n"
            "are not looked at and not moved; fill the zones again (B) afterwards. Undo takes the placing back."
        )
        if unnamed:
            note += "\n\nLeft out of the selection, for a reference the router cannot be given: " + " ".join(unnamed)
        box.Add(wx.StaticText(self, label=note), 0, wx.ALL, 10)
        box.Add(self.CreateStdDialogButtonSizer(wx.OK | wx.CANCEL), 0, wx.EXPAND | wx.ALL, 10)
        self.FindWindowById(wx.ID_OK, self).SetLabel("Place")
        self.SetSizerAndFit(box)

    def pair_names(self):
        """The pairs named; None: not asked, there being none to name."""
        return self.pairs.GetValue().strip() if self.pairs else None


class PlaceRunDialog(RunDialog):
    """Runs the placing. Where every part was placed, and the board is not too full, it closes by itself, to move them at once."""

    TITLE, LAST, BUSY, TAKE = "RubberRouter: placing", "Placing", "Placing ...", "Move the parts"

    def verdict(self, rc):
        placed = core.placements(self.ses) if rc in (0, 1) and os.path.isfile(self.ses) else []
        left = core.not_placed(self.out.GetValue())
        full = core.board_full(self.out.GetValue())
        if not placed:
            self.status.SetLabel("No part was placed (exit status %d): see above." % rc)
        elif left or full:
            self.status.SetLabel("%d parts placed; %s" % (len(placed), "; ".join(left + (["the board is full: see the note above"] if full else []))))
            self.take.Enable()
        else:
            self.take.Enable()
            self.EndModal(wx.ID_OK)


def set_drills(board, ses):
    """Gives each imported via the drill the router wrote for it (`core.via_drills`)."""
    drills = core.via_drills(ses)
    for t in board.GetTracks():
        if t.GetClass() == "PCB_VIA":
            p = t.GetPosition()
            drill = core.drill_at(drills, pcbnew.ToMM(p.x), pcbnew.ToMM(p.y))
            if drill and t.GetDrill() != pcbnew.FromMM(drill):
                t.SetDrill(pcbnew.FromMM(drill))


def name_broken_nets(board, ses):
    """Gives the copper of the nets with a line break in their name its net, which the import could not
    (`core.broken_net_points`); returns how many tracks and vias."""
    points = core.broken_net_points(ses, [str(n) for n in board.GetNetsByName().keys()])
    n = 0
    if points:
        for t in board.GetTracks():
            if not str(t.GetNetname()):
                net = core.net_at(points, [(t.GetStart().x, t.GetStart().y), (t.GetEnd().x, t.GetEnd().y)])
                if net is not None:
                    t.SetNet(board.FindNet(net))
                    n += 1
    return n


def move_parts(board, places):
    """Moves the parts to where the router put them; returns how many. A locked one is never moved."""
    parts = {str(f.GetReference()): f for f in board.GetFootprints() if not f.IsLocked()}
    n = 0
    for ref, x, y, angle in places:
        f = parts.get(ref)
        if f:
            f.SetPosition(pcbnew.VECTOR2I_MM(x, y))
            f.SetOrientationDegrees(angle)
            n += 1
    return n


class RubberRouterPlacePlugin(pcbnew.ActionPlugin):
    def defaults(self):
        self.name = "RubberRouter place parts"
        self.category = "Placement"
        self.description = "Place the parts that lie outside the board, or the selected ones, by their signal nets"
        self.show_toolbar_button = True
        self.icon_file_name = os.path.join(core.HERE, "place_24x24.png")

    def Run(self):
        board = pcbnew.GetBoard()
        parent = wx.FindWindowByName("PcbFrame")
        title = "RubberRouter: place parts"
        s = core.load_settings()
        work = core.work_dir()
        pcb = os.path.join(work, "board.kicad_pcb")
        ses = os.path.join(work, "board.ses")
        chosen = [str(f.GetReference()) for f in board.GetFootprints() if f.IsSelected() and not f.IsLocked() and f.GetPadCount()]
        selected = sorted(r for r in chosen if core.can_be_named(r))
        unnamed = sorted(r or "(none)" for r in chosen if not core.can_be_named(r))
        with wx.BusyInfo("RubberRouter: looking at the board ..."):
            java = core.find_java(s["java"])
            major = core.java_major(java) if java else 0
            jar = core.find_jar(s["jar"])
            problem = None
            if major < core.JAVA_NEEDED:
                problem = "The router needs Java %d or later, found: %s. Name one at Override Java in the dialog of the routing (the RubberRouter button)." % (
                    core.JAVA_NEEDED, "%s, Java %s" % (java, major or "?") if java else "none")
            elif not jar:
                problem = "The plugin came without a router jar: name one at Override router jar in the dialog of the routing (the RubberRouter button)."
            elif not pcbnew.SaveBoard(pcb, board, True):  # (the board as in the editor; the project not touched)
                problem = "The board could not be written to " + work
            else:
                if board.GetFileName():
                    core.stage_project(board.GetFileName(), work)  # (for the clearance it asks)
                try:
                    r = subprocess.run(core.place_command(java, jar, s["memory_gb"], pcb), capture_output=True, text=True,
                                       encoding="utf-8", errors="replace", timeout=120, **core.no_window())
                    if r.returncode != 0:
                        problem = (r.stderr or r.stdout).strip()[-1000:] or "The router ended with exit status %d." % r.returncode
                except (OSError, subprocess.SubprocessError) as e:
                    problem = str(e)
        if problem:
            wx.MessageBox(problem, title, wx.ICON_ERROR, parent)
            return
        outside = core.to_place(r.stdout)
        if not outside and not selected:
            wx.MessageBox(
                "There is nothing to place. Put the parts to place beside the board, wholly outside its outline, or select them.",
                title, wx.ICON_INFORMATION, parent)
            return
        with PlaceDialog(parent, outside, selected, unnamed, core.loose_pairs(r.stdout), s["pair_names"]) as dlg:
            if dlg.ShowModal() != wx.ID_OK:
                return
            only = selected if dlg.selected.GetValue() else ()
            named = dlg.pair_names()
        if named is not None and named != s["pair_names"]:
            s["pair_names"] = named
            core.save_settings(s)
        steps = [(PlaceRunDialog.LAST, core.place_command(java, jar, s["memory_gb"], pcb, ses, only, named or ""))]
        with PlaceRunDialog(parent, steps, work, ses) as run:
            if run.ShowModal() != wx.ID_OK:
                return
        move_parts(board, core.placements(ses))
        pcbnew.Refresh()


class RubberRouterPlugin(pcbnew.ActionPlugin):
    def defaults(self):
        self.name = "RubberRouter"
        self.category = "Routing"
        self.description = "Route the board with RubberRouter, a topological autorouter"
        self.show_toolbar_button = True
        self.icon_file_name = os.path.join(core.HERE, "icon_24x24.png")

    def Run(self):
        board = pcbnew.GetBoard()
        parent = wx.FindWindowByName("PcbFrame")
        name = board.GetFileName()
        if not name:
            wx.MessageBox("Save the board first: the router reads its project file and custom rules beside it.", "RubberRouter", wx.ICON_WARNING, parent)
            return
        s = core.load_settings()
        with SettingsDialog(parent, s) as dlg:
            if dlg.ShowModal() != wx.ID_OK:
                return
            s = dlg.values()
        core.save_settings(s)

        with wx.BusyInfo("RubberRouter: looking for Java and Python ..."):
            java = core.find_java(s["java"])
            major = core.java_major(java) if java else 0
            jar = core.find_jar(s["jar"])
            python = core.find_python()
        problems = []
        if not java:
            problems.append("No java found: install Java %d or later, or name one at Override Java in the dialog." % core.JAVA_NEEDED)
        elif major < core.JAVA_NEEDED:
            problems.append("%s is Java %s; the router needs Java %d or later: name one at Override Java in the dialog." % (java, major or "?", core.JAVA_NEEDED))
        if not jar:
            problems.append("The plugin came without a router jar: name one at Override router jar in the dialog (rr-...-all.jar).")
        if not python:
            problems.append("No Python that can load a KiCad board (import pcbnew) was found.")
        if problems:
            wx.MessageBox("\n".join(problems), "RubberRouter", wx.ICON_ERROR, parent)
            return

        work = core.work_dir()
        pcb = os.path.join(work, "board.kicad_pcb")
        dsn = os.path.join(work, "board.dsn")
        ses = os.path.join(work, "board.ses")
        routed_notes = os.path.join(work, "board.notes.json")
        if not pcbnew.SaveBoard(pcb, board, True):  # (the board as in the editor; the project not touched)
            wx.MessageBox("The board could not be written to " + work, "RubberRouter", wx.ICON_ERROR, parent)
            return
        core.stage_project(name, work)
        if s["window"]:
            route = core.window_command(java, jar, s["memory_gb"], s["options"], dsn, ses, routed_notes, s["teardrops"], s["stop_at_pairs"], s["via_in_pad"])
        else:
            route = core.router_command(java, jar, s["memory_gb"], s["workers"], s["options"], dsn, ses, routed_notes, s["teardrops"], s["stop_at_pairs"], s["via_in_pad"])
        steps = [("Export", core.prepare_command(python, pcb, dsn)), ("Routing", route)]
        with RunDialog(parent, steps, work, ses, s["window"]) as run:
            take = run.ShowModal() == wx.ID_OK
        if not take:
            return
        old = [z for z in board.Zones() if z.IsTeardropArea()]
        if s["teardrops"] != "kicad":
            teardrops_off(board)
        if not pcbnew.ImportSpecctraSES(board, ses):
            wx.MessageBox("The traces could not be imported from " + ses, "RubberRouter", wx.ICON_ERROR, parent)
            return
        set_drills(board, ses)
        name_broken_nets(board, ses)
        if s["teardrops"] == "kicad":
            off = teardrops_on(board)
            pads = [p for p in off if p.GetClass() == "PAD"]
            core.note_teardrops_off(routed_notes, ["%s-%s" % (p.GetParentFootprint().GetReference(), p.GetNumber()) for p in pads], len(off) - len(pads))
            wx.CallLater(200, fill_all_zones, parent)  # (KiCad's own command, once this one has ended)
        elif old:
            wx.CallLater(200, fill_all_zones, parent)  # (KiCad's own command takes the old ones away)
        elif s["fill_zones"]:
            with wx.BusyInfo("RubberRouter: filling the zones ..."):
                pcbnew.ZONE_FILLER(board).Fill(board.Zones())
        pcbnew.Refresh()
        # the router's notes kept beside the board, and shown
        kept = core.keep_notes(routed_notes, name) if os.path.isfile(routed_notes) else None
        if kept:
            notes.show(parent, kept, board)


class RubberRouterNotesPlugin(pcbnew.ActionPlugin):
    """The window of notes of the last routing, opened again (in a later session, after it was closed)."""

    def defaults(self):
        self.name = "RubberRouter notes"
        self.category = "Routing"
        self.description = "Show the notes of the last RubberRouter routing of this board, to work through"
        self.show_toolbar_button = True
        self.icon_file_name = os.path.join(core.HERE, "notes_24x24.png")

    def Run(self):
        board = pcbnew.GetBoard()
        parent = wx.FindWindowByName("PcbFrame")
        name = board.GetFileName()
        path = core.notes_path(name) if name else None
        if not path or not notes.show(parent, path, board):
            wx.MessageBox(
                "There are no notes of a routing of this board (%s).\nRoute it with RubberRouter first."
                % (os.path.basename(path) if path else "the board is not saved"),
                "RubberRouter notes",
                wx.ICON_INFORMATION,
                parent,
            )
