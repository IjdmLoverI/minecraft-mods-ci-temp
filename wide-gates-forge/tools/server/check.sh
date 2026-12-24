#!/bin/bash
# A real server that only has jars in its mods folder: the built mod and a stand-in player.
#   ./gradlew prepareServer && bash tools/server/check.sh
# 1-place: gates by command and by the player. 2-restart: they are still there and work. 3-without: the world opens without the mod.
# Logs: run/server/<step>.log. JAVA_HOME has to be a JDK 25. The exit code is 0 only if every wanted line says yes in every step.
ROOT=$(cd "$(dirname "$0")/../.." && { pwd -W 2>/dev/null || pwd; })   # absolute, because run/ can be a link to another disk
TOOLS="$ROOT/tools/server"
cd "$ROOT/run/server" || exit 1

start() {
    "$JAVA_HOME/bin/java" "@$ROOT/build/runs/server.args"
}

rm -rf world off; mkdir off
echo eula=true > eula.txt
printf '%s\n' online-mode=false server-ip=127.0.0.1 server-port=25735 white-list=false enforce-whitelist=false level-seed=20260101 'level-type=minecraft\:flat' \
    spawn-protection=16 view-distance=4 simulation-distance=4 > server.properties

bad=0
for step in 1-place 2-restart 3-without; do
    [ "$step" = 3-without ] && mv mods/*.jar off/
    : > "$step.log"; rm -f ended
    {
        for i in $(seq 180); do grep -q 'For help, type' "$step.log" && break; [ -e ended ] && break; sleep 1; done
        # "want <text> | <condition of the execute command>" becomes a line in the log that says yes or NO
        [ -e ended ] || while IFS= read -r line; do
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
        for i in $(seq 40); do [ -e ended ] && break; sleep 1; done
    } | { start > "$step.log" 2>&1; echo $? > ended; }
    code=$(cat ended)
    yes=$(grep -c ' : yes' "$step.log"); no=$(grep -c ' : NO' "$step.log"); wanted=$(grep -c '^want' "$TOOLS/$step.txt")
    echo "$step: server exit $code, $yes yes, $no NO, $wanted wanted, $(grep -c 'ERROR\|Exception' "$step.log") lines with errors"
    grep ' : NO' "$step.log"
    [ "$code" = 0 ] && [ "$no" = 0 ] && [ "$yes" = "$wanted" ] || bad=1
    grep -q 'For help, type' "$step.log" || { echo "the server did not start:"; tail -15 "$step.log"; break; }
done
mv off/*.jar mods/ 2>/dev/null
rm -rf world off ended
exit $bad
