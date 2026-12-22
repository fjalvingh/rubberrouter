#!/usr/bin/env python3
"""narrow_check.py BOARD.kicad_pcb [options]: judge every trace narrower than its net class on a routed board.

T7's definition of a safe narrowing (notes/decisions.md, 2026-12-15), tried against a designer's routed board.
A trace narrower than its class is judged segment by segment, and the segments joined at their ends make a run:

- end:   it lies inside the courtyard of a part whose pad of the net its run reaches, or within the class's
         width of that pad (narrowed at its own end, as the router does now);
- area:  it lies inside a rule area (the designer's own rule, e.g. NECK_*);
- small: cutting it parts the net in two and one side draws little: resistors of at least --rmin ohm, parts
         not fitted, test points and net ties, and capacitors within --decouple mm of an IC's pin of the net
         that a class-wide trace cannot reach (a decoupling capacitor near its target); with --fine-pins such a
         pin itself counts as drawing little;
- loop:  cutting it does not part the net (a second way round): refused;
- refused: both sides draw an unknown amount (ICs, connectors, transistors, inductors, beads, a pour).

Reads the board and its .kicad_pro only. Run with the Python that has KiCad's pcbnew module.
"""
import argparse, json, math, os, re, sys
from collections import defaultdict

import pcbnew

MM = 1e6


def parse_ohms(value):
    """A resistor's value in ohm, or None: 4.7k, 4k7, 10K, 470, 1M, 10m (milli), 0R, R010, 0.1R, 100R 1%."""
    tok = value.strip().split()[0] if value.strip() else ''
    tok = re.sub('meg', 'M', tok, flags=re.I)
    tok = re.sub('ohms?|[Ωωr]', 'R', tok, flags=re.I).replace('K', 'k')
    tok = re.sub('(?<=[kmM])R$', '', tok)
    mult = {'R': 1.0, 'k': 1e3, 'M': 1e6, 'm': 1e-3}  # (10m is a shunt of 10 milliohm, 10M is 10 megohm)
    m = re.fullmatch(r'(\d+)([RkMm])(\d+)', tok)
    if m:
        return float(m.group(1) + '.' + m.group(3)) * mult[m.group(2)]
    m = re.fullmatch(r'(\d*\.?\d+)([RkMm]?)', tok)
    if m:
        return float(m.group(1)) * mult.get(m.group(2) or 'R', 1.0)
    m = re.fullmatch(r'R(\d+)', tok)
    if m:
        return float('0.' + m.group(1))
    return None


def class_widths(pro_path):
    """Track width per net class name, from the project file; and the default class's."""
    with open(pro_path) as f:
        pro = json.load(f)
    widths = {c['name']: c.get('track_width') for c in pro['net_settings']['classes']}
    return widths, widths.get('Default')


class Graph:
    """A net's copper as a graph: nodes are pads, vias, track ends and pours; edges are pieces of track
    (with an id when they are a narrow piece) and contacts (no id)."""

    def __init__(self):
        self.adj = defaultdict(list)  # node -> [(other, edge id)]
        self.n_edges = 0
        self.ends = []  # edge id -> (a, b)

    def add(self, a, b):
        e = self.n_edges
        self.n_edges += 1
        self.adj[a].append((b, e))
        self.adj[b].append((a, e))
        self.ends.append((a, b))
        return e

    def bridges(self):
        """The edges whose removal parts the graph (iterative Tarjan, parallel edges respected)."""
        index, low, out, counter = {}, {}, set(), [0]
        for root in list(self.adj):
            if root in index:
                continue
            index[root] = low[root] = counter[0]
            counter[0] += 1
            stack = [(root, -1, iter(self.adj[root]))]
            while stack:
                node, via_edge, it = stack[-1]
                pushed = False
                for other, e in it:
                    if e == via_edge:
                        continue
                    if other in index:
                        low[node] = min(low[node], index[other])
                    else:
                        index[other] = low[other] = counter[0]
                        counter[0] += 1
                        stack.append((other, e, iter(self.adj[other])))
                        pushed = True
                        break
                if not pushed:
                    stack.pop()
                    if stack:
                        parent = stack[-1][0]
                        low[parent] = min(low[parent], low[node])
                        if low[node] > index[parent]:
                            out.add(via_edge)
        return out

    def side(self, start, cut):
        """The nodes reached from start without crossing edge cut."""
        seen, todo = {start}, [start]
        while todo:
            n = todo.pop()
            for o, e in self.adj[n]:
                if e != cut and o not in seen:
                    seen.add(o)
                    todo.append(o)
        return seen


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('board')
    ap.add_argument('--pro', help='the project file (default: beside the board)')
    ap.add_argument('--rmin', type=float, default=100.0, help='a resistor of at least this many ohm draws little')
    ap.add_argument('--decouple', type=float, default=3.0, help='mm: a capacitor this near a narrow-reached pin decouples it')
    ap.add_argument('--fine-pins', action='store_true', help='a pin a class-wide trace cannot reach draws little too')
    ap.add_argument('--nets', help='a regular expression: only these nets')
    ap.add_argument('--all', action='store_true', help='list the allowed runs too, not only the refused')
    a = ap.parse_args()

    board = pcbnew.LoadBoard(a.board)
    pro = a.pro or os.path.splitext(a.board)[0] + '.kicad_pro'
    widths, default_w = class_widths(pro)
    ds = board.GetDesignSettings()
    tracks = [t for t in board.GetTracks()]
    areas = [z for z in board.Zones() if z.GetIsRuleArea()]
    pours = [z for z in board.Zones() if not z.GetIsRuleArea() and z.GetNetCode() > 0]

    by_net = defaultdict(lambda: {'t': [], 'v': [], 'p': [], 'z': []})
    for t in tracks:
        by_net[t.GetNetname()]['v' if t.Type() == pcbnew.PCB_VIA_T else 't'].append(t)
    for p in board.GetPads():
        by_net[p.GetNetname()]['p'].append(p)
    for z in pours:
        by_net[z.GetNetname()]['z'].append(z)

    def pad_name(p):
        return p.GetParentFootprint().GetReference() + '-' + p.GetNumber()

    def pad_min(p):
        s = p.GetSize(pcbnew.F_Cu if p.IsOnLayer(pcbnew.F_Cu) else pcbnew.B_Cu)
        return min(s.x, s.y) / MM

    totals = defaultdict(float)
    print(f'{a.board}: rmin {a.rmin:g} ohm, decouple {a.decouple:g} mm, fine pins {"on" if a.fine_pins else "off"}')
    for net in sorted(by_net):
        d = by_net[net]
        if not d['t'] or (a.nets and not re.search(a.nets, net)):
            continue
        cname = d['t'][0].GetNetClassName()
        cw = widths.get(cname) or default_w
        if cw is None or default_w is None or cw <= default_w + 1e-9:
            continue  # only the wide classes
        narrow = [t for t in d['t'] if t.GetWidth() / MM < cw - 1e-6]
        if not narrow:
            continue

        # what each pad draws
        def target(p):  # a pin of an IC (U...) that a class-wide trace cannot reach
            ref = p.GetParentFootprint().GetReference()
            return pad_min(p) < cw - 1e-6 and re.match(r'(U|IC)\d', ref) is not None

        targets = [p for p in d['p'] if target(p)]
        draws = {}
        for p in d['p']:
            fp = p.GetParentFootprint()
            ref, val = fp.GetReference(), fp.GetValue()
            prefix = re.match(r'[A-Za-z_]*', ref).group(0).upper()
            if fp.IsDNP() or 'DNP' in val.upper():
                draws[pad_name(p)] = ('little', 'not fitted')
            elif prefix in ('R', 'RN'):
                ohm = parse_ohms(val)
                if ohm is not None and ohm >= a.rmin:
                    draws[pad_name(p)] = ('little', f'{val}')
                else:
                    draws[pad_name(p)] = ('much', f'resistor {val}')
            elif prefix in ('TP', 'NT'):
                draws[pad_name(p)] = ('little', 'test point / net tie')
            elif prefix == 'C':
                near = [q for q in targets if (q.GetPosition() - p.GetPosition()).EuclideanNorm() / MM <= a.decouple]
                if near:
                    draws[pad_name(p)] = ('little', f'decouples {pad_name(near[0])}')
                else:
                    draws[pad_name(p)] = ('much', f'capacitor {val}, no narrow pin within {a.decouple:g} mm')
            elif a.fine_pins and target(p):
                draws[pad_name(p)] = ('little', f'fine pin ({pad_min(p):.2f} mm)')
            else:
                draws[pad_name(p)] = ('much', f'{prefix or "?"} {val}')

        # the net's copper as a graph
        g = Graph()
        key = lambda layer, pt: ('E', layer, round(pt.x / 1000), round(pt.y / 1000))
        # T junctions: a track end on another track's inside splits that track
        cuts = defaultdict(list)
        for t in d['t']:
            for pt in (t.GetStart(), t.GetEnd()):
                for o in d['t']:
                    if o is t or o.GetLayer() != t.GetLayer():
                        continue
                    s, e = o.GetStart(), o.GetEnd()
                    if key(0, pt) in (key(0, s), key(0, e)):
                        continue
                    dx, dy = e.x - s.x, e.y - s.y
                    L2 = dx * dx + dy * dy
                    if L2 == 0:
                        continue
                    u = ((pt.x - s.x) * dx + (pt.y - s.y) * dy) / L2
                    if 0.0 < u < 1.0:
                        px, py = s.x + u * dx, s.y + u * dy
                        if math.hypot(pt.x - px, pt.y - py) <= o.GetWidth() / 2:
                            cuts[id(o)].append((u, pt))
        edge_of = {}  # edge id -> the track it is a piece of (narrow ones only)
        piece_len = {}  # edge id -> mm
        ends = {}  # node -> (layer, point)
        for t in d['t']:
            pts = [(0.0, t.GetStart())] + sorted(cuts[id(t)], key=lambda c: c[0]) + [(1.0, t.GetEnd())]
            for (_, p1), (_, p2) in zip(pts, pts[1:]):
                e = g.add(key(t.GetLayer(), p1), key(t.GetLayer(), p2))
                for q in (p1, p2):
                    ends[key(t.GetLayer(), q)] = (t.GetLayer(), q)
                if t in narrow:
                    edge_of[e] = t
                    piece_len[e] = math.hypot(p2.x - p1.x, p2.y - p1.y) / MM
        for p in d['p']:
            pn = ('P', pad_name(p))
            g.adj[pn]  # (a pad with no track is a node all the same)
            for layer, pt in ends.values():
                if p.IsOnLayer(layer) and p.HitTest(pt):
                    g.add(pn, key(layer, pt))
            for v in d['v']:
                if p.HitTest(v.GetPosition()):
                    g.add(pn, ('V', id(v)))
        for v in d['v']:
            for layer, pt in ends.values():
                if v.IsOnLayer(layer) and v.HitTest(pt):
                    g.add(('V', id(v)), key(layer, pt))
        for i, z in enumerate(d['z']):
            zn = ('Z', i)
            for layer in z.GetLayerSet().CuStack():
                for lay, pt in ends.values():
                    if lay == layer and z.HitTestFilledArea(layer, pt):
                        g.add(zn, key(lay, pt))
                for p in d['p']:
                    if p.IsOnLayer(layer) and z.HitTestFilledArea(layer, p.GetPosition()):
                        g.add(zn, ('P', pad_name(p)))
                for v in d['v']:
                    if v.IsOnLayer(layer) and z.HitTestFilledArea(layer, v.GetPosition()):
                        g.add(zn, ('V', id(v)))

        bridges = g.bridges()

        def courtyard_of(fp):
            for lay in (pcbnew.F_CrtYd, pcbnew.B_CrtYd):
                c = fp.GetCourtyard(lay)
                if c.OutlineCount():
                    return c
            return None

        def inside(poly, t):
            return poly is not None and poly.Contains(t.GetStart()) and poly.Contains(t.GetEnd())

        # the runs: narrow pieces joined at ends and vias (not through pads)
        run_of = {}
        par = {}

        def find(x):
            while par.setdefault(x, x) != x:
                par[x] = par[par[x]]
                x = par[x]
            return x

        for e, t in edge_of.items():
            par.setdefault(('e', e), ('e', e))
        for n, lst in g.adj.items():
            if n[0] == 'P' or n[0] == 'Z':
                continue
            es = [e for _, e in lst if e in edge_of]
            for e in es[1:]:
                par[find(('e', e))] = find(('e', es[0]))
        # vias: join the runs that meet a via
        for v in d['v']:
            vn = ('V', id(v))
            es = [e for o, ce in g.adj[vn] for _, e in g.adj[o] if e in edge_of]
            for e in es[1:]:
                par[find(('e', e))] = find(('e', es[0]))

        runs = defaultdict(list)
        for e in edge_of:
            runs[find(('e', e))].append(e)

        for r, es in runs.items():
            # the pads its run reaches
            reached = {}  # name -> pad
            for e in es:
                t = edge_of[e]
                for p in d['p']:
                    for pt in (t.GetStart(), t.GetEnd()):
                        if p.IsOnLayer(t.GetLayer()) and p.HitTest(pt):
                            reached[pad_name(p)] = p
            yards = [(p.GetParentFootprint().GetReference(), courtyard_of(p.GetParentFootprint())) for p in reached.values()]
            grow = int(cw * MM)  # the router's own end zone: within the class's width of the pad
            worst, why = 0, ''
            ranks = {'end': 0, 'area': 0, 'small': 1, 'loop': 3, 'refused': 4}
            verdicts = defaultdict(float)
            for e in es:
                t = edge_of[e]
                L = piece_len[e]
                v, w = None, ''
                for ref, poly in yards:
                    if inside(poly, t):
                        v, w = 'end', ref
                        break
                if v is None:
                    for name, p in reached.items():
                        if p.HitTest(t.GetStart(), grow) and p.HitTest(t.GetEnd(), grow):
                            v, w = 'end', name
                            break
                if v is None:
                    for z in areas:
                        if z.IsOnLayer(t.GetLayer()) and z.Outline().Contains(t.GetStart()) and z.Outline().Contains(t.GetEnd()):
                            v, w = 'area', z.GetZoneName() or '(unnamed)'
                            break
                if v is None:
                    if e not in bridges:
                        v, w = 'loop', 'a second way round'
                    else:
                        s1 = g.side(g.ends[e][0], e)
                        nodes = set(g.adj)
                        s2 = nodes - s1
                        def describe(s):
                            much = [n[1] for n in s if n[0] == 'P' and draws.get(n[1], ('much',))[0] == 'much']
                            much += ['a pour'] * sum(1 for n in s if n[0] == 'Z')
                            little = [n[1] for n in s if n[0] == 'P' and draws.get(n[1], ('much',))[0] == 'little']
                            return much, little
                        m1, l1 = describe(s1)
                        m2, l2 = describe(s2)
                        if not m1 or not m2:
                            lit = l1 if not m1 else l2
                            v, w = 'small', 'beyond it: ' + (', '.join(f'{x} ({draws[x][1]})' for x in sorted(lit)[:6]) or 'nothing') + (' ...' if len(lit) > 6 else '')
                        else:
                            fmt = lambda m: ', '.join(f'{x} ({draws[x][1]})' if x in draws else x for x in sorted(m)[:4]) + (' ...' if len(m) > 4 else '')
                            v, w = 'refused', f'one side {fmt(m1)}; the other {fmt(m2)}'
                verdicts[v] += L
                if ranks[v] >= worst:
                    worst, why, wv = ranks[v], w, v
            length = sum(piece_len[e] for e in es)
            ws = sorted({round(edge_of[e].GetWidth() / MM, 3) for e in es})
            for v, L in verdicts.items():
                totals[v] += L
            if wv in ('loop', 'refused') or a.all:
                pads = ', '.join(sorted(reached)) or '-'
                print(f'  {net} ({cname} {cw:g}): {length:.1f} mm at {ws} reaching {pads}: {wv.upper()}: {why}')
    print('narrow length by verdict (mm): ' + ', '.join(f'{k} {v:.1f}' for k, v in sorted(totals.items())))


if __name__ == '__main__':
    main()
