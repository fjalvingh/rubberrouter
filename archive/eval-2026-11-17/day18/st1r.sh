#!/bin/bash
# st1r.sh (2026-12-18, chatelet): the mainboard's pairs laid alone (-Dwe.pairs.only), jar rr-o2.jar (offPads leaves thermal pads alone), one at a time (8 GB):
# offPads on plain; then how sure the nine pairs are: four stirrings (h_weight 0.95, 1.05; pres_growth 1.425, 1.575), offPads off, then on.
# One line a run in day18/st1r.txt; end: day18/st1r.end.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
one() { name=$1; sw=$2; shift 2; O=$N/st1r/$name; mkdir -p $O
  $J -Dwe.planes.offPads=$sw -Dwe.pairs.only=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $N/rr-o2.jar to.etc.rr.bench.DumpRoute \
    $O/mb.json boards-large/omnibone-mainboard.dsn -o $O/mb.ses --workers 8 --portfolio 8 --heat 8 --seed 0 "$@" > $O/mb.log 2>&1 < /dev/null
  echo "$(date '+%T') $name: $(grep -a -o 'laid alone first[^;]*' $O/mb.log | head -1) | $(grep -a -c 'unrouted: ' $O/mb.log) unrouted | $(grep -a '^  /.*not laid as a pair\|^  [A-Z_]*.*not laid as a pair' $O/mb.log | cut -c1-110 | tr '\n' ';')" >> $N/st1r.txt; }
one on-base true
for sw in false true; do t=off; [ $sw = true ] && t=on
  one $t-h0.95 $sw --cost h_weight=0.95; one $t-h1.05 $sw --cost h_weight=1.05; one $t-g1.425 $sw --cost pres_growth=1.425; one $t-g1.575 $sw --cost pres_growth=1.575
done
echo done > $N/st1r.end
