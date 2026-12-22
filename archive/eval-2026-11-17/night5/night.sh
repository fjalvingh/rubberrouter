#!/bin/bash
# night.sh: the night of 2026-12-05 to 06 (from 22:15; no new step after 07:00). Jar night5/rr-v.jar = the defaults of
# 2026-12-05 evening (giveBack.drawn, planes.join, atRule on) + -Dwe.viaPitches=N (T26: a via costs N median pad
# pitches in the search; off = 170). Every set against a control of the same jar without the switch:
#   1. PCBWorld (8 jobs): n5-def, n5-v46, n5-v30, n5-v70; beside it ulx3s with v46 (control: scratchpad/pic/ulx3s)
#   2. the mainboard, seeds 0 and 1, control and v46 (46 pitches = 30 mm there): four side by side, 8 GB, heat 4
#   3. the perturbed bench (7 jobs of 6 GB): Z5-def, Z5-v46, Z5-v30, Z5-v70
#   4. Glasgow (16 GB, heat 8) and CPArti (8 GB): control and v46, seed 0
cd REPO; E=build/eval-2026-11-17; N=$E/night5; JAR=$N/rr-v.jar
UNTIL=$(date -d "2026-12-06 07:00" +%s)
say() { echo "== $1 $(date '+%F %T') $(free -g | awk 'NR==2{print $7" GB free"}')"; }
late() { [ $(date +%s) -gt $UNTIL ] && { echo "-- $1 left out: past 07:00"; return 0; }; return 1; }
say start
# 1. PCBWorld, and ulx3s v46 beside it
say "pcbworld + ulx3s v46"
S=/tmp/claude-1000/s/894041281672/scratchpad/pic; U=$E/ulx3s/n5-v46; mkdir -p $U
( /usr/bin/time -v -o $U/time.txt ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Dwe.viaPitches=46 -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$U \
    -cp $JAR to.etc.rr.bench.DumpRoute $U/ulx3s.json boards-large/ulx3s.dsn -o $U/ulx3s.ses --workers 4 --portfolio 8 > $U/ulx3s.log 2>&1
  bash $E/tools/kicad_check.sh $U $U/ulx3s.ses ulx3s > $U/kicad_check.out 2>&1 ) &
for cfg in "n5-def|" "n5-v46|-Dwe.viaPitches=46" "n5-v30|-Dwe.viaPitches=30" "n5-v70|-Dwe.viaPitches=70"; do IFS='|' read n p <<< "$cfg"
  JAVA_TOOL_OPTIONS="$p" bash $E/pw/pw3.sh $JAR $n 8 > $N/pw-$n.out 2>&1; [ $n != n5-def ] && python3 $E/t18/pwcmp.py n5-def $n; done
wait
echo "-- ulx3s v46: $(grep 'connections routed' $U/ulx3s.log | cut -c1-120) | $(grep -E 'ratsnest' $U/kicad_check.out) | $(grep -E 'Elapsed' $U/time.txt)"
echo "-- ulx3s control: $(grep 'connections routed' $S/ulx3s/ulx3s.log | cut -c1-120) | $(grep -E 'ratsnest' $S/ulx3s/kicad_check.out)"
# 2. the mainboard: four side by side (about 4:20), or two and two if memory is short
late mainboard || { say mainboard
  runs="mb-n5-c0:0: mb-n5-v0:0:-Dwe.viaPitches=46 mb-n5-c1:1: mb-n5-v1:1:-Dwe.viaPitches=46"
  if [ $(free -g | awk 'NR==2{print $7}') -ge 42 ]; then
    for r in $runs; do IFS=: read n s p <<< "$r"; bash $E/t28/mbx.sh $JAR $n "$p" --seed $s > $N/$n.out 2>&1 & done; wait
  else
    for pair in "mb-n5-c0:0: mb-n5-v0:0:-Dwe.viaPitches=46" "mb-n5-c1:1: mb-n5-v1:1:-Dwe.viaPitches=46"; do
      for r in $pair; do IFS=: read n s p <<< "$r"; bash $E/t28/mbx.sh $JAR $n "$p" --seed $s > $N/$n.out 2>&1 & done; wait; done
  fi
  bash $E/t28/sum.sh mb-n5-c0 mb-n5-v0 mb-n5-c1 mb-n5-v1 2>&1; }
# 3. the perturbed bench, each against Z5-def
for cfg in "Z5-def|" "Z5-v46|-Dwe.viaPitches=46" "Z5-v30|-Dwe.viaPitches=30" "Z5-v70|-Dwe.viaPitches=70"; do IFS='|' read n p <<< "$cfg"
  late "perturbed $n" && continue; say "perturbed $n"
  W=$JAR JOBS=7 CTRL=Z5-def bash $N/pt5.sh $n "$p" > $N/$n.out 2>&1; tail -3 $N/$n.out
  [ $n != Z5-def ] && { python3 $E/tools/psum.py Z5-def $n > $N/$n-psum.out 2>&1; python3 $E/tools/pall.py Z5-def $n > $N/$n-pall.out 2>&1; cat $N/$n-psum.out $N/$n-pall.out | cut -c1-240; }; done
# 4. Glasgow and CPArti, control and v46
late "glasgow cparti" || { say "glasgow cparti"
  H=8 bash $N/brd5.sh $JAR glasgow-n5-c glasgow 0 16g "" > $N/glasgow-c.out 2>&1 &
  H=8 bash $N/brd5.sh $JAR glasgow-n5-v glasgow 0 16g "-Dwe.viaPitches=46" > $N/glasgow-v.out 2>&1 &
  bash $N/brd5.sh $JAR cparti-n5-c cparti 0 8g "" > $N/cparti-c.out 2>&1; bash $N/brd5.sh $JAR cparti-n5-v cparti 0 8g "-Dwe.viaPitches=46" > $N/cparti-v.out 2>&1; wait
  cat $N/glasgow-c.out $N/glasgow-v.out $N/cparti-c.out $N/cparti-v.out | cut -c1-300; }
say done
