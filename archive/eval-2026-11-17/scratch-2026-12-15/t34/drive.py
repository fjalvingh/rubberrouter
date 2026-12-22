import sys, json, os, shutil
sys.path.insert(0, 'REPO/kicad-plugin')
import types
pkg = types.ModuleType('rubberrouter'); pkg.__path__ = ['REPO/kicad-plugin/rubberrouter']; sys.modules['rubberrouter'] = pkg
import pcbnew, wx
from rubberrouter import core, notes
T = '/tmp/claude-1000/s/483468442116/scratchpad/t34/b86'
board = pcbnew.LoadBoard(T + '/board.kicad_pcb')
print('import', pcbnew.ImportSpecctraSES(board, T + '/board.ses'))
path = core.keep_notes(T + '/board.notes.json', T + '/board.kicad_pcb')
print('kept', path)
d = core.load_notes(path)
# a made-up open note whose pads the routing has joined (to see the check tick it off)
d['notes'].append({"id": "open:GND:C1-2,C3-2", "kind": "open", "severity": "warning", "net": "GND", "pads": ["C1-2", "C3-2"],
                   "title": "GND: C1-2 to C3-2 (made up)", "text": "Made up for the test: joined on the board.", "cause": "channel"})
d['notes'].insert(0, {"id": "rule:::x", "kind": "rule", "severity": "error", "net": "", "pads": [], "title": "The result breaks a design rule (made up)", "text": "Made up for the test."})
core.save_notes(path, d)
app = wx.App(False)
win = notes.NotesFrame(None, path, notes.Board(board))
win.Show()
def act():
    it = win.items['open:Net-(C2-Pad2):C2-2,R1-2']
    win.tree.Select(it); win.selected()
    win.on_show(); win.on_show()          # its two pads in turn (no view outside the editor: nothing to see)
    win.on_done()                          # marked done
    print('after done', sorted(core.load_notes(path)['done']))
    win.step(1, True)                      # the next open one
    print('now at', win.current()['id'])
    wx.CallLater(800, shot)
def shot():
    win.Raise(); wx.Yield()
    dc = wx.WindowDC(win); w, h = win.GetSize()
    bmp = wx.Bitmap(w, h); mem = wx.MemoryDC(bmp); mem.Blit(0, 0, w, h, dc, 0, 0); mem.SelectObject(wx.NullBitmap)
    bmp.SaveFile(sys.argv[1], wx.BITMAP_TYPE_PNG)
    print('done map', json.dumps(core.load_notes(path)['done']))
    print(core.report_text(core.load_notes(path)))
    win.Destroy(); app.ExitMainLoop()
wx.CallLater(1500, act)
app.MainLoop()
