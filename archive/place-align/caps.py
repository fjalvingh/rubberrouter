# caps.py BOARD.kicad_pcb...: the small capacitors (up to 220 nF) between a supply and ground: how far each lies from the nearest supply pin of a chip on its net (pad edge to pad edge, mm), and the chips' supplies without one within 3 mm
import pcbnew,sys,os,re,statistics as st
G=re.compile(r'(.*[/_])?[A-Z]*(GND|VSS)[A-Z0-9]*$')
def farad(v):
    v=v.replace('_',' ').lstrip('C '); v=re.split(r' (?=[^pnuµ])',v)[0]
    m=re.match(r'\s*(\d+(?:[.,]\d+)?)\s*([pnuµμm]?)F?\s*(\d*)',v)
    if not m: return None
    x=float((m[1].replace(',','.'))+(('.'+m[3]) if m[3] and '.' not in m[1] and m[2] else '')); return x*{'p':1e-12,'n':1e-9,'u':1e-6,'µ':1e-6,'μ':1e-6,'m':1e-3,'':1}[m[2]]
def box(p): b=p.GetBoundingBox(); return b.GetLeft()/1e6,b.GetTop()/1e6,b.GetRight()/1e6,b.GetBottom()/1e6
def gap(a,b): return (max(0,a[0]-b[2],b[0]-a[2])**2+max(0,a[1]-b[3],b[1]-a[3])**2)**.5
def look(f):
    b=pcbnew.LoadBoard(f); caps=[]; chips=[]; vals={}
    size={}
    for fp in b.GetFootprints():
        for p in fp.Pads(): size[p.GetNetname()]=size.get(p.GetNetname(),0)+1
    for fp in b.GetFootprints():
        r=fp.GetReference(); P=[p for p in fp.Pads() if p.GetNetname()]
        if re.match(r'C\d',r) and len(P)==2:
            g=[p for p in P if G.match(p.GetNetname().upper())]; s=[p for p in P if p not in g]; v=farad(fp.GetValue())
            vals[fp.GetValue()]=vals.get(fp.GetValue(),0)+1
            if len(g)==1 and v and 1e-9<=v<=2.2e-7 and size[s[0].GetNetname()]>=5: caps.append((r,s[0].GetNetname(),box(s[0]),fp.GetSheetname() if hasattr(fp,'GetSheetname') else ''))
        elif re.match(r'(U|IC)\d',r) and len(P)>=3: chips.append((r,P))
    d=[]; need=0; bare=[]
    for r,n,x,_ in caps:
        l=[gap(x,box(p)) for c,P in chips for p in P if p.GetNetname()==n]
        if l: d.append(min(l))
    nets={n for _,n,_,_ in caps}
    for c,P in chips:
        for n in sorted({p.GetNetname() for p in P}&nets):
            need+=1; l=[gap(x,box(p)) for _,m,x,_ in caps if m==n for p in P if p.GetNetname()==n]
            if not l or min(l)>3: bare.append(f'{c}:{min(l) if l else 99:.0f}')
    if d: print(f'{f[-60:]:60} {len(d):3} caps, mm to a chip pin: median {st.median(d):4.1f} mean {st.mean(d):4.1f} most {max(d):4.1f}; chip supplies without one within 3 mm: {len(bare)} of {need} {" ".join(bare[:14])}',flush=True)
    else: print(f, 'none', dict(list(vals.items())[:8]),flush=True)
for f in sys.argv[1:]: look(f)
os._exit(0)
