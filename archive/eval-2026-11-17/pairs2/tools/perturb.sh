#!/bin/bash
# perturb.sh JAR NAME BOARD: the nine perturbed runs of one bench board, two at a time, into pairs2/NAME.
J=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin
P=REPO/build/eval-2026-11-17/pairs2
W=REPO/.claude/worktrees/agent-aef26997005e8158a
cd "$W" || exit 1
mkdir -p "$P/$2"
"$J/java" -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath="$P/$2" -cp "$1" \
  to.etc.weaveengine.bench.Perturb --jobs 2 --heap 4g --out "$P/$2" --boards "$3" > "$P/$2/perturb.log" 2>&1
echo "$2 exit=$?" >> "$P/done-perturb.txt"
