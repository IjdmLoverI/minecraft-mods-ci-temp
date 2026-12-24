package io.github.ijdmloveri.doublegates.neoforge;

import io.github.ijdmloveri.doublegates.DoubleGateBlock;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.neoforged.neoforge.common.util.BlockRelocability;

/** Tells mods that move blocks to take both halves or none, as NeoForge does for the doors of the game. */
final class NeoForgeGate extends DoubleGateBlock {
    NeoForgeGate(Identifier id, WoodType type, boolean burns, BlockBehaviour.Properties properties) {
        super(id, type, properties);
    }

    @Override
    public BlockRelocability getRelocability(LevelReader level, BlockPos pos, BlockState state) {
        BlockRelocability usual = super.getRelocability(level, pos, state);
        Direction side = toPartner(state);
        BlockPos other = pos.relative(side);
        BlockState partner = level.getBlockState(other);
        if (usual == BlockRelocability.No.INSTANCE || !partner.is(this) || toPartner(partner) != side.getOpposite()) {
            return usual;
        }
        return new BlockRelocability.Multiblock(Set.of(pos.immutable(), other));
    }
}
