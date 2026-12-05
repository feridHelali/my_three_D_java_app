#!/usr/bin/env bash
# Canonical build: pure JDK 17 javac, no external dependencies.
#   main -> build/classes   test -> build/test-classes
set -euo pipefail

cd "$(dirname "$0")"

SRC_MAIN="src/main/java"
SRC_TEST="tests"
OUT="build/classes"
TEST_OUT="build/test-classes"

rm -rf "$OUT" "$TEST_OUT"
mkdir -p "$OUT" "$TEST_OUT" build

# ---- main ----
find "$SRC_MAIN" -name '*.java' | sort > build/sources.txt
javac -Xlint:all -Werror -d "$OUT" @build/sources.txt
echo "Compiled main OK -> $OUT"

# ---- test ----
if [ -d "$SRC_TEST" ] && find "$SRC_TEST" -name '*.java' -print -quit | grep -q .; then
    find "$SRC_TEST" -name '*.java' | sort > build/test-sources.txt
    javac -Xlint:all -Werror -cp "$OUT" -d "$TEST_OUT" @build/test-sources.txt
    echo "Compiled test OK -> $TEST_OUT"
    # headless core verification
    java -cp "$OUT:$TEST_OUT" com.threedjava.SelfTest
else
    echo "No tests found."
fi
