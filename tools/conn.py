#!/usr/bin/env python3
# Pad census: how many pad-to-pad connections the board needs and how many
# are still open, net by net. DRC's unconnected_items is capped near 500 and
# cannot measure routing progress; this counts the copper itself. Zones count
# as copper with their fill as saved in the file, so refill before trusting
# it (DRC does not notice a stale fill either; tools/fill.py refills).
# usage: conn.py board.kicad_pcb [--list] [--json OUT.json]
#   prints "ratsnest N connections, M open in K nets" and with --list one line
#   per open net: name, open count, the pad clusters (ref.pad ...); with --json the open nets and their
#   clusters as JSON.
import pcbnew,sys,collections
b=pcbnew.LoadBoard(sys.argv[1]); b.BuildConnectivity(); cn=b.GetConnectivity()
pads=collections.defaultdict(list)
for f in b.GetFootprints():
    for p in f.Pads():
        n=p.GetNetname()
        if n and not n.startswith('unconnected') and p.GetAttribute()!=pcbnew.PAD_ATTRIB_NPTH: pads[n].append(p)
need=0; opened={}
for net,ps in pads.items():
    if len(ps)<2: continue
    need+=len(ps)-1
    key=lambda p:(p.GetParentFootprint().GetReference(),p.GetNumber(),p.GetPosition().x,p.GetPosition().y)
    idx={key(p):i for i,p in enumerate(ps)}
    parent=list(range(len(ps)))
    def find(i):
        while parent[i]!=i: parent[i]=parent[parent[i]]; i=parent[i]
        return i
    # GetConnectedItems: everything joined to the pad by copper (transitive);
    # GetConnectedPads returns nothing in KiCad 10's bindings
    for i,p in enumerate(ps):
        for q in cn.GetConnectedItems(p):
            if q.GetClass()!='PAD' or q.GetNetname()!=net: continue
            j=idx.get(key(q))
            if j is not None: parent[find(i)]=find(j)
    groups=collections.defaultdict(list)
    for i,p in enumerate(ps): groups[find(i)].append('%s.%s'%(p.GetParentFootprint().GetReference(),p.GetNumber()))
    if len(groups)>1: opened[net]=sorted(groups.values(),key=len,reverse=True)
if '--json' in sys.argv:
    import json; json.dump(opened,open(sys.argv[sys.argv.index('--json')+1],"w"))
nopen=sum(len(g)-1 for g in opened.values())
print('ratsnest %d connections, %d open in %d nets'%(need,nopen,len(opened)))
if '--list' in sys.argv:
    for net,g in sorted(opened.items()):
        print('  %-28s %3d  %s'%(net,len(g)-1,' | '.join(' '.join(c[:6])+(' …' if len(c)>6 else '') for c in g)))
