import sys, os, types
sys.path.insert(0, 'REPO/kicad-plugin')
pkg = types.ModuleType('rubberrouter'); pkg.__path__ = ['REPO/kicad-plugin/rubberrouter']; sys.modules['rubberrouter'] = pkg
import pcbnew, wx
from rubberrouter import core, notes
T = os.path.dirname(os.path.abspath(__file__))
board = pcbnew.LoadBoard(T + '/board.kicad_pcb')
path = core.keep_notes(T + '/board.notes.json', T + '/board.kicad_pcb')
d = core.load_notes(path)
d['notes'].append({"id": "remark:necked:::U1", "kind": "remark", "severity": "info", "net": "", "pads": [], "parts": ["U1"],
                   "title": "U1: traces 0.165 mm wide inside it (made up)", "text": "Made up for the test."})
core.save_notes(path, d)
app = wx.App(False)
b = notes.Board(board)
shown = []
b.show = lambda item, net: shown.append((item.GetReference() if hasattr(item, 'GetReference') else item, net))
win = notes.NotesFrame(None, path, b)
win.Show()
def go():
    it = win.items['remark:necked:::U1']
    win.tree.Select(it); win.selected()
    print('where:', win.where.GetLabel()); print('show enabled:', win.showb.IsEnabled())
    win.on_show(); print('shown:', shown)
    win.Destroy(); app.ExitMainLoop()
wx.CallLater(800, go)
app.MainLoop()
