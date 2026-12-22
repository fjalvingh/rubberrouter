#!/bin/bash
# run.sh (2026-12-16, on chatelet): the mainboard baseline of HEAD 0c107d7 (repSettle the default; rr.jar), seeds 0 to 4,
# as night16's mb-on-sN (pairs on, --portfolio 8 --workers 8 --heat 8, -Xmx16g, about 18 GB, 2:25 two at once on
# chatelet), two at a time, with checkpoints: routing 2's at repair round 1 and after the repair kept per variant (the
# starting points of repair experiments). Expected byte for byte as mb-on-sN; KiCad's count of each SES at its end.
cd REPO
E=build/eval-2026-11-17; O=$E/day16-ck; T=$E/tools
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
run() { # $1 seed
  local D=$O/s$1; mkdir -p $D/ck $D/keep
  /usr/bin/time -v -o $D/time.txt $J -Dwe.check.local=true -Dwe.pairs=true -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D \
     -Xlog:gc:file=$D/gc.log -cp $O/rr.jar to.etc.rr.bench.DumpRoute $D/mainboard.json boards-large/omnibone-mainboard.dsn -o $D/mainboard.ses \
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
  echo "$(date '+%F %T') seed $1 end $rc: $(grep -m1 'connections routed' $D/mainboard.log | cut -c1-60), $(grep -E 'Elapsed|Maximum res' $D/time.txt | awk -F': ' '{printf "%s ", $2}')"
  bash $T/kicad_check.sh $D $D/mainboard.ses > $D/kicad.out 2>&1
  echo "$(date '+%F %T') seed $1 KiCad: $(tail -3 $D/kicad.out | tr '\n' ' ' | cut -c1-300)"
}
echo "$(date '+%F %T') start, $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
run 0 & sleep 60; run 1 & wait
run 2 & sleep 60; run 3 & wait
run 4
echo "$(date '+%F %T') all done"
