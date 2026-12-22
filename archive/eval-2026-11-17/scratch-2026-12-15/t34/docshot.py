import sys, types
pkg = types.ModuleType('rubberrouter'); pkg.__path__ = ['REPO/kicad-plugin/rubberrouter']; sys.modules['rubberrouter'] = pkg
import pcbnew, wx
from rubberrouter import core, notes
T = '/tmp/claude-1000/s/483468442116/scratchpad/t34/b86'
board = pcbnew.LoadBoard(T + '/board.kicad_pcb'); pcbnew.ImportSpecctraSES(board, T + '/board.ses')
path = core.keep_notes(T + '/board.notes.json', T + '/board.kicad_pcb')
app = wx.App(False)
win = notes.NotesFrame(None, path, notes.Board(board)); win.SetSize((820, 560)); win.Show()
def act():
    win.tree.Select(win.items['open:Net-(C2-Pad2):C2-2,R1-2']); win.selected(); win.on_done()
    win.tree.Select(win.items['open:Net-(C1-Pad1):U1-1,U1-4']); win.selected()
    wx.CallLater(800, shot)
def shot():
    wx.Yield(); dc = wx.WindowDC(win); w, h = win.GetSize()
    bmp = wx.Bitmap(w, h); mem = wx.MemoryDC(bmp); mem.Blit(0, 0, w, h, dc, 0, 0); mem.SelectObject(wx.NullBitmap)
    bmp.SaveFile(sys.argv[1], wx.BITMAP_TYPE_PNG); win.Destroy(); app.ExitMainLoop()
wx.CallLater(1500, act); app.MainLoop()
