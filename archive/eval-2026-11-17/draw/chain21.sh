#!/bin/bash
# the perturbed bench: today's tree (own-vias fix on) as control, then the price cap 1000 + stall limit 40; 2 jobs each, one after the other
cd REPO; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; J=build/perturb/we-neg.jar
$JAVA -Xmx1g -cp $J to.etc.weaveengine.bench.Perturb --jobs 2 --heap 6g --out build/perturb/U-base > build/perturb/U-base.log 2>&1; echo "$(date +%T) U-base rc $?"
$JAVA -Xmx1g -Dwe.t1.cap=1000 -Dwe.neg.stall=40 -cp $J to.etc.weaveengine.bench.Perturb --jobs 2 --heap 6g --out build/perturb/V-cap1000s40 > build/perturb/V-cap1000s40.log 2>&1; echo "$(date +%T) V rc $?"
