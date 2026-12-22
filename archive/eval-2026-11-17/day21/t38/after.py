# after.py BEFORE_DIR AFTER_DIR TRACES.json STARVED.tsv : by pad and layer, what became of KiCad's starved thermals
import json, re, sys, collections
def st(d):
    out = {}
    for v in json.load(open(d + '/drc.json'))['violations']:
        if v['type'] != 'starved_thermal' or 'actual' not in v['description']: continue
        it = ' / '.join(i['description'] for i in v['items']); m = re.search(r'(?:Pad|PTH pad) (\S+) \[(.*?)\] of (\S+)', it)
        out[(m.group(3) + '-' + m.group(1), re.search(r'layer (\S+);', v['description']).group(1))] = v['description']
    return out
a, b = st(sys.argv[1]), st(sys.argv[2])
tr = collections.Counter((t['ref'], t['layer']) for t in json.load(open(sys.argv[3])))
named = {(l.split('\t')[0], l.split('\t')[2]) for l in open(sys.argv[4])}
cat = collections.Counter()
for k in a:
    c = ('mended' if k not in b else 'still') + (', given %d' % tr[k] if tr[k] else ', no trace') + (', named' if k in named else ', not named')
    cat[c] += 1
    if k in b: print('  still', k, 'traces', tr[k], 'named' if k in named else 'not named', b[k][-40:])
for c, n in cat.most_common(): print(n, c)
print('new starved:', [k for k in b if k not in a])
given_not = [k for k in tr if k not in a]
print('traces at pads KiCad did not have starved:', len(given_not), given_not)
for v in json.load(open(sys.argv[2] + '/drc.json'))['violations']:
    if v['type'] == 'track_dangling': print('  dangling', v['items'][0]['description'], v['items'][0]['pos'])
