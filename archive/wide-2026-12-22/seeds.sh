#!/bin/bash
# cm5io, the pairs stop off, seeds 1 and 2: the jar before the clearance fix of the pairs stage (rr-t42) and after it (rr-t45), two at a time
cd $HOME/git/routing/rr-t43
export JAVA=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java X=8g
for s in 1 2; do
  for j in t42 t45; do
    SEED=$s bash tools/run_board.sh rr-$j.jar runs-seeds/$j-s$s $PWD/boards/cm5io.dsn "-Dwe.pairs.stop=false" > runs-seeds/$j-s$s.out 2>&1 &
  done
  wait
  tail -n 3 runs-seeds/t42-s$s.out runs-seeds/t45-s$s.out >> runs-seeds/results.txt
done
date > runs-seeds/END
