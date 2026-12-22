# sliver.py RUNKICAD TRACES.json OUT : which traces of TRACES.json bring KiCad copper slivers beyond the run's own (by halving; kcheck2.sh)
import json, subprocess, sys, os
src, traces, out = sys.argv[1], json.load(open(sys.argv[2])), sys.argv[3]
E = os.path.abspath(os.path.join(os.path.dirname(__file__), '../..'))
base = sum(1 for v in json.load(open(os.path.join(E, src, 'drc.json')))['violations'] if v['type'] == 'copper_sliver')
n = [0]
def slivers(sub):
    n[0] += 1; d = f'{out}/t{n[0]}'; os.makedirs(d, exist_ok=True); j = f'{d}.json'; json.dump(sub, open(j, 'w'))
    subprocess.run(['bash', 'day21/t38/kcheck2.sh', 'glasgow', src, os.path.relpath(j, E), os.path.relpath(d, E)], cwd=E, capture_output=True)
    c = sum(1 for v in json.load(open(f'{d}/drc.json'))['violations'] if v['type'] == 'copper_sliver')
    print(f'{len(sub)} traces: {c - base} more', flush=True); return c - base
def find(sub, more):
    if more <= 0: return []
    if len(sub) == 1: return sub
    a, b = sub[:len(sub) // 2], sub[len(sub) // 2:]
    ma = slivers(a); mb = more - ma if ma <= more else slivers(b)
    return find(a, ma) + find(b, mb)
total = slivers(traces)
for t in find(traces, total): print('SLIVER', t, flush=True)
