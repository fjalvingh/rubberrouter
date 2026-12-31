# The plugin's windows, drawn offscreen for the documentation (tools/pictures/README.md):
#   xvfb-run -a -s "-screen 0 1600x1200x24" python3 tools/pictures/windows.py notes OUT.png NOTES.json BOARD.kicad_pcb
#   ... windows.py run OUT.png WORK      WORK: a folder with steps.txt, the list of (title, command) RunDialog takes
import sys, os, types, wx, pcbnew
sys.dont_write_bytecode = True
H = os.path.expanduser('~'); K = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'kicad-plugin', 'rubberrouter')
pk = types.ModuleType('rubberrouter'); pk.__path__ = [K]; sys.modules['rubberrouter'] = pk
from rubberrouter import core, notes, plugin
app = wx.App(False); import threading; threading.Timer(45, lambda: os._exit(9)).start()
def hook(*a):
    import traceback; traceback.print_exception(*a); os._exit(8)
sys.excepthook = hook; wx.ToolTip.Enable(False)
what, out = sys.argv[1], os.path.abspath(sys.argv[2])
def kids(w):
    return [w] + [k for c in w.GetChildren() for k in kids(c)]
def tops(f):
    r = f.tree.GetFirstChild(f.tree.GetRootItem()); o = []
    while r.IsOk(): o.append(r); r = f.tree.GetNextSibling(r)
    return o
def shot(f):
    w, h = f.GetClientSize(); bmp = wx.Bitmap(w, h); m = wx.MemoryDC(bmp); m.Blit(0, 0, w, h, wx.ClientDC(f), 0, 0); m.SelectObject(wx.NullBitmap); bmp.SaveFile(out, wx.BITMAP_TYPE_PNG); print(w, h)
if what == 'notes':
    f = notes.NotesFrame(None, sys.argv[3], notes.Board(pcbnew.LoadBoard(sys.argv[4]))); f.SetSize((1000, 860)); f.Show(); f.WarpPointer(400, 850)
    def end():
        shot(f); f.Destroy(); app.ExitMainLoop()
    def pick():
        t = f.tree; r = t.GetFirstChild(t.GetRootItem())
        while r.IsOk():
            if 'nothing to do' in t.GetItemText(r) or 'Remarks' in t.GetItemText(r): t.Collapse(r)
            r = t.GetNextSibling(r)
        n = [x for x in f.notes() if x.get('kind') == 'pair' and core.to_do(x)][0]
        [f.tree.Collapse(i) for i in tops(f)]; f.fill(n['id']); [f.tree.Collapse(i) for i in tops(f)[:1]]; f.selected(); print(f.count.GetLabel()); f.WarpPointer(400, 850); [w.SetToolTip(None) for w in kids(f)]; wx.CallLater(1500, end)
    wx.CallLater(900, pick)
else:
    work = os.path.abspath(sys.argv[3])
    say = plugin.RunDialog.say; plugin.RunDialog.say = lambda s, l: say(s, l.replace(os.path.dirname(work), '~').replace(H, '~'))
    os.chdir(work)
    d = plugin.RunDialog(None, eval(open(work + '/steps.txt').read()), work, work + '/board.ses'); d.Show()
    def look():
        if d.close.IsEnabled(): wx.CallLater(500, lambda: (shot(d), d.Destroy(), app.ExitMainLoop()))
        else: wx.CallLater(300, look)
    look()
app.MainLoop()
os._exit(0)
