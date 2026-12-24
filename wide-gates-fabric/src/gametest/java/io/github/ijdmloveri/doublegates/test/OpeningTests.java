package io.github.ijdmloveri.doublegates.test;

import static io.github.ijdmloveri.doublegates.test.Rig.MIDDLE;
import static io.github.ijdmloveri.doublegates.test.Rig.OAK;
import static io.github.ijdmloveri.doublegates.test.Rig.SIDES;

import io.github.ijdmloveri.doublegates.DoubleGateBlock;
import io.github.ijdmloveri.doublegates.DoubleGates;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SimpleExplosionDamageCalculator;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

public final class OpeningTests {
    private static final SoundEvent OPENS = SoundEvents.FENCE_GATE_OPEN;
    private static final SoundEvent CLOSES = SoundEvents.FENCE_GATE_CLOSE;

    /** One sound and one event of this kind and none of the other. */
    private static void moved(Rig rig, boolean open, String what) {
        rig.open(MIDDLE, open, what);
        rig.ok(rig.heard(OPENS) == (open ? 1 : 0) && rig.heard(CLOSES) == (open ? 0 : 1),
                what + ": sounds " + rig.heard(OPENS) + " open, " + rig.heard(CLOSES) + " close");
        rig.ok(rig.heard(GameEvent.BLOCK_OPEN.value()) == (open ? 1 : 0) && rig.heard(GameEvent.BLOCK_CLOSE.value()) == (open ? 0 : 1),
                what + ": events " + rig.heard(GameEvent.BLOCK_OPEN.value()) + " open, " + rig.heard(GameEvent.BLOCK_CLOSE.value()) + " close");
        rig.quiet();
    }

    private static void still(Rig rig, boolean open, String what) {
        rig.open(MIDDLE, open, what);
        rig.ok(rig.heard(OPENS) + rig.heard(CLOSES) + rig.heard(GameEvent.BLOCK_OPEN.value()) + rig.heard(GameEvent.BLOCK_CLOSE.value()) == 0,
                "a sound or an event " + what);
    }

    private static void points(Rig rig, DoubleGateBlock.OpenState expected, String what) {
        rig.ok(rig.whole(MIDDLE).getValue(DoubleGateBlock.OPEN_STATE) == expected, what + ": not " + expected + " but " + rig.at(MIDDLE));
    }

    /** The leaves point away from the player, as those of the gate of the game next to it. But the gate keeps its facing, as in the original. */
    @GameTest(maxTicks = 100, padding = 6)
    public void opened_by_hand(GameTestHelper t) {
        Rig rig = new Rig(t);
        BlockPos vanilla = MIDDLE.offset(3, 2, 3);
        for (Direction facing : SIDES) {
            for (Direction looking : SIDES) {
                for (int half = 0; half < 2; half++) {
                    rig.clear();
                    BlockPos other = rig.gate(MIDDLE, facing, false);
                    BlockPos hit = half == 0 ? MIDDLE : other;
                    rig.set(vanilla, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, facing));
                    String what = facing + " gate, player looks " + looking + ", half " + half;
                    for (boolean open : new boolean[] {true, false, true, false}) {
                        rig.use(vanilla, looking);
                        rig.quiet();
                        rig.use(hit, looking);
                        moved(rig, open, what);
                        rig.ok(rig.partner(MIDDLE).equals(other), "the halves changed places: " + what);
                        BlockState state = rig.at(MIDDLE);
                        rig.ok(state.getValue(FenceGateBlock.FACING) == facing, "turned around: " + what);
                        if (open) {
                            Direction leaves = state.getValue(DoubleGateBlock.OPEN_STATE) == DoubleGateBlock.OpenState.OUTWARDS ? facing : facing.getOpposite();
                            rig.ok(leaves == rig.at(vanilla).getValue(FenceGateBlock.FACING), "not the direction of the vanilla gate: " + what + " " + state);
                            rig.ok(looking.getAxis() != facing.getAxis() || leaves == looking, "towards the player: " + what);
                        }
                    }
                    rig.ok(rig.halves() == 2, "halves: " + rig.halves());
                    rig.items(OAK, 0, what);
                }
            }
        }
        t.succeed();
    }

    /** Every wood sounds like its vanilla gate, by hand and with power. */
    @GameTest(maxTicks = 100, padding = 6)
    public void sounds_of_the_wood(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (DoubleGates.Set set : DoubleGates.sets()) {
            Object[] expected = null;
            for (Block gate : List.of(set.vanilla(), set.fence(), set.farm())) {
                Object[] sounds = new Object[4];
                rig.clear();
                if (gate == set.vanilla()) {
                    rig.set(MIDDLE, gate);
                } else {
                    rig.place(gate, MIDDLE, Direction.NORTH, 0.4);
                }
                for (int i = 0; i < 4; i++) {
                    rig.quiet();
                    switch (i) {
                        case 0, 1 -> rig.use(MIDDLE, Direction.NORTH);
                        case 2 -> rig.set(MIDDLE.west(), Blocks.REDSTONE_BLOCK);
                        default -> rig.set(MIDDLE.west(), Blocks.AIR);
                    }
                    List<Object> heard = rig.heard().stream().filter(SoundEvent.class::isInstance).toList();
                    rig.ok(heard.size() == 1, gate + " step " + i + ": " + heard);
                    sounds[i] = heard.getFirst();
                }
                if (expected == null) {
                    expected = sounds;
                }
                rig.ok(List.of(sounds).equals(List.of(expected)), gate + " sounds like " + List.of(sounds) + ", not like " + List.of(expected));
            }
        }
        t.succeed();
    }

    /** Power on any side of any half opens it. It closes when no half has any. */
    @GameTest(maxTicks = 100, padding = 6)
    public void opened_by_power(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (Direction facing : SIDES) {
            rig.clear();
            Direction right = facing.getClockWise();
            BlockPos other = rig.gate(MIDDLE, facing, false);
            List<BlockPos> places = List.of(MIDDLE.relative(right.getOpposite()), MIDDLE.above(), MIDDLE.below(), MIDDLE.relative(facing), MIDDLE.relative(facing, -1),
                    other.relative(right), other.above(), other.below(), other.relative(facing), other.relative(facing, -1));
            for (BlockPos source : places) {
                rig.quiet();
                rig.set(source, Blocks.REDSTONE_BLOCK);
                moved(rig, true, "power at " + source);
                points(rig, DoubleGateBlock.OpenState.OUTWARDS, "power at " + source);
                rig.set(source, Blocks.AIR);
                moved(rig, false, "no power at " + source);
            }
            // one source at each half: the gate stays open until both are gone
            for (BlockPos last : List.of(MIDDLE.above(), other.above())) {
                rig.set(MIDDLE.above(), Blocks.REDSTONE_BLOCK);
                moved(rig, true, "power on the first half");
                rig.set(other.above(), Blocks.REDSTONE_BLOCK);
                still(rig, true, "power on the second half too");
                rig.set(last.equals(MIDDLE.above()) ? other.above() : MIDDLE.above(), Blocks.AIR);
                still(rig, true, "still power on one half");
                rig.set(last, Blocks.AIR);
                moved(rig, false, "no power on both halves");
            }
        }
        t.succeed();
    }

    /** A lever next to one half, and a lever with dust that leads to it. */
    @GameTest(maxTicks = 100, padding = 6)
    public void lever_and_dust(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (int half = 0; half < 2; half++) {
            for (int dust = 0; dust < 3; dust++) {
                rig.clear();
                rig.gate(MIDDLE, Direction.NORTH, false);
                for (int i = 1; i <= dust; i++) {
                    rig.set(MIDDLE.offset(half, 0, i), Blocks.REDSTONE_WIRE);
                }
                BlockPos lever = MIDDLE.offset(half, 0, dust + 1);
                rig.set(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
                rig.quiet();
                for (int i = 0; i < 2; i++) {
                    t.pullLever(lever);
                    moved(rig, true, "lever on, dust " + dust);
                    t.pullLever(lever);
                    moved(rig, false, "lever off, dust " + dust);
                }
            }
        }
        t.succeed();
    }

    @GameTest(maxTicks = 400, padding = 6)
    public void pulse(GameTestHelper t) {
        Rig rig = new Rig(t);
        rig.gate(MIDDLE, Direction.EAST, false);
        rig.quiet();
        t.pulseRedstone(MIDDLE.south().above(), 5);
        moved(rig, true, "pulse on");
        t.startSequence().thenWaitUntil(() -> rig.open(MIDDLE, false, "after the pulse")).thenExecute(() -> moved(rig, false, "pulse off")).thenSucceed();
    }

    /** Player and power in the same tick, in every order, on the same and on different halves. */
    @GameTest(maxTicks = 100, padding = 6)
    public void hand_and_power_together(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (int hand = 0; hand < 2; hand++) {
            for (int power = 0; power < 2; power++) {
                for (Direction looking : List.of(Direction.NORTH, Direction.SOUTH)) {
                    BlockPos hit = MIDDLE.east(hand);
                    BlockPos source = MIDDLE.east(power).above();
                    rig.clear();
                    rig.gate(MIDDLE, Direction.NORTH, false);
                    rig.quiet();
                    rig.use(hit, looking);
                    moved(rig, true, "by hand");
                    points(rig, looking == Direction.NORTH ? DoubleGateBlock.OpenState.OUTWARDS : DoubleGateBlock.OpenState.INWARDS, "by hand");
                    rig.set(source, Blocks.REDSTONE_BLOCK);
                    still(rig, true, "power on an open gate");
                    // as in the original: a gate that is open inwards swings over
                    points(rig, DoubleGateBlock.OpenState.OUTWARDS, "power on an open gate");
                    rig.use(hit, looking);
                    moved(rig, false, "by hand, with power");
                    rig.set(source, Blocks.AIR);
                    still(rig, false, "power gone from a closed gate");
                    rig.set(source, Blocks.REDSTONE_BLOCK);
                    moved(rig, true, "power again");
                    rig.use(hit, looking);
                    moved(rig, false, "by hand, with power");
                    rig.use(hit, looking);
                    moved(rig, true, "by hand, with power");
                    rig.set(source, Blocks.AIR);
                    moved(rig, false, "power gone");
                    rig.ok(rig.partner(MIDDLE).equals(MIDDLE.east()), "the halves changed places");
                }
            }
        }
        t.succeed();
    }

    /** Whoever changes one half changes the other one too, here a command. */
    @GameTest(maxTicks = 100, padding = 6)
    public void one_half_changed_by_a_command(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (int half = 0; half < 2; half++) {
            rig.clear();
            rig.gate(MIDDLE, Direction.NORTH, false);
            rig.command("setblock %s double_gates:oak_double_fence_gate[facing=north,part=" + (half == 0 ? "left" : "right") + ",open_state=outwards]", MIDDLE.east(half));
            rig.open(MIDDLE, true, "after the command");
            // the same half, but turned around: its partner stays where it is
            rig.command("setblock %s double_gates:oak_double_fence_gate[facing=south,part=" + (half == 0 ? "right" : "left") + ",open_state=closed]", MIDDLE.east(half));
            rig.open(MIDDLE, false, "after the command");
            rig.ok(rig.at(MIDDLE.east()).getValue(FenceGateBlock.FACING) == Direction.SOUTH, "not turned");
            rig.items(OAK, 0, "changed by a command");
        }
        t.succeed();
    }

    /** As a wind charge does it: with its strength, and blocks do not weaken it. So it reaches both halves from almost everywhere. */
    private static void burst(Rig rig, Vec3 at) {
        rig.level.explode(null, null, new SimpleExplosionDamageCalculator(true, false, Optional.empty(),
                BuiltInRegistries.BLOCK.get(BlockTags.BLOCKS_WIND_CHARGE_EXPLOSIONS).map(Function.identity())), at, 1.2F, false,
                Level.ExplosionInteraction.TRIGGER);
    }

    /** It moves once for each charge, wherever that hits, and not at all with power. */
    @GameTest(maxTicks = 100, padding = 6)
    public void wind_charge(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (double x : new double[] {-0.1, 0.5, 1, 1.5, 2.1}) {
            for (int i = 0; i < 10; i++) {
                rig.clear();
                rig.gate(MIDDLE, Direction.NORTH, false);
                rig.quiet();
                Vec3 at = t.absoluteVec(new Vec3(MIDDLE.getX() + x, MIDDLE.getY() + 0.5, MIDDLE.getZ() + 0.9));
                for (boolean open : new boolean[] {true, false}) {
                    burst(rig, at);
                    moved(rig, open, "charge at " + x);
                    points(rig, open ? DoubleGateBlock.OpenState.OUTWARDS : DoubleGateBlock.OpenState.CLOSED, "charge at " + x);
                }
                rig.set(MIDDLE.east().above(), Blocks.REDSTONE_BLOCK);
                rig.quiet();
                burst(rig, at);
                still(rig, true, "charge at a gate with power");
                rig.items(OAK, 0, "wind charge");
            }
        }
        // two gates next to each other: each one moves once
        rig.clear();
        rig.gate(MIDDLE, Direction.NORTH, false);
        rig.gate(MIDDLE.east(2), Direction.NORTH, false);
        Vec3 between = t.absoluteVec(new Vec3(MIDDLE.getX() + 2, MIDDLE.getY() + 0.5, MIDDLE.getZ() + 0.9));
        burst(rig, between);
        rig.open(MIDDLE, true, "the left one of two gates");
        rig.open(MIDDLE.east(2), true, "the right one of two gates");
        t.succeed();
    }

    /** The real thing, thrown at each half. */
    @GameTest(maxTicks = 1000, padding = 6)
    public void thrown_wind_charge(GameTestHelper t) {
        Rig rig = new Rig(t);
        var steps = t.startSequence();
        for (int half = 0; half < 2; half++) {
            BlockPos hit = MIDDLE.east(half);
            steps.thenExecute(() -> {
                rig.clear();
                rig.gate(MIDDLE, Direction.NORTH, false);
                WindCharge charge = new WindCharge(EntityTypes.WIND_CHARGE, rig.level);
                Vec3 from = t.absoluteVec(Vec3.atCenterOf(hit.south(3)));
                charge.snapTo(from.x, from.y, from.z, 0, 0);
                charge.setDeltaMovement(0, 0, -0.5);
                rig.level.addFreshEntity(charge);
                rig.quiet();
            }).thenWaitUntil(() -> rig.open(MIDDLE, true, "after the charge")).thenIdle(5).thenExecute(() -> moved(rig, true, "thrown charge"));
        }
        steps.thenSucceed();
    }

    /** Nothing about the state gets lost when the gate turns around while it stands between walls. */
    @GameTest(maxTicks = 100, padding = 6)
    public void opened_between_walls(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (Direction looking : List.of(Direction.NORTH, Direction.SOUTH)) {
            for (int end : new int[] {-1, 2}) {
                rig.clear();
                rig.set(MIDDLE.east(end), Blocks.COBBLESTONE_WALL);
                BlockState placed = rig.place(OAK, MIDDLE, Direction.NORTH, 0.4);
                rig.ok(placed.getValue(FenceGateBlock.IN_WALL), "not lowered when placed");
                for (int half = 0; half < 2; half++) {
                    for (int i = 0; i < 2; i++) {
                        rig.use(MIDDLE.east(half), looking);
                        rig.ok(rig.whole(MIDDLE).getValue(FenceGateBlock.IN_WALL), "not lowered any more");
                    }
                }
            }
        }
        t.succeed();
    }
}
