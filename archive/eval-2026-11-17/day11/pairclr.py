# pairclr.py drc.json nets.txt: KiCad's clearance errors of a subset run between a pair net's copper and
# copper of another net the run routed (the subset's own nets and the plane nets), by kind and the asked clearance
import json, sys, re, collections
d = json.load(open(sys.argv[1]))
keep = set(l.strip() for l in open(sys.argv[2]) if l.strip())
planes = {'+1V0', '+3V3', '+5V', 'BUS_5V', 'GND', 'MGTAVTT'}
pair = lambda n: re.search(r'(PCIE_(MPU_TX|FPGA_TX|REFCLK)|MPU_PCIE_(CLK|RX)|ETH_TRD\d)_[PN]$', n) is not None
c = collections.Counter(); tot = 0
for v in d['violations']:
    if v['type'] != 'clearance': continue
    its = []
    for i in v['items']:
        m = re.match(r'(\w+).*?\[([^\]]*)\]', i['description']); its.append((m.group(1), m.group(2)) if m else ('?', '?'))
    if len(its) != 2: continue
    (ka, na), (kb, nb) = its
    if not (pair(na) or pair(nb)): continue
    other = (kb, nb) if pair(na) else (ka, na)
    if other[0] == 'Pad' and other[1] not in keep and other[1] not in planes: continue  # (made netless in the subset)
    same = pair(na) and pair(nb) and na[:-2] == nb[:-2]
    m = re.search(r'clearance ([0-9.]+) mm', v['description'])
    c[('within the pair' if same else 'pair-' + other[0], m.group(1) if m else '?')] += 1; tot += 1
print('pair against routed copper:', tot, dict(c))
