package io.github.ijdmloveri.doublegates.shots;

import com.mojang.logging.LogUtils;
import io.github.ijdmloveri.doublegates.DoubleGateBlock;
import io.github.ijdmloveri.doublegates.DoubleGates;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/** Test only, not in the jar: clicks on a gate, builds the scenes of tools/shots/scenes.py in a flat world, saves pictures, then
 * quits. It runs in a container, see tools/shots/run.sh. */
public final class ShotsClient implements ClientModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();

    private record Step(int delay, BooleanSupplier ready, Runnable action) {}

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static final BlockPos STAGE = new BlockPos(0, -60, 0);
    private static int wait;
    private static boolean started;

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
        LevelSettings settings = new LevelSettings("shots", GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false),
                true, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("shots-" + System.currentTimeMillis(), settings, new WorldOptions(20260101L, false, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), null);
        STEPS.add(new Step(100, () -> mc.player != null && mc.gui.screen() == null, () -> { }));
        clicks(mc);
        try {
            Files.readAllLines(Path.of(System.getProperty("double_gates.scenes"))).forEach(line -> scene(mc, line));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        step(20, () -> {
            LOGGER.info("[shots] done");
            mc.stop();
        });
    }

    /** One line of tools/shots/scenes.py, where the lines are explained. */
    private static void scene(Minecraft mc, String line) {
        String[] words = line.split(" ");
        switch (words[0]) {
            case "@wait" -> step(Integer.parseInt(words[1]), () -> { });
            case "@shot" -> step(5, () -> save(words[1]));
            case "@hud" -> step(5, () -> {
                if (mc.gui.hud.isHidden() == words[1].equals("on")) {
                    mc.gui.hud.toggle();
                }
            });
            case "@view" -> step(5, () -> mc.options.setCameraType(words[1].equals("first") ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_FRONT));
            case "@search" -> {
                step(20, () -> mc.gui.setScreen(new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), true)));
                step(5, () -> search(mc, words[1]));
            }
            case "@camera" -> {
                double[] n = java.util.Arrays.stream(words).skip(1).mapToDouble(Double::parseDouble).toArray();
                step(5, () -> server(player -> look(player, new Vec3(n[0], n[1], n[2]), new Vec3(n[3], n[4], n[5]))));
            }
            default -> step(0, () -> server(player ->
                    player.level().getServer().getCommands().performPrefixedCommand(player.level().getServer().createCommandSourceStack(), line)));
        }
    }

    // ---- the player's own clicks ----

    /** Places, opens and breaks a gate as a player does, and looks right away and later whether client and server agree about both halves. */
    private static void clicks(Minecraft mc) {
        BlockPos left = STAGE.offset(2, 0, 0);
        BlockPos right = left.east();
        step(20, () -> server(player -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DoubleGates.sets().getFirst().fence()));
            look(player, new Vec3(3, -58.38, 3), new Vec3(3, -59.5, 0));
        }));
        step(0, () -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atBottomCenterOf(left).add(0.4, 0, 0), Direction.UP, left.below(), false)));
        agree("placed", left, right, 2, false);
        step(20, () -> server(player -> player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)));
        for (BlockPos half : List.of(left, right)) {
            for (boolean fromBehind : new boolean[] {false, true}) {
                step(20, () -> server(player -> look(player, new Vec3(3, -58.38, fromBehind ? -3 : 4), new Vec3(3, -59.5, 0.5))));
                for (boolean open : new boolean[] {true, false}) {
                    step(0, () -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(half), Direction.UP, half, false)));
                    agree((open ? "opened" : "closed") + (fromBehind ? " from behind" : " from the front") + (half == left ? ", left" : ", right"), left, right, 2, open);
                }
            }
        }
        step(0, () -> mc.gameMode.startDestroyBlock(right, Direction.UP));
        agree("broken", left, right, 0, false);
    }

    private static void agree(String what, BlockPos left, BlockPos right, int halves, boolean open) {
        for (String when : List.of("at once", "later")) {
            step(when.equals("later") ? 0 : 20, () -> {
                Minecraft mc = Minecraft.getInstance();
                BlockState a = mc.level.getBlockState(left);
                BlockState b = mc.level.getBlockState(right);
                ServerLevel server = mc.getSingleplayerServer().overworld();
                boolean good = halves == 0 ? a.isAir() && b.isAir() : a.getBlock() instanceof DoubleGateBlock && b == a.cycle(DoubleGateBlock.PART)
                        && a.getValue(FenceGateBlock.OPEN) == open && (a.getValue(DoubleGateBlock.OPEN_STATE) != DoubleGateBlock.OpenState.CLOSED) == open;
                // The game itself lets the client wait for the server until the second half of a door is gone.
                boolean wait = halves == 0 && when.equals("at once");
                boolean same = when.equals("at once") || server.getBlockState(left) == a && server.getBlockState(right) == b;
                LOGGER.info("[shots] client {} {}: {} {} {}", what, when, good && same ? "yes" : wait ? "waits for the server" : "NO", a, b);
            });
        }
    }

    // ---- helpers ----

    private static void save(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, message -> LOGGER.info("[shots] saved {}", name));
    }

    /** Runs on the server thread with the server's player. */
    private static void server(Consumer<ServerPlayer> action) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private static void look(ServerPlayer player, Vec3 eye, Vec3 at) {
        Vec3 way = at.subtract(eye);
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
        player.teleportTo(player.level(), eye.x, eye.y - player.getEyeHeight(), eye.z, Set.of(), yaw, pitch, true);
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
