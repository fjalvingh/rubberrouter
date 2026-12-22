#!/bin/bash
# sw.sh JAR OUT BOARD [PAR]: one bench board once per T18 switch (defaults, the old defaults, each switch alone,
# all together), with stage times: what each switch costs in time, vias and copper. PAR configurations at once.
cd REPO; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
JAR=$1; OUT=$2; B=$3; PAR=${4:-2}; mkdir -p $OUT; cp $JAR $OUT/we.jar
export J OUT B
run() { n=$1; props=$2; args=$3
  t0=$(date +%s.%N)
  $J $props -Dwe.stageTimes=true -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$OUT -cp $OUT/we.jar to.etc.weaveengine.bench.DumpRoute \
    "$OUT/$n.json" "boards/$B.dsn" -o "$OUT/$n.ses" --workers 4 --portfolio 8 $args > "$OUT/$n.log" 2>&1
  printf "%-9s %6.0f s  %s\n" $n "$(echo "$(date +%s.%N) - $t0" | bc)" "$(grep -m1 'connections routed' $OUT/$n.log | cut -d'>' -f1)"; }
export -f run
R="-Dwe.inflateRound=8 -Dwe.inflateRoundAll=true"
{ echo "def||"
  echo "old|-Dwe.severity=false -Dwe.bridge=false -Dwe.exact.early=false|"
  echo "exact|-Dwe.exact=true|"
  echo "padArcs|-Dwe.padArcs=true|"
  echo "exitEdge|-Dwe.exitEdge=true|"
  echo "round|$R|"
  echo "m1||--margin 0.001"
  echo "all|-Dwe.exact=true -Dwe.padArcs=true -Dwe.exitEdge=true $R|--margin 0.001"
} | xargs -P $PAR -d '\n' -I{} bash -c 'IFS="|" read n p a <<< "{}"; run "$n" "$p" "$a"' | tee $OUT/times.txt
