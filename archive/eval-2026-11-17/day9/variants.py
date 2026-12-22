#!/usr/bin/env python3
"""variants.py RUN... (2026-12-10): a whole-board run variant by variant: the signals open when settled and when
finished (the stage lines before the plane stubs and joins), the stub rounds, the plane joins, the end.

python3 -I build/eval-2026-11-17/day9/variants.py mb-n9-l0 mb-n9-s0   (from the repository's root)
"""
import json, re, sys

E = 'build/eval-2026-11-17'
for name in sys.argv[1:]:
    try:
        d = json.load(open(f'{E}/{name}/mainboard.json'))
    except OSError:
        print(f'{name}: missing or not finished')
        continue
    s = d['stats']
    print(f"\n{name}: {s['routed']}/{s['connections']}, {s['vias']} vias, wall {d.get('wall', 0) / 3600:.2f} h, "
          f"fanout {s.get('fanout')}, stubbed {s.get('stubbed')}, plane pads left {len(s.get('plane_left', s.get('planeLeft', [])) or [])}")
    fin, sett = [], []
    for v in s['race']:
        st = v['stages']
        def last(word):
            for x in reversed(st):
                m = re.match(r'\s*' + word + r' open (\d+)', x)
                if m:
                    return int(m[1])
            return None
        stubs = [re.sub(r'^\s*plane stubs ', '', x)[:60] for x in st if 'plane stubs' in x]
        joins = [x.strip()[:110] for x in st if re.match(r'\s*plane joins \d+: placed', x)]
        stubbed = last('stubbed')
        sett.append(last('settled')); fin.append(last('finished'))
        print(f"  variant {v['variant']}: settled {last('settled')}, finished {last('finished')}, stubbed {stubbed}, "
              f"end open {v['open']}, {v['seconds'] / 60:.0f} min")
        for x in stubs[:1] + stubs[-1:] if len(stubs) > 1 else stubs:
            print(f'      stubs {x}')
        if len(stubs) > 2:
            print(f'      ({len(stubs)} stub rounds)')
        for x in joins[:1] + joins[-1:] if len(joins) > 1 else joins:
            print(f'      {x}')
    f = sorted(x for x in fin if x is not None)
    if f:
        print(f'  finished: best {f[0]}, median {(f[len(f) // 2 - 1] + f[len(f) // 2]) / 2 if len(f) % 2 == 0 else f[len(f) // 2]}')
