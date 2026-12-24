"""How well a rule without positions tells which chip a decoupling capacitor belongs to (notes/19-placement.md).

usage: cap_hosts.py BOARD.kicad_pcb [-v]      one board, one line of JSON (-v: every capacitor on stderr)
       cap_hosts.py --sum FILE                the table of a file of such lines
Only reads the board. Taken are the capacitors (C*, two pads) with one pad on a ground net and the other on a net X.
What the designer did: the chip (U*, IC*, three pads or more) with the pad on X nearest to the capacitor's.
A net X with one chip decides by itself. With several, the rule: the chips on the capacitor's own schematic sheet that
are on X (none: all chips on X), the capacitors shared out over them by their number of pads on X, each chip one first.
Capacitors of one net, value and footprint are interchangeable over the whole board: compared is how many each chip gets.
"""
import collections, json, os, re, sys

def share(n, pins):
    """n capacitors over the chips {ref: pads on X}: one each first (most pads first), then by pads a capacitor."""
    got = dict.fromkeys(pins, 0)
    for _ in range(n):
        got[max(pins, key=lambda r: (got[r] == 0, pins[r] / (got[r] + 1.0), r))] += 1
    return got

def measure(path, verbose):
    import pcbnew
    b = pcbnew.LoadBoard(path)
    mm = pcbnew.ToMM
    parts = []
    for f in b.GetFootprints():
        ids = [x for x in str(f.GetPath().AsString()).split('/') if x]
        pads = []
        for p in f.Pads():
            if p.GetNetCode() > 0:
                q = p.GetBoundingBox()
                pads.append((str(p.GetNetname()), (mm(q.GetLeft()), mm(q.GetTop()), mm(q.GetRight()), mm(q.GetBottom()))))
        parts.append(dict(ref=str(f.GetReference()), value=str(f.GetValue()), fp=str(f.GetFPID().GetLibItemName()),
                          sheet='/'.join(ids[:-1]), linked=bool(ids), n=f.GetPadCount(), pads=pads))
    size = collections.Counter(net for p in parts for net, _ in p['pads'])
    ground = {n for n in size if re.search(r'(^|[/_])[A-Z]*(GND|VSS)[A-Z0-9]*$', n.upper())}
    chips = [p for p in parts if re.match(r'(U|IC)\d', p['ref']) and p['n'] >= 3]
    others = [p for p in parts if p not in chips and p['n'] >= 3 and not re.match(r'(R|C|L|D|Q|H|TP|FB)', p['ref'])]
    def gap(a, c):
        return (max(0, a[0] - c[2], c[0] - a[2]) ** 2 + max(0, a[1] - c[3], c[1] - a[3]) ** 2) ** .5
    def nearest(box, hosts, net):
        return min(((gap(box, q), h['ref']) for h in hosts for m, q in h['pads'] if m == net), default=(None, None))
    out = collections.Counter(sheets=len({p['sheet'] for p in parts if p['linked']}))
    caps = []
    for p in parts:
        if not re.match(r'C\d', p['ref']) or len(p['pads']) != 2:
            continue
        a, c = p['pads']
        if (a[0] in ground) == (c[0] in ground):
            out['not to ground'] += 1
            continue
        net, box = c if a[0] in ground else a
        on = {h['ref']: sum(m == net for m, _ in h['pads']) for h in chips}
        on = {r: k for r, k in on.items() if k}
        if not on:
            out['no chip'] += 1
            continue
        d, true = nearest(box, chips, net)
        e, _ = nearest(box, others, net)
        out['one chip' if len(on) == 1 else 'several'] += 1
        near = d <= 5.0
        second = min((gap(box, q) for h in chips if h['ref'] != true for m, q in h['pads'] if m == net), default=99)
        out['several, near, a close call'] += len(on) > 1 and near and second - d < 1.0
        if len(on) == 1:
            out['one chip, near'] += near
            continue
        out['several, near'] += near
        out['several, a connector or other part nearer'] += e is not None and e < d
        own = {h['ref']: on[h['ref']] for h in chips if h['ref'] in on and h['sheet'] == p['sheet'] and h['linked'] and p['linked']}
        caps.append(dict(p=p, net=net, on=on, own=own, true=true, d=d, near=near))
        if verbose:
            print(p['ref'], p['value'], net, 'nearest', true, '%.1f' % d, 'own sheet', own, 'all', len(on), file=sys.stderr)
    for which in ('all', 'near'):
        these = [c for c in caps if c['near'] or which == 'all']
        one = [c for c in these if len(c['own']) == 1]
        out[which + ': sheet leaves one'] = len(one)
        out[which + ': sheet leaves several'] = sum(len(c['own']) > 1 for c in these)
        out[which + ': sheet leaves none'] = sum(not c['own'] for c in these)
        for rule in ('sheet', 'board', 'largest'):
            nets = collections.defaultdict(list)          # the capacitors that share the same chips
            for c in these:
                pins = c['own'] if rule == 'sheet' and c['own'] else c['on']
                nets[(c['net'], tuple(sorted(pins.items())))].append(c)
            said, fact = collections.defaultdict(collections.Counter), collections.defaultdict(collections.Counter)
            for (net, pins), cs in nets.items():
                pins = dict(pins)
                kinds = collections.defaultdict(list)
                for c in cs:
                    kinds[(c['p']['value'], c['p']['fp'])].append(c['true'])
                for kind, true in kinds.items():
                    n = len(true)
                    got = {max(pins, key=lambda r: (pins[r], r)): n} if rule == 'largest' else share(n, pins)
                    said[(net, *kind)].update(got)
                    fact[(net, *kind)].update(true)
            out[f'{which}: {rule}'] = sum(min(k, fact[x][r]) for x in said for r, k in said[x].items())
    print(json.dumps(dict(board=os.path.basename(path)[:-10], chips=len(chips), **out)))

def table(rows):
    g = lambda r, k: r.get(k, 0)
    tot = collections.Counter()
    for r in rows:
        tot.update({k: v for k, v in r.items() if k != 'board'})
    rows = rows + [dict(board='TOTAL', **tot)]
    print('%-22s %5s %6s | %8s %8s | %7s %6s | of those near: %-9s %-9s %-9s | close | sheet leaves one, several, none' % (
        'board', 'chips', 'sheets', 'one chip', '(near)', 'several', 'near', 'sheet', 'board', 'largest'))
    for r in rows:
        n = g(r, 'several, near')
        pc = lambda k: '%3d %3d%%' % (g(r, 'near: ' + k), round(100 * g(r, 'near: ' + k) / n)) if n else '-'
        print('%-22s %5d %6d | %8d %8d | %7d %6d |                %-9s %-9s %-9s | %5d | %4d %4d %4d' % (
            r['board'], r['chips'], r['sheets'], g(r, 'one chip'), g(r, 'one chip, near'), g(r, 'several'), n,
            pc('sheet'), pc('board'), pc('largest'), g(r, 'several, near, a close call'),
            g(r, 'near: sheet leaves one'), g(r, 'near: sheet leaves several'), g(r, 'near: sheet leaves none')))
    r = rows[-1]
    print('all of them, near or not: sheet %d, board %d, largest %d of %d; nearer to a connector or such: %d; no chip on the net: %d; not to ground: %d' % (
        g(r, 'all: sheet'), g(r, 'all: board'), g(r, 'all: largest'), g(r, 'several'),
        g(r, 'several, a connector or other part nearer'), g(r, 'no chip'), g(r, 'not to ground')))

if sys.argv[1] == '--sum':
    table([json.loads(l) for l in open(sys.argv[2]) if l.startswith('{')])
else:
    measure(sys.argv[1], '-v' in sys.argv)
    sys.stdout.flush()
    os._exit(0)
