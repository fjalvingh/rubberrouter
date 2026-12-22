#!/bin/bash
# quiet.sh BOARD...: each board with base.jar and new5.jar side by side (4 workers each), the time of each (2026-12-06, 21:55:
# the machine free until the night's runs at 22:15)
cd REPO; F=build/eval-2026-11-17/fix1
for b in "$@"; do
  for v in base new5; do
    /usr/bin/time -f "%e s wall, %U s user, %M KB" -o "$F/quiet/$b-$v.time" java -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$F/quiet -cp $F/$v.jar to.etc.rr.bench.DumpRoute "$F/quiet/$b-$v.json" "boards/$b.dsn" -o "$F/quiet/$b-$v.ses" --workers 4 --portfolio 8 --quiet > "$F/quiet/$b-$v.log" 2>&1 &
  done; wait
  echo "$b: $(cmp -s "$F/quiet/$b-base.ses" "$F/quiet/$b-new5.ses" && echo identical || echo DIFFERS); base $(cat "$F/quiet/$b-base.time"); new $(cat "$F/quiet/$b-new5.time"); $(date +%T)"
done
