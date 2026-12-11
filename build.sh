#!/usr/bin/env bash
# Canonical build: pure JDK 17+ javac, no external dependencies.
# Identical behaviour on Ubuntu/Linux and Windows (Git Bash / MSYS2 / Cygwin).
#   main -> build/classes   test -> build/test-classes, then headless SelfTest.
set -euo pipefail

cd "$(dirname "$0")"

# ---- environment check -----------------------------------------------------
if ! command -v javac >/dev/null 2>&1 || ! command -v java >/dev/null 2>&1; then
    echo "error: JDK not found. Install JDK 17+ and put java/javac on PATH." >&2
    echo "  Ubuntu: sudo apt install openjdk-17-jdk" >&2
    echo "  Windows: winget install --id EclipseAdoptium.Temurin.17.JDK" >&2
    exit 1
fi

JAVAC_VERSION=$(javac -version 2>&1)
JAVAC_MAJOR=$(printf '%s\n' "$JAVAC_VERSION" | sed -E 's/^javac ([0-9]+).*/\1/')
case "$JAVAC_MAJOR" in
    ''|*[!0-9]*) JAVAC_MAJOR=0 ;;
esac
if [ "$JAVAC_MAJOR" -lt 17 ]; then
    echo "error: JDK 17+ required (found: $JAVAC_VERSION)." >&2
    exit 1
fi
echo "Using $JAVAC_VERSION"

# Classpath separator: ';' for a Windows java.exe, ':' elsewhere.
case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*) CP_SEP=';' ;;
    *)                    CP_SEP=':' ;;
esac

SRC_MAIN="src/main/java"
SRC_TEST="tests"
OUT="build/classes"
TEST_OUT="build/test-classes"

rm -rf "$OUT" "$TEST_OUT"
mkdir -p "$OUT" "$TEST_OUT" build

# ---- main ------------------------------------------------------------------
find "$SRC_MAIN" -name '*.java' | sort > build/sources.txt
# --release 17 pins language/API level so JDK 17 on Ubuntu and JDK 21/25 on
# Windows produce bytecode with identical semantics.
javac --release 17 -Xlint:all -Werror -d "$OUT" @build/sources.txt
echo "Compiled main OK -> $OUT"

# ---- test ------------------------------------------------------------------
if [ -d "$SRC_TEST" ] && find "$SRC_TEST" -name '*.java' -print -quit | grep -q .; then
    find "$SRC_TEST" -name '*.java' | sort > build/test-sources.txt
    javac --release 17 -Xlint:all -Werror -cp "$OUT" -d "$TEST_OUT" @build/test-sources.txt
    echo "Compiled test OK -> $TEST_OUT"
    # headless core verification
    java -cp "$OUT${CP_SEP}$TEST_OUT" com.threedjava.SelfTest
else
    echo "No tests found."
fi
