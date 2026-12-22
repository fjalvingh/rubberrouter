#!/usr/bin/env python3
"""read.py (2026-12-08): the night's results in one report, each set against its control.

python3 -I build/eval-2026-11-17/night8/read.py   (from the repository's root; runs not there yet show as missing)

Glasgow whole (glasgow-n8-p4 against glasgow-n5-v and glasgow-n7-pa); the nine pairs alone with and without
faceApart (round/fc*, fk*); the J1604 subset (night8/j1604/jp*, j3*); the neck (night8/neck/nkoff0 against
round/fc0, nk* against fc*, jn* against jp*); KiCad's errors of nk0 and jn0, those inside the NECK_* areas apart;
the test suite.
"""
import glob, json, os, re, filecmp

E = 'build/eval-2026-11-17'
N = E + '/night8'
R = E + '/scratch-2026-12-06/round'
# the NECK_* rule areas of the mainboard, KiCad's coordinates (x0, x1, y0, y1; pcbnew, 2026-12-08)
NECK = {'NECK_M1_ETH': (106.57, 113.35, 82.00, 86.80), 'NECK_M1_PCIE': (143.65, 148.40, 83.20, 89.20),
        'NECK_U1': (140.75, 148.25, 133.96, 144.25), 'NECK_JACK': (34.60, 56.40, 68.88, 78.62)}


def read(p):
    try:
        return open(p, errors='replace').read()
    except OSError:
        return None


def subset(path):
    """A RouteSome run: routed, connections, pairs laid, the pairs not laid with why, time and memory."""
    log = read(path + '.log')
    if log is None:
        return None
    m = re.search(r'^(\d+)/(\d+) routed,', log, re.M)
    laid, lost = [], {}
    for name, how in re.findall(r'^  pair (\S+): (.*)$', log, re.M):
        if how.startswith('routed as a pair') and ', open' not in how.split(';')[0]:
            laid.append(name)
        elif how.startswith('routed as two loose nets'):
            lost[name] = 'loose'  # (not laid as a pair: two nets of its own)
        else:
            lost[name] = re.split(r' \[|; coupled', how)[0][:110]
    t = read(path + '.time') or ''
    tm = re.search(r'([\d.]+) s (\d+) KB', t)
    return {'routed': int(m[1]) if m else None, 'of': int(m[2]) if m else None, 'laid': laid, 'lost': lost,
            'time': float(tm[1]) if tm else None, 'gb': int(tm[2]) / 1048576 if tm else None,
            'done': m is not None}


def line(name, r):
    if r is None:
        return f'  {name:7} missing'
    if not r['done']:
        return f'  {name:7} not finished (no count in the log)'
    t = f"{r['time'] / 60:.1f} min, {r['gb']:.1f} GB" if r['time'] else '?'
    return f"  {name:7} {r['routed']}/{r['of']}, {len(r['laid'])} laid ({t})"


def compare(title, a_dir, a, b_dir, b, seeds):
    print(f'\n## {title}\n')
    sa = sb = la = lb = 0
    n = 0
    for s in seeds:
        x = subset(f'{a_dir}/{a}{s}')
        y = subset(f'{b_dir}/{b}{s}')
        print(line(a + str(s), x))
        print(line(b + str(s), y))
        if x and y and x['done'] and y['done']:
            n += 1
            sa += x['routed']; sb += y['routed']; la += len(x['laid']); lb += len(y['laid'])
            for k in sorted(set(x['lost']) | set(y['lost'])):
                print(f"      {k}: {a} {x['lost'].get(k, 'laid')} | {b} {y['lost'].get(k, 'laid')}")
    if n:
        print(f'  over {n} seeds: routed {sa} against {sb} ({sb - sa:+d}), laid {la} against {lb} ({lb - la:+d})')


def board(d, b='glasgow'):
    """A whole-board run: routed, open per variant, pairs laid, KiCad's errors and open count, time."""
    if not os.path.exists(f'{d}/{b}.json'):
        return f'  {os.path.basename(d)}: missing or not finished'
    j = json.load(open(f'{d}/{b}.json'))
    st = j['stats']
    log = read(f'{d}/{b}.log') or ''
    laid = len(re.findall(r'^ +\S[^:\n]*: routed as a pair(?!, open)', log, re.M))  # (the report's lines; names hold spaces)
    k = (read(f'{d}/kicad_check.out') or '').splitlines()
    err = ', '.join(' '.join(l.split()[1:]) for l in k if l.startswith('error')) or 'none'
    rat = next((l for l in k if 'ratsnest' in l), '?')
    t = read(f'{d}/time.txt') or ''
    rss = re.search(r'Maximum resident set size \(kbytes\): (\d+)', t)
    return (f"  {os.path.basename(d)}: routed {st['routed']} / {st['connections']}, per variant "
            f"{sum(x['open'] for x in st['race'])}, {laid} pairs laid, wall {j['wall'] / 60:.0f} min"
            f"{', %.1f GB' % (int(rss[1]) / 1048576) if rss else ''}\n      KiCad errors: {err}; {rat}")


def kicad(d, title):
    p = f'{d}/kicad/drc.json'
    print(f'\n## KiCad, {title}\n')
    if not os.path.exists(p):
        print('  missing')
        return
    v = json.load(open(p))
    errs = [x for x in v['violations'] if x['severity'] == 'error']
    print(f"  {len(errs)} errors, {len(v.get('unconnected_items', []))} unconnected items (capped)")
    for x in errs:
        where = []
        for i in x['items']:
            px, py = i['pos']['x'], i['pos']['y']
            where += [n for n, (x0, x1, y0, y1) in NECK.items() if x0 <= px <= x1 and y0 <= py <= y1]
        print(f"  {x['type']}{' in ' + '/'.join(sorted(set(where))) if where else ''}: "
              + '; '.join(i['description'][:70] for i in x['items']))


print('# The night of 2026-12-08\n\n## Glasgow whole\n')
for d in ['glasgow-n5-v', 'glasgow-n7-pa', 'glasgow-n8-p4']:
    print(board(f'{E}/{d}'))
compare('The nine pairs alone: without (fc) and with faceApart=8 (fk)', R, 'fc', R, 'fk', [0, 1, 2])
compare('The J1604 subset: pairs alone (jp) and with the three (j3)', f'{N}/j1604', 'jp', f'{N}/j1604', 'j3', [0, 1, 2])
compare('The J1604 subset, pairs alone: without (jp) and with faceApart=8 (jf)', f'{N}/j1604', 'jp', f'{N}/j1604', 'jf', [0, 1, 2])
print('\n## The neck off against the control\n')
a, b = f'{N}/neck/nkoff0.ses', f'{R}/fc0.ses'
if os.path.exists(a) and os.path.exists(b):
    print('  nkoff0 against fc0: ' + ('the same SES' if filecmp.cmp(a, b, shallow=False) else 'THE SES DIFFERS'))
else:
    print('  missing')
compare('The nine pairs alone: without (fc) and with the neck (nk)', R, 'fc', f'{N}/neck', 'nk', [0, 1, 2])
compare('The J1604 subset, pairs alone: without (jp) and with the neck (jn)', f'{N}/j1604', 'jp', f'{N}/neck', 'jn', [0, 1, 2])
kicad(f'{N}/neck/k-nk0', 'the pairs alone with the neck, seed 0 (nk0)')
kicad(f'{N}/neck/k-jn0', 'the J1604 subset with the neck, seed 0 (jn0)')
print('\n## Tests\n')
a = read(f'{N}/after.out') or ''
print('  ' + ('\n  '.join(l for l in a.splitlines() if l.startswith('tests')) or 'not run yet'))
print('\n## The bench check of taking viaPitches.late out (bench.sh)\n')
a = read(f'{N}/bench.out') or ''
print('  ' + ('\n  '.join(l for l in a.splitlines() if l and not l.startswith('==')) or 'not run yet'))
