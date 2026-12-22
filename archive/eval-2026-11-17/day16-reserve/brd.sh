#!/bin/bash
# brd.sh NAME BOARD XMX "PROPS" [ROUTER ARGS...] (2026-12-15 night): boards-large/BOARD routed once with day16-reserve/rr.jar (the trial pairs.reserve)
# (pairs on by default), then KiCad's check; one line of result in night16/results.txt.
cd REPO; E=build/eval-2026-11-17; N=$E/day16-reserve; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
NAME=$1; B=$2; X=$3; P=$4; shift 4; O=$N/$NAME; mkdir -p $O; echo "$P | $* | -Xmx$X" > $O/props.txt
/usr/bin/time -v -o $O/time.txt $J $P -Xmx$X -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log \
  -cp $N/rr.jar to.etc.rr.bench.DumpRoute $O/$B.json boards-large/$B.dsn -o $O/$B.ses "$@" > $O/$B.log 2>&1 < /dev/null
rc=$?
bash $E/tools/kicad_check.sh $O $O/$B.ses $B > $O/kicad_check.out 2>&1
python3 -I - $O $B $rc >> $N/results.txt <<'PY'
import json,sys
o,b,rc=sys.argv[1:]
try:
    j=json.load(open(o+'/'+b+'.json')); st=j['stats']; r=st['race']
    head=f"routed {st['routed']} / {st['connections']}, per variant {sum(x['open'] for x in r)} {[x['open'] for x in r]}, wall {j['wall']:.0f}s"
except Exception as e:
    head=f"no result ({e})"
k=open(o+'/kicad_check.out').read().splitlines()
err=', '.join(' '.join(l.split()[1:]) for l in k if l.startswith('error')); rat=[l for l in k if 'ratsnest' in l]
t=[l.split()[-1] for l in open(o+'/time.txt') if 'Elapsed' in l or 'Maximum resident' in l]
print(f"{o.split('/')[-1]} rc {rc}: {head} | KiCad: {err or 'no error'} | {rat[0] if rat else '?'} | {' '.join(t)}")
PY
