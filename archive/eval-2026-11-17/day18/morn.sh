#!/bin/bash
# morn.sh (2026-12-19, 06:35, pere, mine till 09:00): what set B without keptNoBone owes besides the mainboard and Glasgow, jar day18/rr-o1.jar.
# B2 = leaveWays + boneOffMiddle; G = giveBack.rest. The suite with B2 on, and with B2 and G on; the bench with B2 (against bench/d2); ulx3s whole,
# seeds 0 to 2 (against ult-s*, and ulb-s* which had keptNoBone); PCBWorld (against pw/d18-tidy). End: day18/morn.end.
cd REPO; E=build/eval-2026-11-17; N=$E/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; JAR=$N/rr-o1.jar
echo $$ > $N/morn.pid
say() { echo "$(date '+%F %T') $*"; }
B="-Dwe.pairs.leaveWays=true -Dwe.boneOffMiddle=true"; G="-Dwe.giveBack.rest=true"
count() { python3 -I -c "
import glob,re
t=f=0
for p in glob.glob('build/test-results/test/*.xml'):
    m=re.search(r'tests=\"(\d+)\" skipped=\"(\d+)\" failures=\"(\d+)\" errors=\"(\d+)\"',open(p).read(2000)); t+=int(m[1]); f+=int(m[3])+int(m[4])
print('tests',t,'failed',f)"; }
say "suite B2"; JAVA_TOOL_OPTIONS="$B" ./gradlew -q test --rerun -Pforks=2 > $N/test-b2on.out 2>&1; echo "rc $?" >> $N/test-b2on.out; count >> $N/test-b2on.out
say "suite B2 + G"; JAVA_TOOL_OPTIONS="$B $G" ./gradlew -q test --rerun -Pforks=2 > $N/test-b2g.out 2>&1; echo "rc $?" >> $N/test-b2g.out; count >> $N/test-b2g.out
bench() { mkdir -p $N/bench/b2on; for f in boards/*.dsn; do n=$(basename "$f" .dsn)
    $J $B -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -cp $JAR to.etc.rr.bench.DumpRoute "$N/bench/b2on/$n.json" "$f" -o "$N/bench/b2on/$n.ses" --workers 4 --portfolio 8 --quiet > "$N/bench/b2on/$n.log" 2>&1 < /dev/null
    cmp -s "$N/bench/d2/$n.ses" "$N/bench/b2on/$n.ses" && echo "B2 $n: same as d2" || echo "B2 $n: differs from d2"; done > $N/bench-b2on.out 2>&1; }
say "streams"
bench &
for s in 0 1 2; do bash $N/ul.sh ulc-s$s $JAR "$B" $s & done
wait
say "PCBWorld B2"; JOPTS="$B" bash $E/night16/pw2.sh $JAR d19-b2 3 > $N/pw-b2.out 2>&1
say "all done" | tee $N/morn.end
