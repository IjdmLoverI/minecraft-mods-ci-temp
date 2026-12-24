#!/bin/bash
# Everything in one go: compile, jar, all game tests, then the finished jar on a real server. JAVA_HOME has to be a JDK 25.
# The exit code is 0 only if all of it is right. Logs: run/gameTestServer/logs, run/server/*.log.
cd "$(dirname "$0")/.." || exit 1
git log -1 --format='commit %h %s'; [ -z "$(git status --porcelain)" ] || echo "WARNING: there are changes that are not committed"
rm -f build/libs/*.jar
sh ./gradlew --no-daemon -Dorg.gradle.parallel=false --continue prepareServer runGameTestServer; build=$?
ls -la build/libs
log=run/gameTestServer/logs/latest.log
expected=$(grep -rh '^    @GameTest' src/gametest/java src/forge_tests/java | wc -l)
ran=$(grep -aoE '[0-9]+ GAME TESTS COMPLETE' "$log" | grep -oE '^[0-9]+' | tail -1)
grep -aE 'GAME TESTS COMPLETE|required tests|^.*   - [a-z_]+:' "$log" | cut -c1-400
tests=1; [ "$build" = 0 ] && grep -aqE 'All [0-9]+ required tests passed' "$log" && [ "${ran:-0}" -ge "$expected" ] && tests=0
server=1
if ls build/libs/*.jar run/server/mods/standin.jar > /dev/null 2>&1; then bash tools/server/check.sh; server=$?; fi
rm -rf run/gameTestServer/world run/gameTestServer/gametestworld
echo "RESULT: gradle exit $build, game tests ${ran:-0} of $expected $([ "$tests" = 0 ] && echo right || echo WRONG), server $([ "$server" = 0 ] && echo right || echo WRONG)"
[ "$tests" = 0 ] && [ "$server" = 0 ]
