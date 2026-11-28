#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
: "${PLATFORM_JAR:?Set Android 19 android.jar path}"
: "${BUILD_TOOLS:?Set Android build-tools path}"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/classes" "$work/dex"
javac -encoding UTF-8 -source 7 -target 7 -bootclasspath "$PLATFORM_JAR" -d "$work/classes" ReleaseFiles.java
(cd "$work/classes" && zip -q "$work/classes.jar" ReleaseFiles.class)
"$BUILD_TOOLS/d8" --min-api 19 --lib "$PLATFORM_JAR" --output "$work/dex" "$work/classes.jar"
python3 - "$work/dex/classes.dex" <<'PY'
from pathlib import Path
import sys
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
with ZipFile("release-files.jar", "w") as jar:
    jar.writestr(ZipInfo("classes.dex", (2026,11,28,0,0,0)), Path(sys.argv[1]).read_bytes(), ZIP_DEFLATED)
PY
