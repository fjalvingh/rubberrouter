#!/bin/bash
# glasgow.sh JAR NAME SEED XMX "PROPS" (2026-12-08): Glasgow whole as night5/brd5.sh at --heat 8, with a GC log,
# then KiCad's check and the summary line. The user's limit tonight: 16 to 18 GB for all runs together.
cd REPO
E=build/eval-2026-11-17; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; B=glasgow
JAR=$1; OUT=$E/$2; S=$3; X=$4; P=$5; mkdir -p $OUT; cp $JAR $OUT/rr.jar; echo "$P (heat 8, $X, seed $S)" > $OUT/props.txt; git log --oneline -1 > $OUT/commit.txt
/usr/bin/time -v -o $OUT/time.txt $JAVA $P -Xmx$X -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$OUT -Xlog:gc:file=$OUT/gc.log \
  -cp $OUT/rr.jar to.etc.rr.bench.DumpRoute $OUT/$B.json boards-large/$B.dsn -o $OUT/$B.ses \
  --workers 4 --portfolio 8 --heat 8 --seed $S > $OUT/$B.log 2>&1; echo "$(date +%T) $B $OUT rc $?"
bash $E/tools/kicad_check.sh $OUT $OUT/$B.ses $B > $OUT/kicad_check.out 2>&1
python3 -I - $OUT $B <<'PY'
import json,sys
o,b=sys.argv[1:]; j=json.load(open(o+'/'+b+'.json')); st=j['stats']; r=st['race']
k=open(o+'/kicad_check.out').read().splitlines()
err=', '.join(' '.join(l.split()[1:]) for l in k if l.startswith('error')); rat=[l for l in k if 'ratsnest' in l]
print(f"{o.split('/')[-1]}: routed {st['routed']} / {st['connections']}, per variant {sum(x['open'] for x in r)} {[x['open'] for x in r]}, wall {j['wall']:.0f}s | KiCad: {err} | {rat[0] if rat else '?'}")
PY
grep -E "pairs routed again|^ *pair " $OUT/$B.log | cut -c1-200
grep -E 'Maximum resident|Elapsed' $OUT/time.txt
echo "== $2 done $(date '+%F %T')"
