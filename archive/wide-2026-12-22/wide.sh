#!/bin/bash
# T43: the wide set, each board once at the defaults of 5dc9037/T42's jar; where the run stops after the pairs, once more with the stop off.
R=$HOME/git/routing/rr-t43; cd $R
export JAVA=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java X=8g
one() {
  bash tools/run_board.sh rr-t42.jar runs/$1 $R/boards/$1.dsn "" > runs/$1.out 2>&1
  tail -4 runs/$1.out >> runs/results.txt
  if grep -q '^STOPPED' runs/$1/$1.log; then
    bash tools/run_board.sh rr-t42.jar runs/$1-nostop $R/boards/$1.dsn "-Dwe.pairs.stop=false" > runs/$1-nostop.out 2>&1
    tail -4 runs/$1-nostop.out >> runs/results.txt
  fi
}
for n in rp2040-devboard seven stm32h7-hdmi-sodimm cm5io kintex-pcie buildbotics-controller; do one $n & done
wait; date > runs/END
