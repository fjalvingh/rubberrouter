#!/bin/bash
# compile.sh JAR CLASSESDIR: RouteSome against a jar.
J=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin
W=REPO/.claude/worktrees/agent-aef26997005e8158a/build/scratch
mkdir -p "$2"
"$J/javac" -cp "$1" -d "$2" "$W/src/to/etc/weaveengine/bench/RouteSome.java" && echo "compiled into $2"
