import json,re,sys
rows=[]
for seed in range(5):
  d=json.load(open(f'REPO/build/eval-2026-11-17/night15/s{seed}/mainboard.json'))
  for r in d['stats']['race']:
    st={}
    reps=[]
    for s in r['stages']:
      m=re.match(r'(settled|drawn|repaired \d+|dropped|refined|finished|back to repair \d+) open (\d+) over (\d+)(?: violations (\d+))?',s)
      if m:
        k=m.group(1); o=int(m.group(2)); v=int(m.group(4) or 0)
        if k.startswith('repaired'): reps.append((o,v))
        else: st[k]=(o,v)
    rows.append((seed,r['variant'],st,reps,r['open']))
print('seed var | settled | drawn o/v | rep1 o/v | rep2 o/v | last o/v (n) | dropped | refined | finished | final')
for seed,var,st,reps,fin in rows:
  g=lambda k: '%d/%d'%st[k] if k in st else '-'
  rr=lambda i: '%d/%d'%reps[i] if len(reps)>i else '-'
  print(seed,var,'|',st.get('settled',('-',))[0],'|',g('drawn'),'|',rr(0),'|',rr(1),'|','%d/%d'%reps[-1] if reps else '-','(%d)'%len(reps),'|',g('dropped'),'|',g('refined'),'|',g('finished'),'|',fin)
import statistics as S
def avg(f): 
  xs=[f(x) for x in rows if f(x) is not None]; return '%.1f'%(sum(xs)/len(xs))
print('mean settled',avg(lambda x:x[2]['settled'][0]))
print('mean drawn open',avg(lambda x:x[2]['drawn'][0]),'viol',avg(lambda x:x[2]['drawn'][1]))
print('mean rep1 open',avg(lambda x:x[3][0][0] if x[3] else None),'viol',avg(lambda x:x[3][0][1] if x[3] else None))
print('mean last rep open',avg(lambda x:x[3][-1][0] if x[3] else None),'viol',avg(lambda x:x[3][-1][1] if x[3] else None))
print('mean dropped',avg(lambda x:x[2]['dropped'][0] if 'dropped' in x[2] else None))
print('mean refined',avg(lambda x:x[2]['refined'][0] if 'refined' in x[2] else None))
print('mean finished',avg(lambda x:x[2]['finished'][0]))
print('mean final',avg(lambda x:x[4]))
print('rounds used', [len(x[3]) for x in rows])
print('viol at rep1 that stayed to the end (last v>0):', sum(1 for x in rows if x[3] and x[3][-1][1]>0))
print('change rep1->last open', avg(lambda x:x[3][-1][0]-x[3][0][0] if x[3] else None))
print()
tot=0;stuck=0;tail=0
for seed,var,st,reps,fin in rows:
  seq=[st['drawn']]+reps
  same=[i for i in range(1,len(seq)) if seq[i]==seq[i-1]]
  # trailing rounds after the last change
  last=max([i for i in range(1,len(seq)) if seq[i]!=seq[i-1]] or [0])
  tot+=len(reps); stuck+=len(same); tail+=len(seq)-1-last
  print(seed,var,'rounds',len(reps),'unchanged',len(same),'after last change',len(seq)-1-last, 'seq',' '.join('%d/%d'%x for x in seq))
print('rounds',tot,'unchanged',stuck,'trailing unchanged',tail)
