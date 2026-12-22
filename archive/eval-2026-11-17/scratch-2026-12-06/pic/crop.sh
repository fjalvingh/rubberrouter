#!/bin/bash
# crop.sh SVG SCALE MINX MINY MAXY X0 Y0 X1 Y1 WIDTHPX OUT.png: export the board area x0..x1, y0..y1 (mm, the DSN's y) of an SVG drawn by DrawSes
read A B C D < <(python3 -c "
sc,mx,my,My=$2,$3,$4,$5; pad=20; h=(My-my)*sc+2*pad
x0,y0,x1,y1=$6,$7,$8,$9
print((x0-mx)*sc+pad, h-((y1-my)*sc+pad), (x1-mx)*sc+pad, h-((y0-my)*sc+pad))")
inkscape "$1" --export-area=$A:$B:$C:$D --export-width=${10} --export-type=png --export-filename="${11}" 2>&1 | grep -v '^$' | tail -1
