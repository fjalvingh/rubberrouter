#!/bin/bash
# night.sh (the night of 2026-12-14 to 15, pere; the user: the machine until 08:30).
# 1. The mainboard baseline of HEAD (b13826b, rr.jar = day14/pt/rr-fix.jar) on pere, seeds 0 to 4, as day14/base (pairs
#    on, price 10, --portfolio 8 --workers 8 --heat 8, -Xmx16g, about 18 GB and 1:40 a seed), two at a time; each seed's
#    routing 2 checkpoints at repair round 1 and after the repair kept (starting points of T9 / T7 experiments), and
#    KiCad's count of each SES when it ends.
# 2. Then, if before 07:30, the bench boards one at a time on the quiet machine (pere's times of the bench).
cd REPO
E=build/eval-2026-11-17; O=$E/night15; T=$E/tools
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
run() { # $1 seed
  local D=$O/s$1; mkdir -p $D/ck $D/keep
  /usr/bin/time -v -o $D/time.txt $J -Dwe.check.local=true -Dwe.pairs=true -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D \
     -cp $O/rr.jar to.etc.rr.bench.DumpRoute $D/mainboard.json boards-large/omnibone-mainboard.dsn -o $D/mainboard.ses \
     --portfolio 8 --workers 8 --heat 8 --seed $1 --checkpoints $D/ck --checkpoint-every 10 > $D/mainboard.log 2>&1 < /dev/null &
  local pid=$! seen=0
  while kill -0 $pid 2>/dev/null; do
    n=$(grep -c "^checkpoint: routing" $D/mainboard.log)
    while [ $seen -lt $n ]; do
      seen=$((seen+1))
      line=$(grep "^checkpoint: routing" $D/mainboard.log | sed -n "${seen}p")
      if [[ "$line" =~ ^checkpoint:\ routing\ 2,\ variant\ ([0-9]+),\ (repair\ round\ 1|after\ the\ repair): ]]; then
        v=${BASH_REMATCH[1]}; tag=$(echo "${BASH_REMATCH[2]}" | tr ' ' '_')
        mkdir -p $D/keep/$tag; cp $D/ck/routing2-variant$v.ckpt $D/keep/$tag/
      fi
    done
    sleep 1
  done
  wait $pid; local rc=$?
  echo "$(date +%T) seed $1 end $rc: $(grep -m1 'connections routed' $D/mainboard.log | cut -c1-60), $(grep -E 'Elapsed|Maximum res' $D/time.txt | awk -F': ' '{printf "%s ", $2}')"
  bash $T/kicad_check.sh $D $D/mainboard.ses > $D/kicad.out 2>&1
  echo "$(date +%T) seed $1 KiCad: $(tail -3 $D/kicad.out | tr '\n' ' ' | cut -c1-300)"
}
echo "$(date +%T) start, $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
run 0 & sleep 60; run 1 & wait
run 2 & sleep 60; run 3 & wait
run 4
echo "$(date +%T) mainboard done"
if [ $(date +%H%M) -lt 0730 ]; then
  Q=$O/quiet; mkdir -p $Q
  for b in ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s; do
    /usr/bin/time -f "%e s wall, %U s user, %M KB" -o "$Q/$b.time" $J -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$Q \
      -cp $O/rr.jar to.etc.rr.bench.DumpRoute "$Q/$b.json" "boards/$b.dsn" -o "$Q/$b.ses" --workers 4 --portfolio 8 --quiet > "$Q/$b.log" 2>&1 < /dev/null
    echo "$b: $(cat "$Q/$b.time"); load $(cut -d' ' -f1 /proc/loadavg); $(date +%T)"
  done
else echo "quiet bench not started: $(date +%T) is too late"; fi
echo "$(date +%T) all done"
