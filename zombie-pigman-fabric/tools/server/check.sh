#!/bin/bash
# A real server with only jars in its mods folder: the finished mod, Fabric API and the probe (src/probe), which plays the player.
#   ./gradlew prepareServer, then bash tools/server/check.sh STEP
# Steps, in this order: 1-spawning (rules, data packs, freeze, peaceful), 2-walk (new world; the player goes far away and
# comes back), 3-restart (the same world), 4-without (the same world without the mod).
# In STEP.txt "wait for TEXT" waits for a line of the log, "! COMMAND" runs a shell command. Log: run/server/STEP.log
# Prints what the probe saw, then yes or NO to everything that has to be true. Exit code 1 if anything is not. Needs Python 3. JAVA_HOME has to be a JDK 25, or java on the path one.
step=$1
cd "$(dirname "$0")/../../run/server" || exit 1
TOOLS=../../tools/server
JAVA=${JAVA_HOME:+$JAVA_HOME/bin/}java
# On Windows python3 can be a stub that only opens the shop.
for PYTHON in python3 python; do "$PYTHON" -c "" 2>/dev/null && break; done
SEP=:; [ "$OS" = Windows_NT ] && SEP=";"
LOG=$step.log
mkdir -p off
if [ "$step" = 4-without ]; then mv mods/classicpigman-* off/; else mv off/classicpigman-* mods/ 2>/dev/null; fi
case "$step" in 1-*|2-*)
    rm -rf world
    echo eula=true > eula.txt
    printf '%s\n' online-mode=false server-ip=127.0.0.1 server-port=25734 white-list=true level-seed=20260101 difficulty=normal \
        view-distance=8 simulation-distance=8 max-tick-time=-1 spawn-protection=0 > server.properties ;;
esac
: > "$LOG"
waitfor() { for i in $(seq 1200); do grep -qF "$1" "$LOG" && return; sleep 0.5; done; }
{
    waitfor 'For help, type'
    while IFS= read -r line; do
        case "$line" in
            "wait for "*) waitfor "${line#wait for }" ;;
            "! "*) eval "${line#! }" ;;
            ""|"#"*) ;;
            *) echo "$line"; sleep 0.7 ;;
        esac
    done < "$TOOLS/$step.txt"
    echo stop
    sleep 5
} | "$JAVA" -Xmx1500M -cp "fabric-server-launch.jar$SEP." net.fabricmc.installer.ServerLauncher nogui > "$LOG" 2>&1
code=${PIPESTATUS[1]}
grep -E '\[probe\]|System chat|\[Server\]|ERROR|WARN.*(classicpigman|[Uu]nknown|[Ss]kipping|[Ii]nvalid)' "$LOG" | grep -v 'Perflib' | cut -c1-900
[ "$step" = 1-spawning ] || "$PYTHON" "$TOOLS/saved_mobs.py" world
echo "$step: server exit $code"
"$PYTHON" "$TOOLS/verify.py" "$step" "$LOG" && [ "$code" = 0 ]
