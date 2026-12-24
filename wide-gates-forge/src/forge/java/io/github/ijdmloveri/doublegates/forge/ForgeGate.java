package io.github.ijdmloveri.doublegates.forge;

import io.github.ijdmloveri.doublegates.DoubleGateBlock;
import io.github.ijdmloveri.doublegates.DoubleGates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;

/** Forge asks the block how it burns. */
final class ForgeGate extends DoubleGateBlock {
    private final boolean burns;

    ForgeGate(Identifier id, WoodType type, boolean burns, BlockBehaviour.Properties properties) {
        super(id, type, properties);
        this.burns = burns;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return burns ? DoubleGates.IGNITE_ODDS : 0;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return burns ? DoubleGates.BURN_ODDS : 0;
    }
}
