package io.github.ijdmloveri.doublegates.test;

import static io.github.ijdmloveri.doublegates.test.Rig.MIDDLE;
import static io.github.ijdmloveri.doublegates.test.Rig.OAK;
import static io.github.ijdmloveri.doublegates.test.Rig.SIDES;

import io.github.ijdmloveri.doublegates.DoubleGateBlock;
import io.github.ijdmloveri.doublegates.DoubleGates;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.gameevent.GameEvent;

public final class PlacingTests {
    /**
     * As in the original: the clicked block becomes the left half, the right half goes to the player's right, wherever the click was.
     * One item is used, in creative mode none.
     */
    @GameTest(maxTicks = 100, padding = 6)
    public void placed_in_the_open(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            rig.player(mode);
            for (Direction facing : SIDES) {
                for (double click : new double[] {-0.4, 0, 0.4}) {
                    rig.clear();
                    ItemStack stack = new ItemStack(OAK, 5);
                    InteractionResult result = rig.place(stack, MIDDLE, facing, click);
                    String what = mode + " " + facing + " " + click;
                    rig.ok(result.consumesAction(), "not placed: " + what);
                    BlockState state = rig.whole(MIDDLE);
                    rig.ok(state == OAK.defaultBlockState().setValue(FenceGateBlock.FACING, facing), "wrong state: " + what + " " + state);
                    rig.ok(rig.partner(MIDDLE).equals(MIDDLE.relative(facing.getClockWise())), "not to the right: " + what + " " + state);
                    rig.ok(rig.halves() == 2, "halves: " + rig.halves());
                    rig.ok(stack.getCount() == (mode == GameType.CREATIVE ? 5 : 4), "items left: " + what + " " + stack.getCount());
                    rig.ok(rig.heard(OAK.defaultBlockState().getSoundType().getPlaceSound()) == 1 && rig.heard(GameEvent.BLOCK_PLACE.value()) == 1,
                            "sound or event not once: " + what);
                }
            }
        }
        t.succeed();
    }

    /** Without room on the right it goes to the left, and as in the original the gate then faces the player. */
    @GameTest(maxTicks = 100, padding = 6)
    public void placed_beside_an_obstacle(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (Direction facing : SIDES) {
            Direction right = facing.getClockWise();
            for (Block obstacle : List.of(Blocks.TORCH, Blocks.OAK_FENCE, Blocks.STONE)) {
                rig.clear();
                rig.set(MIDDLE.relative(right), obstacle);
                rig.place(OAK, MIDDLE, facing, 0.4);
                turned(rig, facing);
                rig.ok(rig.at(MIDDLE.relative(right)).is(obstacle), "the obstacle is gone");

                rig.clear();
                rig.set(MIDDLE.relative(right), obstacle);
                rig.set(MIDDLE.relative(right, -1), obstacle);
                nothing(rig, MIDDLE, facing, "both sides blocked");
            }
            // a gap of two between fences, from both of its blocks
            for (int first = 0; first < 2; first++) {
                rig.clear();
                rig.set(MIDDLE.relative(right, -1), Blocks.OAK_FENCE);
                rig.set(MIDDLE.relative(right, 2), Blocks.OAK_FENCE);
                rig.place(OAK, MIDDLE.relative(right, first), facing, 0);
                rig.ok(rig.at(MIDDLE).is(OAK) && rig.at(MIDDLE.relative(right)).is(OAK), "gap of two not closed, " + facing);
            }
        }
        t.succeed();
    }

    /** The gate at MIDDLE goes to the left and faces the player. */
    private static void turned(Rig rig, Direction looking) {
        BlockState state = rig.whole(MIDDLE);
        rig.ok(state == OAK.defaultBlockState().setValue(FenceGateBlock.FACING, looking.getOpposite()), "not turned around: " + state);
        rig.ok(rig.partner(MIDDLE).equals(MIDDLE.relative(looking.getCounterClockWise())), "not to the left: " + state);
    }

    /** Grass, snow, water and fire make room, as for every block. Fire would react to the first half before the second one is there. */
    @GameTest(maxTicks = 100, padding = 6)
    public void replaces_what_can_be_replaced(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (Block block : List.of(Blocks.SHORT_GRASS, Blocks.SNOW, Blocks.WATER, Blocks.LAVA, Blocks.FIRE, Blocks.VINE)) {
            rig.clear();
            for (int x : new int[] {-1, 1}) {
                rig.level.setBlock(t.absolutePos(MIDDLE.east(x)), block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            rig.place(OAK, MIDDLE, Direction.NORTH, 0);
            rig.ok(rig.at(MIDDLE.east()).is(OAK), "not placed over " + block);
            rig.items(OAK, 0, "placed over " + block);
        }
        t.succeed();
    }

    @GameTest(maxTicks = 100, padding = 6)
    public void not_into_an_entity(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (Direction facing : SIDES) {
            Direction right = facing.getClockWise();
            rig.clear();
            t.spawnWithNoFreeWill(EntityTypes.PIG, MIDDLE.relative(right));
            rig.place(OAK, MIDDLE, facing, 0.4);
            turned(rig, facing);
            rig.clear();
            t.spawnWithNoFreeWill(EntityTypes.PIG, MIDDLE.relative(right));
            rig.set(MIDDLE.relative(right, -1), Blocks.TORCH);
            nothing(rig, MIDDLE, facing, "a pig and a torch");
            rig.clear();
            t.spawnWithNoFreeWill(EntityTypes.PIG, MIDDLE);
            nothing(rig, MIDDLE, facing, "a pig in the first half");
        }
        t.succeed();
    }

    /** The game only asks for the clicked block whether a player may build there. */
    @GameTest(maxTicks = 100, padding = 6)
    public void not_where_the_player_may_not_build(GameTestHelper t) {
        Rig rig = new Rig(t);
        rig.player(GameType.SURVIVAL);
        try {
            Recorder.FORBIDDEN.add(t.absolutePos(MIDDLE.east()));
            rig.place(OAK, MIDDLE, Direction.NORTH, 0.4);
            rig.ok(rig.at(MIDDLE.west()).is(OAK), "not on the allowed side");
            rig.clear();
            Recorder.FORBIDDEN.add(t.absolutePos(MIDDLE.west()));
            nothing(rig, MIDDLE, Direction.NORTH, "both sides protected");
        } finally {
            Recorder.FORBIDDEN.clear();
        }
        t.succeed();
    }

    @GameTest(maxTicks = 100, padding = 6)
    public void not_outside_the_world_border(GameTestHelper t) {
        Rig rig = new Rig(t);
        rig.player(GameType.SURVIVAL);
        WorldBorder border = rig.level.getWorldBorder();
        double x = border.getCenterX();
        double z = border.getCenterZ();
        double size = border.getSize();
        BlockPos pos = t.absolutePos(MIDDLE);
        try {
            // The border runs along the east side of the clicked block.
            border.setCenter(pos.getX() + 1 - 50, pos.getZ());
            border.setSize(100);
            rig.place(OAK, MIDDLE, Direction.NORTH, 0.4);
            rig.ok(rig.at(MIDDLE.west()).is(OAK) && rig.at(MIDDLE.east()).isAir(), "outside the border");
            rig.clear();
            rig.set(MIDDLE.west(), Blocks.TORCH);
            nothing(rig, MIDDLE, Direction.NORTH, "border and torch");
            rig.clear();
            rig.set(MIDDLE.east(2), Blocks.TORCH);
            nothing(rig, MIDDLE.east(), Direction.NORTH, "the first half outside");
        } finally {
            border.setCenter(x, z);
            border.setSize(size);
        }
        t.succeed();
    }

    @GameTest(maxTicks = 100, padding = 6)
    public void not_above_the_build_height(GameTestHelper t) {
        Rig rig = new Rig(t);
        rig.player(GameType.SURVIVAL);
        BlockPos top = MIDDLE.atY(t.relativePos(BlockPos.ZERO.atY(rig.level.getMaxY())).getY());
        rig.set(top.below(), Blocks.STONE);
        rig.place(OAK, top, Direction.NORTH, 0.4);
        for (BlockPos pos : List.of(top, top.east(), top.below())) {
            rig.level.setBlock(t.absolutePos(pos), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        rig.set(top, Blocks.STONE);
        ItemStack stack = new ItemStack(OAK);
        InteractionResult result = rig.place(stack, top.above(), Direction.NORTH, 0.4);
        rig.ok(!result.consumesAction() && stack.getCount() == 1, "placed above the build height");
        rig.set(top, Blocks.AIR);
        t.succeed();
    }

    /** Next to a power source it is placed open, like the gate of the game, whichever half has the power. */
    @GameTest(maxTicks = 100, padding = 6)
    public void placed_next_to_power(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (BlockPos source : List.of(MIDDLE.west(), MIDDLE.south(), MIDDLE.east(2), MIDDLE.east().south(), MIDDLE.east().above())) {
            rig.clear();
            rig.set(source, Blocks.REDSTONE_BLOCK);
            BlockState state = rig.place(OAK, MIDDLE, Direction.NORTH, 0.4);
            rig.ok(state.getValue(DoubleGateBlock.OPEN_STATE) == DoubleGateBlock.OpenState.OUTWARDS && state.getValue(FenceGateBlock.POWERED),
                    "not outwards next to power at " + source + ": " + state);
            rig.ok(rig.at(MIDDLE.east()).is(OAK), "wrong side");
            rig.set(source, Blocks.AIR);
            rig.open(MIDDLE, false, "after the power is gone from " + source);
        }
        t.succeed();
    }

    @GameTest(maxTicks = 100, padding = 6)
    public void every_gate_can_be_placed_opened_and_broken(GameTestHelper t) {
        Rig rig = new Rig(t);
        ServerPlayer player = rig.player(GameType.SURVIVAL);
        rig.ok(DoubleGates.sets().size() == 13, "woods: " + DoubleGates.sets().size());
        for (DoubleGates.Set set : DoubleGates.sets()) {
            for (Block gate : set.gates()) {
                for (BlockPos hit : List.of(MIDDLE, MIDDLE.east())) {
                    rig.clear();
                    rig.place(gate, MIDDLE, Direction.NORTH, 0.4);
                    rig.use(hit, Direction.SOUTH);
                    rig.open(MIDDLE, true, "after a click on " + gate);
                    player.gameMode.destroyBlock(t.absolutePos(hit));
                    rig.gone(gate, 1, "broken by hand");
                }
            }
        }
        t.succeed();
    }

    private static void nothing(Rig rig, BlockPos pos, Direction facing, String why) {
        ItemStack stack = new ItemStack(OAK, 5);
        long before = rig.halves();
        InteractionResult result = rig.place(stack, pos, facing, 0.4);
        rig.ok(!result.consumesAction() && rig.halves() == before && stack.getCount() == 5, "placed although: " + why + ", facing " + facing);
        rig.ok(rig.heard(GameEvent.BLOCK_PLACE.value()) == 0, "event although nothing was placed: " + why);
    }
}
