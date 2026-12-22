#!/bin/bash
# cmp.sh X TAG: X's kept checkpoint TAG against A's (routing 2's file), by the scratch CkDiff4.
cd REPO; M=build/eval-2026-11-17/day13/mk3; C=/tmp/claude-1000/s/877491793079/scratchpad/ckdiff
~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx14g -cp $C/c10:$M/../rr-c10.jar to.etc.rr.plan.CkDiff4 \
  $M/A/keep/$2/routing2-variant0.ckpt $M/$1/keep/$2/routing2-variant0.ckpt
