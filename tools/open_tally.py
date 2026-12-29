#!/usr/bin/env python3
"""Which connections stay open, over the raced variants of one or more results of bench.DumpRoute (T96).

usage: open_tally.py [--top N] RESULT.json... [-- RESULT.json...]

With two sets, parted by --, both are counted side by side: what the second leaves open less or more often than the first.
A connection is told by its net and its two pads (a via's number changes from run to run, so an end at a via is "via").
"""
import collections
import json
import re
import sys


def name(o):
    ends = sorted("via" if re.fullmatch(r"(via)?\d+", o[k]) or o[k] == "" else o[k].rstrip(">") for k in ("src", "dst"))
    return f"{o['net']}  {ends[0]} - {ends[1]}"


def read(files):
    count, rules, variants, total = collections.Counter(), collections.defaultdict(collections.Counter), 0, 0
    for f in files:
        race = json.load(open(f))["stats"]["race"]
        if race and "left" not in race[0]:
            sys.exit(f"{f}: made before the variants' open connections were written (T96)")
        for v in race:
            variants += 1
            total += len(v["left"])
            for n in {name(o) for o in v["left"]}:
                count[n] += 1
            for o in v["left"]:
                if "broke" in o:
                    rules[name(o)][f"{o['broke']} {o['has']:.4f} for {o['asked']:.4g}"] += 1
    return count, rules, variants, total


def main():
    args, top = sys.argv[1:], 30
    if args[:1] == ["--top"]:
        top, args = int(args[1]), args[2:]
    if not args:
        sys.exit(__doc__)
    cut = args.index("--") if "--" in args else len(args)
    a = read(args[:cut])
    print(f"{a[3]} open over {a[2]} variants, {len(a[0])} different connections")
    if cut == len(args):
        for n, c in sorted(a[0].items(), key=lambda q: (-q[1], q[0]))[:top]:
            rule = a[1][n].most_common(1)
            print(f"{100 * c / a[2]:4.0f} %  {n}" + (f"   ({rule[0][1]} times {rule[0][0]})" if rule else ""))
        return
    b = read(args[cut + 1:])
    print(f"{b[3]} open over {b[2]} variants, {len(b[0])} different connections (the second set)")
    share = {n: (a[0][n] / a[2], b[0][n] / b[2]) for n in set(a[0]) | set(b[0])}
    for n, (x, y) in sorted(share.items(), key=lambda q: (-abs(q[1][1] - q[1][0]), q[0]))[:top]:
        print(f"{100 * x:4.0f} % {100 * y:4.0f} %  {100 * (y - x):+4.0f}  {n}")


main()
