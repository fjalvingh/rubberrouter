#!/bin/bash
# tidied.sh NAME [JAR] (2026-12-18): the pass by the tool on the finished mainboard run day18/NAME (routed with -Dwe.tidy.pass=false),
# into NAME/tidied.ses; KiCad's check of that; one line in day18/results.txt (NAME+tool), to set beside the run's own
cd REPO; E=build/eval-2026-11-17; N=$E/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
NAME=$1; JAR=${2:-$N/rr-p13.jar}; B=omnibone-mainboard; O=$N/$NAME; mkdir -p $O/tk
$J -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $JAR to.etc.rr.bench.PeepholeRun boards-large/$B.dsn $O/$B.json $O/$B.ses $O/tidied.ses > $O/tidied.log 2>&1 < /dev/null
bash $E/tools/kicad_check.sh $O/tk $O/tidied.ses $B > $O/tidied_check.out 2>&1
python3 -I - $O >> $N/results.txt <<'PY'
import sys,re
o=sys.argv[1]
def kc(f):
    k=open(f).read().splitlines()
    err=', '.join(' '.join(l.split()[1:]) for l in k if l.startswith('error')); rat=[l for l in k if 'ratsnest' in l]
    dang=', '.join(' '.join(l.split()[1:]) for l in k if 'dangling' in l)
    return f"{err or 'no error'} | {dang or 'nothing dangling'} | {rat[0] if rat else '?'}"
log=open(o+'/tidied.log').read()
said='; '.join(l.strip() for l in log.splitlines() if re.search(r'left out|laid on|moved off|straight pieces|corners rounded|put back|^after|^\s*[0-9.]+ s$',l))
print(f"{o.split('/')[-1]}+tool: {said} | KiCad before: {kc(o+'/kicad_check.out')} | KiCad after: {kc(o+'/tidied_check.out')}")
PY
tail -1 $N/results.txt | cut -c1-1200
