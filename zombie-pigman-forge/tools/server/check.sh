#!/bin/bash
# The finished jar on a dedicated server. Usage: tools/server/check.sh <absolute log file> <command file> [keep] [without]
# Starts the server with the jar of build/libs in run/probeServer/mods, types the lines of the command file, then "stop".
# "keep" keeps the world of the run before, "without" leaves the jar out. run/probeServer needs an eula.txt.
# First: ./gradlew writeRuns. JAVA_HOME has to be a Java 25.
# "wait for TEXT" waits until the log has TEXT, "! COMMAND" runs a shell command.
cd "$(dirname "$0")/../.." || exit 1
LOG=$1; COMMANDS=$2; shift 2
D=run/probeServer
ARGS=$(pwd)/build/runs/probeServer.args
case "$ARGS" in /?/*) ARGS=$(cygpath -m "$ARGS") ;; esac
mkdir -p $D/mods
[ -f $D/eula.txt ] || { echo "no $D/eula.txt"; exit 1; }
cp tools/server/server.properties $D/server.properties
rm -f $D/mods/classicpigman*.jar
case " $* " in *" without "*) ;; *) cp build/libs/classicpigman-forge-26.3-*.jar $D/mods/ || exit 1 ;; esac
case " $* " in *" keep "*) ;; *) rm -rf $D/world ;; esac
: > "$LOG"
rm -f $D/gone
# gives up when the server is gone, or after 10 minutes
waitfor() { for _ in $(seq 1 1200); do grep -qF "$1" "$LOG" && return; [ -e $D/gone ] && return; sleep 0.5; done; }
{
  waitfor 'For help, type'
  sleep 2
  while IFS= read -r line; do
    case "$line" in
      "wait for "*) waitfor "${line#wait for }" ;;
      "! "*) eval "${line#! }" >&2 ;;
      ""|"#"*) ;;
      *) echo "$line"; sleep 0.7 ;;
    esac
  done < "$COMMANDS"
  sleep 1
  echo stop
  sleep 5
} | (cd $D && "${JAVA_HOME:+$JAVA_HOME/bin/}java" "@$ARGS" >> "$LOG" 2>&1; rc=$?; touch gone; exit $rc)
rc=${PIPESTATUS[1]}
echo "server exit $rc"
exit "$rc"
