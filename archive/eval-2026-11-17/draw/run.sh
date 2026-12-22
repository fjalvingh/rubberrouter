#!/bin/bash
# run.sh JAR NAME "PROPS" NETSFILE SEED [HEAT] : RouteSome on the mainboard into draw/runs/NAME/SUB-sSEED (XMX, default 4g)
cd REPO
E=build/eval-2026-11-17; D=$E/draw; JAR=$1; NAME=$2; PROPS=$3; SUBF=$4; SEED=$5; HEAT=${6:-8}; SUB=$(basename $SUBF .nets)
O=$D/runs/$NAME/$SUB-s$SEED; mkdir -p $O
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e" -o $O/time.txt $J -Xmx${XMX:-4g} -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O $PROPS -cp $D/$JAR:$E/t1/classes3 \
  to.etc.weaveengine.bench.RouteSome $O/out.ses $E/$SUBF boards-large/omnibone-mainboard.dsn --workers 8 --portfolio 8 --heat $HEAT --quiet --seed $SEED > $O/out.log 2>&1
echo "$(date +%T) $NAME $SUB s$SEED rc $? $(cat $O/time.txt)s"
