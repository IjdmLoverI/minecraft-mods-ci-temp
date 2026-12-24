# Forge and the shared code

The block, the item, all json files of the game's formats and the tests are those of the Fabric version, taken over by `tools/sync.sh`. What differs:

| | Fabric | Forge 26.3-66.1.13 |
|---|---|---|
| Registering | at the start of the mod | `RegisterEvent` for blocks, then items |
| Fire | `FlammableBlockRegistry` | the block answers itself: `ForgeGate` with `getFireSpreadSpeed` and `getFlammability` |
| Fuel | component of the item | the same |
| Creative tab | `insertAfter` | `putAfter`, at the end if the fence gate is not in the tab |
| Placing | one block after the other | Forge holds the updates back until both halves stand and asks other mods once for both (`EntityMultiPlaceEvent`) |
| Pack metadata | not needed | `pack.mcmeta`: without it Forge leaves out all recipes, tags, loot tables and models of the mod |
| Tests | annotation of the Fabric API | same names and limits. Forge has no event for test instances, so `tools/generate_loader.py` writes a file for each |

## What Forge changes around a gate

Read in the patches of the userdev jar.

- Fence gate: Forge's constructor leaves out the sounds of the wood (`properties.sound(type.soundType())`), and a wind charge plays the closing sound for opening and the other way round. The double gates are not touched by either: their sound is named in `DoubleGates`, and they play the sounds themselves.
- Fences, walls, bars and panes are not patched.
- Path finding first asks the block (`getBlockPathType`). The default has no opinion.
- Breaking by a player: `playerWillDestroy` is called later, from `onDestroyedByPlayer`, but still before the block is removed.
- The common tag `c:fence_gates/wooden` of Forge leaves out pale oak and poplar. The double gates of these woods are in it. The test that compares the tags skips the common ones on Forge for that reason (`-Ddouble_gates.skipCommonTags=true`).

## Worlds that were played with the original on Fabric

The game tests load the states of the original by name. A whole world from Fabric was not opened with Forge. What follows was read in the code.

A chunk stores every block by its name and its properties, and Forge does not change how the game reads them. A block with a known name is there again, with the default for a property that is missing or has an unknown value; a block with an unknown name becomes air, with a line in the log. Forge writes its list of mods and of all registered names into `level.dat` and compares it on the next start. A world from Fabric has no such list, so nothing is compared the first time. From then on Forge reports missing blocks if the mod is taken out.
