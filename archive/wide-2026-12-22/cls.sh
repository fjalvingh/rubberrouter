#!/bin/bash
# stm32h7-hdmi-sodimm once more, with the net class matching mended (2026-12-22)
cd $HOME/git/routing/rr-t43
JAVA=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java X=8g bash tools/run_board.sh rr-cls.jar runs-cls/stm32h7-hdmi-sodimm $PWD/boards/stm32h7-hdmi-sodimm.dsn "" > cls.out 2>&1
date > CLS-END
