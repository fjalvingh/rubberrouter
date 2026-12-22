#!/bin/bash
# mb.sh NAME SEED "PROPS" "ROUTER ARGS": a mainboard run (--heat 8, 16 GB) with night2's jar into mainboard-NAME, then KiCad's check
cd REPO; E=build/eval-2026-11-17
bash $E/draw/mb2.sh $E/night2/we-n.jar $E/mainboard-$1 $2 "$3" "$4"
