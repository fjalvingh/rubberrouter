cd ~/git/routing/rr-place-align; mkdir -p route8; while [ ! -f route7/end ]; do sleep 5; done
printf '%s\n' "DEF 0 pico-vga" "DEF 0 rp2040-minimal" "TL 0 km11g-small" "TL 0 km11g-big" "TL 1 km11g-small" "TL 1 km11g-big" "TL 2 km11g-small" "DEF 0 km11g-big" | xargs -P 2 -L 1 bash job8.sh; touch route8/end
