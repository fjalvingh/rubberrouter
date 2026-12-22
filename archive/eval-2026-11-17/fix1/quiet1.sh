#!/bin/bash
# quiet1.sh BOARD...: each board with base.jar (c7eb7ea) and then new5.jar (0c584cd), one run at a time on a quiet
# machine (the timing the review's speed fixes still owe): wall and user time of each, and whether the SES are the same
cd REPO; F=build/eval-2026-11-17/fix1; mkdir -p $F/quiet1
for b in "$@"; do
  for v in base new5; do
    /usr/bin/time -f "%e s wall, %U s user, %M KB" -o "$F/quiet1/$b-$v.time" java -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$F/quiet1 -cp $F/$v.jar to.etc.rr.bench.DumpRoute "$F/quiet1/$b-$v.json" "boards/$b.dsn" -o "$F/quiet1/$b-$v.ses" --workers 4 --portfolio 8 --quiet > "$F/quiet1/$b-$v.log" 2>&1
  done
  echo "$b: $(cmp -s "$F/quiet1/$b-base.ses" "$F/quiet1/$b-new5.ses" && echo identical || echo DIFFERS); base $(cat "$F/quiet1/$b-base.time"); new $(cat "$F/quiet1/$b-new5.time"); load $(cut -d' ' -f1 /proc/loadavg); $(date +%T)"
done
