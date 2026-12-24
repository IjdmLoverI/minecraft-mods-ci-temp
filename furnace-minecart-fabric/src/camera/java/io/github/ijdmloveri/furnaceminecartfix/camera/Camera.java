package io.github.ijdmloveri.furnaceminecartfix.camera;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * Test only, not in the jar: writes down where a player really sees the carts, frame by frame, and takes pictures. It knows nothing
 * about the fix and registers nothing, so the client counts as one without the mod. See tools/client/run.sh.
 */
public final class Camera implements ClientModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static int ticks;
    private static PrintWriter frames;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(Camera::tick);
        LevelRenderEvents.END_MAIN.register(context -> frame(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true)));
    }

    private static List<AbstractMinecart> carts() {
        List<AbstractMinecart> all = new ArrayList<>();
        if (Minecraft.getInstance().level != null) {
            for (Entity e : Minecraft.getInstance().level.entitiesForRendering()) {
                if (e instanceof AbstractMinecart cart) {
                    all.add(cart);
                }
            }
        }
        all.sort(Comparator.comparingInt(Entity::getId));
        return all;
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || carts().isEmpty()) {
            return;
        }
        if (!mc.gui.hud.isHidden()) {
            mc.gui.hud.toggle();
        }
        if (++ticks % 8 == 0) {
            String name = String.format(Locale.ROOT, "%05d", ticks);
            Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, message -> { });
        }
    }

    private static void frame(float part) {
        List<AbstractMinecart> carts = carts();
        if (carts.isEmpty()) {
            return;
        }
        if (frames == null) {
            try {
                frames = new PrintWriter(Files.newBufferedWriter(Minecraft.getInstance().gameDirectory.toPath().resolve("frames.csv")), true);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            LOGGER.info("[camera] sees {} carts", carts.size());
        }
        StringBuilder line = new StringBuilder().append(System.nanoTime() / 1000).append(',').append(ticks).append(',').append(part);
        for (AbstractMinecart cart : carts) {
            Vec3 p = cart.getPosition(part);
            line.append(String.format(Locale.ROOT, ",%d,%.4f,%.4f,%.4f", cart.getId(), p.x, p.y, p.z));
        }
        frames.println(line);
    }
}
