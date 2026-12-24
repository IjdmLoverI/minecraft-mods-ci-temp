package io.github.ijdmloveri.furnaceminecartfix.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.Direction;

/** How long does a server tick take with many carts? Run with -Pmode=load -Ponly=name, with and without -Pvanilla. */
final class Load {
    static final List<MinecartGameTests.Case> ALL = new ArrayList<>();

    private Load() {}

    private static void load(String name, String track, Consumer<Stage> start) {
        long[] time = new long[2];
        ALL.add(Stage.story(name, track, 0, 64, 700, start.andThen(s -> s.blind = true), s -> {
            if (s.tick == 100) {
                time[0] = System.nanoTime();
            }
            if (s.tick == 700) {
                time[1] = System.nanoTime();
            }
        }, s -> MinecartGameTests.LOG.info("LOAD {}", String.format(Locale.ROOT, "%s: %d carts, %.3f ms per tick, %d linked", name, s.carts().size(), (time[1] - time[0]) / 600e6,
                s.carts().stream().filter(Stage::linked).count()))));
    }

    static {
        load("empty_line", "S130", s -> { });
        load("crowd", "S130", s -> {
            for (int l = 0; l < 8; l++) {
                if (l > 0) {
                    s.line("S130", Direction.EAST, 0, 3);
                }
                for (int i = 0; i < 50; i++) {
                    s.put('c', 60.5 - i, 0.3);
                }
            }
        });
        load("trains", "S130", s -> {
            for (int l = 0; l < 20; l++) {
                if (l > 0) {
                    s.line("S130", Direction.EAST, 0, 3);
                }
                for (int t = 0; t < 5; t++) {
                    s.train(10.5 + 8 * t, "ece", 2);
                }
            }
        });
        load("one_long_train", "S450", s -> s.train(302.5, "c".repeat(299), 2));
    }
}
