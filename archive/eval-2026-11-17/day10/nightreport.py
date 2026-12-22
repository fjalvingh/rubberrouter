#!/usr/bin/env python3
"""nightreport.py RUN... (2026-12-10): one table for runs of boards with locked pairs (fixed3.sh): routed, KiCad's
open connections in signal and plane nets, time, and what the board's kept pairs leave the rest (cli.PairBlock:
the other nets' straight lines crossing a kept pair, and of them on a layer of both ends), with the open nets
that cross a pair. PairBlock's output is kept per board in day10/pairblock/ (made when missing: about a minute,
3 GB).  python3 -I build/eval-2026-11-17/day10/nightreport.py mb-n10-h0 mb-n10-o0"""
import os, re, subprocess, sys
os.chdir('REPO')
E = 'build/eval-2026-11-17'; N = f'{E}/day10'
JAVA = os.path.expanduser('~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java')
PLANE = {'mainboard': {'GND', '+3V3', '+5V', '+1V0', 'BUS_5V', 'MGTAVTT'}, 'glasgow': {'GND', '+1V1', '+1V8', '+3V3', '-15V'}}

def block(dsn):
    key = dsn.replace(f'{N}/', '').replace('/', '_').replace('.dsn', '')
    out = f'{N}/pairblock/{key}.txt'
    if not os.path.exists(out):
        r = subprocess.run([JAVA, '-Xmx3g', '-XX:+HeapDumpOnOutOfMemoryError', f'-XX:HeapDumpPath={N}/hd', '-cp', f'{N}/tools:{N}/rr-j2.jar',
                            'to.etc.rr.cli.PairBlock', dsn], capture_output=True, text=True)
        open(out, 'w').write(r.stdout + r.stderr)
    t = open(out).read()
    m = re.search(r'lines (\d+), crossing a pair (\d+), crossing it on a layer both ends are on (\d+)', t)
    crossing = {}
    for line in t.splitlines():
        c = re.match(r'\s+crosses: (\S+) -> (.*)', line)
        if c:
            crossing[c[1]] = c[2]
    return (m.groups() if m else ('?', '?', '?')), crossing

print(f"{'run':18} {'routed':>11} {'KiCad open':>10} {'signal':>6} {'plane':>5} {'time':>8}  {'crossing':>8} {'own layer':>9}")
notes = []
for run in sys.argv[1:]:
    d = f'{E}/{run}'
    try:
        dsn = open(f'{d}/props.txt').read().split()[0]
    except OSError:
        print(run, 'no props.txt'); continue
    board = 'glasgow' if 'glasgow' in dsn else 'mainboard'
    if not os.path.exists(f'{d}/fixed.end'):
        print(f'{run:18} running'); continue
    log = f'{d}/{"mainboard" if board == "mainboard" else board}.log'
    routed = '?'
    if os.path.exists(log):
        m = re.search(r'(\d+)/(\d+) (connections )?routed', open(log, errors='replace').read())
        routed = f'{m[1]}/{m[2]}' if m else '?'
    tm = re.search(r'Elapsed .*: (\S+)', open(f'{d}/time.txt').read()) if os.path.exists(f'{d}/time.txt') else None
    total = sig = pl = '?'; opened = []
    try:
        lines = open(f'{d}/kicad/conn.txt', errors='replace').read().splitlines()
        total = re.search(r'(\d+) open', lines[0])[1]
        sig = pl = 0
        for line in lines[1:]:
            m = re.match(r'\s+(\S+)\s+(\d+)\s', line)
            if m:
                opened.append(m[1])
                if m[1] in PLANE[board]: pl += int(m[2])
                else: sig += int(m[2])
    except (OSError, TypeError):
        pass
    (lines_, cross, own), crossing = block(dsn)
    print(f"{run:18} {routed:>11} {total:>10} {sig:>6} {pl:>5} {tm[1] if tm else '?':>8}  {cross:>8} {own:>9}")
    hit = [f'{n} ({crossing[n]})' for n in opened if n in crossing]
    notes.append(f'{run}: {len(hit)} of {len(opened)} open nets cross a kept pair' + (': ' + '; '.join(hit) if hit else ''))
print('\n'.join(notes))
