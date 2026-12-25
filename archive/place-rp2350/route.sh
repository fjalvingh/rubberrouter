#!/bin/bash
# route.sh NAME: the placement NAME routed with the bench's settings, checked by KiCad; a line in results.txt
n=$1; b=rp2350-pico2-bb48; d=$E/$n/$b/placed; r=$E/$n/route; mkdir -p $r; cd "$E/../.."
/usr/bin/time -f "%e s wall, %M kB" -o $r/time java -Dwe.pairs.stop=false -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$r -cp $E/../place-8/rr.jar \
  to.etc.rr.bench.DumpRoute $r/b.json $d/$b.dsn -o $r/b.ses --workers 4 --portfolio 8 --quiet > $r/log 2>&1
tools/kicad_check.sh $r $r/b.ses $d/$b.kicad_pcb > $r/kicad.txt 2>&1
echo "$n; $(grep -m1 'connections routed' $r/log | cut -c1-90); $(grep -o '[0-9]* open in [0-9]* nets' $r/kicad.txt); $(tail -1 $r/time)" >> $E/results.txt
