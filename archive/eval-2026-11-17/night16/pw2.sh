#!/bin/bash
# pw2.sh (2026-12-15, a copy of pw.sh: the rr package, JOPTS for -D switches, no time cap) JAR RUN [PAR] [ROUTER ARGS...]: PCBWorld-Bench (D3-A 99 + D3-B 10 boards) with WeaveEngine.
# Per board: our export_dsn.py of the guide board (tracks and vias off, pours kept), DumpRoute, the SES imported
# into a copy of the stripped board, then the benchmark's own score.py (kicad-cli DRC, zones refilled, errors
# only; clean pass = no error and no unconnected item). The benchmark tree is only read.
# Output: build/eval-2026-11-17/pw/RUN/{x,r}/<dir>/..., RUN/score.json, RUN/summary.txt
cd REPO
JAR=$(readlink -f "$1"); RUN=$2; PAR=${3:-8}; shift 3; ARGS="$*"
E=$(readlink -f build/eval-2026-11-17); T=$E/tools; BENCH=~/git/routing/examples/autorouter-bench
B=$BENCH/work/pcbworld; O=$E/pw/$RUN; mkdir -p $O/x $O/r; cp "$JAR" $O/we.jar
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
export O J B T ARGS JOPTS
one() {
  d=$1; s=$O/x/src/$d; x=$O/x/$d; r=$O/r/$d
  mkdir -p $s $x $r
  cp "$B/boards/$d/circuit.reference.kicad_pcb" $s/$d.kicad_pcb; cp "$B/boards/$d/circuit.kicad_pro" $s/$d.kicad_pro
  python3 -I REPO/tools/export_dsn.py $s $d $x > $x/export.log 2>&1 || { echo "$d export-failed"; return; }
  t0=$(date +%s.%N)
  $J $JOPTS -Xmx3g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$x -cp $O/we.jar to.etc.rr.bench.DumpRoute \
     $x/route.json $x/$d.dsn -o $x/$d.ses --workers 2 --portfolio 8 $ARGS > $x/route.log 2>&1; rc=$?
  t1=$(date +%s.%N)
  cp $x/$d.kicad_pcb $r/$d.kicad_pcb; cp $x/$d.kicad_pro $r/$d.kicad_pro
  [ -f $x/$d.ses ] && python3 -I $T/import_ses.py $r/$d.kicad_pcb $x/$d.ses > $r/import.log 2>&1
  printf "%s rc %s %.1fs %s\n" "$d" "$rc" "$(echo "$t1 - $t0" | bc)" "$(grep -m1 'connections routed' $x/route.log | cut -d' ' -f1)"
}
export -f one
python3 -I -c "import json;[print(b['dir']) for b in json.load(open('$B/boards.json'))]" | xargs -P $PAR -I{} bash -c 'one {}' > $O/routes.txt 2>&1
python3 -I $BENCH/pcbworld/score.py $B/boards.json $O/r $O/score.json > $O/score.out 2>&1
tail -2 $O/score.out | tee $O/summary.txt
