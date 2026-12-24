package io.github.ijdmloveri.classicpigman;

import com.google.common.collect.Lists;
import com.google.common.collect.Multiset;
import com.google.common.collect.TreeMultiset;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.listener.Priority;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.slf4j.Logger;

/**
 * Counts natural spawns in a normal, generated Nether on a dedicated server. Test only, not in the jar.
 * It goes through blocks, one letter each: C is a control without pigmen, M is with them. All blocks run in the
 * same loaded world, so they only differ in the pigmen and in chance. A block starts empty, is left alone for a
 * while (living mobs), and then loses all its monsters every 2 seconds (or CLEAR_EVERY) (spawns with an empty limit, as in a farm).
 * Run: ./gradlew runCensus -PcensusBlocks=CMCM -PcensusPlayers=five, then tools/census_summary.py
 */
@EventBusSubscriber(modid = ClassicPigman.ID)
public final class SpawnCensus {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ON = Boolean.getBoolean("classicpigman.census");
    /** five: two in Nether Wastes, two in Crimson Forests, one in a fortress; one: Nether Wastes; cost: also one in the Overworld;
     * fortress: one in a fortress. */
    private static final String WHO = System.getProperty("classicpigman.census.players", "five");
    private static final String BLOCKS = System.getProperty("classicpigman.census.blocks", "CM");
    /** 0 leaves out the quiet part of each block. */
    private static final int QUIET_TICKS = Integer.getInteger("classicpigman.census.quiet", 4800);
    /** In the counting part all monsters are removed this often, in ticks. */
    private static final int CLEAR_EVERY = Integer.getInteger("classicpigman.census.clear", 40);
    private static final int SNAPSHOTS_FROM = 2400;
    private static final int COUNT_TICKS = 4800;
    private static final int BLOCK_TICKS = QUIET_TICKS + COUNT_TICKS;

    private static final List<ServerPlayer> PLAYERS = new ArrayList<>();
    private static final List<EmbeddedChannel> CHANNELS = new ArrayList<>();
    private static final Multiset<String> COUNTS = TreeMultiset.create();
    private static final Map<String, Long> SPAWNER_NANOS = new TreeMap<>();
    private static boolean ready;
    private static int tick;
    private static long tickStart;
    private static long nanos;

    private SpawnCensus() {}

    private static boolean control() {
        return BLOCKS.charAt(Math.min(tick / BLOCK_TICKS, BLOCKS.length() - 1)) == 'C';
    }

    private static boolean counting() {
        return tick % BLOCK_TICKS >= QUIET_TICKS;
    }

    /** Measures one of the mod's spawners. In a control block it does not run at all, as without the mod. */
    private record Timed(CustomSpawner spawner, String name) implements CustomSpawner {
        @Override
        public void tick(ServerLevel level, boolean spawnEnemies) {
            if (control()) {
                return;
            }
            long start = System.nanoTime();
            this.spawner.tick(level, spawnEnemies);
            if (ready) {
                String phase = counting() ? "emptied" : "quiet";
                SPAWNER_NANOS.merge(phase + ";" + level.dimension().identifier().getPath() + " " + this.name, System.nanoTime() - start, Long::sum);
            }
        }
    }

    @SubscribeEvent(priority = Priority.LOWEST)
    static void spawners(LevelEvent.Load event) {
        if (ON && event.getLevel() instanceof ServerLevel level) {
            level.customSpawners = level.customSpawners.stream().<CustomSpawner>map(spawner -> spawner instanceof PigmanSpawner
                    ? new Timed(spawner, "natural") : spawner instanceof PortalPigmanSpawner ? new Timed(spawner, "portal") : spawner).toList();
        }
    }

    @SubscribeEvent
    static void spawned(MobSpawnEvent.FinalizeSpawn event) {
        if (!ON || !ready || !counting() || event.getSpawnReason() != EntitySpawnReason.NATURAL
                || event.getLevel().getLevel().dimension() != Level.NETHER || event.getEntity().getType().getCategory().isFriendly()) {
            return;
        }
        BlockPos pos = event.getEntity().blockPosition();
        Structure fortress = event.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(BuiltinStructures.FORTRESS);
        boolean inFortress = event.getLevel().getLevel().structureManager().getStructureWithPieceAt(pos.getX(), pos.getY(), pos.getZ(), fortress).isValid();
        String place = inFortress ? "fortress" : event.getLevel().getBiome(pos).unwrapKey().orElseThrow().identifier().getPath();
        COUNTS.add("born;" + place + ";" + name(event.getEntity()));
    }

    /** The only way a pigman can cost another mob its spawn: it stands in the exact spot. */
    @SubscribeEvent
    static void positionCheck(MobSpawnEvent.PositionCheck event) {
        if (ON && ready && counting() && event.getSpawnReason() == EntitySpawnReason.NATURAL && !(event.getEntity() instanceof ZombiePigman)
                && !event.getLevel().getEntitiesOfClass(ZombiePigman.class, event.getEntity().getBoundingBox()).isEmpty()) {
            COUNTS.add("a pigman was in the way;all;" + name(event.getEntity()));
        }
    }

    @SubscribeEvent
    static void tickStarts(ServerTickEvent.Pre event) {
        tickStart = System.nanoTime();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        if (!ON) {
            return;
        }
        long spent = System.nanoTime() - tickStart;
        MinecraftServer server = event.server();
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (!ready) {
            if (PLAYERS.isEmpty()) {
                joinPlayers(server, nether);
            }
            CHANNELS.forEach(channel -> channel.outboundMessages().clear());
            if (!chunksReady()) {
                return; // the Nether around the players is still being generated
            }
            LOGGER.info("[census] all chunks around the players are ready, blocks {}", BLOCKS);
            server.tickRateManager().requestGameToSprint(100 + BLOCK_TICKS * BLOCKS.length());
            ready = true;
        }
        CHANNELS.forEach(channel -> channel.outboundMessages().clear());
        int inBlock = tick % BLOCK_TICKS;
        if (inBlock == 0 || counting() && inBlock % CLEAR_EVERY == 0) {
            removeMonsters(nether);
        }
        if (inBlock >= SNAPSHOTS_FROM && inBlock < QUIET_TICKS) {
            nanos += spent;
            if (inBlock % 200 == 0) {
                COUNTS.add("snapshots;all;-");
                for (Entity entity : nether.getAllEntities()) {
                    if (entity instanceof Mob && !entity.getType().getCategory().isFriendly()) {
                        COUNTS.add("living;all;" + name(entity));
                    }
                }
            }
        }
        if (inBlock == BLOCK_TICKS - 1) {
            int block = tick / BLOCK_TICKS;
            char mode = BLOCKS.charAt(block);
            COUNTS.entrySet().forEach(entry -> LOGGER.info("[census] data;{};{};{};{}", block, mode, entry.getElement(), entry.getCount()));
            LOGGER.info("[census] data;{};{};microseconds per tick;all;-;{}", block, mode, nanos / 1000 / Math.max(1, QUIET_TICKS - SNAPSHOTS_FROM));
            SPAWNER_NANOS.forEach((what, sum) -> LOGGER.info("[census] data;{};{};spawner nanoseconds per tick, {};{}",
                    block, mode, what, sum / (what.startsWith("quiet") ? Math.max(1, QUIET_TICKS) : COUNT_TICKS)));
            SPAWNER_NANOS.clear();
            COUNTS.clear();
            nanos = 0;
            if (block == BLOCKS.length() - 1) {
                LOGGER.info("[census] done");
                server.halt(false);
            }
        }
        tick++;
    }

    private static void removeMonsters(ServerLevel nether) {
        for (Entity entity : Lists.newArrayList(nether.getAllEntities())) {
            if (entity instanceof Mob && !entity.getType().getCategory().isFriendly()) {
                entity.discard();
            }
        }
    }

    private static boolean chunksReady() {
        for (ServerPlayer player : PLAYERS) {
            ChunkPos center = player.chunkPosition();
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    if (!player.level().isPositionEntityTicking(new BlockPos((center.x() + x) * 16, 64, (center.z() + z) * 16))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static void joinPlayers(MinecraftServer server, ServerLevel nether) {
        LOGGER.info("[census] generator {}, seed {}, difficulty {}", nether.getChunkSource().getGenerator().getClass().getSimpleName(),
                nether.getSeed(), nether.getDifficulty());
        if (WHO.equals("one") || WHO.equals("cost")) {
            var found = nether.findClosestBiome3d(biome -> biome.is(Biomes.NETHER_WASTES), new BlockPos(0, 64, 0), 3000, 32, 64);
            join(server, nether, found.getFirst().atY(64), "nether_wastes");
            if (WHO.equals("cost")) {
                ServerLevel overworld = server.overworld();
                BlockPos pos = new BlockPos(0, 150, 0);
                join(server, overworld, pos, "overworld, next to a portal");
                for (BlockPos portal : BlockPos.betweenClosed(pos.offset(8, 0, 0), pos.offset(11, 4, 0))) {
                    boolean frame = portal.getX() == 8 || portal.getX() == 11 || portal.getY() == pos.getY() || portal.getY() == pos.getY() + 4;
                    overworld.setBlock(portal, (frame ? Blocks.OBSIDIAN : Blocks.NETHER_PORTAL).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
            return;
        }
        for (var target : WHO.equals("five") ? List.of(Biomes.NETHER_WASTES, Biomes.CRIMSON_FOREST) : List.<ResourceKey<Biome>>of()) {
            for (int dx : new int[] {0, 1500}) {
                var found = nether.findClosestBiome3d(biome -> biome.is(target), new BlockPos(dx, 64, dx), 3000, 32, 64);
                if (found != null) {
                    join(server, nether, found.getFirst().atY(64), target.identifier().getPath());
                }
            }
        }
        HolderSet<Structure> type = HolderSet.direct(nether.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.FORTRESS));
        BlockPos fortress = nether.findNearestMapStructure(type, BlockPos.ZERO, 60, false);
        LOGGER.info("[census] fortress at {}", fortress);
        if (fortress != null) {
            join(server, nether, fortress.atY(100), "fortress");
        }
    }

    private static void join(MinecraftServer server, ServerLevel level, BlockPos pos, String what) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "census" + PLAYERS.size()), false);
        ServerPlayer player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        CHANNELS.add(new EmbeddedChannel(connection));
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.CREATIVE);
        player.setNoGravity(true);
        PLAYERS.add(player);
        LOGGER.info("[census] player {} at {} in {} ({})", PLAYERS.size(), player.blockPosition(), player.level().dimension().identifier(), what);
    }

    private static String name(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
    }
}
