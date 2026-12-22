#!/bin/bash
# show.sh NAME...: the result lines of subset runs; with TRACE=1 a summary of the last one's trace.
P=REPO/build/eval-2026-11-17/pairs2
for d in "$@"; do
  echo "== $d"
  grep -n "pair \|routed,\|unrouted\|measured\|Exception" "$P/$d/out.log" "$P/$d/err.log" | sed "s|$P/$d/||" | cut -c1-${WIDTH:-250}
  last=$d
done
if [ -n "$TRACE" ]; then
  cut -c1-200 "$P/$last/err.log" | grep "Viol\|objected\|no way\|apart at\|between the pads\|coupled" \
    | sed 's/reach [0-9.,]*//; s/corridor [0-9]*//; s/([0-9]* steps)//' | sort | uniq -c | sort -rn | head -${TRACE}
fi
