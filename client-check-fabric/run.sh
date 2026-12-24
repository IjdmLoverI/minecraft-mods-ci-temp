#!/bin/bash
# Builds the three mods beside this folder, puts the finished jars into the mods folder of a real client, and lets it play scenes.txt on a
# virtual screen. Pictures: run/screenshots. Exit code 1 if the client does not get through or a mod is missing.
cd "$(dirname "$0")" || exit 1
HERE=$PWD
# The screen of the GitHub machine has no OpenGL for the game, the one of this container has.
if [ ! -e /.dockerenv ]; then
    docker build -q -t client-check . || exit 1
    exec docker run --rm --init -v "$(dirname "$HERE")":/work -w "/work/$(basename "$HERE")" client-check bash run.sh
fi
rm -rf run; mkdir -p run/mods; cp options.txt run/
for mod in wide-gates-fabric furnace-minecart-fabric zombie-pigman-fabric; do
    (cd "../$mod" && chmod +x gradlew && ./gradlew --no-daemon jar) || exit 1
    cp $(ls ../$mod/build/libs/*.jar | grep -v 'sources\|standin\|probe') run/mods/
done
ls -l run/mods; [ "$(ls run/mods | wc -l)" = 3 ] || exit 1
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe MESA_GL_VERSION_OVERRIDE=4.5 DISPLAY=:99
# Xvfb must not keep the output of this script open, or a pipe behind it (tee in CI) waits forever.
Xvfb :99 -screen 0 1280x720x24 -nolisten tcp > /dev/null 2>&1 &
XVFB=$!
trap 'pkill -f client-check-fabric/.gradle; kill $XVFB' EXIT
sleep 2
echo "[check] client starts at $(date +%T)"
# Without graphics the client shows a message box and waits, there is no point in waiting with it.
( sleep 20; until grep -qs 'Failed to create backend Vulkan' run/logs/latest.log; do sleep 3; done; echo "[check] no graphics"; pkill -f KnotClient ) &
timeout 600 ./gradlew --no-daemon runShots; code=$?
echo "[check] client ended at $(date +%T), exit $code"
bad=0; want() { if eval "$2"; then echo "  $1: yes"; else echo "  $1: NO"; bad=1; fi; }
LOG=run/logs/latest.log
want "client ended by itself" "[ $code = 0 ]"
for id in double_gates furnaceminecartfix classicpigman; do want "$id is loaded" "grep -q '^\s*- $id ' $LOG"; done
want "every picture is there" "[ \$(ls run/screenshots/*.png | wc -l) = $(grep -c '^shot' scenes.txt) ]"
want "two pigmen, one of them a baby" "grep -A3 'pigmen: 2 wanted' $LOG | grep -q 'Count: 2'"
want "no command failed" "! grep 'System chat' $LOG | grep -E 'Unknown|Incorrect|Expected|Invalid|Could not set|HERE'"
want "no error with a name of our mods" "! grep -E 'ERROR|Exception' $LOG | grep -E 'double_gates|doublegates|furnaceminecartfix|classicpigman'"
mkdir -p run/server; cp $LOG run/server/client.log
exit $bad
