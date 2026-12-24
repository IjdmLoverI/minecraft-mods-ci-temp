package io.github.ijdmloveri.classicpigman.shots;

import com.google.common.collect.Lists;
import com.mojang.logging.LogUtils;
import io.github.ijdmloveri.classicpigman.ClassicPigman;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * Test only, not in the jar: makes a world, stands the mobs in a real Nether and saves pictures, opens a second world, then quits.
 * It runs in a container with a virtual screen, see tools/shots/run.sh.
 */
public final class ShotsClient implements ClientModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();

    private record Step(int delay, BooleanSupplier ready, Runnable action) {}

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static int wait;
    private static boolean started;
    private static BlockPos stage = BlockPos.ZERO;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(ShotsClient::tick);
    }

    private static void tick(Minecraft mc) {
        if (!started) {
            if (mc.gui.screen() instanceof TitleScreen && mc.gui.overlay() == null) {
                started = true;
                script(mc);
            }
            return;
        }
        if (wait-- > 0 || STEPS.isEmpty() || !STEPS.peek().ready.getAsBoolean()) {
            return;
        }
        Step step = STEPS.poll();
        try {
            step.action.run();
        } catch (Exception e) {
            LOGGER.error("[shots] FAILED, {} steps left", STEPS.size(), e);
            STEPS.clear();
            mc.stop();
        }
        wait = step.delay;
    }

    private static void step(int delay, Runnable action) {
        STEPS.add(new Step(delay, () -> true, action));
    }

    private static void script(Minecraft mc) {
        openWorld(mc, 1);
        pictures(mc);
        // Then leaves the world and opens another one in the same game: each level gets its own spawners once.
        step(20, () -> mc.gui.setScreen(null));
        step(40, () -> checkSpawners(mc));
        step(20, mc::disconnectWithSavingScreen);
        STEPS.add(new Step(40, () -> mc.level == null && mc.getSingleplayerServer() == null, () -> openWorld(mc, 2)));
        STEPS.add(new Step(100, () -> mc.player != null && mc.gui.screen() == null, () -> LOGGER.info("[shots] the second world is open")));
        step(20, () -> checkSpawners(mc));
        step(20, () -> {
            LOGGER.info("[shots] done");
            mc.stop();
        });
    }

    private static void checkSpawners(Minecraft mc) {
        for (ServerLevel level : mc.getSingleplayerServer().getAllLevels()) {
            LOGGER.info("[shots] spawners of {}: {}", level.dimension().identifier(), level.customSpawners.stream()
                    .map(spawner -> spawner.getClass().getSimpleName() + "@" + Integer.toHexString(System.identityHashCode(spawner))).toList());
        }
    }

    private static void openWorld(Minecraft mc, int number) {
        LevelSettings settings = new LevelSettings("shots", GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false),
                true, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("shots-" + number + "-" + System.currentTimeMillis(), settings, new WorldOptions(20260101L, true, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(), null);
    }

    private static void pictures(Minecraft mc) {
        STEPS.add(new Step(100, () -> mc.player != null && mc.gui.screen() == null, () -> server(ShotsClient::prepareNether)));
        STEPS.add(new Step(200, () -> mc.level != null && mc.level.dimension() == Level.NETHER && mc.gui.screen() == null, () -> {
            if (!mc.gui.hud.isHidden()) {
                mc.gui.hud.toggle();
            }
        }));

        // one adult from all sides
        step(40, () -> server(player -> mob(player, ClassicPigman.ZOMBIE_PIGMAN, 0, 0, 0, false, false)));
        shot("adult-front", 0.9, 1.3, 3.4, 0, 1.0, 0);
        shot("adult-skull-side", -3.4, 1.3, 0.9, 0, 1.0, 0);
        shot("adult-other-side", 3.4, 1.3, 0.9, 0, 1.0, 0);
        shot("adult-back", -0.9, 1.3, -3.4, 0, 1.0, 0);
        shot("adult-face-close", 0.25, 1.75, 1.5, 0, 1.55, 0);
        step(40, () -> server(player -> {
            clear(player);
            mob(player, ClassicPigman.ZOMBIE_PIGMAN, 0, 0, 0, false, true);
        }));
        shot("adult-angry-arms", 1.8, 1.4, 3.0, 0, 1.0, 0.3);

        // the baby
        step(40, () -> server(player -> {
            clear(player);
            mob(player, ClassicPigman.ZOMBIE_PIGMAN, 0, 0, 0, true, false);
        }));
        shot("baby-front", 0.4, 0.8, 1.9, 0, 0.5, 0);
        shot("baby-side", -1.9, 0.8, 0.5, 0, 0.5, 0);
        shot("baby-back", -0.4, 0.8, -1.9, 0, 0.5, 0);

        // next to the game's zombified piglin
        step(40, () -> server(player -> {
            clear(player);
            mob(player, EntityTypes.ZOMBIFIED_PIGLIN, -1.9, 0, 0, false, false);
            mob(player, ClassicPigman.ZOMBIE_PIGMAN, -0.6, 0, 0, false, false);
            mob(player, ClassicPigman.ZOMBIE_PIGMAN, 0.7, 0, 0, true, false);
            mob(player, EntityTypes.ZOMBIFIED_PIGLIN, 1.8, 0, 0, true, false);
        }));
        shot("next-to-zombified-piglins-front", 0, 1.5, 4.6, 0, 0.9, 0);
        shot("next-to-zombified-piglins-back", 0, 1.5, -4.6, 0, 0.9, 0);

        // a group in the Nether
        step(40, () -> server(player -> {
            clear(player);
            mob(player, ClassicPigman.ZOMBIE_PIGMAN, -2, 1, 20, false, false);
            mob(player, ClassicPigman.ZOMBIE_PIGMAN, 0.3, -0.5, -35, false, false);
            mob(player, ClassicPigman.ZOMBIE_PIGMAN, 2.4, 1.5, 60, false, false);
            mob(player, ClassicPigman.ZOMBIE_PIGMAN, 1.1, 2, -10, true, false);
            mob(player, EntityTypes.ZOMBIFIED_PIGLIN, -3.2, -2, -20, false, false);
            mob(player, EntityTypes.ZOMBIFIED_PIGLIN, 3.4, -2, 30, false, false);
        }));
        shot("group-in-the-nether", -1.5, 3.2, 8, 0, 0.8, 0);

        // the spawn egg in hand and in the creative inventory
        step(60, () -> server(player -> {
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.setItemInHand(InteractionHand.MAIN_HAND, ClassicPigman.SPAWN_EGG.getDefaultInstance());
            look(player, 0.2, 1.7, 4.2, 0, 1.0, 0);
        }));
        step(20, () -> mc.gui.hud.toggle());
        step(20, () -> save("spawn-egg-in-hand"));
        step(20, () -> mc.gui.setScreen(new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), true)));
        step(20, () -> search(mc, "pig"));
        step(20, () -> save("spawn-egg-in-inventory"));
    }

    private static void shot(String name, double x, double y, double z, double atX, double atY, double atZ) {
        step(40, () -> server(player -> look(player, x, y, z, atX, atY, atZ)));
        step(10, () -> save(name));
    }

    private static void save(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, message -> LOGGER.info("[shots] saved {}", name));
    }

    /** Runs on the server thread with the server's player. */
    private static void server(Consumer<ServerPlayer> action) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private static void prepareNether(ServerPlayer player) {
        ServerLevel nether = player.level().getServer().getLevel(Level.NETHER);
        BlockPos wastes = nether.findClosestBiome3d(biome -> biome.is(Biomes.NETHER_WASTES), new BlockPos(0, 50, 0), 2000, 32, 64).getFirst();
        stage = findOpenGround(nether, wastes);
        for (BlockPos pos : BlockPos.betweenClosed(stage.offset(-5, 0, -5), stage.offset(5, 0, 5))) {
            nether.setBlock(pos.below(), Blocks.NETHERRACK.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (BlockPos pos : BlockPos.betweenClosed(stage.offset(-5, 0, -5), stage.offset(5, 5, 9))) {
            nether.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int x : new int[] {-4, -2, 0, 2, 4}) {
            for (int z : new int[] {-4, -2, 0, 2, 4}) {
                nether.setBlock(stage.offset(x, 3, z), Blocks.LIGHT.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        player.setGameMode(GameType.SPECTATOR);
        player.teleportTo(nether, stage.getX(), stage.getY() + 1, stage.getZ() + 4, Set.of(), 180, 0, true);
        LOGGER.info("[shots] stage at {} in {}", stage, nether.getBiome(stage).getRegisteredName());
    }

    /** A flat place with a lot of air above and in front, so that the Nether can be seen behind the mobs. */
    private static BlockPos findOpenGround(ServerLevel nether, BlockPos around) {
        BlockPos best = around;
        int bestScore = -1;
        for (int dx = -40; dx <= 40; dx += 4) {
            for (int dz = -40; dz <= 40; dz += 4) {
                for (int y = 33; y < 100; y++) {
                    BlockPos pos = new BlockPos(around.getX() + dx, y, around.getZ() + dz);
                    if (!nether.getBlockState(pos).isAir() || !nether.getBlockState(pos.below()).is(Blocks.NETHERRACK)
                            || !nether.getBiome(pos).is(Biomes.NETHER_WASTES)) {
                        continue;
                    }
                    int score = 0;
                    for (int x = -20; x <= 20; x += 4) {
                        for (int z = -24; z <= 12; z += 4) {
                            for (int up = 1; up <= 13; up += 4) {
                                score += nether.getBlockState(pos.offset(x, up, z)).isAir() ? 1 : 0;
                            }
                            score += Math.abs(x) <= 8 && Math.abs(z) <= 8 && !nether.getBlockState(pos.offset(x, -1, z)).isAir() ? 3 : 0;
                        }
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private static void look(ServerPlayer player, double x, double y, double z, double atX, double atY, double atZ) {
        Vec3 origin = Vec3.atBottomCenterOf(stage);
        Vec3 eye = origin.add(x, y, z);
        Vec3 way = origin.add(atX, atY, atZ).subtract(eye);
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
        player.teleportTo(player.level(), eye.x, eye.y - player.getEyeHeight(), eye.z, Set.of(), yaw, pitch, true);
    }

    private static void clear(ServerPlayer player) {
        for (Entity entity : Lists.newArrayList(player.level().getAllEntities())) {
            if (entity instanceof Mob) {
                entity.discard();
            }
        }
    }

    private static <T extends Mob> void mob(ServerPlayer player, EntityType<T> type, double x, double z, float yaw, boolean baby, boolean aggressive) {
        T mob = type.spawn(player.level(), stage, EntitySpawnReason.COMMAND);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD)); // no random spear or enchantment
        mob.setBaby(baby);
        mob.setLeftHanded(false);
        mob.setNoAi(true);
        mob.setAggressive(aggressive);
        mob.setPersistenceRequired();
        mob.setSilent(true);
        Vec3 pos = Vec3.atBottomCenterOf(stage).add(x, 0, z);
        mob.snapTo(pos.x, pos.y, pos.z, yaw, 0);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }

    private static void search(Minecraft mc, String text) {
        try {
            CreativeModeInventoryScreen screen = (CreativeModeInventoryScreen) mc.gui.screen();
            Method select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
            select.setAccessible(true);
            select.invoke(screen, CreativeModeTabs.searchTab());
            var box = CreativeModeInventoryScreen.class.getDeclaredField("searchBox");
            box.setAccessible(true);
            ((EditBox) box.get(screen)).setValue(text);
            Method refresh = CreativeModeInventoryScreen.class.getDeclaredMethod("refreshSearchResults");
            refresh.setAccessible(true);
            refresh.invoke(screen);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
