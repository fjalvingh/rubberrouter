#!/bin/bash
# one.sh NAME "PROPS" SUBSETFILE SEED: one RouteSome run of a T1 setting into t1/runs/NAME/SUB-sSEED
cd REPO
E=build/eval-2026-11-17; T=$E/t1; NAME=$1; PROPS=$2; SUBF=$3; SEED=$4; SUB=$(basename $SUBF .nets)
O=$T/runs/$NAME/$SUB-s$SEED; mkdir -p $O
/usr/bin/time -f "%e" -o $O/time.txt java -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O $PROPS -cp $T/we-padedge.jar:$T/classes2 \
  to.etc.weaveengine.bench.RouteSome $O/out.ses $E/$SUBF boards-large/omnibone-mainboard.dsn --workers 8 --portfolio 8 --heat 8 --quiet --seed $SEED > $O/out.log 2>&1
