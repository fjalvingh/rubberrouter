#!/bin/bash
# night.sh: the night of 2026-12-07 to 08 (the user: the machine until 9:00). Beside mb-n7-pa0 (9 GB, started 16:45).
# 1. Glasgow whole with pairs and the three switches, heat 8, 16 GB heap (about 18 GB): rr-passes.jar = 195b257 with
#    again-passes.patch (we.pairs.again.passes: here 1 further routing, not 2, so that it ends by about 06:00).
#    The via as glasgow-n6-l (46, late 8): compare glasgow-n6-l (no pairs) and glasgow-p0 (pairs, the dear via).
# 2. The perturbed bench with rr-195b257.jar: N-def (the new default, 46 pitches; against R-def), N-pairs (pairs on),
#    N-pairs3 (pairs with viaAhead, boneFirst, again). Jobs of 6 GB by the memory available at each set's start.
# 3. When all of it and the mainboard are done and it is before 07:30: fix1/quiet1.sh (the bench's times, one run at a time).
cd REPO; E=build/eval-2026-11-17; N=$E/night7
echo "== start $(date '+%F %T') $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
P3="-Dwe.pairs=true -Dwe.pairs.viaAhead=-0.5 -Dwe.pairs.boneFirst=true -Dwe.pairs.again=true"
H=8 bash $E/night5/brd5.sh $N/rr-passes.jar glasgow-n7-pa glasgow 0 16g "-Dwe.viaPitches=46 -Dwe.viaPitches.late=8 $P3 -Dwe.pairs.again.passes=1 -Dwe.pairs.debug=true" > $N/glasgow-pa.out 2>&1 &
G=$!
sleep 120
pt() { A=$(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo)
  # Glasgow grows to about 18 GB: what it has not yet taken is not available
  GP=$(pgrep -f '^/home.*bin/java.*glasgow-n7-pa/rr.jar' | head -1); if [ -n "$GP" ]; then R=$(awk '/VmRSS/{print int($2/1048576)}' /proc/$GP/status); [ $R -lt 18 ] && A=$((A-18+R)); fi
  J=$(( (A-5)/6 )); [ $J -gt 7 ] && J=7; [ $J -lt 1 ] && J=1
  echo "-- $1: $A GB available, $J jobs"; W=$N/rr-195b257.jar JOBS=$J CTRL="$3" bash $E/fix1/pt.sh "$1" "$2"; }
pt N-def "" R-def
pt N-pairs "-Dwe.pairs=true" N-def
pt N-pairs3 "$P3" "N-def N-pairs"
echo "== sets done $(date '+%F %T')"
wait $G
cut -c1-400 $N/glasgow-pa.out
grep -E "pairs routed again|^ *pair " $E/glasgow-n7-pa/glasgow.log | cut -c1-200
while [ -d /proc/988558 ]; do sleep 60; done
if [ $(date +%H%M) -lt 0730 ]; then bash $E/fix1/quiet1.sh ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" km11g-small omnibone-bareboard ulx3s km11g-big
else echo "== quiet1 not started: $(date +%T) is too late"; fi
echo "== done $(date '+%F %T')"
