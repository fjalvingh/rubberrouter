# grp.py board.kicad_pcb NET : the net's pad groups as KiCad joins them (zones filled as saved):
# per group its pads, how many are through-hole, the vias joined to it, and the zone layers it touches
import pcbnew, sys, collections
b = pcbnew.LoadBoard(sys.argv[1]); b.BuildConnectivity(); cn = b.GetConnectivity(); net = sys.argv[2]
ps = [p for f in b.GetFootprints() for p in f.Pads() if p.GetNetname() == net and p.GetAttribute() != pcbnew.PAD_ATTRIB_NPTH]
key = lambda p: (p.GetParentFootprint().GetReference(), p.GetNumber(), p.GetPosition().x, p.GetPosition().y)
idx = {key(p): i for i, p in enumerate(ps)}
parent = list(range(len(ps)))
def find(i):
    while parent[i] != i: parent[i] = parent[parent[i]]; i = parent[i]
    return i
vias = collections.defaultdict(set); zl = collections.defaultdict(set); tr = collections.defaultdict(set)
items = {}
for i, p in enumerate(ps):
    its = list(cn.GetConnectedItems(p)); items[i] = its
    for q in its:
        if q.GetClass() == 'PAD' and q.GetNetname() == net:
            j = idx.get(key(q))
            if j is not None: parent[find(i)] = find(j)
for i, its in items.items():
    r = find(i)
    for q in its:
        c = q.GetClass()
        if c == 'PCB_VIA': vias[r].add((q.GetPosition().x, q.GetPosition().y))
        elif c == 'ZONE': zl[r].add(q.GetLayerName() if hasattr(q, 'GetLayerName') else '?')
        elif c in ('PCB_TRACK', 'PCB_ARC'): tr[r].add(q.m_Uuid.AsString())
groups = collections.defaultdict(list)
for i in range(len(ps)): groups[find(i)].append(i)
allv = sum(1 for t in b.GetTracks() if t.GetClass() == 'PCB_VIA' and t.GetNetname() == net)
print(f'{net}: {len(ps)} pads in {len(groups)} groups; {allv} vias of the net, {sum(len(v) for v in vias.values())} joined to a pad group')
for r, g in sorted(groups.items(), key=lambda e: -len(e[1])):
    th = sum(1 for i in g if ps[i].GetAttribute() == pcbnew.PAD_ATTRIB_PTH)
    lay = collections.Counter('F' if ps[i].IsOnLayer(pcbnew.F_Cu) and not ps[i].IsOnLayer(pcbnew.B_Cu) else 'B' if ps[i].IsOnLayer(pcbnew.B_Cu) and not ps[i].IsOnLayer(pcbnew.F_Cu) else 'TH' for i in g)
    names = ' '.join('%s.%s' % (ps[i].GetParentFootprint().GetReference(), ps[i].GetNumber()) for i in g[:8]) + (' …' if len(g) > 8 else '')
    print(f'  {len(g):4d} pads ({dict(lay)}), {len(vias[r]):3d} vias, {len(tr[r]):3d} tracks, zones {sorted(zl[r])}: {names}')
