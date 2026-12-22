#!/bin/bash
# pcompare.sh A B: bench.Perturb --compare of two perturbed sets under pairs2, and each one's summary.
J=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin
P=REPO/build/eval-2026-11-17/pairs2
"$J/java" -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath="$P" -cp "$P/we-pairs2.jar" \
  to.etc.weaveengine.bench.Perturb --compare "$P/$1" "$P/$2" > "$P/compare-$1-$2.txt" 2>&1
cat "$P/compare-$1-$2.txt"
for d in "$1" "$2"; do
  echo "== $d"
  cat "$P/$d/summary.md" 2>/dev/null | head -30
done
