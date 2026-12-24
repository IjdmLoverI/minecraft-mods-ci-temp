"""All runs of SpawnCensus together. Each argument is one world seed, its logs joined with commas:
python tools/census_total.py seed1-a.log,seed1-b.log seed2-a.log,seed2-b.log
For each mob: births per block in the control (C) and with pigmen (M), the change, and its standard error. The error
comes from how much blocks of the same seed and kind differ, over all seeds."""
import collections
import re
import sys


def blocks(paths):
    out = []
    for path in paths.split(","):
        rows, mode = collections.defaultdict(collections.Counter), {}
        for line in open(path, encoding="utf-8", errors="replace"):
            m = re.search(r"\[census\] data;(\d+);(\w);born;([^;]+);([^;]+);(\d+)", line)
            if m:
                mode[m[1]] = m[2]
                rows[m[1]][m[4]] += int(m[5])
                rows[m[1]]["fortress: " + m[4]] += int(m[5]) if m[3] == "fortress" else 0
        out += [(mode[b], c) for b, c in rows.items()]
    return out


seeds = [blocks(arg) for arg in sys.argv[1:]]
print("blocks per seed (control, with pigmen):", [(sum(m == "C" for m, _ in s), sum(m == "M" for m, _ in s)) for s in seeds])
mobs = collections.Counter()
for seed in seeds:
    for _, c in seed:
        mobs.update(c)
for mob, total in mobs.most_common():
    if total < 1000 or "pigman" in mob:
        continue
    control = change = variance = squares = freedom = 0
    parts = []
    for seed in seeds:
        c, m = ([b[mob] for kind, b in seed if kind == k] for k in "CM")
        mc, mm = sum(c) / len(c), sum(m) / len(m)
        if min(mc, mm) < 20:
            continue  # too rare on this seed to say anything
        # relative spread of the blocks of this seed; the pooled one below is used for every seed
        squares += sum((x / mc - 1) ** 2 for x in c) + sum((x / mm - 1) ** 2 for x in m)
        freedom += len(c) + len(m) - 2
        control += mc
        change += mm - mc
        parts.append((mc, mm, 1 / len(c) + 1 / len(m)))
    if not parts:
        continue
    spread = (squares / freedom) ** 0.5
    error = sum((mc * spread) ** 2 * k for mc, _, k in parts) ** 0.5
    each = ", ".join(f"{100 * (mm / mc - 1):+.1f}%" for mc, mm, _ in parts)
    print(f"{mob:28} {control:8.0f} -> {control + change:8.0f}  {100 * change / control:+5.1f}% +- {100 * error / control:.1f}  "
          f"({change / error:+.1f} standard errors; by seed {each}; spread of a block {100 * spread:.1f}%)")
