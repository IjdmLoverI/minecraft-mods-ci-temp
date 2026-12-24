package io.github.ijdmloveri.classicpigman;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;

/**
 * Natural spawning of pigmen, on top of the game's own. It works like the game's natural spawning, with the same
 * distances, checks and NeoForge events, but it counts only its own pigmen, and these are not counted as monsters
 * by the game ({@link ZombiePigman#getClassification}). So neither side takes room from the other.
 */
final class PigmanSpawner implements CustomSpawner {
    /** One attempt for each chunk around the players in this many ticks. The game does it every tick. */
    static final int INTERVAL = 5;
    private static final int WALKS = 3;
    private static final double MIN_DISTANCE = 24.0;

    private int wait = INTERVAL;

    @Override
    public void tick(ServerLevel level, boolean spawnEnemies) {
        if (--this.wait > 0) {
            return;
        }
        this.wait = INTERVAL;
        int highestLimit = PigmanSpawns.highestLimit(level.registryAccess());
        if (!spawnEnemies || level.getDifficulty() == Difficulty.PEACEFUL || highestLimit == 0 || level.players().isEmpty()) {
            return;
        }

        ChunkMap chunkMap = level.getChunkSource().chunkMap;
        Object2IntMap<ServerPlayer> pigmenNear = countPigmen(level, chunkMap);
        List<LevelChunk> chunks = new ArrayList<>();
        chunkMap.collectSpawningChunks(chunks);
        Util.shuffle(chunks, level.getRandom());
        for (LevelChunk chunk : chunks) {
            if (level.canSpawnEntitiesInChunk(chunk.getPos()) && hasRoom(chunkMap, pigmenNear, chunk.getPos(), highestLimit)) {
                BlockPos start = randomPosition(level, chunk);
                PigmanSpawns spawns = start == null ? null : PigmanSpawns.at(level, start);
                if (spawns != null && level.getRandom().nextFloat() < spawns.chance()
                        && hasRoom(chunkMap, pigmenNear, chunk.getPos(), spawns.limit())) {
                    for (ZombiePigman pigman : spawnGroup(level, start, spawns.groupSize())) {
                        count(pigman, chunkMap, pigmenNear);
                    }
                }
            }
        }
    }

    static Object2IntMap<ServerPlayer> countPigmen(ServerLevel level, ChunkMap chunkMap) {
        Object2IntMap<ServerPlayer> pigmenNear = new Object2IntOpenHashMap<>();
        for (ZombiePigman pigman : level.getEntities(ClassicPigman.ZOMBIE_PIGMAN.get(), ZombiePigman::usesOwnLimit)) {
            // like the game: mobs that never despawn do not fill a limit
            if (!pigman.isPersistenceRequired() && !pigman.requiresCustomPersistence()) {
                count(pigman, chunkMap, pigmenNear);
            }
        }
        return pigmenNear;
    }

    private static void count(ZombiePigman pigman, ChunkMap chunkMap, Object2IntMap<ServerPlayer> pigmenNear) {
        for (ServerPlayer player : chunkMap.getPlayersCloseForSpawning(pigman.chunkPosition())) {
            pigmenNear.mergeInt(player, 1, Integer::sum);
        }
    }

    /** Like the game's limit for each player: one player near the chunk with room is enough. */
    private static boolean hasRoom(ChunkMap chunkMap, Object2IntMap<ServerPlayer> pigmenNear, ChunkPos chunk, int limit) {
        for (ServerPlayer player : chunkMap.getPlayersCloseForSpawning(chunk)) {
            if (pigmenNear.getInt(player) < limit) {
                return true;
            }
        }
        return false;
    }

    /** A random place in the chunk, null if it is inside a block. */
    private static @Nullable BlockPos randomPosition(ServerLevel level, LevelChunk chunk) {
        RandomSource random = level.getRandom();
        int x = chunk.getPos().getMinBlockX() + random.nextInt(16);
        int z = chunk.getPos().getMinBlockZ() + random.nextInt(16);
        int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) + 1;
        BlockPos pos = new BlockPos(x, Mth.randomBetweenInclusive(random, level.getMinY() + 1, Math.max(top, level.getMinY() + 1)), z);
        return chunk.getBlockState(pos).isRedstoneConductor(chunk, pos) ? null : pos;
    }

    /** Three short random walks from the start; each step is a try for one pigman. */
    static List<ZombiePigman> spawnGroup(ServerLevel level, BlockPos start, int groupSize) {
        List<ZombiePigman> spawned = new ArrayList<>();
        if (isRemovedByOtherMods(level, start, groupSize)) {
            return spawned;
        }
        RandomSource random = level.getRandom();
        for (int walk = 0; walk < WALKS; walk++) {
            BlockPos.MutableBlockPos pos = start.mutable();
            SpawnGroupData groupData = null;
            for (int step = 0; step < groupSize; step++) {
                pos.move(random.nextInt(6) - random.nextInt(6), 0, random.nextInt(6) - random.nextInt(6));
                if (!canSpawnAt(level, start, pos)) {
                    continue;
                }
                ZombiePigman pigman = ClassicPigman.ZOMBIE_PIGMAN.get().create(level, EntitySpawnReason.NATURAL);
                if (pigman == null) {
                    return spawned;
                }
                pigman.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
                if (!EventHooks.checkSpawnPosition(pigman, level, EntitySpawnReason.NATURAL)) {
                    continue;
                }
                pigman.setUsesOwnLimit();
                groupData = EventHooks.finalizeMobSpawn(pigman, level, level.getCurrentDifficultyAt(pigman.blockPosition()),
                        EntitySpawnReason.NATURAL, groupData);
                level.addFreshEntityWithPassengers(pigman);
                if (!pigman.isAddedToLevel()) {
                    continue; // another mod stopped it
                }
                spawned.add(pigman);
                if (spawned.size() >= Math.min(groupSize, EventHooks.getMaxSpawnClusterSize(pigman))) {
                    return spawned;
                }
            }
        }
        return spawned;
    }

    /** Shows the pigman to mods that change the game's spawn lists, as the list of monsters for this place. */
    private static boolean isRemovedByOtherMods(ServerLevel level, BlockPos pos, int groupSize) {
        EntityType<?> type = ClassicPigman.ZOMBIE_PIGMAN.get();
        WeightedList<SpawnerData> list = WeightedList.of(new SpawnerData(type, ConstantInt.of(groupSize)));
        return EventHooks.getPotentialSpawns(level, MobCategory.MONSTER, pos, list).unwrap().stream()
                .noneMatch(entry -> entry.value().type() == type);
    }

    private static boolean canSpawnAt(ServerLevel level, BlockPos start, BlockPos pos) {
        EntityType<ZombiePigman> type = ClassicPigman.ZOMBIE_PIGMAN.get();
        Vec3 feet = Vec3.atBottomCenterOf(pos);
        Player player = level.getNearestPlayer(feet.x, feet.y, feet.z, -1.0, false);
        if (player == null) {
            return false;
        }
        double distance = Math.sqrt(player.distanceToSqr(feet));
        ChunkPos chunk = ChunkPos.containing(pos);
        return distance > MIN_DISTANCE
                && distance <= type.getCategory().getDespawnDistance()
                && !isNearWorldSpawn(level, feet)
                && (chunk.equals(ChunkPos.containing(start)) || level.canSpawnEntitiesInChunk(chunk))
                && PigmanSpawns.at(level, pos) != null
                && SpawnPlacements.isSpawnPositionOk(type, level, pos)
                && SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, pos, level.getRandom())
                && level.noCollision(type.getSpawnAABB(feet.x, feet.y, feet.z));
    }

    private static boolean isNearWorldSpawn(ServerLevel level, Vec3 feet) {
        RespawnData spawn = level.getRespawnData();
        return spawn.dimension() == level.dimension() && spawn.pos().closerToCenterThan(feet, MIN_DISTANCE);
    }
}
