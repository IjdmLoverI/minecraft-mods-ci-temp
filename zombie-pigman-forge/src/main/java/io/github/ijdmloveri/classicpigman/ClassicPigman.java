package io.github.ijdmloveri.classicpigman;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Adds the old Zombie Pigman as a new mob. Piglins and zombified piglins are not touched. */
@Mod(ClassicPigman.ID)
public final class ClassicPigman {
    public static final String ID = "classicpigman";

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);

    public static final RegistryObject<EntityType<ZombiePigman>> ZOMBIE_PIGMAN = ENTITIES.register(
            "zombie_pigman",
            () -> EntityType.Builder.<ZombiePigman>of(ZombiePigman::new, MobCategory.MONSTER)
                    .fireImmune()
                    .sized(0.6F, 1.95F)
                    .eyeHeight(1.74F)
                    .ridingOffset(-0.7F)
                    .clientTrackingRange(8)
                    .notInPeaceful()
                    .build(ENTITIES.key("zombie_pigman")));

    public static final RegistryObject<SpawnEggItem> SPAWN_EGG = ITEMS.register(
            "zombie_pigman_spawn_egg",
            () -> new SpawnEggItem(new Item.Properties().spawnEgg(ZOMBIE_PIGMAN.get()).setId(ITEMS.key("zombie_pigman_spawn_egg"))));

    public ClassicPigman(FMLJavaModLoadingContext context) {
        ENTITIES.register(context.getModBusGroup());
        ITEMS.register(context.getModBusGroup());
        EntityAttributeCreationEvent.BUS.addListener(ClassicPigman::attributes);
        SpawnPlacementRegisterEvent.BUS.addListener(ClassicPigman::spawnPlacement);
        BuildCreativeModeTabContentsEvent.BUS.addListener(ClassicPigman::creativeTab);
        AddReloadListenerEvent.BUS.addListener(ClassicPigman::spawnData);
        LevelEvent.Load.BUS.addListener(ClassicPigman::spawners);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(ZOMBIE_PIGMAN.get(), ZombiePigman.createAttributes().build());
    }

    private static void spawnPlacement(SpawnPlacementRegisterEvent event) {
        event.register(ZOMBIE_PIGMAN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ZombiePigman::checkSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.getEntries().putAfter(Items.ZOMBIFIED_PIGLIN_SPAWN_EGG.getDefaultInstance(), SPAWN_EGG.get().getDefaultInstance(),
                    CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }

    private static void spawnData(AddReloadListenerEvent event) {
        event.addListener(new PigmanSpawnData.Loader(event.getServerResources(), event.getRegistries()));
    }

    private static void spawners(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            addSpawners(level);
        }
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
