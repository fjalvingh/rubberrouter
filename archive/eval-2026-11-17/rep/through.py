import sys, collections
rows = []; viol = {}
for line in open(sys.argv[1], errors='replace'):
    if line.startswith('ROUND '):
        f = line.split(); viol[(int(f[2]), int(f[4]), int(f[6]))] = int(f[8]); continue
    if not line.startswith('THROUGH '): continue
    parts = [p.strip() for p in line.split('|')]
    h = parts[0].split()
    layer, call, rnd, stage, wires = int(h[2]), int(h[4]), int(h[6]), h[8], int(h[10])
    cells = {}
    for p in parts[1:-1]:
        f = p.split()
        cells[(f[0], f[1])] = [int(f[2])] + [int(v) for v in f[4:8]]
    rows.append((layer, call, rnd, stage, wires, cells, parts[-1]))
def show(title, sel):
    print('==', title)
    t = collections.defaultdict(lambda: [0] * 5); nw = 0
    for (layer, call, rnd, stage, wires, cells, cases) in rows:
        if not sel(layer, call, rnd, stage): continue
        nw += wires
        for k, v in cells.items():
            for i in range(5): t[k][i] += v[i]
    print('  wires pulled', nw, '   (run through by over 0.01 mm: nothing overlaps it / a disc of its own side does / one of the other side does / an end of the wire lies in it)')
    for k in sorted(t):
        v = t[k]
        if v[0]: print('  %-7s %-8s discs %7d   alone %5d  same %5d  opposite %5d  own end %5d' % (k[0], k[1], v[0], v[1], v[2], v[3], v[4]))
show('all pulls', lambda l, c, r, s: True)
show('outside realize (straightening the ends)', lambda l, c, r, s: r < 0)
show('round 0: final stage of each drawing', lambda l, c, r, s: r == 0)
show('rounds 1+ (the repair)', lambda l, c, r, s: r > 0)
first = {}
for (layer, call, rnd, stage, wires, cells, cases) in rows:
    if rnd >= 0: first.setdefault(layer, call)
print('== first drawing of each layer, by round and stage')
for layer, c0 in sorted(first.items()):
    for (l, call, rnd, stage, wires, cells, cases) in rows:
        if l == layer and call == c0 and rnd >= 0:
            print('  layer', l, 'round', rnd, stage, 'wires', wires, 'violations', viol.get((l, call, rnd)),
                  ' '.join('%s/%s %d:%s' % (k[0][:3], k[1][:1], v[0], '/'.join(map(str, v[1:]))) for k, v in sorted(cells.items()) if v[0] and k[0] != 'window'))
            if rnd == 0 and stage == 'first': print('     ', cases[:700])
