#!/bin/bash
# the repair without its negotiation (negRounds=0), with and without repLegal=try; level, one run at a time under 4 GB, after mainboard-ov0
E=REPO/build/eval-2026-11-17
until grep -q "chain17 done" $E/chain17.out; do sleep 60; done
P='-Dwe.t9.replay=def;n0:negRounds=0;tl:repLegal=try;tn0:repLegal=try,negRounds=0'
for s in 0 1 2; do XMX=4g $E/draw/run.sh we-n0.jar n0 "$P" diag/level.nets $s 8; done
echo "$(date +%T) chain18 done"
