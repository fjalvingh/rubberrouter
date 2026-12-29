#!/usr/bin/env python3
"""usage: trial_read.py BASE TRIAL [--control DIR] [--planned N [--stop Z]] [SEED...]
A trial's runs against the baseline's (tools/trial.sh: BASE/mb-sN and TRIAL/mb-sN), read the way a trial is judged
(notes/decisions.md, 2026-12-28 and 2026-12-29): the difference in open connections of each raced variant, the same
seed and variant a pair, its mean over all pairs with the standard error. That mean decides. KiCad's count of the
result each run kept guards it and is not the measure (it is one variant of eight): no error, and a count more than
about 10 worse over five boards is looked into. The best variant of each seed and the spread among a run's variants
are printed to know, not to judge by.
A variant of the baseline that is another seed's over again (the same open, vias and copper at the same place in the
race: two seeds whose first selection came out the same) is counted once.
Processor time is compared with the baseline's only for whole runs; a run gone on from kept checkpoints is compared
with a control gone on the same way (--control DIR, for the seeds it has).
A trial ended at the first drawing (tools/trial.sh with UNTIL=drawn) is read there: each variant's open connections
as its first drawing has them, against the same stage line of the baseline's whole run. That is a screen, not a
verdict: over nine past trials read both ways (2026-12-29, 240 variant pairs) the mean difference at the drawing had
the whole runs' sign wherever either was beyond its noise, and was about that large or larger (the repairs take part of a
difference away); a single variant's difference there says little of its end (r = 0.45). So a "no" may be taken
from it, and a "yes" goes on to whole runs. KiCad has nothing to check on a drawing.
--planned N: the set is to have N seeds; while fewer have a result, a line says what the seeds still to come would
have to average for a "yes" (the final mean below minus two standard errors) and how far that is from the seeds so
far, in standard errors of the rest's mean. --stop Z: from the second seed on, if that is more than Z, the line says
that the rest cannot turn it and the exit code is 3 (tools/trial.sh with STOP=Z then ends the set). Only ever for a
"no": a "yes" that makes a default gets every seed. The variants of one seed are not independent draws, so the
reckoning understates how far a next seed can move the mean: Z on the careful side (4; over nine past sets that
ended five of the six that came to nothing after two seeds of five, and none of the three that came out better).
SEED...: default every seed TRIAL has a result of."""
import glob, json, os, re, sys

def dump(d):
    f = [s for s in sorted(glob.glob(d + '/*.ses')) if not os.path.basename(s).startswith('tidied')]
    return (f[0][:-4] + '.json', f[0]) if f else (None, None)

def user(d):
    m = re.search(r'User time \(seconds\): ([0-9.]+)', open(d + '/time.txt').read())
    return float(m.group(1))

def kicad(d):
    t = open(d + '/result.txt').read()
    m = re.search(r'(\d+) open in', t)
    e = re.search(r'KiCad: (.*?) \|', t)
    return (int(m.group(1)) if m else None), (e.group(1) if e else 'not checked')

def drawn(r):
    """A raced variant's (open, violations) at its first drawing, from its stage lines; None if it has none."""
    for t in r['stages']:
        m = re.match(r'drawn open (\d+) over \d+ violations (\d+)', t)
        if m:
            return int(m.group(1)), int(m.group(2))
    return None

def sha(p):
    import hashlib
    return hashlib.sha256(open(p, 'rb').read()).hexdigest()[:16]

a = sys.argv[1:]
control = None
if '--control' in a:
    i = a.index('--control'); control = a[i + 1]; del a[i:i + 2]
planned = stop = None
if '--planned' in a:
    i = a.index('--planned'); planned = int(a[i + 1]); del a[i:i + 2]
if '--stop' in a:
    i = a.index('--stop'); stop = float(a[i + 1]); del a[i:i + 2]
if len(a) < 2:
    print(__doc__); sys.exit(2)
base, trial = a[0], a[1]
seeds = a[2:] or sorted((os.path.basename(d)[4:] for d in glob.glob(trial + '/mb-s*') if os.path.isdir(d) and dump(d)[0] and os.path.exists(dump(d)[0])), key=lambda s: (len(s), s))
seen = {}; d = []; copies = []; kb = kt = 0; ub = ut = 0.0; timed = 0; same = 0; n_var = 0
bests = []; spread = [[], []]
staged = None; vb = vt = 0
for s in seeds:
    bd, td = f'{base}/mb-s{s}', f'{trial}/mb-s{s}'
    (bj, bs), (tj, ts) = dump(bd), dump(td)
    if not (bj and tj and os.path.exists(bj) and os.path.exists(tj)):
        print(f'seed {s}: no result (a run stopped or not yet ended): left out'); continue
    B, T = json.load(open(bj)), json.load(open(tj))
    rb, rt = B['stats']['race'], T['stats']['race']
    stage = '-Dwe.stopAt=drawn' in open(td + '/props.txt').read()
    if staged is not None and stage != staged:
        print(f'seed {s}: {"ended at the first drawing" if stage else "a whole run"}, not as the seeds before it: left out'); continue
    staged = stage
    if stage:
        db_, dt_ = [drawn(r) for r in rb], [drawn(r) for r in rt]
        if None in db_ or None in dt_ or len(db_) != len(dt_):
            print(f'seed {s}: a variant without a first drawing in its stage lines, or another number of variants: left out'); continue
        ob, ot = [x[0] for x in db_], [x[0] for x in dt_]
    else:
        ob, ot = [r['open'] for r in rb], [r['open'] for r in rt]
    bests.append((min(ob), min(ot)))
    if len(ob) > 1:
        for k, o in enumerate((ob, ot)):
            mo = sum(o) / len(o); spread[k].append(sum((x - mo) ** 2 for x in o) / (len(o) - 1))
    for v, (x, y) in enumerate(zip(rb, rt)):
        n_var += 1
        key = (v, x['open'], x['vias'], round(x['copper'], 1))
        if key in seen:
            copies.append(f"seed {s}'s variant {v} is seed {seen[key]}'s")
            continue
        seen[key] = s
        d.append(ot[v] - ob[v])
    if stage:
        v1, v2 = sum(x[1] for x in db_), sum(x[1] for x in dt_); vb += v1; vt += v2
        print(f"seed {s}: at the first drawing: open {sum(ob)} {ob} -> {sum(ot)} {ot}; violations drawn {v1} -> {v2}; processor time {user(td):.0f} s (the baseline's whole run: {user(bd):.0f} s)")
        continue
    (k1, e1), (k2, e2) = kicad(bd), kicad(td)
    kb += k1 or 0; kt += k2 or 0
    eq = sha(bs) == sha(ts); same += eq
    tail = '--go-on-from' in open(td + '/props.txt').read()
    cd = f'{control}/mb-s{s}' if control else None
    if cd and os.path.exists(cd + '/time.txt'):
        u1, u2 = user(cd), user(td); ub += u1; ut += u2; timed += 1; tm = f"processor time {u1:.0f} -> {u2:.0f} s ({100 * (u2 / u1 - 1):+.1f} %, against the control)"
    elif not tail:
        u1, u2 = user(bd), user(td); ub += u1; ut += u2; timed += 1; tm = f"processor time {u1:.0f} -> {u2:.0f} s ({100 * (u2 / u1 - 1):+.1f} %)"
    else:
        tm = f"processor time {user(td):.0f} s (gone on from the kept checkpoints: no control to compare with)"
    lr = lambda j: j['stats']['length'] / j['stats']['airwire_length']
    print(f"seed {s}: variants {sum(ob)} {ob} -> {sum(ot)} {ot}; KiCad open {k1} -> {k2} ({e2}); vias {B['stats']['vias']} -> {T['stats']['vias']}; length ratio {lr(B):.3f} -> {lr(T):.3f}; {'the same session; ' if eq else ''}{tm}")
n = len(d)
if n < 2:
    print('too few pairs to judge'); sys.exit(0)

def rest():
    """What the seeds still to come would have to do for a "yes": the line, and whether they cannot (see --stop)."""
    got = len(bests); r = (planned - got) * (n_var // got) if got else 0
    if r <= 0:
        return None, False
    sd = (sum((x - m) ** 2 for x in d) / (n - 1)) ** 0.5
    if sd == 0:
        return f"after {got} of {planned} seeds: no pair differs so far, nothing to reckon the rest from", False
    need = (-2 * sd * (n + r) ** 0.5 - n * m) / r; z = (m - need) / (sd / r ** 0.5)
    cannot = stop is not None and got >= 2 and z > stop
    return (f"after {got} of {planned} seeds: for a \"yes\" the {r} variants still to come would have to average {need:+.1f} open against the baseline; those so far average {m:+.2f}, "
            f"which is {z:.1f} standard errors of the rest's mean away" + (f": THE REST CANNOT TURN IT (more than {stop:g}; a \"no\")" if cannot else '')), cannot
m = sum(d) / n; se = (sum((x - m) ** 2 for x in d) / (n - 1)) ** 0.5 / n ** 0.5
for c in copies:
    print('counted once: ' + c)
verdict = 'no difference shown' if se == 0 or abs(m) < 2 * se else ('FEWER open' if m < 0 else 'MORE open')
print(('AT THE FIRST DRAWING (a screen: a "no" may be taken from it, a "yes" goes on to whole runs): ' if staged else '')
      + f"{n} pairs of {n_var} variants ({sum(1 for x in d if x)} differ): mean difference {m:+.2f} open a variant, standard error {se:.2f}"
      + (f" ({m / se:+.1f} standard errors)" if se else '') + f": {verdict}; this set can show a difference of about {2 * se:.1f}")
# To know, not to judge by: what a run keeps is its best variant, and a change that leaves the mean and makes the
# variants more alike makes the kept result worse (the finder's bound, 2026-12-28).
db = [t - b for b, t in bests]
if len(db) > 1 and spread[0]:
    mb = sum(db) / len(db); sb = (sum((x - mb) ** 2 for x in db) / (len(db) - 1)) ** 0.5 / len(db) ** 0.5
    sd = [(sum(v) / len(v)) ** 0.5 for v in spread]
    print(f"the best variant of each seed: {[b for b, _ in bests]} -> {[t for _, t in bests]} (summed {sum(b for b, _ in bests)} -> {sum(t for _, t in bests)}; a seed {mb:+.1f}, standard error {sb:.1f}); "
          f"the spread among a run's variants (standard deviation) {sd[0]:.2f} -> {sd[1]:.2f}")
code = 0
if planned:
    line, cannot = rest()
    if line:
        print(line)
    code = 3 if cannot else 0
if staged:
    print(f"violations drawn, all variants: {vb} -> {vt} (to know: the repairs and the drop turn them into rule-clean copper or open connections)"); sys.exit(code)
print(f"kept results: KiCad open {kb} -> {kt}" + (" (MORE THAN 10 WORSE: to be looked into)" if kt - kb > 10 else '') + f"; the same session in {same} of {len(bests)} seeds" + (f"; processor time {100 * (ut / ub - 1):+.1f} % over {timed} seeds" if timed else ''))
sys.exit(code)
