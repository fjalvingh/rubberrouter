#!/bin/bash
# route.sh NAME DSN-DIR BOARD [ARGS]: the placed board routed with the bench's settings, checked by KiCad; a line in results.txt
# (archive/place-ulx3s/route.sh, with the same router's jar: runs/place-8/rr.jar)
n=$1; d=$2; b=$3; shift 3; E=$(cd "$(dirname "$0")" && pwd); r=$E/route-$n; mkdir -p $r; cd "$E/../.."
/usr/bin/time -f "%e s wall, %M kB" -o $r/time java -Dwe.pairs.stop=false -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$r -cp $E/../place-8/rr.jar \
  to.etc.rr.bench.DumpRoute $r/b.json $d/$b.dsn -o $r/b.ses --workers 4 "$@" --quiet > $r/log 2>&1
tools/kicad_check.sh $r $r/b.ses $d/$b.kicad_pcb > $r/kicad.txt 2>&1
echo "$n; $(grep -m1 'connections routed' $r/log | cut -c1-90 | sed 's# -> /.*##'); $(grep -o '[0-9]* open in [0-9]* nets' $r/kicad.txt); $(grep -h 'dog-bone vias under' $r/log | cut -c1-60); $(tail -1 $r/time)" >> $E/results.txt
