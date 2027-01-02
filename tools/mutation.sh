#!/usr/bin/env bash
# Mutation run of the whole code (T116), in parts of about 5000 lines, each saved as it ends.
# usage: tools/mutation.sh OUTDIR      (run again to go on: parts with OUTDIR/PART/END are left out)
set -u
cd "$(dirname "$0")/.."
OUT=$(realpath -m "$1")
mkdir -p "$OUT"
[ -f "$OUT/parts.txt" ] || python3 -I - > "$OUT/parts.txt" <<'PY'
import pathlib, collections
root = pathlib.Path('src/main/java')
packages = collections.defaultdict(list)
for f in sorted(root.rglob('*.java')):
    if f.name not in ('package-info.java', 'module-info.java'):
        packages[f.parent.relative_to(root).as_posix().replace('/', '.')].append(f)
for p, files in sorted(packages.items()):
    parts, size = [[]], 0
    for f in files:
        n = len(f.read_text().splitlines())
        if parts[-1] and size + n > 5000:
            parts.append([]); size = 0
        parts[-1].append(f); size += n
    for i, part in enumerate(parts):
        name = p.removeprefix('to.etc.').replace('rr.', '') + (f'-{i + 1}' if len(parts) > 1 else '')
        print(name, ','.join(f'{p}.{f.stem},{p}.{f.stem}$*' for f in part))
PY
total=$(wc -l < "$OUT/parts.txt")
i=0
while read -r name targets <&3; do
    i=$((i + 1))
    [ -f "$OUT/$name/END" ] && continue
    mkdir -p "$OUT/$name"
    echo "$(date '+%F %T') $i/$total $name begins"
    tools/room.py --mem 14 --cpu 12 --name "mutation-$name" -- ./gradlew --no-daemon mutation "-Ptargets=$targets" \
        -Pthreads=4 "-Pout=$OUT/$name" > "$OUT/$name.log" 2>&1
    code=$?
    dumps=$(find "$OUT/$name/heapdumps" -name '*.hprof' 2>/dev/null | wc -l)
    # (the dumps are of mutants that ran out of memory: as large as the heap, not kept)
    find "$OUT/$name/heapdumps" -name '*.hprof' -delete 2>/dev/null
    if [ $code = 0 ]; then touch "$OUT/$name/END"; fi
    echo "$(date '+%F %T') $i/$total $name exit $code, $dumps heap dumps; $(grep -a '>> Generated' "$OUT/$name.log")"
done 3< "$OUT/parts.txt"
echo "$(date '+%F %T') ALL ENDED"
