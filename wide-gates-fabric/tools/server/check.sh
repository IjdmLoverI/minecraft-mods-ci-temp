#!/bin/bash
# A real server that only has jars in its mods folder: the built mod, the Fabric API, and a stand-in player.
#   ./gradlew prepareServer && bash tools/server/check.sh
# 1-place: gates by command and by the player. 2-restart: they are still there and work. 3-without: the world opens without the mod.
# Logs: run/server/<step>.log. JAVA_HOME has to be a JDK 25. Every line "want ... : yes" has to be there, no "want ... : NO".
cd "$(dirname "$0")/../../run/server" || exit 1
TOOLS=../../tools/server
SEP=:; [ "$OS" = Windows_NT ] && SEP=";"
rm -rf world off; mkdir off
echo eula=true > eula.txt
printf '%s\n' online-mode=false server-ip=127.0.0.1 server-port=25733 white-list=false enforce-whitelist=false level-seed=20260101 'level-type=minecraft\:flat' \
    spawn-protection=16 view-distance=4 simulation-distance=4 > server.properties

for step in 1-place 2-restart 3-without; do
    [ "$step" = 3-without ] && mv mods/double_gates-*.jar mods/standin.jar off/
    : > "$step.log"
    {
        for i in $(seq 300); do grep -q 'For help, type' "$step.log" && break; sleep 1; done
        # "want <text> | <condition of the execute command>" becomes a line in the log that says yes or NO
        while IFS= read -r line; do
            case "$line" in
                @sleep*) sleep "${line#@sleep }" ;;
                want*) text=${line%% | *}; condition=${line#* | }
                    case "$condition" in if*) opposite="unless ${condition#if }" ;; *) opposite="if ${condition#unless }" ;; esac
                    echo "execute $condition run say $text : yes"
                    echo "execute $opposite run say $text : NO" ;;
                *) echo "$line" ;;
            esac
        done < "$TOOLS/$step.txt"
        sleep 1
        echo stop
        sleep 8
    } | "$JAVA_HOME/bin/java" -Xmx1500M -cp "fabric-server-launch.jar$SEP." net.fabricmc.installer.ServerLauncher nogui > "$step.log" 2>&1
    echo "$step: server exit ${PIPESTATUS[1]}, $(grep -c ' : yes' "$step.log") yes, $(grep -c ' : NO' "$step.log") NO, $(grep -c '^want' "$TOOLS/$step.txt") wanted," \
        "$(grep -c 'ERROR\|Exception' "$step.log") errors"
done
mv off/* mods/
