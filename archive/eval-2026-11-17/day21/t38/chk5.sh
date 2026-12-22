#!/bin/bash
# chk5.sh JAR CTAG GTAG (2026-12-22, pere): chk4.sh (CPArti, tag CTAG) then chk3.sh (Glasgow, ulx3s, tag GTAG) with JAR and cls5; end chk5-GTAG.end
D=$(dirname "$(readlink -f "$0")"); cd $D
./chk4.sh $2 $1 $D/cls5 ""
./chk3.sh $3 $1 $D/cls5 ""
echo done > chk5-$3.end
