# placement_picture.py BEFORE.kicad_pcb AFTER.kicad_pcb BEFORE.svg AFTER.svg
#
# The two pictures of docs/using/placing/: a board with its parts lying beside it, and the same board after the
# placing. The board is green, the ground the site's dark page (README.md, "The colours"). The parts that lie outside
# the outline in BEFORE have an orange edge in both pictures, so that they can be followed; the others a grey one.
# Drawn from the board files by KiCad's own Python (pcbnew), which are read only; the top side only.
import sys, math, pcbnew
from xml.sax.saxutils import escape

PAGE, TEXT = '#201c17', '#e2dbd0'
GREEN, EDGE = '#17693b', '#8fd0a5'          # the solder mask, the board's edge
COPPER, HOLE = '#e0b44c', '#201c17'
BODY, FIXED, MOVED = '#26292b', '#a9adaf', '#ff9260'
U = 1e-4                                    # nm to the picture's unit of 0.01 mm

def num(v): return str(round(v * U))
def ring(c): return 'M' + 'L'.join(num(c.CPoint(i).x) + ' ' + num(c.CPoint(i).y) for i in range(c.PointCount())) + 'z'
def path(ps):
    return ''.join(ring(ps.Outline(i)) + ''.join(ring(ps.Hole(i, h)) for h in range(ps.HoleCount(i)))
                   for i in range(ps.OutlineCount()))

def outline(board):
    ps = pcbnew.SHAPE_POLY_SET()
    if not board.GetBoardPolygonOutlines(ps, False): sys.exit('no closed outline')
    return ps

def body(f):
    """The part's body: the hull of what is drawn on the fabrication layer, texts left out."""
    pts = []
    for g in f.GraphicalItems():
        if g.GetLayer() != pcbnew.F_Fab or not isinstance(g, pcbnew.PCB_SHAPE): continue
        ps = pcbnew.SHAPE_POLY_SET()
        g.TransformShapeToPolygon(ps, pcbnew.F_Fab, 0, 10000, pcbnew.ERROR_INSIDE)
        for i in range(ps.OutlineCount()):
            c = ps.Outline(i); pts += [(c.CPoint(k).x, c.CPoint(k).y) for k in range(c.PointCount())]
    pts = sorted(set(pts))
    if len(pts) < 3: return []
    def half(ps):
        h = []
        for p in ps:
            while len(h) > 1 and (h[-1][0]-h[-2][0])*(p[1]-h[-2][1]) - (h[-1][1]-h[-2][1])*(p[0]-h[-2][0]) <= 0: h.pop()
            h.append(p)
        return h[:-1]
    return half(pts) + half(pts[::-1])

def draw(board, moved, out, head):
    edge = outline(board); b = edge.BBox()
    x0, y0, x1, y1 = b.GetLeft(), b.GetTop(), b.GetRight(), b.GetBottom()
    bx0, bx1 = x0, x1
    s = [f"<path fill='{GREEN}' stroke='{EDGE}' stroke-width='35' fill-rule='evenodd' d='{path(edge)}'/>"]
    pads, holes, bodies, names = [], [], {False: [], True: []}, []
    for f in board.GetFootprints():
        m = f.GetReference() in moved
        h = body(f)
        if h and f.Pads(): bodies[m].append('M' + 'L'.join(num(x) + ' ' + num(y) for x, y in h) + 'z')
        for p in f.Pads():
            if p.IsOnLayer(pcbnew.F_Cu) and p.GetAttribute() != pcbnew.PAD_ATTRIB_NPTH:
                pads.append(path(p.GetEffectivePolygon(pcbnew.F_Cu, pcbnew.ERROR_INSIDE)))
            if p.GetDrillSize().x:
                holes.append(f"<circle cx='{num(p.GetPosition().x)}' cy='{num(p.GetPosition().y)}' r='{num(p.GetDrillSize().x / 2)}'/>")
        r = f.GetBoundingBox(False)
        if m:
            x0, y0 = min(x0, r.GetLeft()), min(y0, r.GetTop()); x1, y1 = max(x1, r.GetRight()), max(y1, r.GetBottom())
        if h and f.Pads():
            hx, hy = [p[0] for p in h], [p[1] for p in h]
            w, t = max(hx) - min(hx), max(hy) - min(hy)
            ref, turn = f.GetReference(), t > w
            size = min(max(w, t) / (0.68 * len(ref)), min(w, t) * 0.6, 2.4e6)
            if size >= 0.9e6:                # (smaller could not be read)
                cx, cy = (max(hx) + min(hx)) / 2, (max(hy) + min(hy)) / 2
                if any(q.GetDrillSize().x for q in f.Pads()):     # (a pin header: beside its pins, not on them)
                    size = 2.4e6
                    if turn: cx = max(hx) + size * 0.75
                    else: cy = max(hy) + size * 0.75
                rot = f" transform='rotate(-90 {num(cx)} {num(cy)})'" if turn else ''
                names.append(f"<text x='{num(cx)}' y='{num(cy + size * 0.36)}' font-size='{num(size)}'{rot}>{escape(ref)}</text>")
    for m in (False, True):
        s.append(f"<path fill='{BODY}' stroke='{MOVED if m else FIXED}' stroke-width='{28 if m else 18}' d='{''.join(bodies[m])}'/>")
    s.append(f"<path fill='{COPPER}' d='{''.join(pads)}'/>")
    s.append(f"<g fill='{HOLE}'>{''.join(holes)}</g>")
    s.append(f"<g fill='#ffffff' stroke='{BODY}' stroke-width='40' stroke-linejoin='round' paint-order='stroke' text-anchor='middle'>{''.join(names)}</g>")
    # the headings above, in a size that is the same on the page whatever the picture's width
    pad = 2.5e6
    size = (x1 - x0 + 2 * pad) / 48
    top = y0 - 1.9 * size
    beside = [f.GetBoundingBox(False).GetLeft() for f in board.GetFootprints() if f.GetReference() in moved]
    for x, t in zip((bx0, min(beside)), head):
        s.append(f"<text x='{num(x)}' y='{num(y0 - 0.75 * size)}' font-size='{num(size)}' fill='{TEXT}'>{escape(t)}</text>")
    vx, vy, vw, vh = x0 - pad, top - 0.3 * size, x1 - x0 + 2 * pad, y1 + pad - top + 0.3 * size
    with open(out, 'w') as o:
        o.write(f"<svg xmlns='http://www.w3.org/2000/svg' width='1400' height='{round(1400 * vh / vw)}' "
                f"viewBox='{num(vx)} {num(vy)} {num(vw)} {num(vh)}' font-family='sans-serif'>\n"
                f"<rect x='{num(vx - pad)}' y='{num(vy - pad)}' width='{num(vw + 2 * pad)}' height='{num(vh + 2 * pad)}' fill='{PAGE}'/>\n" + '\n'.join(s) + '\n</svg>\n')

before, after = pcbnew.LoadBoard(sys.argv[1]), pcbnew.LoadBoard(sys.argv[2])
box = outline(before).BBox()
moved = {f.GetReference() for f in before.GetFootprints() if f.Pads() and not box.Intersects(f.GetBoundingBox(False))}
print(len(moved), 'parts beside the board')
draw(before, moved, sys.argv[3], ('The board, with its connectors', f'The {len(moved)} parts still to place'))
draw(after, moved, sys.argv[4], (f'The same board, the {len(moved)} parts placed',))
