package io.github.ijdmloveri.doublegates;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/**
 * The blocks and items of Double Gates by DooieTruus, with the names they have there, and poplar, which is new in 26.3. Nothing here knows the
 * mod loader: that part is in the package of the loader. Models, recipes, tags and so on come from tools/generate.py.
 */
public final class DoubleGates {
    public static final String ID = "double_gates";

    /** How easily the gates of a wood that burns catch fire and burn away, as the game has it for its fence gates. */
    public static final int IGNITE_ODDS = 5;
    public static final int BURN_ODDS = 20;

    /** The double gates of one wood, and the fence gate of the game that lends them its properties. */
    public record Set(String wood, Block vanilla, boolean burns, DoubleGateBlock fence, DoubleGateBlock farm) {
        public List<DoubleGateBlock> gates() {
            return List.of(fence, farm);
        }
    }

    private static final List<Set> SETS = new ArrayList<>();

    private DoubleGates() {}

    /** One entry for each wood, there after {@link #createBlocks}. */
    public static List<Set> sets() {
        return List.copyOf(SETS);
    }

    /** Makes a block. A loader that asks the block itself about fire, for example, can hand in one of its own class here. */
    public interface Factory {
        DoubleGateBlock make(Identifier id, WoodType type, boolean burns, BlockBehaviour.Properties properties);
    }

    /** Makes all blocks and hands them over to be registered. Call it once, when the loader wants the blocks. */
    public static void createBlocks(Factory factory, BiConsumer<ResourceKey<Block>, Block> register) {
        add("oak", WoodType.OAK, Blocks.OAK_FENCE_GATE, true, factory, register);
        add("spruce", WoodType.SPRUCE, Blocks.SPRUCE_FENCE_GATE, true, factory, register);
        add("birch", WoodType.BIRCH, Blocks.BIRCH_FENCE_GATE, true, factory, register);
        add("jungle", WoodType.JUNGLE, Blocks.JUNGLE_FENCE_GATE, true, factory, register);
        add("acacia", WoodType.ACACIA, Blocks.ACACIA_FENCE_GATE, true, factory, register);
        add("dark_oak", WoodType.DARK_OAK, Blocks.DARK_OAK_FENCE_GATE, true, factory, register);
        add("pale_oak", WoodType.PALE_OAK, Blocks.PALE_OAK_FENCE_GATE, true, factory, register);
        add("mangrove", WoodType.MANGROVE, Blocks.MANGROVE_FENCE_GATE, true, factory, register);
        add("cherry", WoodType.CHERRY, Blocks.CHERRY_FENCE_GATE, true, factory, register);
        add("poplar", WoodType.POPLAR, Blocks.POPLAR_FENCE_GATE, true, factory, register);
        add("bamboo", WoodType.BAMBOO, Blocks.BAMBOO_FENCE_GATE, true, factory, register);
        add("crimson", WoodType.CRIMSON, Blocks.CRIMSON_FENCE_GATE, false, factory, register);
        add("warped", WoodType.WARPED, Blocks.WARPED_FENCE_GATE, false, factory, register);
    }

    /** Makes the item of every block. Call it once, after {@link #createBlocks}. */
    public static void createItems(BiConsumer<ResourceKey<Item>, DoubleGateItem> register) {
        for (Set set : SETS) {
            for (DoubleGateBlock gate : set.gates()) {
                ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, gate.id());
                Item.Properties properties = new Item.Properties().useBlockDescriptionPrefix().setId(key);
                if (set.burns) {
                    properties.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS);
                }
                register.accept(key, new DoubleGateItem(gate, properties));
            }
        }
    }

    private static void add(String wood, WoodType type, Block vanilla, boolean burns, Factory factory, BiConsumer<ResourceKey<Block>, Block> register) {
        SETS.add(new Set(wood, vanilla, burns, block(wood + "_double_fence_gate", type, vanilla, burns, factory, register),
                block(wood + "_double_farm_gate", type, vanilla, burns, factory, register)));
    }

    private static DoubleGateBlock block(String name, WoodType type, Block vanilla, boolean burns, Factory factory,
            BiConsumer<ResourceKey<Block>, Block> register) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ID, name));
        // As the gate of the game, but a piston breaks it: it cannot move only one half. The sound is named because Forge does not copy it.
        DoubleGateBlock block = factory.make(key.identifier(), type, burns,
                BlockBehaviour.Properties.ofLegacyCopy(vanilla).sound(type.soundType()).pushReaction(PushReaction.POPPED).setId(key));
        register.accept(key, block);
        return block;
    }
}
