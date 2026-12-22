#!/bin/bash
# T9, the repair: neighbours give way (repRip=excess), violators first (repOrder=viol); replays on one input
R=REPO/build/eval-2026-11-17/draw/run.sh
P='-Dwe.t9.replay=def;ex:repRip=excess;vo:repOrder=viol;both:repRip=excess,repOrder=viol'
$R we-rr.jar rr "$P" diag/level.nets 0 8 & $R we-rr.jar rr "$P" diag/level.nets 1 8 & $R we-rr.jar rr "$P" diag/level.nets 2 8 &
XMX=8g $R we-rr.jar rr "$P" t1/union.nets 0 8 &
wait
echo "$(date +%T) chain10 done"
