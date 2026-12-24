"""Reads the log of one step of check.sh and says yes or NO to everything that has to be true. Exit code 1 if anything is not."""
import re
import sys

step, log = sys.argv[1], open(sys.argv[2], encoding="utf-8", errors="replace").read()
bad = 0


def want(text, true):
    global bad
    bad += not true
    print(f"  {text}: {'yes' if true else 'NO'}")


# What the probe said before each "report N done".
reports, start = {}, 0
for m in re.finditer(r"\[probe\] report (\d+) done", log):
    reports[int(m[1])], start = log[start:m.start()], m.end()


def own(n):
    m = re.search(r"own pigmen: (\d+) now, at most (\d+) at once", reports.get(n, ""))
    return (int(m[1]), int(m[2])) if m else (-1, -1)


def spawns(n, mob):
    line = re.search(r"natural spawns: \{(.*?)\}", reports.get(n, ""))
    m = line and re.search(re.escape(mob) + r" \(\w+\)=(\d+)", line[1])
    return -1 if not line else int(m[1]) if m else 0


def limit(n, name):
    now, most = own(n)
    want(f"{name}: about 10 pigmen ({now}, at most {most})", 5 <= now <= 14 and most <= 14)
    m = re.search(r"MONSTER=>(\d+).*?own pigmen: (\d+)", reports.get(n, ""))
    want(f"{name}: the game does not count them as monsters ({m and m.groups()})", bool(m) and m[1] == m[2])
    want(f"{name}: zombified piglins are more common", spawns(n, "minecraft:zombified_piglin") > spawns(n, "classicpigman:zombie_pigman") > 0)


wanted = {"1-spawning": 9, "2-walk": 7, "3-restart": 5, "4-without": 3}[step]
want(f"all {wanted} reports", sorted(reports) == list(range(1, wanted + 1)))
want("the mod is " + ("not loaded" if step == "4-without" else "loaded"), (re.search(r"^\s*- classicpigman ", log, re.M) is None) == (step == "4-without"))
# Perflib: a Windows with damaged performance counters, nothing of the game.
want("no error of the server", not [line for line in log.splitlines() if re.search(r"/(ERROR|FATAL)\]", line) and "Perflib" not in line])

if step == "1-spawning":
    limit(3, "normal")
    want("spawn_monsters off: none", own(4)[0] == 0 and spawns(4, "classicpigman:zombie_pigman") == 0)
    want("frozen: none", spawns(5, "classicpigman:zombie_pigman") == 0)
    want(f"data pack with limit 25: more ({own(6)})", 16 <= own(6)[0] <= 30)
    want("data pack without pigmen: none", own(7)[0] == 0 and spawns(7, "classicpigman:zombie_pigman") == 0)
    want("data pack without pigmen: zombified piglins as before", spawns(7, "minecraft:zombified_piglin") > 0)
    limit(8, "after the data packs")
    want("peaceful: none", own(9)[0] == 0 and spawns(9, "classicpigman:zombie_pigman") == 0)
if step == "2-walk":
    limit(4, "far away")
    limit(6, "back again")
    want("two pigmen for the next steps", "Test passed" in log)
if step == "3-restart":
    limit(3, "after the restart")
    want("the pigman of step 2 has its sword and its name", "golden_sword" in log and "Test passed" in log)
if step == "4-without":
    want("no pigmen, but zombified piglins", spawns(2, "classicpigman:zombie_pigman") == 0 and "minecraft:zombified_piglin" in reports.get(2, ""))
    want("the diamonds beside the lost eggs are there", "minecraft:diamond" in log)
sys.exit(1 if bad else 0)
