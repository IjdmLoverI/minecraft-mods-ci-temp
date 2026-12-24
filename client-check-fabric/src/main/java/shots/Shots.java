package shots;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Plays scenes.txt: "/command", "scene name", "wait ticks", "shot name x y z yaw pitch". */
public final class Shots implements ClientModInitializer {
    private record Step(int pause, Runnable action) {}
    private final Deque<Step> steps = new ArrayDeque<>();
    private boolean started;
    private int wait;

    @Override public void onInitializeClient() { ClientTickEvents.END_CLIENT_TICK.register(this::tick); }

    private void tick(Minecraft mc) {
        if (!started) {
            if (mc.gui.screen() instanceof TitleScreen && mc.gui.overlay() == null) { started = true; start(mc); }
            return;
        }
        if (mc.player == null || mc.gui.screen() != null || wait-- > 0) return;
        if (steps.isEmpty()) { System.out.println("[shots] done"); mc.stop(); wait = 1000; return; }
        Step s = steps.poll(); s.action.run(); wait = s.pause;
    }

    private void command(Minecraft mc, String c) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c));
    }

    private void start(Minecraft mc) {
        mc.createWorldOpenFlows().createFreshLevel("shots", new LevelSettings("shots", GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false),
                true, WorldDataConfiguration.DEFAULT), new WorldOptions(20260101L, false, false),
                r -> r.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), null);
        steps.add(new Step(60, () -> {
            for (String c : List.of("gamerule minecraft:advance_time false", "gamerule minecraft:advance_weather false", "gamerule minecraft:spawn_mobs false", "time set 4000", "weather clear", "gamemode spectator @a")) command(mc, c);
            mc.gui.hud.toggle();
        }));
        try {
            for (String line : Files.readAllLines(Path.of(System.getProperty("user.dir"), "..", "scenes.txt"))) {
                if (line.startsWith("/")) steps.add(new Step(0, () -> command(mc, line.substring(1))));
                else if (line.startsWith("wait")) steps.add(new Step(Integer.parseInt(line.substring(5)), () -> { }));
                else if (line.startsWith("scene")) steps.add(new Step(20, () -> System.out.println("[shots] " + line)));
                else if (line.startsWith("shot")) {
                    String[] w = line.split(" ");
                    steps.add(new Step(60, () -> command(mc, "tp @a " + w[2] + " " + w[3] + " " + w[4] + " " + w[5] + " " + w[6])));
                    steps.add(new Step(10, () -> Screenshot.grab(mc.gameDirectory, w[1] + ".png", mc.gameRenderer.mainRenderTarget(), 1, m -> System.out.println("[shots] saved " + w[1]))));
                }
            }
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }
}
