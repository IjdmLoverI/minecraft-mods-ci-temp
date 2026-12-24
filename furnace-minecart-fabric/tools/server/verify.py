"""Reads the log of one step of check.sh and says yes or NO to everything that has to be true. Exit code 1 if anything is not."""
import re
import sys

step, log = sys.argv[1], open(sys.argv[2], encoding="utf-8", errors="replace").read()
bad = 0


def want(text, true):
    global bad
    bad += not true
    print(f"  {text}: {'yes' if true else 'NO'}")


carts = [tuple(float(x) for x in m) for m in re.findall(r"Minecart.* entity data: \[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]", log)]
follows = len(re.findall(r"entity data: \{\"furnaceminecartfix:follows\": \{leader:", log))
trains = {"1-save": 2, "2-restart": 4, "3-without": 2}[step]
want("all 8 carts are there each time", re.findall(r"Test passed\. Count: (\d+)", log) == ["8"] * (1 if step == "1-save" else 2))
want("the mod is " + ("not loaded" if step == "3-without" else "loaded"), (re.search(r"^\s*- furnaceminecartfix ", log, re.M) is None) == (step == "3-without"))
# Perflib: a Windows with damaged performance counters, nothing of the game.
want("no error of the server", not [line for line in log.splitlines() if re.search(r"/(ERROR|FATAL)\]", line) and "Perflib" not in line])
want(f"{trains} trains were read", len(carts) >= 4 * trains)
# Without the mod only the first look counts, as it was saved.
for t in range(trains):
    train = carts[4 * t:4 * t + 4]
    gaps = [sum((a - b) ** 2 for a, b in zip(p, q)) ** 0.5 for p, q in zip(train, train[1:])]
    want(f"train {t + 1} is whole, gaps {' '.join(f'{g:.2f}' for g in gaps)}", len(gaps) == 3 and max(gaps) < 1.7)
if step != "3-without":
    want("every pulled cart knows its leader", follows == 3 * trains)
if step == "2-restart":
    want("both trains went on", all(abs(carts[i][0] - carts[i + 8][0]) + abs(carts[i][2] - carts[i + 8][2]) > 5 for i in (0, 4)))
sys.exit(1 if bad else 0)
