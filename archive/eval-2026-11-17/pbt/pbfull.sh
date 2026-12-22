#!/bin/bash
# pbfull.sh JAR NAME "PROPS" "ROUTER ARGS" [SEEDS]: PocketBeagle --no-breakout, full runs, seeds at once, then KiCad's check
cd REPO; E=build/eval-2026-11-17; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
JAR=$1; N=$2; P=$3; A=$4; SEEDS=${5:-0 1 2}
for s in $SEEDS; do O=$E/pbt/$N/s$s; mkdir -p $O
  ( $J $P -Xmx3g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $JAR to.etc.weaveengine.bench.DumpRoute $O/pb.json boards-large/pocketbeagle.dsn -o $O/pb.ses --workers 8 --portfolio 8 --heat 8 --seed $s --no-breakout $A > $O/pb.log 2>&1
    bash $E/tools/kicad_check.sh $O $O/pb.ses pocketbeagle > $O/kicad_check.out 2>&1 ) &
done; wait
for s in $SEEDS; do O=$E/pbt/$N/s$s
  python3 -I - $O $N $s <<'PY'
import json,sys
o,n,s=sys.argv[1:]; j=json.load(open(o+'/pb.json')); r=j['stats']['race']
k=open(o+'/kicad_check.out').read().splitlines()
err=', '.join(' '.join(l.split()[1:]) for l in k if l.startswith('error')); rat=[l for l in k if 'ratsnest' in l]
print(f"{n} s{s}: routed {j['stats']['routed']}, per variant {sum(x['open'] for x in r)} {[x['open'] for x in r]}, wall {j['wall']:.0f}s | KiCad: {err} | {rat[0] if rat else '?'}")
PY
done
