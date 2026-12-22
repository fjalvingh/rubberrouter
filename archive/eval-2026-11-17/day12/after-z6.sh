#!/bin/bash
# after-z6.sh (2026-12-12; the user: "Yes" to starting night13.sh after the Z6 runs tonight): wait for z6.end, start night13.sh.
E=REPO/build/eval-2026-11-17
while [ ! -f $E/day12/z6.end ]; do sleep 60; done
echo "$(date '+%F %T') z6 done, starting night13 ($(awk '/MemAvailable/{printf "%.0f", $2/1048576}' /proc/meminfo) GB available)"
$E/day12/night13.sh
