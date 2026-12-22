#!/bin/bash
# n3.sh: the night of 2026-12-02 to 03, beside the mainboard chain (mb4.sh, 9.5 GB) and the ulx3s chain (6 GB):
# ulx3s (hole clearance 0.2, we-d4.jar) with the via channels open (margin -0.0005), with and without the exact step,
# and seed 0 at the default margin again (d40-m1s0 read the old 0.25); then the perturbed bench with all of today's defaults.
cd REPO; E=build/eval-2026-11-17; J=$E/night2/we-d4.jar
date +%T
( bash $E/ulx3s/u.sh $J d41-m1s0 "" --seed 0 &
  for s in 0 1 2; do bash $E/ulx3s/u.sh $J d41-n05s$s "" --seed $s --margin -0.0005 & done
  bash $E/ulx3s/u.sh $J d41-n05xs0 "-Dwe.exact=true" --seed 0 --margin -0.0005 &
  wait ) > $E/ulx3s/d41.out 2>&1
date +%T; cat $E/ulx3s/d41.out
W=$J JOBS=5 bash $E/night2/pt.sh Z3-def "" > $E/night2/Z3-def.out 2>&1
date +%T; tail -30 $E/night2/Z3-def.out
