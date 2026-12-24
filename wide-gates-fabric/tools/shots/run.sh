#!/bin/sh
# Runs in the container (tools/shots/Dockerfile), with a copy of this project in /work. Pictures: run/shots/screenshots
set -e
cd /work
mkdir -p run/shots
[ -f run/shots/scenes.txt ] || cp tools/shots/scenes.txt run/shots/scenes.txt
cp tools/shots/options.txt run/shots/options.txt
Xvfb :99 -screen 0 1280x720x24 -nolisten tcp &
sleep 2
sh ./gradlew --no-daemon runShots
