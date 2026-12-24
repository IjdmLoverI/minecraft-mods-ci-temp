"""Prints the tables of docs/reproduction.md from the csv files that runGameTestServer -Pmode=... writes.
python tools/tables.py [folder with the csv files, default build/minecart]"""
import csv, sys
from collections import defaultdict

DIR = sys.argv[1] if len(sys.argv) > 1 else "build/minecart"
GROUPS = {
    "straight": ["straight"],
    "curves": ["curve_L", "curve_R", "uturn_L", "uturn_R", "snake_L", "snake_R", "oval_L", "oval_R"],
    "tight U, diagonal": ["tight_uturn_L", "tight_uturn_R", "diagonal_L", "diagonal_R"],
    "up": ["up1", "up3", "up10"],
    "down": ["down1", "down3", "down10"],
    "hills": ["hill", "valley", "peak"],
    "curve + slope": [a + b for a in ("curve_up_", "up_curve_", "curve_down_", "down_curve_") for b in "LR"],
}


def load(name):
    with open(f"{DIR}/{name}.csv", newline="") as f:
        return list(csv.DictReader(f))


def setup(r):
    return tuple(r[k] for k in ("dir", "carts", "type", "spacing", "push", "tickorder"))


def good(r):
    return r["apart"] == "false" and r["swaps"] == "0" and r["offrails"] == "0" and r["end"] in ("arrived", "3 laps", "time")


def behind(r):
    return int(r["together"]) < int(r["carts"])


def front_lost(r):
    return int(r["furnaceswaps"]) > 0


def pct(rows, f):
    return f"{100 * sum(map(f, rows)) / len(rows):.0f}" if rows else "-"


def table(head, rows):
    print("| " + " | ".join(head) + " |\n|" + "---|" * len(head))
    for r in rows:
        print("| " + " | ".join(map(str, r)) + " |")
    print()


sweep = load("sweep")
holds = {setup(r) for r in sweep if r["track"] == "straight" and good(r)}
print(f"### Every track, unmodified game ({len(sweep)} runs, % of runs)\n")
by = defaultdict(list)
for r in sweep:
    by[r["track"]].append(r)
order = [t for g in GROUPS.values() for t in g]
rows = []
for t in order:
    v = by[t]
    w = [r for r in v if setup(r) in holds]
    rows.append([t, len(v), pct(v, good), len(w), pct(w, good), pct(w, behind), pct(w, front_lost), pct(w, lambda r: int(r["offrails"]) > 0),
                 pct(w, lambda r: int(r["pushreversedticks"]) > 0), pct(w, lambda r: int(r["flips"]) > 0)])
table(["track", "runs", "whole", "runs whose start holds on the straight", "whole", "carts left behind", "furnace cart lost the front", "cart off the rails", "push reversed", "furnace cart flipped"], rows)

print("### Straight track by start, unmodified game (% whole after 120 blocks)\n")
s = by["straight"]
table(["carts", "tick order", "0.98 apart", "1.0 apart", "1.15 apart"],
      [[c, "furnace cart placed first" if o == "F" else "furnace cart placed last"]
       + [pct([r for r in s if (r["carts"], r["tickorder"], r["spacing"]) == (c, o, d)], good) for d in ("0.98", "1.0", "1.15")]
       for c in "135" for o in "FB"])


def start(r):
    return "furnace cart behind, pushing" if r["role"] == "pusher" else "stand 40 ticks, last cart shoved" if r["shove"] != "0" else "stand 40 ticks" if r["settle"] != "0" else "fuelled at once"


for name, title in (("starts", "Ways to start, 3 carts, unmodified game"), ("starts-experimental", "The same with the minecart experiment on")):
    data = load(name)
    print(f"### {title} ({len(data)} runs, % whole; for pushing only 'whole' matters)\n")
    keys = list(dict.fromkeys((start(r), r["yaw"], "E/W" if r["dir"] in "ew" else "N/S") for r in data))
    tracks = list(dict.fromkeys(r["track"] for r in data))
    table(["start", "carts face", "line"] + tracks,
          [[k[0], "along the rail" if k[1] == "used" else "east, just placed", k[2]]
           + [pct([r for r in data if r["track"] == t and (start(r), r["yaw"], "E/W" if r["dir"] in "ew" else "N/S") == k], good) for t in tracks] for k in keys])

for name, title in (("factors", "One cause removed at a time"), ("without", "All causes removed, and all but one")):
    data = load(name)
    for carts in "135":
        print(f"### {title}, {carts} cart(s) (% whole / % furnace cart lost the front)\n")
        modes = list(dict.fromkeys(r["mode"] for r in data))
        out = []
        for m in modes:
            line = [m]
            for tracks in GROUPS.values():
                v = [r for r in data if r["mode"] == m and r["carts"] == carts and r["track"] in tracks]
                line.append(f"{pct(v, good)} / {pct(v, front_lost)}")
            out.append(line)
        table(["mode"] + list(GROUPS), out)
