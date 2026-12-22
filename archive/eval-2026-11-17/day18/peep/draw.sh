# draw.sh SES NAME X0 Y0 X1 Y1 (mainboard, y as KiCad shows it)
S=/tmp/claude-1000/s/358999987496/scratchpad; cd REPO
~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx3g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$S/peep/dump -cp $S/pics/cls:$S/peep/rr7.jar BoardPicture ${B:-boards-large/omnibone-mainboard.dsn} $1 $S/peep/pic/$2.svg 1500 $3 -$6 $5 -$4 2>&1 | tail -1; inkscape $S/peep/pic/$2.svg --export-type=png -o $S/peep/pic/$2.png -w 1500 2>/dev/null
