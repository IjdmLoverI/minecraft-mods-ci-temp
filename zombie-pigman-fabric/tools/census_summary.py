"""Sums up runs of SpawnCensus. Usage: python tools/census_summary.py run1.log run2.log ...
C blocks are controls without pigmen, M blocks are with them. Each number is the mean over the blocks, with the
lowest and the highest block in brackets."""
import collections
import re
import sys

blocks = []
for path in sys.argv[1:]:
    rows = collections.defaultdict(collections.Counter)
    mode = {}
    for line in open(path, encoding="utf-8", errors="replace"):
        t = re.search(r"\[census\] data;(\d+);(\w);(spawner [^;]+);([^;]+);(\d+)", line)
        if t:
            rows[t[1]]["tick", "all", f"{t[3]}: {t[4]}"] += int(t[5])
        m = re.search(r"\[census\] data;(\d+);(\w);([^;]+);([^;]+);([^;]+);(\d+)", line)
        if m and not t:
            block, mode[m[1]], kind, place, mob, n = m[1], m[2], m[3], m[4], m[5], int(m[6])
            rows[block][kind, place, mob] += n
    for block, c in rows.items():
        out = collections.Counter()
        for (kind, place, mob), n in c.items():
            if kind == "born":
                out["born", "all places", mob] += n
                out["born", "all places", "TOTAL"] += n
                if place in ("nether_wastes", "fortress"):
                    out["born", place, mob] += n
            elif kind == "living":
                out["living", "all places", mob] += n / c["snapshots", "all", "-"]
                out["living", "all places", "TOTAL"] += n / c["snapshots", "all", "-"]
            elif kind == "tick":
                out["tick", "all places", mob] += n
            elif kind != "snapshots":
                out["tick", "all places", kind] += n
        blocks.append((mode[block], out))

C = [b for m, b in blocks if m == "C"]
M = [b for m, b in blocks if m == "M"]
print(f"{len(C)} control blocks, {len(M)} blocks with pigmen")
if not C or not M:  # only one kind so far: show it alone
    C, M = C or M, M or C
    print("only one kind of block, shown in both columns")


def show(values):
    return f"{sum(values) / len(values):8.1f} ({min(values):.0f}-{max(values):.0f})"


for kind in ("born", "living", "tick"):
    for place in ("nether_wastes", "fortress", "all places"):
        mobs = {k[2] for b in C + M for k in b if k[0] == kind and k[1] == place}
        if mobs:
            print(f"\n{kind}, {place}")
        for mob in sorted(mobs, key=lambda m: -sum(b[kind, place, m] for b in C + M)):
            c, m = ([b[kind, place, mob] for b in side] for side in (C, M))
            mc, mm = sum(c) / len(c), sum(m) / len(m)
            sd = (sum((x - mc) ** 2 for x in c) / max(1, len(c) - 1)) ** 0.5
            sm = (sum((x - mm) ** 2 for x in m) / max(1, len(m) - 1)) ** 0.5
            err = (sd ** 2 / len(c) + sm ** 2 / len(m)) ** 0.5
            change = f"{100 * (mm / mc - 1):+6.1f}%, {(mm - mc) / err:+5.1f} standard errors" if mc and err else ""
            print(f"  {mob:22} control {show(c):28} with {show(m):28} {change}")
