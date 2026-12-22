# cmp.py ROUTER.tsv KICAD_DIR : the router's spokes by pad and layer against KiCad's starved_thermal list
import json, re, sys, collections
r = {}
for line in open(sys.argv[1]):
    name, net, lay, n, x, y, kind = line.rstrip('\n').split('\t')
    r[(name, lay)] = (int(n), net, kind)
d = json.load(open(sys.argv[2] + '/drc.json'))
k = {}
for v in d['violations']:
    if v['type'] != 'starved_thermal': continue
    it = ' / '.join(i['description'] for i in v['items'])
    m = re.search(r'(?:Pad|PTH pad|NPTH pad) (\S+) \[(.*?)\] of (\S+)', it)
    lay = re.search(r'layer (\S+);', v['description']).group(1)
    a = re.search(r'actual (\d+)', v['description'])
    k[(m.group(3) + '-' + m.group(1), lay)] = (int(a.group(1)) if a else None, v['description'])
tab = collections.Counter()
for key, (n, net, kind) in r.items():
    tab[(min(n, 2), 'starved' if key in k else '-', kind)] += 1
print('router spokes (2 = 2 or more), KiCad, kind: pads')
for key in sorted(tab): print('  ', key, tab[key])
miss = [key for key in k if key not in r]
print('KiCad starved, not a spoked pad of the router:', len(miss))
for key in miss: print('   ', key, k[key][1])
print('KiCad starved with the router at 0 or >=2:')
for key in k:
    if key in r and r[key][0] != 1: print('   ', key, 'router', r[key][0], r[key][2], '| KiCad actual', k[key][0])
