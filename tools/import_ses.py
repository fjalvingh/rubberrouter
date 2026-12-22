# usage: import_ses.py board.kicad_pcb session.ses   (imports in place; the board must be a copy)
# KiCad 10 imports every via with drill 0: each gets the drill its padstack's name gives
# (Via[0-3]_600:300_um: 0.3 mm), matched by the via's diameter; 0.25 mm where no name gives one.
import pcbnew, os, re, sys
pcb, ses = sys.argv[1:3]
assert os.path.exists(os.path.splitext(pcb)[0] + '.kicad_pro'), 'no .kicad_pro beside the board'
drills = {}   # diameter in um -> drill in um
for d, h in re.findall(r'\(padstack\s+"?[^"\s]*_(\d+(?:\.\d+)?):(\d+(?:\.\d+)?)_um"?', open(ses).read()):
    drills[round(float(d))] = float(h)
b = pcbnew.LoadBoard(pcb)
assert pcbnew.ImportSpecctraSES(b, ses), 'import failed'
vias = tracks = 0
sizes = {}
for t in b.GetTracks():
    if t.GetClass() == 'PCB_VIA':
        vias += 1
        if t.GetDrill() <= 0:
            d = round(pcbnew.ToMM(t.GetWidth(pcbnew.F_Cu)) * 1000)
            t.SetDrill(pcbnew.FromMM(drills.get(d, 250.0) / 1000.0))
        key = (round(pcbnew.ToMM(t.GetWidth(pcbnew.F_Cu)), 3), round(pcbnew.ToMM(t.GetDrill()), 3))
        sizes[key] = sizes.get(key, 0) + 1
    else: tracks += 1
b.Save(pcb)
print(f'{tracks} tracks, {vias} vias ' + ', '.join(f'{n} of {d}/{h}' for (d, h), n in sorted(sizes.items())))
