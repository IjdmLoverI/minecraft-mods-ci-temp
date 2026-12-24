package io.github.ijdmloveri.classicpigman;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Pigmen step out of Nether portals in the Overworld, as often as they used to. The game does this for zombified
 * piglins in the random tick of a portal block. There is no event for that, so this looks up the portal blocks
 * around the players now and then, and rolls with the chance that a block has in that time. The game's own roll for
 * zombified piglins is not touched.
 */
final class PortalPigmanSpawner implements CustomSpawner {
    /** Data packs can add biomes to this tag to keep pigmen from coming out of portals there. */
    static final TagKey<Biome> NO_PORTAL_PIGMEN = TagKey.create(Registries.BIOME, ClassicPigman.id("no_zombie_pigmen_from_portals"));
    static final int INTERVAL = 100;
    private static final double BLOCKS_IN_SECTION = 4096.0;

    private int wait = INTERVAL;

    @Override
    public void tick(ServerLevel level, boolean spawnEnemies) {
        if (--this.wait > 0) {
            return;
        }
        this.wait = INTERVAL;
        double chance = chance(level);
        if (!spawnEnemies || chance <= 0.0 || level.players().isEmpty()) {
            return;
        }
        List<LevelChunk> chunks = new ArrayList<>();
        level.getChunkSource().chunkMap.collectSpawningChunks(chunks);
        spawnIn(level, chunks, chance);
    }

    static void spawnIn(ServerLevel level, List<LevelChunk> chunks, double chance) {
        RandomSource random = level.getRandom();
        for (LevelChunk chunk : chunks) {
            if (!level.anyPlayerCloseEnoughForSpawning(chunk.getPos())) {
                continue; // kept loaded by something else
            }
            List<BlockPos> portals = level.getPoiManager()
                    .getInChunk(type -> type.is(PoiTypes.NETHER_PORTAL), chunk.getPos(), PoiManager.Occupancy.ANY).map(PoiRecord::getPos).toList();
            for (BlockPos portal : portals) {
                if (random.nextDouble() < chance) {
                    spawn(level, portal);
                }
            }
        }
    }

    /**
     * For one portal block: the random ticks it gets in the interval, times the old 1, 2 or 3 in 2000 on easy,
     * normal and hard (0 on peaceful).
     */
    static double chance(ServerLevel level) {
        double randomTicks = INTERVAL * level.getGameRules().get(GameRules.RANDOM_TICK_SPEED) / BLOCKS_IN_SECTION;
        return randomTicks * level.getDifficulty().getId() / 2000.0;
    }

    private static void spawn(ServerLevel level, BlockPos portal) {
        if (!level.getBlockState(portal).is(Blocks.NETHER_PORTAL)
                || !level.environmentAttributes().getValue(EnvironmentAttributes.NETHER_PORTAL_SPAWNS_PIGLINS, portal)
                || level.getBiome(portal).is(NO_PORTAL_PIGMEN)) {
            return;
        }
        BlockPos ground = portal;
        while (level.getBlockState(ground).is(Blocks.NETHER_PORTAL)) {
            ground = ground.below();
        }
        EntityType<ZombiePigman> type = ClassicPigman.ZOMBIE_PIGMAN.get();
        if (!level.getBlockState(ground).isValidSpawn(level, ground, type)) {
            return;
        }
        ZombiePigman pigman = type.spawn(level, ground.above(), EntitySpawnReason.STRUCTURE);
        if (pigman != null) {
            pigman.setUsesOwnLimit();
            pigman.setPortalCooldown(); // so that it does not walk straight back
            Entity vehicle = pigman.getVehicle();
            if (vehicle != null) {
                vehicle.setPortalCooldown();
            }
        }
    }
}
