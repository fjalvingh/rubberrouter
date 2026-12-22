#!/usr/bin/env python3
"""kiopen.py RUN... (2026-12-10): KiCad's open connections of a mainboard run, the plane nets apart from the rest
(kicad/conn.txt of tools/kicad_check.sh).  python3 -I build/eval-2026-11-17/day9/kiopen.py mb-n9-l1"""
import re, sys
E = 'build/eval-2026-11-17'
PLANE = {'GND', '+3V3', '+5V', '+1V0', 'BUS_5V', 'MGTAVTT'}
for n in sys.argv[1:]:
    try:
        t = open(f'{E}/{n}/kicad/conn.txt', errors='replace').read().splitlines()
    except OSError:
        print(n, 'missing'); continue
    sig = pl = sn = pn = 0
    for line in t[1:]:
        m = re.match(r'\s+(\S+)\s+(\d+)\s', line)
        if not m:
            continue
        if m[1] in PLANE:
            pl += int(m[2]); pn += 1
        else:
            sig += int(m[2]); sn += 1
    print(f'{n}: {t[0].strip()}; signal nets {sig} open in {sn} nets, plane nets {pl} open in {pn} nets')
