# kc.sh JAR OUT: every board placed and checked by KiCad (tools/place_check.py), how far the capacitors are, and the capacitors' lines
cd ~/git/routing/rr-place-align/repo; export PATH=$(ls -d ~/.gradle/jdks/eclipse_adoptium-25*/bin | head -1):$PATH JAR=$1 O=../$2; mkdir -p $O
export JAVA_TOOL_OPTIONS=-Djava.util.concurrent.ForkJoinPool.common.parallelism=3
one() { nice python3 tools/place_check.py ../$JAR $O ../boards/$1.kicad_pcb > $O/$1.txt 2>&1; (grep -v Picked $O/$1.txt; cd ..; python3 caps.py ${O#../}/$1/placed/$1.kicad_pcb 2>/dev/null) >> $O/all.txt; }
export -f one; printf '%s\n' km11g-big pico-vga rp2040-minimal rp2040-devboard rp2350-pico2-bb48 lily58-pro pic-programmer juno-chorus pocketbeagle ulx3s km11g-small stm32h7-hdmi-sodimm omnibone-mainboard glasgow | xargs -P 3 -I{} bash -c 'one {}'; touch $O/end
