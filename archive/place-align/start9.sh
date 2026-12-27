# start9.sh: the pictures' board, placed from its connectors, routed after route8 and checked by KiCad
cd ~/git/routing/rr-place-align/repo; export PATH=$(ls -d ~/.gradle/jdks/eclipse_adoptium-25*/bin | head -1):$PATH; d=../big2; r=$d/route; mkdir -p $r
while [ $(pgrep -f "^bash job8.sh" | wc -l) -gt 1 ] || [ ! -f ../route8/results.txt ] || [ $(wc -l < ../route8/results.txt) -lt 7 ]; do sleep 5; done
nice java -Dwe.pairs.stop=false -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$r -cp ../caps10.jar to.etc.rr.bench.DumpRoute $r/route.json $d/placed/km11g-big.dsn -o $r/route.ses --workers 4 --portfolio 8 --quiet > $r/log 2>&1
tools/kicad_check.sh $r $r/route.ses $d/placed/km11g-big.kicad_pcb > $r/kicad.txt 2>&1; touch $r/end
