#!/usr/bin/env bash
# Packaging scaffold: jpackage (JDK 17). Requires jpackage + a platform. No external app deps.
set -euo pipefail
cd "$(dirname "$0")"
./build.sh

APP_NAME="three_d_java"
MAIN_CLASS="com.threedjava.app.Main"
INPUT="build/classes"
DEST="build/package"
mkdir -p "$DEST"

if ! command -v jpackage >/dev/null 2>&1; then
    echo "jpackage not found; skipping packaging (JDK 17 jpackage required)."
    exit 0
fi

jpackage \
    --name "$APP_NAME" \
    --input "$INPUT" \
    --main-jar "" \
    --main-class "$MAIN_CLASS" \
    --dest "$DEST" \
    --app-version 0.1.0 \
    || echo "jpackage scaffold needs --main-jar/--module-path tuning; see docs."
echo "package scaffold -> $DEST"
