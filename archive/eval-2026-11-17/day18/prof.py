import sys,re,collections
t=open(sys.argv[1]).read().split('jdk.ExecutionSample')
incl=collections.Counter(); n=0
for e in t:
    fr=re.findall(r'^\s+(\S+)\(.*?\)\s+line: (\d+)',e,re.M)
    if not any('Peephole' in f for f,_ in fr): continue
    n+=1; seen=set()
    for f,l in fr:
        if 'to.etc.rr.realize.Peephole' in f:
            k=f.split('.')[-1]+':'+l
            if k not in seen: seen.add(k); incl[k]+=1
print(n,'samples in the pass')
print(', '.join(f'{k} {v}' for k,v in incl.most_common(34)))
