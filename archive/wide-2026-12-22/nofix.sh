#!/bin/bash
# cm5io: the T45 jar with the pairs stage clearance fix taken out, seeds 0 to 2, side by side
cd $HOME/git/routing/rr-t43
export JAVA=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java X=8g
for s in 0 1 2; do
  SEED=$s bash tools/run_board.sh rr-nofix.jar runs-seeds/nofix-s$s $PWD/boards/cm5io.dsn "-Dwe.pairs.stop=false" > runs-seeds/nofix-s$s.out 2>&1 &
done
wait; date > runs-seeds/NOFIX-END
