# run.sh JAR TAG [mb|ulx3s]: the pass on one routed board
cd REPO; S=/tmp/claude-1000/s/358999987496/scratchpad/peep
case $3 in mb) A="boards-large/omnibone-mainboard.dsn /tmp/claude-1000/s/358999987496/scratchpad/mb4/s1.json build/eval-2026-11-17/day17/pics/mb4-s1.ses";; *) A="boards-large/ulx3s.dsn build/eval-2026-11-17/day17/u4-s1/ulx3s.json build/eval-2026-11-17/day17/u4-s1/ulx3s.ses";; esac
/usr/bin/time -f "%e s %M KB" ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx4g $P -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$S/dump -cp $1 to.etc.rr.bench.PeepholeRun $A $S/$2-$3.ses > $S/$2-$3.log 2>&1
cut -c1-500 $S/$2-$3.log
