#!/usr/bin/env python3
# The tables of the comparison with Freerouting, from what tools/compare.sh left in OUTDIR.
# usage: compare_table.py OUTDIR [--json FILE] [BOARD...]      measures (eight boards' results at a time) and prints one table of everything
#        compare_table.py --page FILE.json [FILE.json...]     the tables of docs/comparison/, from such files; a board in a later file replaces the earlier
#
# Everything is measured on the board as KiCad has it with the session imported, the same way for both programs:
#   open     pad-to-pad connections still open, zones filled (tools/conn.py's census), of all the board needs; of those
#            in brackets the ones on nets without a zone: a program that takes a pad inside a pour's outline as joined
#            leaves connections open where the fill turns out to be in islands
#   errors   what KiCad's design rules check finds that it does not find on the bare board: every error, and copper that
#            breaks a rule also where the project calls that a warning; a starved thermal apart, as "starved"
#   vias, length   all of the board's; "alike": only over the nets that both programs complete and that have no
#            zone (a net with a pour can be joined by the pour or by traces, and a net left open has no length to compare)
#   time, cpu, memory   from /usr/bin/time
#   failed   the program ended with an error and left no session; (stopped): Freerouting ended by a time limit, its own of twelve
#            hours or compare.sh's FRLIMIT, and wrote the session it had; "-": not run on that board, or not done yet
import collections, concurrent.futures, json, multiprocessing, os, re, subprocess, sys
args = sys.argv[1:]; dump = None


def hms(s): return f'{s:.0f} s' if s < 100 else f'{s / 60:.0f} min' if s < 5400 else f'{s / 3600:.1f} h'


def page(files):
    d = {}
    for f in files: d.update(json.load(open(f)))
    pad = lambda *c: print('| ' + ' | '.join(str(x) for x in c) + ' |')
    err = lambda r: ', '.join(f'{c}{" or more" if t in r["capped"] else ""} {t.replace("_", " ")}' for t, c in sorted(r['errors'].items()))
    opened = lambda r: f"{r['open']}" + (f" ({r['openSignal']})" if r['open'] else '')
    order = sorted(d, key=lambda n: d[n]['rr']['needed'])
    # (a program that was not run on a board, or is not done, gives "-"; one that left no session "failed")
    cell = lambda n, p, f: '-' if p not in d[n] else 'failed' if 'failed' in d[n][p] else f(d[n][p])
    took = lambda r: hms(r['wall']) + (' (stopped)' if r.get('stopped') else '')
    print('Open connections and time:\n')
    pad('Board', 'Layers', 'Connections', 'Open: rr', 'Open: Freerouting', 'Time: rr', 'Time: Freerouting'); pad('---', *['---:'] * 6)
    for n in order:
        a = d[n]['rr']
        pad(n, a['layers'], a['needed'], opened(a), cell(n, 'fr', opened), took(a), cell(n, 'fr', took))
    print('\nMemory:\n'); pad('Board', 'rr', 'Freerouting'); pad('---', '---:', '---:')
    for n in order: pad(n, *[cell(n, p, lambda r: f"{r['gb']:.1f} GB") for p in ('rr', 'fr')])
    print('\nErrors:\n'); pad('Board', 'rr', 'Freerouting', 'Freerouting at its defaults'); pad(*['---'] * 4)
    for n in order: pad(n, *[cell(n, p, lambda r: ', '.join(x for x in (err(r), f"{r['starved']} starved thermal" if r['starved'] else '') if x) or 'none') for p in ('rr', 'fr', 'frd')])
    print('\nLength and vias, alike nets:\n')
    pad('Board', 'Nets', 'Length: rr', 'Length: Freerouting', 'Vias: rr', 'Vias: Freerouting', 'All vias: rr', 'All vias: Freerouting'); pad('---', *['---:'] * 7)
    for n in order:
        a, c = d[n]['rr'], d[n].get('fr', {}); x, y = a.get('alike'), c.get('alike')
        if x: pad(n, x['nets'], f"{x['length']:.0f} mm", f"{y['length']:.0f} mm", x['vias'], y['vias'], a['vias'], c['vias'])
        else: pad(n, '-', '-', '-', '-', '-', a['vias'], cell(n, 'fr', lambda r: r['vias']))
    print('\nNarrower than the class width:\n'); pad('Board', 'rr', 'Freerouting'); pad('---', '---:', '---:')
    for n in order: pad(n, *[cell(n, p, lambda r: f"{r['narrow']:.0f} mm, {100 * r['narrow'] / r['length']:.0f} %") for p in ('rr', 'fr')])
    print('\nFreerouting at its defaults:\n'); pad('Board', 'Open', 'Vias', 'Length', 'Time'); pad('---', *['---:'] * 4)
    for n in order:
        if 'frd' in d[n] and 'failed' not in d[n]['frd']: r = d[n]['frd']; pad(n, opened(r), r['vias'], f"{r['length']:.0f} mm", took(r))
    for n in d:
        for p, r in d[n].items():
            if r['slept'] > 1: print(f'NOT VALID, the machine slept: {n} {p}')
            if 'failed' in r: print(f"failed: {n} {p}: {r['failed']}")
            elif r.get('stopped'): print(f"stopped by its time limit of {r['limit']}: {n} {p}")


if args and args[0] == '--page': page(args[1:]); sys.exit()
import pcbnew
if '--json' in args: i = args.index('--json'); dump = args[i + 1]; del args[i:i + 2]
out, names = args[0], args[1:]
here = os.path.dirname(os.path.realpath(__file__))
COPPER = {'clearance', 'hole_clearance', 'copper_edge_clearance', 'track_width', 'shorting_items', 'tracks_crossing', 'annular_width', 'drill_out_of_range'}
LIMIT = 199  # KiCad lists no more of a kind; a kind the bare board has that many of is not counted at all: which ones are new cannot be told
KEPT = re.compile('Track|Via|Arc')


def places(f):
    vs = [v for v in json.load(open(f))['violations'] if v['severity'] == 'error' or v['type'] in COPPER]
    full = {t for t, n in collections.Counter(v['type'] for v in vs).items() if n >= LIMIT}
    vs = [v for v in vs if v['type'] != 'solder_mask_bridge' or any(KEPT.match(i['description']) for i in v['items'])]
    return {(v['type'], tuple(sorted(i['uuid'] for i in v['items']))) for v in vs}, full


def seconds(s):
    t = 0.0
    for p in s.split(':'): t = 60 * t + float(p)
    return t


def measure(board, prog):
    d = f'{out}/{board}/{prog}'; k = f'{d}/kicad'; r = {}
    t = open(f'{d}/time.txt').read()
    get = lambda what: re.search(re.escape(what) + r'.*?: ([\d:.]+)\n', t).group(1)
    run = open(f'{d}/run.txt').read()
    m = re.search(r'slept: (\d+) s', run); r['slept'] = int(m.group(1)) if m else 0
    r['wall'] = seconds(re.search(r'Elapsed.*\): ([\d:.]+)\n', t).group(1))
    # (a run that ended with an error and left no session: Freerouting on a board it cannot take)
    m = re.search(r'^exit (\d+)', run, re.M)
    if m and m.group(1) != '0' and not os.path.exists(f'{d}/{board}.ses'):
        e = re.search(r'^(?:Exception in thread .*?|)(java\.\S+(?:Exception|Error)[^\n]*)', open(f'{d}/{board}.log', errors='replace').read(), re.M)
        r['failed'] = f"exit {m.group(1)} after {hms(r['wall'])}" + (f", {e.group(1)}" if e else ''); return r
    # (Freerouting stopped by a time limit, its own of twelve hours or the one given it, writes the session it has)
    if prog != 'rr':
        m = re.search(r'^time limit: (\S+)', run, re.M); r['limit'] = m.group(1) if m else '12:00:00'
        r['stopped'] = 'finished with state: TIMED_OUT' in open(f'{d}/{board}.log', errors='replace').read()
    r['cpu'] = float(get('User time (seconds)')) + float(get('System time (seconds)'))
    r['gb'] = int(get('Maximum resident set size (kbytes)')) / 1e6
    m = re.search(r'ratsnest (\d+) connections, (\d+) open', open(f'{k}/conn.txt').read())
    r['needed'], r['open'] = int(m.group(1)), int(m.group(2))
    cj = f'{d}/open.json'
    subprocess.run([sys.executable, f'{here}/conn.py', f'{k}/{board}.kicad_pcb', '--json', cj], check=True, capture_output=True)
    opened = json.load(open(cj)); r['openNets'] = sorted(opened)
    (routed, full), (bare, fullBare) = places(f'{k}/drc.json'), places(f'{out}/{board}/bare/drc.json')
    added = collections.Counter(t for t, _ in routed - bare if t not in fullBare)
    r['starved'] = added.pop('starved_thermal', 0); r['errors'] = dict(added); r['capped'] = sorted(full - fullBare); r['notCounted'] = sorted(fullBare)
    b = pcbnew.LoadBoard(f'{k}/{board}.kicad_pcb')
    r['layers'] = b.GetCopperLayerCount()
    # (a teardrop KiCad made on the designers' board is a zone too, and says nothing about a pour)
    zoned = {z.GetNetname() for z in b.Zones() if not z.GetIsRuleArea() and not z.IsTeardropArea()}
    nets = collections.defaultdict(lambda: [0.0, 0]); narrow = 0.0
    for x in b.GetTracks():
        n = nets[x.GetNetname()]
        if x.GetClass() == 'PCB_VIA': n[1] += 1
        else:
            n[0] += pcbnew.ToMM(x.GetLength())
            # (copper narrower than the net's class asks for: a neck at a pad, or a whole trace)
            if x.GetWidth() < x.GetNet().GetNetClassSlow().GetTrackWidth() - 1000: narrow += pcbnew.ToMM(x.GetLength())
    r['narrow'] = narrow
    r['nets'] = {n: v for n, v in nets.items()}
    r['zoned'] = sorted(zoned); r['openSignal'] = sum(len(g) - 1 for n, g in opened.items() if n not in zoned)
    r['length'] = sum(v[0] for v in nets.values()); r['vias'] = sum(v[1] for v in nets.values())
    p = subprocess.run([sys.executable, f'{here}/pairs.py', f'{k}/{board}.kicad_pcb'], capture_output=True, text=True).stdout.strip().splitlines()
    r['pairs'] = p[-1] if p else ''
    return r


names = names or sorted(n for n in os.listdir(out) if os.path.isdir(f'{out}/{n}'))
all_ = {}


def attempt(np):
    try: return measure(*np)
    except (OSError, AttributeError) as e: return f'{type(e).__name__}: {e}'


# (each in a process of its own: pcbnew holds one board at a time safely)
jobs = [(n, p) for n in names for p in ('rr', 'fr', 'frd') if p != 'frd' or os.path.isdir(f'{out}/{n}/frd')]
with concurrent.futures.ProcessPoolExecutor(8, multiprocessing.get_context('fork')) as ex: got = dict(zip(jobs, ex.map(attempt, jobs)))
for n in names:
    all_[n] = {}
    for p in ('rr', 'fr', 'frd'):
        r = got.get((n, p))
        if isinstance(r, dict): all_[n][p] = r
        elif r: print(f'{n} {p}: no result ({r})', file=sys.stderr)
    if 'rr' in all_[n] and 'fr' in all_[n] and 'failed' not in all_[n]['fr']:
        a, c = all_[n]['rr'], all_[n]['fr']
        both = (set(a['nets']) | set(c['nets'])) - set(a['openNets']) - set(c['openNets']) - set(a['zoned']) - set(c['zoned'])
        for r in (a, c):
            r['alike'] = {'nets': len(both), 'length': sum(r['nets'].get(x, (0, 0))[0] for x in both), 'vias': sum(r['nets'].get(x, (0, 0))[1] for x in both)}
who = {'rr': 'RubberRouter', 'fr': 'Freerouting', 'frd': 'Freerouting, defaults'}
print('| Board | | Open (signals) | Errors | Starved | Vias | Length, mm | Alike: nets, vias, mm | Time | CPU | Memory |\n|---|---|---|---|---|---|---|---|---|---|---|')
for n, d in all_.items():
    for p, r in d.items():
        if 'failed' in r: print(f"| {n} | {who[p]} | failed: {r['failed']} | | | | | | {hms(r['wall'])} | | |"); continue
        e = ', '.join(f'{c}{"+" if t in r["capped"] else ""} {t}' for t, c in sorted(r['errors'].items())) or '0'
        al = r.get('alike'); al = f"{al['nets']}, {al['vias']}, {al['length']:.0f}" if al else '-'
        print(f"| {n} ({r['layers']}) | {who[p]} | {r['open']} of {r['needed']} ({r['openSignal']}) | {e} | {r['starved']} | {r['vias']} | {r['length']:.0f} | {al} | {hms(r['wall'])}{' (stopped at its limit)' if r.get('stopped') else ''}{' NOT VALID, the machine slept' if r['slept'] > 1 else ''} | {hms(r['cpu'])} | {r['gb']:.1f} GB |")
print()
for n, d in all_.items():
    for p, r in d.items():
        if r.get('pairs') and 'no pair' not in r['pairs']: print(f'{n} {who[p]}: {r["pairs"]}')
if dump: json.dump(all_, open(dump, 'w'), indent=1)
