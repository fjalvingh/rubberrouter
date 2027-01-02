# the designer's vias smaller than the one the router takes (the board's Default class), per board; beside a small pad or on it, and the open count
import pcbnew,json,collections,sys,os
n=sys.argv[1]; m=json.load(open(n+'/board.json')); b=pcbnew.LoadBoard(n+'/original/'+os.path.basename(m['pcb'])); mm=pcbnew.ToMM
d=json.load(open(f'{n}/{n}.kicad_pro')); c=next(c for c in d['net_settings']['classes'] if c['name']=='Default'); D=c['via_diameter']
own={c['name']:c.get('via_diameter') for c in d['net_settings']['classes']}
r=d['board']['design_settings']['rules']
V=[v for v in b.GetTracks() if v.GetClass()=='PCB_VIA']; s=collections.Counter((round(mm(v.GetWidth(v.TopLayer())),3),round(mm(v.GetDrill()),3)) for v in V)
small=[v for v in V if mm(v.GetWidth(v.TopLayer()))<D-0.011]
print(json.dumps([n,len(V),len(small),D,c['via_drill'],r.get('min_via_diameter'),r.get('min_through_hole_diameter'),[[*k,x] for k,x in s.most_common(4)]]))
