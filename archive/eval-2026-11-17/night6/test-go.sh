#!/bin/bash
# test-go.sh: the tests of the working tree (the comments' rewrite, 2026-12-06 late evening: comments only, but 99 files)
# when gap.sh has ended and before after.sh starts (after.sh waits for this); 4 forks of at most 4 GB.
cd REPO
sleep 90
while pgrep -f 'java.*glasgow-n6-l/rr.jar' > /dev/null || pgrep -f 'night6/gap.sh' > /dev/null || pgrep -f 'u8/sub2.sh' > /dev/null; do sleep 30; done
A=$(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo)
echo "== start $(date '+%F %T') $A GB available"
if [ $A -lt 18 ]; then echo "too little memory: tests not run"; exit 1; fi
./gradlew -q test 2>&1 | grep -v 'warning\|^ *\^\|^  */\*\*\|^ *$' | tail -30
echo "gradle exit ${PIPESTATUS[0]}"
python3 - <<'PY'
import glob, re
t=f=e=s=0
for x in glob.glob('build/test-results/test/*.xml'):
    m=re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"', open(x).read(2000))
    if m: t+=int(m[1]); s+=int(m[2]); f+=int(m[3]); e+=int(m[4])
print("tests %d, skipped %d, failures %d, errors %d" % (t,s,f,e))
PY
echo "== done $(date '+%F %T')"
