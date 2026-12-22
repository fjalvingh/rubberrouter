#!/bin/bash
# bench2.sh JAR OUT BOARD...: the bench command of CLAUDE.md for the named boards, two at a time
cd REPO
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; JAR=$1; OUT=$2; shift 2; mkdir -p $OUT
printf '%s\n' "$@" | xargs -d '\n' -P 2 -I{} bash -c "$J $PROPS -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$OUT -cp $JAR to.etc.weaveengine.bench.DumpRoute '$OUT/{}.json' 'boards/{}.dsn' -o '$OUT/{}.ses' --workers 4 --portfolio 8 --quiet > '$OUT/{}.log' 2>&1"
