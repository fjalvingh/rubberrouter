#!/bin/bash
# one.sh NAME "PROPS" SUBSETFILE SEED [HEAT]: one RouteSome run with we-blame.jar into t1/blame/runs/NAME/SUB-sSEED
cd REPO
E=build/eval-2026-11-17; T=$E/t1; B=$T/blame; NAME=$1; PROPS=$2; SUBF=$3; SEED=$4; HEAT=${5:-4}; SUB=$(basename $SUBF .nets)
O=$B/runs/$NAME/$SUB-s$SEED; mkdir -p $O
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e" -o $O/time.txt $J -Xmx${XMX:-4g} -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O $PROPS -cp $B/we-blame.jar:$T/classes2 \
  to.etc.weaveengine.bench.RouteSome $O/out.ses $E/$SUBF boards-large/omnibone-mainboard.dsn --workers 8 --portfolio 8 --heat $HEAT --quiet --seed $SEED > $O/out.log 2>&1
echo "$(date +%T) $NAME $SUB s$SEED rc $?"
