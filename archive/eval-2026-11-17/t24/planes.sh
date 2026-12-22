#!/bin/bash
# planes.sh RUNDIR [BOARD] [JAR]: the plane nets' groups of a routed ulx3s-style run, by plan.Planes and by KiCad (kicad/conn.txt)
cd REPO; T=build/eval-2026-11-17/t24; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin
R=$1; B=${2:-ulx3s}; JAR=${3:-$T/we-c2.jar}; S=$(ls $R/*.ses | head -1); D=${DSN:-boards-large/$B.dsn}
$J/java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T -cp $T/cls:$JAR to.etc.weaveengine.PlanesOf $D $S 2>&1 | cut -c1-200
echo "  KiCad: $(grep -m1 ratsnest $R/kicad/conn.txt)"; awk 'NR>1 && $2 ~ /^[0-9]+$/ {printf "    %s %s open\n", $1, $2}' $R/kicad/conn.txt | head -400
