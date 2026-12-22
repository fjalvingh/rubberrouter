# kspokes.py BOARD.kicad_pcb : KiCad's spoke count (as its zone-connection check counts it, re-done here) for every pad
# of a zone's net on each layer of that zone: crossings of the pad's outline with the fill's outline, halved; then
# tracks of the net on the layer with one end in the pad and the other in the fill. Prints name, net, layer, crossings/2,
# tracks, angle, shape, x, y (router's y: -KiCad's).
import sys, pcbnew
from shapely.geometry import Polygon, LineString, Point, MultiPoint
from shapely.ops import unary_union
b = pcbnew.LoadBoard(sys.argv[1])
def mm(v): return v / 1e6
def rings(ps):
    out = []
    for i in range(ps.OutlineCount()):
        o = ps.Outline(i)
        out.append([(mm(o.CPoint(j).x), mm(o.CPoint(j).y)) for j in range(o.PointCount())])
        for h in range(ps.HoleCount(i)):
            hh = ps.Hole(i, h)
            out.append([(mm(hh.CPoint(j).x), mm(hh.CPoint(j).y)) for j in range(hh.PointCount())])
    return out
tracks = [t for t in b.GetTracks() if t.GetClass() == 'PCB_TRACK']
for z in b.Zones():
    if z.GetIsRuleArea(): continue
    net = z.GetNetname()
    for lid in z.GetLayerSet().Seq():
        fill = z.GetFilledPolysList(lid)
        if fill.OutlineCount() == 0: continue
        fr = [LineString(r + [r[0]]) for r in rings(fill) if len(r) >= 3]
        fpoly = unary_union([Polygon(r) for r in rings(fill) if len(r) >= 3])  # (fractured: the outlines hold the holes)
        lname = b.GetLayerName(lid)
        for f in b.GetFootprints():
            for p in f.Pads():
                if p.GetNetname() != net or not p.IsOnLayer(lid): continue
                if not z.GetBoundingBox().Intersects(p.GetBoundingBox()): continue
                ps = pcbnew.SHAPE_POLY_SET()
                p.TransformShapeToPolygon(ps, lid, 0, pcbnew.FromMM(0.005), pcbnew.ERROR_INSIDE)
                if ps.OutlineCount() == 0: continue
                o = ps.Outline(0); pr = [(mm(o.CPoint(j).x), mm(o.CPoint(j).y)) for j in range(o.PointCount())]
                pl = LineString(pr + [pr[0]])
                if not pl.intersects(fpoly) and not Polygon(pr).intersects(fpoly): continue
                pts = []
                for r in fr:
                    x = pl.intersection(r)
                    if x.is_empty: continue
                    for g in getattr(x, 'geoms', [x]):
                        if g.geom_type == 'Point': pts.append((g.x, g.y))
                        elif g.geom_type == 'LineString': pts += list(g.coords)[:1]
                uniq = []
                for q in pts:
                    if all(abs(q[0]-u[0]) > 0.01 or abs(q[1]-u[1]) > 0.01 for u in uniq): uniq.append(q)
                sp = len(uniq) // 2
                tr = 0
                ppoly = Polygon(pr)
                for t in tracks:
                    if t.GetLayer() != lid or t.GetNetname() != net: continue
                    s = Point(mm(t.GetStart().x), mm(t.GetStart().y)); e = Point(mm(t.GetEnd().x), mm(t.GetEnd().y))
                    if (ppoly.covers(s) and fpoly.covers(e)) or (ppoly.covers(e) and fpoly.covers(s)): tr += 1
                c = p.GetPosition()
                print(f"{f.GetReference()}-{p.GetNumber()}\t{net}\t{lname}\t{sp}\t{tr}\t{p.GetThermalSpokeAngleDegrees():.0f}\t{p.GetShape()}\t{mm(c.x):.3f}\t{-mm(c.y):.3f}")
