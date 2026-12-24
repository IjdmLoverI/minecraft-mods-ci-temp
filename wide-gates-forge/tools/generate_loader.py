"""Writes the files that only this loader needs, from the shared ones. tools/sync.sh runs it.

- One file for every game test, with its limit of ticks and its distance to the others.
- The empty place for the game tests, 8 blocks in every direction.
"""
import gzip
import json
import pathlib
import re
import shutil
import struct

ROOT = pathlib.Path(__file__).resolve().parent.parent
BRIDGE = next((ROOT / 'src/forge_tests').rglob('*GatesTests.java')).read_text('utf-8')
for source in (ROOT / 'src/gametest/java').rglob('*.java'):
    assert '@GameTest' not in source.read_text('utf-8') or f'{source.stem}.class' in BRIDGE, f'{source.stem} is missing in the list of test classes'
ID = re.search(r'^mod_id=(\S+)', (ROOT / 'gradle.properties').read_text(), re.M)[1]
TESTS = ROOT / 'src/forge_tests/resources/data' / f'{ID}_tests'


def write(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(content)


# Forge has no event for test instances. The numbers come from the annotations of the shared tests and of those for Forge.
shutil.rmtree(TESTS.parent, ignore_errors=True)
count = 0
for source in sorted([*(ROOT / 'src/gametest/java').rglob('*.java'), *(ROOT / 'src/forge_tests/java').rglob('*.java')]):
    for values, method in re.findall(r'@GameTest(?:\(([^)]*)\))?\s+public void (\w+)\(', source.read_text('utf-8')):
        values = dict(re.findall(r'(\w+) = (\w+)', values))
        assert set(values) <= {'maxTicks', 'padding'}, (source.name, method, values)
        name = re.sub(r'([a-z])([A-Z])', r'\1_\2', source.stem + '_' + method).lower()
        write(TESTS / f'test_instance/{name}.json', (json.dumps({
            'type': 'minecraft:function', 'function': f'{ID}_tests:{name}', 'environment': 'minecraft:default', 'structure': f'{ID}_tests:empty',
            'max_ticks': int(values.get('maxTicks', 20)), 'padding': int(values.get('padding', 0)),
        }, indent=2) + '\n').encode())
        count += 1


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
write(TESTS / 'structure/empty.nbt', gzip.compress(nbt, mtime=0))
print(f'{count} tests')
