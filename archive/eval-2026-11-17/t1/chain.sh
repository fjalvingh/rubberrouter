#!/bin/bash
# T1 chain, one step at a time, each started only with enough memory available (no two big JVMs at once)
cd REPO
E=build/eval-2026-11-17; T=$E/t1; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
gate() { # gate NEED_GB
  while true; do a=$(awk '/MemAvailable/ {print int($2/1048576)}' /proc/meminfo); [ "$a" -ge "$1" ] && break; echo "$(date +%T) waiting: $a GB available, need $1"; sleep 120; done
  echo "$(date +%T) start with $(awk '/MemAvailable/ {print int($2/1048576)}' /proc/meminfo) GB available"; }
perturb() { # perturb JAR OUT
  gate 24; mkdir -p $2
  $JAVA -Xmx1g -cp $1 to.etc.weaveengine.bench.Perturb --jobs 3 --heap 6g --out $2 > $2.log 2>&1; echo "$(date +%T) perturb $2 rc $?"; }
mainboard() { # mainboard JAR OUT SEED
  gate 22; mkdir -p $2; cp $1 $2/we.jar; date +%T > $2/start.txt
  /usr/bin/time -v -o $2/time.txt $JAVA -Dwe.check.local=true -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$2 -Xlog:gc:file=$2/gc.log \
    -cp $2/we.jar to.etc.weaveengine.bench.DumpRoute $2/mainboard.json boards-large/omnibone-mainboard.dsn -o $2/mainboard.ses \
    --workers 24 --portfolio 8 --heat 8 --seed $3 > $2/mainboard.log 2>&1; echo "$(date +%T) mainboard $2 rc $?"
  bash $E/tools/kicad_check.sh $2 $2/mainboard.ses > $2/kicad_check.out 2>&1; tail -3 $2/kicad_check.out; }
echo "$(date +%T) chain start"
perturb $T/we-head.jar build/perturb/J-head
perturb $T/we-padedge.jar build/perturb/K-padedge
$JAVA -cp $T/we-head.jar to.etc.weaveengine.bench.Perturb --compare build/perturb/J-head build/perturb/K-padedge > $T/perturb-compare.txt 2>&1; tail -30 $T/perturb-compare.txt
mainboard $T/we-padedge.jar $E/mainboard-pe0 0
mainboard $T/we-padedge.jar $E/mainboard-pe1 1
echo "$(date +%T) chain done"
