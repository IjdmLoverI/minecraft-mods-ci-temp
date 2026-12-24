package io.github.ijdmloveri.furnaceminecartfix.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;
import org.apache.commons.io.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** ./gradlew runGameTestServer [-Pmode=tests|trace|sweep] [-Pexperimental=true] [-Pprobe=false]. No window opens. */
@Mod(MinecartGameTests.ID)
public final class MinecartGameTests {
    static final String ID = "furnaceminecartfix_tests";
    static final Logger LOG = LoggerFactory.getLogger("minecarts");
    private static final String MODE = System.getProperty("fmf.mode", "tests");
    private static final Path OUT = Path.of(System.getProperty("fmf.out", "."));
    private static final Path PACK = OUT.resolve("pack");

    record Case(String name, int ticks, Consumer<GameTestHelper> body) {}

    private static final List<Case> CASES = "twice".equals(System.getProperty("fmf.break")) ? Stories.MOVED_TWICE : switch (MODE) {
        case "tests" -> Cases.TESTS;
        case "stories" -> Stories.ALL.stream().filter(c -> c.name.contains(System.getProperty("fmf.only", ""))).toList();
        case "load" -> Load.ALL.stream().filter(c -> c.name.contains(System.getProperty("fmf.only", ""))).toList();
        case "shoves" -> Stories.SHOVES;
        case "record" -> List.of(new Case("record", 100000, Baseline::record));
        case "compare" -> List.of(new Case("same_as_vanilla_without_a_pulled_cart", 100000, Baseline::compare));
        case "trace" -> List.of(new Case("trace", 20000, t -> batch(t, Cases.traces(), 60, true)));
        default -> List.of(new Case("sweep", 2_000_000, t -> batch(t, Cases.sweep(MODE), 200, false)));
    };

    private static ResourceKey<Consumer<GameTestHelper>> key(String name) {
        return ResourceKey.create(Registries.TEST_FUNCTION, Identifier.fromNamespaceAndPath(ID, name));
    }

    public MinecartGameTests(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(event -> {
            Foreign.register(event);
            event.register(Registries.TEST_FUNCTION, helper -> CASES.forEach(c -> helper.register(key(c.name), c.body)));
        });
        // Forge has no event to add tests, they have to come from a data pack. The list of tests depends on the mode, so the pack is written now.
        try {
            FileUtils.deleteDirectory(PACK.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        for (Case c : CASES) {
            write("pack/data/" + ID + "/test_instance/" + c.name + ".json", """
                    {"type": "minecraft:function", "function": "%s:%s", "environment": "minecraft:default", "dimension": "minecraft:overworld", "structure": "minecraft:empty",
                     "max_ticks": %d, "setup_ticks": 0, "required": true, "rotation": "none", "manual_only": false, "max_attempts": 1, "required_successes": 1, "sky_access": false, "padding": 4}
                    """.formatted(ID, c.name, c.ticks));
        }
        AddPackFindersEvent.BUS.addListener(event -> {
            if (event.getPackType() == PackType.SERVER_DATA) {
                PackLocationInfo info = new PackLocationInfo(ID, Component.literal(ID), PackSource.BUILT_IN, Optional.empty());
                event.addRepositorySource(packs -> packs.accept(new Pack(info, new PathPackResources.PathResourcesSupplier(PACK),
                        new Pack.Metadata(Component.literal(ID), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of()), new PackSelectionConfig(true, Pack.Position.TOP, false))));
            }
        });
    }

    static void write(String name, CharSequence text) {
        try {
            Path file = OUT.resolve(name);
            Files.createDirectories(file.getParent());
            Files.writeString(file, text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Asserts something about every setup once all of them have run. */
    static void check(GameTestHelper t, List<Setup> setups, java.util.function.Predicate<Train> good, String what) {
        Rig rig = new Rig(t.getLevel(), setups, 200);
        whenDone(t, rig, () -> {
            rig.finished.forEach(r -> LOG.info("{} {}", good.test(r) ? "ok  " : "BAD ", r.summary()));
            long bad = rig.finished.stream().filter(good.negate()).count();
            if (bad > 0) {
                t.fail(what + ": wrong in " + bad + " of " + rig.finished.size() + " setups, first: "
                        + rig.finished.stream().filter(good.negate()).findFirst().map(Train::summary).orElse(""));
            }
        });
    }

    /** Runs the rig once per server tick until every train is finished. */
    private static void whenDone(GameTestHelper t, Rig rig, Runnable last) {
        t.startSequence().thenWaitUntil(() -> {
            rig.tick();
            t.assertTrue(rig.done(), "still running");
        }).thenExecute(last).thenSucceed();
    }

    private static void batch(GameTestHelper t, List<Setup> setups, int limit, boolean trace) {
        LOG.info("{} setups", setups.size());
        Rig rig = new Rig(t.getLevel(), setups, limit);
        rig.tracing = trace;
        whenDone(t, rig, () -> {
            try {
                Files.createDirectories(OUT);
                StringBuilder csv = new StringBuilder(Train.HEADER).append('\n');
                for (Train r : rig.finished) {
                    csv.append(r.csv()).append('\n');
                    if (trace) {
                        LOG.info("{}", r.summary());
                        Files.writeString(OUT.resolve("trace-" + r.setup.label().replace(',', '_') + ".tsv"), r.trace);
                    }
                }
                String experimental = Boolean.getBoolean("fmf.experimental") ? "-experimental" : "";
                String probe = "false".equals(System.getProperty("fmf.probe")) ? "-noprobe" : "";
                Files.writeString(OUT.resolve(MODE + experimental + probe + ".csv"), csv);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
