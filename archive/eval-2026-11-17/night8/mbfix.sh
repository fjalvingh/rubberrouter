#!/bin/bash
# mbfix.sh (2026-12-09, 08:00; the user: runs past 09:00 at most 16 to 18 GB): mb-n8-k1 and -k3 again on rr-neck2.jar
# (the pair check draws a wide net not yet split narrow in its neck), as mb-n8-f1, -f3, one at a time; the
# first next to mbneck2.sh's last run until 09:00.
cd REPO
E=build/eval-2026-11-17; N=$E/night8; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
avail() { awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo; }
mb() { # NAME SEED PROPS
  O=$E/$1; mkdir -p $O; cp $N/rr-neck2.jar $O/rr.jar; echo "$3 --seed $2 (heat 8, 16g)" > $O/props.txt; git log --oneline -1 > $O/commit.txt
  echo "$(date +%T) start $1 ($(avail) GB available)"
  /usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true $3 -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log \
    -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses \
    --workers 4 --portfolio 8 --heat 8 --seed $2 > $O/mainboard.log 2>&1; echo "$(date +%T) $1 rc $?"
  bash $E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
  echo "$1: $(grep -E 'connections routed' $O/mainboard.log | cut -d' ' -f1) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ')"
  grep -E '^ +\S[^:]*: routed as a pair|^ +\S[^:]*: (routed as two|not routed)' $O/mainboard.log | sed 's/^ *//' | cut -c1-110
  grep -E 'Maximum resident|Elapsed' $O/time.txt; }
P="-Dwe.pairs=true -Dwe.pairs.debug=true"
for s in 1 3; do mb mb-n8-f$s $s "$P -Dwe.pairs.neck=true"; done
echo "== mbfix done $(date '+%F %T')"
