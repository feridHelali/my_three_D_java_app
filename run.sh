#!/usr/bin/env bash
# Build (if needed) then launch the Swing app. Pure JDK 17+, no shading/shadows.
# Works on Ubuntu/Linux and Windows (Git Bash / MSYS2 / Cygwin).
set -euo pipefail

cd "$(dirname "$0")"

if [ ! -f "build/classes/com/threedjava/app/Main.class" ]; then
    ./build.sh
fi

# A Swing window needs a graphical session; warn instead of failing obscurely.
case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*)
        : # Windows always has a desktop session
        ;;
    *)
        if [ -z "${DISPLAY:-}" ] && [ -z "${WAYLAND_DISPLAY:-}" ]; then
            echo "warning: no DISPLAY/WAYLAND_DISPLAY set - the Swing UI needs a desktop session." >&2
            echo "         (on a remote shell, use: ssh -X, or run from the machine's desktop)" >&2
        fi
        ;;
esac

exec java -cp "build/classes" com.threedjava.app.Main "$@"
