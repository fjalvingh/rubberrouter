#!/bin/bash
# recheck.sh: KiCad's check again for the runs that have a session and no drc.json, then a line for every run
cd $(dirname $0)/f; ck() { d=$1; N=$(basename $(dirname $d)); C=~/git/routing/board-collection; case $(basename $d) in *dru*) C=../boards;; esac
 [ -f $d/kicad/drc.json ] || ../../tools/kicad_check.sh $d $d/run.ses $C/$N/$N.kicad_pcb > $d/check.log 2>&1; }
export -f ck; ls */*/run.ses | xargs -n1 dirname | xargs -P 10 -I{} bash -c 'ck {}'
for d in */*/; do [ -f $d/kicad/drc.json ] && python3 -I -c 'import json,sys,collections as c; d=json.load(open(sys.argv[1]));r=[l for l in open(sys.argv[3]) if "connections routed" in l][-1]; print("%-20s KiCad open %3d  %-40s %s"%(sys.argv[2],len(d["unconnected_items"]),dict(c.Counter(v["type"] for v in d["violations"] if v["severity"]=="error" and v["type"] in ("clearance","shorting_items","tracks_crossing","track_width","hole_clearance","via_diameter","drill_out_of_range","hole_to_hole"))),r.split(" connections")[0]+" "+r.split("B.Cu")[1].split("-> ")[0]))' $d/kicad/drc.json $(basename $d) $d/route.log; done
