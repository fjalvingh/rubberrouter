#!/bin/bash
# cp.sh (2026-12-17): after bench.sh, CPArti whole with channel, outward, portLeads and moveVias (rr-m.jar, 12 GB,
# 8 workers), and without moveVias (its pair then not laid: the run stops after its pairs, as night18)
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day17
while kill -0 $(cat $N/bench.pid) 2>/dev/null; do sleep 30; done
JAR=rr-m.jar bash $N/brd2.sh cparti-m cparti 12g "-Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true -Dwe.pairs.moveVias=true" --workers 8 --portfolio 8
echo done
