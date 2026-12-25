# usage: import_ses.py board.kicad_pcb session.ses   (imports in place; the board must be a copy)
# KiCad 10 imports every via with drill 0: each gets the drill its padstack's name gives
# (Via[0-3]_600:300_um: 0.3 mm), matched by the via's diameter; 0.25 mm where no name gives one. A hole the
# session marked with 0.001 um more, for the import to keep it, gets its exact size.
# Copper locked on the board stays: where the import took a locked track, arc or via away, it is put back.
import pcbnew, os, re, sys
pcb, ses = sys.argv[1:3]
assert os.path.exists(os.path.splitext(pcb)[0] + '.kicad_pro'), 'no .kicad_pro beside the board'
drills = {}   # diameter in um -> drill in um
for d, h in re.findall(r'\(padstack\s+"?[^"\s]*_(\d+(?:\.\d+)?):(\d+(?:\.\d+)?)_um"?', open(ses).read()):
    drills[round(float(d))] = round(float(h), 2)   # (the name may give 0.001 um more: io/Ses.holeKept)
b = pcbnew.LoadBoard(pcb)
def key(t):
    ends = sorted([(t.GetStart().x, t.GetStart().y), (t.GetEnd().x, t.GetEnd().y)])
    return (t.GetClass(), str(t.GetNetname()), int(t.GetLayer()), *ends[0], *ends[1])


locked = {key(t): t.Duplicate() for t in b.GetTracks() if t.IsLocked()}
assert pcbnew.ImportSpecctraSES(b, ses), 'import failed'
there = set(key(t) for t in b.GetTracks() if t.IsLocked())
back = [t for k, t in locked.items() if k not in there]
for t in back:
    t.SetLocked(True)
    b.Add(t)
    t.thisown = False
vias = tracks = 0
sizes = {}
for t in b.GetTracks():
    if t.GetClass() == 'PCB_VIA':
        vias += 1
        if t.GetDrill() <= 0:
            d = round(pcbnew.ToMM(t.GetWidth(pcbnew.F_Cu)) * 1000)
            t.SetDrill(pcbnew.FromMM(drills.get(d, 250.0) / 1000.0))
        if t.GetDrill() % 1000 == 1:   # (the session's mark, a hole 0.001 um larger so that the import keeps it: io/Ses.holeKept)
            t.SetDrill(t.GetDrill() - 1)
        key = (round(pcbnew.ToMM(t.GetWidth(pcbnew.F_Cu)), 3), round(pcbnew.ToMM(t.GetDrill()), 3))
        sizes[key] = sizes.get(key, 0) + 1
    else: tracks += 1
b.Save(pcb)
print(f'{tracks} tracks, {vias} vias ' + ', '.join(f'{n} of {d}/{h}' for (d, h), n in sorted(sizes.items())))
if locked: print(f'{len(locked)} locked before the import (counted above), {len(there)} still there after it, {len(back)} put back')
