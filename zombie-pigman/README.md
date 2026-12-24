# Classic Zombie Pigman

A NeoForge mod for Minecraft Java 26.3. It brings back the Zombie Pigman from before 1.16 as a new, additional mob.

## What it does

- Zombie pigmen spawn in the Nether Wastes and in Nether fortresses, in groups of up to four. They also step out of Nether portals in the Overworld from time to time.
- They are neutral. Hit one, and it calls every pigman around it. They stay angry for 20 to 40 seconds, and longer while they can see you. As in the old days, an angry pigman attacks any player it sees, not only the one who hit.
- They have the old health, armor, speed, damage, golden sword, drops (rotten flesh, gold nuggets, rarely a gold ingot or the sword) and experience. Babies and chicken jockeys exist too.
- There is a spawn egg in the creative inventory. The command is `/summon classicpigman:zombie_pigman`.

## Installing it in Prism Launcher

1. Make an instance with Minecraft 26.3 and NeoForge (26.3.0.119 or newer), or open the one you have.
2. Select it, press **Edit**, open **Mods**, press **Add file** and choose `classicpigman-1.0.1.jar`.
3. Start the game.

For a server, put the jar in its `mods` folder. The players need it too.

In an existing world the pigmen appear right away, also in parts of the Nether you have already visited.

## What it does not change

- Piglins, piglin brutes and zombified piglins are not edited. Their spawn entries, drops, behaviour and looks are those of the game. Piglins still turn into zombified piglins in the Overworld.
- Pigmen and zombified piglins do not join each other's fights.
- A pig hit by lightning still becomes a zombified piglin.

The pigmen come on top. They have their own spawner and their own limit of about 10 around a player, and the game does not count them in its limit for monsters. In test worlds piglins and zombified piglins spawned as often as without the mod. For the rarer mobs the count is less sharp. Over all runs magma cubes and ghasts came out 2% higher with pigmen, blazes and wither skeletons 2% lower, all within what chance does. A pigman took the spot of another mob in 15 of about 100,000 spawns. The zombified piglin is still the most common mob in the Nether Wastes.

## Changing where and how many

A data pack can do it with [NeoForge data maps](https://docs.neoforged.net/docs/resources/server/datamaps/). Changes work after `/reload`. This file makes the pigmen more common in the Nether Wastes and adds a few to the Crimson Forest, `data/classicpigman/data_maps/worldgen/biome/zombie_pigman_spawns.json`:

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

Structures work the same way in `data/classicpigman/data_maps/worldgen/structure/zombie_pigman_spawns.json`, where the mod lists `minecraft:fortress`. Biome tags such as `#minecraft:is_nether` can be used too.

To stop natural spawning, put `{ "replace": true, "values": {} }` in both files. To stop pigmen from coming out of portals, add biomes to the biome tag `classicpigman:no_zombie_pigmen_from_portals`, for example `#minecraft:is_overworld`.

The drops are an ordinary loot table, `classicpigman:entities/zombie_pigman`.

## Other mods

The mod has no mixins and changes no file, list or class of the game. It adds one mob, one item, two spawners through NeoForge events, and the mob to the game's `zombies` tag. Natural spawning fires NeoForge's usual spawn events, so mods that control spawning can see and block it.

It was tested with NeoForge 26.3.0.119, alone, together with Furnace Minecart Fix 1.0.0 and with these mods for 26.3:

- on a server: Lithium, FerriteCore, In Control, MobFilter, Biomes O' Plenty, Jade, JEI. The pigmen kept their limit and the other mobs their numbers. A rule in In Control or MobFilter can block pigmen like any other mob.
- in the game client: Sodium, Iris (no shader pack), EntityCulling, Entity Texture Features, Entity Model Features, Jade, JEI. Adult and baby pigmen look the same as without them.

Other mods were not tested. Known limits:

- A mod that turns off or replaces the custom spawners of the game (the ones for phantoms and patrols) also turns off the pigmen: the natural ones and those from portals.
- A mod that changes the limit for monsters does not change the one for pigmen.
- A mod that counts mobs in its own way, without NeoForge's `getClassification`, will count the pigmen as monsters. Then there are fewer of the other monsters.
- If a server has the mod, the players need it too. Without it they cannot join; the game then shows a message that names `classicpigman:zombie_pigman`. With the mod you can still join servers that do not have it, there are just no pigmen there.

You can take the mod out of a world. The pigmen and spawn eggs in it are then lost, the rest stays.

## Known differences to the old mob

- The skin is new, drawn for this mod in the style of the old one. The sounds are the zombified piglin's, which the game still has.
- The baby uses the small zombie model of 26.3, not the old one with the big head.
- The old mob shared the monster limit with the others and was the most common mob of the Nether. This one is rarer, so that it does not push the piglins out.
- Reach and movement come from the 26.3 game and are the same as for its other zombies.
- Killing one does not count for the "Monster Hunter" and "Monsters Hunted" advancements. The game lists the mobs for them one by one, and this mod does not replace the game's files.
- It has its own id, so pigmen from worlds older than 1.16 are not turned back.

`docs/old-pigman-comparison.md` compares the two point by point, with sources.

## Building it

Java 25 is needed. `./gradlew build` puts the jar in `build/libs`, `./gradlew runGameTestServer` runs the tests.

## Licence

MIT, see `LICENSE`. The Gradle setup comes from the NeoForge MDK (`TEMPLATE_LICENSE.txt`).
