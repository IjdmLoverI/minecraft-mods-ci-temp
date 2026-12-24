"""How evenly does a player see the carts move? python tools/client/frames.py folder_with_frames.csv"""
import csv
import math
import sys

runs, ids = [], None
for row in csv.reader(open(sys.argv[1] + "/frames.csv")):
    carts = [(int(row[i]), tuple(map(float, row[i + 1:i + 4]))) for i in range(3, len(row), 4)]
    now = [c[0] for c in carts]
    if now != ids:
        ids = now
        runs.append([])
    runs[-1].append((int(row[0]) / 1e6, int(row[1]), [c[1] for c in carts]))

for run in runs:
    if len(run) < 100 or len(run[0][2]) < 4:
        continue
    print(f"train: {len(run)} frames in {run[-1][0] - run[0][0]:.1f} s")
    start = run[0][0] + 2
    for cart in range(len(run[0][2])):
        fastest = back = worst_gap = 0
        closest = 99
        last = None
        for (t0, _, a), (t1, _, b) in zip(run, run[1:]):
            d = [q - p for p, q in zip(a[cart], b[cart])]
            size = math.hypot(d[0], d[2])
            if t0 > start:
                fastest = max(fastest, size)
                if last and size > 0.004 and d[0] * last[0] + d[2] * last[2] < 0:
                    back += 1
                if cart:
                    gap = math.hypot(b[cart][0] - b[cart - 1][0], b[cart][2] - b[cart - 1][2])
                    closest, worst_gap = min(closest, gap), max(worst_gap, gap)
            if size > 0.004:
                last = d
        print(f"  cart {cart}: largest step in a frame {fastest:.3f}, backward frames {back}" + (f", gap {closest:.2f}-{worst_gap:.2f}" if cart else ""))
