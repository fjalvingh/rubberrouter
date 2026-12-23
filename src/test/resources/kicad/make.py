"""Builds the fixtures of KicadFixturesTest with KiCad itself, and writes down what KiCad makes of them.

usage: python3 make.py [OUTDIR]     (a python3 with KiCad's pcbnew module; the files here were made by KiCad 10.0.9)

NAME.kicad_pcb, .kicad_pro, .dsn (and .kicad_dru) for: rules (a rule file with what fab-house files hold), offset
(holes with a drill offset), zonehole (a zone with a hole in its outline), areas (65 rule areas, each named by a
rule), arc (a locked trace that is an arc), join (a pad in its net's zone that is not to be joined by it). truth.json: what KiCad says of them, in mm, y up as the DSN has it. Original work, under the router's licence.
"""
import json, os, sys
import pcbnew as p

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.dirname(os.path.abspath(__file__))
V = p.VECTOR2I_MM
mm = p.ToMM
truth = {'kicad': p.GetBuildVersion()}


def board(w, h):
    b = p.CreateEmptyBoard()
    b.SetCopperLayerCount(2)
    s = p.PCB_SHAPE(b, p.SHAPE_T_RECT)
    s.SetStart(V(0, 0)); s.SetEnd(V(w, h)); s.SetLayer(p.Edge_Cuts); s.SetWidth(p.FromMM(0.1))
    b.Add(s)
    for n in ('A', 'B'):
        b.Add(p.NETINFO_ITEM(b, n))
    return b


def part(b, ref, x, y, pads, turn=0):
    """pads: (number, net, dx, dy, w, h, drill (w, h) or None, offset)"""
    f = p.FOOTPRINT(b)
    f.SetFPID(p.LIB_ID('fixture', ref)); f.SetReference(ref); f.Reference().SetVisible(False)
    for num, net, dx, dy, w, h, drill, off in pads:
        q = p.PAD(f)
        q.SetNumber(num); q.SetShape(p.PAD_SHAPE_RECT); q.SetSize(V(w, h)); q.SetPosition(V(dx, dy))
        if drill:
            q.SetAttribute(p.PAD_ATTRIB_PTH); q.SetLayerSet(p.PAD.PTHMask())
            q.SetDrillShape(p.PAD_DRILL_SHAPE_CIRCLE if drill[0] == drill[1] else p.PAD_DRILL_SHAPE_OBLONG)
            q.SetDrillSize(V(*drill)); q.SetOffset(V(*off))
        else:
            q.SetAttribute(p.PAD_ATTRIB_SMD); q.SetLayerSet(p.PAD.SMDMask())
        q.SetNet(b.FindNet(net))
        f.Add(q)
    b.Add(f)
    f.SetPosition(V(x, y)); f.SetOrientationDegrees(turn)
    return f


def area(b, name, x0, y0, x1, y1):
    z = p.ZONE(b)
    z.SetIsRuleArea(True); z.SetZoneName(name); z.SetLayerSet(p.LSET.AllCuMask(2))
    for f in (z.SetDoNotAllowTracks, z.SetDoNotAllowVias, z.SetDoNotAllowPads, z.SetDoNotAllowFootprints, z.SetDoNotAllowZoneFills):
        f(False)
    z.AddPolygon(p.VECTOR_VECTOR2I([V(x0, y0), V(x1, y0), V(x1, y1), V(x0, y1)]))
    b.Add(z)
    return z


def save(name, b, dru=None):
    f = os.path.join(OUT, name)
    p.SaveBoard(f + '.kicad_pcb', b)
    # (as tools/export_dsn.py: a rule area that forbids nothing would be written as a keepout)
    gone = [z for z in b.Zones() if z.GetIsRuleArea()]
    for z in gone:
        b.Remove(z)
    assert p.ExportSpecctraDSN(b, f + '.dsn')
    text = open(f + '.dsn').read().replace(os.path.abspath(f) + '.dsn', name + '.dsn').replace(f + '.dsn', name + '.dsn')
    assert os.path.expanduser('~') not in text  # (KiCad writes the file's whole path into it)
    open(f + '.dsn', 'w').write(text)
    if dru is not None:
        open(f + '.kicad_dru', 'w').write(dru)
    if os.path.exists(f + '.kicad_prl'):
        os.remove(f + '.kicad_prl')
    return gone


SMD = lambda n, net, x, y: (n, net, x, y, 1.0, 1.0, None, None)

b = board(20, 10)
part(b, 'J1', 2, 5, [SMD('1', 'A', 0, -2), SMD('2', 'B', 0, 2)])
part(b, 'J2', 18, 5, [SMD('1', 'A', 0, -2), SMD('2', 'B', 0, 2)])
save('rules', b, '''(version 1)
# understood
(rule "clearance" (condition "A.NetName == 'A'") (constraint clearance (min 0.3mm)))
(rule "width" (condition "A.NetName == 'B'") (constraint track_width (min 0.15mm) (opt 0.2mm) (max 0.25mm)))
# constraints fab-house files hold, which the router does not take
(rule "edge" (constraint edge_clearance (min 0.4mm)))
(rule "hole" (constraint hole_clearance (min 0.35mm)))
(rule "hole size" (constraint hole_size (min 0.3mm)))
(rule "ring" (constraint annular_width (min 0.15mm)))
(rule "via size" (constraint via_diameter (min 0.7mm)))
(rule "holes apart" (constraint hole_to_hole (min 0.5mm)))
(rule "physical" (constraint physical_clearance (min 0.6mm)))
(rule "no vias" (condition "A.NetName == 'A'") (constraint disallow via))
# conditions the router does not take
(rule "footprint" (condition "A.memberOfFootprint('J1')") (constraint clearance (min 0.9mm)))
(rule "wide traces" (condition "A.Width > 0.5mm") (constraint clearance (min 0.8mm)))
# one it takes in part
(rule "both" (condition "A.NetName == 'B'") (constraint clearance (min 0.25mm)) (constraint via_diameter (min 0.7mm)))
''')

b = board(30, 20)
part(b, 'J1', 8, 5, [('1', 'A', 0, 0, 3.0, 1.5, (0.8, 0.8), (1.0, 0.0)), ('2', 'B', 0, 5, 3.0, 1.5, (0.8, 0.8), (0.0, 0.0))])
part(b, 'J2', 20, 5, [('1', 'A', 0, 0, 3.0, 1.5, (1.4, 0.8), (0.8, 0.3)), ('2', 'B', 0, 5, 3.0, 1.5, (0.8, 0.8), (0.0, 0.0))], 90)
truth['offset'] = {}
for f in b.GetFootprints():
    for q in f.Pads():
        h, c = q.GetEffectiveHoleShape().BBox().Centre(), q.GetEffectivePolygon(p.F_Cu).BBox().Centre()
        truth['offset'][f.GetReference() + '-' + q.GetNumber()] = {
            'hole': [mm(h.x), -mm(h.y)], 'copper': [mm(c.x), -mm(c.y)]}
save('offset', b)

b = board(20, 20)
part(b, 'J1', 2, 10, [SMD('1', 'A', 0, 0), SMD('2', 'B', 0, 5)])
part(b, 'J2', 18, 10, [SMD('1', 'A', 0, 0), SMD('2', 'B', 0, 5)])
z = p.ZONE(b)
z.SetLayer(p.F_Cu); z.SetNet(b.FindNet('A'))
chain = lambda q: p.SHAPE_LINE_CHAIN(p.VECTOR_VECTOR2I([V(*c) for c in q]), True)
outline = p.SHAPE_POLY_SET()
outline.AddOutline(chain([(1, 1), (19, 1), (19, 19), (1, 19)]))
outline.AddHole(chain([(7, 7), (13, 7), (13, 13), (7, 13)]))
z.SetOutline(outline); z.thisown = False
b.Add(z)
p.ZONE_FILLER(b).Fill(b.Zones())
fill = z.GetFilledPolysList(p.F_Cu)
truth['zonehole'] = {'fill_at_hole_centre': bool(fill.Collide(V(10, 10))), 'fill_beside_it': bool(fill.Collide(V(5, 5))),
                     'filled_mm2': fill.Area() / 1e12, 'zones': len(list(b.Zones()))}
save('zonehole', b)

b = board(70, 10)
part(b, 'J1', 2, 5, [SMD('1', 'A', 0, -2), SMD('2', 'B', 0, 2)])
part(b, 'J2', 68, 5, [SMD('1', 'A', 0, -2), SMD('2', 'B', 0, 2)])
for i in range(65):
    area(b, 'area%d' % i, 2.5 + i, 4, 3.3 + i, 6)
save('areas', b, '(version 1)\n' + ''.join(
    '(rule "in %d" (condition "A.insideArea(\'area%d\')") (constraint clearance (min 0.25mm)))\n' % (i, i) for i in range(65)))

b = board(20, 10)
part(b, 'J1', 2, 5, [SMD('1', 'A', 0, 0), SMD('2', 'B', 0, 3)])
part(b, 'J2', 18, 5, [SMD('1', 'A', 0, 0), SMD('2', 'B', 0, 3)])
a = p.PCB_ARC(b)
a.SetStart(V(6, 5)); a.SetMid(V(10, 2)); a.SetEnd(V(14, 5)); a.SetWidth(p.FromMM(0.3)); a.SetLayer(p.F_Cu)
a.SetNet(b.FindNet('A')); a.SetLocked(True)
b.Add(a)
s = a.GetEffectiveShape(p.F_Cu)
truth['arc'] = {'copper_at_its_middle': bool(s.Collide(V(10, 2))), 'copper_at_the_chord': bool(s.Collide(V(10, 5)))}
save('arc', b)

b = board(20, 20)
part(b, 'J1', 2, 10, [SMD('1', 'A', 0, 0), SMD('2', 'A', 0, 5)])
f = part(b, 'J2', 18, 10, [SMD('1', 'A', 0, 0)])
f.FindPadByNumber('1').SetLocalZoneConnection(p.ZONE_CONNECTION_NONE)
z = p.ZONE(b)
z.SetLayer(p.F_Cu); z.SetNet(b.FindNet('A'))
z.AddPolygon(p.VECTOR_VECTOR2I([V(1, 1), V(19, 1), V(19, 19), V(1, 19)]))
b.Add(z)
p.ZONE_FILLER(b).Fill(b.Zones())
b.BuildConnectivity()
truth['join'] = {'open': b.GetConnectivity().GetUnconnectedCount(False)}
save('join', b)
json.dump(truth, open(os.path.join(OUT, 'truth.json'), 'w'), indent=1)
