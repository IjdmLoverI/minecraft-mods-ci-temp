package probe;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Test helper for a real server with the finished jar, see tools/server. It uses no class of the mod. Console commands:
 * probe join survival|creative: a stand-in player in the Nether Wastes; probe leave: it logs out again
 * probe count N: lets N ticks pass as fast as possible, then reports natural spawns and living mobs. Like the other two it first waits, at
 * normal speed, until the chunks around the player are loaded: thousands of fast ticks are over before the first chunk of a new place is ready
 * probe wait N: the same at normal speed, so that it also works while time is frozen
 * probe walk N: the player moves N blocks to the east (west if N is negative), a quarter of a block each tick, then the report
 */
public final class Probe implements ModInitializer {
    private static final double STEP = 0.25;
    private static final Map<String, Integer> BORN = new TreeMap<>();
    private static EmbeddedChannel channel;
    private static ServerPlayer player;
    private static int left = -1;
    private static double walk;
    private static int reports;
    /** The most pigmen of the mod's own spawner that were loaded at once, and the farthest one from the player. */
    private static int mostOwn;
    private static double farthestOwn;
    /**
     * The most own pigmen near the player right after one of them spawned. Those that come from the disk do not ask for room. Both are
     * watched all the time since the last report, also while the chunks load: that is when saved and new pigmen meet.
     */
    private static int mostAtSpawn;
    private static int ownFromDisk;
    /** Ticks spent waiting for the chunks, -1 when that is over. */
    private static int waited = -1;
    private static boolean sprint;

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(Probe::tick);
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!(entity instanceof Mob mob) || level.dimension() != Level.NETHER) {
                return;
            }
            if (entity.isLoadedFromDisk()) {
                ownFromDisk += isOwn(mob) ? 1 : 0;
            } else if (entity.spawnReason() == EntitySpawnReason.NATURAL) {
                BORN.merge(name(mob), 1, Integer::sum);
                if (isOwn(mob)) {
                    mostAtSpawn = Math.max(mostAtSpawn, ownNearPlayer(level));
                }
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("probe")
                .then(Commands.literal("join").then(Commands.argument("mode", StringArgumentType.word()).executes(c ->
                        join(c.getSource().getServer(), GameType.byName(StringArgumentType.getString(c, "mode"))))))
                .then(Commands.literal("leave").executes(c -> {
                    c.getSource().getServer().getPlayerList().remove(player);
                    player = null;
                    channel = null;
                    return report("player left");
                }))
                .then(Commands.literal("count").then(Commands.argument("ticks", IntegerArgumentType.integer(1)).executes(c ->
                        start(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "ticks"), 0, true))))
                .then(Commands.literal("wait").then(Commands.argument("ticks", IntegerArgumentType.integer(1)).executes(c ->
                        start(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "ticks"), 0, false))))
                .then(Commands.literal("walk").then(Commands.argument("blocks", IntegerArgumentType.integer()).executes(c -> {
                    int blocks = IntegerArgumentType.getInteger(c, "blocks");
                    return start(c.getSource().getServer(), (int) (Math.abs(blocks) / STEP), Math.signum(blocks) * STEP, true);
                })))));
    }

    private static int start(MinecraftServer server, int ticks, double step, boolean fast) {
        left = ticks;
        walk = step;
        sprint = fast;
        waited = 0;
        return Command.SINGLE_SUCCESS;
    }

    /** Waits for the chunks; the count starts when they are there. */
    private static boolean isWaiting(MinecraftServer server, ServerLevel nether) {
        if (waited < 0) {
            return false;
        }
        boolean loaded = chunksLoaded(nether);
        if (!loaded && ++waited < 6000) {
            return true;
        }
        System.out.println("[probe] chunks around the player " + (loaded ? "loaded" : "NOT loaded") + " after " + waited + " ticks");
        waited = -1;
        BORN.clear();
        mostOwn = 0;
        farthestOwn = 0;
        if (sprint) {
            server.tickRateManager().requestGameToSprint(left);
        }
        return true;
    }

    private static boolean chunksLoaded(ServerLevel nether) {
        if (player == null) {
            return true;
        }
        ChunkPos middle = player.chunkPosition();
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                ChunkPos chunk = new ChunkPos(middle.x() + x, middle.z() + z);
                if (nether.getChunkSource().chunkMap.getPlayersCloseForSpawning(chunk).contains(player)
                        && !nether.areEntitiesActuallyLoadedAndTicking(chunk)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Own pigmen that fill the limit of the player: near it, not persistent, not riding, not on a lead. */
    private static int ownNearPlayer(ServerLevel nether) {
        int count = 0;
        for (Entity entity : nether.getAllEntities()) {
            if (entity instanceof Mob mob && isOwn(mob) && !mob.isPersistenceRequired() && !mob.isPassenger() && !mob.isLeashed()
                    && nether.getChunkSource().chunkMap.getPlayersCloseForSpawning(mob.chunkPosition()).contains(player)) {
                count++;
            }
        }
        return count;
    }

    private static int report(String text) {
        System.out.println("[probe] " + text);
        System.out.println("[probe] report " + ++reports + " done");
        return Command.SINGLE_SUCCESS;
    }

    private static int join(MinecraftServer server, GameType mode) {
        ServerLevel nether = server.getLevel(Level.NETHER);
        BlockPos pos = nether.findClosestBiome3d(b -> b.is(Biomes.NETHER_WASTES), new BlockPos(0, 64, 0), 3000, 32, 64).getFirst();
        // always the same id, so that the saved inventory is found again
        UUID id = UUID.nameUUIDFromBytes("probe".getBytes(StandardCharsets.UTF_8));
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(id, "probe"), false);
        player = new ServerPlayer(server, nether, cookie.gameProfile(), cookie.clientInformation());
        // the game reads the saved player before this point of the login, so it is done here
        server.getPlayerList().loadPlayerData(player.nameAndId())
                .ifPresent(tag -> player.load(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag)));
        player.setPos(pos.getX() + 0.5, 64, pos.getZ() + 0.5);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        channel = new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(mode);
        player.setNoGravity(true);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return report("player joined at " + player.blockPosition());
    }

    private static boolean isOwn(Mob mob) {
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals("classicpigman")) {
            return false;
        }
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
        mob.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        return tag.getBooleanOr("UsesOwnLimit", false);
    }

    private static void tick(MinecraftServer server) {
        if (channel != null) {
            channel.outboundMessages().clear();
        }
        if (left < 0) {
            return;
        }
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (isWaiting(server, nether)) {
            return;
        }
        if (walk != 0 && player != null && left > 0) {
            player.setPos(player.getX() + walk, player.getY(), player.getZ());
            nether.getChunkSource().move(player);
        }
        if (left % 20 == 0) {
            int own = 0;
            for (Entity entity : nether.getAllEntities()) {
                if (entity instanceof Mob mob && isOwn(mob)) {
                    own++;
                    // farther ones stand in chunks that no longer tick
                    if (player != null && nether.isPositionEntityTicking(mob.blockPosition())) {
                        farthestOwn = Math.max(farthestOwn, mob.distanceTo(player));
                    }
                }
            }
            mostOwn = Math.max(mostOwn, own);
        }
        if (left-- > 0) {
            return;
        }
        Map<String, Integer> living = new TreeMap<>();
        int own = 0;
        int monsters = 0;
        // The game's own count, made now. That of its last tick is from before the mobs of that tick moved, died and spawned.
        ServerChunkCache chunks = nether.getChunkSource();
        NaturalSpawner.SpawnState game = NaturalSpawner.createState(289, nether, (pos, use) -> {
            LevelChunk chunk = chunks.getChunkNow(ChunkPos.getX(pos), ChunkPos.getZ(pos));
            if (chunk != null) {
                use.accept(chunk);
            }
        }, new LocalMobCapCalculator(chunks.chunkMap));
        for (Entity entity : nether.getAllEntities()) {
            if (entity instanceof Mob mob) {
                living.merge(name(mob), 1, Integer::sum);
                boolean isOwn = isOwn(mob);
                own += isOwn ? 1 : 0;
                // the second one is also true for an enderman with a block
                boolean persistent = mob.isPersistenceRequired() || mob.requiresCustomPersistence();
                boolean inChunk = chunks.getChunkNow(mob.chunkPosition().x(), mob.chunkPosition().z()) != null;
                monsters += mob.getType().getCategory() == MobCategory.MONSTER && inChunk && !persistent && !isOwn ? 1 : 0;
            }
        }
        System.out.println("[probe] player " + (player == null ? "none" : player.blockPosition().toShortString()));
        System.out.println("[probe] counted by the game: " + game.getMobCategoryCounts()
                + "; loaded monsters without persistent ones and own pigmen: " + monsters);
        System.out.println("[probe] natural spawns: " + BORN);
        System.out.printf("[probe] own pigmen: %d now, at most %d at once, at most %.0f blocks away%n", own, mostOwn, farthestOwn);
        System.out.printf("[probe] own limit: %d near the player now, at most %d right after a spawn, %d came from the disk%n",
                player == null ? 0 : ownNearPlayer(nether), mostAtSpawn, ownFromDisk);
        mostAtSpawn = 0;
        ownFromDisk = 0;
        report("living: " + living);
    }

    private static String name(Mob mob) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()) + " (" + mob.getType().getCategory().getName() + ")";
    }
}
