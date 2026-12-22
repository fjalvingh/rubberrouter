#!/bin/bash
# usage: mbeval.sh RUNDIR [CONTROLDIR]
# The figures of a mainboard run (tools/run_board.sh's directory): time and memory, what the log says of the routing,
# KiCad's count and DRC (made by tools/kicad_check.sh if not there), how U1's balls leave, the open connections per
# raced variant; beside a control run's where one is given.
D=$(dirname "$(readlink -f "$0")")
[ $# -ge 1 ] || { sed -n 2,5p "$0"; exit 2; }
O=$(readlink -f "$1"); C=${2:+$(readlink -f "$2")}
N=$(basename "$(ls "$O"/*.ses | grep -v tidied | head -1)" .ses)   # the run's files: N.ses, N.json, N.log
grep -E "Elapsed|Maximum resident|User time" $O/time.txt
grep -E "connections routed|ways out laid|dog-bone vias|end no wider|balls? of (an )?open" $O/$N.log | cut -c1-260
[ -f $O/kicad_check.out ] || bash $D/kicad_check.sh $O $O/$N.ses > $O/kicad_check.out 2>&1
grep -E "^error|^warning +(via_dangling|track_dangling|copper_sliver)|ratsnest" $O/kicad_check.out
python3 $D/exits.py $O/$N.ses 1 2 3 2>&1 | tail -n 3
python3 - "$O" "$C" <<'PY'
import json,sys,re,glob,os
def dump(o):
    return [s[:-4]+".json" for s in sorted(glob.glob(o+"/*.ses")) if not os.path.basename(s).startswith("tidied")][0]
from collections import Counter
planes={"GND","+3V3","+5V","+1V0","BUS_5V","/power/EXT_IN","MGTAVTT"}
def conn(o):
    sig=pl=0
    for l in open(o+"/kicad/conn.txt").read().splitlines()[1:]:
        m=re.match(r"\s+(\S+)\s+(\d+)\s",l)
        if not m: continue
        if m.group(1) in planes: pl+=int(m.group(2))
        else: sig+=int(m.group(2))
    return sig,pl
for o in [x for x in sys.argv[1:] if x]:
    d=json.load(open(dump(o))); s=d["stats"]; r=s["race"]
    op=[x["open"] for x in r]
    print(o.split("/")[-1],"routed",s["routed"],"vias",s["vias"],"open per variant",op,"sum",sum(op))
    print("   copper",round(sum(x["copper"] for x in r)/len(r)),"vias",round(sum(x["vias"] for x in r)/len(r)),"seconds",round(sum(x["seconds"] for x in r)/len(r)),"max",round(max(x["seconds"] for x in r)))
    w=[x for x in d["why"] if x["cause"] not in ("NO_PLANE","NO_PLACE")]
    print("   causes",dict(Counter(x["cause"] for x in w)),"narrowed",sum(1 for x in w if "narrowed after" in x.get("said","")),"too narrow empty",sum(1 for x in w if "too narrow for its trace" in x.get("said","")))
    print("   escapes",len(d.get("escapes",[])),"stuck",len(d.get("stuck",[])),"plane pads left",sum(1 for x in d["why"] if x["cause"] in ("NO_PLANE","NO_PLACE")))
    try: print("   KiCad open: signals %d, planes %d"%conn(o))
    except Exception as e: print("   (no KiCad count)",e)
if len(sys.argv)>2 and sys.argv[2]:
    a=[x["open"] for x in json.load(open(dump(sys.argv[2])))["stats"]["race"]]
    b=[x["open"] for x in json.load(open(dump(sys.argv[1])))["stats"]["race"]]
    print("per variant against the control: fewer in",sum(1 for x,y in zip(a,b) if y<x),"more in",sum(1 for x,y in zip(a,b) if y>x),"same in",sum(1 for x,y in zip(a,b) if y==x),"sum",sum(a),"->",sum(b))
PY
