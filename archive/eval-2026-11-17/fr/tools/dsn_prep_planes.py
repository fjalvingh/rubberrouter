# Export a board for Freerouting (2.x, headless) so that it routes only what
# is still open and cannot damage what is already laid.
# usage: dsn_prep.py board.kicad_pcb board.dsn [--protect-only earlier.kicad_pcb]
#
# KiCad's Specctra export gets the planes right - inner plane layers go out
# as (type power) layers with their zones as (plane ...) - so Freerouting will
# not route there. What it gets wrong, fixed here:
#   - every existing wire and via goes out as (type route), which Freerouting
#     may rip up: pairs, BGA escape, supply trees, stitching, power section.
#     All become (type protect);
#   - every rule area goes out as a keepout, including the ones that only
#     scope a clearance rule in the .kicad_dru (an escape area, pair neck-
#     down areas). As keepouts they would wall off escape stubs and fine-
#     pitch pins. Only the areas that forbid tracks or vias stay.
# The rule areas are recognised by their outlines, taken from the board.
#
# Two clearances the export does not carry, added as keepouts (found by DRC
# after a first run): NPTH holes' own pad clearance (e.g. 1.7 mm round a
# module's standoff holes), and the class clearance of pads whose net is out
# of the network (below) - such a pad goes out as a netless pin, kept only
# at the Default clearance, where e.g. a Power pad wants more.
#
# --protect-only: protect only the tracks and vias that are also in the
# given earlier board, so that a follow-up run may rework Freerouting's own
# copper from the run before.
import pcbnew,re,sys,os
sys.path.insert(0,'/home/USER/.claude/skills/kicad-routing/scripts')
from kicad_common import class_clearances
mm=pcbnew.ToMM
bin_,dsn=sys.argv[1:3]
EARLIER=sys.argv[4] if len(sys.argv)>4 and sys.argv[3]=='--protect-only' else None
b=pcbnew.LoadBoard(bin_)
# the net classes are in the .kicad_pro next to the board; without it every
# net loads as Default and the pad keepouts below come out empty
CLR=class_clearances(bin_); DEF=CLR.get('Default',0.2)
assert pcbnew.ExportSpecctraDSN(b,dsn),'export failed'
s=open(dsn).read()
def key(z):
    o=z.Outline().Outline(0)
    return frozenset((round(mm(o.CPoint(i).x)*1000),round(-mm(o.CPoint(i).y)*1000)) for i in range(o.PointCount()))
SCOPE=[z for z in b.Zones() if z.GetIsRuleArea() and not z.GetDoNotAllowTracks() and not z.GetDoNotAllowVias()]
scope={key(z) for z in SCOPE}; hit=set()
names=sorted(z.GetZoneName() for z in b.Zones() if z.GetIsRuleArea() and not z.GetDoNotAllowTracks() and not z.GetDoNotAllowVias())
drop=0
def ko(m):
    global drop
    nums=[float(v) for v in m.group(2).split()]
    pts=frozenset((round(nums[i]),round(nums[i+1])) for i in range(0,len(nums)-1,2))   # the DSN repeats the first point
    if pts in scope: drop+=1; hit.add(pts); return ''
    return m.group(0)
s=re.sub(r'    \(keepout "" \(polygon (\S+) 0 ([-\d. \n]+?)\)\)\n',ko,s)
# Freerouting gets only the nets that still need work. It does not count a
# via into an inner plane as a connection ("Pin on net 'GND' (connected:
# 1/1829)") and sets out to join all ground items with tracks; and it
# takes finished differential pairs for unfinished when their neck-downs end
# inside the pads. So every plane net, and every net whose pads KiCad's
# connectivity already joins, goes out of the network and the classes, and
# its copper goes into the structure as keepouts - paths and circles on
# F.Cu/B.Cu, widened by the net class's clearance beyond the Default
# class's, since a keepout is kept clear at the default. Their pads stay,
# as netless pins. Plane-net pads still open must be finished by hand.
INNER=[l for l in b.GetEnabledLayers().CuStack() if l not in (pcbnew.F_Cu,pcbnew.B_Cu)]
PLANES={z.GetNetname() for z in b.Zones() if not z.GetIsRuleArea() and any(z.IsOnLayer(l) for l in INNER)}
b.BuildConnectivity(); cn=b.GetConnectivity()
pads={}
for fp in b.GetFootprints():
    for p in fp.Pads():
        if p.GetNetname() and not p.GetNetname().startswith('unconnected-'): pads.setdefault(p.GetNetname(),[]).append(p)
DONE=set()
for n,ps in pads.items():
    if len(ps)<2: continue
    reach={x.m_Uuid.AsString() for x in cn.GetConnectedItems(ps[0])}|{ps[0].m_Uuid.AsString()}
    if all(p.m_Uuid.AsString() in reach for p in ps): DONE.add(n)
OUT=DONE   # (this variant leaves the plane nets in the network)
extra={n:max(0,round(2*(CLR.get(b.FindNet(n).GetNetClassName(),DEF)-DEF)*1000)) for n in OUT}
def dsn_name(n): return '"%s"'%n if re.search(r'[^A-Za-z0-9_+./]',n) else n   # KiCad quotes a name with '-' in it too
dropped=[]
for n in sorted(OUT):
    s,k=re.subn(r'    \(net %s\n      \(pins [^)]*\)\n    \)\n'%re.escape(dsn_name(n)),'',s,count=1)
    if k: dropped.append(n)
# class member lists: drop the names there too
def strip_classes(m):
    body=m.group(0)
    for n in OUT: body=re.sub(r'(?<=[ \n])%s(?=[ \n])'%re.escape(dsn_name(n)),'',body)
    return body
s=re.sub(r'    \(class [^(]*',strip_classes,s)
pass
head,wiring=s.split('  (wiring',1)
keep=[]; ko=[]; nk=0
for line in wiring.split('\n'):
    m=re.match(r'    \(wire \(path (\S+) (\d+) ([-\d. ]+)\)\(net ("[^"]*"|\S+?)\)',line)
    v=re.match(r'    \(via "Via\[0-3\]_(\d+):\d+_um"\s+(-?[\d.]+) (-?[\d.]+) \(net ("[^"]*"|\S+?)\)',line)
    net=(m or v).group(4).strip('"') if (m or v) else None
    if net in OUT:
        if m: ko.append('    (keepout "" (path %s %d %s))'%(m.group(1),int(m.group(2))+extra[net],m.group(3).strip()))
        else:
            for l in ('F.Cu','B.Cu'): ko.append('    (keepout "" (circle %s %d %s %s))'%(l,int(v.group(1))+extra[net],v.group(2),v.group(3)))
        nk+=1; continue
    keep.append(line)
wiring='\n'.join(keep)
import shapely
from shapely.geometry import Polygon
def dsn_poly(layer,g):
    xy=' '.join('%d %d'%(round(x*1000),round(-y*1000)) for x,y in g.exterior.coords)
    return '    (keepout "" (polygon %s 0 %s))'%(layer,xy)
nh=npad=0
for fp in b.GetFootprints():
    for p in fp.Pads():
        if p.GetAttribute()==pcbnew.PAD_ATTRIB_NPTH:
            d=mm(max(p.GetDrillSize().x,p.GetDrillSize().y)); c=max(mm(p.GetLocalClearance() or 0),0.2)
            x,y=mm(p.GetPosition().x),mm(p.GetPosition().y)
            for l in ('F.Cu','B.Cu'): ko.append('    (keepout "" (circle %s %d %d %d))'%(l,round((d+2*c)*1000),round(x*1000),round(-y*1000)))
            nh+=1; continue
        n=p.GetNetname()
        if n not in OUT or extra.get(n,0)<=0: continue
        for L,l in ((pcbnew.F_Cu,'F.Cu'),(pcbnew.B_Cu,'B.Cu')):
            if not p.IsOnLayer(L): continue
            ps=p.GetEffectivePolygon(L); o=ps.Outline(0)
            g=Polygon([(mm(o.CPoint(k).x),mm(o.CPoint(k).y)) for k in range(o.PointCount())]).buffer(extra[n]/2000,join_style=2)
            ko.append(dsn_poly(l,g)); npad+=1
print('keepouts for NPTH holes %d, for out-of-network pads with a wider class clearance %d'%(nh,npad))
i=head.index('\n    (via "Via[0-3]_')
head=head[:i]+'\n'+'\n'.join(ko)+head[i:]
print('nets out of the network: %d plane, %d complete (%d total); %d of their wires and vias became keepouts'%(len(PLANES),len(DONE-PLANES),len(dropped),nk))

if EARLIER:
    # protect only what is also in the earlier board: same net, layer, ends, width / position, size
    e=pcbnew.LoadBoard(EARLIER); old=set()
    for t in e.GetTracks():
        n=t.GetNetname()
        if t.GetClass()=='PCB_VIA': old.add(('v',n,round(mm(t.GetPosition().x)*1000),round(-mm(t.GetPosition().y)*1000)))
        else:
            a=(round(mm(t.GetStart().x)*1000),round(-mm(t.GetStart().y)*1000)); c=(round(mm(t.GetEnd().x)*1000),round(-mm(t.GetEnd().y)*1000))
            old.add(('w',n,t.GetLayerName(),frozenset([a,c]),round(mm(t.GetWidth())*1000)))
    out=[]; nr=0
    for line in wiring.split('\n'):
        m=re.match(r'    \(wire \(path (\S+) (\d+) (-?[\d.]+) (-?[\d.]+) (-?[\d.]+) (-?[\d.]+)\)\(net ("[^"]*"|\S+?)\)',line)
        v=re.match(r'    \(via "[^"]+"\s+(-?[\d.]+) (-?[\d.]+) \(net ("[^"]*"|\S+?)\)',line)
        if m: k=('w',m.group(7).strip('"'),m.group(1),frozenset([(round(float(m.group(3))),round(float(m.group(4)))),(round(float(m.group(5))),round(float(m.group(6))))]),int(m.group(2)))
        elif v: k=('v',v.group(3).strip('"'),round(float(v.group(1))),round(float(v.group(2))))
        else: k=None
        if k is not None and k in old: line=line.replace('(type route)','(type protect)'); nr+=1
        out.append(line)
    wiring='\n'.join(out)
else:
    nr=wiring.count('(type route)')
    wiring=wiring.replace('(type route)','(type protect)')
open(dsn,'w').write(head+'  (wiring'+wiring)
print('rule-scope keepouts dropped',drop,'(areas %s)'%', '.join(names))
print('wires and vias protected',nr)
# an area that scopes a copper rule must have been found and dropped; one that
# only forbids footprints (or pours) may not be exported as a keepout at all
miss=sorted({z.GetZoneName() for z in SCOPE if key(z) not in hit and not z.GetDoNotAllowFootprints()})
assert not miss,('rule-scope areas not found in the DSN - their keepouts would wall off copper',miss)
quiet=sorted({z.GetZoneName() for z in SCOPE if key(z) not in hit})
if quiet: print('footprint-only areas not in the DSN (fine):',', '.join(quiet))
