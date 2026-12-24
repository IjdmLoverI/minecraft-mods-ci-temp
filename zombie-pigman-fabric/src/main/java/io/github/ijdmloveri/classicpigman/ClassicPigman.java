package io.github.ijdmloveri.classicpigman;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.levelgen.Heightmap;

/** Adds the old Zombie Pigman as a new mob. Piglins and zombified piglins are not touched. */
public final class ClassicPigman implements ModInitializer {
    public static final String ID = "classicpigman";

    private static final ResourceKey<EntityType<?>> ZOMBIE_PIGMAN_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("zombie_pigman"));
    public static final EntityType<ZombiePigman> ZOMBIE_PIGMAN = Registry.register(BuiltInRegistries.ENTITY_TYPE, ZOMBIE_PIGMAN_KEY,
            FabricEntityType.Builder.<ZombiePigman>createMob(ZombiePigman::new, MobCategory.MONSTER, mob -> mob
                            .defaultAttributes(ZombiePigman::createAttributes)
                            .spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ZombiePigman::checkSpawnRules))
                    .fireImmune()
                    .sized(0.6F, 1.95F)
                    .eyeHeight(1.74F)
                    .ridingOffset(-0.7F)
                    .clientTrackingRange(8)
                    .notInPeaceful()
                    .build(ZOMBIE_PIGMAN_KEY));

    private static final ResourceKey<Item> SPAWN_EGG_KEY = ResourceKey.create(Registries.ITEM, id("zombie_pigman_spawn_egg"));
    public static final Item SPAWN_EGG = Registry.register(BuiltInRegistries.ITEM, SPAWN_EGG_KEY,
            new SpawnEggItem(new Item.Properties().spawnEgg(ZOMBIE_PIGMAN).setId(SPAWN_EGG_KEY)));

    @Override
    public void onInitialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
                .register(output -> output.insertAfter(Items.ZOMBIFIED_PIGLIN_SPAWN_EGG, SPAWN_EGG));
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(PigmanSpawnData.ID, new PigmanSpawnData.Loader());
        ServerLevelEvents.LOAD.register((server, level) -> addSpawners(level));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    /** The game ticks them with its own custom spawners, for phantoms and patrols, and so under the same rules. */
    static void addSpawners(ServerLevel level) {
        List<CustomSpawner> spawners = new ArrayList<>(level.customSpawners);
        if (spawners.stream().noneMatch(PigmanSpawner.class::isInstance)) {
            spawners.add(new PigmanSpawner());
            spawners.add(new PortalPigmanSpawner());
            level.customSpawners = List.copyOf(spawners);
        }
    }
}
