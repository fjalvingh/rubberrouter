#!/bin/bash
# u2.sh DSNDIR JAR NAME "PROPS" [ROUTER ARGS...]: DSNDIR/ulx3s.dsn (a scratch copy of the board with its KiCad files beside it) once, then KiCad's check; one line of result
cd REPO; E=build/eval-2026-11-17; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
DD=$1; JAR=$2; O=$E/ulx3s/$3; P=$4; shift 4; mkdir -p $O; cp $JAR $O/we.jar
/usr/bin/time -v -o $O/time.txt $J $P -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $O/we.jar to.etc.weaveengine.bench.DumpRoute \
  $O/ulx3s.json $DD/ulx3s.dsn -o $O/ulx3s.ses --workers 4 --portfolio 8 "$@" > $O/ulx3s.log 2>&1
bash $E/tools/kicad_check.sh $O $O/ulx3s.ses ulx3s > $O/kicad_check.out 2>&1
echo "$(basename $O): $(grep -m1 'connections routed' $O/ulx3s.log | cut -d' ' -f1) $(grep Elapsed $O/time.txt | awk '{print $NF}') | $(grep -m1 '^measured' $O/ulx3s.log | sed 's/.*smallest gap//' | cut -c1-90) | KiCad: $(grep -E '^error' $O/kicad_check.out | awk '{printf "%s %s, ",$2,$3}') $(grep -m1 ratsnest $O/kicad_check.out)"
