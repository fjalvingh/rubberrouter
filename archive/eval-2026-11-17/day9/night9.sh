#!/bin/bash
# night9.sh (2026-12-09; the user: "Mainboard runs for the night", "Neck: yes to the night of runs").
# 1. The whole mainboard at the defaults with the day's jar (day9/rr-h.jar: 2af6767, a variant that fails left
#    out, R3), seeds 0 and 1, as mb-n7-d0 / -d1 were run: mb-n9-d0 / -d1. For the places of "broke a rule" (T9's
#    subsets), the argument errors commit takes (T3), and the same routing as mb-n7-d0 / -d1 (the SES compared).
# 2. The neck in every area but NECK_U1 (day9/rr-neckx.jar: rr-h.jar with PairNets of day9/neckx, the scratch
#    property -Dwe.x.neckNot), pairs alone, seeds 0 to 4: mb-n9-x0 to -x4, against mb-n8-p0..p4 (no neck) and
#    mb-n8-k0, f1, k2, f3, k4 (the neck everywhere). And mb-n9-k0: the neck everywhere on seed 0 with the same
#    jar, which should give mb-n8-k0's SES (whether last night's controls stand for the day's jar).
# All --heat 8 --workers 8 under -Xmx16g (18 GB resident, 1:30 to 1:40 each), with the state check on. Since R3
# the workers cap how many variants of a heat run at once, so --workers 4 would run a heat of 8 four at a time. Two at a time when
# 40 GB are free (about 6 hours), else one after the other (about 12).
cd REPO
E=build/eval-2026-11-17; N=$E/day9; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
avail() { awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo; }
mb() { # NAME SEED JAR PROPS
  O=$E/$1; mkdir -p $O; cp $N/$3 $O/rr.jar; echo "$4 --seed $2 (heat 8, workers 8, 16g, $3)" > $O/props.txt; git log --oneline -1 > $O/commit.txt
  echo "$(date +%T) start $1 ($(avail) GB available)"
  /usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true $4 -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log \
    -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses \
    --workers 8 --portfolio 8 --heat 8 --seed $2 > $O/mainboard.log 2>&1; echo "$(date +%T) $1 rc $?"
  bash $E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
  echo "$1: $(grep -E 'connections routed' $O/mainboard.log | cut -d' ' -f1) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ')"
  grep -E '^ +\S[^:]*: routed as a pair|^ +\S[^:]*: (routed as two|not routed)' $O/mainboard.log | sed 's/^ *//' | cut -c1-110
  grep -E 'Maximum resident|Elapsed' $O/time.txt
  grep -E '^WARNING|-> (OK|VIOLATIONS)' $O/mainboard.log | cut -c1-200; grep -A12 'commit took' $O/mainboard.log | cut -c1-200; }
two() { # two runs, each "NAME SEED JAR PROPS": at once when 40 GB are free, else one after the other
  if [ $(avail) -ge 40 ]; then eval "mb $1" & eval "mb $2" & wait; else eval "mb $1"; eval "mb $2"; fi; }
P="-Dwe.pairs=true -Dwe.pairs.debug=true -Dwe.pairs.neck=true"; X="$P -Dwe.x.neckNot=NECK_U1"
echo "== night9 start $(date '+%F %T'), $(avail) GB available"
two "mb-n9-d0 0 rr-h.jar ''" "mb-n9-d1 1 rr-h.jar ''"
for s in 0 1; do
  cmp -s $E/mb-n7-d$s/mainboard.ses $E/mb-n9-d$s/mainboard.ses && echo "seed $s: the SES is that of mb-n7-d$s, byte for byte" || echo "seed $s: the SES DIFFERS from mb-n7-d$s"
done
two "mb-n9-x0 0 rr-neckx.jar '$X'" "mb-n9-x1 1 rr-neckx.jar '$X'"
two "mb-n9-x2 2 rr-neckx.jar '$X'" "mb-n9-x3 3 rr-neckx.jar '$X'"
two "mb-n9-x4 4 rr-neckx.jar '$X'" "mb-n9-k0 0 rr-neckx.jar '$P'"
cmp -s $E/mb-n8-k0/mainboard.ses $E/mb-n9-k0/mainboard.ses && echo "the neck everywhere, seed 0: the SES is that of mb-n8-k0, byte for byte" || echo "the neck everywhere, seed 0: the SES DIFFERS from mb-n8-k0"
echo "== night9 done $(date '+%F %T')"
date > $N/night9.end
