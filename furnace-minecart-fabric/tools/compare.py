"""Before/after tables: python tools/compare.py folder_vanilla folder_fixed (each with sweep.csv of -Pmode=sweep, with and without -Pvanilla)."""
import csv
import sys
from collections import Counter, defaultdict

KEY = ("track", "dir", "carts", "type", "spacing", "push", "tickorder")
LINE = KEY[1:]


def load(folder):
    with open(folder + "/sweep.csv", newline="") as f:
        return {tuple(r[k] for k in KEY): r for r in csv.DictReader(f)}


def good(r):
    return r["apart"] == "false" and r["swaps"] == "0" and r["offrails"] == "0" and r["end"] in ("arrived", "3 laps", "time")


def pct(rows):
    rows = list(rows)
    return f"{100 * sum(rows) / len(rows):.1f}" if rows else "-"


old, new = load(sys.argv[1]), load(sys.argv[2])
holds = {k[1:] for k, r in old.items() if k[0] == "straight" and good(r)}
holds_new = {k[1:] for k, r in new.items() if k[0] == "straight" and good(r)}
print(f"{len(new)} runs each. Starts that hold on the straight in the unmodified game: {len(holds)} of {sum(k[0] == 'straight' for k in old)}, "
      f"with the mod {len(holds_new)}, lost by the mod {len(holds - holds_new)}\n")

tracks = list(dict.fromkeys(k[0] for k in old))
print("| track | whole before | whole after | furnace cart lost the front before | after | off the rails before | after |\n|---|---|---|---|---|---|---|")
for t in sorted(tracks):
    keys = [k for k in old if k[0] == t and k[1:] in holds]
    print(f"| {t} | {pct(good(old[k]) for k in keys)} | {pct(good(new[k]) for k in keys)} | {pct(int(old[k]['furnaceswaps']) > 0 for k in keys)} | "
          f"{pct(int(new[k]['furnaceswaps']) > 0 for k in keys)} | {pct(int(old[k]['offrails']) > 0 for k in keys)} | {pct(int(new[k]['offrails']) > 0 for k in keys)} |")

bad = [k for k in new if k[1:] in holds and not good(new[k])]
print(f"\nStarts that hold in the unmodified game but fail somewhere with the mod: {len(bad)}")
for k in bad:
    print("-", *k, new[k]["end"], "together", new[k]["together"], new[k]["breakat"], new[k]["firstswap"])

print("\nStart survival on the straight, %\n\n| carts | placed first | spacing | before | after |\n|---|---|---|---|---|")
for c in "1358":
    for o in "FB":
        for d in ("0.98", "1.0", "1.15"):
            keys = [k for k in old if k[0] == "straight" and (k[2], k[6], k[4]) == (c, o, d)]
            print(f"| {c} | {'furnace cart' if o == 'F' else 'last cart'} | {d} | {pct(good(old[k]) for k in keys)} | {pct(good(new[k]) for k in keys)} |")

started = [k for k in new if k[1:] in holds_new and not good(new[k])]
print(f"\nStarts that hold on the straight with the mod but fail on another track: {len(started)} of {sum(k[1:] in holds_new for k in new)}")
print(Counter((k[0], k[2], k[4], k[6], new[k]["breakat"]) for k in started).most_common(30))

print("\nSteps of the pulled carts per tick, blocks of rail, worst run, only starts that hold on the straight and runs that stay whole\n\n| track | runs before / after | largest step | largest change between two ticks | backward steps | gap |\n|---|---|---|---|---|---|")
for t in sorted(tracks):
    cells = []
    for data, start in ((old, holds), (new, holds_new)):
        v = [r for k, r in data.items() if k[0] == t and k[1:] in start and good(r)]
        cells.append((str(len(v)), *(["-"] * 4 if not v else [max(r["largeststep"] for r in v), max(r["largestchange"] for r in v), str(max(int(r["backsteps"]) for r in v)),
                      min(r["mingap"] for r in v) + "-" + f"{max(float(r['maxgap']) for r in v):.2f}"])))
    print("| " + t + " | " + " | ".join(a + " / " + b for a, b in zip(*cells)) + " |")

print("\nSpeed of the furnace cart, blocks per tick\n")
for t in ("straight", "curve_L", "up10", "down10", "hill"):
    out = []
    for data in (old, new):
        v = [float(r["distance"]) / int(r["ticks"]) for k, r in data.items() if k[0] == t]
        out.append(f"{min(v):.4f}-{max(v):.4f}")
    print(f"- {t}: before {out[0]}, after {out[1]}")
