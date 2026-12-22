#!/bin/bash
# fixed2.sh RUN SEED HEAT XMX BOARDDIR NAME (2026-12-10): a board with locked pairs (BOARDDIR/NAME.dsn, made by
# day10/pairs_fixed.py: the designers' pairs; or own_fixed.py: the router's own, laid alone) routed at the
# defaults with day10/rr-t.jar (83867b8; or the jar given as a seventh argument), --workers HEAT --heat HEAT; then KiCad's check (check_fixed2.sh).
cd REPO; E=build/eval-2026-11-17; N=$E/day10; O=$E/$1; D=$5; B=$6
OB=$B; [ $B = omnibone-mainboard ] && OB=mainboard
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O; cp ${7:-$N/rr-t.jar} $O/rr.jar; echo "$D/$B.dsn seed $2 heat $3 $4" > $O/props.txt
echo "$(date '+%F %T') start $1 ($(awk '/MemAvailable/{printf "%.0f", $2/1048576}' /proc/meminfo) GB available)"
/usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true -Xmx$4 -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log \
  -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/$OB.json $D/$B.dsn -o $O/$OB.ses \
  --portfolio 8 --workers $3 --heat $3 --seed $2 > $O/$OB.log 2>&1 < /dev/null
echo "$(date '+%F %T') $1 rc $?"
$N/check_fixed2.sh $O $D $B > $O/kicad_check.out 2>&1
echo "$1: $(grep -m1 -E 'connections routed|routed,' $O/$OB.log | cut -c1-60) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ' | cut -c1-200) | $(grep -E 'Elapsed' $O/time.txt | sed 's/.*): //')"
date > $O/fixed.end
