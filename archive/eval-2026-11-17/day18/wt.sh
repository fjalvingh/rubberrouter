#!/bin/bash
# wt.sh NAME: when the mainboard run NAME has its line in day18/results.txt (its end), the pass by the tool on it and KiCad's check (tidied.sh)
cd REPO; D=build/eval-2026-11-17/day18
until grep -q "^$1 rc" $D/results.txt 2>/dev/null; do sleep 30; done
grep "^$1 rc" $D/results.txt | cut -c1-600
bash $D/tidied.sh $1
