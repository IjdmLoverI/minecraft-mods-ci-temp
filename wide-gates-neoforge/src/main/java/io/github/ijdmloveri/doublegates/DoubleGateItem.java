package io.github.ijdmloveri.doublegates;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Places a gate. */
public class DoubleGateItem extends BlockItem {
    public DoubleGateItem(Block block, Properties properties) {
        super(block, properties);
    }

    /**
     * Clears the place of the second half first, as the game does for doors. Fire there, for example, would change when the first half
     * appears next to it, and the first half would take that for the loss of its partner.
     */
    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos other = context.getClickedPos().relative(DoubleGateBlock.toPartner(state));
        BlockState empty = level.isWaterAt(other) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
        level.setBlock(other, empty, Block.UPDATE_ALL_IMMEDIATE | Block.UPDATE_KNOWN_SHAPE);
        return super.placeBlock(context, state);
    }
}
