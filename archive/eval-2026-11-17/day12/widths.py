import re, sys, collections
# per net: length (mm) by width (mm) of the SES wires; the narrow ones are the necks
for f in sys.argv[1:]:
    txt = open(f).read()
    out = collections.defaultdict(lambda: collections.Counter())
    for m in re.finditer(r'\(net "?([^"\s()]+)"?\s*((?:\s*\(wire.*?\)\)\s*)+)', txt, re.S):
        net = m.group(1)
        for w in re.finditer(r'\(path (\S+) (\d+) ([-\d\s]+)\)', m.group(2)):
            width = int(w.group(2)) / 10000.0
            pts = list(map(int, w.group(3).split()))
            L = sum(((pts[i+2]-pts[i])**2 + (pts[i+3]-pts[i+1])**2) ** 0.5 for i in range(0, len(pts)-2, 2)) / 10000.0
            out[net][round(width, 3)] += L
    print("==", f)
    for net in sorted(out):
        if any(w < 0.15 for w in out[net]):
            print("  %-28s %s" % (net, ", ".join("%.3f: %.1f mm" % (w, l) for w, l in sorted(out[net].items()))))
