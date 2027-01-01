import re,pcbnew,math,sys
b=pcbnew.LoadBoard('/home/jal/git/routing/rr-t51/wide/cm5io.kicad_pcb'); mm=pcbnew.ToMM
P=[(mm(p.GetPosition().x),mm(p.GetPosition().y),mm(p.GetBoundingBox().GetWidth()),mm(p.GetBoundingBox().GetHeight()),p.GetNetname()) for p in b.FindFootprintByReference('Module1').Pads()]
def rd(f):
    s=open(f).read(); s=s[s.index('(network_out'):]; W=[];V=[];n=None
    for l in s.split('\n'):
        m=re.match(r'\s*\(net (?:"([^"]+)"|(\S+?))\s*$',l)
        if m: n=m.group(1) or m.group(2); continue
        m=re.search(r'\(via "?\S+?"? (-?[\d.]+) (-?[\d.]+)',l)
        if m: V.append((float(m.group(1))/1e4,-float(m.group(2))/1e4,n)); continue
        m=re.search(r'\((path|qarc) (\S+) (\d+)((?:\s+-?[\d.]+)+)',l)
        if not m: continue
        v=[float(x)/1e4 for x in m.group(4).split()]; p=[(v[i],-v[i+1]) for i in range(0,len(v),2)]
        if m.group(1)=='qarc':
            a,c,o=p; r=math.dist(a,o); t=math.atan2(a[1]-o[1],a[0]-o[0]); d=(math.atan2(c[1]-o[1],c[0]-o[0])-t+math.pi)%(2*math.pi)-math.pi
            p=[(o[0]+r*math.cos(t+d*i/6),o[1]+r*math.sin(t+d*i/6)) for i in range(7)]
        W.append((m.group(2),int(m.group(3))/1e4,p,n))
    return W,V
x0,x1,y0,y1=154.4,169.6,84.0,106.0; K=27; N=(len(sys.argv)-2)//2; FS=sys.argv[2:2+N]; TS=sys.argv[2+N:]; OUT=sys.argv[1]; WD=(x1-x0)*K; HT=(y1-y0)*K; G=24; TOP=44; LEG=48
o=[f'<svg xmlns="http://www.w3.org/2000/svg" width="{N*WD+(N+1)*G:.0f}" height="{HT+TOP+LEG:.0f}" font-family="sans-serif">','<rect width="100%" height="100%" fill="white"/>']
for i,(f,t) in enumerate(zip(FS,TS)):
    W,V=rd(f); laid={n for _,_,_,n in W}; X=G+i*(WD+G)
    o.append(f'<text x="{X}" y="29" font-size="18" fill="#222">{t}</text><clipPath id="c{i}"><rect x="{x0}" y="{y0}" width="{x1-x0}" height="{y1-y0}"/></clipPath><g transform="translate({X:.0f},{TOP}) scale({K}) translate({-x0},{-y0})"><g clip-path="url(#c{i})"><rect x="{x0}" y="{y0}" width="{x1-x0}" height="{y1-y0}" fill="#f5f5f1"/>')
    for x,y,w,h,n in P:
        c='#cfcfc8' if not re.search(r'(DPHY|USB3|PCIE_[RT]X|PCIE_CLK_|HDMI\d_(D|CK)|TRD)',n) else '#555' if n in laid else '#f0a020'
        o.append(f'<rect x="{x-w/2:.3f}" y="{y-h/2:.3f}" width="{w:.3f}" height="{h:.3f}" fill="{c}"/>')
    for L,c in (('B.Cu','#3b6fb6'),('F.Cu','#c8463c')):
        for l,w,p,n in W:
            if l==L and any(x0-1<q[0]<x1+1 and y0-1<q[1]<y1+1 for q in p): o.append(f'<polyline points="{" ".join(f"{q[0]:.3f},{q[1]:.3f}" for q in p)}" fill="none" stroke="{c}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"/>')
    for x,y,n in V: o.append(f'<circle cx="{x:.3f}" cy="{y:.3f}" r="0.225" fill="#222"/><circle cx="{x:.3f}" cy="{y:.3f}" r="0.1" fill="white"/>')
    o.append('</g></g>')
Y=TOP+HT+30; X=G
for c,t in (('#c8463c','front'),('#3b6fb6','back'),('#555','pin of a pair that is laid'),('#f0a020','pin of a pair that is not laid')):
    o.append(f'<rect x="{X}" y="{Y-12}" width="22" height="13" fill="{c}"/><text x="{X+29}" y="{Y}" font-size="16" fill="#222">{t}</text>'); X+=60+9*len(t)
o.append('</svg>'); open(OUT,'w').write('\n'.join(o))
