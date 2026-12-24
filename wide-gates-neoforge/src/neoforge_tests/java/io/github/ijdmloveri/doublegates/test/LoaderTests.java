package io.github.ijdmloveri.doublegates.test;

import static io.github.ijdmloveri.doublegates.test.Rig.MIDDLE;
import static io.github.ijdmloveri.doublegates.test.Rig.OAK;

import io.github.ijdmloveri.doublegates.DoubleGates;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** What only exists on NeoForge. */
public final class LoaderTests {
    private static BlockPos forbidden;

    /** Other mods can forbid to place blocks, in a claimed area for example. They are asked once, for both halves, and nothing is left if they say no. */
    @GameTest(maxTicks = 100, padding = 6)
    public void other_mods_can_forbid_placing(GameTestHelper t) {
        Rig rig = new Rig(t);
        List<Integer> asked = new ArrayList<>();
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityMultiPlaceEvent.class, event -> {
            if (event.getReplacedBlockSnapshots().stream().anyMatch(snapshot -> snapshot.getPos().equals(forbidden))) {
                asked.add(1);
                event.setCanceled(true);
            }
        });
        for (int half = 0; half < 2; half++) {
            BlockPos second = MIDDLE.east();
            rig.set(second, Blocks.SHORT_GRASS);
            forbidden = t.absolutePos(half == 0 ? MIDDLE : second);
            asked.clear();
            ItemStack stack = new ItemStack(OAK, 5);
            rig.place(stack, MIDDLE, Direction.NORTH, 0.4);
            forbidden = null;
            rig.ok(asked.size() == 1, "asked " + asked.size() + " times");
            rig.ok(rig.halves() == 0, rig.halves() + " halves are left");
            rig.ok(rig.at(second).is(Blocks.SHORT_GRASS) && rig.at(MIDDLE).isAir(), "the place is not as before");
            rig.ok(stack.getCount() == 5, "items left: " + stack.getCount());
            rig.items(OAK, 0, "forbidden");
        }
        rig.place(OAK, MIDDLE, Direction.NORTH, 0.4);
        t.succeed();
    }

    /** Fire asks NeoForge for these numbers. The vanilla gates have 5 and 20, those of the nether woods 0 and 0. */
    @GameTest(maxTicks = 100, padding = 6)
    public void burns_like_the_vanilla_gate(GameTestHelper t) {
        Rig rig = new Rig(t);
        int burning = 0;
        for (DoubleGates.Set set : DoubleGates.sets()) {
            var vanilla = FlammableBlockRegistry.getDefaultInstance().get(set.vanilla());
            for (var gate : set.gates()) {
                var ours = FlammableBlockRegistry.getDefaultInstance().get(gate);
                rig.ok(ours.equals(vanilla), gate + ": " + ours + ", vanilla " + vanilla);
                burning += ours.getBurnOdds() == 5 && ours.getSpreadOdds() == 20 ? 1 : 0;
            }
        }
        rig.ok(burning == 22, burning + " gates burn");
        t.succeed();
    }

    /** A mod that moves blocks may take both halves, but not one. */
    @GameTest(maxTicks = 100, padding = 6)
    public void halves_are_moved_together(GameTestHelper t) {
        Rig rig = new Rig(t);
        for (Direction facing : Rig.SIDES) {
            rig.clear();
            BlockPos one = t.absolutePos(MIDDLE);
            BlockPos two = t.absolutePos(rig.gate(MIDDLE, facing, false));
            for (BlockPos half : List.of(one, two)) {
                var answer = rig.level.getBlockState(half).getRelocability(rig.level, half);
                rig.ok(answer.isRelocatable(Set.of(one, two)), "both halves may not be moved");
                rig.ok(!answer.isRelocatable(Set.of(half)), "a half may be moved alone");
            }
        }
        t.succeed();
    }
}
