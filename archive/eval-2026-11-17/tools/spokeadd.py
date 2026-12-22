# spokeadd.py BOARD.kicad_pcb TRACES.json [N] : T38's deciding experiment (2026-12-19). Adds the traces spoketry.py found (the first N pads' if N is
# given) to the board, which must be a copy with its .kicad_pro beside it: each a straight track of the pad's net from the pad's centre to a point in
# the zone's fill, on the zone's layer. Then the zones are filled again and the board is saved.
import pcbnew, sys, os, json, math
pcb = sys.argv[1]
assert os.path.exists(os.path.splitext(pcb)[0] + '.kicad_pro')
tr = json.load(open(sys.argv[2]))
if len(sys.argv) > 3:
    keep = []
    for t in tr:
        if t['pad'] not in keep: keep.append(t['pad'])
    keep = set(keep[:int(sys.argv[3])]); tr = [t for t in tr if t['pad'] in keep]
b = pcbnew.LoadBoard(pcb)
nets = b.GetNetsByName()
for t in tr:
    k = pcbnew.PCB_TRACK(b)
    a = math.radians(t['angle'])
    k.SetStart(pcbnew.VECTOR2I(pcbnew.FromMM(float(t['x'])), pcbnew.FromMM(float(t['y']))))
    k.SetEnd(pcbnew.VECTOR2I(pcbnew.FromMM(float(t['x'] + t['reach'] * math.cos(a))), pcbnew.FromMM(float(t['y'] + t['reach'] * math.sin(a)))))
    k.SetWidth(pcbnew.FromMM(float(t['width']))); k.SetLayer(b.GetLayerID(t['layer'])); k.SetNet(nets[t['net']])
    b.Add(k)
pcbnew.ZONE_FILLER(b).Fill(b.Zones())
b.Save(pcb)
print(len(tr), 'traces added at', len(set(t['pad'] for t in tr)), 'pads')
