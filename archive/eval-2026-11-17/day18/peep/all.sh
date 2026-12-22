# all.sh JAR TAG: both boards, then KiCad's check of each result
S=/tmp/claude-1000/s/358999987496/scratchpad/peep; cd REPO
for b in ulx3s mb; do bash $S/run.sh $1 $2 $b; B=omnibone-mainboard; [ $b = ulx3s ] && B=ulx3s
mkdir -p $S/k-$2-$b; bash build/eval-2026-11-17/tools/kicad_check.sh $S/k-$2-$b $S/$2-$b.ses $B 2>&1 | grep -v "silk\|lib_"; echo; done
