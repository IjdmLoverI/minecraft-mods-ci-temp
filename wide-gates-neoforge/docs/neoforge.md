# NeoForge and the shared code

The block, the item, all json files of the game's formats and the tests are those of the Fabric version, taken over by `tools/sync.sh`. What differs:

| | Fabric | NeoForge 26.3.0.119 |
|---|---|---|
| Registering | at the start of the mod | `RegisterEvent` for blocks, then items |
| Fire | `FlammableBlockRegistry` | data map `neoforge:flammable`, written by `tools/generate_loader.py` from the block list and the tag `non_flammable_wood` |
| Fuel | component of the item | the same |
| Creative tab | `insertAfter` | `insertAfter`; at the end if the fence gate is not in the tab, because NeoForge would stop with an error |
| Block class | `DoubleGateBlock` | `NeoForgeGate`, which also tells mods that move blocks to take both halves or none (`getRelocability`), as NeoForge does for doors |
| Placing | one block after the other | NeoForge holds the updates back until both halves stand and asks other mods once for both (`EntityMultiPlaceEvent`) |
| Tests | annotation of the Fabric API | same names and limits, `src/neoforge_tests` |

## What NeoForge changes around a gate

Read in the patches of the userdev jar; the tests run over all of it.

- Fence gate: the sounds are in fields. Nothing else.
- Fences, walls, bars and panes first ask the neighbour (`canBeConnectedTo`). The default has no opinion, then the game decides as usual.
- Path finding first asks the block (`getBlockPathType`). The default has no opinion either.
- Breaking by a player goes through `onDestroyedByPlayer`, by a piston through `onDestroyedByPushReaction`, by an explosion through `onBlockExploded`. The defaults do what the game does. Drops are collected and shown to other mods before they fall.

## Worlds that were played with the original on Fabric

The game tests load the states of the original by name. A whole world from Fabric was not opened with NeoForge. What follows was read in the code.

A chunk stores every block by its name and its properties. NeoForge does not change how the game reads them: neither the list of block states of a chunk nor the updates of old worlds (`DataFixers`) have a patch that touches blocks. A block with a known name is there again, with the default for a property that is missing or has an unknown value; a block with an unknown name becomes air, with a line in the log, and is gone when the chunk is saved. The list of mods and the warning about missing ones are only in worlds that NeoForge has saved before, so a world from Fabric opens without a question about them.
