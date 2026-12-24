"""addses.py SES NAMES ADD OUT: the session with the added wires and vias put into their nets."""
import sys,re,collections
t=open(sys.argv[1]).read(); N={int(l.split('\t')[0]):l.rstrip('\n').split('\t')[1] for l in open(sys.argv[2])}
lay=list(dict.fromkeys(m[1] for m in re.finditer(r'\(shape \(circle (\S+) ',t))); add=collections.defaultdict(list); f=lambda v:str(round(float(v)*1e4))
for l in open(sys.argv[3]):
    q=l.split()
    if q[0]=='L': add[int(q[2])].append(f"        (wire (path {lay[int(q[1])]} {f(float(q[3])*2)} {' '.join(f(v) for v in q[4:])}))")
    else:
        ps=re.search(rf'\(padstack "([^"]*_{round(float(q[4])*1000)}:{round(float(q[5])*1000)}_um)"',t); add[int(q[1])].append(f'        (via "{ps[1]}" {f(q[2])} {f(q[3])})')
i=t.index('(network_out')
for n,ls in add.items():
    m=re.compile(r'\(net (?:"%s"|%s)[ \t]*\n'%(re.escape(N[n]),re.escape(N[n]))).search(t,i)
    if m: t=t[:m.end()]+'\n'.join(ls)+'\n'+t[m.end():]
    else: t=re.sub(r'\(network_out[^\n]*\n',lambda k:k[0]+f'      (net "{N[n]}"\n'+'\n'.join(ls)+'\n      )\n',t,count=1)
open(sys.argv[4],'w').write(t); print('added',sum(map(len,add.values())),'items to',[N[n] for n in add])
