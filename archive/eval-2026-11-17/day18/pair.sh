#!/bin/bash
# pair.sh DSN SES_A SES_B NAME X0 Y0 X1 Y1 (y as the SVG has it, negative): the same place of two routings side by side, day18/pic/NAME.png
S=/tmp/claude-1000/s/358999987496/scratchpad; cd REPO; D=build/eval-2026-11-17/day18
for t in a b; do f=$2; [ $t = b ] && f=$3
~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx3g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -cp $S/pics/cls:$D/rr-p1.jar BoardPicture "$1" "$f" $D/pic/$4-$t.svg 950 $5 $6 $7 $8 >/dev/null 2>&1
inkscape $D/pic/$4-$t.svg --export-type=png -o $D/pic/$4-$t.png -w 950 2>/dev/null; done
convert $D/pic/$4-a.png $D/pic/$4-b.png +append $D/pic/$4.png; rm -f $D/pic/$4-[ab].png $D/pic/$4-[ab].svg; echo $D/pic/$4.png
