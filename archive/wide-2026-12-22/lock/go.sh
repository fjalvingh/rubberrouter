#!/bin/bash
# T43: the mainboard with the designers nine pairs locked (tools/export_dsn.py --lock-nets), seed 0, the defaults, T44s jar
cd $HOME/git/routing/rr-t43/lock
JAVA=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java X=16g HEAT=8 WORKERS=8 bash tools/run_board.sh rr-t44.jar run-s0 $PWD/boards/mainboard-locked.dsn "-Dwe.check.local=true" > run-s0.out 2>&1
date > END
