package io.github.ijdmloveri.doublegates.fabric;

import io.github.ijdmloveri.doublegates.DoubleGateBlock;
import io.github.ijdmloveri.doublegates.DoubleGates;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/** Everything that needs Fabric: registering, fire and the creative tab. */
public final class DoubleGatesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        DoubleGates.createBlocks((id, type, burns, properties) -> new DoubleGateBlock(id, type, properties),
                (key, block) -> Registry.register(BuiltInRegistries.BLOCK, key, block));
        DoubleGates.createItems((key, item) -> Registry.register(BuiltInRegistries.ITEM, key, item).registerBlocks(Item.BY_BLOCK, item));

        DoubleGates.sets().stream().filter(DoubleGates.Set::burns).flatMap(set -> set.gates().stream())
                .forEach(gate -> FlammableBlockRegistry.getDefaultInstance().add(gate, DoubleGates.IGNITE_ODDS, DoubleGates.BURN_ODDS));

        // Fence gate, double fence gate, double farm gate, as in the original.
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS)
                .register(output -> DoubleGates.sets().forEach(set -> output.insertAfter(set.vanilla(), set.fence(), set.farm())));
    }
}
