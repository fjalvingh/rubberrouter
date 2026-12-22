#!/usr/bin/env python3
"""neckread.py (2026-12-10): the neck in every area but NECK_U1 (mb-n9-x0..x4) against no neck (mb-n8-p0..p4)
and the neck everywhere (mb-n8-k0, f1, k2, f3, k4), run by run: routed, KiCad's open, pairs laid, the plain
connections open and those with an end at U1, ETH_TRD3.

python3 -I build/eval-2026-11-17/day9/neckread.py   (from the repository's root)
"""
import json, os, re

E = 'build/eval-2026-11-17'
SETS = [('no neck', ['mb-n8-p%d' % s for s in range(5)]),
        ('neck everywhere', ['mb-n8-k0', 'mb-n8-f1', 'mb-n8-k2', 'mb-n8-f3', 'mb-n8-k4']),
        ('neck but NECK_U1', ['mb-n9-x%d' % s for s in range(5)])]


def run(name):
    p = f'{E}/{name}/mainboard.json'
    if not os.path.exists(p):
        return None
    d = json.load(open(p))
    k = open(f'{E}/{name}/kicad_check.out', errors='replace').read() if os.path.exists(f'{E}/{name}/kicad_check.out') else ''
    m = re.search(r'(\d+) open in (\d+) nets', k)
    pairnets = set()
    laid, lost = [], []
    for q in d.get('pairs', []):
        pairnets |= {q['name'], q['p']['net'], q['n']['net']}
        said = q.get('said', '')
        ok = 'routed as a pair' in said and 'OPEN' not in said and 'left open' not in said and 'not reached' not in said
        (laid if ok else lost).append(q['name'].split('/')[-1])
    plain = [w for w in d['why'] if w['net'] not in pairnets and not w['net'].endswith('(to b)')
             and not re.sub(r' \(to [ab]\)$', '', w['net']) in pairnets]
    pairopen = [w for w in d['why'] if w not in plain and not (w['net'].startswith('PCIE_FPGA_TX_P') and 'no way at all' in w['said'])]
    u1 = [w for w in plain if w['src'].startswith('U1-') or w['dst'].startswith('U1-')]
    cause = {}
    for w in plain:
        cause[w['cause']] = cause.get(w['cause'], 0) + 1
    pv = sum(1 for w in plain for b in w.get('blockers', []) if b['kind'] == 'PLANE_VIA')
    return {'routed': d['stats']['routed'], 'of': d['stats']['connections'], 'kicad': int(m[1]) if m else None,
            'nets': int(m[2]) if m else None, 'laid': laid, 'lost': lost, 'plain': len(plain), 'u1': len(u1),
            'pairopen': len(pairopen), 'cause': cause, 'stuck': len(d.get('stuck', [])), 'pv': pv,
            'err': ' '.join(re.findall(r'^error\s+(\S+\s+\d+)', k, re.M))}


for title, names in SETS:
    print(f'\n## {title}\n')
    tot = {'routed': 0, 'kicad': 0, 'laid': 0, 'plain': 0, 'u1': 0, 'pairopen': 0, 'stuck': 0, 'pv': 0}
    causes = {}
    n = 0
    for name in names:
        r = run(name)
        if r is None:
            print(f'  {name}: missing or not finished')
            continue
        n += 1
        for k in tot:
            tot[k] += len(r[k]) if k == 'laid' else (r[k] or 0)
        for c, v in r['cause'].items():
            causes[c] = causes.get(c, 0) + v
        print(f"  {name}: {r['routed']}/{r['of']}, KiCad {r['kicad']} open in {r['nets']} nets ({r['err'] or 'no error'}), "
              f"{len(r['laid'])} pairs laid (not: {', '.join(r['lost']) or 'none'}), plain open {r['plain']}, at U1 {r['u1']}, "
              f"pairs' open {r['pairopen']}, stuck {r['stuck']}")
    if n:
        print(f"  over {n}: routed {tot['routed'] / n:.1f}, KiCad open {tot['kicad'] / n:.1f}, pairs laid {tot['laid']}, "
              f"plain open {tot['plain']}, at U1 {tot['u1']}, pairs' open {tot['pairopen']}, stuck {tot['stuck']}, plane vias named {tot['pv']}")
        print('  plain open by cause: ' + ', '.join(f'{c} {v}' for c, v in sorted(causes.items(), key=lambda x: -x[1])))
