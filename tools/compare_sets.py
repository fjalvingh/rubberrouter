#!/usr/bin/env python3
"""Sets of runs of one board side by side: compare_sets.py NAME=DIR... (DIR holds mb-s0, mb-s1, ... of tools/run_board.sh).
Per seed the open connections over the variants, KiCad's open count, the run's time; the paired difference of
each later set against the first, variant by variant; what was taken off for a broken rule, by rule."""
import collections, glob, json, math, os, re, sys

sets = [a.split('=', 1) for a in sys.argv[1:]]
SEEDS = sorted(set.intersection(*({int(p.rsplit('mb-s', 1)[1]) for p in glob.glob(f'{d}/mb-s*') if os.path.exists(p + '/result.txt')} for _, d in sets)))  # (the seeds every set has)
data = {}
for name, d in sets:
    rows = {}
    for s in SEEDS:
        j = json.load(open(next(f for f in sorted(glob.glob(f'{d}/mb-s{s}/*.json')) if not f.endswith('.notes.json'))))
        race = j['stats']['race']
        per = [len(v['left']) for v in race]
        broke = collections.Counter(o['broke'] for v in race for o in v['left'] if 'broke' in o)
        res = open(f'{d}/mb-s{s}/result.txt').read()
        m = re.search(r'ratsnest \d+ connections, (\d+) open', res)
        kic = int(m.group(1)) if m else (0 if 'ratsnest' in res else None)
        err = 'no error' if 'KiCad: no error' in res else 'ERRORS'
        t = re.search(r'Elapsed.*?: ([\d:.]+)', open(f'{d}/mb-s{s}/time.txt').read()).group(1)
        routed = re.search(r'routed (\d+) / (\d+)', res)
        rows[s] = dict(per=per, broke=broke, kicad=kic, err=err, time=t, routed=routed.group(0) if routed else '?')
    data[name] = rows
print('seed | ' + ' | '.join(f'{n}: open [variants], KiCad, time' for n, _ in sets))
for s in SEEDS:
    print(f'{s} | ' + ' | '.join(f"{sum(r['per'])} {r['per']}, {r['kicad']} ({r['err']}), {r['time']}" for r in (data[n][s] for n, _ in sets)))
print('sum | ' + ' | '.join(f"{sum(sum(r['per']) for r in data[n].values())}, KiCad {sum(r['kicad'] or 0 for r in data[n].values())}" for n, _ in sets))
base = sets[0][0]
for n, _ in sets[1:]:
    d = [b - a for s in SEEDS for a, b in zip(data[base][s]['per'], data[n][s]['per'])]
    mean = sum(d) / len(d); sd = math.sqrt(sum((x - mean) ** 2 for x in d) / (len(d) - 1)); se = sd / math.sqrt(len(d))
    print(f"{n} - {base}: {sum(d):+d} over {len(d)} variants, mean {mean:+.2f}, se {se:.2f}; better {sum(x < 0 for x in d)}, worse {sum(x > 0 for x in d)}, same {sum(x == 0 for x in d)}")
if len(sets) > 2:
    a, b = sets[-2][0], sets[-1][0]
    d = [y - x for s in SEEDS for x, y in zip(data[a][s]['per'], data[b][s]['per'])]
    mean = sum(d) / len(d); sd = math.sqrt(sum((x - mean) ** 2 for x in d) / (len(d) - 1)); se = sd / math.sqrt(len(d))
    print(f"{b} - {a}: {sum(d):+d}, mean {mean:+.2f}, se {se:.2f}; better {sum(x < 0 for x in d)}, worse {sum(x > 0 for x in d)}, same {sum(x == 0 for x in d)}")
for n, _ in sets:
    tot = collections.Counter()
    for r in data[n].values():
        tot.update(r['broke'])
    allopen = sum(sum(r['per']) for r in data[n].values())
    print(f"{n}: taken off for a rule {sum(tot.values())} ({dict(tot)}), open without one {allopen - sum(tot.values())}")
