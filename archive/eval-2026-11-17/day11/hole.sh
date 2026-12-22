#!/bin/bash
# hole.sh NAME JAR (2026-12-11, T32): Glasgow with the designers' 29 pairs locked (day10/glpv), only the 25 nets
# whose tracks broke the hole clearance at a locked via in glasgow-n10-hv, 4 GB, 2 workers, seed 0; then KiCad's
# check of the board with the session imported (check_fixed2.sh), the hole-clearance errors counted.
cd REPO; E=build/eval-2026-11-17; N=$E/day11; O=$N/$1
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O; cp $2 $O/rr.jar
/usr/bin/time -f "%e s %M KB" -o $O/time.txt $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
  -cp $N/cls:$O/rr.jar to.etc.rr.bench.RouteSome $O/glasgow.ses $N/hole.nets $E/day10/glpv/glasgow.dsn \
  --workers 2 --portfolio 8 --seed 0 > $O/glasgow.log 2>&1 < /dev/null
echo "$1 route rc $?"
$E/day10/check_fixed2.sh $O $E/day10/glpv glasgow > $O/kicad_check.out 2>&1
echo "$1: $(grep -E 'routed,' $O/glasgow.log | cut -d, -f1) | $(grep -E 'hole_clearance|clearance ' $O/kicad_check.out | tr -s ' ' | tr '\n' ';') | $(cat $O/time.txt)"
date > $O/end
