"""The window of notes: what the router said about its result (each open connection with why, what is
left to finish by hand, rules broken, planes and pairs not as asked, remarks), beside the board in the
editor, to work through. It stays open while the board is edited; it can be opened again in a later
session (the second button, "RubberRouter notes"), since the notes are kept beside the board
(`core.keep_notes`).

A note is shown on the board by its pads (or its place) and its net; it can be ticked off as done, and an
open connection that has been joined on the board since is ticked off by itself ("Check the board"). What
is only to know (a pair laid as asked, a remark) stands ticked from the start, in groups of its own at the end.
What is ticked is written to the notes file at once.
"""
import datetime
import os
import tempfile
import webbrowser

import pcbnew
import wx
import wx.dataview as dv

from . import core

try:
    import wx.svg as wxsvg
except ImportError:  # (a wxPython without it: the picture opens in the browser alone)
    wxsvg = None

ICON = {"error": wx.ART_ERROR, "warning": wx.ART_WARNING, "info": wx.ART_INFORMATION}

# why a connection is open, in a word or two (the router's cause)
WHY = {
    "fits": "fits now",
    "via": "via does not fit",
    "rule": "broke a rule",
    "channel": "no room",
    "crossing": "traces across",
    "walled": "walled in",
    "no_plane": "no plane",
    "no_place": "no place",
}


class Board:
    """The board in the editor, as the window needs it: pads by name, nets, the view."""

    def __init__(self, board):
        self.board = board

    def pad(self, name):
        got = core.split_pad(name, lambda ref: self.board.FindFootprintByReference(ref) is not None)
        if got is None:
            return None
        fp = self.board.FindFootprintByReference(got[0])
        for p in fp.Pads():
            if p.GetNumber() == got[1]:
                return p
        return None

    def part(self, ref):
        """The footprint `ref`, or None."""
        return self.board.FindFootprintByReference(ref)

    def net_code(self, name):
        if not name:
            return -1
        net = self.board.FindNet(name)
        return net.GetNetCode() if net is not None else -1

    def joined(self, names):
        """Whether the pads named are joined by copper now (KiCad's connectivity); None if a pad is
        not on the board."""
        pads = [self.pad(n) for n in names]
        if len(pads) < 2 or any(p is None for p in pads):
            return None
        self.board.BuildConnectivity()
        reach = {i.m_Uuid.AsString() for i in self.board.GetConnectivity().GetConnectedItems(pads[0])}
        return all(p.m_Uuid.AsString() in reach for p in pads[1:])

    def near(self, net, x, y):
        """The item of `net` nearest to (x, y), in mm in the DSN's frame (KiCad's y is the other way)."""
        code = self.net_code(net)
        at = pcbnew.VECTOR2I(pcbnew.FromMM(x), pcbnew.FromMM(-y))
        best, far = None, None
        items = list(self.board.GetTracks()) + [p for p in self.board.GetPads()]
        for item in items:
            if code >= 0 and item.GetNetCode() != code:
                continue
            d = (item.GetPosition() - at).EuclideanNorm()
            if far is None or d < far:
                best, far = item, d
        return best

    def show(self, item, net):
        """Centres the view on `item` and lights up `net`."""
        code = self.net_code(net)
        try:
            if code >= 0:
                self.board.SetHighLightNet(code)
                self.board.HighLightON()
            else:  # (a note on a part: no net lit from an earlier note)
                self.board.HighLightOFF()
            if item is not None:
                pcbnew.FocusOnItem(item)
            pcbnew.Refresh()
        except Exception:
            pass  # (outside the editor there is no view)


class Picture(wx.Panel):
    """A note's picture (SVG), as large as its place allows; a click opens it in the browser."""

    def __init__(self, parent, on_click):
        super().__init__(parent)
        self.svg = None
        self.SetBackgroundStyle(wx.BG_STYLE_PAINT)
        self.SetCursor(wx.Cursor(wx.CURSOR_HAND))
        self.SetToolTip("Open the picture large, in the browser")
        self.Bind(wx.EVT_PAINT, self.on_paint)
        self.Bind(wx.EVT_SIZE, lambda e: self.Refresh())
        self.Bind(wx.EVT_LEFT_UP, lambda e: on_click())

    def set(self, text):
        """Shows the SVG `text`; with None, or one that cannot be read, hides itself."""
        self.svg = None
        if text and wxsvg is not None:
            try:
                svg = wxsvg.SVGimage.CreateFromBytes(text.encode("utf-8"))
                self.svg = svg if svg.width > 0 and svg.height > 0 else None
            except Exception:
                self.svg = None
        self.Show(self.svg is not None)
        self.Refresh()

    def on_paint(self, event):
        dc = wx.AutoBufferedPaintDC(self)
        dc.SetBackground(wx.Brush(self.GetParent().GetBackgroundColour()))
        dc.Clear()
        w, h = self.GetClientSize()
        if self.svg is None or w < 20 or h < 20:
            return
        k = min(w / self.svg.width, h / self.svg.height)
        size = wx.Size(max(1, int(k * self.svg.width)), max(1, int(k * self.svg.height)))
        dc.DrawBitmap(self.svg.ConvertToScaledBitmap(size, self), (w - size.width) // 2, 0, True)


class NotesFrame(wx.Frame):
    """The notes of one board; at most one window a board (`show`)."""

    def __init__(self, parent, path, board):
        super().__init__(
            parent,
            title="RubberRouter notes",
            size=(900, 720),
            style=wx.DEFAULT_FRAME_STYLE | (wx.FRAME_FLOAT_ON_PARENT if parent else 0),
        )
        self.path = path
        self.board = board
        self.data = core.load_notes(path)
        if core.stopped_text(self.data):
            self.SetSize((900, 860))  # (what can be done stands above the list)
        self.items = {}  # note id -> tree item
        self.cycle = {}  # note id -> the next of its places to show
        panel = wx.Panel(self)

        # the head: which board, how it came out, how far the work is
        self.head = wx.StaticText(panel)
        self.head.SetFont(self.head.GetFont().Bold().Scaled(1.15))
        self.sub = wx.StaticText(panel)
        self.todo = wx.StaticText(panel)  # (of a run that stopped after the pairs: what can be done)
        self.progress = wx.Gauge(panel, range=1, size=(160, 12))
        self.count = wx.StaticText(panel)

        # the list: a group a kind, a note a line, ticked when done
        split = wx.SplitterWindow(panel, style=wx.SP_LIVE_UPDATE | wx.SP_3DSASH)
        self.tree = dv.TreeListCtrl(split, style=dv.TL_CHECKBOX | dv.TL_SINGLE)
        self.tree.AppendColumn("Note", width=480)
        self.tree.AppendColumn("Net", width=180)
        self.tree.AppendColumn("Why", width=130)
        icons = wx.ImageList(16, 16)
        self.icon = {}
        for sev, art in ICON.items():
            self.icon[sev] = icons.Add(wx.ArtProvider.GetBitmap(art, wx.ART_MENU, (16, 16)))
        self.tree.AssignImageList(icons)

        # the note in full
        side = wx.Panel(split)
        self.title = wx.StaticText(side)
        self.title.SetFont(self.title.GetFont().Bold())
        self.text = wx.TextCtrl(side, style=wx.TE_MULTILINE | wx.TE_READONLY | wx.TE_RICH2 | wx.BORDER_NONE)
        self.text.SetBackgroundColour(side.GetBackgroundColour())
        self.where = wx.StaticText(side)
        self.showb = wx.Button(side, label="Show on board")
        self.doneb = wx.Button(side, label="Mark done")
        self.picture = Picture(side, self.on_picture)
        self.pictureb = wx.Button(side, label="Picture...")
        self.pictureb.SetToolTip("Where the trouble is, drawn: opens in the browser")
        prev = wx.Button(side, label="< Previous")
        nxt = wx.Button(side, label="Next open >")
        sbox = wx.BoxSizer(wx.VERTICAL)
        sbox.Add(self.title, 0, wx.EXPAND | wx.ALL, 8)
        words = wx.BoxSizer(wx.HORIZONTAL)
        words.Add(self.text, 2, wx.EXPAND)
        words.Add(self.picture, 3, wx.EXPAND | wx.LEFT, 8)
        self.picture.Hide()
        sbox.Add(words, 1, wx.EXPAND | wx.LEFT | wx.RIGHT, 8)
        sbox.Add(self.where, 0, wx.EXPAND | wx.ALL, 8)
        row = wx.BoxSizer(wx.HORIZONTAL)
        row.Add(self.showb, 0, wx.RIGHT, 6)
        row.Add(self.doneb, 0, wx.RIGHT, 6)
        row.Add(self.pictureb, 0, wx.RIGHT, 6)
        row.AddStretchSpacer()
        row.Add(prev, 0, wx.RIGHT, 6)
        row.Add(nxt)
        sbox.Add(row, 0, wx.EXPAND | wx.ALL, 8)
        side.SetSizer(sbox)
        with_pictures = any(n.get("picture") for n in self.data["notes"])
        split.SplitHorizontally(self.tree, side, -340 if with_pictures else -230)  # (the note in full: so many pixels from the foot)
        split.SetMinimumPaneSize(140)
        split.SetSashGravity(0.7)

        # the foot
        self.hide = wx.CheckBox(panel, label="Hide what is done")
        check = wx.Button(panel, label="Check the board")
        check.SetToolTip("Ticks off each open connection that is joined on the board now")
        save = wx.Button(panel, label="Save as text...")
        close = wx.Button(panel, wx.ID_CLOSE)

        top = wx.BoxSizer(wx.HORIZONTAL)
        left = wx.BoxSizer(wx.VERTICAL)
        left.Add(self.head)
        left.Add(self.sub, 0, wx.TOP, 2)
        top.Add(left, 1, wx.EXPAND)
        right = wx.BoxSizer(wx.VERTICAL)
        right.Add(self.count, 0, wx.ALIGN_RIGHT)
        right.Add(self.progress, 0, wx.ALIGN_RIGHT | wx.TOP, 4)
        top.Add(right, 0, wx.ALIGN_CENTER_VERTICAL)
        foot = wx.BoxSizer(wx.HORIZONTAL)
        foot.Add(self.hide, 0, wx.ALIGN_CENTER_VERTICAL)
        foot.AddStretchSpacer()
        for b in (check, save, close):
            foot.Add(b, 0, wx.LEFT, 6)
        box = wx.BoxSizer(wx.VERTICAL)
        box.Add(top, 0, wx.EXPAND | wx.ALL, 10)
        box.Add(self.todo, 0, wx.EXPAND | wx.LEFT | wx.RIGHT | wx.BOTTOM, 10)
        box.Add(split, 1, wx.EXPAND | wx.LEFT | wx.RIGHT, 10)
        box.Add(foot, 0, wx.EXPAND | wx.ALL, 10)
        panel.SetSizer(box)

        self.tree.Bind(dv.EVT_TREELIST_SELECTION_CHANGED, lambda e: self.selected())
        self.tree.Bind(dv.EVT_TREELIST_ITEM_CHECKED, self.on_tick)
        # (the list's own events are acted on after wx has done with them: wx sends the tick from inside
        # its handling of the click and goes on with the item afterwards, so the list must not be built
        # anew within the handler; KiCad crashed so, 2026-12-15)
        self.tree.Bind(dv.EVT_TREELIST_ITEM_ACTIVATED, lambda e: wx.CallAfter(self.later, self.on_show))
        self.showb.Bind(wx.EVT_BUTTON, lambda e: self.on_show())
        self.doneb.Bind(wx.EVT_BUTTON, lambda e: self.on_done())
        prev.Bind(wx.EVT_BUTTON, lambda e: self.step(-1, False))
        nxt.Bind(wx.EVT_BUTTON, lambda e: self.step(1, True))
        self.hide.Bind(wx.EVT_CHECKBOX, lambda e: self.fill())
        check.Bind(wx.EVT_BUTTON, lambda e: self.on_check())
        save.Bind(wx.EVT_BUTTON, lambda e: self.on_save())
        close.Bind(wx.EVT_BUTTON, lambda e: self.Close())

        self.check_board(quiet=True)
        self.fill()
        wx.CallAfter(self.fill)  # (a selection made before the window is shown does not hold)

    # ---- the list ----

    def notes(self):
        return self.data["notes"]

    def done(self):
        return self.data["done"]

    def settled(self, n):
        """Whether nothing is left to do on the note: ticked off, or only to know."""
        return not core.to_do(n) or n.get("id") in self.done()

    def fill(self, keep=None):
        """(Re)builds the list; `keep`: the id of the note to select after."""
        sel = self.current()
        keep = keep or (sel.get("id") if sel else None)
        self.tree.DeleteAllItems()
        self.items = {}
        root = self.tree.GetRootItem()
        first = None
        for label, notes, work in core.groups(self.data):
            left = sum(1 for n in notes if not self.settled(n))
            shown = [n for n in notes if not (self.hide.GetValue() and self.settled(n))]
            if not work and not shown:
                continue
            group = self.tree.AppendItem(root, "%s  (%d of %d to do)" % (label, left, len(notes)) if work else "%s  (%d)" % (label, len(notes)))
            worst = min((n.get("severity", "info") for n in notes), key=["error", "warning", "info"].index)
            self.tree.SetItemImage(group, self.icon[worst], self.icon[worst])
            self.tree.CheckItem(group, wx.CHK_CHECKED if left == 0 else wx.CHK_UNCHECKED if left == len(notes) else wx.CHK_UNDETERMINED)
            for n in shown:
                item = self.tree.AppendItem(group, n.get("title", ""), self.icon.get(n.get("severity"), -1), self.icon.get(n.get("severity"), -1), n)
                self.tree.SetItemText(item, 1, n.get("net", ""))
                self.tree.SetItemText(item, 2, WHY.get(n.get("cause", ""), n.get("cause", "")))
                if self.settled(n):
                    self.tree.CheckItem(item, wx.CHK_CHECKED)
                self.items[n.get("id")] = item
                if first is None and not self.settled(n):
                    first = item
            if work or len(notes) < 4:
                self.tree.Expand(group)
        self.update_head()
        target = self.items.get(keep) or first
        if target is not None:
            self.tree.Select(target)
            self.tree.EnsureVisible(target)
        self.selected()
        wx.CallAfter(self.selected)  # (the control reports a new selection only after its events)

    def update_head(self):
        d, s = self.data, self.data.get("summary", {})
        self.SetTitle("RubberRouter notes: %s" % d.get("board", ""))
        self.head.SetLabel(core.head_text(d))
        made = d.get("made", "")[:16].replace("T", " ")
        self.sub.SetLabel("%s  Routed %s by %s." % (s.get("said", ""), made, d.get("router", "RubberRouter")))
        width = self.GetClientSize().width
        self.sub.Wrap(max(300, width - 200))
        self.todo.SetLabel(core.stopped_text(d) or "")
        self.todo.Wrap(max(300, width - 20))
        self.todo.Show(bool(core.stopped_text(d)))
        work = [n for n in self.notes() if core.to_do(n)]
        left = sum(1 for n in work if not self.settled(n))
        self.progress.SetRange(max(1, len(work)))
        self.progress.SetValue(len(work) - left)
        self.count.SetLabel("%d of %d done" % (len(work) - left, len(work)) if work else "nothing to do")
        self.Layout()

    def current(self):
        item = self.tree.GetSelection()
        if not item.IsOk():
            return None
        return self.tree.GetItemData(item)

    def selected(self):
        n = self.current()
        if not n:
            title, text = ("", "") if self.notes() else core.nothing_text(self.data)
            self.title.SetLabel(title)
            self.text.SetValue(text)
            self.where.SetLabel("")
            self.showb.Disable()
            self.doneb.Disable()
            self.picture.set(None)
            self.pictureb.Hide()
            return
        self.title.SetLabel(n.get("title", ""))
        self.title.Wrap(max(200, self.text.GetSize().width))
        self.text.SetValue(n.get("text", ""))
        parts = []
        if n.get("net"):
            parts.append("Net: " + n["net"])
        if n.get("pads"):
            pads = n["pads"]
            parts.append("Pads: " + ", ".join(pads[:8]) + (" and %d more" % (len(pads) - 8) if len(pads) > 8 else ""))
        if n.get("parts"):
            parts.append(("Part: " if len(n["parts"]) == 1 else "Parts: ") + ", ".join(n["parts"]))
        if n.get("at"):
            a = n["at"]
            parts.append("At: (%.3f, %.3f)%s" % (a["x"], -a["y"], " on " + a["layer"] if a.get("layer") else ""))
        d = self.done().get(n.get("id"))
        if d:
            parts.append("Done: %s%s" % (d.get("when", ""), " (" + d["how"] + ")" if d.get("how") else ""))
        self.where.SetLabel("     ".join(parts))
        self.where.Wrap(max(200, self.text.GetSize().width))
        self.showb.Enable(bool(n.get("pads") or n.get("at") or n.get("net") or n.get("parts")))
        if not core.to_do(n):
            parts.append("Only to know: nothing to do")
        self.doneb.Enable(core.to_do(n))
        self.doneb.SetLabel("Not done" if d and core.to_do(n) else "Mark done")
        self.picture.set(n.get("picture"))
        self.pictureb.Show(bool(n.get("picture")))
        self.pictureb.GetParent().Layout()
        self.GetChildren()[0].Layout()

    def step(self, way, open_only):
        """Selects the previous or next note (the next not done, with `open_only`)."""
        order = [self.items[n["id"]] for _, notes, _ in core.groups(self.data) for n in notes if n.get("id") in self.items]
        if not order:
            return
        cur = self.tree.GetSelection()
        at = next((i for i, it in enumerate(order) if it == cur), -1)
        for k in range(1, len(order) + 1):
            it = order[(at + way * k) % len(order)]
            n = self.tree.GetItemData(it)
            if not open_only or not self.settled(n):
                self.tree.Select(it)
                self.tree.EnsureVisible(it)
                self.selected()
                self.on_show()
                return

    # ---- acting on a note ----

    def on_show(self):
        """The note on the board: each press its next place, pad or part (an open connection's two ends
        in turn)."""
        n = self.current()
        if not n:
            return
        places = []
        if n.get("at"):
            places.append(("at", n["at"]))
        for name in n.get("pads", []):
            places.append(("pad", name))
        for ref in n.get("parts", []):
            places.append(("part", ref))
        if not places:
            self.board.show(None, n.get("net", ""))
            return
        i = self.cycle.get(n["id"], 0) % len(places)
        self.cycle[n["id"]] = i + 1
        what, v = places[i]
        if what == "at":
            item = self.board.near(n.get("net", ""), v["x"], v["y"])
        elif what == "part":
            item = self.board.part(v)
        else:
            item = self.board.pad(v)
        self.board.show(item, n.get("net", ""))

    def on_picture(self):
        """The note's picture large, in the browser."""
        n = self.current()
        path = core.picture_page(n, tempfile.mkdtemp(prefix="rubberrouter-")) if n else None
        if path:
            webbrowser.open("file://" + path if os.sep == "/" else path)

    def mark(self, n, done, how=""):
        if not core.to_do(n):
            return  # (it stands ticked whatever is clicked: the list is built anew after)
        if done:
            self.done()[n["id"]] = {"when": datetime.datetime.now().strftime("%Y-%m-%d %H:%M"), "how": how}
        else:
            self.done().pop(n["id"], None)

    def on_done(self):
        n = self.current()
        if n:
            self.mark(n, n["id"] not in self.done(), "by hand")
            self.save()
            self.fill(keep=n["id"])

    def later(self, what, *args):
        """`what` called after an event of the list (`wx.CallAfter`), unless the window has closed since."""
        if self:
            what(*args)

    def on_tick(self, event):
        """A box ticked or unticked by hand. Called by wx from inside its handling of the click, which
        goes on with the item afterwards: the notes are marked now, the list is built anew after."""
        item = event.GetItem()
        n = self.tree.GetItemData(item)
        if n is None:  # a group: all its notes
            on = self.tree.GetCheckedState(item) == wx.CHK_CHECKED
            child = self.tree.GetFirstChild(item)
            while child.IsOk():
                self.mark(self.tree.GetItemData(child), on, "by hand")
                child = self.tree.GetNextSibling(child)
        else:
            self.mark(n, self.tree.GetCheckedState(item) == wx.CHK_CHECKED, "by hand")
        self.save()
        wx.CallAfter(self.later, self.fill, n["id"] if n else None)

    def check_board(self, quiet=False):
        """Ticks off each open connection whose pads are joined on the board now, and unticks one that
        was ticked so and is no longer. Returns (joined now, ticked off)."""
        joined = ticked = 0
        for n in self.notes():
            if n.get("kind") != "open" or len(n.get("pads", [])) != 2:
                continue
            j = self.board.joined(n["pads"])
            if j is None:
                continue
            d = self.done().get(n["id"])
            if j:
                joined += 1
                if not d:
                    self.mark(n, True, "joined on the board")
                    ticked += 1
            elif d and d.get("how") == "joined on the board":
                self.mark(n, False)
        if ticked or not quiet:
            self.save()
        return joined, ticked

    def on_check(self):
        with wx.BusyCursor():
            joined, ticked = self.check_board()
        self.fill()
        wx.MessageBox(
            "%d open connections are joined on the board now; %d of them newly ticked off." % (joined, ticked),
            "RubberRouter notes",
            wx.ICON_INFORMATION,
            self,
        )

    def on_save(self):
        name = os.path.splitext(self.path)[0].replace(".rubberrouter-notes", "") + ".rubberrouter-notes.txt"
        with wx.FileDialog(self, "Save the notes as text", defaultDir=os.path.dirname(name), defaultFile=os.path.basename(name), wildcard="Text (*.txt)|*.txt", style=wx.FD_SAVE | wx.FD_OVERWRITE_PROMPT) as fd:
            if fd.ShowModal() != wx.ID_OK:
                return
            with open(fd.GetPath(), "w", encoding="utf-8") as f:
                f.write(core.report_text(self.data))

    def save(self):
        try:
            core.save_notes(self.path, self.data)
        except OSError as e:
            wx.MessageBox("The notes could not be written to %s: %s" % (self.path, e), "RubberRouter notes", wx.ICON_ERROR, self)


_open = {}  # notes file -> its window


def show(parent, path, board):
    """Opens the window of the notes at `path` (or brings it forward if it is open); False if there are
    no notes there."""
    win = _open.get(path)
    if win:
        try:
            win.Raise()
            win.fill()
            return True
        except RuntimeError:  # (closed: the wx object is gone)
            pass
    if core.load_notes(path) is None:
        return False
    win = NotesFrame(parent, path, Board(board))
    win.Bind(wx.EVT_CLOSE, lambda e: (_open.pop(path, None), e.Skip()))
    _open[path] = win
    win.Show()
    return True
