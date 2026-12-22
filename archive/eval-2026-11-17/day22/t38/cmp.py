import sys, pcbnew
def items(path):
    b = pcbnew.LoadBoard(path); s = {}
    for t in b.GetTracks():
        n = t.GetNetname(); c = t.GetClass()
        if c == 'PCB_VIA':
            k = ('via', t.GetPosition().x, t.GetPosition().y, t.GetWidth(pcbnew.F_Cu), t.GetDrillValue(), t.TopLayer(), t.BottomLayer(), n)
        else:
            a, e = (t.GetStart().x, t.GetStart().y), (t.GetEnd().x, t.GetEnd().y)
            if a > e and c == 'PCB_TRACK': a, e = e, a
            k = (c, a, e, t.GetWidth(), b.GetLayerName(t.GetLayer()), n)
            if c == 'PCB_ARC': k = k + ((t.GetMid().x, t.GetMid().y),)
        s[k] = s.get(k, 0) + 1
    return s
A = items(sys.argv[1]); B = items(sys.argv[2])
only_a = {k: v - B.get(k, 0) for k, v in A.items() if v > B.get(k, 0)}
only_b = {k: v - A.get(k, 0) for k, v in B.items() if v > A.get(k, 0)}
print('items', sum(A.values()), sum(B.values()), 'only in base', sum(only_a.values()), 'only in on', sum(only_b.values()))
from collections import Counter
print(' on-only by kind/net:', Counter((k[0], k[-1] if k[0] != 'PCB_ARC' else k[-2]) for k in only_b).most_common(8))
for k in list(only_a)[:8]: print(' base-only', k)
