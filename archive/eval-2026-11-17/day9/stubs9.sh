#!/bin/bash
# stubs9.sh (2026-12-10, in the night the user gave: "The machine is yours till 9:00 tomorrow"): T10's trial on
# the whole mainboard, seed 0, when the night's runs (night9.sh) have ended: --fanout-last -Dwe.planes.stubs=true
# with day9/rr-trial.jar (the tree with plan.PlaneStubs, uncommitted), --heat 8 --workers 8 under -Xmx16g, the
# state check on, as mb-n9-s0. Against mb-n9-l0 (--fanout-last alone: 18 signals open, 157 plane pads without
# room, KiCad 116 open) and mb-n9-d0 (the defaults: 1224 of 1243, KiCad 18 open). One run only: about 18 GB, so
# that it is within the day's limit by itself should it run past 9:00.
cd REPO
E=build/eval-2026-11-17; N=$E/day9; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
avail() { awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo; }
until [ -f $N/night9.end ]; do sleep 20; done
P="-Dwe.planes.stubs=true -Dwe.planes.stubs.debug=true"
O=$E/mb-n9-s0; mkdir -p $O; cp $N/rr-trial.jar $O/rr.jar
echo "$P --fanout-last --seed 0 (heat 8, workers 8, 16g, rr-trial.jar)" > $O/props.txt; git log --oneline -1 > $O/commit.txt; cp $N/rr-trial.diff $O/tree.diff; cp $N/rr-trial-PlaneStubs.java $O/PlaneStubs.java
echo "== stubs9 start $(date '+%F %T'), $(avail) GB available"
/usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true $P -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log \
  -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses \
  --workers 8 --portfolio 8 --heat 8 --seed 0 --fanout-last > $O/mainboard.log 2>&1; echo "$(date +%T) mb-n9-s0 rc $?"
bash $E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
echo "mb-n9-s0: $(grep -E 'connections routed' $O/mainboard.log | cut -d' ' -f1) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ')"
grep -E 'Maximum resident|Elapsed' $O/time.txt
grep -E '^WARNING|-> (OK|VIOLATIONS)|pads joined to their net|plane pads' $O/mainboard.log | cut -c1-240; grep -A12 'commit took' $O/mainboard.log | cut -c1-200
echo "== stubs9 done $(date '+%F %T')"
date > $N/stubs9.end
