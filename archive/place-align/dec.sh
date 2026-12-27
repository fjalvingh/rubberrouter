# dec.sh JAR OUT: the boards placed with JAR, then measured (caps.py)
cd ~/git/routing/rr-place-align; export OUT=$2 JAR=$1 JAVA=$(ls -d ~/.gradle/jdks/eclipse_adoptium-25*/bin/java | head -1) JAVA_TOOL_OPTIONS=-Djava.util.concurrent.ForkJoinPool.common.parallelism=3
mkdir -p $OUT
one() { b=$1; nice python3 place1.py $JAR def boards/$b.kicad_pcb > $OUT/$b.txt 2>&1
 python3 -c "
import pcbnew,os
b=pcbnew.LoadBoard('boards/$b.kicad_pcb'); pcbnew.ImportSpecctraSES(b,'$OUT/$b-def.ses'); pcbnew.SaveBoard('$OUT/$b.kicad_pcb',b); os._exit(0)" > /dev/null 2>&1
 cut -c1-900 $OUT/$b.txt; python3 caps.py $OUT/$b.kicad_pcb 2>/dev/null; }
export -f one
printf '%s\n' ${3:-km11g-big km11g-small pico-vga rp2040-minimal rp2040-devboard rp2350-pico2-bb48 stm32h7-hdmi-sodimm ulx3s pic-programmer juno-chorus} | xargs -P 3 -I{} bash -c 'one {}'
