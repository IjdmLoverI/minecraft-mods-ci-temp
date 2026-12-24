"""Writes the files that only this loader needs, from the shared ones. tools/sync.sh runs it.

- The flammable data map of NeoForge: every gate that is not in the tag non_flammable_wood burns like the gate of the game (5 and 20).
- The empty place for the game tests, 8 blocks in every direction.
"""
import gzip
import json
import pathlib
import re
import struct

ROOT = pathlib.Path(__file__).resolve().parent.parent
BRIDGE = next((ROOT / 'src/neoforge_tests').rglob('*GatesTests.java')).read_text('utf-8')
for source in (ROOT / 'src/gametest/java').rglob('*.java'):
    assert '@GameTest' not in source.read_text('utf-8') or f'{source.stem}.class' in BRIDGE, f'{source.stem} is missing in the list of test classes'
ID = re.search(r'^mod_id=(\S+)', (ROOT / 'gradle.properties').read_text(), re.M)[1]
SHARED = ROOT / 'src/main/resources'
gates = sorted(p.stem for p in (SHARED / f'assets/{ID}/blockstates').glob('*.json'))
no = json.loads((SHARED / 'data/minecraft/tags/item/non_flammable_wood.json').read_text())['values']
burn = {f'{ID}:{g}': {'burn_odds': 20, 'ignite_odds': 5} for g in gates if f'{ID}:{g}' not in no}
out = ROOT / 'src/neoforge/resources/data/neoforge/data_maps/block/flammable.json'
out.parent.mkdir(parents=True, exist_ok=True)
out.write_bytes((json.dumps({'values': burn}, indent=2) + '\n').encode())


def tag(kind, name, payload):
    return bytes([kind]) + struct.pack('>H', len(name)) + name.encode() + payload


def ints(*values):
    return bytes([3]) + struct.pack('>i', len(values)) + b''.join(struct.pack('>i', v) for v in values)


def objects(*values):
    return bytes([10]) + struct.pack('>i', len(values)) + b''.join(v + b'\0' for v in values)


air = b'minecraft:air'
nbt = tag(10, '', tag(9, 'size', ints(8, 8, 8)) + tag(9, 'entities', bytes([0]) + struct.pack('>i', 0))
          + tag(9, 'blocks', objects(tag(9, 'pos', ints(0, 0, 0)) + tag(3, 'state', struct.pack('>i', 0))))
          + tag(9, 'palette', objects(tag(8, 'id', struct.pack('>H', len(air)) + air)))
          + tag(3, 'DataVersion', struct.pack('>i', 5023)) + b'\0')
out = ROOT / f'src/neoforge_tests/resources/data/{ID}_tests/structure/empty.nbt'
out.parent.mkdir(parents=True, exist_ok=True)
out.write_bytes(gzip.compress(nbt, mtime=0))
print(f'{len(gates)} gates, {len(burn)} burn')
