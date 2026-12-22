# pieces.py board.kicad_pcb : per zone net and layer the number of filled pieces (as saved); nets with a track on each layer; vias per plane net
import pcbnew, sys, collections
b = pcbnew.LoadBoard(sys.argv[1])
pc = collections.Counter()
for z in b.Zones():
    if not z.GetNetname(): continue
    for l in z.GetLayerSet().Seq():
        pc[(z.GetNetname(), b.GetLayerName(l))] += z.GetFilledPolysList(l).OutlineCount()
on = collections.defaultdict(set); vias = collections.Counter()
for t in b.GetTracks():
    if t.GetClass() == 'PCB_VIA': vias[t.GetNetname()] += 1
    else: on[t.GetLayerName()].add(t.GetNetname())
for net in sorted({n for n, _ in pc}):
    print(net, ' '.join(f'{l}:{c}' for (n, l), c in sorted(pc.items()) if n == net), 'vias', vias[net])
print('nets with a track on', {l: len(s) for l, s in sorted(on.items())})
