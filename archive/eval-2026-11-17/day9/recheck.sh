#!/bin/bash
# recheck.sh JAR OUT (2026-12-09): the independent check of JAR over the stored sessions: the large boards'
# baselines, the perturbed bench N-def (81) and PCBWorld n5-v46 (109). One line a session in OUT.
cd REPO
D=build/eval-2026-11-17/day9; E=build/eval-2026-11-17
export J="$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -cp $D/tools:$1 to.etc.rr.cli.Recheck"
{
  echo "boards-large/omnibone-mainboard.dsn|$E/mb-n7-d0/mainboard.ses"
  echo "boards-large/omnibone-mainboard.dsn|$E/mb-n7-d1/mainboard.ses"
  echo "boards-large/glasgow.dsn|$E/glasgow-n5-v/glasgow.ses"
  echo "boards-large/ulx3s.dsn|$E/ulx3s/t27-tie/ulx3s.ses"
  echo "boards-large/cparti.dsn|$E/cparti-n5-v/cparti.ses"
  for s in build/perturb/N-def/*.ses; do b=$(basename "$s" .ses); b=${b%%__*}; [ -f "boards/$b.dsn" ] || b=${b//_/ }; echo "boards/$b.dsn|$s"; done
  for x in $E/pw/n5-v46/x/*/; do d=$(basename $x); [ -f $x/$d.ses ] && echo "$x$d.dsn|$x$d.ses"; done
} > $2.list
one() { IFS='|' read -r dsn ses <<< "$1"; $J "$dsn" "$ses" 2>&1 | tail -1; }
export -f one
tr '\n' '\0' < $2.list | xargs -0 -P 3 -I{} bash -c 'one "$1"' _ {} > $2 2>&1
echo "done $(date '+%T'): $(wc -l < $2) lines, $(grep -c ': OK ' $2) OK, $(grep -c VIOLATIONS $2) VIOLATIONS"
