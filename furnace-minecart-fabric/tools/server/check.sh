#!/bin/bash
# A real server that only has the built jar and the Fabric API jar in its mods folder. One train drives into a curve, one onto a slope. The server
# saves them, starts again and lets them drive on. At last it opens the world without the fix.
#   ./gradlew build prepareJoinServer && bash tools/server/check.sh            all three steps
#   bash tools/server/check.sh 2-restart [command to run beside the server]    one step
# Logs: run/join-server/<step>.log. JAVA_HOME has to be a JDK 25. Needs Python 3. Exit code 1 if anything is not as it should be.
cd "$(dirname "$0")/../../run/join-server" || exit 1
TOOLS=../../tools/server
FIX=$(ls mods off 2>/dev/null | grep furnaceminecartfix | head -1)
# On Windows python3 can be a stub that only opens the shop.
for PYTHON in python3 python; do "$PYTHON" -c "" 2>/dev/null && break; done
bad=0
[ -n "$FIX" ] || { echo "the mod is not in mods"; exit 1; }
SEP=:; [ "$OS" = Windows_NT ] && SEP=";"

for step in ${1:-1-save 2-restart 3-without}; do
    mkdir -p off
    if [ "$step" = 3-without ]; then mv "mods/$FIX" off/ 2>/dev/null; else mv "off/$FIX" mods/ 2>/dev/null; fi
    if [ "$step" = 1-save ]; then
        rm -rf world
        echo eula=true > eula.txt
        printf '%s\n' online-mode=false server-ip=127.0.0.1 server-port=25733 white-list=false enforce-whitelist=false level-seed=20260101 view-distance=4 simulation-distance=4 > server.properties
    fi
    : > "$step.log"
    {
        for i in $(seq 300); do grep -q 'For help, type' "$step.log" && break; sleep 1; done
        while IFS= read -r line; do case "$line" in @sleep*) sleep "${line#@sleep }";; *) echo "$line";; esac; done < "$TOOLS/$step.txt"
        [ -n "$2" ] && eval "$2" >&2
        echo stop
        sleep 8
    } | "$JAVA_HOME/bin/java" -Xmx1500M -cp "fabric-server-launch.jar$SEP." net.fabricmc.installer.ServerLauncher nogui > "$step.log" 2>&1
    code=${PIPESTATUS[1]}
    echo "$step: server exit $code"
    [ "$code" = 0 ] || bad=1
    "$PYTHON" "$TOOLS/verify.py" "$step" "$step.log" || bad=1
done
exit $bad
