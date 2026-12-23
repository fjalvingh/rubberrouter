#!/bin/bash
# cm5io with (rr-t45.jar) and without (rr-nofix.jar) the pairs stage clearance fix, seeds 3 to 5; one of each at a time.
# Starts when the seeds 0 to 2 are done (NOFIX-END), for the memory: 9.6 GB a run.
cd $HOME/git/routing/rr-t43
export JAVA=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java X=8g
until [ -f runs-seeds/NOFIX-END ]; do sleep 30; done
for s in 3 4 5; do
  SEED=$s bash tools/run_board.sh rr-t45.jar runs-seeds/t45-s$s $PWD/boards/cm5io.dsn "-Dwe.pairs.stop=false" > runs-seeds/t45-s$s.out 2>&1 &
  SEED=$s bash tools/run_board.sh rr-nofix.jar runs-seeds/nofix-s$s $PWD/boards/cm5io.dsn "-Dwe.pairs.stop=false" > runs-seeds/nofix-s$s.out 2>&1 &
  wait
done
date > runs-seeds/SEEDS2-END
