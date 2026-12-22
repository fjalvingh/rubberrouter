# ball.py board.kicad_pcb REF PAD... : what KiCad says each pad is joined to directly (tracks from the pad, their layers and length, vias at their ends)
import pcbnew, sys, collections
b = pcbnew.LoadBoard(sys.argv[1]); ref = sys.argv[2]
fp = b.FindFootprintByReference(ref)
tracks = [t for t in b.GetTracks()]
for num in sys.argv[3:]:
    p = [q for q in fp.Pads() if q.GetNumber() == num][0]; net = p.GetNetname(); pos = p.GetPosition()
    # walk the net's tracks from the pad: flood by touching endpoints (1 um), stop at 40 segments
    seen = set(); pts = [(pos.x, pos.y, None)]; segs = []; vias = []
    mine = [t for t in tracks if t.GetNetname() == net]
    near = lambda a, bb: abs(a[0] - bb[0]) < 2000 and abs(a[1] - bb[1]) < 2000
    front = [(pos.x, pos.y)]
    while front and len(segs) < 12:
        at = front.pop()
        for t in mine:
            if id(t) in seen: continue
            if t.GetClass() == 'PCB_VIA':
                v = (t.GetPosition().x, t.GetPosition().y)
                if near(at, v): seen.add(id(t)); vias.append(v)
            else:
                a = (t.GetStart().x, t.GetStart().y); e = (t.GetEnd().x, t.GetEnd().y)
                if near(at, a) or near(at, e):
                    seen.add(id(t)); segs.append((t.GetLayerName(), round(pcbnew.ToMM(t.GetLength()), 3), round(pcbnew.ToMM(t.GetWidth()), 3))); front.append(e if near(at, a) else a)
    print(num, net, 'tracks', segs[:6], 'vias', [(round(pcbnew.ToMM(x), 2), round(pcbnew.ToMM(y), 2)) for x, y in vias])
