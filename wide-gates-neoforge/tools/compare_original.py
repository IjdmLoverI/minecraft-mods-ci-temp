"""Compares the generated files with those of the original mod, for its 12 woods:

    python tools/compare_original.py <folder with the unpacked DoubleGates_1.21.11-1.1.0.jar>

Models are compared after the parent is put in: geometry, uv, rotation, faces, textures and display have to be equal. Recipes, loot tables and
advancements are brought to one format first, because the format of the game has changed. Prints what differs, exit code 1 if that is more than the
known additions.
"""
import json
import pathlib
import sys

OLD = pathlib.Path(sys.argv[1])
NEW = pathlib.Path(__file__).resolve().parent.parent / 'src/main/resources'
WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'pale_oak', 'mangrove', 'cherry', 'bamboo', 'crimson', 'warped']
KINDS = ['double_fence_gate', 'double_farm_gate']
ASSETS, DATA = 'assets/double_gates', 'data/double_gates'
problems, counts = [], {}


def load(root, path):
    file = root / path
    return json.loads(file.read_text(encoding='utf8')) if file.exists() else None


def compare(what, path, old, new):
    counts[what] = counts.get(what, 0) + 1
    if old != new:
        problems.append(path)


def model(root, path):
    m = load(root, path)
    while 'parent' in m:
        parent = load(root, f"{ASSETS}/models/{m.pop('parent').split(':')[1]}.json")
        m = {**parent, **m, 'textures': {**parent.get('textures', {}), **m.get('textures', {})}}
    return m


def loot(table):
    """The old table in the new format."""
    for pool in table['pools']:
        assert pool.pop('bonus_rolls', 0) == 0
        for part in [pool] + pool['entries']:
            conditions = part.pop('conditions', None)
            if conditions:
                [c] = conditions
                name = c.pop('condition')
                part['condition'] = {'type': name} if not c else {'type': 'minecraft:match_block', 'blocks': c['block'], 'state': c['properties']}
    return table


old_models = {p.relative_to(OLD).as_posix() for p in (OLD / ASSETS / 'models').rglob('*.json')}
new_models = {p.relative_to(NEW).as_posix() for p in (NEW / ASSETS / 'models').rglob('*.json') if not p.name.startswith(('template_', 'poplar_'))}
assert old_models == new_models, old_models ^ new_models
for path in sorted(old_models):
    compare('models', path, model(OLD, path), model(NEW, path))
for wood in WOODS:
    for kind in KINDS:
        name = f'{wood}_{kind}'
        for what in ('blockstates', 'items'):
            compare(what, f'{what}/{name}', load(OLD, f'{ASSETS}/{what}/{name}.json'), load(NEW, f'{ASSETS}/{what}/{name}.json'))
        compare('loot tables', f'loot/{name}', loot(load(OLD, f'{DATA}/loot_table/blocks/{name}.json')), load(NEW, f'{DATA}/loot_table/blocks/{name}.json'))
        recipe, advancement = (load(OLD, f'{DATA}/{p}/{name}.json') for p in ('recipe', 'advancement/recipes/redstone'))
        if wood == 'pale_oak':
            assert recipe is None and advancement is None  # forgotten in the original
            continue
        known = advancement['criteria']['has_the_recipe']['conditions']
        known['recipes'] = known.pop('recipe')
        compare('recipes', f'recipe/{name}', recipe, load(NEW, f'{DATA}/recipe/{name}.json'))
        compare('advancements', f'advancement/{name}', advancement, load(NEW, f'{DATA}/advancement/recipes/redstone/{name}.json'))
old_names = {k: v for k, v in load(OLD, f'{ASSETS}/lang/en_us.json').items() if 'eucalyptus' not in k}
new_names = {k: v for k, v in load(NEW, f'{ASSETS}/lang/en_us.json').items() if 'poplar' not in k}
compare('names', 'lang', old_names, new_names)
tag = 'data/minecraft/tags/item/fence_gates.json'
compare('tags', tag, set(load(OLD, tag)['values']), {v for v in load(NEW, tag)['values'] if 'poplar' not in v})
print(', '.join(f'{n} {what}' for what, n in counts.items()), 'compared,', f'{len(problems)} different', *problems[:20])
sys.exit(1 if problems else 0)
