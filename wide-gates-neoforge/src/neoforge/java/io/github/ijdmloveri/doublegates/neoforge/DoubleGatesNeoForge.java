package io.github.ijdmloveri.doublegates.neoforge;

import io.github.ijdmloveri.doublegates.DoubleGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Everything that needs NeoForge: registering and the creative tab. How the gates burn is in the data map neoforge:flammable, which
 * tools/generate_loader.py writes. NeoForge itself fills Item.BY_BLOCK.
 */
@Mod(DoubleGates.ID)
public final class DoubleGatesNeoForge {
    public DoubleGatesNeoForge(IEventBus modBus) {
        modBus.addListener(DoubleGatesNeoForge::register);
        modBus.addListener(DoubleGatesNeoForge::showInTab);
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> DoubleGates.createBlocks(NeoForgeGate::new, helper::register));
        event.register(Registries.ITEM, helper -> DoubleGates.createItems(helper::register));
    }

    private static void showInTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            DoubleGates.sets().forEach(set -> show(event, set));
        }
    }

    /**
     * Fence gate, double fence gate, double farm gate, as in the original. If another mod took the fence gate away, they go to the end, because
     * insertAfter would stop the game with an error.
     */
    private static void show(BuildCreativeModeTabContentsEvent event, DoubleGates.Set set) {
        ItemStack last = new ItemStack(set.vanilla());
        for (Block gate : set.gates()) {
            ItemStack stack = new ItemStack(gate);
            if (event.getParentEntries().contains(last) && event.getSearchEntries().contains(last)) {
                event.insertAfter(last, stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            } else {
                event.accept(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            }
            last = stack;
        }
    }
}
