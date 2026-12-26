# under2.py BOARD.kicad_pcb...: the back pads under ulx3s' U1, by whether they cover a place a signal ball needs for its via
import pcbnew,math,os,sys,collections
mm=pcbnew.ToMM
VIA=0.419/2; CL=0.127; H=0.4
for path in sys.argv[1:]:
    b=pcbnew.LoadBoard(path); fs={f.GetReference():f for f in b.GetFootprints()}
    u=fs['U1']; a=math.radians(u.GetOrientationDegrees())
    ux,uy=math.cos(a),-math.sin(a); vx,vy=math.sin(a),math.cos(a)
    per=collections.Counter(q.GetNetname() for q in u.Pads())
    power={n for n,c in per.items() if c>=6}
    c0=u.GetPosition(); cx,cy=mm(c0.x),mm(c0.y)
    balls={}
    for q in u.Pads():
        x,y=mm(q.GetPosition().x),mm(q.GetPosition().y)
        i=round(((x-cx)*ux+(y-cy)*uy)/0.8*2)/2; j=round(((x-cx)*vx+(y-cy)*vy)/0.8*2)/2
        balls[(i,j)]=(x,y,q.GetNetname())
    m=max(max(abs(i),abs(j)) for i,j in balls)
    def ring(k): return m-max(abs(k[0]),abs(k[1]))   # 0 the outer row
    def sites(k):
        x,y,_=balls[k]
        return [(round(x+sx*ux+sy*vx,2),round(y+sx*uy+sy*vy,2)) for sx in (-H,H) for sy in (-H,H)]
    cover=collections.defaultdict(list)   # place -> [(ref, net)]
    allsites={s for k in balls for s in sites(k)}
    for r,f in fs.items():
        if r=='U1': continue
        for q in f.Pads():
            if not q.IsOnLayer(pcbnew.B_Cu): continue
            bb=q.GetBoundingBox(); l,t,rr,bt=mm(bb.GetLeft()),mm(bb.GetTop()),mm(bb.GetRight()),mm(bb.GetBottom())
            for s in allsites:
                d=math.hypot(max(l-s[0],s[0]-rr,0),max(t-s[1],s[1]-bt,0))
                if d<VIA+CL: cover[s].append((r,q.GetNetname(),d))
    need=[k for k,(x,y,n) in balls.items() if n and n not in power and ring(k)>=2]   # signal balls from the third row in
    lost=[k for k in need if all(s in cover for s in sites(k))]
    part=[k for k in need if 0<sum(s in cover for s in sites(k))<4]
    by=collections.Counter()
    for k in lost:
        for r in {c[0] for s in sites(k) for c in cover[s]}: by[r]+=1
    pw=[k for k,(x,y,n) in balls.items() if n in power]
    # a capacitor pad well placed: it covers only places whose balls are all of its own net or power
    caps=[r for r in {c[0] for l in cover.values() for c in l} if r.startswith('C')]
    def dist(r): q=fs[r].GetPosition(); return max(abs(((mm(q.x)-cx)*ux+(mm(q.y)-cy)*uy)),abs(((mm(q.x)-cx)*vx+(mm(q.y)-cy)*vy)))
    print(path.split('runs/')[-1])
    print('  signal balls from the third row in: %d; all four places covered: %d; some covered: %d'%(len(need),len(lost),len(part)))
    print('  the parts that take all four places of a ball (balls each): %s'%dict(by.most_common()))
    print('  capacitors over places: %d, mm from the middle of U1 (half its balls span %.1f): %s'%(len(caps),m*0.8,sorted(round(dist(r),1) for r in caps)))
sys.stdout.flush(); os._exit(0)
