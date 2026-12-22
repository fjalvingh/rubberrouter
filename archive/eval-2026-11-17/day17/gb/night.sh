#!/bin/bash
# night.sh PID (2026-12-17 evening, pere; agreed with the user 20:20): when bench-gb.sh (PID) has ended, one at a time, 4 workers, about 14 GB:
# seed 0 with t9.cutCopper alone; seeds 1 to 4 with giveBack.rest; each from day16-ck's checkpoints after the repair, then KiCad's count
cd REPO; E=build/eval-2026-11-17; G=$E/day17/gb; J=$E/day17/rr-gb2.jar; R=chatelet.local:git/routing/WeaveEngine-java/$E/day16-ck
while kill -0 $1 2>/dev/null; do sleep 5; done
kc() { bash $E/tools/kicad_check.sh $G/$1 $G/$1/mainboard.ses > $G/$1/kicad.out 2>&1; echo "$(date '+%F %T') $1 KiCad: $(grep -h 'error\|ratsnest' $G/$1/kicad.out | tr '\n' ' ' | cut -c1-200)"; }
bash $G/rest.sh cut $J "-Dwe.t9.cutCopper=true" 0; kc cut-s0
for s in 1 2 3 4; do
  mkdir -p $G/go-s$s; scp -q "$R/s$s/keep/after_the_repair/*.ckpt" "$R/s$s/ck/routing1-variant*.ckpt" $G/go-s$s/; scp -q $R/s$s/mainboard.json $G/s$s-was.json
  [ "$(ls $G/go-s$s | wc -l)" = 16 ] && [ -s $G/s$s-was.json ] || { echo "seed $s: checkpoints missing"; continue; }
  bash $G/rest.sh rest $J "-Dwe.giveBack.rest=true" $s; kc rest-s$s
done
echo "$(date '+%F %T') all done"
