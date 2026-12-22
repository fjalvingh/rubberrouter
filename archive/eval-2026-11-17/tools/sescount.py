# sescount.py SES... : the tracks a session makes: the pieces of its paths, its arcs, and how many of the paths' pieces are teardrops' is not told
# (a teardrop is paths of two points); T40 (2026-12-19).
import re, sys
for f in sys.argv[1:]:
    s = open(f).read(); seg = arcs = two = 0
    for m in re.finditer(r'\(wire \((path|qarc) \S+ \d+ ([-\d ]+)\)\)', s):
        if m.group(1) == 'qarc': arcs += 1
        else:
            n = len(m.group(2).split()) // 2 - 1; seg += n; two += n == 1
    print('%s: %d straight tracks (%d in paths of one piece), %d arcs, %d in all' % (f, seg, two, arcs, seg + arcs))
