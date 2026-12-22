#!/bin/bash
# T9: violators first in the repair (repOrder=viol), union subset seeds 1 and 2
R=REPO/build/eval-2026-11-17/draw/run.sh
P='-Dwe.t9.replay=def;vo:repOrder=viol'
XMX=8g $R we-rr.jar rr "$P" t1/union.nets 1 8 & XMX=8g $R we-rr.jar rr "$P" t1/union.nets 2 8 &
wait
echo "$(date +%T) chain11 done"
