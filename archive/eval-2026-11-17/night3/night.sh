#!/bin/bash
# night.sh [UNTIL]: the night of 2026-12-03 (to Saturday 2026-12-05 at most), jar night3/we-f.jar (the tree of 2026-12-03:
# T18's switch with the routed via, plan.Planes, the plane joins, giveBack.drawn). UNTIL: "YYYY-MM-DD HH:MM" after which
# no new step starts (default 2026-12-05 08:30). Each step's output in night3/<step>.out. Three sets of switches:
#   A = -Dwe.atRule=true                                              (names ...-e...)
#   G = -Dwe.giveBack.drawn=true                                      (names ...-g...)
#   J = -Dwe.atRule=true -Dwe.planes.join=true -Dwe.giveBack.drawn=true   (names ...-j...)
#   K = J and -Dwe.planes.dear=2 (the layer rule: another net's trace on a plane's only layer counts twice its length;
#       names ...-k...), on ulx3s: of our boards it is the only one with such a layer
#   R = J and -Dwe.replan.more=2 (a connection planned again may take two more vias where that saves 30 pitches of
#       trace each; names ...-r...), on the perturbed bench alone (-Dwe.replan.more=2: Z4-replan) and on Glasgow and CPArti
# Controls (no switch): pw/d30-def, d30-defs1; pbt/f-d40; ulx3s/d41-m1s0, d40-m1s1, -s2; build/perturb/Z3-def;
# mainboard-d30..d32; glasgow-d40; cparti-d60.
cd REPO; E=build/eval-2026-11-17; N=$E/night3; JAR=$N/we-f.jar
A="-Dwe.atRule=true"; G="-Dwe.giveBack.drawn=true"; J="-Dwe.atRule=true -Dwe.planes.join=true -Dwe.giveBack.drawn=true"; R="$J -Dwe.replan.more=2"; K="$J -Dwe.planes.dear=2"
UNTIL=$(date -d "${1:-2026-12-05 08:30}" +%s)
say() { echo "== $1 $(date '+%F %T') $(free -g | awk 'NR==2{print $7" GB free"}')"; }
late() { [ $(date +%s) -gt $UNTIL ] && { echo "-- $1 left out: past the hour"; return 0; }; return 1; }
mb() { # mb NAME "PROPS" SEED...: mainboard runs side by side (--heat 8, 16 GB each), then each beside mainboard-d3<seed>
  local n=$1 p=$2; shift 2
  for s in "$@"; do bash $E/draw/mb2.sh $JAR $E/mainboard-$n$s $s "$p" "" > $N/mb-$n$s.out 2>&1 & done; wait
  for s in "$@"; do echo "===== mainboard-$n$s (seed $s) [$p]"
    bash $E/tools/mbeval.sh $E/mainboard-$n$s $E/mainboard-d3$s 2>&1 | grep -E 'Elapsed|connections routed|^error|ratsnest|open per variant|KiCad open|per variant against|causes' | cut -c1-230
    grep -E '^measured' $E/mainboard-$n$s/mainboard.log | cut -c1-200; grep -A8 'plane nets as' $E/mainboard-$n$s/mainboard.log | grep -E 'plane nets as|groups' | cut -c1-200
    grep '^pairs:' $E/mainboard-$n$s/kicad_check.out | cut -c1-200; done
}
brd() { # brd NAME "PROPS": Glasgow (--heat 8, 16 GB) and CPArti (8 GB) side by side
  (H=8 bash $E/night2/brd2.sh $JAR glasgow-$1 glasgow 0 16g "$2" > $N/glasgow-$1.out 2>&1 & bash $E/night2/brd2.sh $JAR cparti-$1 cparti 0 8g "$2" > $N/cparti-$1.out 2>&1 & wait)
  cat $N/glasgow-$1.out $N/cparti-$1.out | cut -c1-300
  for b in glasgow cparti; do tail -3 $E/$b-$1/kicad_check.out | cut -c1-240; grep -A10 'plane nets as' $E/$b-$1/$b.log | grep -E 'plane nets as|groups' | cut -c1-200; done
}
say start
# 1. the short ones: PCBWorld (8 jobs of 3 GB), PocketBeagle, ulx3s with the normal eight variants on three seeds
say pcbworld
for cfg in "t18-e|0|$A" "t18-es1|1|$A" "t24-g|0|$G" "t24-gs1|1|$G" "t24-js1|1|$J"; do IFS='|' read n s p <<< "$cfg"
  JAVA_TOOL_OPTIONS="$p" bash $E/pw/pw.sh $JAR $n 8 --seed $s > $N/pw-$n.out 2>&1; python3 $E/t18/pwcmp.py d30-def$([ $s = 1 ] && echo s1) $n; done
say pocketbeagle
for cfg in "f-e|$A" "f-g|$G" "f-j|$J"; do IFS='|' read n p <<< "$cfg"; bash $E/pbt/pbfull.sh $JAR $n "$p" "" > $N/pb-$n.out 2>&1; tail -6 $N/pb-$n.out | cut -c1-240; done
say ulx3s
for cfg in "t18-e-p8|$A" "t24-j-p8|$J" "t26-k-p8|$K"; do IFS='|' read n p <<< "$cfg"
  for s in 0 1 2; do bash $E/ulx3s/u.sh $JAR ${n}s$s "$p" --seed $s > $N/ulx3s-$n-$s.out 2>&1 & done; wait; cat $N/ulx3s-$n-?.out | cut -c1-400
  for s in 0 1 2; do grep -A6 'plane nets as' $E/ulx3s/${n}s$s/ulx3s.log | grep -E 'plane nets as|groups' | cut -c1-160; done; done
# 2. the perturbed bench (81 runs, 7 jobs of 6 GB), each set against Z3-def
for cfg in "Z4-atrule|$A" "Z4-giveback|$G" "Z4-join|$J" "Z4-replan|-Dwe.replan.more=2"; do IFS='|' read n p <<< "$cfg"; late "perturbed $n" && continue
  say "perturbed $n"; W=$JAR JOBS=7 bash $E/night2/pt.sh $n "$p" > $N/$n.out 2>&1; tail -3 $N/$n.out
  python3 $E/tools/psum.py Z3-def $n > $N/$n-psum.out 2>&1; python3 $E/tools/pall.py Z3-def $n > $N/$n-pall.out 2>&1; cat $N/$n-psum.out $N/$n-pall.out | cut -c1-240; done
# 3. the mainboard: the full set and the switch alone, two runs side by side
late "mainboard j0 j1" || { say "mainboard j0 j1"; mb j "$J" 0 1; }
late "mainboard e0 e1" || { say "mainboard e0 e1"; mb e "$A" 0 1; }
late "mainboard j2 e2" || { say "mainboard j2 e2"; (mb j "$J" 2 > $N/mbj2.txt 2>&1 & mb e "$A" 2 > $N/mbe2.txt 2>&1 & wait); cat $N/mbj2.txt $N/mbe2.txt; }
late "mainboard r0 r1" || { say "mainboard r0 r1"; mb r "$R" 0 1; }
# (the traces far longer than the straight line between their ends, and the wound ones: with and without replan.more)
for n in d30 j0 r0 d31 j1 r1; do [ -f $E/mainboard-$n/mainboard.json ] && python3 $E/tools/wound.py $E/mainboard-$n/mainboard.json 2>/dev/null | cut -c1-200; done
python3 $E/tools/stages.py mainboard-d30 mainboard-e0 mainboard-j0 mainboard-d31 mainboard-e1 mainboard-j1 mainboard-d32 mainboard-e2 mainboard-j2 2>&1 | cut -c1-200
# 4. Glasgow and CPArti: the full set, then the switch alone
late "glasgow cparti j" || { say "glasgow cparti j"; brd j0 "$J"; }
late "glasgow cparti r" || { say "glasgow cparti r"; brd r0 "$R"; }
late "glasgow cparti e" || { say "glasgow cparti e"; brd e0 "$A"; }
# (the trace lengths net by net against the designers', and the nets that go the long way round)
for n in j0 r0 e0; do [ -f $E/glasgow-$n/glasgow.json ] && { echo "-- glasgow-$n against the designers:"; python3 $E/tools/lens.py $E/ref/glasgow-designers.kicad_pcb $E/glasgow-$n/glasgow.json $E/tools/names/glasgow.txt 2>/dev/null | grep -v Debug | head -4; }; done
# 5. giveBack.drawn alone on the mainboard
late "mainboard g0 g1" || { say "mainboard g0 g1"; mb g "$G" 0 1; }
late "mainboard g2" || { say "mainboard g2"; mb g "$G" 2; }
say done
