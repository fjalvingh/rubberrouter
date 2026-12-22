#!/bin/bash
# chain.sh: the evening of 2026-12-06: the perturbed sets of the review's fixes, one after the other, none started
# after 21:20 (the night's runs start at 22:15 and take 40 GB).
cd REPO; F=build/eval-2026-11-17/fix1
go() { if [ $(date +%H%M) -lt 2120 ]; then bash $F/pt.sh "$@"; else echo "== $1 not started: $(date +%T) is too late"; fi; }
CTRL=Z5-def go R-def ""
go R-v46l8 "-Dwe.viaPitches=46 -Dwe.viaPitches.late=8"
go R-hist "-Dwe.x.hist=true"
go R-hold "-Dwe.x.hold=true"
go R-paths "-Dwe.x.paths=true -Dwe.x.restore=true -Dwe.x.catchUp=true"
echo "== chain done $(date +%T)"
