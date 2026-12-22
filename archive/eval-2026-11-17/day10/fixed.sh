#!/bin/bash
# fixed.sh RUN SEED HEAT XMX (2026-12-10): the whole mainboard at the defaults with the designer's nine pairs on
# the board, locked (day10/mbp, made by day10/pairs_fixed.py); day10/rr-t.jar (7e699b3 and the kept traces that join their pads). The baseline the pairs
# phase is judged against: the pairs laid by hand first, the rest routed. Then KiCad's check with the pairs
# put back after the session's import (day10/check_fixed.sh).
cd REPO; E=build/eval-2026-11-17; N=$E/day10; O=$E/$1
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O; cp $N/rr-t.jar $O/rr.jar
echo "$(date '+%F %T') start $1 ($(awk '/MemAvailable/{printf "%.0f", $2/1048576}' /proc/meminfo) GB available)"
/usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true -Xmx$4 -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log \
  -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/mainboard.json $N/mbp/omnibone-mainboard.dsn -o $O/mainboard.ses \
  --portfolio 8 --workers $3 --heat $3 --seed $2 > $O/mainboard.log 2>&1 < /dev/null
echo "$(date '+%F %T') $1 rc $?"
[ -x $N/check_fixed.sh ] && $N/check_fixed.sh $O > $O/kicad_check.out 2>&1
grep -E 'connections routed|^error|ratsnest' $O/mainboard.log $O/kicad_check.out | cut -c1-200; grep -E 'Elapsed|Maximum res' $O/time.txt
date > $O/fixed.end
