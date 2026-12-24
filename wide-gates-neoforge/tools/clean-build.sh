#!/bin/bash
# Builds the jar again from a fresh clone of the last commit and compares it with build/libs: bash tools/clean-build.sh <empty folder>
# If they are the same, it writes the source archive next to the jar.
cd "$(dirname "$0")/.." || exit 1
ROOT=$(pwd -W 2>/dev/null || pwd); TO="${1:?folder}"
[ -z "$(git status --porcelain)" ] || { echo "commit first"; exit 1; }
[ ! -e "$TO" ] || [ -z "$(ls -A "$TO")" ] || { echo "$TO is not empty"; exit 1; }
git clone -q --no-hardlinks "$ROOT" "$TO" && cd "$TO" && sh ./gradlew --no-daemon jar || exit 1
jar=$(cd build/libs && ls *.jar) || exit 1
sha256sum "$ROOT/build/libs/$jar" "build/libs/$jar"
cmp "$ROOT/build/libs/$jar" "build/libs/$jar" || { echo "DIFFERENT"; exit 1; }
git -C "$ROOT" archive --format=zip --prefix="${jar%.jar}/" -o "$ROOT/build/libs/${jar%.jar}-sources.zip" HEAD
echo "the same jar from a clean checkout, sources: build/libs/${jar%.jar}-sources.zip"
