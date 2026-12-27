cd ~/git/routing/rr-place-align; mkdir -p route7
printf '%s\n' "TL 0 km11g-big" "TL 0 km11g-small" "TL 1 km11g-small" "TL 1 km11g-big" "TR 0 km11g-small" "TL 2 km11g-small" "BL 1 km11g-big" "TR 1 km11g-small" | xargs -P 2 -L 1 bash job7.sh; touch route7/end
