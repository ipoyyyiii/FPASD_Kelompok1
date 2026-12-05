#!/usr/bin/env bash
set -eu

cd "$(dirname "$0")"

if [[ $# -eq 0 ]]; then
  exec java src/Main.java \
    --catalogue data/man-utd-pl-catalogue-2026-27-2026-12-02.csv
fi

exec java src/Main.java "$@"
