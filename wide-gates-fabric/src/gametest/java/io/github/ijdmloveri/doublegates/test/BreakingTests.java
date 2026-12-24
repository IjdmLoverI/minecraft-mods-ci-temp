package io.github.ijdmloveri.doublegates.test;

import static io.github.ijdmloveri.doublegates.test.Rig.MIDDLE;
import static io.github.ijdmloveri.doublegates.test.Rig.OAK;
import static io.github.ijdmloveri.doublegates.test.Rig.SIDES;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.phys.Vec3;

/** Whatever happens to one half: both are gone, and it is one item. */
public final class BreakingTests {
    @GameTest(maxTicks = 100, padding = 6)
    public void broken_by_a_player(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            ServerPlayer player = rig.player(mode);
            for (Direction facing : SIDES) {
                for (boolean open : new boolean[] {false, true}) {
                    for (int half = 0; half < 2; half++) {
                        rig.clear();
                        BlockPos other = rig.gate(MIDDLE, facing, open);
                        BlockPos fence = MIDDLE.relative(facing.getClockWise(), -1);
                        BlockPos otherFence = MIDDLE.relative(facing.getClockWise(), 2);
                        rig.set(fence, Blocks.OAK_FENCE.defaultBlockState().setValue(FenceBlock.PROPERTY_BY_DIRECTION.get(facing.getClockWise()), true));
                        rig.set(otherFence, Blocks.OAK_FENCE.defaultBlockState().setValue(FenceBlock.PROPERTY_BY_DIRECTION.get(facing.getCounterClockWise()), true));
                        rig.quiet();
                        rig.ok(player.gameMode.destroyBlock(t.absolutePos(half == 0 ? MIDDLE : other)), "not broken");
                        rig.gone(OAK, mode == GameType.SURVIVAL ? 1 : 0, mode + " " + facing + " half " + half);
                        rig.ok(rig.at(fence) == Blocks.OAK_FENCE.defaultBlockState() && rig.at(otherFence) == Blocks.OAK_FENCE.defaultBlockState(),
                                "a fence still reaches for the gate");
                    }
                }
            }
        }
        t.succeed();
    }

    /** Power at the partner's end must not make the rest of the gate move while it breaks. */
    @GameTest(maxTicks = 100, padding = 6)
    public void broken_with_power(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            ServerPlayer player = rig.player(mode);
            for (int half = 0; half < 2; half++) {
                for (int power = -1; power <= 2; power += 3) {
                    rig.clear();
                    rig.gate(MIDDLE, Direction.NORTH, false);
                    rig.set(MIDDLE.east(power), Blocks.REDSTONE_BLOCK);
                    rig.open(MIDDLE, true, "with power");
                    rig.quiet();
                    player.gameMode.destroyBlock(t.absolutePos(MIDDLE.east(half)));
                    rig.gone(OAK, mode == GameType.SURVIVAL ? 1 : 0, "with power");
                    rig.ok(rig.heard(net.minecraft.sounds.SoundEvents.FENCE_GATE_CLOSE) == 0, "it closed while it broke");
                }
            }
        }
        t.succeed();
    }

    @GameTest(maxTicks = 100, padding = 6)
    public void stays_without_a_floor(GameTestHelper t) {
        Rig rig = new Rig(t);
        rig.set(MIDDLE, Blocks.STONE);
        rig.set(MIDDLE.east(), Blocks.STONE);
        rig.gate(MIDDLE.above(), Direction.NORTH, false);
        rig.set(MIDDLE, Blocks.AIR);
        rig.whole(MIDDLE.above());
        rig.set(MIDDLE.east(), Blocks.AIR);
        rig.whole(MIDDLE.above());
        rig.items(OAK, 0, "without a floor");
        t.succeed();
    }

    /** Small explosions at one end reach only that half. Those of mobs destroy a part of the drops, but not this one. */
    @GameTest(maxTicks = 100, padding = 6)
    public void blown_up(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (var kind : List.of(Level.ExplosionInteraction.BLOCK, Level.ExplosionInteraction.TNT, Level.ExplosionInteraction.MOB)) {
            for (float radius : new float[] {1.5F, 2.5F, 4}) {
                for (double x : new double[] {0.1, 1, 1.9}) {
                    for (int i = 0; i < 6; i++) {
                        rig.clear();
                        rig.gate(MIDDLE, Direction.NORTH, i % 2 == 0);
                        Vec3 at = t.absoluteVec(new Vec3(MIDDLE.getX() + x, MIDDLE.getY() + 0.5, MIDDLE.getZ() + 0.5));
                        rig.level.explode(null, at.x, at.y, at.z, radius, kind);
                        rig.gone(OAK, 1, "explosion " + kind + " " + radius + " at " + x);
                    }
                }
            }
        }
        t.succeed();
    }

    @GameTest(maxTicks = 100, padding = 6)
    public void removed_by_commands(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (int half = 0; half < 2; half++) {
            for (String command : List.of("setblock %1$s air", "setblock %1$s stone", "setblock %1$s air destroy", "setblock %1$s stone destroy",
                    "fill %1$s %1$s air", "fill %1$s %1$s stone", "fill %1$s %1$s air destroy", "fill %2$s %3$s air", "fill %2$s %3$s stone",
                    "fill %2$s %3$s air destroy", "setblock %1$s double_gates:spruce_double_fence_gate[facing=east]")) {
                rig.clear();
                BlockPos other = rig.gate(MIDDLE, Direction.NORTH, half == 0);
                rig.command(command, half == 0 ? MIDDLE : other, MIDDLE, other);
                rig.ok(!rig.at(MIDDLE).is(OAK) && !rig.at(other).is(OAK), "a half is left after " + command);
                rig.items(OAK, 1, command + " on half " + half);
            }
        }
        t.succeed();
    }

    /** Fire, for example, takes a block away without a drop. Machines of other mods take the drops first and the block after that. */
    @GameTest(maxTicks = 100, padding = 6)
    public void removed_in_other_ways(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (int half = 0; half < 2; half++) {
            BlockPos hit = t.absolutePos(MIDDLE.east(half));
            rig.clear();
            rig.gate(MIDDLE, Direction.NORTH, false);
            rig.level.removeBlock(hit, false);
            rig.gone(OAK, 1, "removeBlock");

            // what the fire block does when a block has burnt
            rig.clear();
            rig.gate(MIDDLE, Direction.NORTH, false);
            rig.set(MIDDLE.east(half), Blocks.FIRE);
            rig.gone(OAK, 1, "burnt");

            rig.clear();
            rig.gate(MIDDLE, Direction.NORTH, false);
            rig.level.destroyBlock(hit, true);
            rig.gone(OAK, 1, "destroyBlock");

            rig.clear();
            rig.gate(MIDDLE, Direction.NORTH, false);
            Block.getDrops(rig.level.getBlockState(hit), rig.level, hit, null).forEach(stack -> Block.popResource(rig.level, hit, stack));
            rig.level.setBlockAndUpdate(hit, Blocks.AIR.defaultBlockState());
            rig.gone(OAK, 1, "drops, then the block");
        }
        t.succeed();
    }

    /** Only a command can make a lone half. It must not crash or multiply. */
    @GameTest(maxTicks = 100, padding = 6)
    public void lone_half(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            ServerPlayer player = rig.player(mode);
            for (String hinge : List.of("left", "right")) {
                rig.clear();
                rig.command("setblock %s double_gates:oak_double_fence_gate[part=" + hinge + "]", MIDDLE);
                rig.ok(rig.at(MIDDLE).is(OAK), "not set");
                rig.use(MIDDLE, Direction.SOUTH);
                rig.set(MIDDLE.south(), Blocks.REDSTONE_BLOCK);
                rig.ok(rig.halves() == 1, "halves: " + rig.halves());
                player.gameMode.destroyBlock(t.absolutePos(MIDDLE));
                rig.gone(OAK, mode == GameType.SURVIVAL ? 1 : 0, "lone half");
            }
        }
        t.succeed();
    }

    /** From above, from below, from the front, from behind and from the end, on each half. */
    @GameTest(maxTicks = 4000, padding = 6)
    public void hit_by_a_piston(GameTestHelper t) {
        Rig rig = new Rig(t);
        GameTestSequence steps = t.startSequence();
        BlockPos left = new BlockPos(3, 3, 3);
        for (int half = 0; half < 2; half++) {
            BlockPos hit = left.east(half);
            for (Direction from : List.of(Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, half == 0 ? Direction.WEST : Direction.EAST)) {
                for (Block kind : List.of(Blocks.PISTON, Blocks.STICKY_PISTON)) {
                    BlockPos piston = hit.relative(from);
                    steps.thenExecute(() -> {
                        rig.clear();
                        rig.gate(left, Direction.NORTH, false);
                        rig.set(piston, kind.defaultBlockState().setValue(PistonBaseBlock.FACING, from.getOpposite()));
                        rig.set(piston.relative(from), Blocks.REDSTONE_BLOCK);
                    }).thenWaitUntil(() -> rig.ok(rig.halves() < 2, "the piston did not push from " + from)).thenExecuteAfter(5, () -> {
                        rig.gone(OAK, 1, kind + " from " + from + " on " + hit);
                        rig.ok(rig.at(hit).is(Blocks.PISTON_HEAD), "no piston head at " + hit + " but " + rig.at(hit));
                    });
                }
            }
        }
        steps.thenSucceed();
    }

    /** Slime pushes into both halves at once. */
    @GameTest(maxTicks = 1000, padding = 6)
    public void hit_by_a_piston_with_slime(GameTestHelper t) {
        Rig rig = new Rig(t);
        GameTestSequence steps = t.startSequence();
        BlockPos left = new BlockPos(3, 3, 3);
        for (int half = 0; half < 2; half++) {
            BlockPos piston = left.east(half).south(2);
            steps.thenExecute(() -> {
                rig.clear();
                rig.gate(left, Direction.NORTH, false);
                rig.set(left.south(), Blocks.SLIME_BLOCK);
                rig.set(left.east().south(), Blocks.SLIME_BLOCK);
                rig.set(piston, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.NORTH));
                rig.set(piston.south(), Blocks.REDSTONE_BLOCK);
            }).thenWaitUntil(() -> rig.ok(rig.at(left).is(Blocks.SLIME_BLOCK) && rig.at(left.east()).is(Blocks.SLIME_BLOCK), "the slime did not move"))
                    .thenExecute(() -> rig.gone(OAK, 1, "slime"));
        }
        steps.thenSucceed();
    }
}
