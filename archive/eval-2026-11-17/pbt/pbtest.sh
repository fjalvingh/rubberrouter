#!/bin/bash
# pbtest.sh JAR NAME "PROPS" [SEEDS]: PocketBeagle --no-breakout, stopped after the first drawing (the settled count), seeds at once
cd REPO; E=build/eval-2026-11-17; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
JAR=$1; N=$2; P=$3; SEEDS=${4:-0 1 2}
for s in $SEEDS; do O=$E/pbt/$N/s$s; mkdir -p $O
  $J -Dwe.stopAt=drawn $P -Xmx3g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $E/draw/$JAR to.etc.weaveengine.bench.DumpRoute $O/pb.json boards-large/pocketbeagle.dsn -o $O/pb.ses --workers 8 --portfolio 8 --heat 8 --seed $s --no-breakout $EXTRA > $O/pb.log 2>&1 &
done; wait
python3 - $E/pbt/$N $SEEDS <<'PY'
import json,sys,re
d=sys.argv[1]; tot=0; parts=[]; rounds=[]; wall=0
for s in sys.argv[2:]:
    j=json.load(open(f'{d}/s{s}/pb.json')); r=j['stats']['race']; v=sum(x['open'] for x in r); tot+=v; parts.append(v); wall=max(wall,j['wall'])
    for x in r: rounds.append(sum(1 for z in x['stages'] if z.startswith('round')))
print(f"{d.split('/')[-1]:14s} sum {tot:4d} {parts} rounds {min(rounds)}-{max(rounds)} wall {wall:.0f}s")
PY
