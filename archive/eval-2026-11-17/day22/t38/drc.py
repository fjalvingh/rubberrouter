import json, sys
from collections import Counter
def load(p):
    d = json.load(open(p)); c = Counter(); full = Counter()
    for v in d.get('violations', []):
        c[v['type']] += 1
        full[(v['type'], tuple(sorted(i['description'] for i in v['items'])))] += 1
    for v in d.get('unconnected_items', []):
        c['unconnected'] += 1
        full[('unconnected', tuple(sorted(i['description'] for i in v['items'])))] += 1
    return c, full
(ca, fa), (cb, fb) = load(sys.argv[1]), load(sys.argv[2])
for t in sorted(set(ca) | set(cb)): print(f'  {t:28} {ca[t]:5} {cb[t]:5}' + ('' if ca[t] == cb[t] else '  *'))
oa = fa - fb; ob = fb - fa
print('  base-only (not starved):', [k for k in oa if k[0] != 'starved_thermal'][:6])
print('  on-only:', list(ob)[:6])
