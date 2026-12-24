package io.github.ijdmloveri.furnaceminecartfix.test;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Setups in which no furnace cart pulls anything. They were recorded in the game without the mod (-Pmode=record) and must stay
 * the same to the last bit.
 */
final class Baseline {
    private static final boolean EXPERIMENTAL = Boolean.getBoolean("fmf.experimental");
    private static final String FILE = EXPERIMENTAL ? "vanilla-experimental.txt.gz" : "vanilla.txt.gz";
    private static final Direction E = Direction.EAST;

    /**
     * In these the unmodified game throws a pushed cart behind the furnace cart, or turns the furnace cart round, at this tick. From then on a
     * cart is behind it and is pulled, so only the time before has to be the same.
     */
    private static final Map<String, Integer> PULLED_FROM = EXPERIMENTAL ? Map.of() : Map.of("furnace_pushes_5_tight_L", 67, "furnace_pushes_3_zigzag", 60,
            "furnace_pushes_6_zigzag", 70, "furnace_pushes_5_zigzag_R", 63, "furnace_pushes_6_zigzag_R", 59);

    private Baseline() {}

    private static Scene.Line line(String track) {
        return new Scene.Line(track, E, 0, 0, 0);
    }

    private static Scene.Cart cart(double s, char type, double v) {
        return new Scene.Cart(0, s, type, v, 0, 0);
    }

    private static Scene.Cart furnace(double s, double push) {
        return new Scene.Cart(0, s, 'F', 0, push, 3600);
    }

    static List<Scene> scenes() {
        List<Scene> all = new ArrayList<>();
        Map<String, String> tracks = new LinkedHashMap<>();
        tracks.put("straight", "S90");
        for (String t : List.of("curve_L", "curve_R", "snake_L", "tight_uturn_R", "oval_L", "hill", "valley", "peak", "up_curve_L", "curve_down_R")) {
            tracks.put(t, Cases.TRACKS.get(t));
        }
        tracks.forEach((name, words) -> {
            List<Scene.Line> l = List.of(line(words));
            all.add(new Scene("lone_furnace_" + name, 220, l, List.of(furnace(3.5, 2))));
            all.add(new Scene("lone_furnace_weak_" + name, 220, l, List.of(furnace(3.5, 0.03))));
            all.add(new Scene("lone_furnace_fuel_out_" + name, 220, l, List.of(new Scene.Cart(0, 3.5, 'F', 0, 2, 60))));
            for (char type : new char[] {'e', 'm', 'c', 'h', 't'}) {
                all.add(new Scene("lone_cart_" + type + "_" + name, 160, l, List.of(cart(3.5, type, 0.4))));
            }
            all.add(new Scene("no_furnace_train_" + name, 160, l, List.of(cart(6.5, 'e', 0.4), cart(5.5, 'c', 0.4), cart(4.5, 'm', 0.4))));
            all.add(new Scene("no_furnace_bump_" + name, 160, l, List.of(cart(9.5, 'e', 0), cart(8.5, 'c', 0), cart(4.5, 'e', 1.0))));
            all.add(new Scene("furnace_pushes_" + name, 220, l, List.of(furnace(4.5, 2), cart(5.5, 'e', 0), cart(6.5, 'c', 0), cart(7.5, 'm', 0))));
            all.add(new Scene("furnace_pushes_weak_" + name, 220, l, List.of(cart(6.5, 'c', 0), cart(5.5, 'e', 0), furnace(4.5, 0.05))));
            all.add(new Scene("cold_furnace_hit_" + name, 160, l, List.of(cart(9.5, 'F', 0), cart(8.5, 'e', 0), cart(4.5, 'c', 1.0))));
            all.add(new Scene("cold_furnace_leads_" + name, 160, l, List.of(cart(8.5, 'F', 0.4), cart(7.5, 'e', 0.4), cart(6.5, 'c', 0.4))));
        });
        // Carts, furnace carts and rails of another mod are left alone, also when they pull or are pulled.
        for (String name : List.of("straight", "curve_L", "hill", "valley")) {
            List<Scene.Line> l = List.of(line(tracks.get(name)));
            all.add(new Scene("foreign_carts_pulled_" + name, 220, l, List.of(furnace(7.5, 2), cart(6.5, 'x', 0), cart(5.5, 'x', 0), cart(4.5, 'x', 0))));
            all.add(new Scene("foreign_furnace_pulls_" + name, 220, l, List.of(new Scene.Cart(0, 7.5, 'X', 0, 2, 3600), cart(6.5, 'e', 0), cart(5.5, 'c', 0))));
            all.add(new Scene("foreign_rail_" + name, 220, l, List.of(furnace(7.5, 2), cart(6.5, 'e', 0), cart(5.5, 'c', 0))));
        }
        // Two lines side by side: one furnace cart pushes, the other one runs alone.
        List<Scene.Line> parallel = List.of(line("S60"), new Scene.Line("S60", E, 0, 0, 1));
        all.add(new Scene("parallel", 200, parallel, List.of(furnace(3.5, 2), cart(4.5, 'e', 0), new Scene.Cart(1, 5.5, 'F', 0, 2, 3600), new Scene.Cart(1, 7.0, 'c', 0.3, 0, 0))));
        all.add(new Scene("parallel_against", 200, List.of(line("S60"), new Scene.Line("S60", Direction.WEST, 59, 0, 1)),
                List.of(furnace(3.5, 2), cart(4.5, 'e', 0), new Scene.Cart(1, 3.5, 'F', 0, 2, 3600), new Scene.Cart(1, 4.5, 'c', 0, 0, 0))));
        List<Scene.Line> cross = List.of(new Scene.Line("S30", Direction.SOUTH, 15, 0, -15), line("S30"));
        all.add(new Scene("crossing", 200, cross, List.of(new Scene.Cart(0, 3.5, 'F', 0, 2, 3600), new Scene.Cart(0, 4.5, 'e', 0, 0, 0),
                new Scene.Cart(1, 3.5, 'F', 0, 2, 3600), new Scene.Cart(1, 4.5, 'c', 0, 0, 0))));
        all.add(new Scene("head_on_furnaces", 200, List.of(line("S40")), List.of(furnace(3.5, 2), new Scene.Cart(0, 35.5, 'F', 0, -2, 3600))));
        all.add(new Scene("head_on_pushed", 200, List.of(line("S40")), List.of(furnace(3.5, 2), cart(4.5, 'e', 0), new Scene.Cart(0, 35.5, 'F', 0, -1, 3600), cart(34.5, 'c', 0))));
        // Near a furnace cart, but not behind it on the same track.
        for (String[] t : new String[][] {{"tight_L", "S14 L L S40"}, {"tight_R", "S14 R R S40"}, {"zigzag", "S14 L L R R L L R R S40"}, {"zigzag_R", "S14 R R L L R R L L S40"}}) {
            for (int carts : new int[] {1, 3, 5, 6}) {
                List<Scene.Cart> pushed = new ArrayList<>(List.of(furnace(5.5, 2)));
                for (int i = 1; i <= carts; i++) {
                    pushed.add(cart(5.5 + i, 'e', 0));
                }
                all.add(new Scene("furnace_pushes_" + carts + "_" + t[0], 160, List.of(line(t[1])), pushed));
            }
        }
        List<Scene.Line> siding = List.of(new Scene.Line("S3", Direction.SOUTH, 20, 0, 1), line("S60"));
        all.add(new Scene("siding", 160, siding, List.of(new Scene.Cart(1, 10.5, 'F', 0, 2, 3600), cart(0.5, 'c', 0))));
        List<Scene.Line> south = List.of(new Scene.Line("S60", Direction.SOUTH, 20, 0, 0), new Scene.Line("S60", Direction.SOUTH, 21, 0, 0));
        for (double back : new double[] {-0.3, 0.1, 0.3, 0.6}) {
            for (String how : new String[] {"fresh_", "used_"}) {
                all.add(new Scene(how + "next_line_" + back, 160, south, List.of(furnace(10.5, 2), new Scene.Cart(1, 10.5 - back, 'e', 0, 0, 0))));
            }
        }
        if (EXPERIMENTAL) {
            tracks.forEach((name, words) -> all.add(new Scene("pulled_" + name, 220, List.of(line(words)),
                    List.of(furnace(7.5, 2), cart(6.52, 'e', 0), cart(5.54, 'c', 0), cart(4.56, 'm', 0)))));
        }
        return all;
    }

    /** Runs every scene the given number of times, one after the other at the same place, and collects the different outcomes. */
    private static void run(GameTestHelper t, int rounds, Consumer<Map<String, Set<String>>> last) {
        Map<String, Set<String>> result = new LinkedHashMap<>();
        List<Scene> running = new ArrayList<>();
        List<Scene> waiting = new ArrayList<>();
        List<String> names = scenes().stream().map(s -> s.name).toList();
        names.forEach(n -> result.put(n, new LinkedHashSet<>()));
        int[] left = {rounds};
        t.startSequence().thenWaitUntil(() -> {
            if (running.isEmpty() && waiting.isEmpty() && left[0]-- > 0) {
                waiting.addAll(scenes());
            }
            while (running.size() < 60 && !waiting.isEmpty()) {
                Scene s = waiting.removeFirst();
                int i = names.indexOf(s.name);
                // Every scene has its own fixed place: the last bits of a double depend on it. Nothing is below, carts that
                // run off the end must not land on another line.
                s.build(t.getLevel(), new BlockPos(60000 + i % 16 * 128, 250, 60000 + i / 16 * 128));
                running.add(s);
            }
            running.removeIf(s -> {
                boolean over = s.step(t.getLevel());
                if (over) {
                    result.get(s.name).add(s.record.toString());
                }
                return over;
            });
            if (running.stream().anyMatch(s -> s.placed.isEmpty())) {
                Rig.breathe();
            }
            t.assertTrue(running.isEmpty() && waiting.isEmpty() && left[0] <= 0, "still running");
        }).thenExecute(() -> last.accept(result)).thenSucceed();
    }

    static void record(GameTestHelper t) {
        run(t, 8, result -> {
            result.forEach((name, outcomes) -> {
                if (outcomes.size() > 1) {
                    MinecartGameTests.LOG.info("{} has {} outcomes", name, outcomes.size());
                }
            });
            Path file = Path.of(System.getProperty("fmf.out")).resolve(FILE);
            try {
                Files.createDirectories(file.getParent());
                try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(file))) {
                    for (var e : result.entrySet()) {
                        for (String outcome : e.getValue()) {
                            out.write(("# " + e.getKey() + "\n" + outcome).getBytes(StandardCharsets.UTF_8));
                        }
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    static void compare(GameTestHelper t) {
        run(t, 1, result -> {
            Map<String, List<String[]>> old = new LinkedHashMap<>();
            try (InputStream in = new GZIPInputStream(Baseline.class.getResourceAsStream("/baseline/" + FILE))) {
                for (String part : new String(in.readAllBytes(), StandardCharsets.UTF_8).substring(2).split("\n# ")) {
                    String[] lines = part.split("\n");
                    old.computeIfAbsent(lines[0], n -> new ArrayList<>()).add(Arrays.copyOfRange(lines, 1, lines.length));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            t.assertTrue(old.keySet().equals(result.keySet()), "the recording has other scenes");
            List<String> different = new ArrayList<>();
            int ticks = 0;
            for (String name : old.keySet()) {
                String[] now = result.get(name).iterator().next().split("\n");
                ticks += now.length;
                int same = old.get(name).stream().mapToInt(a -> sameTicks(a, now)).max().getAsInt();
                if (same < PULLED_FROM.getOrDefault(name, now.length)) {
                    different.add(name + " from tick " + same);
                }
            }
            MinecartGameTests.LOG.info("baseline: {} scenes, {} of them only until a cart is pulled, {} ticks, {} different {}", old.size(), PULLED_FROM.size(), ticks, different.size(), different);
            if (!different.isEmpty()) {
                t.fail(different.size() + " of " + old.size() + " scenes differ from the unmodified game: " + different);
            }
        });
    }

    private static int sameTicks(String[] a, String[] b) {
        int i = 0;
        while (i < a.length && i < b.length && a[i].strip().equals(b[i].strip())) {
            i++;
        }
        return i;
    }
}
