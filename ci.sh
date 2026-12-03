#!/usr/bin/env bash
# CI: clean build + tests. Pure JDK 17; no external deps.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf build
./build.sh
echo "CI OK"
