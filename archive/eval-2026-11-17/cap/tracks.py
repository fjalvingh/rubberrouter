"""tracks.py BOARD.kicad_pcb OUT.csv: the board's tracks, arcs (as chords) and vias, in DSN coordinates (mm, y negated). Read only."""
import sys, pcbnew
b = pcbnew.LoadBoard(sys.argv[1]); mm = lambda v: v / 1e6
out = open(sys.argv[2], 'w')
for t in b.GetTracks():
    c = t.GetClass(); net = t.GetNetname()
    if c == 'PCB_VIA':
        p = t.GetPosition(); out.write(f"via,{net},{mm(t.GetWidth(pcbnew.F_Cu)):.4f},{mm(p.x):.4f},{-mm(p.y):.4f},{mm(t.GetDrillValue()):.4f}\n")
        continue
    lay = b.GetLayerName(t.GetLayer()); w = mm(t.GetWidth())
    if c == 'PCB_ARC':
        s, m, e = t.GetStart(), t.GetMid(), t.GetEnd(); pts = [s, m, e]
    else:
        pts = [t.GetStart(), t.GetEnd()]
    for a, z in zip(pts, pts[1:]):
        out.write(f"seg,{net},{w:.4f},{mm(a.x):.4f},{-mm(a.y):.4f},{mm(z.x):.4f},{-mm(z.y):.4f},{lay}\n")
# one pad for checking the transform
for fp in b.GetFootprints():
    for p in fp.Pads():
        q = p.GetPosition(); out.write(f"pad,{fp.GetReference()}-{p.GetNumber()},{mm(q.x):.4f},{-mm(q.y):.4f}\n")
    break
