#!/bin/bash
# Runs in a container of the image from the Dockerfile here, with a copy of this project in /work. A real client on a hidden screen joins a real server.
#   run.sh server   the built jar on the server, no fix in the client
#   run.sh client   no fix on the server, the fix in the client
# Result: /work/run/result (pictures, frames.csv, logs)
cd /work
WHERE=$1
R=/work/run/result; rm -rf run/join-server "$R"; mkdir -p "$R" run/join-client run/join-server
cp tools/client/options.txt run/join-client/options.txt
cat > run/join-server/server.properties <<'P'
online-mode=false
server-ip=127.0.0.1
server-port=25733
level-type=minecraft\:flat
view-distance=6
simulation-distance=6
spawn-protection=0
white-list=false
enforce-whitelist=false
P
FIX=$([ "$WHERE" = client ] && echo true || echo false)
echo eula=true > run/join-server/eula.txt
sh ./gradlew --no-daemon joinClasses -PclientFix=$FIX > "$R/gradle.log" 2>&1 || exit 1
[ "$WHERE" = server ] || rm run/join-server/mods/furnaceminecartfix-*.jar
Xvfb :99 -screen 0 1280x720x24 -nolisten tcp & sleep 1
mkfifo /tmp/in; (sleep infinity > /tmp/in) &
(cd run/join-server && exec java -Xmx900M -cp fabric-server-launch.jar:. net.fabricmc.installer.ServerLauncher nogui) < /tmp/in > "$R/server.log" 2>&1 &
for i in $(seq 180); do grep -q "For help, type" "$R/server.log" && break; sleep 1; done
sh ./gradlew --no-daemon runJoinClient -PclientFix=$FIX > "$R/client.log" 2>&1 & CLIENT=$!
for i in $(seq 240); do grep -q "joined the game" "$R/server.log" && break; sleep 1; done
sleep 8
say() { cat > /tmp/in; }
say < tools/client/build.txt; sleep 6
say < tools/client/curve.txt; sleep 11
say < tools/client/slope.txt; sleep 11
echo "list" | say; sleep 1; echo "stop" | say; sleep 8
kill $CLIENT; pkill -f quickPlayMultiplayer; sleep 2
cp run/join-client/frames.csv "$R/"; cp -r run/join-client/screenshots "$R/"; ls "$R" "$R/screenshots" | tail -5
