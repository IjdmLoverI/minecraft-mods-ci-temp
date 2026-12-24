package io.github.ijdmloveri.classicpigman;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.level.ModifyCustomSpawnersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Adds the old Zombie Pigman as a new mob. Piglins and zombified piglins are not touched. */
@Mod(ClassicPigman.ID)
public final class ClassicPigman {
    public static final String ID = "classicpigman";

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);

    public static final DeferredHolder<EntityType<?>, EntityType<ZombiePigman>> ZOMBIE_PIGMAN = ENTITIES.register(
            "zombie_pigman",
            name -> EntityType.Builder.<ZombiePigman>of(ZombiePigman::new, MobCategory.MONSTER)
                    .fireImmune()
                    .sized(0.6F, 1.95F)
                    .eyeHeight(1.74F)
                    .ridingOffset(-0.7F)
                    .clientTrackingRange(8)
                    .notInPeaceful()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, name)));

    public static final DeferredItem<SpawnEggItem> SPAWN_EGG = ITEMS.registerItem(
            "zombie_pigman_spawn_egg", SpawnEggItem::new, () -> new Item.Properties().spawnEgg(ZOMBIE_PIGMAN.get()));

    public ClassicPigman(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(ClassicPigman::attributes);
        modBus.addListener(ClassicPigman::spawnPlacement);
        modBus.addListener(ClassicPigman::creativeTab);
        modBus.addListener(ClassicPigman::dataMaps);
        NeoForge.EVENT_BUS.addListener(ClassicPigman::spawners);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(ZOMBIE_PIGMAN.get(), ZombiePigman.createAttributes().build());
    }

    private static void spawnPlacement(RegisterSpawnPlacementsEvent event) {
        event.register(ZOMBIE_PIGMAN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ZombiePigman::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.insertAfter(Items.ZOMBIFIED_PIGLIN_SPAWN_EGG.getDefaultInstance(), SPAWN_EGG.toStack(),
                    CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }

    private static void dataMaps(RegisterDataMapTypesEvent event) {
        event.register(PigmanSpawns.BIOMES);
        event.register(PigmanSpawns.STRUCTURES);
    }

    private static void spawners(ModifyCustomSpawnersEvent event) {
        event.addCustomSpawner(new PigmanSpawner());
        event.addCustomSpawner(new PortalPigmanSpawner());
    }
}
