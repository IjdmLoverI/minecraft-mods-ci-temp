"""Mobs in the saved Nether of a world: python tools/server/saved_mobs.py run/server/world
Counts them in stripes of 160 blocks along x, to see whether pigmen stay behind where the player has been."""
import collections
import pathlib
import struct
import sys
import zlib


def value(b, i, t):
    if t in (1, 2, 3, 4, 5, 6):
        fmt = {1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}[t]
        n = struct.calcsize(fmt)
        return struct.unpack_from(fmt, b, i)[0], i + n
    if t in (7, 11, 12):
        n = struct.unpack_from(">i", b, i)[0]
        return None, i + 4 + n * {7: 1, 11: 4, 12: 8}[t]
    if t == 8:
        n = struct.unpack_from(">H", b, i)[0]
        return b[i + 2:i + 2 + n].decode("utf-8", "replace"), i + 2 + n
    if t == 9:
        kind, n = b[i], struct.unpack_from(">i", b, i + 1)[0]
        i, out = i + 5, []
        for _ in range(n):
            v, i = value(b, i, kind)
            out.append(v)
        return out, i
    out = {}
    while b[i]:
        kind = b[i]
        n = struct.unpack_from(">H", b, i + 1)[0]
        name = b[i + 3:i + 3 + n].decode("utf-8", "replace")
        out[name], i = value(b, i + 3 + n, kind)
    return out, i + 1


mobs = ("classicpigman:zombie_pigman", "minecraft:zombified_piglin", "minecraft:piglin", "minecraft:hoglin", "minecraft:skeleton",
        "minecraft:enderman", "minecraft:ghast", "minecraft:magma_cube")
stripes, total = collections.defaultdict(collections.Counter), collections.Counter()
folder = next(p for p in pathlib.Path(sys.argv[1]).rglob("entities") if "nether" in str(p))
for path in sorted(folder.glob("*.mca")):
    data = path.read_bytes()
    for k in range(1024 if len(data) >= 8192 else 0):
        offset = struct.unpack_from(">I", data, 4 * k)[0] >> 8
        if not offset:
            continue
        length, kind = struct.unpack_from(">IB", data, offset * 4096)
        raw = data[offset * 4096 + 5:offset * 4096 + 4 + length]
        chunk, _ = value(zlib.decompress(raw) if kind == 2 else raw, 3, 10)
        for entity in chunk.get("Entities", []):
            if entity["id"] in mobs and not entity.get("PersistenceRequired"):
                name = entity["id"].split(":")[1] + (" (own limit)" if entity.get("UsesOwnLimit") else "")
                stripes[int(entity["Pos"][0] // 160)][name] += 1
                total[name] += 1
print("all:", dict(total))
for stripe in sorted(stripes):
    print(f"x {stripe * 160:6} to {stripe * 160 + 159:6}:", dict(stripes[stripe]))
