#!/bin/bash
# final.sh: the subset runs of the report, one after the other, with the baseline and the final jar.
W=REPO/.claude/worktrees/agent-aef26997005e8158a/build/scratch
P=REPO/build/eval-2026-11-17/pairs2
BASE=$P/we-base.jar
NEW=$P/we-pairs2.jar
cd "$W/../.." || exit 1
bash build/scratch/compile.sh "$BASE" build/scratch/classesBase
bash build/scratch/compile.sh "$NEW" build/scratch/classes
# the 18 pair nets, as asked
bash build/scratch/some.sh f18-base "$BASE" build/scratch/classesBase build/scratch/pairs.nets
bash build/scratch/some.sh f18-new "$NEW" build/scratch/classes build/scratch/pairs.nets
bash build/scratch/some.sh f18-new-off "$NEW" build/scratch/classes build/scratch/pairs.nets --no-pairs
# with one net of the default class, which makes the subset's clearances consistent
bash build/scratch/some.sh f19-base "$BASE" build/scratch/classesBase build/scratch/pairs19.nets
bash build/scratch/some.sh f19-new "$NEW" build/scratch/classes build/scratch/pairs19.nets
bash build/scratch/some.sh f19-new-again "$NEW" build/scratch/classes build/scratch/pairs19.nets
bash build/scratch/some.sh f19-new-off "$NEW" build/scratch/classes build/scratch/pairs19.nets --no-pairs
for pair in "f18-base f18-new-off" "f19-base f19-new-off" "f19-new f19-new-again"; do
  set -- $pair
  if cmp -s "$P/$1/out.ses" "$P/$2/out.ses"; then echo "identical: $1 $2"; else echo "DIFFERENT: $1 $2"; fi
done > "$P/final-cmp.txt"
echo final done >> "$P/done-some.txt"
