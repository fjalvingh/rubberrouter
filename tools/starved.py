# starved.py RUNDIR/kicad BOARD : KiCad's starved_thermal errors by zone net, layer and pad kind, and what of the
# routing stands within 0.6 mm of each pad's rim on that layer (other nets' tracks / vias, the pad's own track or via)
import json, sys, re, collections, pcbnew
k, name = sys.argv[1], sys.argv[2]
d = json.load(open(f'{k}/drc.json')); b = pcbnew.LoadBoard(f'{k}/{name}.kicad_pcb')
pads = {}
for f in b.GetFootprints():
    for p in f.Pads(): pads[(f.GetReference(), p.GetNumber())] = p
tracks = list(b.GetTracks())
by = collections.Counter(); near = collections.Counter(); n = 0
for v in d['violations']:
    if v['type'] != 'starved_thermal': continue
    n += 1
    it = ' / '.join(i['description'] for i in v['items'])
    m = re.search(r'(?:Pad|PTH pad) (\S+) \[(.*?)\] of (\S+)', it); lay = re.search(r'layer (\S+);', v['description']).group(1)
    want = re.search(r'min spoke count (\d+); actual (\d+)', v['description'])
    p = pads.get((m.group(3), m.group(1))) if m else None
    kind = 'through-hole' if p is not None and p.GetAttribute() == pcbnew.PAD_ATTRIB_PTH else 'surface'
    # (KiCad's other wording of the error: "N spokes connected to isolated island")
    isl = re.search(r'(\d+) spokes connected to isolated island', v['description'])
    said = 'spokes %s of %s' % (want.group(2), want.group(1)) if want else 'spokes %s, to an island of the fill' % isl.group(1) if isl else '?'
    by[(m.group(2) if m else '?', lay, kind, said)] += 1
    if p is None: continue
    lid = b.GetLayerID(lay); bb = p.GetBoundingBox(); bb.Inflate(pcbnew.FromMM(0.6)); found = set()
    for t in tracks:
        if t.GetClass() == 'PCB_VIA':
            if bb.Contains(t.GetPosition()): found.add('own via' if t.GetNetname() == p.GetNetname() else 'other net via')
        elif t.GetLayer() == lid and (bb.Contains(t.GetStart()) or bb.Contains(t.GetEnd()) or bb.Intersects(t.GetBoundingBox())):
            found.add('own track' if t.GetNetname() == p.GetNetname() else 'other net track')
    near[' + '.join(sorted(found)) or 'nothing of the routing'] += 1
print(n, 'starved thermals')
for kk, c in by.most_common(12): print('  ', c, kk)
print('within 0.6 mm of the pad:')
for kk, c in near.most_common(): print('  ', c, kk)
