# thermals.py board.kicad_pcb: for every pad that lies in a filled zone of its own net, per pad shape and kind:
# how many the fill touches (joined by KiCad's fill on that layer) and how many it does not; lists the latter with -v
import pcbnew, sys, collections
from shapely.geometry import Polygon, Point
from shapely.ops import unary_union
b = pcbnew.LoadBoard(sys.argv[1]); verbose = '-v' in sys.argv
SH = {pcbnew.PAD_SHAPE_CIRCLE: 'circle', pcbnew.PAD_SHAPE_OVAL: 'oval', pcbnew.PAD_SHAPE_RECT: 'rect', pcbnew.PAD_SHAPE_ROUNDRECT: 'roundrect'}
def poly(sp):
    out = []
    for i in range(sp.OutlineCount()):
        o = sp.Outline(i); ext = [(o.CPoint(k).x / 1e6, o.CPoint(k).y / 1e6) for k in range(o.PointCount())]
        holes = [[(sp.Hole(i, h).CPoint(k).x / 1e6, sp.Hole(i, h).CPoint(k).y / 1e6) for k in range(sp.Hole(i, h).PointCount())] for h in range(sp.HoleCount(i))]
        if len(ext) >= 3:
            pg = Polygon(ext, holes); out.append(pg if pg.is_valid else pg.buffer(0))
    return unary_union(out) if out else None
count = collections.Counter(); listed = []
for z in b.Zones():
    if z.GetIsRuleArea() or not z.GetNetname(): continue
    for l in z.GetLayerSet().Seq():
        fill = poly(z.GetFilledPolysList(l)); outline = poly(z.Outline())
        if fill is None or outline is None: continue
        for f in b.GetFootprints():
            for p in f.Pads():
                if p.GetNetname() != z.GetNetname() or not p.IsOnLayer(l): continue
                q = p.GetPosition()
                if not outline.contains(Point(q.x / 1e6, q.y / 1e6)): continue
                sp = pcbnew.SHAPE_POLY_SET(); p.TransformShapeToPolygon(sp, l, 0, 5000, pcbnew.ERROR_INSIDE)
                shape = poly(sp)
                sz = p.GetSize(l); longer = abs(sz.x - sz.y) > 0.02e6
                kind = ('through' if p.GetAttribute() == pcbnew.PAD_ATTRIB_PTH else 'surface') + ' ' + SH.get(p.GetShape(l), str(p.GetShape(l))) + (' longer one way' if longer else ' as wide as long')
                joined = shape is not None and fill.intersects(shape)
                count[(kind, joined)] += 1
                if not joined: listed.append('%s-%s %s on %s (%s)' % (f.GetReference(), p.GetNumber(), p.GetNetname(), b.GetLayerName(l), kind))
kinds = sorted({k for k, _ in count})
for k in kinds:
    print('%-40s joined by the fill %4d, not joined %4d' % (k, count[(k, True)], count[(k, False)]))
if verbose:
    for s in listed: print('  not joined:', s)
