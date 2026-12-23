#!/bin/bash
# cm5io with the clearance of other classes kept in the pairs first stage, and the net class matching (2026-12-22); the stop off
cd $HOME/git/routing/rr-t43
JAVA=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java X=8g bash lock/tools/run_board2.sh rr-pc.jar runs-pc/cm5io $PWD/boards/cm5io.dsn "-Dwe.pairs.stop=false" > pc.out 2>&1
date > PC-END
