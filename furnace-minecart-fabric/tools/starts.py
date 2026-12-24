"""Ways to start a train of 3 carts: python tools/starts.py vanilla/starts.csv fixed/starts.csv (written by -Pmode=starts, with and without -Pvanilla)."""
import csv
import sys

KEY = ("track", "dir", "carts", "type", "spacing", "push", "tickorder", "settle", "role", "shove", "yaw")


def load(name):
    with open(name, newline="") as f:
        return {tuple(r[k] for k in KEY): r for r in csv.DictReader(f)}


def good(r):
    return r["apart"] == "false" and r["swaps"] == "0" and r["offrails"] == "0" and r["end"] in ("arrived", "3 laps", "time")


old, new = (load(a) for a in sys.argv[1:3])
assert old.keys() == new.keys()
tracks = ("straight", "curve_L", "curve_R", "up3", "down3")
print("| start | " + " | ".join(tracks) + " |\n|---|" + "---|" * len(tracks))
for title, settle, shove in (("fuelled at once", "0", "0"), ("stood 40 ticks", "40", "0"), ("stood 40 ticks, last cart nudged", "40", "200")):
    cells = []
    for t in tracks:
        keys = [k for k in old if k[0] == t and k[8] == "puller" and k[7] == settle and k[9] == shove]
        cells.append(f"{sum(good(old[k]) for k in keys)} / {sum(good(new[k]) for k in keys)} of {len(keys)}")
    print(f"| {title} | " + " | ".join(cells) + " |")
pull = [k for k in old if k[8] == "puller"]
print("\nlost by the mod:", sum(good(old[k]) and not good(new[k]) for k in pull))
hold = [k for k in pull if k[0] == "straight" and good(new[k])]
print("hold on the straight with the mod:", len(hold), "of them not whole on the other tracks:",
      sum(not good(new[(t,) + k[1:]]) for k in hold for t in tracks[1:]), "of", 4 * len(hold))
