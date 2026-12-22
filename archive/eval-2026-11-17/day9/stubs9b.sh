#!/bin/bash
# stubs9b.sh (2026-12-10): when the night's runs have ended, the 51 nets round J1604 once more with the mended
# stub rounds (day9/rr-trial.jar), one variant: whether the rounds end now (j4s with rr-m.jar did not).
cd REPO; N=build/eval-2026-11-17/day9
until [ -f $N/night9.end ]; do sleep 20; done
JAR=$N/rr-trial.jar $N/stubs/sub.sh j4p "-Dwe.planes.stubs=true -Dwe.planes.stubs.debug=true" 0 build/eval-2026-11-17/night8/j1604.nets "--fanout-last --portfolio 1"
date > $N/stubs9b.end
