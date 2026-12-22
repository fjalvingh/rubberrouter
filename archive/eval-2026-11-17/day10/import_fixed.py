# usage: import_fixed.py board.kicad_pcb session.ses pairs.json (2026-12-10)
# Imports the session into the board (a copy, with the locked pairs of day10/pairs_fixed.py on it) and, where
# the import took the locked tracks away (KiCad's session import replaces the board's copper), puts them back
# from pairs.json. Via drills as tools/import_ses.py.
import json, os, re, sys
import pcbnew
pcb, ses, pj = sys.argv[1:4]
assert os.path.exists(os.path.splitext(pcb)[0] + '.kicad_pro'), 'no .kicad_pro beside the board'
drills = {}
for d, h in re.findall(r'\(padstack\s+"?[^"\s]*_(\d+(?:\.\d+)?):(\d+(?:\.\d+)?)_um"?', open(ses).read()):
    drills[round(float(d))] = float(h)
b = pcbnew.LoadBoard(pcb)
before = sum(1 for t in b.GetTracks() if t.IsLocked())
assert pcbnew.ImportSpecctraSES(b, ses), 'import failed'
after = sum(1 for t in b.GetTracks() if t.IsLocked())
vias = tracks = 0
for t in b.GetTracks():
    if t.GetClass() == 'PCB_VIA':
        vias += 1
        if t.GetDrill() <= 0:
            d = round(pcbnew.ToMM(t.GetWidth(pcbnew.F_Cu)) * 1000)
            t.SetDrill(pcbnew.FromMM(drills.get(d, 250.0) / 1000.0))
    else:
        tracks += 1
back = 0
if after == 0 and before > 0:
    for i in json.load(open(pj)):
        assert i['kind'] == 'track', i['kind']
        t = pcbnew.PCB_TRACK(b)
        t.SetStart(pcbnew.VECTOR2I(i['x1'], i['y1'])); t.SetEnd(pcbnew.VECTOR2I(i['x2'], i['y2']))
        t.SetWidth(i['width']); t.SetLayer(i['layer']); t.SetNet(b.FindNet(i['net'])); t.SetLocked(True)
        b.Add(t); back += 1
b.Save(pcb)
print(f'{tracks} tracks, {vias} vias from the session; locked tracks before the import {before}, after it {after}, put back {back}')
