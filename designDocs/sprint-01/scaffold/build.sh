#!/usr/bin/env bash
# Canonical build: pure JDK 17 javac, no external dependencies.
set -euo pipefail

cd "$(dirname "$0")"

SRC_MAIN="src/main/java"
SRC_TEST="src/test/java"
OUT="build/classes"
LIST="build/sources.txt"

mkdir -p "$OUT" build

# Compile main sources.
find "$SRC_MAIN" -name '*.java' | sort > "$LIST"
javac -Xlint:all -Werror -d "$OUT" @"$LIST"

# Compile tests (if any) against main.
if [ -d "$SRC_TEST" ] && find "$SRC_TEST" -name '*.java' | grep -q .; then
    find "$SRC_TEST" -name '*.java' | sort > build/test-sources.txt
    javac -Xlint:all -Werror -cp "$OUT" -d "$OUT" @build/test-sources.txt
fi

echo "Compiled OK -> $OUT"

# Run headless core verification.
java -cp "$OUT" com.threedjava.SelfTest
