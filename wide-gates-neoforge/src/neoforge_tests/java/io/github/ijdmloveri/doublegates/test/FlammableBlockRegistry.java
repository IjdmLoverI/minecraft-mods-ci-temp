package io.github.ijdmloveri.doublegates.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;

/** Stands in for the class of the Fabric API. The numbers are what the fire of the game asks NeoForge for. */
final class FlammableBlockRegistry {
    /** Named as in the Fabric API: burn is the chance to catch fire, spread the chance to burn away. */
    record Entry(int getBurnOdds, int getSpreadOdds) {}

    private static final FlammableBlockRegistry INSTANCE = new FlammableBlockRegistry();

    private FlammableBlockRegistry() {}

    static FlammableBlockRegistry getDefaultInstance() {
        return INSTANCE;
    }

    Entry get(Block block) {
        var state = block.defaultBlockState();
        return new Entry(state.getFireSpreadSpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP),
                state.getFlammability(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP));
    }
}
