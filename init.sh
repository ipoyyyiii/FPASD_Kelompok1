#!/usr/bin/env bash
set -eu

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

if ! command -v java >/dev/null 2>&1 || ! command -v javac >/dev/null 2>&1; then
  echo "Java runtime and compiler are required." >&2
  exit 1
fi

java -version
javac -version

if [[ ! -d src ]] || ! find src -type f -name '*.java' -print -quit | grep -q .; then
  echo "Preflight passed. No Java sources under src/ yet; application build and tests remain unverified."
  exit 0
fi

build_dir="$(mktemp -d)"
trap 'rm -rf "$build_dir"' EXIT
find src -type f -name '*.java' -print0 | xargs -0 javac -d "$build_dir"
echo "Java compilation passed. This does not replace behavior tests or a full demo."
