#!/bin/bash
# fanlast.sh (2026-12-09, 14:45; the user: "Can we not start them now within the daytime memory limit?"): what T10
# could gain at most. The whole mainboard at the defaults with --fanout-last (no plane via stands on the board
# while the signals are routed; the vias are placed afterwards where the traces left room), seeds 0 and 1:
# mb-n9-l0 / -l1, against mb-n7-d0 / -d1 (and tonight's mb-n9-d0 / -d1). To read: the signals open (KiCad's count
# by net, the router's why) and the plane pads that then get no via. day9/rr-h.jar (34a6330). In the daytime
# limit: --heat 4 under -Xmx8g (mb-n6-a0: 3:03, 9.4 GB resident), ONE AFTER THE OTHER, about 6 hours in all.
# (Heat 4 gives the routing of heat 8 as long as no variant of the first heat connects everything.)
cd REPO
E=build/eval-2026-11-17; N=$E/day9; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
avail() { awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo; }
mb() { # NAME SEED ARGS
  O=$E/$1; mkdir -p $O; cp $N/rr-h.jar $O/rr.jar; echo "$3 --seed $2 (heat 4, 8g, rr-h.jar)" > $O/props.txt; git log --oneline -1 > $O/commit.txt
  echo "$(date +%T) start $1 ($(avail) GB available)"
  /usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log \
    -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses \
    --workers 4 --portfolio 8 --heat 4 --seed $2 $3 > $O/mainboard.log 2>&1; echo "$(date +%T) $1 rc $?"
  bash $E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
  echo "$1: $(grep -E 'connections routed' $O/mainboard.log | cut -d' ' -f1) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ')"
  grep -E 'Maximum resident|Elapsed' $O/time.txt
  grep -E '^WARNING|-> (OK|VIOLATIONS)' $O/mainboard.log | cut -c1-200; grep -A12 'commit took' $O/mainboard.log | cut -c1-200; }
echo "== fanlast start $(date '+%F %T'), $(avail) GB available"
mb mb-n9-l0 0 "--fanout-last"
mb mb-n9-l1 1 "--fanout-last"
echo "== fanlast done $(date '+%F %T')"
date > $N/fanlast.end
