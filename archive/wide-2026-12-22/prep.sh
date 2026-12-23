#!/bin/bash
# The wide set of T43 fetched from its pinned sources and exported unrouted, zones kept, each with its designers' own rules.
R=$HOME/git/routing/rr-t43; B=$HOME/git/routing/examples/autorouter-bench
export PYTHONDONTWRITEBYTECODE=1 KICAD_PYTHON=/usr/bin/python3
one() {
  n=$1; set=$2
  export BENCH_WORK=$R/in/$n
  BOARD_SET=$set python3 $B/scripts/fetch_boards.py $n > $R/in/$n.fetch.log 2>&1 || { echo "$n FETCH FAILED: $(tail -1 $R/in/$n.fetch.log)"; return; }
  s=$R/in/$n/src; mkdir -p $s; o=$BENCH_WORK/boards/$n
  cp $o/circuit.reference.kicad_pcb $s/$n.kicad_pcb
  # (the upstream project where there is one: the collection changes the rules of its own eight)
  if [ -z "$set" ]; then cp $BENCH_WORK/upstream/$n/board.kicad_pro $s/$n.kicad_pro; else cp $o/circuit.kicad_pro $s/$n.kicad_pro; fi
  [ -f $o/circuit.kicad_dru ] && cp $o/circuit.kicad_dru $s/$n.kicad_dru
  python3 -c '
import pcbnew,sys
b=pcbnew.LoadBoard(sys.argv[1]); t=list(b.GetTracks())
print("  as made: %d tracks and vias, %d locked"%(len(t),sum(x.IsLocked() for x in t)))' $s/$n.kicad_pcb 2>/dev/null | tail -1 > $R/in/$n.locked
  python3 $R/tools/export_dsn.py $s $n $R/boards > $R/in/$n.export.log 2>&1 || { echo "$n EXPORT FAILED"; tail -3 $R/in/$n.export.log; return; }
  tail -1 $R/in/$n.export.log | cut -c1-420; cat $R/in/$n.locked
}
one rp2040-devboard zap25 & one buildbotics-controller zap25 & one seven zap25 &
one cm5io "" & one stm32h7-hdmi-sodimm zap25 & one kintex-pcie zap25 & wait
ls -la $R/boards; cat $R/boards/*.kicad_dru | grep -E '^\(rule|constraint|condition' | head -40
