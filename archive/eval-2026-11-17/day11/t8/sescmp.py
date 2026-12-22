#!/usr/bin/env python3
"""sescmp.py A.ses B.ses NETS: the wires and vias of the nets named in NETS (one a line) in two sessions, sorted;
says whether they are the same and how many differ."""
import re, sys
nets = set(open(sys.argv[3]).read().split())
def items(path):
    out = []; net = None
    for line in open(path, errors='replace'):
        m = re.match(r'\s*\(net "?([^"\)]+?)"?\s*$', line)
        if m: net = m[1]; continue
        if net in nets:
            s = line.strip()
            if s.startswith('(wire') or s.startswith('(via'):
                out.append(net + ' ' + s)
    return sorted(out)
a, b = items(sys.argv[1]), items(sys.argv[2])
print(f'{len(a)} and {len(b)} items of {len(nets)} nets: ' + ('the same' if a == b else f'{len(set(a) ^ set(b))} differ'))
