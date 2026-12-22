#!/bin/bash
# slot.sh (2026-12-18, 01:05): one 6 GB run at a time beside the two mainboard runs (an ollama of the user's takes up to 9 GB since 00:44):
# the mainboard's pairs stage alone, seed 1, with the tidying on; ulx3s whole, seeds 0 to 2, the tidying on in the router; the pairs stage with it off
cd REPO; E=build/eval-2026-11-17; D=$E/day18; mkdir -p $D/st1; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
st1() { t=$1; P=$2
  /usr/bin/time -f "%e s %M KB" -o $D/st1/mb-$t.time $J -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -Dwe.pairs.only=true $P -cp $D/rr-p10.jar to.etc.rr.bench.DumpRoute $D/st1/mb-$t.json boards-large/omnibone-mainboard.dsn -o $D/st1/mb-$t.ses --workers 4 --portfolio 8 --seed 1 > $D/st1/mb-$t.log 2>&1 < /dev/null
  echo "$(date +%T) pairs stage $t: $(cat $D/st1/mb-$t.time) | $(grep -a -o 'laid alone first: [0-9]* of [0-9]*' $D/st1/mb-$t.log | head -1) | $(grep -a 'tidy:' $D/st1/mb-$t.log | sort | uniq -c | tr '\n' ';' | cut -c1-300)"; }
st1 on "-Dwe.tidy=true"
for s in 0 1 2; do bash $D/ul.sh ult-s$s $D/rr-p12.jar "-Dwe.tidy=true" $s; done
st1 off ""
echo "$(date +%T) slot done"
