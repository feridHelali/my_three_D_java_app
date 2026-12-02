#!/usr/bin/env bash
# Build (if needed) then launch the Swing app. No shading/shadows; pure JDK 17.
set -euo pipefail

cd "$(dirname "$0")"

if [ ! -d build/classes ] || [ -z "$(ls -A build/classes 2>/dev/null)" ]; then
    ./build.sh
fi

# run Swing UI (needs a display); pass --smoke? not in run.sh; use ./build.sh for tests.
exec java -cp "build/classes" com.threedjava.app.Main "$@"
