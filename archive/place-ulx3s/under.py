# under.py BOARD.kicad_pcb...: what lies on the back under ulx3s' U1 and how many of its dog-bone places (the middle of four balls) a back pad covers
import pcbnew,math,os,sys,collections
mm=pcbnew.ToMM
VIA=0.419/2; CL=0.127
for path in sys.argv[1:]:
    b=pcbnew.LoadBoard(path); fs={f.GetReference():f for f in b.GetFootprints()}
    u=fs['U1']; a=math.radians(u.GetOrientationDegrees()); p=u.GetPosition()
    balls={}
    for q in u.Pads():
        x,y=mm(q.GetPosition().x),mm(q.GetPosition().y); balls[(round(x,3),round(y,3))]=q.GetNetname()
    ux,uy=math.cos(a),-math.sin(a); vx,vy=math.sin(a),math.cos(a)   # the grid's axes
    sites={}
    for (x,y),n in balls.items():
        for sx in (-.4,.4):
            for sy in (-.4,.4):
                k=(round(x+sx*ux+sy*vx,2),round(y+sx*uy+sy*vy,2)); sites.setdefault(k,set()).add(n)
    sites={k:v for k,v in sites.items() if len(v)>=1}
    xs=[k[0] for k in balls]; ys=[k[1] for k in balls]
    box=(min(xs),min(ys),max(xs),max(ys))
    blocked=collections.Counter(); own=0; hit=set(); parts=collections.Counter(); kinds=collections.Counter()
    for r,f in fs.items():
        if r=='U1': continue
        for q in f.Pads():
            if not q.IsOnLayer(pcbnew.B_Cu): continue
            bb=q.GetBoundingBox(); l,t,rr,bt=mm(bb.GetLeft()),mm(bb.GetTop()),mm(bb.GetRight()),mm(bb.GetBottom())
            if rr<box[0]-1 or l>box[2]+1 or bt<box[1]-1 or t>box[3]+1: continue
            for k,nets in sites.items():
                dx=max(l-k[0],k[0]-rr,0); dy=max(t-k[1],k[1]-bt,0); d=math.hypot(dx,dy)
                if d<VIA+CL:
                    if q.GetNetname() in nets and d<VIA: own+=1   # a via of the pad's own net could stand in the pad
                    hit.add(k); blocked[k]+=1; parts[r]+=1
    under=[r for r,f in fs.items() if r!='U1' and f.IsFlipped() and box[0]<mm(f.GetPosition().x)<box[2] and box[1]<mm(f.GetPosition().y)<box[3]]
    kinds=collections.Counter(r.rstrip('0123456789') for r in under)
    # sites whose four balls... a ball is served if one of its (up to four) sites is free
    free=set(sites)-hit; served=0; lost=[]
    for (x,y),n in balls.items():
        ok=False
        for sx in (-.4,.4):
            for sy in (-.4,.4):
                k=(round(x+sx*ux+sy*vx,2),round(y+sx*uy+sy*vy,2)); ok|=k in free
        served+=ok
    print('%s\n  U1 at %.1f %.1f, %.0f deg; balls %d; places %d, covered by a back pad %d; balls with no free place beside them %d'%(path.split('runs/')[-1],mm(p.x),mm(p.y),u.GetOrientationDegrees(),len(balls),len(sites),len(hit),len(balls)-served))
    print('  parts on the back with their middle under U1: %d %s; pads covering places, by kind: %s'%(len(under),dict(kinds),dict(collections.Counter({k.rstrip('0123456789'):0 for k in parts})+collections.Counter(collections.Counter([r.rstrip('0123456789') for r in parts.elements()])))))
sys.stdout.flush(); os._exit(0)
