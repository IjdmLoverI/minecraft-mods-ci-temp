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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Test helper for a real server with the finished jar, see tools/server. It uses no class of the mod. Console commands:
 * probe join survival|creative: a stand-in player in the Nether Wastes; probe leave: it logs out again
 * probe count N: lets N ticks pass as fast as possible, then reports natural spawns and living mobs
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

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(Probe::tick);
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && level.dimension() == Level.NETHER && !entity.isLoadedFromDisk() && entity.spawnReason() == EntitySpawnReason.NATURAL) {
                BORN.merge(name(mob), 1, Integer::sum);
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
        BORN.clear();
        left = ticks;
        walk = step;
        mostOwn = 0;
        farthestOwn = 0;
        if (fast) {
            server.tickRateManager().requestGameToSprint(ticks);
        }
        return Command.SINGLE_SUCCESS;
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
        for (Entity entity : nether.getAllEntities()) {
            if (entity instanceof Mob mob) {
                living.merge(name(mob), 1, Integer::sum);
                boolean isOwn = isOwn(mob);
                own += isOwn ? 1 : 0;
                boolean persistent = mob.isPersistenceRequired() || mob.isPassenger() || mob.isLeashed();
                monsters += mob.getType().getCategory() == MobCategory.MONSTER && !persistent && !isOwn ? 1 : 0;
            }
        }
        System.out.println("[probe] player " + (player == null ? "none" : player.blockPosition().toShortString()));
        System.out.println("[probe] counted by the game: " + nether.getChunkSource().getLastSpawnState().getMobCategoryCounts()
                + "; loaded monsters without persistent ones and own pigmen: " + monsters);
        System.out.println("[probe] natural spawns: " + BORN);
        System.out.printf("[probe] own pigmen: %d now, at most %d at once, at most %.0f blocks away%n", own, mostOwn, farthestOwn);
        report("living: " + living);
    }

    private static String name(Mob mob) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()) + " (" + mob.getType().getCategory().getName() + ")";
    }
}
