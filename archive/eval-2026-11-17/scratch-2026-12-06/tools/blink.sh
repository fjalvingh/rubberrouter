#!/bin/bash
# blink.sh NAME "PROPS": blinkSP1's perturbed set alone (2 jobs of 4 GB) into build/perturb/NAME
cd REPO; O=build/perturb/$1; mkdir -p $O
/home/USER/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java $2 -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp ${W:-build/eval-2026-11-17/night5/rr-v.jar} to.etc.rr.bench.Perturb --boards blinkSP1 --jobs 2 --heap 4g --out $O > $O.log 2>&1
echo "$1: $(tail -1 $O.log)"
