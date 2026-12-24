# Classic Zombie Pigman on Fabric: design

Port of `zombie-pigman` (NeoForge, commit bdd25c1) to Minecraft 26.3, Fabric Loader 0.20.1, Fabric API 0.170.0+26.3, Loom 1.20.2, Java 25. This was written before the code; the mod is built this way.

**In short:** the mod needs **no mixins**. It needs Fabric API and an access widener with three lines. Data packs keep the same files in the same format as on NeoForge.

How things were checked:

- **B**: read in the bytecode of the unmodified 26.3 jar with `javap`.
- **F**: read in the source jars of Fabric API 0.170.0+26.3.
- **C**: compiled with `javac` against the 26.3 jar as Loom prepares it, with Fabric API. A small throwaway file used the main APIs named below (marked C). Only the three uses that need the access widener failed, as expected. What was open then has been tested since, see `old-pigman-comparison.md`.
- **open**: not checked when this was written.

## NeoForge -> Fabric

| NeoForge | Fabric | Why | Checked |
|---|---|---|---|
| Data maps for biomes and structures | Own reload listener that reads the same files, see 1 | One data pack works for both versions, `/reload` keeps working | B F C |
| `ModifyCustomSpawnersEvent` | On `ServerLevelEvents.LOAD`, add the two spawners to the level's own list `customSpawners`, see 2 | The game runs them itself, so the conditions and the order are the game's | B F C |
| `getClassification(forSpawnCount)` | `requiresCustomPersistence()` on the pigman, see 3 | The game leaves such mobs out of its count. No mixin | B C |
| Spawn events | The same vanilla checks as before, called directly, see 4 | Mods on Fabric hook these methods | B C, with real mods open |
| `DeferredRegister` | `Registry.register` in `onInitialize` | Standard | C |
| `EntityAttributeCreationEvent`, `RegisterSpawnPlacementsEvent` | `FabricEntityType.Builder.createMob` with `defaultAttributes` and `spawnPlacement` | One place for both | F C |
| `BuildCreativeModeTabContentsEvent` | `CreativeModeTabEvents.modifyOutputEvent(SPAWN_EGGS)`, `insertAfter` the zombified piglin egg | Same place in the tab | F C |
| `RegisterRenderers`, `Dist.CLIENT` | `client` entrypoint with `EntityRenderers.register`; Loom's split `main` and `client` source sets | Code for the server cannot even refer to client classes | F |
| `LivingChangeTargetEvent` (only watched) | Nothing to replace. `hunt()` calls `super.setTarget` and reads back `getTarget()` | Still right if another mod changes `Mob.setTarget` by mixin | B |
| Reinforcements | Nothing to replace. `Zombie.hurtServer` creates `getType()` and calls `setTarget` before `finalizeSpawn` | Same as on NeoForge | B |
| Saving of `Anger`, `HurtBy`, `UsesOwnLimit` | Unchanged | Vanilla methods | C |
| Loot table, tags, language, models, textures | Copied unchanged | Plain game formats | - |
| `isAddedToLevel()` | `level.getEntity(uuid) == pigman` after adding | Notices when another mod refused the mob, also through Fabric's `ServerEntityEvents.ALLOW_LOAD` | F C |
| `neoforge.mods.toml` | `fabric.mod.json`: Loader 0.20.1 or newer, Minecraft 26.3, Java 25, Fabric API 0.170.0 or newer, side `*` | Players and server both need it | - |

The rest of the code (`ZombiePigman`, `PortalPigmanSpawner`, the loop in `PigmanSpawner`) compiles against the unmodified game apart from the lines above (C).

## 1. Spawn data

| Option | For | Against |
|---|---|---|
| **Own reload listener, same files (chosen)** | Same data pack for both versions, `/reload`, tags, `replace`, `remove` | About 70 lines of our own, need tests |
| Fabric dynamic registry | Less code | Loaded only when the world starts, not on `/reload`. Other folder and format |
| Biome tags and a config file | Simple | No own number for each biome, not the same data pack |

- Files: `data/<namespace>/data_maps/worldgen/{biome,structure}/zombie_pigman_spawns.json`. As on NeoForge the namespace is that of the mod, `classicpigman`.
- Order as in NeoForge's `DataMapLoader`: packs from low to high. For each file: `replace` clears, then `values` in the order of the file, later ones win, then `remove`.
- An entry may be the value itself or `{ "value": ..., "replace": true }`. An unknown id is logged and skipped. A file with a mistake is logged and skipped, the others still count.
- Registered with `ResourceLoader.registerReloadListener`. Fabric gives the listener a lookup with the **new** tags (`REGISTRY_LOOKUP_KEY`), so tags such as `#minecraft:is_nether` are resolved once, while loading.
- The result goes into Fabric's `DataResourceStore`, which belongs to the server's loaded data. There are no static fields, and a failed `/reload` keeps the old data.
- Limit 0, chance 0 and a removed entry mean "no spawns", as now: `PigmanSpawns.at` and `highestLimit` keep their logic and only read another map.
- One difference: NeoForge can switch off single entries with `neoforge:conditions`. Here such an entry is skipped with a line in the log. The README will say so.

## 2. When the spawners run

The game runs its custom spawners in `ServerChunkCache.tickChunks`, after natural spawning and block ticks and before block events and mobs (B). That happens only if

- the level is not a debug world,
- time runs normally (not frozen; steps and sprints do count),
- the rule `spawn_mobs` is on.

The argument `spawnEnemies` is `spawn_mobs` and `spawn_monsters` together.

| Option | For | Against |
|---|---|---|
| **Add to the level's list (chosen)** | All conditions, the order and the argument come from the game. Same as NeoForge | Two lines of access widener. A mod that switches off custom spawners also switches off pigmen, as on NeoForge |
| `ServerTickEvents.END_LEVEL_TICK` | No access widener | It also fires while time is frozen and in debug worlds, so we would copy four conditions. It runs after the mobs, not before |
| Mixin on `tickCustomSpawners` | - | A mixin without need |

The list is replaced by a new one with ours at the end, once for each level, with new spawners for each level. If ours are already in it, nothing happens.

## 3. Own limit

`NaturalSpawner.createState` goes through all entities once, for the limit of the level and the limit for each player. It first skips every mob with `isPersistenceRequired()` or `requiresCustomPersistence()`, and only then asks for the category (B). The game itself uses this for endermen that hold a block and for raiders.

In 26.3 only two places ask `requiresCustomPersistence()`: this count and `Mob.checkDespawn` (B, all classes searched). So:

```java
@Override
public boolean requiresCustomPersistence() {
    return this.usesOwnLimit && !this.checkingDespawn || super.requiresCustomPersistence();
}

@Override
public void checkDespawn() {
    this.checkingDespawn = true;
    try {
        super.checkDespawn();
    } finally {
        this.checkingDespawn = false;
    }
}
```

Pigmen from our spawners are not counted, and they still despawn like every monster. The entity type stays in `MONSTER`. Pigmen from eggs, mob spawners, commands and spawn lists count as monsters, as on NeoForge. Our own count uses the real answer (`super`), so a riding or leashed pigman does not fill the limit, as now.

| Option | If another mod is in the way |
|---|---|
| **Method on our own class (chosen)** | A mod that changes or replaces `createState` but keeps the vanilla rule "persistent mobs do not count" works without any hook of ours. A mod that has its own despawning and asks `requiresCustomPersistence()` outside `checkDespawn` would keep our pigmen alive. Our own limit still holds near players, but pigmen would stay behind in places the player has left |
| Mixin: `@ModifyExpressionValue` on `EntityType.getCategory()` in `createState`, giving `MISC` | Breaks if another mod replaces `createState`. Then pigmen count as monsters: up to about 10 of the 70 places for each player, so fewer other monsters while the limit is full, no crash |

The mixin is plan B if a test with a real mod shows a despawn problem.

## 4. Spawn checks that other mods can see

The spawner keeps its loop. For each pigman it goes through these vanilla methods, all with the reason `NATURAL` where there is one:

1. `SpawnPlacements.isSpawnPositionOk`
2. `SpawnPlacements.checkSpawnRules`
3. `ServerLevel.noCollision`
4. `EntityType.create`
5. `NaturalSpawner.isValidPositionForMob`, private, opened with the access widener. It calls `Mob.checkSpawnRules` and `Mob.checkSpawnObstruction`
6. `Mob.finalizeSpawn`
7. `ServerLevel.addFreshEntityWithPassengers`, which also leads to Fabric's `ALLOW_LOAD` and `ENTITY_LOAD`

A mod that hooks any of these sees the pigman. It can refuse it in 1, 2, 3, 5 and 7.

**Not reached:** `NaturalSpawner.isValidSpawnPostitionForType` (vanilla's spelling) and the code inside `spawnCategoryForPosition`. The first one refuses every mob that is not in the biome's spawn list, and pigmen must not be in that list. A mod that hooks only there does not see pigmen. This is a likely place for a mod like MobFilter, so it must be tested with the real mods.

If that test fails, one handler solves it. It keeps no state and changes nothing for other mobs:

```java
@ModifyReturnValue(method = "canSpawnMobAt", at = @At("RETURN"), require = 0)
private static boolean classicpigman$allowOwnPigman(boolean original, @Local(argsOnly = true) SpawnerData data) {
    return original || data == PigmanSpawner.OWN_DATA; // only our spawner passes this object
}
```

Our spawner would then call `isValidSpawnPostitionForType` with that object. If the handler is missing, the spawner uses its own checks, as in the plan above.

Looked at and rejected: pigmen in the biomes' `MISC` spawn list with `spawnCategoryForPosition(MISC, ...)`. It needs no mixin, but it edits every biome, shows other mods the wrong category and would fail the test `game_spawn_lists`.

There is no counterpart to NeoForge's `PotentialSpawns`. A Fabric mod that edits spawn lists does not see pigmen; a data pack can change or remove them.

## 5. Client, server and old worlds

| Case | What happens | Checked |
|---|---|---|
| Server has the mod, client has no Fabric API or is vanilla (a client with Fabric but no Fabric API sees only "Fabric API" in the text) | Disconnected while joining: "This server requires Fabric Loader and Fabric API installed on your client!" with the name `classicpigman` | F |
| Server has the mod, client has Fabric API but not the mod | Disconnected: "Received 2 registry entries that are unknown to this client", with the name `classicpigman` | F |
| Client has the mod, server does not | Joins and plays, no pigmen | open |
| Mod taken out, single player | **New compared to NeoForge:** Fabric API shows "Missing content detected!" with the list and offers a backup. Then the world opens, pigmen and eggs are lost | F |
| Mod taken out, server | No question. Pigmen and eggs are lost, the rest stays | open |

No packets of our own are needed.

## Mixins

| In the jar | Number |
|---|---|
| Mixins | **0** |
| Held back, only if tests with real mods need them | 2 handlers in `NaturalSpawner`: `classicpigman$allowOwnPigman` (part 4) and the category in `createState` (part 3) |

Access widener, three lines:

| Line | Why |
|---|---|
| `accessible field ServerLevel.customSpawners` | To add the two spawners |
| `mutable field ServerLevel.customSpawners` | The field is final and holds a list that cannot be changed |
| `accessible method NaturalSpawner.isValidPositionForMob` | So that mods that hook it see pigmen |

Mixins in the test mod, never in the jar:

| Target | Used for |
|---|---|
| `SpawnPlacements.checkSpawnRules` | "Another mod" refuses the spawn rule |
| `NaturalSpawner.isValidPositionForMob` | "Another mod" refuses the position; the census notices a pigman in the way |
| `Mob.finalizeSpawn` | Counts groups; the census counts spawns |
| `PathfinderMob.checkSpawnRules` | "Another mod" refuses the single mob. This is the version a zombie uses |
| `Mob.setTarget` | "Another mod" refuses or changes a target |
| `PigmanSpawner.spawnGroup` | Counts attempts |
| `ChunkMap.collectSpawningChunks` | Plays a mod that keeps a portal chunk in the list with no player near |
| `Mob.targetSelector` (accessor) | The field is protected in vanilla |

## 6. Tests

The NeoForge run shows 43 tests: 42 of ours and one of the game (`always_pass`). All 42 stay, with the same names, numbers and limits. The list `CASES` stays the only list: `DynamicRegistrySetupCallback` registers the tests and their environments from it (C).

30 tests change only in how they get the entity type or the egg. The other 12:

| Test | Change | Strictness |
|---|---|---|
| `natural_groups` | Four refusals again: spawn rule, position, the mob's own `checkSpawnRules`, `ALLOW_LOAD`. The first three through the test mixins | Still four, each must give 0 spawns. The old refusal through the spawn list has no counterpart and is replaced by the third. With `classicpigman$allowOwnPigman` a fifth is added |
| `spawner_tick` | Attempts are counted at the start of `spawnGroup`, not by event | Same: "on peaceful not even an attempt" stays |
| `refused_target` | Target refused or changed in `Mob.setTarget` | Same |
| `portal_spawns` | Vanilla tickets cannot ask for natural spawning, so the test mixin adds the chunk | Same: the chunk is in the list, no player near, 0 pigmen |
| `game_spawn_lists` | No "original" is kept on Fabric. The test reads the biome and structure files of the vanilla pack and compares all lists and costs with those of the running game | At least as strict |
| `normal_monster`, `reinforcement` | `getClassification(true)` does not exist. A helper runs the real `createState` with and without the mob | Stricter: tests the count itself |
| `pigman_spawn_data`, `spawn_data_format` | Read our own data and codec | Same |
| `babies_and_jockeys` | `finalizeSpawn` called directly | Same |
| `hit_zombie_does_not_anger_pigmen`, `late_call_of_zombie` | Accessor for `targetSelector` | Same |

New tests, for code that is ours now:

- `own_pigmen_despawn`: a pigman from our spawner disappears more than 128 blocks away, one with a name tag stays.
- `spawners_installed`: every level has each of our spawners once, and the game's five in the Overworld are still there in their order.
- `spawn_data_files`: tag, order of packs, `replace`, `remove`, unknown id, broken file, `neoforge:conditions`.

For each changed or new test the mod is broken once on purpose, to see the test fail, as was done for NeoForge.

The **census** keeps its blocks, seeds and output, so the scripts in `tools/` work unchanged. Spawns are counted in `Mob.finalizeSpawn` with the reason `NATURAL`; every Nether monster that overrides it calls it once through `super` (B). It runs with and without pigmen on at least two seeds.

After that, as for NeoForge: real server with the finished jar (`tools/server`: rules, peaceful, freeze, data packs with `/reload`, a player who goes far away and comes back, restart, mod taken out) and a client on a hidden screen (`tools/shots`).

## Risks

| Risk | What it means | Plan |
|---|---|---|
| A spawn control mod hooks only `isValidSpawnPostitionForType` | Its rules do not stop pigmen | Test with MobFilter and In Control, then add the held-back handler |
| A mod has its own despawning (Lithium and others: not known) | Pigmen stay in places the player has left | Test with Lithium: pigman 130 blocks away must disappear. Else plan B in part 3 |
| Our reader differs from NeoForge in a rare case | A data pack works a little differently | `spawn_data_files`, and the same example pack on both versions |
| A mod replaces the whole spawn code of a level | No pigmen, or no limit for them | Same as on NeoForge, README names it |
| Loom's split source sets together with the test source set | Build setup may need work | If it does not fit, one source set as in NeoForge |

## Decided

- No mixin. `classicpigman$allowOwnPigman` stays held back until a test with a real mod shows that it is needed.
- As long as mods that control spawning are not tested on Fabric, the README says so, and names data packs as the sure way.
- The version is 1.0.1, the same as for NeoForge.
