package io.github.ijdmloveri.doublegates.test;

import com.mojang.serialization.Dynamic;
import io.github.ijdmloveri.doublegates.DoubleGateBlock;
import io.github.ijdmloveri.doublegates.DoubleGates;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * What a world of the original mod has saved. Names and values are written down here as they are in its class DoubleFenceGateBlock, on purpose not
 * taken from our block. Everything goes through the data fixers of the game, from the first and the last version that the original ran on.
 */
public final class OldWorldTests {
    private static final int[] VERSIONS = {4325, 4671}; // 1.21.5 and 1.21.11
    private static final List<String> WOODS = List.of("acacia", "bamboo", "birch", "cherry", "crimson", "dark_oak", "jungle", "mangrove", "oak", "pale_oak",
            "spruce", "warped");
    private static final List<String> KINDS = List.of("double_farm_gate", "double_fence_gate");
    private static final Map<String, List<String>> PROPERTIES = new TreeMap<>(Map.of(
            "facing", List.of("north", "south", "west", "east"),
            "in_wall", List.of("true", "false"),
            "open", List.of("true", "false"),
            "open_state", List.of("closed", "outwards", "inwards"),
            "part", List.of("left", "right"),
            "powered", List.of("true", "false")));

    private static CompoundTag state(String name, Map<String, String> values) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        CompoundTag properties = new CompoundTag();
        values.forEach(properties::putString);
        tag.put("Properties", properties);
        return tag;
    }

    /** All combinations of the values. */
    private static List<Map<String, String>> combinations() {
        List<Map<String, String>> all = new ArrayList<>(List.of(new TreeMap<>()));
        PROPERTIES.forEach((name, values) -> {
            List<Map<String, String>> next = new ArrayList<>();
            for (Map<String, String> before : all) {
                for (String value : values) {
                    Map<String, String> with = new TreeMap<>(before);
                    with.put(name, value);
                    next.add(with);
                }
            }
            all.clear();
            all.addAll(next);
        });
        return all;
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static void same(Rig rig, BlockState state, String name, Map<String, String> values) {
        rig.ok(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(name), name + " became " + state);
        Map<String, String> found = new TreeMap<>();
        state.getProperties().forEach(property -> found.put(property.getName(), value(state, property)));
        rig.ok(found.equals(values), name + values + " became " + found);
    }

    /** Every state of all 24 blocks, one by one and as the palette of a saved chunk. */
    @GameTest(maxTicks = 200, padding = 6)
    public void old_states(GameTestHelper t) {
        Rig rig = new Rig(t);
        HolderLookup<Block> blocks = rig.level.registryAccess().lookupOrThrow(Registries.BLOCK);
        List<Map<String, String>> combinations = combinations();
        rig.ok(combinations.size() == 192, "combinations: " + combinations.size());
        for (int version : VERSIONS) {
            for (String wood : WOODS) {
                for (String kind : KINDS) {
                    String name = "double_gates:" + wood + "_" + kind;
                    ListTag palette = new ListTag();
                    for (Map<String, String> values : combinations) {
                        CompoundTag old = state(name, values);
                        palette.add(old.copy());
                        CompoundTag now = (CompoundTag) DataFixers.getDataFixer().update(References.BLOCK_STATE, new Dynamic<>(NbtOps.INSTANCE, old), version,
                                net.minecraft.SharedConstants.getCurrentVersion().dataVersion().version()).getValue();
                        same(rig, NbtUtils.readBlockState(blocks, now), name, values);
                    }
                    CompoundTag states = new CompoundTag();
                    states.put("palette", palette);
                    CompoundTag section = new CompoundTag();
                    section.putByte("Y", (byte) 0);
                    section.put("block_states", states);
                    ListTag sections = new ListTag();
                    sections.add(section);
                    CompoundTag chunk = new CompoundTag();
                    chunk.putInt("DataVersion", version);
                    chunk.putString("Status", "minecraft:full");
                    chunk.put("sections", sections);
                    CompoundTag now = DataFixTypes.CHUNK.updateToCurrentVersion(DataFixers.getDataFixer(), chunk, version);
                    ListTag fixed = now.getListOrEmpty("sections").getCompoundOrEmpty(0).getCompoundOrEmpty("block_states").getListOrEmpty("palette");
                    rig.ok(fixed.size() == combinations.size(), name + ": the palette of a chunk has " + fixed.size() + " states");
                    for (int i = 0; i < fixed.size(); i++) {
                        same(rig, NbtUtils.readBlockState(blocks, fixed.getCompoundOrEmpty(i)), name, combinations.get(i));
                    }
                }
            }
        }
        t.succeed();
    }

    /** Whole gates in a structure file of the old version: both halves stay, look the same, work, and come apart into one old item. */
    @GameTest(maxTicks = 200, padding = 6)
    public void old_structures(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (int version : VERSIONS) {
            for (String kind : KINDS) {
                for (String wood : WOODS) {
                    String name = "double_gates:" + wood + "_" + kind;
                    for (String facing : PROPERTIES.get("facing")) {
                        for (String open : PROPERTIES.get("open_state")) {
                            Map<String, String> left = new TreeMap<>(Map.of("facing", facing, "in_wall", "false", "open", String.valueOf(!open.equals("closed")),
                                    "open_state", open, "part", "left", "powered", "false"));
                            Map<String, String> right = new TreeMap<>(left);
                            right.put("part", "right");
                            var to = net.minecraft.core.Direction.byName(facing).getClockWise();
                            BlockPos first = new BlockPos(1, 0, 1);
                            BlockPos second = first.relative(to);

                            CompoundTag structure = new CompoundTag();
                            structure.putInt("DataVersion", version);
                            structure.put("size", numbers(new BlockPos(3, 1, 3)));
                            structure.put("entities", new ListTag());
                            ListTag palette = new ListTag();
                            palette.add(state(name, left));
                            palette.add(state(name, right));
                            structure.put("palette", palette);
                            ListTag list = new ListTag();
                            list.add(block(first, 0));
                            list.add(block(second, 1));
                            structure.put("blocks", list);

                            rig.clear();
                            StructureTemplate template = new StructureTemplate();
                            template.load(rig.level.registryAccess().lookupOrThrow(Registries.BLOCK),
                                    DataFixTypes.STRUCTURE.updateToCurrentVersion(DataFixers.getDataFixer(), structure, version));
                            BlockPos at = new BlockPos(2, 1, 2);
                            template.placeInWorld(rig.level, t.absolutePos(at), t.absolutePos(at), new StructurePlaceSettings(), rig.level.getRandom(), Block.UPDATE_ALL);
                            same(rig, rig.at(at.offset(first)), name, left);
                            same(rig, rig.at(at.offset(second)), name, right);
                            // a change next to it makes both halves look around
                            rig.set(at.offset(first).relative(to.getOpposite()), Blocks.STONE);
                            rig.set(at.offset(second).relative(to), Blocks.STONE);
                            rig.whole(at.offset(first));
                            same(rig, rig.at(at.offset(first)), name, left);
                            rig.use(at.offset(second), net.minecraft.core.Direction.NORTH);
                            rig.open(at.offset(first), open.equals("closed"), "after a click");
                            rig.level.removeBlock(t.absolutePos(at.offset(first)), false);
                            rig.gone(rig.level.registryAccess().lookupOrThrow(Registries.BLOCK).getOrThrow(net.minecraft.resources.ResourceKey.create(Registries.BLOCK,
                                    net.minecraft.resources.Identifier.parse(name))).value(), 1, "old " + name);
                        }
                    }
                }
            }
        }
        t.succeed();
    }

    /** Redstone and wind charges in the original changed open_state but not "open", and wind charges only one half. Our gate puts that right. */
    @GameTest(maxTicks = 100, padding = 6)
    public void old_states_that_do_not_fit(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (boolean poweredByRedstone : new boolean[] {false, true}) {
            rig.clear();
            BlockState left = Rig.OAK.defaultBlockState().setValue(DoubleGateBlock.OPEN_STATE, DoubleGateBlock.OpenState.OUTWARDS)
                    .setValue(net.minecraft.world.level.block.FenceGateBlock.POWERED, poweredByRedstone);
            BlockState right = left.setValue(DoubleGateBlock.PART, DoubleGateBlock.Part.RIGHT);
            int quietly = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            rig.level.setBlock(t.absolutePos(Rig.MIDDLE), left, quietly);
            rig.level.setBlock(t.absolutePos(Rig.MIDDLE.east()), poweredByRedstone ? right : right.setValue(DoubleGateBlock.OPEN_STATE, DoubleGateBlock.OpenState.CLOSED), quietly);
            rig.ok(rig.at(Rig.MIDDLE).getCollisionShape(rig.level, t.absolutePos(Rig.MIDDLE)).isEmpty(), "an open gate blocks the way");
            if (poweredByRedstone) {
                rig.set(Rig.MIDDLE.east(2), Blocks.STONE);
                rig.set(Rig.MIDDLE.west(), Blocks.REDSTONE_BLOCK);
                rig.open(Rig.MIDDLE, true, "with power");
                rig.set(Rig.MIDDLE.west(), Blocks.AIR);
            } else {
                rig.use(Rig.MIDDLE, net.minecraft.core.Direction.NORTH);
            }
            rig.open(Rig.MIDDLE, false, "afterwards");
            rig.items(Rig.OAK, 0, "afterwards");
        }
        t.succeed();
    }

    @GameTest(maxTicks = 100, padding = 6)
    public void old_items(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (int version : VERSIONS) {
            for (String wood : WOODS) {
                for (String kind : KINDS) {
                    CompoundTag old = new CompoundTag();
                    old.putString("id", "double_gates:" + wood + "_" + kind);
                    old.putInt("count", 7);
                    Tag now = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<Tag>(NbtOps.INSTANCE, old), version,
                            net.minecraft.SharedConstants.getCurrentVersion().dataVersion().version()).getValue();
                    ItemStack stack = ItemStack.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, rig.level.registryAccess()), now).getOrThrow();
                    rig.ok(stack.getCount() == 7 && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("double_gates:" + wood + "_" + kind),
                            old + " became " + stack);
                }
            }
        }
        rig.ok(DoubleGates.sets().stream().map(DoubleGates.Set::wood).filter(wood -> !WOODS.contains(wood)).toList().equals(List.of("poplar")),
                "more than poplar is new");
        t.succeed();
    }

    private static CompoundTag block(BlockPos pos, int state) {
        CompoundTag tag = new CompoundTag();
        tag.put("pos", numbers(pos));
        tag.putInt("state", state);
        return tag;
    }

    private static ListTag numbers(BlockPos pos) {
        ListTag list = new ListTag();
        for (int n : new int[] {pos.getX(), pos.getY(), pos.getZ()}) {
            list.add(IntTag.valueOf(n));
        }
        return list;
    }
}
