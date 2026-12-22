#!/bin/bash
# G (2026-12-14 00:00): rr-dg (the scratch digest after the repair). G1: from a copy of A's round-20 checkpoints
# (--go-on-from: another jar), its own checkpoints kept; G2: from G1's own after-the-repair checkpoints (--go-on,
# the same jar). The digests of the two at the point after the repair, compared.
cd REPO
E=build/eval-2026-11-17; O=$E/day13/mk3; JAR=$E/day13/rr-dg.jar
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
go() { # NAME extra...
  local X=$1; shift
  $J -Drr.digest=$O/$X/digest -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
     -cp $JAR to.etc.rr.bench.DumpRoute $O/$X/m.json boards-large/omnibone-mainboard.dsn -o $O/$X/m.ses \
     --portfolio 1 --workers 2 --seed 0 --checkpoints $O/$X/ck --checkpoint-every 10 "$@" > $O/$X/m.log 2>&1 &
  local pid=$! seen=0
  while kill -0 $pid 2>/dev/null; do
    if [ $X = G1 ] && ! [ -d $O/G1/keep ] && grep -q "^checkpoint: routing 2, variant 0, after the repair" $O/G1/m.log; then
      sleep 5; mkdir -p $O/G1/keep; cp $O/G1/ck/*.ckpt $O/G1/keep/
    fi
    sleep 2
  done
  wait $pid; echo "$(date +%T) $X end $? ($(grep -m1 'connections routed' $O/$X/m.log | cut -c1-20))"
}
mkdir -p $O/G1 $O/G2/ck
go G1 --go-on-from $O/A/keep/routing_2_variant_0_round_20
cp $O/G1/keep/*.ckpt $O/G2/ck/
go G2 --go-on
cmp -s $O/G1/m.ses $O/G2/m.ses && echo "G2 = G1" || echo "G2 differs from G1"
ls $O/G1/digest-* $O/G2/digest-*
