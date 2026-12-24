"""Writes every json file of the mod for all woods. Run it after a change here or in tools/templates, do not edit the files by hand:

    python tools/generate.py            writes the files
    python tools/generate.py --check    only compares them, exit code 1 if something differs

The shapes in tools/templates are those of the original mod by DooieTruus, one file for each form. It has the same ones for each of its woods.
"""
import json
import pathlib
import sys

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent / 'src/main/resources'
ID = 'double_gates'
WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'pale_oak', 'mangrove', 'cherry', 'poplar', 'bamboo', 'crimson', 'warped']
DO_NOT_BURN = ['crimson', 'warped']
KINDS = {
    'double_fence_gate': {'pattern': ['###', '#W#', '#W#'], 'group': 'wooden_double_fence_gate', 'lowered': True},
    # The original has no lowered models for farm gates: they stand between walls as high as elsewhere.
    'double_farm_gate': {'pattern': ['#W#', '#W#', '#W#'], 'group': 'double_farm_gate', 'lowered': False},
}
FILES = {}


def write(path, content):
    FILES[path] = json.dumps(content, indent=2) + '\n'


def title(name):
    return ' '.join(word.capitalize() for word in name.split('_'))


def gate(wood, kind):
    name = f'{wood}_{kind}'
    full = f'{ID}:{name}'
    lowered = KINDS[kind]['lowered']

    forms = {'inventory'}
    variants = {}
    for facing, angle in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for in_wall in (['false', 'true'] if lowered else [None]):
            for open_state in ('closed', 'inwards', 'outwards'):
                for part in ('left', 'right'):
                    form = ('wall_' if in_wall == 'true' else '') + part + ('' if open_state == 'closed' else '_' + open_state)
                    forms.add(form)
                    key = f'facing={facing},' + (f'in_wall={in_wall},' if lowered else '') + f'open_state={open_state},part={part}'
                    variants[key] = {'model': f'{ID}:block/{name}_{form}', **({'y': angle} if angle else {})}
    write(f'assets/{ID}/blockstates/{name}.json', {'variants': variants})
    planks = f'minecraft:block/{wood}_planks'
    for form in sorted(forms):
        write(f'assets/{ID}/models/block/{name}_{form}.json',
              {'parent': f'{ID}:block/template_{kind}_{form}', 'textures': {'particle': planks, 'texture': planks}})
    write(f'assets/{ID}/items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'{ID}:block/{name}_inventory'}})

    write(f'data/{ID}/loot_table/blocks/{name}.json', {
        'type': 'minecraft:block',
        'pools': [{
            'condition': {'type': 'minecraft:survives_explosion'},
            'entries': [{
                'type': 'minecraft:item',
                'condition': {'type': 'minecraft:match_block', 'blocks': full, 'state': {'part': 'left'}},
                'name': full,
            }],
            'rolls': 1,
        }],
        'random_sequence': f'{ID}:blocks/{name}',
    })
    write(f'data/{ID}/recipe/{name}.json', {
        'type': 'minecraft:crafting_shaped',
        'category': 'redstone',
        'group': KINDS[kind]['group'],
        'key': {'#': 'minecraft:stick', 'W': f'minecraft:{wood}_planks'},
        'pattern': KINDS[kind]['pattern'],
        'result': {'count': 1, 'id': full},
    })
    write(f'data/{ID}/advancement/recipes/redstone/{name}.json', {
        'parent': 'minecraft:recipes/root',
        'criteria': {
            f'has_{wood}_planks': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': f'minecraft:{wood}_planks'}]}},
            'has_the_recipe': {'trigger': 'minecraft:recipe_unlocked', 'conditions': {'recipes': full}},
        },
        'requirements': [['has_the_recipe', f'has_{wood}_planks']],
        'rewards': {'recipes': [full]},
    })


def build():
    for path in sorted((HERE / 'templates').glob('*.json')):
        FILES[f'assets/{ID}/models/block/template_{path.name}'] = path.read_text(encoding='utf8')
    for kind in KINDS:
        for wood in WOODS:
            gate(wood, kind)
    names = [f'{w}_{k}' for k in KINDS for w in WOODS]
    write(f'assets/{ID}/lang/en_us.json', {f'block.{ID}.{n}': title(n) for n in names})
    every = {'values': [f'{ID}:{n}' for n in names]}
    for what in ('block', 'item'):
        write(f'data/minecraft/tags/{what}/fence_gates.json', every)
        write(f'data/c/tags/{what}/fence_gates/wooden.json', every)  # the common tag of Fabric and NeoForge, which has the gates of the game too
    write('data/minecraft/tags/item/non_flammable_wood.json', {'values': [f'{ID}:{w}_{k}' for w in DO_NOT_BURN for k in KINDS]})


def main():
    build()
    there = {p.relative_to(ROOT).as_posix(): p for p in ROOT.rglob('*.json') if p.name != 'fabric.mod.json'}
    if '--check' in sys.argv:
        wrong = [n for n in FILES if n not in there or there[n].read_bytes() != FILES[n].encode()] + [n for n in there if n not in FILES]
        print(f'{len(FILES)} files,', 'all as generated' if not wrong else 'different: ' + ', '.join(wrong))
        sys.exit(1 if wrong else 0)
    for name, path in there.items():
        if name not in FILES:
            path.unlink()
    for name, text in FILES.items():
        path = ROOT / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(text.encode())
    print(f'{len(FILES)} files written')


main()
