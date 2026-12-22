#!/bin/bash
# f2.sh (2026-12-17): rr-f2.jar (channel falls back to ordinary ends where it would leave a pair out), stage 1:
# Glasgow with channel+outward+portLeads seed 0 (against pere p-s0, rr-o6), the mainboard with all four and channel alone
cd ~/git/routing/WeaveEngine-java/build/eval-2026-11-17/day17
T="-Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true"
J=build/eval-2026-11-17/day17/rr-f2.jar
bash st1.sh g-f2 glasgow $J "$T" --seed 0 &
bash st1.sh mb-f2 omnibone-mainboard $J "$T -Dwe.pairs.moveVias=true" --seed 0 &
bash st1.sh mb-f2c omnibone-mainboard $J "-Dwe.pairs.channel=true" --seed 0 &
wait; echo done
