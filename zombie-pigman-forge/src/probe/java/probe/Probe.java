package probe;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/**
 * Test helper for the finished jar; it uses no class of it. Console commands:
 * probe join survival|creative: a stand-in player in the Nether Wastes; probe leave: it logs out again
 * probe count N: report on natural spawns and living mobs after N ticks
 * probe crowd TYPE N ANGRY: N mobs of a type on a platform next to the player, and the mean server tick after that
 * probe mods: the loaded mods and the files they come from
 * probe references: which of the remembered mobs and players are still held in memory
 */
@Mod("probe")
@Mod.EventBusSubscriber(modid = "probe")
public final class Probe {
    private static final Map<String, Integer> BORN = new TreeMap<>();
    private static final Map<String, WeakReference<Entity>> REMEMBERED = new TreeMap<>();
    private static EmbeddedChannel channel;
    private static ServerPlayer player;
    private static BlockPos platform;
    private static int left = -1;
    private static int reports;
    private static List<Mob> crowd = List.of();
    private static boolean crowdAngry;
    private static String crowdName;
    private static int crowdTick = -1;
    private static long tickStart;
    private static long nanos;
    private static final Map<String, Integer> SAMPLES = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile Thread sampled;
    private static final int WARM_UP = 300;
    private static final int MEASURE = 600;

    @SubscribeEvent
    static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("probe")
                .then(Commands.literal("join").then(Commands.argument("mode", StringArgumentType.word()).executes(c ->
                        join(c.getSource().getServer(), GameType.byName(StringArgumentType.getString(c, "mode"))))))
                .then(Commands.literal("leave").executes(c -> {
                    c.getSource().getServer().getPlayerList().remove(player);
                    player = null;
                    channel = null;
                    platform = null;
                    crowd = List.of(); // the mobs stay in the world, but nothing here may keep them or the player
                    return report("player left");
                }))
                .then(Commands.literal("mods").executes(c -> report("mods " + ModList.getMods().stream()
                        .map(mod -> mod.getModId() + " " + mod.getVersion() + " from " + mod.getOwningFile().getFile().getFileName()).toList())))
                .then(Commands.literal("references").executes(c -> references()))
                .then(Commands.literal("crowd").then(Commands.argument("type", IdentifierArgument.id())
                        .then(Commands.argument("count", IntegerArgumentType.integer(1)).then(Commands.argument("angry", BoolArgumentType.bool()).executes(c ->
                                crowd(IdentifierArgument.getId(c, "type"), IntegerArgumentType.getInteger(c, "count"), BoolArgumentType.getBool(c, "angry")))))))
                .then(Commands.literal("count").then(Commands.argument("ticks", IntegerArgumentType.integer(1)).executes(c -> {
                    BORN.clear();
                    left = IntegerArgumentType.getInteger(c, "ticks");
                    c.getSource().getServer().tickRateManager().requestGameToSprint(left);
                    return Command.SINGLE_SUCCESS;
                }))));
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
        REMEMBERED.put("player " + REMEMBERED.size(), new WeakReference<>(player));
        return report("player joined at " + player.blockPosition());
    }

    private static int crowd(Identifier type, int count, boolean angry) {
        ServerLevel level = player.level();
        if (platform == null) {
            platform = player.blockPosition().atY(200); // above the bedrock roof, nothing else is there
            for (BlockPos pos : BlockPos.betweenClosed(platform.offset(-24, -1, -24), platform.offset(24, 3, 24))) {
                boolean wall = Math.abs(pos.getX() - platform.getX()) == 24 || Math.abs(pos.getZ() - platform.getZ()) == 24;
                level.setBlock(pos, (pos.getY() < platform.getY() || wall ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            player.teleportTo(platform.getX() + 0.5, platform.getY(), platform.getZ() + 0.5);
            level.getChunkSource().move(player);
        }
        for (Mob mob : crowd) {
            mob.discard();
        }
        crowd = new ArrayList<>();
        EntityType<?> entityType = BuiltInRegistries.ENTITY_TYPE.getValue(type);
        for (int i = 0; i < count; i++) {
            Mob mob = (Mob) entityType.create(level, EntitySpawnReason.COMMAND);
            mob.snapTo(platform.getX() - 21 + i % 22 * 2, platform.getY(), platform.getZ() - 21 + i / 22 % 22 * 2, 0, 0);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            mob.setHealth(1000);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            crowd.add(mob);
        }
        REMEMBERED.put(type.getPath() + " " + REMEMBERED.size(), new WeakReference<>(crowd.getFirst()));
        crowdAngry = angry;
        crowdName = count + " " + type + (angry ? " angry" : " calm");
        crowdTick = 0;
        nanos = 0;
        SAMPLES.clear();
        level.getServer().tickRateManager().requestGameToSprint(WARM_UP + MEASURE + 10);
        return Command.SINGLE_SUCCESS;
    }

    private static int references() {
        for (int i = 0; i < 5; i++) {
            System.gc();
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        List<String> held = REMEMBERED.entrySet().stream().filter(e -> e.getValue().get() != null).map(Map.Entry::getKey).toList();
        return report("remembered " + REMEMBERED.keySet() + ", still in memory " + held);
    }

    @SubscribeEvent
    static void born(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getSpawnReason() == EntitySpawnReason.NATURAL && event.getLevel().getLevel().dimension() == Level.NETHER) {
            BORN.merge(name(event.getEntity()), 1, Integer::sum);
        }
    }

    @SubscribeEvent
    static void tickStarts(ServerTickEvent.Pre event) {
        tickStart = System.nanoTime();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        long spent = System.nanoTime() - tickStart;
        if (channel != null) {
            channel.outboundMessages().clear();
        }
        crowdTick(spent);
        if (left < 0 || left-- > 0) {
            return;
        }
        ServerLevel nether = event.server().getLevel(Level.NETHER);
        Map<String, Integer> living = new TreeMap<>();
        nether.getAllEntities().forEach(e -> {
            if (e instanceof Mob mob) {
                living.merge(name(mob), 1, Integer::sum);
            }
        });
        System.out.println("[probe] counted by the game: " + nether.getChunkSource().getLastSpawnState().getMobCategoryCounts());
        System.out.println("[probe] natural spawns: " + BORN);
        report("living: " + living);
    }

    private static void crowdTick(long spent) {
        if (crowdTick < 0) {
            return;
        }
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.teleportTo(platform.getX() + 0.5, platform.getY() + 0.0, platform.getZ() + 0.5);
        if (crowdTick == 20 && crowdAngry) {
            Mob first = crowd.getFirst();
            first.hurtServer(player.level(), player.damageSources().playerAttack(player), 1);
        }
        if (crowdTick >= WARM_UP) {
            nanos += spent;
        }
        if (crowdTick == WARM_UP) {
            sampled = Thread.currentThread();
            Thread.startVirtualThread(Probe::sample);
        }
        if (++crowdTick == WARM_UP + MEASURE) {
            crowdTick = -1;
            sampled = null;
            int all = SAMPLES.getOrDefault("all", 1);
            SAMPLES.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(70)
                    .forEach(e -> System.out.printf("[profile] %s\t%.1f\t%s%n", crowdName, 100.0 * e.getValue() / all, e.getKey()));
            long hunting = crowd.stream().filter(mob -> mob.getTarget() == player).count();
            long alive = crowd.stream().filter(Entity::isAlive).count();
            report("crowd " + crowdName + ": " + nanos / 1000 / MEASURE + " microseconds per tick, " + alive + " alive, " + hunting + " after the player");
        }
    }

    /** Where the server thread is, about every 2 ms: in how many samples is each method on the stack. */
    private static void sample() {
        for (Thread thread = sampled; thread != null; thread = sampled) {
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (StackTraceElement e : thread.getStackTrace()) {
                String c = e.getClassName();
                if (c.startsWith("net.minecraft.world.entity") || c.contains("classicpigman")) {
                    seen.add(c.substring(c.lastIndexOf('.') + 1) + "." + e.getMethodName());
                }
            }
            seen.add("all");
            seen.forEach(k -> SAMPLES.merge(k, 1, Integer::sum));
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static String name(Mob mob) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()) + " (" + mob.getType().getCategory().getName() + ")";
    }
}
