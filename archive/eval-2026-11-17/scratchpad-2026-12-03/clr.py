import json,sys,re,collections
d=json.load(open(sys.argv[1]))
v=[x for x in d.get('violations',[]) if x['type']=='clearance']
hist=collections.Counter(); kinds=collections.Counter(); ex=[]
for x in v:
    m=re.search(r'clearance ([\d.]+) mm; actual ([\d.]+) mm',x['description'])
    if not m: hist['?']+=1; continue
    need,act=float(m.group(1)),float(m.group(2))
    short=round((need-act)*1000,1)
    b = '<=0.5um' if short<=0.5 else '<=1' if short<=1 else '<=2' if short<=2 else '<=5' if short<=5 else '<=20' if short<=20 else '>20'
    hist[b]+=1
    its=[i['description'] for i in x['items']]
    k=tuple(sorted(re.sub(r' \[.*','',re.split(r' on | of ',i)[0]).split(' ')[0] for i in its))
    kinds[(k,b)]+=1
    if short>5: ex.append((short,need,act,its))
print(len(v),dict(hist))
for k,c in sorted(kinds.items(),key=lambda t:-t[1])[:20]: print(c,k)
for e in sorted(ex,reverse=True)[:12]: print(e)
