#!/bin/bash
# A server that only has the built jar in its mods folder and none of this project's classes. One train drives into a curve, one onto a slope. The
# server saves them, starts again and lets them drive on. At last it opens the world without the fix.
# It is Forge as the build puts it together (gradle/forge.gradle), not a server made by the Forge installer.
#   ./gradlew build writeServer && bash tools/server/check.sh       all three steps
#   bash tools/server/check.sh 2-restart                            one step
# Logs: run/server/<step>.log. JAVA_HOME has to be a JDK 25.
cd "$(dirname "$0")/../.." || exit 1
mkdir -p run/server/mods; cd run/server || exit 1

for step in ${1:-1-save 2-restart 3-without}; do
    rm -f mods/*.jar
    [ "$step" = 3-without ] || cp ../../build/libs/furnaceminecartfix-forge-*.jar mods/
    if [ "$step" = 1-save ]; then
        rm -rf world
        echo eula=true > eula.txt
        printf '%s\n' online-mode=false server-ip=127.0.0.1 server-port=25734 white-list=false enforce-whitelist=false level-seed=20260101 view-distance=4 simulation-distance=4 > server.properties
    fi
    : > "$step.log"
    {
        for i in $(seq 180); do grep -q 'For help, type' "$step.log" && break; sleep 1; done
        while IFS= read -r line; do case "$line" in @sleep*) sleep "${line#@sleep }";; *) echo "$line";; esac; done < "../../tools/server/$step.txt"
        echo stop
        sleep 8
    } | "$JAVA_HOME/bin/java" @../../build/runs/server.args > "$step.log" 2>&1
    echo "$step: server exit ${PIPESTATUS[1]}"
done
