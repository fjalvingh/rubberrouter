#!/bin/bash
# mb.sh NAME JAR "PROPS" SEED (2026-12-18 night, pere, the machine mine till 08:30): the mainboard whole, heat 8, 8 workers, 16 GB,
# as day17/mb4-sN (the baseline); then KiCad's check; with -Dwe.tidy.pass=false the pass by the tool on the result too
# (NAME/tidied.ses) and KiCad's check of that. One line a run in day18/results.txt.
cd REPO; E=build/eval-2026-11-17; N=$E/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
NAME=$1; JAR=$2; P=$3; S=$4; B=omnibone-mainboard; O=$N/$NAME
# (2026-12-18, 04:10) day18/NAME.over, if there, is read first: it may set JAR and P for a run queued earlier, and SKIP=1 not to start it
[ -f $N/$NAME.over ] && . $N/$NAME.over
[ -n "$SKIP" ] && { echo "$(date '+%F %T') $NAME not started: $SKIP"; exit 0; }
mkdir -p $O; echo "$P | seed $S | $JAR" > $O/props.txt
echo "$(date '+%F %T') $NAME start"
/usr/bin/time -v -o $O/time.txt $J $P -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log \
  -cp $JAR to.etc.rr.bench.DumpRoute $O/$B.json boards-large/$B.dsn -o $O/$B.ses --workers 8 --portfolio 8 --heat 8 --seed $S > $O/$B.log 2>&1 < /dev/null
rc=$?
bash $E/tools/kicad_check.sh $O $O/$B.ses $B > $O/kicad_check.out 2>&1
python3 -I - $O $B $rc >> $N/results.txt <<'PY'
import json,sys
o,b,rc=sys.argv[1:]
try:
    j=json.load(open(o+'/'+b+'.json')); st=j['stats']; r=st['race']
    head=f"routed {st['routed']} / {st['connections']}, per variant {sum(x['open'] for x in r)} {[x['open'] for x in r]}, vias {st['vias']}, wall {j['wall']:.0f}s"
except Exception as e:
    head=f"no result ({e})"
k=open(o+'/kicad_check.out').read().splitlines()
err=', '.join(' '.join(l.split()[1:]) for l in k if l.startswith('error')); rat=[l for l in k if 'ratsnest' in l]
t=[l.split()[-1] for l in open(o+'/time.txt') if 'Elapsed' in l or 'Maximum resident' in l]
print(f"{o.split('/')[-1]} rc {rc}: {head} | KiCad: {err or 'no error'} | {rat[0] if rat else '?'} | {' '.join(t)}")
PY
echo "$(date '+%F %T') $NAME end $rc: $(tail -1 $N/results.txt | cut -c1-300)"
