cd REPO; P=/tmp/claude-1000/s/358999987496/scratchpad/pics; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin; JAR=build/eval-2026-11-17/day17/rr-gb2.jar; D17=build/eval-2026-11-17/day17
$J/javac -cp $JAR -d $P/cls tools/pictures/BoardPicture.java || exit 1
d() { $J/java -Xmx2g -cp $JAR:$P/cls BoardPicture "$@"; }
MB="boards-large/omnibone-mainboard.dsn $P/mb4-s1.ses"; UL="boards-large/ulx3s.dsn $D17/u4-s1/ulx3s.ses"
d $MB $P/mainboard.svg 2000; d $MB $P/mainboard-bga.svg 1400 U1 2.5
d $UL $P/ulx3s.svg 1400; d $UL $P/ulx3s-bga.svg 1400 U1 1.5
d boards/blinkSP1.dsn $D17/bench/def/blinkSP1.ses $P/blinkSP1.svg 1400; d boards/km11g-big.dsn $D17/bench/def/km11g-big.ses $P/km11g-big.svg 1400
d $MB $P/mainboard-eth.svg 1400 33 -106 119 -62
d $MB $P/mainboard-pcie.svg 1200 133 -140 163 -105
