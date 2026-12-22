# Clicks in the notes window with a simulated mouse (offscreen): argv[1] = "single" (the check box) or "double" (the text)
import sys, os
sys.path.insert(0, 'REPO/kicad-plugin')
import types
pkg = types.ModuleType('rubberrouter'); pkg.__path__ = ['REPO/kicad-plugin/rubberrouter']; sys.modules['rubberrouter'] = pkg
import pcbnew, wx
from rubberrouter import core, notes
T = os.path.dirname(os.path.abspath(__file__)) + '/ck'
board = pcbnew.LoadBoard(T + '/board.kicad_pcb')
pcbnew.ImportSpecctraSES(board, T + '/board.ses')
path = core.keep_notes(T + '/board.notes.json', T + '/board.kicad_pcb')
app = wx.App(False)
win = notes.NotesFrame(None, path, notes.Board(board))
win.SetPosition((0, 0)); win.Show()
sim = wx.UIActionSimulator()
how = sys.argv[1]
def go():
    it = win.items['open:Net-(C2-Pad2):C2-2,R1-2']
    win.tree.Select(it); win.selected(); wx.Yield()
    dv = win.tree.GetDataView()
    r = dv.GetItemRect(dv.GetSelection(), dv.GetColumn(0))
    x = r.x + (r.height // 2 if how in ('single', 'dblbox') else r.width // 2)
    p = dv.GetMainWindow().ClientToScreen(wx.Point(x, r.y + r.height // 2))
    print(how, 'at', p, 'rect', r, flush=True)
    sim.MouseMove(p); wx.Yield()
    if how == 'single':
        sim.MouseClick()
    elif how == 'dblbox':
        sim.MouseDblClick()
    else:
        sim.MouseDblClick()
    wx.CallLater(1500, end)
def end():
    print('alive; done:', sorted(core.load_notes(path)['done']), flush=True)
    win.Destroy(); app.ExitMainLoop()
wx.CallLater(1500, go)
app.MainLoop()
