#!/bin/bash
# night10.sh [HHMM] (2026-12-10, the night): boards with their pairs locked, the rest routed at the defaults
# (day10/fixed3.sh; the mainboard with day10/rr-t.jar = 83867b8, as mb-n10-h0; Glasgow with day10/rr-z.jar, which
# keeps the holes of two nets' vias apart: with the small via the older jar does not), --workers 8 --heat 8 under -Xmx16g (about 18 GB each), two at a
# time when 40 GB are free, else one after the other. What the pairs phase is to be judged against.
#   o<seed>: the mainboard with the router's own nine pairs, laid alone with the pairs phase and the neck
#            (day10/own/mb<seed>, by own_fixed.py)
#   h<seed>: the mainboard with the designer's nine pairs (day10/mbp, by pairs_fixed.py; h0 ran in the day, heat 4)
#   glasgow-n10-v: Glasgow with the designers' via and pair size in its class (day10/glv: 0.3 / 0.2, pairs
#            0.09 wide with a gap of 0.1; boards-large has 0.45 / 0.3 and 0.2 / 0.25), no pair locked: the board's
#            new baseline, each net by itself
#   glasgow-n10-hv: that board with the designers' 29 pairs locked (day10/glpv)
# No new pair of runs is started after HHMM (default 0600); a run that is going is left to end.
cd REPO; E=build/eval-2026-11-17; N=$E/day10; M=omnibone-mainboard
LAST=${1:-0600}
avail() { awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo; }
late() { t=$(date +%H%M); [ "$t" -lt 1200 ] && [ "$t" -gt "$LAST" ]; }
two() { # two runs, each the arguments of fixed3.sh
  if late; then echo "$(date +%T) past $LAST: not started: $1 | $2"; return; fi
  if [ $(avail) -ge 40 ]; then eval "$N/fixed3.sh $1" & eval "$N/fixed3.sh $2" & wait; else eval "$N/fixed3.sh $1"; eval "$N/fixed3.sh $2"; fi; }
echo "== night10 start $(date '+%F %T'), $(avail) GB available, no new runs after $LAST"
# (mb-n10-o0 and mb-n10-h1 were run in the evening before, at heat 4: the same result)
two "mb-n10-o1 1 8 16g $N/own/mb1 $M" "glasgow-n10-hv 0 8 16g $N/glpv glasgow $N/rr-z.jar"
two "glasgow-n10-v 0 8 16g $N/glv glasgow $N/rr-z.jar" "mb-n10-o2 2 8 16g $N/own/mb2 $M"
two "mb-n10-h2 2 8 16g $N/mbp $M" "mb-n10-o3 3 8 16g $N/own/mb3 $M"
two "mb-n10-h3 3 8 16g $N/mbp $M" "mb-n10-o4 4 8 16g $N/own/mb4 $M"
if late; then echo "$(date +%T) past $LAST: not started: mb-n10-h4"; else $N/fixed3.sh mb-n10-h4 4 8 16g $N/mbp $M; fi
echo "== night10 done $(date '+%F %T')"
date > $N/night10.end
