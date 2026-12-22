"""pairs_fixed.py OUT_DIR (2026-12-10): the mainboard with its nine pairs as the designer laid them, locked.

The test board (boards-large/omnibone-mainboard.*, no tracks) is copied to OUT_DIR/work; the tracks, arcs and
vias of the 18 pair nets are read from the designer's routed board (ref/mainboard-designers.*, a copy) and
added to the copy, locked. Written: OUT_DIR/omnibone-mainboard.kicad_pcb (with the pairs), .kicad_pro,
.kicad_dru, .dsn (the scoping rule areas left out of the DSN, as tools/export_dsn.py does), and
OUT_DIR/pairs.json (the items added, for putting them back after a session import, which replaces all copper).
Nothing but OUT_DIR is written.
"""
import json, os, shutil, sys
import pcbnew
E = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOT = os.path.dirname(os.path.dirname(E))
out = sys.argv[1]
# (the mainboard by default; else: OUT_DIR NAME REF_PCB NETS_FILE, one net a line)
name = sys.argv[2] if len(sys.argv) > 2 else 'omnibone-mainboard'
nets_file = sys.argv[4] if len(sys.argv) > 4 else os.path.join(E, 'scratch-2026-12-06/round/mb18.nets')
nets = set(l.strip() for l in open(nets_file).read().splitlines() if l.strip()) if len(sys.argv) > 4 \
    else set(open(nets_file).read().split())
assert len(nets) == 18 or len(sys.argv) > 4, nets
work = os.path.join(out, 'work')
os.makedirs(work, exist_ok=True)
# (the test board: boards-large, or the directory given as a fifth argument: a scratch copy with other rules)
base = sys.argv[5] if len(sys.argv) > 5 else os.path.join(ROOT, 'boards-large')
for ext in ('.kicad_pcb', '.kicad_pro', '.kicad_dru'):
    if os.path.exists(os.path.join(base, name + ext)):
        shutil.copy2(os.path.join(base, name + ext), work)
ref_pcb = sys.argv[3] if len(sys.argv) > 3 else os.path.join(E, 'ref', 'mainboard-designers.kicad_pcb')
assert os.path.exists(ref_pcb[:-10] + '.kicad_pro'), 'no .kicad_pro beside the reference'

# 1. read everything from the reference as plain data
ref = pcbnew.LoadBoard(ref_pcb)
items = []
for t in list(ref.GetTracks()):
    n = str(t.GetNetname())
    if n not in nets:
        continue
    c = t.GetClass()
    if c == 'PCB_VIA':
        items.append(dict(kind='via', net=n, x=t.GetPosition().x, y=t.GetPosition().y,
                          width=t.GetWidth(pcbnew.F_Cu), drill=t.GetDrill(), type=int(t.GetViaType()),
                          top=int(t.TopLayer()), bottom=int(t.BottomLayer())))
    elif c == 'PCB_ARC':
        items.append(dict(kind='arc', net=n, x1=t.GetStart().x, y1=t.GetStart().y, x2=t.GetEnd().x, y2=t.GetEnd().y,
                          xm=t.GetMid().x, ym=t.GetMid().y, width=t.GetWidth(), layer=int(t.GetLayer())))
    else:
        items.append(dict(kind='track', net=n, x1=t.GetStart().x, y1=t.GetStart().y, x2=t.GetEnd().x, y2=t.GetEnd().y,
                          width=t.GetWidth(), layer=int(t.GetLayer())))
ref_pads = sorted((str(p.GetNetname()), p.GetPosition().x, p.GetPosition().y, str(p.GetParentFootprint().GetReference()), str(p.GetNumber()))
                  for f in ref.GetFootprints() for p in f.Pads() if str(p.GetNetname()) in nets)
ref_layers = {int(l): str(ref.GetLayerName(l)) for l in {i.get('layer') for i in items if 'layer' in i}}
del ref

# 2. the copy of the test board: the pads of the pair nets must be where the reference has them
pcb = os.path.join(work, name + '.kicad_pcb')
board = pcbnew.LoadBoard(pcb)
pads = sorted((str(p.GetNetname()), p.GetPosition().x, p.GetPosition().y, str(p.GetParentFootprint().GetReference()), str(p.GetNumber()))
              for f in board.GetFootprints() for p in f.Pads() if str(p.GetNetname()) in nets)
assert pads == ref_pads, 'the pair nets\' pads differ between the test board and the reference: %d against %d' % (len(pads), len(ref_pads))
for l, nm in ref_layers.items():
    assert str(board.GetLayerName(l)) == nm, (l, nm, board.GetLayerName(l))
before = len(list(board.GetTracks()))
assert before == 0, 'the test board has tracks: %d' % before
kinds = {}
for i in items:
    net = board.FindNet(i['net'])
    assert net is not None and net.GetNetCode() > 0, i['net']
    if i['kind'] == 'via':
        t = pcbnew.PCB_VIA(board)
        t.SetPosition(pcbnew.VECTOR2I(i['x'], i['y']))
        t.SetViaType(i['type'])
        t.SetLayerPair(i['top'], i['bottom'])
        t.SetWidth(pcbnew.F_Cu, i['width'])
        t.SetDrill(i['drill'])
    else:
        t = pcbnew.PCB_ARC(board) if i['kind'] == 'arc' else pcbnew.PCB_TRACK(board)
        t.SetStart(pcbnew.VECTOR2I(i['x1'], i['y1']))
        t.SetEnd(pcbnew.VECTOR2I(i['x2'], i['y2']))
        if i['kind'] == 'arc':
            t.SetMid(pcbnew.VECTOR2I(i['xm'], i['ym']))
        t.SetWidth(i['width'])
        t.SetLayer(i['layer'])
    t.SetNet(net)
    t.SetLocked(True)
    board.Add(t)
    kinds[i['kind']] = kinds.get(i['kind'], 0) + 1
json.dump(items, open(os.path.join(out, 'pairs.json'), 'w'))
pcbnew.SaveBoard(os.path.join(out, name + '.kicad_pcb'), board)
areas = [z for z in board.Zones() if z.GetIsRuleArea()
         and not (z.GetDoNotAllowTracks() or z.GetDoNotAllowVias() or z.GetDoNotAllowPads())]
removed = []
for z in areas:
    board.Remove(z)
    removed.append(z)
ok = pcbnew.ExportSpecctraDSN(board, os.path.join(out, name + '.dsn'))
# A kept via of a size the board's rules do not have makes the export name its padstack among the vias the
# router may use: the structure's via line is put back as the test board's DSN has it (the padstack stays,
# for the kept vias).
import re
dsn_path = os.path.join(out, name + '.dsn')
text = open(dsn_path).read()
plain = open(os.path.join(base, name + '.dsn')).read()
via_line = re.search(r'^\s*\(via [^\n]*\)\s*$', plain[:plain.index('(placement')], re.M).group(0)
mine = re.search(r'^\s*\(via [^\n]*\)\s*$', text[:text.index('(placement')], re.M)
if mine.group(0) != via_line:
    print('the structure\'s via line put back: %s (the export had %s)' % (via_line.strip(), mine.group(0).strip()))
    text = text[:mine.start()] + via_line + text[mine.end():]
    open(dsn_path, 'w').write(text)
for ext in ('.kicad_pro', '.kicad_dru'):
    if os.path.exists(os.path.join(work, name + ext)):
        shutil.copy2(os.path.join(work, name + ext), os.path.join(out, name + ext))
print('added, locked: %s on %s; %d pads of the pair nets at the reference\'s places; scoping areas left out of the DSN: %s; export %s' % (
    kinds, sorted(set(ref_layers.values())), len(pads), sorted(str(z.GetZoneName()) for z in areas), ok))
