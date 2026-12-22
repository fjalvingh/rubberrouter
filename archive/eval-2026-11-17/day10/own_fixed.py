"""own_fixed.py SESSION OUT_DIR (2026-12-10): the mainboard with its nine pairs as the router laid them alone, locked.

The test board (boards-large/omnibone-mainboard.*, no tracks) is copied to OUT_DIR/work, SESSION (a routing of
the 18 pair nets alone, the pairs phase on) is imported into the copy, every track and via that is not of a
pair net is taken off again (plane vias, the other balls' dog-bones), and what stays is locked. Written:
OUT_DIR/omnibone-mainboard.kicad_pcb, .kicad_pro, .kicad_dru, .dsn (the scoping rule areas left out of the
DSN, as tools/export_dsn.py does). Nothing but OUT_DIR is written.
"""
import os, re, shutil, sys
import pcbnew
E = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOT = os.path.dirname(os.path.dirname(E))
ses, out = sys.argv[1], sys.argv[2]
name = 'omnibone-mainboard'
nets = set(open(os.path.join(E, 'scratch-2026-12-06/round/mb18.nets')).read().split())
assert len(nets) == 18, nets
work = os.path.join(out, 'work')
os.makedirs(work, exist_ok=True)
for ext in ('.kicad_pcb', '.kicad_pro', '.kicad_dru'):
    shutil.copy2(os.path.join(ROOT, 'boards-large', name + ext), work)
pcb = os.path.join(work, name + '.kicad_pcb')
drills = {}
for d, h in re.findall(r'\(padstack\s+"?[^"\s]*_(\d+(?:\.\d+)?):(\d+(?:\.\d+)?)_um"?', open(ses).read()):
    drills[round(float(d))] = float(h)
board = pcbnew.LoadBoard(pcb)
assert len(list(board.GetTracks())) == 0
assert pcbnew.ImportSpecctraSES(board, ses), 'import failed'
tracks = list(board.GetTracks())             # read everything first
kept = {}
widths = {}
off = []
for t in tracks:
    if str(t.GetNetname()) in nets:
        c = t.GetClass()
        kept[c] = kept.get(c, 0) + 1
        if c == 'PCB_VIA':
            if t.GetDrill() <= 0:
                d = round(pcbnew.ToMM(t.GetWidth(pcbnew.F_Cu)) * 1000)
                t.SetDrill(pcbnew.FromMM(drills.get(d, 250.0) / 1000.0))
        else:
            w = round(pcbnew.ToMM(t.GetWidth()), 3)
            widths[w] = widths.get(w, 0) + 1
        t.SetLocked(True)
    else:
        off.append(t)
for t in off:                                # remove last, keep them referenced
    board.Remove(t)
pcbnew.SaveBoard(os.path.join(out, name + '.kicad_pcb'), board)
areas = [z for z in board.Zones() if z.GetIsRuleArea()
         and not (z.GetDoNotAllowTracks() or z.GetDoNotAllowVias() or z.GetDoNotAllowPads())]
removed = []
for z in areas:
    board.Remove(z)
    removed.append(z)
ok = pcbnew.ExportSpecctraDSN(board, os.path.join(out, name + '.dsn'))
for ext in ('.kicad_pro', '.kicad_dru'):
    shutil.copy2(os.path.join(work, name + ext), os.path.join(out, name + ext))
print('kept, locked: %s, widths %s; taken off: %d; export %s' % (kept, dict(sorted(widths.items())), len(off), ok))
