package io.github.ijdmloveri.doublegates.forge;

import io.github.ijdmloveri.doublegates.DoubleGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;

/** Everything that needs Forge: registering and the creative tab. How the gates burn is in {@link ForgeGate}. Forge itself fills Item.BY_BLOCK. */
@Mod(DoubleGates.ID)
public final class DoubleGatesForge {
    public DoubleGatesForge(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(DoubleGatesForge::register);
        BuildCreativeModeTabContentsEvent.BUS.addListener(DoubleGatesForge::showInTab);
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> DoubleGates.createBlocks(ForgeGate::new, helper::register));
        event.register(Registries.ITEM, helper -> DoubleGates.createItems(helper::register));
    }

    private static void showInTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            DoubleGates.sets().forEach(set -> show(event, set));
        }
    }

    /** Fence gate, double fence gate, double farm gate, as in the original. If another mod took the fence gate away, Forge puts them at the end. */
    private static void show(BuildCreativeModeTabContentsEvent event, DoubleGates.Set set) {
        ItemStack last = new ItemStack(set.vanilla());
        for (Block gate : set.gates()) {
            ItemStack stack = new ItemStack(gate);
            event.getEntries().putAfter(last, stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            last = stack;
        }
    }
}
