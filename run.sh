#!/usr/bin/env bash
set -eu

cd "$(dirname "$0")"

# Compile first: `java src/Main.java` only launches multi-file programs on Java 22+,
# so it fails on Java 21. Compiling to build/ works on Java 17+.
mkdir -p build
javac -d build src/*.java

# Colours and screen clearing only when a person is at a real terminal; piped input
# (such as the demo fixtures) and redirected output stay plain. NO_COLOR disables colours.
java_opts=()
if [[ -t 0 && -t 1 ]]; then
  java_opts+=(-Drdtl.tty=true)
fi
# RDTL_ASCII=1 replaces box drawing and score bars with plain ASCII characters.
if [[ -n "${RDTL_ASCII:-}" ]]; then
  java_opts+=(-Drdtl.ascii=true)
fi

if [[ $# -eq 0 ]]; then
  exec java ${java_opts[@]+"${java_opts[@]}"} -cp build Main \
    --catalogue data/man-utd-pl-catalogue-2026-27-2026-12-02.csv
fi

exec java ${java_opts[@]+"${java_opts[@]}"} -cp build Main "$@"
