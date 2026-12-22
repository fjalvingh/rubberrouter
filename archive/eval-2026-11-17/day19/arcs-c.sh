#!/bin/bash
# arcs-c.sh (2026-12-19 18:20, chatelet): T40, the session's curves as arcs (-Dwe.ses.arcs=true), jar day19/rr-arcs.jar. The routing is the same as
# without (the switch touches the session only), so each run is compared with the run of the same seed. It starts nothing while mbp.sh fills the
# machine (three mainboards are 55 GB of 60): (1) the mainboard whole, seed 0, when mbp.sh's seed 2 has ended (day18/mba-s0 against mbd-s0: KiCad no
# error, 11 open); (2) Glasgow whole, seed 0, when mbp.sh's seeds 3 and 4 have ended too (day17/glasgow-arcs-s0 against glasgow-ot-s0: 9 open),
# and only if it is before 21:00 then (the machine goes off about 0:00; the run takes 2:10 to 3:10). End: day19/arcs-c.end.
cd ~/git/routing/WeaveEngine-java; E=build/eval-2026-11-17; N=$E/day19; echo $$ > $N/arcs-c.pid
( until grep -q '^mbp-s2 ' $E/day18/results.txt; do sleep 60; done
  bash $E/day18/mb.sh mba-s0 $N/rr-arcs.jar "-Dwe.ses.arcs=true" 0 > $N/mba-s0.out 2>&1 ) &
( until grep -q '^mbp-s3 ' $E/day18/results.txt && grep -q '^mbp-s4 ' $E/day18/results.txt; do sleep 60; done
  if [ "$(date +%H%M)" -lt 2100 ]; then cp $N/rr-arcs.jar $E/day17/rr-arcs.jar
    JAR=rr-arcs.jar bash $E/day17/brd2.sh glasgow-arcs-s0 glasgow 20g "-Dwe.pairs.stop=false -Dwe.ses.arcs=true" --workers 8 --portfolio 8 --heat 8 --seed 0 > $N/glasgow-arcs-s0.out 2>&1
  else echo "$(date "+%F %T") Glasgow not started: too late"; fi ) &
wait; echo "$(date "+%F %T") all done" | tee $N/arcs-c.end
