#!/bin/bash
# usage: mbeval.sh RUNDIR [CONTROLDIR]  -- the figures of a mainboard run (KiCad count, DRC, exits, per variant), beside a control's
D=$(dirname "$(readlink -f "$0")"); ROOT=$(readlink -f "$D/../../.."); cd "$ROOT"
O=$1; C=$2
grep -E "Elapsed|Maximum resident|User time" $O/time.txt
grep -E "connections routed|ways out laid|dog-bone vias|end no wider|balls? of (an )?open" $O/mainboard.log | cut -c1-260
[ -f $O/kicad/drc.json ] || bash $D/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
grep -E "^error|^warning +(via_dangling|track_dangling|copper_sliver)|ratsnest" $O/kicad_check.out
python3 $D/exits.py $O/mainboard.ses 1 2 3 2>&1 | tail -n 3
python3 - "$O" "$C" <<'PY'
import json,sys,re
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
    d=json.load(open(o+"/mainboard.json")); s=d["stats"]; r=s["race"]
    op=[x["open"] for x in r]
    print(o.split("/")[-1],"routed",s["routed"],"vias",s["vias"],"open per variant",op,"sum",sum(op))
    print("   copper",round(sum(x["copper"] for x in r)/len(r)),"vias",round(sum(x["vias"] for x in r)/len(r)),"seconds",round(sum(x["seconds"] for x in r)/len(r)),"max",round(max(x["seconds"] for x in r)))
    w=[x for x in d["why"] if x["cause"] not in ("NO_PLANE","NO_PLACE")]
    print("   causes",dict(Counter(x["cause"] for x in w)),"narrowed",sum(1 for x in w if "narrowed after" in x.get("said","")),"too narrow empty",sum(1 for x in w if "too narrow for its trace" in x.get("said","")))
    print("   escapes",len(d.get("escapes",[])),"stuck",len(d.get("stuck",[])),"plane pads left",sum(1 for x in d["why"] if x["cause"] in ("NO_PLANE","NO_PLACE")))
    try: print("   KiCad open: signals %d, planes %d"%conn(o))
    except Exception as e: print("   (no KiCad count)",e)
if len(sys.argv)>2 and sys.argv[2]:
    a=[x["open"] for x in json.load(open(sys.argv[2]+"/mainboard.json"))["stats"]["race"]]
    b=[x["open"] for x in json.load(open(sys.argv[1]+"/mainboard.json"))["stats"]["race"]]
    print("per variant against the control: fewer in",sum(1 for x,y in zip(a,b) if y<x),"more in",sum(1 for x,y in zip(a,b) if y>x),"same in",sum(1 for x,y in zip(a,b) if y==x),"sum",sum(a),"->",sum(b))
PY
