import re,glob,collections,sys
for sub in ['ring12-plus2','level']:
    occ=collections.Counter(); info={}; nrun=0; per=[]
    for d in sorted(glob.glob(f'runs/dump/{sub}-s*')):
        cur=None
        for line in open(d+'/out.log'):
            m=re.match(r'  variant (\d+): open',line)
            if m:
                if cur is not None: per.append(cur)
                cur=set(); nrun+=1; continue
            m=re.match(r'    gate (\S+) (\S+) (\S+) load (\S+) cap (\S+) nets (\S*)',line)
            if m and cur is not None:
                L,x,y,ld,cp,nets=m.groups()
                k=(L,round(float(x)),round(float(y)))   # 1 mm cells
                cur.add(k); info.setdefault(k,[]).append((float(ld),float(cp),len(nets.strip(',').split(','))))
        if cur is not None: per.append(cur)
    for s in per: occ.update(s)
    tot=sum(len(s) for s in per)
    print(f'{sub}: {nrun} variant runs, {tot} over-full gate cells, {len(occ)} distinct 1mm cells')
    hist=collections.Counter(occ.values())
    print('  cells by how many runs they recur in:', sorted(hist.items()))
    common=sum(c for k,c in occ.items() if c>=nrun//2)
    print(f'  share of residue in cells seen in >= half the runs: {common}/{tot}')
    for k,c in occ.most_common(12):
        l=info[k]; print(f'   {k} in {c} runs; load/cap e.g. {l[0][0]:.2f}/{l[0][1]:.2f}, wires {l[0][2]}')
