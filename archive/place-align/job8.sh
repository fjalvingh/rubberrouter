#!/bin/bash
# job.sh VALUE SEED BOARD: BOARD placed anew with the chips' price VALUE (off: not aligned) from random start SEED, routed as tools/bench.sh does, checked by KiCad; a line in results.txt
v=$1 s=$2 b=$3; cd ~/git/routing/rr-place-align/repo; O=../route8/$v-$s; r=$O/$b/route; mkdir -p $r
export PATH=$(ls -d ~/.gradle/jdks/eclipse_adoptium-25*/bin | head -1):$PATH
w=; case $v in TL) w=0;; BL) w=1;; BR) w=2;; TR) w=3;; esac; p=${w:+-Dpl.way=$w}
src=boards/$b.kicad_pcb
JAVA_TOOL_OPTIONS="$p -Dpl.seed=$s -Djava.util.concurrent.ForkJoinPool.common.parallelism=4" python3 tools/place_check.py ../capsway.jar $O $src > $O/$b.place.txt 2>&1
d=$O/$b/placed
[ -f $d/$b.dsn ] || { echo "$b $v $s NOT PLACED" >> ../route8/results.txt; exit; }
/usr/bin/time -f "%e s, %M kB" -o $r/time nice java -Dwe.pairs.stop=false -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$r -cp ../trial4.jar \
  to.etc.rr.bench.DumpRoute $r/$b.json $d/$b.dsn -o $r/$b.ses --workers 4 --portfolio 8 --quiet > $r/log 2>&1
tools/kicad_check.sh $r $r/$b.ses $d/$b.kicad_pcb > $r/kicad.txt 2>&1
echo "$b $v $s; $(grep -m1 'connections routed' $r/log | cut -c1-80); $(grep -o '[0-9]* open in [0-9]* nets' $r/kicad.txt); $(tail -1 $r/time); $(grep -o 'taken.*%' $O/$b.place.txt)" >> ../route8/results.txt
