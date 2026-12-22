#!/bin/bash
# checks.sh (2026-12-12): the day's uncommitted work checked once night12.sh has ended (the user: "As long as you
# keep within the 18GB that will be fine"). rr-o4.jar: pairs.neckNeeded, boneFirst and viaAhead=-0.5 by default
# with pairs, Drc.pieces by copper. Each phase alone, each within 18 GB:
#  A the full suite, 3 forks (3 x 4 GB);  B the bench against day10/bench11, two at a time (2 x 6 GB);
#  C the mainboard's stage 1 (price 10, seed 0) with rr-o4, and the J1604 subset with rr-o4 and rr-o3 (3 x 4 GB).
cd REPO; E=build/eval-2026-11-17; N=$E/day12; O=$N/chk; mkdir -p $O $N/hd
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
say() { echo "$(date '+%F %T') $*"; }
until [ -e $N/night12.end ]; do sleep 30; done
say "start ($(awk '/MemAvailable/{printf "%d", $2/1048576}' /proc/meminfo) GB available)"
# A
./gradlew -q test -Pforks=3 > $O/suite.out 2>&1; say "A suite rc $?"
python3 -I - <<'PY'
import re,glob
t=f=e=0; bad=[]
for x in glob.glob('build/test-results/test/TEST-*.xml'):
    s=open(x).read(); m=re.search(r'tests="(\d+)" skipped="\d+" failures="(\d+)" errors="(\d+)"',s)
    t+=int(m[1]); f+=int(m[2]); e+=int(m[3])
    if int(m[2]) or int(m[3]): bad.append(x.split('TEST-')[1])
print(f"   {t} tests, {f} failures, {e} errors {bad}")
PY
# B
bench() { b=$1
  $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -cp $N/rr-o4.jar to.etc.rr.bench.DumpRoute \
    "$O/$b.json" "boards/$b.dsn" -o "$O/$b.ses" --workers 4 --portfolio 8 --quiet > "$O/$b.log" 2>&1 < /dev/null
  cmp -s "$O/$b.ses" "$E/day10/bench11/$b.ses" && say "B $b: same" || say "B $b: DIFFERS"; }
mapfile -t B < <(ls boards/*.dsn | xargs -n1 -d '\n' basename | sed 's/\.dsn$//')
for ((i=0; i<${#B[@]}; i+=2)); do bench "${B[i]}" & [ -n "${B[i+1]}" ] && bench "${B[i+1]}" & wait; done
# C
$JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -Dwe.pairs=true -Dwe.pairs.only=true -Dwe.pairs.others=10 \
  -cp $N/rr-o4.jar to.etc.rr.bench.DumpRoute $O/s1.json boards-large/omnibone-mainboard.dsn -o $O/s1.ses --workers 2 --portfolio 8 --seed 0 > $O/s1.log 2>&1 < /dev/null &
sub() { # NAME JAR
  $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -Dwe.pairs=true -Dfanout=true \
    -cp $E/scratch-2026-12-06/u8/cls2:$2 to.etc.rr.bench.RouteSome $O/$1.ses $E/night8/j1604.nets boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed 0 > $O/$1.log 2>&1 < /dev/null; }
sub j4 $N/rr-o4.jar & sub j3 $N/rr-o3.jar & wait
say "C s1: $(grep -o 'laid alone first: .*' $O/s1.log | head -1 | cut -c1-330)"
for r in j3 j4; do say "C $r: $(grep -E 'routed,' $O/$r.log | cut -d, -f1) | $(grep -o 'laid alone first[^;]*; [^;]*' $O/$r.log | head -1 | cut -c1-200)"; done
date > $N/checks.end; say "done"
