import json, glob, re, sys
P = 'REPO/build/eval-2026-11-17/pairs2/'
for d in sys.argv[1:]:
    opens = []
    s = open(P + d + '/summary.md').read()
    for m in re.finditer(r'v\d: (\d+)/(\d+),', s):
        opens.append(int(m.group(1)))
    print(d, 'variants', len(opens), 'open per variant: mean %.2f' % (sum(opens) / max(1, len(opens))))
    for f in sorted(glob.glob(P + d + '/*.json')):
        try:
            j = json.load(open(f))
        except Exception as e:
            continue
        if 'pairs' not in j:
            continue
        ps = j['pairs']
        said = []
        for p in ps:
            if p.get('routed') or p.get('coupled'):
                said.append('%s: routed=%s coupled=%s share=%s differ=%.3f' % (p['name'], p.get('routed'), p.get('coupled'), ('%.2f' % p['share']) if 'share' in p else '-', p.get('differ', float('nan'))))
        print('  ', f.split('/')[-1], 'routed', j['stats']['routed'], 'vias', j['stats']['vias'], '|', '; '.join(said))
