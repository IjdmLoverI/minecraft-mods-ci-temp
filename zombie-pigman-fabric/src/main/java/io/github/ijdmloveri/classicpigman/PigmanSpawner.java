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
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Natural spawning of pigmen, on top of the game's own. It works like the game's natural spawning, with the same
 * distances and the same checks of the game, which other mods may have changed. But it counts only its own pigmen, and
 * these are not counted as monsters by the game ({@link ZombiePigman#requiresCustomPersistence}). So neither side
 * takes room from the other.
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
        int highestLimit = PigmanSpawnData.of(level).highestLimit();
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
        for (ZombiePigman pigman : level.getEntities(ClassicPigman.ZOMBIE_PIGMAN, ZombiePigman::fillsOwnLimit)) {
            count(pigman, chunkMap, pigmenNear);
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
        RandomSource random = level.getRandom();
        for (int walk = 0; walk < WALKS; walk++) {
            BlockPos.MutableBlockPos pos = start.mutable();
            SpawnGroupData groupData = null;
            for (int step = 0; step < groupSize; step++) {
                pos.move(random.nextInt(6) - random.nextInt(6), 0, random.nextInt(6) - random.nextInt(6));
                double distance = distanceToPlayerSqr(level, pos);
                if (!canSpawnAt(level, start, pos, distance)) {
                    continue;
                }
                ZombiePigman pigman = ClassicPigman.ZOMBIE_PIGMAN.create(level, EntitySpawnReason.NATURAL);
                if (pigman == null) {
                    return spawned;
                }
                pigman.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
                if (!NaturalSpawner.isValidPositionForMob(level, pigman, distance)) {
                    continue;
                }
                pigman.setUsesOwnLimit();
                groupData = pigman.finalizeSpawn(level, level.getCurrentDifficultyAt(pigman.blockPosition()),
                        EntitySpawnReason.NATURAL, groupData);
                level.addFreshEntityWithPassengers(pigman);
                if (level.getEntity(pigman.getUUID()) != pigman) {
                    continue; // another mod stopped it
                }
                spawned.add(pigman);
                if (spawned.size() >= Math.min(groupSize, pigman.getMaxSpawnClusterSize())) {
                    return spawned;
                }
            }
        }
        return spawned;
    }

    /** Infinite if there is no player who is not a spectator. */
    private static double distanceToPlayerSqr(ServerLevel level, BlockPos pos) {
        Vec3 feet = Vec3.atBottomCenterOf(pos);
        Player player = level.getNearestPlayer(feet.x, feet.y, feet.z, -1.0, false);
        return player == null ? Double.POSITIVE_INFINITY : player.distanceToSqr(feet);
    }

    private static boolean canSpawnAt(ServerLevel level, BlockPos start, BlockPos pos, double distance) {
        EntityType<ZombiePigman> type = ClassicPigman.ZOMBIE_PIGMAN;
        Vec3 feet = Vec3.atBottomCenterOf(pos);
        ChunkPos chunk = ChunkPos.containing(pos);
        return distance > MIN_DISTANCE * MIN_DISTANCE
                && distance <= Mth.square(type.getCategory().getDespawnDistance())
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
