# onpads.py SLUG: the designer's vias with their centre on a small SMD pad of their net (the pad narrower than 1.5 via diameters... as the router's rule)
import sys,pcbnew,json,os
C=os.path.expanduser('~/git/routing/board-collection/'); n=sys.argv[1]
m=json.load(open(C+n+'/board.json')); b=pcbnew.LoadBoard(C+n+'/original/'+os.path.basename(m['pcb'])); mm=pcbnew.ToMM
pads=[p for p in b.GetPads() if p.GetAttribute()==pcbnew.PAD_ATTRIB_SMD]
import collections; c=collections.Counter(); tot=0; small=set()
for v in b.GetTracks():
    if v.GetClass()!='PCB_VIA': continue
    tot+=1; q=v.GetPosition(); r=v.GetWidth(v.TopLayer())/2
    for p in pads:
        if p.GetNetCode()==v.GetNetCode() and p.GetBoundingBox().Contains(q):
            s=p.GetSize(); w=min(s.x,s.y); l=p.GetLayerSet().CuStack()
            if len(l) and p.GetEffectivePolygon(l[0]).Collide(q,0):
                k='small' if w<=3*r else 'large'; c[k]+=1
                if k=='small': small.add(p.GetParentFootprint().GetReference()+'-'+p.GetNumber())
                break
print(json.dumps([n,tot,c['small'],c['large'],len([p for p in pads if p.GetNetCode()>0]),sorted(small)[:10]]))
