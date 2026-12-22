#!/bin/bash
# after.sh: when the night is done (night.out says "== done"), ulx3s with -Dwe.tieDeclared=true (T27), seed 0, then KiCad's check
cd REPO; E=build/eval-2026-11-17; N=$E/night5
until grep -q '^== done' $N/night.out 2>/dev/null; do sleep 60; done
U=$E/ulx3s/t27-tie; mkdir -p $U
/usr/bin/time -v -o $U/time.txt ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Dwe.tieDeclared=true -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$U \
  -cp $N/rr-t27.jar to.etc.rr.bench.DumpRoute $U/ulx3s.json boards-large/ulx3s.dsn -o $U/ulx3s.ses --workers 4 --portfolio 8 > $U/ulx3s.log 2>&1
bash $E/tools/kicad_check.sh $U $U/ulx3s.ses ulx3s > $U/kicad_check.out 2>&1
echo "$(date +%T) t27-tie: $(grep 'connections routed' $U/ulx3s.log | cut -c1-120) | $(grep ratsnest $U/kicad_check.out)"
