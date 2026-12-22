#!/bin/bash
# brd3.sh (the renamed package, to.etc.rr) JAR NAME BOARD SEED XMX "PROPS" [ROUTER ARGS...]: a board of boards-large (--portfolio 8, --heat $H or 4), then KiCad's check on that board
cd REPO
E=build/eval-2026-11-17; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
JAR=$1; OUT=$E/$2; B=$3; S=$4; X=$5; P=$6; shift 6; mkdir -p $OUT; cp $JAR $OUT/rr.jar; echo "$P $*" > $OUT/props.txt
/usr/bin/time -v -o $OUT/time.txt $JAVA $P -Xmx$X -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$OUT \
  -cp $OUT/rr.jar to.etc.rr.bench.DumpRoute $OUT/$B.json boards-large/$B.dsn -o $OUT/$B.ses \
  --workers 4 --portfolio 8 --heat ${H:-4} --seed $S "$@" > $OUT/$B.log 2>&1; echo "$(date +%T) $B $OUT rc $?"
bash $E/tools/kicad_check.sh $OUT $OUT/$B.ses $B > $OUT/kicad_check.out 2>&1
python3 -I - $OUT $B <<'PY'
import json,sys
o,b=sys.argv[1:]; j=json.load(open(o+'/'+b+'.json')); st=j['stats']; r=st['race']
k=open(o+'/kicad_check.out').read().splitlines()
err=', '.join(' '.join(l.split()[1:]) for l in k if l.startswith('error')); rat=[l for l in k if 'ratsnest' in l]
print(f"{o.split('/')[-1]}: routed {st['routed']} / {st['connections']}, per variant {sum(x['open'] for x in r)} {[x['open'] for x in r]}, wall {j['wall']:.0f}s | KiCad: {err} | {rat[0] if rat else '?'}")
PY
