import json,glob,os,sys
A,B=sys.argv[1],sys.argv[2]
boards={}
for f in sorted(glob.glob(A+'/*__*.json')):
  b=os.path.basename(f); board=b.split('__')[0]
  if not os.path.exists(f'{B}/{b}'): continue
  row=[]
  for s in (A,B):
    j=json.load(open(f'{s}/{b}'))['stats']
    race=j.get('race') or []
    row.append((sum(r['open'] for r in race), j['connections']-j['routed'], j['vias'], j.get('time_total',0)))
  boards.setdefault(board,[]).append((b.split('__')[1][:-5],row))
for board,rows in boards.items():
  sa=[r[1][0][0] for r in rows]; sb=[r[1][1][0] for r in rows]
  bl=sum(1 for a,b in zip(sa,sb) if b<a); wl=sum(1 for a,b in zip(sa,sb) if b>a)
  same=sum(1 for p,(a,b) in rows if a==b)
  print(f"{board:20s} n {len(rows)} variant-sum {sum(sa):5d} -> {sum(sb):5d} (fewer {bl}, more {wl}, identical {same})  kept {sum(r[1][0][1] for r in rows)} -> {sum(r[1][1][1] for r in rows)}  vias {sum(r[1][0][2] for r in rows)} -> {sum(r[1][1][2] for r in rows)}  time {sum(r[1][0][3] for r in rows):.0f} -> {sum(r[1][1][3] for r in rows):.0f}")
