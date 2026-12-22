#!/bin/bash
# j6.sh (2026-12-13, Glasgow's J6; the user: "Yes"): Glasgow's stage 1 (rr-o5, pairs.loose, price 10, seed 0),
# the control and the via price lowered (-Dwe.viaPitches=10): does a cheaper via take the far column's pairs
# under the near column?  Usage: j6.sh NAME "PROPS" (2 at a time, 6 GB each)
cd REPO; E=build/eval-2026-11-17; N=$E/day13; O=$N/j6
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $O/$1.time $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd \
  -Dwe.pairs=true -Dwe.pairs.only=true -Dwe.pairs.loose=true -Dwe.pairs.others=10 $2 -cp ${JAR:-$E/day12/rr-o5.jar} to.etc.rr.bench.DumpRoute \
  $O/$1.json boards-large/glasgow.dsn -o $O/$1.ses --workers 4 --portfolio 8 --seed 0 > $O/$1.log 2>&1 < /dev/null
echo "$(date '+%F %T') $1 ($2): $(cat $O/$1.time) | $(grep -o 'laid alone first: [^;]*' $O/$1.log | head -1)"
