#!/bin/bash
# T17: a finished routing with all its copper locked, only what is open routed, checked by KiCad. NAME BOARD SRCDIR SES HEAP
cd "$(dirname "$0")/../../.."; D=$PWD/runs/day23/t17; n=$1 b=$2; o=$D/$n; mkdir $o || exit 1
export JAVA=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java X=$5
bash tools/kicad_check.sh $o/before $PWD/$4 $PWD/$3/$b.kicad_pcb > $o/before.txt 2>&1
python3 $D/lock.py $o/before/kicad/$b.kicad_pcb > $o/lock.txt 2>&1
python3 tools/export_dsn.py $o/before/kicad $b $o/dsn --keep-locked > $o/export.txt 2>&1
bash tools/run_board.sh $D/rr.jar $o/after $o/dsn/$b.dsn "-Dwe.pairs=false" --portfolio 1 > $o/after.txt 2>&1
date > $o/END
