# The old zombie pigman and this one

The old mob is the zombie pigman of Java Edition 1.15.2, the last release before the Nether Update.

## Where the facts come from

| Mark | Source |
|---|---|
| **W** | Minecraft Wiki, page "Zombie Pigman" (today "Zombified Piglin"), [revision 1498236 of 10 February 2020](https://minecraft.wiki/w/Zombified_Piglin?oldid=1498236). 1.15.2 was the current release then. |
| **WH** | The history section of [today's page](https://minecraft.wiki/w/Zombified_Piglin), read on 23 December 2026. |
| **WF** | Minecraft Wiki, "Nether Fortress", [revision 1492246 of 30 January 2020](https://minecraft.wiki/w/Nether_Fortress?oldid=1492246). |
| **J** | [Forge javadoc of the 1.15.2 class `ZombiePigmanEntity`](https://nekoyue.github.io/ForgeJavaDocs-NG/javadoc/1.15.2/net/minecraft/entity/monster/ZombiePigmanEntity.html): shows which methods, fields and goals the class had, not the code in them. |
| **P** | Paper for 1.15.2, [patch 0437](https://github.com/PaperMC/Paper-archive/blob/ver/1.15.2/Spigot-Server-Patches/0437-Add-option-to-nerf-pigmen-from-nether-portals.patch): shows a few lines of the old portal block. |
| **26.3** | The class or data file of Minecraft 26.3 with that name. |
| **M** | From memory of the 1.15.2 code. No page was found that confirms it, so it is not proven. |

The game code of 1.15.2 itself was not available here. "Test" is the name of the game test in `PigmanGameTests` that checks this mod.

## Numbers

| Topic | Old mob | This mod | Same? | Test |
|---|---|---|---|---|
| Health | 20 (W) | 20 | yes | `stats_and_sword` |
| Armor | 2 (W) | 2 | yes | `stats_and_sword` |
| Damage on easy, normal, hard, with the golden sword | 5, 8, 12 (W) | 5, 8, 12 | yes | `weapon_damage_per_difficulty` |
| Speed, calm adult | 0.23 (today's page gives this for the zombified piglin; M for 1.15.2) | 0.23 | yes | `speed_calm_and_angry` |
| Speed, angry adult | 0.28 (same) | 0.28 | yes | `speed_calm_and_angry` |
| Speed, baby | 0.345, and anger does not make it faster (same) | 0.345 | yes | `speed_calm_and_angry` |
| Length of anger | 20 to 39.95 seconds (WH, 1.8), which is 400 to 799 ticks | 400 to 799 ticks | yes | `anger_time` |
| Follow and call range | about 35 blocks, more for some mobs on higher regional difficulty (W, WH 14w32a) | the same attribute, 35 | yes | `call_reaches_35_blocks_and_is_passed_on` |
| Experience | 5, baby 12, plus 1 to 3 for each piece of equipment (W for 5 and 12; today's page for the rest) | the same | yes | `experience` |
| Size, adult | 0.6 wide, 1.95 high (W) | the same | yes | - |
| Size, baby | 0.3 wide, 0.975 high (W) | 0.49 wide, 0.98 high | **no** | - |

## Anger

| Topic | Old mob | This mod | Same? | Test |
|---|---|---|---|---|
| Before it is hit | neutral (W) | neutral | yes | `neutral_until_hit` |
| A player hits one | it and all pigmen in a box around it get angry (W) | the same, box of follow range to each side and 10 blocks up and down | yes | `hit_angers_only_pigmen`, `call_...` |
| Who it attacks | every player in sight, also one who did nothing (W; WH 1.16-pre1 says when this ended) | the same | yes | `other_players_are_attacked_too` |
| Does the call repeat? | An angry pigman near the player calls others again (W: "alarm"). The 4 to 6 second timer of the zombified piglin came with 1.16; the old class has no field for one (J). In 1.15 the repeat came from the attacker being remembered again about every 5 seconds (M) | done the old way, no 1.16 timer | yes, as far as known | `call_...` |
| The call is passed on | a called pigman calls those around it (M, fits W) | the same | yes, as far as known | `call_...` |
| Line of sight | needed for the group to get angry (M). Without it only the hit pigman fights back | the same | yes, as far as known | `hit_without_line_of_sight` |
| One-hit kill | the group stays calm (W) | the same | yes | `one_hit_kill_calls_nobody` |
| End of anger | starts again while the player is in sight, else it ends (WH 1.8) | the same | yes | `anger_renews_in_sight`, `anger_ends_out_of_sight` |
| Player dies | not forgiven (W) | the same; the forgiveDeadPlayers and universalAnger rules do nothing here, 1.15.2 had neither | yes | `death_is_not_forgiven` |
| Creative player hits | nobody gets angry (M) | the same | yes, as far as known | `creative_player_is_ignored` |
| Another mob hits | the pigmen fight that mob; after it is dead the called ones attack players nearby for a while (W) | the same | yes | `mob_attacker` |
| Zombie nearby is hit | pigmen do not answer a zombie's call (26.3 `Zombie` still makes this exception for zombified piglins; M for 1.15.2) | the same | yes | `hit_zombie_does_not_anger_pigmen`, `late_call_of_zombie` |
| Hostile pigman dies | counts as a kill by the player it was after, so rare drops and experience appear (W) | the same | yes | `hostile_death_counts_for_the_player` |
| Saving | the timer stops in unloaded chunks and is saved as `Anger` (W); `HurtBy` holds the player (M) | the same names | yes | `anger_is_saved` |
| Target given by another mod | not known | accepted, and the pigman is angry then. If a mod refuses the target by event, it stays calm | - | `foreign_target`, `refused_target` |
| Sleeping | only angry pigmen stop players from sleeping (W; WH 17w06a) | the same | yes | `only_angry_pigmen_stop_sleep` |
| Reinforcements | some can call them when hit, on hard (W) | the same, and the helper is a pigman. In 1.15.2 it was an ordinary zombie (M) | **no**, on purpose: 26.3 does it like this for every zombie type | `reinforcement` |

## Drops and equipment

| Topic | Old mob | This mod | Same? | Test |
|---|---|---|---|---|
| Rotten flesh, gold nugget | 0 to 1 each, up to 1 more per level of Looting (W) | the same | yes | `drop_chances` |
| Gold ingot | 2.5%, 1% more per level of Looting, player kills only (W) | the same | yes | `drop_chances` |
| Golden sword | always held; drops at 8.5%, 1% more per level (W) | the same | yes | `stats_and_sword`, `drop_chances` |
| Golden spear | did not exist | never; 1 in 20 zombified piglins of 26.3 has one | yes | `stats_and_sword` |
| Enchanted sword | small chance on normal and hard (W) | same code as every 26.3 mob | yes | - |
| Picks up items | up to 55% can (W) | inherited from the 26.3 `Zombie`, same formula | yes | - |
| Pumpkin at Halloween | 22.5% and 2.5% (W) | inherited, same numbers | yes | - |

## Other behaviour

| Topic | Old mob | This mod | Same? | Test |
|---|---|---|---|---|
| Fire and lava | immune (W) | immune | yes | `fire_does_not_hurt`, `lava_does_not_hurt` |
| Sunlight | does not burn (immune to fire, W) | not in the game's `burn_in_daylight` tag, and immune | yes | - |
| Under water | sinks, does not turn into a drowned (W, WH 18w19a; J: `shouldDrown`) | the same | yes | `water_does_not_convert` |
| Undead | healed by harming, hurt by healing, Smite works, the wither ignores it (W) | in the `zombies` tag, which is part of `undead` | yes | `stats_and_sword` (tag only) |
| Doors | bangs on them, some break them on hard (W) | inherited from `Zombie`, same rule | yes | - |
| Turtle eggs | tramples them (W, WH 18w07a) | inherited from `Zombie` | yes | - |
| Villagers | does not hunt them; one it kills can turn into a zombie villager (W) | the same | yes | - |
| Advancements | counted for "Monster Hunter" and "Monsters Hunted" (26.3 still lists the zombified piglin in `kill_a_mob`; M for 1.15.2) | does not count: the game lists its mobs one by one, and the mod does not replace the game's files | **no**, on purpose | - |
| Iron golems | attack it; it does not hunt them (26.3 `IronGolem` attacks every enemy but creepers) | the same | yes | - |
| Babies | 5% (W) | 5% | yes | `babies_and_jockeys` |
| Chicken jockeys | a baby has a 5% chance (W), or finds a chicken nearby | the same code as the 26.3 zombie: 4.75% for a new chicken, 5% for one nearby | yes | `babies_and_jockeys` |
| Baby from the spawn egg | egg used on an adult (WH 1.15-pre1) | built into 26.3 | yes | - |
| Sounds | own sounds | the zombified piglin's, which are the renamed old ones. The angry sound plays once within 2 seconds, fast and loud; the idle sound does not change while angry (M) | yes, as far as known | not heard, only read |
| Looks | pink pig-man, bare skull and ribs, brown loincloth, green rot | a new skin in that style; none of the old picture's pixels are used | **no**, on purpose | pictures |
| Baby model | the adult model made smaller, with a big head | the small zombie model of 26.3 | **no**, on purpose | pictures |
| Attack reach, path finding | 1.15.2 engine | 26.3 engine, as for all its zombies | **no** | - |

## Spawning

| Topic | Old mob | This mod | Same? | Test |
|---|---|---|---|---|
| Nether | everywhere in the one Nether biome of 1.15.2, groups of 4 (W) | Nether Wastes, which is that biome today, groups of up to 4 | yes | `natural_groups`, `pigman_spawn_data`, census |
| How many | the most common mob, weight 100 beside ghasts with 50 (M; the 26.3 file still has 100 for the zombified piglin and 50 for the ghast) | a spawner and a limit of their own, 10 around a player, on top of the game's monsters | **no**, on purpose: nothing is taken from other mobs | `limits`, census |
| Fortress | yes (WF), weight 5 of 28 (M; the 26.3 file has 5 for the zombified piglin) | yes, in any biome the fortress stands in | yes, but see "How many" | census |
| New biomes | did not exist. The 20w06a snapshot also had it in the Crimson Forest (W), under the zombified piglin's present entry | not there, a data pack can add it | - | `pigman_spawn_data` |
| Light and difficulty | light level 11 or less, not on peaceful (W). The rule itself has no light check (J: it takes no light); the 11 comes from the general monster rule, which is still in 26.3 `Monster` | the same; also off when spawn_mobs or spawn_monsters is off | yes | `natural_groups`, `pigman-101-server-spawning.log` |
| Portals in the Overworld | 1, 2 or 3 in 2000 for each random tick of a portal block on easy, normal, hard (W, P) | the same chance, see below | yes | `portal_spawns` |
| Lightning on a pig | became a zombie pigman (W) | still becomes a zombified piglin | **no**, on purpose: it would change what the game does with its own mob | - |

### Portals

The game spawns the zombified piglins in the random tick of a portal block. NeoForge 26.3.0.119 has no event for random ticks, and its only portal event (`BlockEvent.PortalSpawnEvent`) is about lighting a portal. A mixin into that block would work, but it is not needed. The mod has a small spawner of its own. Every 5 seconds it takes the portal blocks near a player from the game's own list of points of interest, and rolls for each with the chance that it has in that time (random tick speed / 4096 for a random tick, times 1, 2 or 3 in 2000). Per portal block that gives as many pigmen as before 1.16. The game's roll for zombified piglins is not touched, so a portal gives about twice as many mobs as without the mod.

### On top of the other monsters

All monsters of the game share one list for each biome and one limit, 70 around a player. A pigman in that list would take room and attempts from piglins and ghasts. Version 1.0.0 did that and cost the Nether Wastes about 30% of their zombified piglins and piglins. Now the pigmen have a spawner of their own (`PigmanSpawner`), added with NeoForge's `ModifyCustomSpawnersEvent`, the way the game adds its phantoms and patrols. It copies the steps of the game's natural spawning: random place in a chunk near a player, short random walks for a group, more than 24 blocks from players and within 128, room, light and difficulty rules. It counts its own pigmen for each player. The game does not count these pigmen as monsters, through NeoForge's `getClassification(forSpawnCount)`.

It also fires the events that natural spawning fires, in the same order, so a mod that controls spawning can see, block or change the pigmen: `LevelEvent.PotentialSpawns` (with the list of monsters for this place, which holds only the pigman), `MobSpawnEvent.SpawnPlacementCheck`, `MobSpawnEvent.PositionCheck`, `FinalizeSpawnEvent`, `EntityJoinLevelEvent`, `SpawnClusterSizeEvent`. The reason is `NATURAL`. The test `natural_groups` stops the spawning with each of the first four.

The other way that was looked at, and first built, was a category of its own in `MobCategory` through NeoForge's enum extension:

| | Own spawner (used) | Own `MobCategory` |
|---|---|---|
| Code | about 200 lines | a few lines and a JSON file |
| What other mods see | a normal mob of the category `MONSTER` | a mob of a category they do not know |
| Mods that ask for `MobCategory.MONSTER`, to light up or stop monster spawns, for mob farms, for lists of hostile mobs | work with pigmen | miss them |
| Mods with arrays, settings or `switch` for the eight categories of the game | not concerned | may crash or skip the ninth, depends on how they are written |
| Mods that replace or speed up natural spawning | not concerned, as long as they still run the custom spawners of a level. If one ignores `getClassification`, the pigmen count as monsters: fewer other monsters, no crash | they have to go through all categories by themselves |
| Mods that raise or lower the monster limit | no effect on the pigmen, these have their own number | the same |
| Data packs | data maps (where, limit, group, chance) | spawn lists for where, but the limit is fixed in the jar |
| Work for the server | a second, smaller round of spawning every 5 ticks | one more category every tick |

The own spawner was taken because it leaves the game's lists of categories as every other mod knows them.

### The numbers, and where to change them

| Number | Value | Where |
|---|---|---|
| Limit around one player (the game's monsters: 70) | 10 | `limit` in the two data maps below |
| Largest group, from 1 to 4 | 4 | `group_size` |
| Part of the attempts that is used | 0.5 | `chance` |
| Ticks between two rounds, one attempt for each chunk around the players in each | 5 | `INTERVAL` in `PigmanSpawner.java`, needs a new build |

- `data/classicpigman/data_maps/worldgen/biome/zombie_pigman_spawns.json`: Nether Wastes
- `data/classicpigman/data_maps/worldgen/structure/zombie_pigman_spawns.json`: fortress

The README shows how a data pack changes them. The chance is there because the pigmen do not share their attempts with other mobs. With a chance of 1 they would come faster than now, and where mobs are killed all the time, as in a farm, there would be too many of them beside the zombified piglins.

A structure in the list goes before the biome, so in a fortress only its own entry counts, whatever the biome. As for the game's fortress mobs, nether bricks anywhere inside the outer bounds of the fortress count as fortress. The number of pigmen can go a few over the limit when a group spawns, as with the game's own mobs.

A pigman from an egg, a spawner, a command, or from a spawn list that a data pack or another mod has added it to, counts as a normal monster in the game's limit. Only pigmen from the mod's own two spawners are left out (`limits`, `normal_monster`).

### Who asks for the category of a mob

All classes of Minecraft 26.3 and NeoForge 26.3.0.119 that refer to `MobCategory`, found by searching the class files. The pigman is a `MONSTER` for all of them; the one exception is in the first row.

| Reader | For the pigmen |
|---|---|
| `NaturalSpawner` with `LocalMobCapCalculator` | counts the living mobs for the limits, with `getClassification(true)`. Pigmen from the own spawners are left out. Nothing else in the game or NeoForge calls that method |
| `ServerChunkCache` | stops monsters on peaceful and when spawn_monsters is off, and all spawning when spawn_mobs is off. Custom spawners are told the same, and the pigman spawner obeys |
| `Mob` (despawning) | 128 and 32 blocks, as for every monster |
| `BaseSpawner` | stops on peaceful |
| `SetEntityLookTarget`, `VillagerGoalPackages` | villagers look at them, as at every monster |
| `EntityType`, `DefaultAttributes`, `ChunkGenerator`, `Structure`, `MobSpawnSettings`, `MobSpawnSettingsModifier` | definitions and spawn lists, in which the mod changes nothing (`game_spawn_lists`) |
| `DebugEntrySpawnCounts`, debug report in `ServerLevel`, `DebugMobSpawningCommand` | the F3 screen and the report show the counts of the first row, so without the pigmen of the own spawners |
| `EntityTypes`, `Structures`, `OverworldBiomes`, `VanillaAdventureAdvancements` | definitions and data generators |
| NeoForge: `StructureModifiers`, `StructureSettingsBuilder`, `MobSpawnSettingsBuilder`, `EventHooks`, `LevelEvent.PotentialSpawns`, `IEntityExtension`, `NeoForgeMod`, `DeferredRegister.Entities` | pass it on |

Golems, sleeping, sounds and drops go by the class (`Monster`, `Enemy`) and not by the category.

### Counted in a generated Nether

`./gradlew runCensus` starts a dedicated server with a normal world on normal difficulty. It puts five stand-in players into the Nether (two in Nether Wastes, two in Crimson Forests, one in a fortress) and waits until the chunks around them are generated. Then it goes through blocks in the same loaded world, C without pigmen and M with them. So the blocks only differ in the pigmen and in chance. There are three seeds: 20260101 and 4242424242 with four blocks of each kind, -77120315 with eight. `tools/census_summary.py` and `tools/census_total.py` sum up the logs. Each number is the mean of the blocks, with the lowest and the highest in brackets.

**Natural spawns with an empty limit.** For 4,800 ticks all monsters were removed every 2 seconds. This is what a mob farm sees.

| | Seed 20260101, without | with | Seed -77120315, without | with | Seed 4242424242, without | with |
|---|---|---|---|---|---|---|
| Zombified piglin | 13176 (13129-13216) | 13136 (12987-13190) | 15087 (14926-15268) | 15086 (14945-15193) | 16790 (16674-16912) | 16854 (16619-17062) |
| Piglin | 7017 (6965-7094) | 7034 (6949-7128) | 9214 (8977-9423) | 9269 (9154-9393) | 6654 (6587-6718) | 6576 (6456-6705) |
| Magma cube | 1947 (1907-2009) | 1976 (1901-2042) | 231 (205-256) | 221 (203-242) | 566 (557-586) | 598 (560-667) |
| Wither skeleton | 1152 (1096-1195) | 1118 (1108-1131) | 413 (392-441) | 398 (363-414) | 279 (236-300) | 315 (296-331) |
| Blaze | 960 (917-1014) | 984 (945-1026) | 342 (299-379) | 326 (292-361) | 280 (269-293) | 278 (262-292) |
| Ghast | 262 (252-275) | 274 (269-279) | 126 (118-132) | 137 (110-162) | 209 (192-223) | 202 (193-216) |
| Zombie pigman | 0 | 3597 (3564-3622) | 0 | 4034 (3962-4070) | 0 | 4319 (4273-4345) |
| in Nether Wastes: zombified piglin | 11301 (11252-11336) | 11195 (11086-11257) | 13365 (13211-13537) | 13380 (13242-13574) | 15810 (15674-15913) | 15842 (15602-16038) |
| in Nether Wastes: zombie pigman | 0 | 2890 (2848-2924) | 0 | 3827 (3734-3888) | 0 | 4198 (4142-4236) |
| in the fortress: zombified piglin | 851 (835-861) | 884 (845-919) | 452 (419-476) | 446 (407-500) | 184 (168-190) | 211 (196-220) |
| in the fortress: zombie pigman | 0 | 630 (601-689) | 0 | 206 (167-228) | 0 | 108 (101-118) |

**Living mobs.** Before that each block was left alone for 4,800 ticks, and the mobs were counted 12 times in the second half.

| | Seed 20260101, without | with | Seed -77120315, without | with | Seed 4242424242, without | with |
|---|---|---|---|---|---|---|
| Zombified piglin | 109 (103-119) | 113 (106-123) | 119 (107-139) | 121 (116-126) | 131 (121-140) | 132 (122-146) |
| Piglin | 64 (56-68) | 62 (55-72) | 71 (63-81) | 73 (61-87) | 57 (49-62) | 54 (46-61) |
| Magma cube | 14.3 (11.3-18.5) | 11.7 (9.3-13.2) | 1.4 (0.3-2.7) | 1.7 (0.4-3.9) | 5.4 (2.9-8.6) | 5.8 (3.2-7.5) |
| Wither skeleton | 8.5 (6.5-10.3) | 9.2 (3.3-17.2) | 4.6 (1.7-7.5) | 3.4 (0.8-6.2) | 2.8 (0.8-5.0) | 3.3 (1.3-4.8) |
| Blaze | 5.5 (4.0-6.8) | 6.5 (3.8-9.3) | 2.1 (0.8-3.9) | 2.0 (0.5-3.9) | 2.9 (1.4-4.3) | 1.1 (0.4-1.5) |
| Ghast | 2.1 (1.0-3.5) | 0.7 (0.2-1.2) | 0.9 (0.0-2.2) | 0.6 (0.0-1.3) | 1.3 (0.9-2.1) | 1.4 (0.7-2.9) |
| Zombie pigman | 0 | 36.5 (34.5-39.2) | 0 | 36.1 (34.5-37.9) | 0 | 35.2 (35.0-35.7) |

With only one player there were about 10 pigmen beside 50 to 60 zombified piglins on the first seed, and one pigman spawned for five zombified piglins. On the second seed the player stood in a small patch of Nether Wastes between other biomes. There the pigmen are closer together: about 11 beside 25 to 29 zombified piglins, and two spawned for five zombified piglins.

**The mobs of a fortress more closely.** After the first eight blocks of the second seed blazes were 10% and magma cubes 14% lower with pigmen, and wither skeletons 3% to 4% lower on two seeds. To see whether that is a real loss, one player stood in a fortress on each of the three seeds, and all monsters were removed every 5 ticks, for six blocks of each kind.

All spawns together, change with pigmen and its standard error:

| | Five players, three seeds, 32 blocks | One player in a fortress, three seeds, 36 blocks | Everything |
|---|---|---|---|
| Zombified piglin | 0.0% ± 0.3 | -0.4% ± 0.4 | -0.2% ± 0.3 |
| Piglin | 0.0% ± 0.4 | -0.5% ± 0.8 | -0.2% ± 0.5 |
| Magma cube | +1.9% ± 3.4 | +2.4% ± 2.2 | +2.1% ± 2.0 |
| Wither skeleton | -0.8% ± 2.5 | -2.8% ± 1.7 | -2.1% ± 1.4 |
| Blaze | +0.3% ± 2.9 | -2.7% ± 1.5 | -1.7% ± 1.5 |
| Ghast | +3.0% ± 2.8 | +0.1% ± 2.4 | +1.5% ± 1.9 |

The lower numbers of the first runs did not come back as more blocks were counted: magma cubes ended above the control, blazes and wither skeletons 2% below it, one to one and a half standard errors. That is what chance does. The counts alone cannot rule out a loss of two or three percent for blazes and wither skeletons.

So the possible cause was looked at too. Pigmen do not count for the limit of the other mobs, and they do not use up their attempts. The one way left is that a pigman stands exactly where another mob is about to appear. In three more runs with one player in a fortress every such case was counted: 15 of 102,402 natural spawns, one of them a blaze and one a wither skeleton.


### What the spawners cost

Measured inside the census, per server tick, with a limit of 50 ms for a tick:

| | Limit full (normal play) | Limit empty (a farm) |
|---|---|---|
| Natural spawner, Nether, one player | 0.03 ms | 0.09 ms |
| Natural spawner, Nether, five players far apart | 0.14 to 0.16 ms | 0.34 to 0.40 ms |
| Natural spawner, Overworld, one player | 0.06 ms | 0.05 ms |
| Portal spawner, Overworld with one portal, one player | 0.006 ms | 0.006 ms |
| Portal spawner, Nether, five players | 0.015 ms | 0.015 ms |

A whole tick took 16 to 21 ms with five players, and 0.2 to 0.5 ms more with pigmen than without on each seed, their own movement included. In the blocks of the first seed and half of the second the control still ran the two spawners, without a result, so there the difference is only the mobs. In the Overworld the natural spawner finds no place where pigmen may spawn, so it always looks around in full.

## Piglins and zombified piglins

- No class, tag, drop or spawn entry of theirs is edited. `game_spawn_lists` compares every spawn list of every biome and structure with the original: they are equal.
- A hit zombified piglin still calls the others, and pigmen stay out of it; the other way round too (`zombified_piglins_do_not_anger_pigmen`, `hit_angers_only_pigmen`). They still forgive a dead player and still leave other players alone (`death_is_not_forgiven`, `other_players_are_attacked_too`).
- Piglins run from zombified piglins and zoglins. They do not run from this mob: the old one never met a piglin in a release, and piglin behaviour stays as it is (`game_spawn_lists` checks this).

## Checked with the finished jar

All of this ran with this mod alone. No other mod was installed.

| Check | Result |
|---|---|
| Dedicated server, one stand-in player in the Nether | pigmen spawn, none with spawn_monsters off, none on peaceful, more or none with a data pack after `/reload` |
| The server has the mod, the client does not | the client cannot join and shows "The server sent registries with unknown keys", with `classicpigman:zombie_pigman`. Nothing crashes |
| The client has the mod, the server does not | the client joins and plays |
| The jar is taken out of a world with pigmen, a pigman spawner and spawn eggs in a chest and an inventory | the world opens. The log warns about each lost pigman and egg. The other items are still there, and the next start has no warnings |
| 400 calm mobs on a platform | 9.7 ms for a server tick with pigmen, 9.7 ms with zombified piglins |
| 400 angry mobs around one player | 16.7 ms with pigmen, 14.7 ms with zombified piglins. In a profile the difference is in the game's code for mobs that push each other, not in the code of this mod. Why the pigmen push more was not found out |
| Memory after a player has left | a mob that has fought a player keeps the player's old object as long as it lives, and so does the game's zombified piglin. When the mobs are gone, nothing is left |

## What the mod hooks into

There are no mixins and no access transformers.

| Event or method | Why |
|---|---|
| `EntityAttributeCreationEvent`, `RegisterSpawnPlacementsEvent`, registration of the mob and the egg | every mob needs them |
| `BuildCreativeModeTabContentsEvent` | the egg in the creative inventory |
| `EntityRenderersEvent.RegisterRenderers` (client) | how the mob looks |
| `RegisterDataMapTypesEvent` | lets data packs set where and how many pigmen spawn |
| `ModifyCustomSpawnersEvent` | adds the two spawners to each dimension |
| `getClassification` on the pigman | keeps the pigmen of these spawners out of the monster limit |
