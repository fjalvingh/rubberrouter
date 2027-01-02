#!/bin/bash
# fast.sh JAR BOARD-PART NAME... : one quick run each of a small board per set of switches ("NAME=-Dwe.x.a=b -Dwe.x.c=d"), KiCad's check; no reference
JAR=$1; B=$2; shift 2; C=${C:-~/git/routing/board-collection}; cd $(dirname $0); N=$(ls $C | grep -x -- "$B")
one() { n=${1%%=*}; p=${1#*=}; [ "$p" = "$1" ] && p=; d=$PWD/f/$N/$n; mkdir -p $d
 python3 -I ../tools/room.py --mem 3.5 --cpu 1 --name "t127 $n" -- java -Dwe.viaInPad=true $p -Dwe.pairs.stop=false -Xmx3g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$d -cp $JAR to.etc.rr.bench.DumpRoute $d/run.json $C/$N/$N.dsn -o $d/run.ses --portfolio 1 --workers 1 --quiet $RA > $d/route.log 2> $d/err.log
 ../tools/kicad_check.sh $d $d/run.ses $C/$N/$N.kicad_pcb > $d/check.log 2>&1
 python3 -I -c 'import json,sys,collections as c; d=json.load(open(sys.argv[1])); print(sys.argv[2],"KiCad open",len(d["unconnected_items"]),dict(c.Counter(v["type"] for v in d["violations"] if v["severity"]=="error")))' $d/kicad/drc.json $n
 grep "connections routed" $d/route.log | cut -c1-140; }
export -f one; export JAR N C RA; printf '%s\n' "$@" | xargs -P ${JOBS:-7} -d '\n' -I{} bash -c 'one "$1"' _ {}
