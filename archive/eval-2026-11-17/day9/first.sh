#!/bin/bash
# first.sh RUN SEED LIST HEAT XMX (2026-12-10): the whole mainboard with T10's trial and the plane pads of LIST
# given their via before the routing (-Dwe.planes.stubs.first), the others after it; day9/rr-s.jar (7e699b3).
# The second pass of the test whether the pads the trial leaves can be served without the signals' gain lost.
cd REPO; E=build/eval-2026-11-17; N=$E/day9; O=$E/$1
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O; cp $N/rr-s.jar $O/rr.jar; cp $3 $O/first.txt
echo "$(date '+%F %T') start $1 ($(awk '/MemAvailable/{printf "%.0f", $2/1048576}' /proc/meminfo) GB available)"
/usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true -Dwe.planes.stubs=true -Dwe.planes.stubs.debug=true -Dwe.planes.stubs.first=$O/first.txt \
  -Xmx$5 -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log -cp $O/rr.jar to.etc.rr.bench.DumpRoute \
  $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses --portfolio 8 --workers $4 --heat $4 --seed $2 --fanout-last > $O/mainboard.log 2>&1 < /dev/null
echo "$(date '+%F %T') $1 rc $?"
bash $E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
python3 -I $N/kiopen.py $1; grep -E 'Elapsed|Maximum res' $O/time.txt
date > $O/first.end
