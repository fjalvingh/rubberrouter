#!/usr/bin/env python3
"""narrow_check.py BOARD.kicad_pcb [options]: is the copper of the wide nets as wide as it has to be?

The user's definition of an electrically safe narrowing (T7, notes/decisions.md 2026-12-25). Of every net whose
class is wider than the default class:

1. A trace narrower than the class is right only on a branch to one pin or one small part, and then about as
   wide as that pad (--pad-share of it). Copper that feeds several pins is a main path, inside the part too.
2. A main path has the class's width up to the pad; narrower only where other copper leaves no room, and then as
   wide as the room lets it (a fault from --wider times its width on): "tight" beside a pad, "crowded" beside a
   trace or a via, which the router might have put elsewhere.
3. (A small part never sets the width of the path past it: follows from 1 and 2, each branch judged by itself.)
4. A main path does not enter or leave a plane by a single via: where a series part's whole current passes it, or
   where the class is wider than the via's barrel (pi times its drill), so that a change of layer has more than one.
5. Where a trace carries a zone's current the two overlap over the trace's width.
6. The two traces of a pair have the class's width but where there is no room, and both over the same stretch.

What a pin draws is read from the part: nothing for resistors of --rmin ohm or more, capacitors under --bulk
microfarad, test points and parts not fitted (small parts); a main path always for a series part (fuse, coil,
bead, shunt); one pin for the rest. A narrow piece beside a way of full width is a second way round, and right.

A place with less than --least mm to better is not called a fault. Exit status 1 when there is a fault. Reads the board and its .kicad_pro only, and the zone fills as they are in
the file. Run with the Python that has KiCad's pcbnew module.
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


def parse_farads(value):
    """A capacitor's value in microfarad, or None: 100n, 1u 50V, 4u7, 22uF, 1.2n."""
    m = re.match(r'\s*(\d*\.?\d+)\s*([pnuµm])(\d*)', value)
    if not m:
        return None
    return float(m.group(1) + ('.' + m.group(3) if m.group(3) else '')) * {'p': 1e-6, 'n': 1e-3, 'u': 1.0, 'µ': 1.0, 'm': 1e3}[m.group(2)]


def read_classes(pro_path):
    """Net class name -> (track width, clearance, a pair's gap), from the project file."""
    with open(pro_path) as f:
        pro = json.load(f)
    return {c['name']: (c.get('track_width'), c.get('clearance') or 0.0, c.get('diff_pair_gap') or 0.0) for c in pro['net_settings']['classes']}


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


def seg_seg(a, b, c, d):
    """The distance of the segments ab and cd (points as (x, y))."""
    def pt(p, q, r):
        dx, dy = r[0] - q[0], r[1] - q[1]
        l2 = dx * dx + dy * dy
        u = 0.0 if l2 == 0 else max(0.0, min(1.0, ((p[0] - q[0]) * dx + (p[1] - q[1]) * dy) / l2))
        return math.hypot(p[0] - q[0] - u * dx, p[1] - q[1] - u * dy)
    cr = lambda o, p, q: (p[0] - o[0]) * (q[1] - o[1]) - (p[1] - o[1]) * (q[0] - o[0])
    if cr(a, b, c) * cr(a, b, d) < 0 and cr(c, d, a) * cr(c, d, b) < 0:
        return 0.0
    return min(pt(a, c, d), pt(b, c, d), pt(c, a, b), pt(d, a, b))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('board')
    ap.add_argument('--pro', help='the project file (default: beside the board)')
    ap.add_argument('--rmin', type=float, default=100.0, help='a resistor of at least this many ohm draws little')
    ap.add_argument('--bulk', type=float, default=4.7, help='uF: a capacitor of at least this much counts as a pin that draws')
    ap.add_argument('--pad-share', type=float, default=0.9, help='a branch to one pin is at least this share of the pad\'s narrow side')
    ap.add_argument('--least', type=float, default=0.5, help='mm: a narrow place is a fault from this length with room beside it')
    ap.add_argument('--wider', type=float, default=1.5, help='a main path that could be this many times as wide where it lies is a fault')
    ap.add_argument('--nets', help='a regular expression: only these nets')
    ap.add_argument('--all', action='store_true', help='list the tight places and what is right too')
    ap.add_argument('--json', help='write every place to this file')
    a = ap.parse_args()

    board = pcbnew.LoadBoard(a.board)
    classes = read_classes(a.pro or os.path.splitext(a.board)[0] + '.kicad_pro')
    default_w = classes['Default'][0]
    board.BuildConnectivity()
    conn = board.GetConnectivity()
    uid = lambda it: it.m_Uuid.AsString()
    xy = lambda q: (q.x / MM, q.y / MM)

    by_net = defaultdict(lambda: {'t': [], 'v': [], 'p': [], 'z': []})
    for t in board.GetTracks():
        by_net[t.GetNetname()]['v' if t.Type() == pcbnew.PCB_VIA_T else 't'].append(t)
    for p in board.GetPads():
        by_net[p.GetNetname()]['p'].append(p)
    for z in board.Zones():
        if not z.GetIsRuleArea() and z.GetNetCode() > 0:
            by_net[z.GetNetname()]['z'].append(z)
    pad_name = lambda p: p.GetParentFootprint().GetReference() + '-' + p.GetNumber()

    def pad_min(p):
        s = p.GetSize(pcbnew.F_Cu if p.IsOnLayer(pcbnew.F_Cu) else pcbnew.B_Cu)
        return min(s.x, s.y) / MM

    def draw_of(p):
        """'small' (draws little), 'series' (a main path passes it) or 'pin', and why."""
        fp = p.GetParentFootprint()
        val = fp.GetValue()
        prefix = re.match(r'[A-Za-z_]*', fp.GetReference()).group(0).upper()
        if fp.IsDNP() or 'DNP' in val.upper():
            return 'small', 'not fitted'
        if prefix in ('TP', 'NT'):
            return 'small', 'test point'
        if prefix in ('R', 'RN'):
            ohm = parse_ohms(val)
            return ('small' if ohm is None or ohm >= a.rmin else 'series'), val
        if prefix == 'C':
            uf = parse_farads(val)
            return ('small' if uf is not None and uf < a.bulk else 'pin'), val
        return ('series' if prefix in ('F', 'L', 'FB') else 'pin'), val

    # what stands in a wider trace's way: the nearest other copper on the layer, in cells of 5 mm
    cell = 5.0
    grid = defaultdict(set)
    things = []
    for net, d in by_net.items():
        for it in d['p'] + d['v'] + d['t']:
            bb = it.GetBoundingBox()
            i = len(things)
            things.append((it, net))
            for x in range(int(bb.GetLeft() / MM // cell), int(bb.GetRight() / MM // cell) + 1):
                for y in range(int(bb.GetTop() / MM // cell), int(bb.GetBottom() / MM // cell) + 1):
                    grid[x, y].add(i)

    def in_the_way(t, width, clearance, but=()):
        """The other nets' copper a trace of this width in t's place comes too near to: 'pad ...', 'trace ...' or None (a pad before a trace)."""
        s, e = xy(t.GetStart()), xy(t.GetEnd())
        reach = width / 2 + clearance
        ids = set()
        for x in range(int((min(s[0], e[0]) - reach) // cell), int((max(s[0], e[0]) + reach) // cell) + 1):
            for y in range(int((min(s[1], e[1]) - reach) // cell), int((max(s[1], e[1]) + reach) // cell) + 1):
                ids |= grid[x, y]
        seg = pcbnew.SEG(t.GetStart(), t.GetEnd())
        trace = None
        for i in sorted(ids):
            it, net = things[i]
            if net == t.GetNetname() or net in but or not it.IsOnLayer(t.GetLayer()):
                continue
            kc = classes.get(it.GetNetClassName(), (0, 0, 0))[1]
            far = width / 2 + max(clearance, kc) - 1e-4
            if it.Type() == pcbnew.PCB_TRACE_T:
                if seg_seg(s, e, xy(it.GetStart()), xy(it.GetEnd())) < far + it.GetWidth() / MM / 2:
                    trace = trace or 'trace ' + net
            elif it.GetEffectiveShape(t.GetLayer()).Collide(seg, int(far * MM)):
                if it.Type() == pcbnew.PCB_PAD_T:
                    return 'pad ' + pad_name(it) + (' ' + net if net else '')
                trace = trace or 'via ' + net
        return trace

    found = []  # every place

    def place(rule, verdict, net, cname, cw, what, why, at, length=0.0, widths=(), pieces=()):
        found.append({'rule': rule, 'verdict': verdict, 'net': net, 'class': cname, 'class_width': cw, 'what': what, 'why': why, 'at': [round(c, 2) for c in at],
                      'length': round(length, 2), 'widths': sorted(set(round(w, 3) for w in widths)),
                      'pieces': [[t.GetLayerName(), *(round(c, 4) for q in (t.GetStart(), t.GetEnd()) for c in xy(q))] for t in pieces]})

    wide = {}
    for net, d in by_net.items():
        if d['t'] and net and not (a.nets and not re.search(a.nets, net)):
            cname = d['t'][0].GetNetClassName()
            cw = classes.get(cname, (None, 0, 0))[0]
            if cw and cw > default_w + 1e-9:
                wide[net] = (cname, cw)
    partner = {}
    for net in wide:
        for x, y in (('_P', '_N'), ('+', '-')):
            if net.endswith(x) and net[:-len(x)] + y in wide:
                partner[net], partner[net[:-len(x)] + y] = net[:-len(x)] + y, net

    for net in sorted(wide):
        d, (cname, cw) = by_net[net], wide[net]
        clearance = classes[cname][1]
        if net in partner:
            pair_places(net, partner[net], by_net, cname, classes[cname], a.least, in_the_way, place, xy)
            continue
        draws = {pad_name(p): draw_of(p) for p in d['p']}
        mins = {}
        for p in d['p']:
            mins[pad_name(p)] = max(mins.get(pad_name(p), 0.0), pad_min(p))

        # the net's copper as a graph; an edge has a width (inf: no limit) and what it is
        g = Graph()
        width, what = [], []

        def add(n1, n2, w=math.inf, it=None, length=0.0):
            g.add(n1, n2)
            width.append(w)
            what.append((it, length))

        key = lambda layer, pt: ('E', layer, round(pt.x / 1000), round(pt.y / 1000))
        cuts = defaultdict(list)  # a trace that ends on another's inside splits that one, and so does a via or a pad on its way
        touch = []
        for t in d['t'] + d['v'] + d['p']:
            for pt in (t.GetStart(), t.GetEnd()) if t.Type() == pcbnew.PCB_TRACE_T else (t.GetPosition(),):
                for o in d['t']:
                    if o is t or not t.IsOnLayer(o.GetLayer()):
                        continue
                    s, e = o.GetStart(), o.GetEnd()
                    if key(0, pt) in (key(0, s), key(0, e)):
                        continue
                    dx, dy = e.x - s.x, e.y - s.y
                    l2 = dx * dx + dy * dy
                    u = ((pt.x - s.x) * dx + (pt.y - s.y) * dy) / l2 if l2 else 0.0
                    if not 0.0 < u < 1.0:
                        q = s if u <= 0.0 else e
                        if o is not t and t.Type() == pcbnew.PCB_TRACE_T and math.hypot(pt.x - q.x, pt.y - q.y) <= o.GetWidth() / 2:
                            touch.append((key(o.GetLayer(), pt), key(o.GetLayer(), q)))  # (in the round end of the other)
                    else:
                        if math.hypot(pt.x - s.x - u * dx, pt.y - s.y - u * dy) <= o.GetWidth() / 2:
                            cuts[id(o)].append((u, pt))
        ends = {}
        for t in d['t']:
            pts = [(0.0, t.GetStart())] + sorted(cuts[id(t)], key=lambda c: c[0]) + [(1.0, t.GetEnd())]
            for (_, p1), (_, p2) in zip(pts, pts[1:]):
                w = t.GetWidth() / MM
                add(key(t.GetLayer(), p1), key(t.GetLayer(), p2), w if w < cw - 1e-6 else math.inf, t, math.hypot(p2.x - p1.x, p2.y - p1.y) / MM)
                for q in (p1, p2):
                    ends[key(t.GetLayer(), q)] = (t.GetLayer(), q)
        for n1, n2 in touch:
            add(n1, n2)
        node = {}  # KiCad's id of a pad, via or zone -> its node
        for p in d['p']:
            node[uid(p)] = ('P', pad_name(p))
            g.adj[node[uid(p)]]
            for layer, pt in ends.values():
                if p.IsOnLayer(layer) and p.HitTest(pt):
                    add(node[uid(p)], key(layer, pt))
        for v in d['v']:
            node[uid(v)] = ('V', uid(v))
            g.adj[node[uid(v)]]
            for layer, pt in ends.values():
                if v.IsOnLayer(layer) and v.HitTest(pt):
                    add(node[uid(v)], key(layer, pt))
            for p in d['p']:
                if p.HitTest(v.GetPosition()):
                    add(node[uid(v)], node[uid(p)])
            for t in d['t']:  # (in the trace's copper beside its middle, or in its round end: vias side by side)
                if v.IsOnLayer(t.GetLayer()) and t.HitTest(v.GetPosition()) and not any(v.HitTest(q) for q in (t.GetStart(), t.GetEnd())):
                    c = v.GetPosition()
                    add(node[uid(v)], key(t.GetLayer(), min((t.GetStart(), t.GetEnd()), key=lambda q: math.hypot(q.x - c.x, q.y - c.y))))
        planes = set()  # the vias that touch a zone
        for i, z in enumerate(d['z']):
            zn = node[uid(z)] = ('Z', i)
            g.adj[zn]
            for layer in z.GetLayerSet().CuStack():  # the traces: their copper together, where it overlaps the fill
                fill = z.GetFilledPolysList(layer)
                box = fill.BBox()
                for o in d['p'] + d['v']:  # (KiCad's own connectivity gives everything joined to the zone, not what touches it)
                    if o.IsOnLayer(layer) and box.Intersects(o.GetBoundingBox()) and fill.Collide(o.GetEffectiveShape(layer), 0):
                        add(zn, node[uid(o)])
                        if node[uid(o)][0] == 'V':
                            planes.add(node[uid(o)])
                near = [t for t in d['t'] if t.GetLayer() == layer and box.Intersects(t.GetBoundingBox())]
                over = pcbnew.SHAPE_POLY_SET()
                shapes = []
                for t in near:
                    s = pcbnew.SHAPE_POLY_SET()
                    t.TransformShapeToPolygon(s, layer, 0, 2000, pcbnew.ERROR_INSIDE)
                    shapes.append(s)
                    over.BooleanAdd(s)
                if not near:
                    continue
                over.BooleanIntersection(fill)
                for k in range(over.OutlineCount()):
                    one = pcbnew.SHAPE_POLY_SET(over.Outline(k))
                    bb = one.BBox()
                    size = math.hypot(bb.GetWidth(), bb.GetHeight()) / MM
                    c = ('C', i, layer, k)
                    mid = (bb.GetCenter().x / MM, bb.GetCenter().y / MM)
                    add(zn, c, size if size < cw - 0.05 else math.inf, ('overlap', mid))
                    for t, s in zip(near, shapes):
                        q = pcbnew.SHAPE_POLY_SET(s)
                        q.BooleanIntersection(one)
                        if q.OutlineCount():
                            far = lambda pt: math.hypot(pt.x / MM - mid[0], pt.y / MM - mid[1])
                            add(c, key(layer, min((t.GetStart(), t.GetEnd()), key=far)))

        # copper that touches without an end inside it (a hand-drawn board has much of that): only between pieces still apart
        def parts():
            first = {}
            for n in g.adj:
                if n not in first:
                    for o in g.side(n, None):
                        first[o] = n
            return first

        first = parts()
        if len(set(first.values())) > 1:
            halves = {}
            for t in d['t']:
                for q in (t.GetStart(), t.GetEnd()):
                    halves[key(t.GetLayer(), q)] = max(halves.get(key(t.GetLayer(), q), 0), t.GetWidth() // 2)
            for n, (layer, pt) in ends.items():
                for o in d['p'] + d['v']:
                    if o.IsOnLayer(layer) and first[node[uid(o)]] != first[n] and o.GetEffectiveShape(layer).Collide(pt, halves.get(n, 0)):
                        add(node[uid(o)], n)
                for t in d['t']:
                    m = key(layer, min((t.GetStart(), t.GetEnd()), key=lambda q: math.hypot(q.x - pt.x, q.y - pt.y)))
                    if t.GetLayer() == layer and m in first and first[m] != first[n] and t.GetEffectiveShape(layer).Collide(pt, halves.get(n, 0)):
                        add(m, n)
            for i, z in enumerate(d['z']):
                for j, y in enumerate(d['z'][:i]):
                    for layer in z.GetLayerSet().CuStack():
                        if y.IsOnLayer(layer) and z.GetFilledPolysList(layer).Collide(y.GetFilledPolysList(layer), 0):
                            add(('Z', i), ('Z', j))
            first = parts()
        for p in d['p']:
            apart = [pad_name(o) for o in conn.GetConnectedItems(p) if isinstance(o, pcbnew.PAD) and o.GetNetname() == net and first[('P', pad_name(o))] != first[('P', pad_name(p))]]
            if apart:
                print(f'NOTE     {net}: {pad_name(p)} is joined to {apart[0]} for KiCad, not here: its places may be wrong')
                break

        def side_pads(nodes):
            return sorted(n[1] for n in nodes if n[0] == 'P')

        def is_main(pads):
            """Whether copper that feeds these pads is a main path: a series part, or more than one pin that draws."""
            kinds = [draws[p][0] for p in pads]
            return 'series' in kinds or kinds.count('pin') > 1

        def says(pads):
            big = [p for p in pads if draws[p][0] != 'small'] or pads
            return ', '.join(f'{p} ({draws[p][1]})' for p in big[:3]) + (f' and {len(big) - 3} more' if len(big) > 3 else '') if big else 'nothing'

        # the parts of the net that are joined at full width, and the narrow edges between them
        comp = {}
        for n in list(g.adj):
            if n not in comp:
                comp[n], todo = n, [n]
                while todo:
                    for o, e in g.adj[todo.pop()]:
                        if width[e] == math.inf and o not in comp:
                            comp[o] = n
                            todo.append(o)
        slim = Graph()
        real = []
        loops = []
        members = defaultdict(list)
        for n, c in comp.items():
            members[c].append(n)
            slim.adj[c]
        for e, (n1, n2) in enumerate(g.ends):
            if width[e] == math.inf:
                continue
            if comp[n1] == comp[n2]:
                loops.append(e)
            else:
                slim.add(comp[n1], comp[n2])
                real.append(e)
        bridges = slim.bridges()
        whole = {}  # a component -> all of its piece of the net
        for c in slim.adj:
            if c not in whole:
                s = slim.side(c, None)
                for o in s:
                    whole[o] = s
        groups = defaultdict(list)

        def sort_sides(sides):
            """(the pads of all sides but the largest, those of the largest)."""
            sides = sorted((tuple(x) for x in sides), key=lambda p: (is_main(p), len(p), p))
            return tuple(sorted(x for y in sides[:-1] for x in y)), sides[-1]

        pads_of = lambda cs: side_pads(m for c in cs for m in members[c])
        # a component -> the first of its ring (joined by edges that are no bridges, but not through the one with the most pads: two
        # rings that share the plane are two)
        ringed = {}
        hub = max(slim.adj, key=lambda c: (sum(1 for m in members[c] if m[0] == 'P'), str(c)))
        for c in slim.adj:
            if c not in ringed and c != hub:
                ringed[c], todo = c, [c]
                while todo:
                    for o, i in slim.adj[todo.pop()]:
                        if i not in bridges and o not in ringed and o != hub:
                            ringed[o] = c
                            todo.append(o)
        rings = defaultdict(list)
        for i, e in enumerate(real):
            n1 = slim.ends[i][0]
            if i in bridges:
                s1 = slim.side(n1, i)
                groups[sort_sides([pads_of(s1), pads_of(whole[n1] - s1)])].append(e)
            else:
                rings[ringed[n1 if n1 != hub else slim.ends[i][1]]].append((i, e))
        for l in rings.values():
            cut, left, sides = {i for i, _ in l}, set(whole[slim.ends[l[0][0]][0]]), []
            while left:
                s0, todo = {(n := min(left, key=str))}, [n]
                while todo:
                    for o, i in slim.adj[todo.pop()]:
                        if i not in cut and o not in s0:
                            s0.add(o)
                            todo.append(o)
                left -= s0
                sides.append(pads_of(s0))
            groups[sort_sides(sides)] += [e for _, e in l]

        def spots(es):
            """The edges by place: pieces that touch, or nearly, together; an overlap by itself."""
            out = []
            for e in es:
                it = what[e][0]
                pts = [it[1]] if isinstance(it, tuple) else [xy(it.GetStart()), xy(it.GetEnd())]
                close = [o for o in out if any(math.dist(q, r) < 1.0 for q in pts for r in o[1])]
                for o in close:
                    out.remove(o)
                out.append(([e] + [x for o in close for x in o[0]], pts + [q for o in close for q in o[1]]))
            return [o[0] for o in out]

        def tell(es, rule, verdict, whom, why):
            for spot in spots([e for e in es if not isinstance(what[e][0], tuple)]):
                traces = list({uid(what[e][0]): what[e][0] for e in spot}.values())
                long = max(traces, key=lambda t: t.GetLength())
                m = ((long.GetStart().x + long.GetEnd().x) / 2 / MM, (long.GetStart().y + long.GetEnd().y) / 2 / MM)
                place(rule, verdict, net, cname, cw, whom, why, m, sum(what[e][1] for e in spot), [t.GetWidth() / MM for t in traces], traces)

        def overlaps(es, less, more):
            """Rule 5: the overlaps of a trace and a zone narrower than the class; the current of any pin counts, a zone is drawn to be wide."""
            for e in es:
                if isinstance(what[e][0], tuple):
                    both = all(any(draws[p][0] != 'small' for p in side) for side in (less, more))
                    place(5, 'fault' if both else 'right', net, cname, cw, says(less) + ' | ' + says(more), f'trace and zone overlap by {width[e]:.2f} mm', what[e][0][1], 0.0, [width[e]])

        def by_room(es, whom, why):
            """Narrow pieces of a main path: a fault where there is room for the class's width."""
            for spot in spots([e for e in es if not isinstance(what[e][0], tuple)]):
                ways = {e: in_the_way(what[e][0], cw, clearance) for e in spot}
                free = sum(what[e][1] for e in spot if ways[e] is None)
                names = sorted({w for w in ways.values() if w}, key=lambda w: (not w.startswith('pad'), w))
                beside = ', '.join(names[:2]) + (' ...' if len(names) > 2 else '')
                room = {}  # how wide each piece could be where it lies
                for e in spot if why == 'a main path' and free < a.least else ():
                    lo, hi = width[e], cw
                    while hi - lo > 0.02:
                        mid = (lo + hi) / 2
                        lo, hi = (mid, hi) if in_the_way(what[e][0], mid, clearance) is None else (lo, mid)
                    room[e] = lo
                could = [e for e in room if room[e] >= a.wider * width[e]]
                if sum(what[e][1] for e in could) >= a.least:
                    tell(spot, 2, 'fault', whom, why + f', with room for {min(room[e] for e in could):.2f} beside ' + beside)
                elif free >= a.least:
                    tell(spot, 2, 'fault', whom, why + (f', {free:.1f} mm of it with room for the full width' if names else ', with room for the full width'))
                else:
                    tell(spot, 2, 'crowded' if any(not n.startswith('pad') for n in names) else 'tight', whom, why + ', no room beside ' + (beside or 'its end'))

        if loops:
            tell(loops, 1, 'right', 'a second way round', 'a way of full width is there as well')
        for k, es in sorted(groups.items(), key=lambda x: str(x[0])):
            less, more = k
            overlaps(es, less, more)
            if is_main(less) and is_main(more):
                by_room(es, says(less) + ' | ' + says(more), 'a main path')
                continue
            pins = [p for p in less if draws[p][0] != 'small']
            if not pins:
                tell(es, 1, 'right', says(less), 'a branch to small parts')
                continue
            asked = min(cw, a.pad_share * mins[pins[0]])
            thin = [e for e in es if width[e] < asked - 1e-6]
            fine = [e for e in es if width[e] >= asked - 1e-6]
            if fine:
                tell(fine, 1, 'right', says(less), 'a branch to one pin, as wide as its pad')
            if thin:
                by_room(thin, says(less), f'a branch to one pin, but its pad is {mins[pins[0]]:.2f} mm')

        # 4: the only via between a zone and a main path
        for v in d['v']:
            vn = node[uid(v)]
            if vn not in planes:
                continue
            parts, seen = [], {vn}
            for o, _ in g.adj[vn]:
                if o not in seen:
                    s, todo = {o}, [o]
                    while todo:
                        for q, _ in g.adj[todo.pop()]:
                            if q not in s and q != vn:
                                s.add(q)
                                todo.append(q)
                    seen |= s
                    parts.append(side_pads(s))
            if len(parts) > 1:
                parts.sort(key=lambda p: (is_main(p), len(p)))
                need = math.ceil(cw / (math.pi * v.GetDrillValue() / MM))  # (vias side by side for the class's width)
                if is_main(parts[-2]) and is_main(parts[-1]) and (need > 1 or any(draws[p][0] == 'series' for p in parts[-2])):
                    place(4, 'fault', net, cname, cw, says(parts[-2]) + ' | ' + says(parts[-1]), f'one via (drill {v.GetDrillValue() / MM:.2f}) between a plane and a main path', xy(v.GetPosition()))

    order = {'fault': 0, 'crowded': 1, 'tight': 2, 'right': 3}
    found.sort(key=lambda f: (order[f['verdict']], f['net'], f['rule'], -f['length'], f['at']))
    for f in found:
        if a.all or order[f['verdict']] < 2:
            size = (f"{f['length']:.1f} mm at {'/'.join('%g' % w for w in f['widths'])} of {f['class_width']:g}, " if f['length'] else '')
            print(f"{f['verdict'].upper():8} rule {f['rule']}  {f['net']}  ({f['at'][0]:.2f}, {f['at'][1]:.2f})  {size}{f['why']}: {f['what']}")
    print(', '.join(f"{v} {sum(1 for f in found if f['verdict'] == v)} ({sum(f['length'] for f in found if f['verdict'] == v):.1f} mm)" for v in order))
    if a.json:
        with open(a.json, 'w') as out:
            json.dump(found, out, indent=1)
    sys.exit(1 if any(f['verdict'] == 'fault' for f in found) else 0)


def pair_places(net, other, by_net, cname, cls, least, in_the_way, place, xy):
    """Rule 6, for one trace of a pair: narrow with room for the class's width and gap, or narrow where the other is not."""
    cw, clearance, gap = cls
    ways, uneven = {}, []
    narrow = [t for t in by_net[net]['t'] if t.GetWidth() / MM < cw * 0.95]
    for t in narrow:
        s, e, w = xy(t.GetStart()), xy(t.GetEnd()), t.GetWidth() / MM
        near = [(seg_seg(s, e, xy(m.GetStart()), xy(m.GetEnd())), m) for m in by_net[other]['t'] if m.GetLayer() == t.GetLayer()]
        near = [(dist, m) for dist, m in near if dist < 3 * cw]
        if near and all(m.GetWidth() / MM >= cw * 0.95 for _, m in near):
            uneven.append(t)
        # beside the other trace, a wider pair with its gap moves this one outward as well
        here = min((dist - w / 2 - m.GetWidth() / MM / 2 for dist, m in near), default=gap)
        ways[id(t)] = in_the_way(t, cw + (cw - w) + max(0.0, gap - max(here, 0.0)), clearance, (other,))

    def tell(ts, verdict, why):
        long = max(ts, key=lambda t: t.GetLength())
        m = ((long.GetStart().x + long.GetEnd().x) / 2 / MM, (long.GetStart().y + long.GetEnd().y) / 2 / MM)
        place(6, verdict, net, cname, cw, 'with ' + other, why, m, sum(t.GetLength() for t in ts) / MM, [t.GetWidth() / MM for t in ts], ts)

    spots = []
    for t in narrow:
        pts = [xy(t.GetStart()), xy(t.GetEnd())]
        close = [o for o in spots if any(math.dist(q, r) < 1.0 for q in pts for r in o[1])]
        spots = [o for o in spots if o not in close] + [([t] + [x for o in close for x in o[0]], pts + [q for o in close for q in o[1]])]
    for ts, _ in spots:
        free = sum(t.GetLength() for t in ts if ways[id(t)] is None) / MM
        names = sorted({ways[id(t)] for t in ts if ways[id(t)]}, key=lambda w: (not w.startswith('pad'), w))
        if free >= least:
            tell(ts, 'fault', f'a pair narrow, {free:.1f} mm of it with room for the full width')
        else:
            tell(ts, 'crowded' if any(not n.startswith('pad') for n in names) else 'tight', 'a pair narrow, no room beside ' + ', '.join(names[:2]))
    if sum(t.GetLength() for t in uneven) / MM >= least:
        tell(uneven, 'fault', 'narrow where the other trace is not')


if __name__ == '__main__':
    main()
