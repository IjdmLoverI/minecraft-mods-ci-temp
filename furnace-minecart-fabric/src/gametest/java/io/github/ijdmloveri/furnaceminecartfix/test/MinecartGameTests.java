package io.github.ijdmloveri.furnaceminecartfix.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistrySetupCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** ./gradlew runGameTestServer [-Pmode=tests|trace|sweep] [-Pexperimental=true] [-Pprobe=false]. No window opens. */
public final class MinecartGameTests implements ModInitializer {
    static final String ID = "furnaceminecartfix_tests";
    static final Logger LOG = LoggerFactory.getLogger("minecarts");
    private static final String MODE = System.getProperty("fmf.mode", "tests");
    private static final Path OUT = Path.of(System.getProperty("fmf.out", "."));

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

    @Override
    public void onInitialize() {
        Foreign.register();
        CASES.forEach(c -> Registry.register(BuiltInRegistries.TEST_FUNCTION, key(c.name), c.body));
        // The list of tests is only known now, so they cannot be methods with @GameTest.
        DynamicRegistrySetupCallback.EVENT.register(registries -> registries.getOptional(Registries.TEST_INSTANCE)
                .ifPresent(tests -> registries.getOptional(Registries.TEST_ENVIRONMENT).ifPresent(environments -> tests(tests, environments))));
    }

    private static void tests(Registry<GameTestInstance> tests, Registry<TestEnvironmentDefinition<?>> environments) {
        Holder<TestEnvironmentDefinition<?>> env = Registry.registerForHolder(environments, Identifier.fromNamespaceAndPath(ID, "default"),
                new TestEnvironmentDefinition.AllOf(List.of()));
        for (Case c : CASES) {
            Registry.register(tests, Identifier.fromNamespaceAndPath(ID, c.name), new FunctionGameTestInstance(key(c.name),
                    new TestData<>(env, Level.OVERWORLD, Identifier.withDefaultNamespace("empty"), c.ticks, 0, true, Rotation.NONE, false, 1, 1, false, 4)));
        }
    }

    static void write(String name, CharSequence text) {
        try {
            Files.createDirectories(OUT);
            Files.writeString(OUT.resolve(name), text);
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
