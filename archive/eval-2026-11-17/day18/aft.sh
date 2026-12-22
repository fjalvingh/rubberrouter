#!/bin/bash
# aft.sh (2026-12-18 afternoon, pere, within the daytime 16 GB): what the candidate defaults owe besides the mainboard, jar day18/rr-o1.jar.
# B = leaveWays + boneOffMiddle + keptNoBone; O = planes.offPads; G = giveBack.rest. After the stirred runs (day18/stir-o1.end). End: day18/aft.end.
cd REPO; E=build/eval-2026-11-17; N=$E/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; JAR=$N/rr-o1.jar
echo $$ > $N/aft.pid
say() { echo "$(date '+%F %T') $*"; }
B="-Dwe.pairs.leaveWays=true -Dwe.boneOffMiddle=true -Dwe.keptNoBone=true"; O="-Dwe.planes.offPads=true"; G="-Dwe.giveBack.rest=true"
until [ -f $N/stir-o1.end ]; do sleep 30; done
# 1. the whole test suite with B on, then with G on (O: done, test-o1on.out)
say "suite B"; JAVA_TOOL_OPTIONS="$B" ./gradlew -q test --rerun -Pforks=2 > $N/test-b1on.out 2>&1; echo "rc $?" >> $N/test-b1on.out
python3 -I -c "
import glob,re
t=f=0
for p in glob.glob('build/test-results/test/*.xml'):
    m=re.search(r'tests=\"(\d+)\" skipped=\"(\d+)\" failures=\"(\d+)\" errors=\"(\d+)\"',open(p).read(2000)); t+=int(m[1]); f+=int(m[3])+int(m[4])
print('tests',t,'failed',f)" >> $N/test-b1on.out
say "suite G"; JAVA_TOOL_OPTIONS="$G" ./gradlew -q test --rerun -Pforks=2 > $N/test-gbon.out 2>&1; echo "rc $?" >> $N/test-gbon.out
python3 -I -c "
import glob,re
t=f=0
for p in glob.glob('build/test-results/test/*.xml'):
    m=re.search(r'tests=\"(\d+)\" skipped=\"(\d+)\" failures=\"(\d+)\" errors=\"(\d+)\"',open(p).read(2000)); t+=int(m[1]); f+=int(m[3])+int(m[4])
print('tests',t,'failed',f)" >> $N/test-gbon.out
# 2. two streams of 6 GB: the bench with B on (against bench/d2), ulx3s whole seeds 0 to 2 with O; ulx3s whole seeds 0 to 2 with B (against ult-s0..s2)
bench() { mkdir -p $N/bench/b1on; for f in boards/*.dsn; do n=$(basename "$f" .dsn)
    $J $B -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -cp $JAR to.etc.rr.bench.DumpRoute "$N/bench/b1on/$n.json" "$f" -o "$N/bench/b1on/$n.ses" --workers 4 --portfolio 8 --quiet > "$N/bench/b1on/$n.log" 2>&1 < /dev/null
    cmp -s "$N/bench/d2/$n.ses" "$N/bench/b1on/$n.ses" && echo "B $n: same as d2" || echo "B $n: differs from d2"; done > $N/bench-b1on.out 2>&1; }
say "streams"
( bench; for s in 0 1 2; do bash $N/ul.sh ulo-s$s $JAR "$O" $s; done ) &
( for s in 0 1 2; do bash $N/ul.sh ulb-s$s $JAR "$B" $s; done ) &
wait
# 3. PCBWorld, three at a time (9 GB), with B, with O, with G (against pw/d18-tidy)
say "PCBWorld B"; JOPTS="$B" bash $E/night16/pw2.sh $JAR d18-b 3 > $N/pw-b.out 2>&1
say "PCBWorld O"; JOPTS="$O" bash $E/night16/pw2.sh $JAR d18-o 3 > $N/pw-o.out 2>&1
say "PCBWorld G"; JOPTS="$G" bash $E/night16/pw2.sh $JAR d18-g 3 > $N/pw-g.out 2>&1
say "all done" | tee $N/aft.end
