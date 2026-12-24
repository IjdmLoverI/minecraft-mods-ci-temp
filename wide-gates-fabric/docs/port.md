# The port compared with the original

Original: Double Gates 1.1.0 for Fabric and Minecraft 1.21.x, file `DoubleGates_1.21.11-1.1.0.jar`, by DooieTruus. It was compared method by method with what is in that file.

## Equal

- The mod id `double_gates`, the names of all 24 blocks and items, the state properties `facing`, `open_state`, `powered`, `in_wall`, `open`, `part` with their values and what they mean. So gates of an old world stay what they are.
- All 240 models with geometry, uv, rotation and display, the blockstates, item models, names, recipes, recipe groups and loot tables. `tools/compare_original.py` checks this against the unpacked original.
- Placing: the clicked block becomes the left half and the right half goes to the player's right. Without room there it goes to the left, and the gate then faces the player.
- Opening by hand: away from the player, and the facing stays. Power and wind charges always open outwards, also a gate that was open inwards.
- Fence gates are lowered between walls, farm gates are not. The outline is as high between walls as elsewhere.
- Building blocks tab: fence gate, double fence gate, double farm gate. Nothing in the redstone tab.

## Repaired

Found by reading the code of the original, not by watching it in the game.

| In the original | Here |
|---|---|
| A piston moves one half away, the other one breaks or stays. | A piston breaks the gate, as it does with a door. |
| `/setblock`, `/fill` or fire on the left half: no item. An explosion of a creeper can also take the item. | Always one item. |
| Redstone and wind charges change `open_state` but not `open`. Mobs then see a closed fence in the open gate. | Both change together. Gates saved with the wrong value are put right by the next change to them. |
| A wind charge moves each half for itself, with two sounds. If it hits only one, the halves differ. | The whole gate moves once. |
| Redstone plays the closing sound when it opens, and the other way round. | The right sound. |
| By hand there are two game events, one for each half. | One. |
| A click on a lone half, or power next to it, ends in an error, because it sets the state of a gate on a block that is none. | Nothing happens to the other block. |
| A gate mirrored with a structure block falls apart. | The halves change places. |
| The second half is placed into mobs and players, and into a protected spawn. | That place counts as taken. |
| Fire where the second half goes makes the gate fall apart while it is placed. | It is replaced, as by a door. |
| The outline of an open gate that faces east or west is that of a closed one. | The same in all four directions. |
| The blocks are not in the block tag `fence_gates`, so an axe is not faster. | They are, and in the common tag `c:fence_gates/wooden`. |
| Crimson and warped double gates burn in a furnace, the other ones do not catch fire. | As the fence gate of that wood. |
| Pale oak has no recipes. | Added. |
| `in_wall` only follows a change that updates its neighbours. | It also follows commands and structures. |
| Names for eucalyptus gates that do not exist. | Left out. |

## Added

Double fence gates and double farm gates of poplar, which is new in 26.3.

## Not kept

Two empty example mixins of the mod template and the icon.
