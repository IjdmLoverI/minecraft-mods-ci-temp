# Double Gates (unofficial 26.3 port)

Double fence gates and double farm gates for Minecraft Java 26.3 with NeoForge.

This is a port of **Double Gates** ("Double Fence & Farm Gates") by **DooieTruus** from Minecraft 1.21.x to 26.3. The original is here: <https://www.curseforge.com/minecraft/mc-mods/double-fence-gates>. The idea, the shapes and the recipes are DooieTruus'. The port and its changes are by nightsxund.

It is unofficial: DooieTruus has not made or checked it, so please do not report its problems to them. They have written on their page that they may bring the mod to 26.x themselves. When that version is out, better take it. The names of the blocks are the same.

The port is free of charge.

## What it adds

A **Double Fence Gate** and a **Double Farm Gate** for oak, spruce, birch, jungle, acacia, dark oak, pale oak, mangrove, cherry, bamboo, crimson, warped and, new in this port, poplar. They are two blocks wide and look as in the original. The textures are those of the game.

## Recipes

`#` is a stick, `W` are planks of the wood.

```
Double Fence Gate    Double Farm Gate
      ###                  #W#
      #W#                  #W#
      #W#                  #W#
```

## How they work

- One item places the whole gate. The block you click gets one half, the other half goes to your right, or to your left if there is no room on the right. If there is no room at all, nothing happens and you keep the item.
- A right click on any half opens or closes the whole gate, away from you. Redstone on any half opens it, and it closes when neither half has a signal. Wind charges work too.
- Closed, no mob jumps over it. Open, the way is free over both blocks.
- Fences and walls connect to both ends. Between walls the fence gate sits a little lower, the farm gate does not.
- Break one half and the whole gate is gone. It drops one item, whatever broke it. In creative mode it drops nothing.

## Worlds with the original mod

The mod has the same id and the same block names and states, so you put this port in the place of the original when you move a world to 26.3. Gates and items stay. A gate that redstone had opened when the old world was saved still stops mobs until the next change to it, for example a click. Only one of the two mods can be installed. Make a backup of the world first.

## Installing it in Prism Launcher

1. Make an instance with Minecraft 26.3 and NeoForge (26.3.0.119 or newer), or open the one you have.
2. Select it, press **Edit**, open **Mods**, press **Add file** and choose `double-gates-neoforge-26.3-1.1.0-port.1.jar`.
3. Start the game.

For a server, put the jar in its `mods` folder. The server and the players both need it.

## Repaired defects of the original

- A piston could push one half away. Now it breaks the gate, as it does with a door.
- Commands and fire on one half could take the gate without an item, and a creeper could take the item too. Now it is always one item.
- Mobs did not walk through a gate that redstone had opened.
- A wind charge could open one half and leave the other one closed.
- Redstone played the closing sound when it opened the gate, and the other way round.
- A click on a lone half, or redstone next to it, ended in an error.
- A gate mirrored with a structure block fell apart.
- The second half could be placed into a mob or into a protected spawn.
- An axe was not faster than the bare hand.
- Pale oak gates had no recipes.

`docs/port.md` has the full list, also of what is equal.

## What it does not change

No block, item, recipe or behaviour of the game. The mod has no mixins.

## Limits

- An open leaf reaches almost half a block into the next block. That is only the picture: you can walk through it, and it can overlap with something you put there.
- As with the game's fence gate, water does not flow through, not even when the gate is open.
- `/setblock` sets one half only, as it does with doors. Set both, for example `double_gates:oak_double_fence_gate[facing=north,part=left]` and east of it `double_gates:oak_double_fence_gate[facing=north,part=right]`.
- If you take the mod out of a world, its gates and items are lost. The rest of the world stays.
- It was tested with NeoForge 26.3.0.119, without other mods.

## Building it

Java 25 is needed. `./gradlew build` puts the jar in `build/libs`, `./gradlew runGameTestServer` runs the tests. The blocks, the json files and most tests are the same as in the Fabric version of this port. `docs/neoforge.md` says what differs.

The Gradle setup comes from the NeoForge MDK (`TEMPLATE_LICENSE.txt`).

## Licence

[CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/), as the page of the original says, see `LICENSE`.
