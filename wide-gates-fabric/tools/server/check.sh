#!/bin/bash
# A real server that only has jars in its mods folder: the built mod, the Fabric API, and a stand-in player.
#   ./gradlew prepareServer && bash tools/server/check.sh
# 1-place: gates by command and by the player. 2-restart: they are still there and work. 3-without: the world opens without the mod.
# Logs: run/server/<step>.log. JAVA_HOME, or java in the path, has to be a JDK 25. Every "want" has to say yes. Exit code 1 if not.
cd "$(dirname "$0")/../../run/server" || exit 1
TOOLS=../../tools/server
SEP=:; [ "$OS" = Windows_NT ] && SEP=";"
rm -rf world off; mkdir off
bad=0
echo eula=true > eula.txt
printf '%s\n' online-mode=false server-ip=127.0.0.1 server-port=25733 white-list=false enforce-whitelist=false level-seed=20260101 'level-type=minecraft\:flat' \
    spawn-protection=16 view-distance=4 simulation-distance=4 > server.properties

for step in 1-place 2-restart 3-without; do
    [ "$step" = 3-without ] && mv mods/double-gates-*.jar mods/standin.jar off/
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
    } | "${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xmx1500M -cp "fabric-server-launch.jar$SEP." net.fabricmc.installer.ServerLauncher nogui > "$step.log" 2>&1
    code=${PIPESTATUS[1]}
    yes=$(grep -c ' : yes' "$step.log"); no=$(grep -c ' : NO' "$step.log"); wanted=$(grep -c '^want' "$TOOLS/$step.txt"); errors=$(grep -c 'ERROR\|Exception' "$step.log")
    echo "$step: server exit $code, $yes yes, $no NO, $wanted wanted, $errors errors"
    [ "$code" = 0 ] && [ "$yes" = "$wanted" ] && [ "$no" = 0 ] || bad=1
done
mv off/* mods/
exit $bad
