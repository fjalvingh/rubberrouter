# cmp2.py ROUTER.tsv KSPOKES.tsv KICAD_DIR : (1) kspokes against KiCad's own starved list; (2) the router's count against kspokes
import json, re, sys, collections
r = {}
for line in open(sys.argv[1]):
    name, net, lay, n, x, y, kind = line.rstrip('\n').split('\t'); r[(name, lay)] = int(n)
k = {}
for line in open(sys.argv[2]):
    name, net, lay, sp, tr, ang, shape, x, y = line.rstrip('\n').split('\t'); k[(name, lay)] = (int(sp), int(tr), ang, shape)
d = json.load(open(sys.argv[3] + '/drc.json')); st = set()
for v in d['violations']:
    if v['type'] != 'starved_thermal' or 'actual' not in v['description']: continue
    it = ' / '.join(i['description'] for i in v['items'])
    m = re.search(r'(?:Pad|PTH pad|NPTH pad) (\S+) \[(.*?)\] of (\S+)', it)
    st.add((m.group(3) + '-' + m.group(1), re.search(r'layer (\S+);', v['description']).group(1)))
mine = {key for key, (sp, tr, a, s) in k.items() if sp > 0 and sp + tr < 2}
print('KiCad starved', len(st), '| re-done', len(mine), '| both', len(st & mine), '| only KiCad', sorted(st - mine), '| only re-done', sorted(mine - st))
tab = collections.Counter(); diff = []
for key, (sp, tr, a, s) in k.items():
    rv = r.get(key)
    tab[(min(sp, 4), '-' if rv is None else min(rv, 4))] += 1
    if rv is not None and rv != sp: diff.append((key, sp, tr, rv, a, s))
print('KiCad spokes (crossings/2) x router spokes:')
for key in sorted(tab, key=str): print('  ', key, tab[key])
print('router rows not in KiCad:', len([key for key in r if key not in k]), collections.Counter(r[key] for key in r if key not in k))
print('differ (pad, kicad spokes, kicad tracks, router, angle, shape):')
for x in diff[:60]: print('  ', x)
agree = sum(1 for key, (sp, tr, a, s) in k.items() if r.get(key) == sp)
pred = {key for key, n in r.items() if n == 1}
print(f'AGREE {agree}/{len(k)}; starved by router spokes==1: {len(pred)}, of them KiCad starved {len(pred & st)}; KiCad starved found {len(pred & st)}/{len(st)}')
