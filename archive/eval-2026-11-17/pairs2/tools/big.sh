#!/bin/bash
# big.sh: the 135-net subset (the rule cases' nets and the pair nets), baseline and final jar at once,
# with the local state check on as the mainboard run has it.
W=REPO/.claude/worktrees/agent-aef26997005e8158a
P=REPO/build/eval-2026-11-17/pairs2
cd "$W" || exit 1
JOPTS=-Dwe.check.local=true bash build/scratch/some.sh big-base "$P/we-base.jar" build/scratch/classesBase build/scratch/rule-pairs.nets &
JOPTS=-Dwe.check.local=true bash build/scratch/some.sh big-new "$P/we-pairs2.jar" build/scratch/classes build/scratch/rule-pairs.nets &
wait
echo big done >> "$P/done-some.txt"
