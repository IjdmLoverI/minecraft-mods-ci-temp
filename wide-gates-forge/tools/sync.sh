#!/usr/bin/env bash
# Takes the shared files from the Fabric version of the mod at a commit: bash tools/sync.sh <commit> [path of wide-gates-fabric]
# With --check as the first argument it changes nothing and only tells whether the files here are those of tools/shared-commit.txt.
#
# Shared files are never edited here, what belongs to this loader is in src/<loader>*. They are the same byte for byte, except:
# - Java files of the mod and of the stand-in player that import net.fabricmc are left out, this loader has its own.
# - The tests lose their imports from net.fabricmc: the classes of the same names in src/<loader>_tests take their place.
set -euo pipefail
cd "$(dirname "$0")/.."
CHECK=0; if [ "${1:-}" = --check ]; then CHECK=1; shift; set -- "$(cat tools/shared-commit.txt)" "${1:-../wide-gates-fabric}"; fi
FABRIC="${2:-../wide-gates-fabric}"
COMMIT=$(git -C "$FABRIC" rev-parse --short=12 --verify "$1^{commit}")
SHARED="LICENSE docs/port.md src/main src/gametest src/standin tools/generate.py tools/compare_original.py tools/templates
    tools/server/1-place.txt tools/server/2-restart.txt tools/server/3-without.txt"
NEW=build/sync; rm -rf "$NEW"; mkdir -p "$NEW"
git -C "$FABRIC" archive "$COMMIT" $SHARED | tar -x -C "$NEW"
find "$NEW" -name fabric.mod.json -delete
{ grep -rlE '^import (static )?net\.fabricmc\.' "$NEW/src/main" "$NEW/src/standin" --include='*.java' || true; } | while read -r f; do echo "left out: ${f#"$NEW"/}"; rm "$f"; done
find "$NEW/src/gametest" -name '*.java' -exec sed -i -E '/^import (static )?net\.fabricmc\./d' {} +
find "$NEW" -type d -empty -delete
if [ "$CHECK" = 1 ]; then
  ok=0; for d in $SHARED; do diff -r "$NEW/$d" "$d" || ok=1; done
  [ "$ok" = 0 ] && echo "shared files are those of $COMMIT"; exit "$ok"
fi
for d in $SHARED; do rm -rf "$d"; mkdir -p "$(dirname "$d")"; cp -r "$NEW/$d" "$d"; done
echo "$COMMIT" > tools/shared-commit.txt
python tools/generate.py --check
python tools/generate_loader.py
echo "shared files of $COMMIT"
