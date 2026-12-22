#!/bin/bash
# rest.sh NAME JAR "PROPS" SEED (2026-12-17, T9): the mainboard gone on from day16-ck's checkpoints after the repair (gb/go-sN, copied from
# chatelet): the drop, the refine, the give-back and the last fill only; against that run's ends (gb/sN-was.json)
cd REPO; G=build/eval-2026-11-17/day17/gb; D=build/eval-2026-11-17/day18/gb/$1-s$4; mkdir -p $D
OLD="-Dwe.pairs=true -Dwe.pairs.channel=false -Dwe.pairs.outward=false -Dwe.pairs.portLeads=false -Dwe.pairs.moveVias=false"
echo "$(date '+%F %T') $1 seed $4 start"
/usr/bin/time -v -o $D/time.txt ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java $OLD $3 -Xmx12g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D \
  -cp $2 to.etc.rr.bench.DumpRoute $D/mainboard.json boards-large/omnibone-mainboard.dsn -o $D/mainboard.ses \
  --portfolio 8 --workers 4 --heat 8 --seed $4 --go-on-from $G/go-s$4 > $D/mainboard.log 2>&1 < /dev/null
echo "$(date '+%F %T') end $?: $(grep -m1 'connections routed' $D/mainboard.log | cut -c1-80) $(grep -E 'Elapsed|Maximum res' $D/time.txt | awk -F': ' '{printf "%s ", $2}')"
python3 - $G/s$4-was.json $D/mainboard.json <<'P'
import json,sys
a,b=[{r['variant']:r for r in json.load(open(f))['stats']['race']} for f in sys.argv[1:]]
for v in a:
    cut=lambda r:[x for x in r['stages'] if x.startswith(('repaired 8','dropped','refined','finished','  the narrowed','  as drawn')) or 'narrowed gates have' in x]
    print('variant',v,'was',a[v]['open'],'now',b[v]['open'] if v in b else None); print('    was',cut(a[v]))
    for x in cut(b[v]) if v in b else []: print('      ',x[:330])
print('sum was',sum(r['open'] for r in a.values()),'now',sum(r['open'] for r in b.values()))
P
