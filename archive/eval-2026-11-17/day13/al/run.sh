#!/bin/bash
# al (2026-12-14 05:15): rr.reset=alone (ctx.alone emptied in-process at the after-the-repair point), from A's round 20.
# 1215/1244 (= mb-ck6) would say ctx.alone, worked out again on the map as it then is, is the fault.
cd REPO
E=build/eval-2026-11-17; O=$E/day13/al
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
$J -Drr.reset=alone -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
   -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/A/m.json boards-large/omnibone-mainboard.dsn -o $O/A/m.ses \
   --portfolio 1 --workers 2 --seed 0 --checkpoints $O/A/ck --go-on-from $E/day13/mk3/A/keep/routing_2_variant_0_round_20 > $O/A/m.log 2>&1
r="$(date +%T) alone: $(grep -m1 'connections routed' $O/A/m.log | cut -c1-20)"
cmp -s $O/A/m.ses $E/mb-ck5/mainboard.ses && r="$r = mb-ck5" || { cmp -s $O/A/m.ses $E/mb-ck6/mainboard.ses && r="$r = mb-ck6 (killed)" || r="$r = neither"; }
echo "$r"
