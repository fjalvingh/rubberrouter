# spokecmp.py BEFORE/drc.json AFTER/drc.json TRACES.json : T38's experiment: KiCad's counts before and after spokeadd.py, by (pad, layer).
import json, sys, re, collections
a, b = [json.load(open(f)) for f in sys.argv[1:3]]; tr = json.load(open(sys.argv[3]))
ca, cb = [collections.Counter(v['type'] for v in d['violations']) for d in (a, b)]
for t in sorted(set(ca) | set(cb)):
    if ca[t] != cb[t] or t == 'starved_thermal': print('%-26s %4d -> %4d' % (t, ca[t], cb[t]))
print('unconnected', len(a['unconnected_items']), '->', len(b['unconnected_items']))
def st(d):
    out = {}
    for v in d['violations']:
        if v['type'] != 'starved_thermal': continue
        lay = re.search(r'layer (\S+);', v['description']).group(1)
        pad = [i for i in v['items'] if 'zone' not in i['description'].lower()[:8]]
        pad = pad[0] if pad else v['items'][-1]
        out[(pad['uuid'], lay)] = pad['description'][:50]
    return out
sa, sb = st(a), st(b); given = set((t['pad'], t['layer']) for t in tr); gone = set(sa) - set(sb)
print(len(tr), 'traces at', len(given), 'pads and layers; of those no longer starved:', len(gone & given), '; still starved:', len(given & set(sb)),
      '; gone without a trace on that layer:', len(gone - given), '; newly starved:', len(set(sb) - set(sa)))
for k in gone - given: print('   gone without:', sa[k], k[1], '| its pad has a trace on', [l for (p, l) in given if p == k[0]])
for k in given & set(sb): print('   still starved:', sb[k], k[1])
