# Classic Zombie Pigman on Forge: design

Port of `zombie-pigman` (NeoForge, commit bdd25c1) to Minecraft 26.3, Forge 26.3-66.1.13, Java 25.

**In short:** no mixins. One line of access transformer. The own limit works as on NeoForge, because Forge asks the same method. Data packs keep the same files in the same format as on NeoForge.

How things were checked:

- **S**: read in the sources and patches of Forge, branch 26.3, and the signature compared with the jar of 66.1.13.
- **B**: read in the bytecode of the game.
- **T**: a game test, named.

## NeoForge -> Forge

| NeoForge | Forge | Why | Checked |
|---|---|---|---|
| `getClassification(forSpawnCount)` | The same method, `IForgeEntity.getClassification` | Forge's patch makes `NaturalSpawner.createState` ask it with `true` for every mob, and also after each natural spawn | S, T `limits` (the real `createState`), `normal_monster` |
| `ModifyCustomSpawnersEvent` | On `LevelEvent.Load`, add the two spawners to the level's own list `customSpawners` | Forge has no event for it. The game then runs them itself, under its own rules | S, T `spawners_installed` |
| Data maps for biomes and structures | Own reload listener that reads the same files, `PigmanSpawnData` | Forge has no data maps. Its data pack registries are read only when a world starts, not on `/reload` | S, T `spawn_data_files`, `pigman_spawn_data` |
| `EventHooks` for spawning | `ForgeEventFactory`: `getPotentialSpawns`, `checkSpawnPosition`, `onFinalizeSpawn`, `getMaxSpawnPackSize`; `SpawnPlacements.checkSpawnRules` fires `SpawnPlacementCheck` itself | The same events in the same order, so other mods see the pigmen as before | S, T `natural_groups` |
| `Mob.setTarget` checks the target, then fires the event | The mod checks the target itself, then calls `super` | Forge's patch drops the game's check. A creative player would be stored, and attacked by a calm pigman once in survival | S B, T `creative_player_is_not_kept_as_target` |
| `DeferredRegister.Items`, `DeferredHolder` | `DeferredRegister`, `RegistryObject`; the ids are set by hand | Forge has no short form | T `stats_and_sword` |
| Events on the mod bus or the game bus | Each event has its own `BUS` | EventBus 7 | S |
| `RegisterSpawnPlacementsEvent` | `SpawnPlacementRegisterEvent` | Other name | T `pigman_spawn_data` |
| `insertAfter` in the creative tab | `getEntries().putAfter` | Other name. If the zombified piglin's egg is missing, ours goes to the end | S, T `egg_in_the_creative_tab` |
| `EntityRenderersEvent`, `Dist.CLIENT` | The same names | The class is not loaded on a server | S, server run |
| `RegisterGameTestsEvent` | The test server gets a small data pack, written from the list of tests in the code | Forge has no event for tests | test run |
| Natural spawning flag of `TicketType` (only in the test `portal_spawns`) | The test gives the portal spawner a list with that chunk | Forge has no such flag | T `portal_spawns` |

Unchanged: the mob itself, the loop of both spawners, saving, loot table, tags, language, models, textures.

## Spawn data

- Files: `data/classicpigman/data_maps/worldgen/{biome,structure}/zombie_pigman_spawns.json`, as on NeoForge.
- Order as in NeoForge's `DataMapLoader`: packs from low to high. For each file `replace` clears, then `values` in their order, later ones win, then `remove`. An unknown id or a file with a mistake is logged and skipped, the rest still counts.
- `AddReloadListenerEvent` hands over the registries with the **new** tags, so `#minecraft:is_nether` is resolved while loading.
- The result is kept with the `ReloadableServerResources` it was loaded with, as key in a weak map. So `/reload` replaces it, a failed `/reload` keeps the old one, and it goes away with the server.
- The code is that of the Fabric version, apart from loading and storing.
- One difference to NeoForge: entries with `neoforge:conditions` are left out with a line in the log.

## Access transformer

`public-f net.minecraft.server.level.ServerLevel customSpawners`: the field is private, final, and holds a list that cannot be changed.

## Looked at and not used

| Option | Why not |
|---|---|
| `requiresCustomPersistence` for the own limit, as on Fabric | Not needed, and it can disturb mods with their own despawning |
| Ticking the spawners from `TickEvent.LevelTickEvent` | It also fires while time is frozen and in debug worlds, so the game's conditions would have to be copied |
| Forge's biome modifiers | They put pigmen into the game's own spawn lists. Then they take room from piglins |

## Client, server and old worlds

As on NeoForge the mod is needed on both sides. What a client without it sees when joining was not tried on Forge.

## Tests

The NeoForge run shows 43 tests: 42 of ours and one of the game (`always_pass`). All 42 stay with their names, numbers and limits. New: `own_pigmen_despawn`, `spawners_installed` and `spawn_data_files` from the Fabric version, and two for what Forge does differently: `creative_player_is_not_kept_as_target` and `egg_in_the_creative_tab`.

## Not done on Forge

The count of natural spawns in a generated Nether, with and without the mod (`runCensus`), was made on NeoForge, not on Forge. The spawner and the way its pigmen are kept out of the monster limit are the same.
