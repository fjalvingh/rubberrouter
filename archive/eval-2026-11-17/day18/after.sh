#!/bin/bash
# after.sh PID JAR TAG (2026-12-18): when the slot queue (PID) has ended, the bench with the tidying off (against
# day17/bench/def, byte for byte) and on, one board at a time; then the whole test suite at two forks
cd REPO; D=build/eval-2026-11-17/day18
while kill -0 $1 2>/dev/null; do sleep 20; done
echo "$(date +%T) slot ended"; free -g | sed -n 2p
bash $D/bench1.sh $2 off$3 "" build/eval-2026-11-17/day17/bench/def
bash $D/bench1.sh $2 on$3 "-Dwe.tidy=true"
echo "$(date +%T) tests"; ./gradlew -q test --rerun -Pforks=2 2>&1 | grep -a "FAILED\|BUILD\|tests completed" | head -20
python3 - <<'P'
import glob,re
t=f=e=0
for x in glob.glob('build/test-results/test/*.xml'):
    m=re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"',open(x).read())
    t+=int(m[1]); f+=int(m[3]); e+=int(m[4])
print('tests',t,'failures',f,'errors',e)
P
echo "$(date +%T) after done"
