package io.github.ijdmloveri.doublegates.test;

import static io.github.ijdmloveri.doublegates.test.Rig.MIDDLE;
import static io.github.ijdmloveri.doublegates.test.Rig.OAK;
import static io.github.ijdmloveri.doublegates.test.Rig.SIDES;

import io.github.ijdmloveri.doublegates.DoubleGateBlock;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/** The gate and what stands, flows, walks or is copied around it. */
public final class WorldTests {
    private static final List<Block> NEIGHBOURS = List.of(Blocks.OAK_FENCE, Blocks.CRIMSON_FENCE, Blocks.NETHER_BRICK_FENCE, Blocks.COBBLESTONE_WALL,
            Blocks.GLASS_PANE, Blocks.IRON_BARS, Blocks.OAK_FENCE_GATE, Blocks.STONE);

    /** Every neighbour looks as it does next to a gate of the game, at both ends, in front and behind, for a closed and an open gate. */
    @GameTest(maxTicks = 100, padding = 6)
    public void neighbours_connect_as_to_a_vanilla_gate(GameTestHelper t) {
        Rig rig = new Rig(t);
        boolean connected = false;
        for (Direction facing : SIDES) {
            for (Block block : NEIGHBOURS) {
                for (boolean open : new boolean[] {false, true}) {
                    for (Direction side : SIDES) {
                        for (int half = 0; half < 2; half++) {
                            rig.clear();
                            BlockPos other = rig.gate(MIDDLE, facing, open);
                            BlockPos from = half == 0 ? MIDDLE : other;
                            BlockPos next = from.relative(side);
                            if (next.equals(half == 0 ? other : MIDDLE)) {
                                continue;
                            }
                            rig.command("setblock %s " + BuiltInRegistries.BLOCK.getKey(block), next);
                            BlockState atOurs = rig.at(next);
                            rig.whole(MIDDLE);

                            rig.clear();
                            rig.set(from, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, facing).setValue(FenceGateBlock.OPEN, open));
                            rig.command("setblock %s " + BuiltInRegistries.BLOCK.getKey(block), next);
                            rig.ok(atOurs == rig.at(next), "next to ours " + atOurs + ", next to the vanilla gate " + rig.at(next));
                            connected |= block == Blocks.OAK_FENCE && atOurs.getValue(FenceBlock.PROPERTY_BY_DIRECTION.get(side.getOpposite()));
                        }
                    }
                }
            }
        }
        rig.ok(connected, "no fence connects at all");
        t.succeed();
    }

    /** A wall at either end lowers both halves, also when the gate is open. It goes up when the last wall is gone. */
    @GameTest(maxTicks = 100, padding = 6)
    public void walls_lower_the_whole_gate(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (Direction facing : SIDES) {
            for (boolean open : new boolean[] {false, true}) {
                rig.clear();
                Direction right = facing.getClockWise();
                BlockPos other = rig.gate(MIDDLE, facing, open);
                BlockPos first = MIDDLE.relative(right, -1);
                BlockPos second = other.relative(right);
                lowered(rig, false, "without walls");
                for (BlockPos end : List.of(first, second)) {
                    BlockPos opposite = end.equals(first) ? second : first;
                    rig.set(end, Blocks.COBBLESTONE_WALL);
                    lowered(rig, true, "one wall");
                    rig.set(opposite, Blocks.COBBLESTONE_WALL);
                    lowered(rig, true, "two walls");
                    rig.set(end, Blocks.AIR);
                    lowered(rig, true, "one of two walls removed");
                    rig.set(opposite, Blocks.OAK_FENCE);
                    lowered(rig, false, "the last wall replaced by a fence");
                    rig.set(opposite, Blocks.AIR);
                }
                rig.set(MIDDLE.relative(facing), Blocks.COBBLESTONE_WALL);
                rig.set(other.relative(facing, -1), Blocks.COBBLESTONE_WALL);
                rig.set(MIDDLE.above(), Blocks.COBBLESTONE_WALL);
                lowered(rig, false, "walls in front, behind and above");
            }
        }
        // set half by half next to a wall that is there already
        for (int end : new int[] {-1, 2}) {
            for (int start = 0; start < 2; start++) {
                rig.clear();
                rig.set(MIDDLE.east(end), Blocks.COBBLESTONE_WALL);
                rig.command("setblock %s double_gates:oak_double_fence_gate[part=" + (start == 0 ? "left" : "right") + "]", MIDDLE.east(start));
                rig.command("setblock %s double_gates:oak_double_fence_gate[part=" + (start == 0 ? "right" : "left") + "]", MIDDLE.east(1 - start));
                lowered(rig, true, "set by commands next to a wall");
            }
        }
        t.succeed();
    }

    private static void lowered(Rig rig, boolean expected, String when) {
        rig.ok(rig.whole(MIDDLE).getValue(FenceGateBlock.IN_WALL) == expected, (expected ? "not lowered: " : "lowered: ") + when);
    }

    /** Copied with a structure block, turned and mirrored in every way: the right halves stay at the right ends. */
    @GameTest(maxTicks = 100, padding = 6)
    public void rotated_and_mirrored(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (Direction facing : List.of(Direction.NORTH, Direction.SOUTH)) {
            for (DoubleGateBlock.OpenState open : DoubleGateBlock.OpenState.values()) {
                for (Block end : List.of(Blocks.OAK_FENCE, Blocks.COBBLESTONE_WALL)) {
                    for (Rotation rotation : Rotation.values()) {
                        for (Mirror mirror : Mirror.values()) {
                            for (boolean known : new boolean[] {false, true}) {
                                rig.clear();
                                String what = facing + " " + end + " " + rotation + " " + mirror;
                                BlockPos from = new BlockPos(0, 1, 0);
                                rig.set(from, end);
                                rig.set(from.east(3), Blocks.GOLD_BLOCK);
                                rig.gate(facing == Direction.NORTH ? from.east() : from.east(2), facing, open != DoubleGateBlock.OpenState.CLOSED);
                                if (open == DoubleGateBlock.OpenState.INWARDS) {
                                    rig.set(from.east(), rig.at(from.east()).setValue(DoubleGateBlock.OPEN_STATE, open));
                                }
                                rig.set(from.above(), Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, facing));
                                StructureTemplate template = new StructureTemplate();
                                template.fillFromWorld(rig.level, t.absolutePos(from), new Vec3i(4, 2, 1), false, List.of());
                                rig.clear();
                                BlockPos to = t.absolutePos(new BlockPos(3, 1, 3));
                                template.placeInWorld(rig.level, to, to, new StructurePlaceSettings().setRotation(rotation).setMirror(mirror).setKnownShape(known),
                                        rig.level.getRandom(), Block.UPDATE_CLIENTS);
                                BlockPos gold = BlockPos.betweenClosedStream(new BlockPos(-1, 1, -1), new BlockPos(8, 1, 8))
                                        .filter(p -> rig.at(p).is(Blocks.GOLD_BLOCK)).findFirst().orElseThrow().immutable();
                                rig.ok(rig.halves() == 2, rig.halves() + " halves: " + what);
                                Direction along = SIDES.stream().filter(d -> rig.at(gold.relative(d)).is(OAK)).findFirst().orElseThrow();
                                BlockState state = rig.whole(gold.relative(along));
                                rig.ok(DoubleGateBlock.toPartner(state) == along, "the halves changed places: " + what);
                                rig.ok(state.getValue(DoubleGateBlock.OPEN_STATE) == open, "opened or closed: " + what);
                                rig.ok(state.getValue(FenceGateBlock.IN_WALL) == (end == Blocks.COBBLESTONE_WALL), "in_wall: " + what);
                                rig.ok(state.getValue(FenceGateBlock.FACING) == rig.at(gold.relative(along, 3).above()).getValue(FenceGateBlock.FACING),
                                        "not turned like the vanilla gate: " + what);
                                rig.items(OAK, 0, what);
                            }
                        }
                    }
                }
            }
        }
        t.succeed();
    }

    @GameTest(maxTicks = 100, padding = 6)
    public void structure_with_one_half(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (int half = 0; half < 2; half++) {
            rig.clear();
            rig.gate(MIDDLE, Direction.NORTH, false);
            StructureTemplate template = new StructureTemplate();
            template.fillFromWorld(rig.level, t.absolutePos(MIDDLE.east(half)), new Vec3i(1, 1, 1), false, List.of());
            rig.clear();
            BlockPos to = t.absolutePos(MIDDLE);
            template.placeInWorld(rig.level, to, to, new StructurePlaceSettings(), rig.level.getRandom(), Block.UPDATE_CLIENTS);
            rig.gone(OAK, 0, "structure with half " + half);
        }
        t.succeed();
    }

    @GameTest(maxTicks = 100, padding = 6)
    public void cloned_and_moved(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (String mode : List.of("normal", "move")) {
            rig.clear();
            BlockPos other = rig.gate(MIDDLE, Direction.NORTH, true);
            rig.command("clone %s %s %s replace " + mode, MIDDLE, other, MIDDLE.south(2));
            rig.open(MIDDLE.south(2), true, "the copy");
            rig.ok(rig.halves() == (mode.equals("move") ? 2 : 4), mode + " halves: " + rig.halves());
            rig.items(OAK, 0, "clone " + mode);
        }
        t.succeed();
    }

    /** A trough with water in front of the gate. As with two gates of the game, nothing gets through, not even when they are open. */
    @GameTest(maxTicks = 2000, padding = 6)
    public void water_stops_at_the_gate(GameTestHelper t) {
        Rig rig = new Rig(t);
        var steps = t.startSequence();
        for (boolean open : new boolean[] {false, true}) {
            for (boolean ours : new boolean[] {false, true}) {
                steps.thenExecute(() -> {
                    rig.clear();
                    for (int z = 1; z <= 5; z++) {
                        rig.set(new BlockPos(2, 1, z), Blocks.STONE);
                        rig.set(new BlockPos(5, 1, z), Blocks.STONE);
                    }
                    for (int x = 2; x <= 5; x++) {
                        rig.set(new BlockPos(x, 1, 0), Blocks.STONE);
                    }
                    if (ours) {
                        rig.gate(MIDDLE, Direction.NORTH, open);
                    } else {
                        rig.set(MIDDLE, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN, open));
                        rig.set(MIDDLE.east(), Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN, open));
                    }
                    rig.set(MIDDLE.north(2), Blocks.WATER);
                }).thenWaitUntil(() -> {
                    for (int x = 0; x < 2; x++) {
                        rig.ok(rig.at(MIDDLE.offset(x, 0, -1)).getFluidState().isSourceOfType(Fluids.WATER) || !rig.at(MIDDLE.offset(x, 0, -1)).getFluidState().isEmpty(),
                                "no water in front of the gate");
                    }
                }).thenExecuteAfter(40, () -> {
                    for (int x = 0; x < 2; x++) {
                        rig.ok(rig.at(MIDDLE.offset(x, 0, 1)).getFluidState().isEmpty(), (ours ? "ours" : "vanilla") + (open ? " open" : " closed") + ": water behind the gate");
                    }
                    if (ours) {
                        rig.open(MIDDLE, open, "with water");
                        rig.items(OAK, 0, "with water");
                    }
                });
            }
        }
        steps.thenSucceed();
    }

    /**
     * A husk in a lane one block wide, a villager behind the gate. The lane leads to one half only. With a gate of the game as a control: the husk
     * must get through where that one lets it through, and only there.
     */
    private static void lane(GameTestHelper t, Kind kind, boolean open) {
        Rig rig = new Rig(t);
        int x = 3;
        for (int z = 0; z <= 7; z++) {
            for (int y = 1; y <= 3; y++) {
                for (int side = -1; side <= 1; side++) {
                    if (side != 0 || z == 0 || z == 7) {
                        rig.set(new BlockPos(x + side, y, z), Blocks.GLASS);
                    }
                }
            }
        }
        BlockPos gate = new BlockPos(x, 1, 4);
        BlockPos partner = kind == Kind.LEFT ? gate.east() : gate.west();
        if (kind == Kind.VANILLA || kind == Kind.VANILLA_PAIR) {
            rig.set(gate, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN, open));
            if (kind == Kind.VANILLA_PAIR) {
                rig.set(partner, rig.at(gate));
            }
        } else {
            rig.set(partner, Blocks.AIR);
            rig.gate(kind == Kind.LEFT ? gate : partner, Direction.NORTH, open);
        }
        Husk husk = t.spawn(EntityTypes.HUSK, new BlockPos(x, 1, 2));
        husk.setPersistenceRequired();
        Villager villager = t.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(x, 1, 6));
        villager.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        villager.setHealth(1000);
        double line = t.absoluteVec(new Vec3(0, 0, 5)).z;
        double before = t.absoluteVec(new Vec3(0, 0, 4.5)).z;
        t.onEachTick(() -> husk.setTarget(villager));
        if (open) {
            t.succeedWhen(() -> rig.ok(husk.getZ() > line, "the husk is still at " + t.relativeVec(husk.position())));
        } else {
            t.onEachTick(() -> rig.ok(husk.getZ() < before && husk.getY() < t.absoluteVec(Vec3.ZERO).y + 2.6,
                    "the husk got to " + t.relativeVec(husk.position())));
            t.succeedWhen(() -> {
                rig.ok(husk.tickCount > 300, "the husk has lived for " + husk.tickCount + " ticks");
                rig.ok(husk.getZ() > t.absoluteVec(new Vec3(0, 0, 3)).z, "the husk did not come to the gate but is at " + t.relativeVec(husk.position()));
            });
        }
    }

    private enum Kind { VANILLA, VANILLA_PAIR, LEFT, RIGHT }

    @GameTest(maxTicks = 6000, padding = 6)
    public void mob_stops_at_a_closed_vanilla_gate(GameTestHelper t) {
        lane(t, Kind.VANILLA, false);
    }

    @GameTest(maxTicks = 6000, padding = 6)
    public void mob_stops_at_two_closed_vanilla_gates(GameTestHelper t) {
        lane(t, Kind.VANILLA_PAIR, false);
    }

    @GameTest(maxTicks = 6000, padding = 6)
    public void mob_stops_at_the_closed_left_half(GameTestHelper t) {
        lane(t, Kind.LEFT, false);
    }

    @GameTest(maxTicks = 6000, padding = 6)
    public void mob_stops_at_the_closed_right_half(GameTestHelper t) {
        lane(t, Kind.RIGHT, false);
    }

    @GameTest(maxTicks = 6000, padding = 6)
    public void mob_walks_through_an_open_vanilla_gate(GameTestHelper t) {
        lane(t, Kind.VANILLA, true);
    }

    @GameTest(maxTicks = 6000, padding = 6)
    public void mob_walks_through_the_open_left_half(GameTestHelper t) {
        lane(t, Kind.LEFT, true);
    }

    @GameTest(maxTicks = 6000, padding = 6)
    public void mob_walks_through_the_open_right_half(GameTestHelper t) {
        lane(t, Kind.RIGHT, true);
    }
}
