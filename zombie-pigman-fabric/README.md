# Classic Zombie Pigman

A Fabric mod for Minecraft Java 26.3. It brings back the Zombie Pigman from before 1.16 as a new, additional mob.

## What it does

- Zombie pigmen spawn in the Nether Wastes and in Nether fortresses, in groups of up to four. They also step out of Nether portals in the Overworld from time to time.
- They are neutral. Hit one, and it calls every pigman around it. They stay angry for 20 to 40 seconds, and longer while they can see you. As in the old days, an angry pigman attacks any player it sees, not only the one who hit.
- They have the old health, armor, speed, damage, golden sword, drops (rotten flesh, gold nuggets, rarely a gold ingot or the sword) and experience. Babies and chicken jockeys exist too.
- There is a spawn egg in the creative inventory. The command is `/summon classicpigman:zombie_pigman`.

## Install

It needs two files in `mods`: this mod and [Fabric API](https://modrinth.com/mod/fabric-api) for 26.3.

Prism Launcher:

1. Open the instance (Minecraft 26.3), Edit > Version. If there is no Fabric Loader in the list: Install Loader > Fabric, version 0.20.1 or newer.
2. Edit > Mods > Add file, choose the Fabric API jar (`fabric-api-0.170.0+26.3.jar` or newer for 26.3). Skip this if it is already there.
3. Add file again, choose `classicpigman-fabric-26.3-1.0.2.jar`.

For a server with Fabric Loader, put both jars in its `mods` folder. The players need both too.

In an existing world the pigmen appear right away, also in parts of the Nether you have already visited.

## What it does not change

- Piglins, piglin brutes and zombified piglins are not edited. Their spawn entries, drops, behaviour and looks are those of the game. Piglins still turn into zombified piglins in the Overworld.
- Pigmen and zombified piglins do not join each other's fights.
- A pig hit by lightning still becomes a zombified piglin.

The pigmen come on top. They have their own spawner and their own limit of about 10 around a player, and the game does not count them in its limit for monsters. With the NeoForge version of this mod, which spawns pigmen by the same rules, piglins and zombified piglins came as often as without it in three test worlds. The zombified piglin is still the most common mob in the Nether Wastes.

## Changing where and how many

A data pack can do it, with the same files as for the NeoForge version of this mod, so one data pack works for both. Changes work after `/reload`. This file makes the pigmen more common in the Nether Wastes and adds a few to the Crimson Forest, `data/classicpigman/data_maps/worldgen/biome/zombie_pigman_spawns.json`:

```json
{
  "values": {
    "minecraft:nether_wastes": { "limit": 25, "group_size": 4, "chance": 1.0 },
    "minecraft:crimson_forest": { "limit": 5, "group_size": 2, "chance": 0.25 }
  }
}
```

- `limit`: no more pigmen come near a player who has this many around. The mod uses 10. With 0 none spawn there.
- `group_size`: the largest group, from 1 to 4. The game never makes larger natural groups. The mod uses 4.
- `chance`: the part of the spawn attempts that is used, from 0 to 1. The mod uses 0.5.

Structures work the same way in `data/classicpigman/data_maps/worldgen/structure/zombie_pigman_spawns.json`, where the mod lists `minecraft:fortress`. Biome tags such as `#minecraft:is_nether` can be used too. `"remove": ["minecraft:nether_wastes"]` next to `values` takes places out again.

To stop natural spawning, put `{ "replace": true, "values": {} }` in both files. To stop pigmen from coming out of portals, add biomes to the biome tag `classicpigman:no_zombie_pigmen_from_portals`, for example `#minecraft:is_overworld`.

A file with a mistake is left out, and the log says why. Entries with `neoforge:conditions` are left out too, because only NeoForge can check them.

The drops are an ordinary loot table, `classicpigman:entities/zombie_pigman`.

## Other mods

The mod has no mixins and changes no file or list of the game. It adds one mob, one item, two spawners next to those of the game, and the mob to the game's `zombies` tag. Natural spawning goes through the game's own checks for place, spawn rule and room, so a mod that changes these also reaches the pigmen.

It was run with Fabric Loader 0.20.1 and Fabric API 0.170.0+26.3 and no other mods. Mods that control spawning, such as MobFilter or In Control, were not tested on Fabric. It is not certain that their rules can stop pigmen. A data pack always can, see above.

Known limits:

- A mod that turns off or replaces the custom spawners of the game (the ones for phantoms and patrols) also turns off the pigmen: the natural ones and those from portals.
- A mod that changes the limit for monsters does not change the one for pigmen.
- The game leaves the pigmen out of its limit because they count as persistent there, like an enderman that holds a block. They still despawn like other monsters. But a mod that has its own way of despawning may keep them.
- If a server has the mod, the players need it too. Without it they cannot join; the game then shows a message that names `classicpigman`. With the mod you can still join servers that do not have it, there are just no pigmen there.

You can take the mod out of a world. The pigmen and spawn eggs in it are then lost, the rest stays. In single player Fabric API first shows "Missing content detected!" and offers to make a backup. That is expected.

## Known differences to the old mob

- The skin is new, drawn for this mod in the style of the old one. The sounds are the zombified piglin's, which the game still has.
- The baby uses the small zombie model of 26.3, not the old one with the big head.
- The old mob shared the monster limit with the others and was the most common mob of the Nether. This one is rarer, so that it does not push the piglins out.
- Reach and movement come from the 26.3 game and are the same as for its other zombies.
- Killing one does not count for the "Monster Hunter" and "Monsters Hunted" advancements. The game lists the mobs for them one by one, and this mod does not replace the game's files.
- It has its own id, so pigmen from worlds older than 1.16 are not turned back.

`docs/old-pigman-comparison.md` compares the two point by point, with sources. `docs/fabric-design.md` explains how the Fabric version differs from the one for NeoForge.

## Building it

Java 25 is needed. `./gradlew build` puts the jar in `build/libs`, `./gradlew runGameTestServer` runs the tests.

`tools/server` checks the finished jar on a real server, `runCensus` counts natural spawns, `tools/shots` takes pictures in a container, and `tools/break.py` breaks the mod on purpose to see the tests fail.

## Licence

MIT, see `LICENSE`.
