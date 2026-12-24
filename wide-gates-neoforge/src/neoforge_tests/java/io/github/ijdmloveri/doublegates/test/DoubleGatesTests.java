package io.github.ijdmloveri.doublegates.test;

import io.github.ijdmloveri.doublegates.DoubleGates;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers the shared tests, with the same names, limits and distances as the Fabric API does. */
@Mod(DoubleGatesTests.ID)
public final class DoubleGatesTests {
    static final String ID = DoubleGates.ID + "_tests";
    /** Tests that are only about NeoForge are in the last one. */
    private static final List<Class<?>> CLASSES = List.of(PlacingTests.class, BreakingTests.class, OpeningTests.class, WorldTests.class,
            OldWorldTests.class, DataTests.class, LoaderTests.class);

    private final Map<ResourceKey<Consumer<GameTestHelper>>, Method> tests = new LinkedHashMap<>();

    public DoubleGatesTests(IEventBus modBus) {
        for (Class<?> type : CLASSES) {
            for (Method method : type.getDeclaredMethods()) {
                if (method.isAnnotationPresent(GameTest.class)) {
                    String name = (type.getSimpleName() + "_" + method.getName()).replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
                    tests.put(ResourceKey.create(Registries.TEST_FUNCTION, Identifier.fromNamespaceAndPath(ID, name)), method);
                }
            }
        }
        modBus.addListener(RegisterEvent.class, event -> event.register(Registries.TEST_FUNCTION,
                helper -> tests.forEach((key, method) -> helper.register(key, t -> run(method, t)))));
        modBus.addListener(RegisterGameTestsEvent.class, this::instances);
    }

    private void instances(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(Identifier.fromNamespaceAndPath(ID, "default"));
        tests.forEach((key, method) -> {
            GameTest test = method.getAnnotation(GameTest.class);
            event.registerTest(key.identifier(), new FunctionGameTestInstance(key, new TestData<>(env, Level.OVERWORLD,
                    Identifier.fromNamespaceAndPath(ID, "empty"), test.maxTicks(), 0, true, Rotation.NONE, false, 1, 1, false, test.padding())));
        });
    }

    private static void run(Method method, GameTestHelper t) {
        try {
            method.invoke(method.getDeclaringClass().getConstructor().newInstance(), t);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException cause) {
                throw cause;
            }
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
