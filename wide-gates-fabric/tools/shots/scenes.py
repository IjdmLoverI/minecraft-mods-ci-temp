"""Prints the scenes for the picture client: python tools/shots/scenes.py [--old] > scenes.txt

The scenes only use commands that Minecraft 1.21.11 has too, so the original mod can stand in the same ones. --old leaves out poplar.
The ground of the flat world is at -61, the first block above it at -60. Lines that begin with @ are for the client:

    @camera x y z atX atY atZ    the eye of the player, and where it looks
    @wait ticks
    @shot name
    @hud on|off    @view first|front    @search text
"""
import sys

sys.stdout.reconfigure(newline='\n')
WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'pale_oak', 'mangrove', 'cherry', 'bamboo', 'crimson', 'warped']
if '--old' not in sys.argv:
    WOODS.append('poplar')
STATES = ['closed', 'outwards', 'inwards']


def camera(name, eye, at):
    print('@camera', *eye, *at)
    print('@wait 30')
    print('@shot', name)


def clear():
    print('fill -4 -60 -13 21 -50 7 air')
    print('kill @e[type=item]')
    print('time set 4000')


def gate(x, y, z, block, state, in_wall):
    """Facing south: the left half is in the east, the right one in the west. Both before their neighbours, because the original cannot stand a lone half."""
    for part, dx in (('left', 1), ('right', 0)):
        print(f'setblock {x + dx} {y} {z} double_gates:{block}[facing=south,part={part},open_state={state},open={str(state != "closed").lower()},in_wall={str(in_wall).lower()}]')


def every_wood(kind, state, walls):
    """Three rows, one behind and above the other."""
    clear()
    for i, wood in enumerate(WOODS):
        row, column = divmod(i, 5)
        x, y, z = column * 3 + (3 if row == 2 else 0), -60 + row * 2, -row * 4
        if row:
            print(f'fill {x} -60 {z - 1} {x + 3} {y - 1} {z + 1} smooth_stone')
        gate(x + 1, y, z, f'{wood}_double_{kind}_gate', state, walls)
        for post in (x, x + 3):
            print(f'setblock {post} {y} {z} ' + ('cobblestone_wall' if walls else f'{wood}_fence'))


def one(wood, kind, state, walls):
    """A gate of the game on the left for comparison."""
    clear()
    gate(1, -60, 0, f'{wood}_double_{kind}_gate', state, walls)
    end = 'cobblestone_wall' if walls else f'{wood}_fence'
    facing = 'north' if state == 'inwards' else 'south'
    print(f'setblock -1 -60 0 {wood}_fence_gate[facing={facing},open={str(state != "closed").lower()},in_wall={str(walls).lower()}]')
    for x in (0, 3, -2):
        print(f'setblock {x} -60 0 {end}')


print('gamemode spectator @a')
print('weather clear')
print('@hud off')
for kind in ('fence', 'farm'):
    for state in STATES:
        for walls in (False, True):
            if walls and state == 'inwards':
                continue
            every_wood(kind, state, walls)
            camera(f'{kind}-all-{state}' + ('-walls' if walls else ''), (8, -52.5, 13), (8, -57.8, -2))
    for state in STATES:
        one('oak', kind, state, False)
        camera(f'{kind}-oak-{state}-front', (0.6, -58.1, 4.2), (1.6, -59.4, 0.5))
        camera(f'{kind}-oak-{state}-back', (3.4, -58.1, -3.2), (1.6, -59.4, 0.5))
    one('oak', kind, 'closed', True)
    camera(f'{kind}-oak-closed-wall', (0.6, -58.1, 4.2), (1.6, -59.4, 0.5))
for kind in ('fence', 'farm'):
    item = f'double_gates:oak_double_{kind}_gate'
    clear()
    print('gamemode creative @a')
    print(f'item replace entity @a weapon.mainhand with {item}')
    print(f'summon item 2 -59.9 2.5 {{Item:{{id:"{item}",count:1}},PickupDelay:32767s,NoGravity:0b}}')
    print('summon item 3.2 -59.9 2.5 {Item:{id:"minecraft:oak_fence_gate",count:1},PickupDelay:32767s}')
    print('@hud on')
    camera(f'{kind}-item', (2, -58.38, 5), (2, -59.2, 0))
    print('@view front')
    print('@wait 20')
    print(f'@shot {kind}-item-seen-by-others')
    print('@view first')
clear()
print('@search double')
print('@wait 20')
print('@shot inventory')
