package io.github.ijdmloveri.doublegates.test;

import com.mojang.authlib.GameProfile;
import io.github.ijdmloveri.doublegates.DoubleGateBlock;
import io.github.ijdmloveri.doublegates.DoubleGates;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What the tests share: a cleared place with a floor at height 0, a stand-in player, and questions about a gate. Positions are relative to the test. */
final class Rig {
    static final DoubleGateBlock OAK = DoubleGates.sets().getFirst().fence();
    /** The usual place of the first half: enough room on all sides. */
    static final BlockPos MIDDLE = new BlockPos(3, 1, 3);
    static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    final GameTestHelper t;
    final ServerLevel level;
    private ServerPlayer player;

    Rig(GameTestHelper t) {
        this.t = t;
        level = t.getLevel();
        clear();
        t.runBeforeTestEnd(() -> {
            clear();
            if (player != null) {
                level.getServer().getPlayerList().remove(player);
            }
        });
    }

    AABB region() {
        return new AABB(t.absolutePos(BlockPos.ZERO)).expandTowards(7, 7, 7).inflate(3, 1, 3);
    }

    void clear() {
        BlockPos.betweenClosed(t.absolutePos(new BlockPos(-1, 0, -1)), t.absolutePos(new BlockPos(8, 7, 8))).forEach(pos ->
                level.setBlock(pos, (pos.getY() == t.absolutePos(BlockPos.ZERO).getY() ? Blocks.BEDROCK : Blocks.AIR).defaultBlockState(),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        for (Entity entity : level.getEntities((Entity) null, region(), e -> !(e instanceof Player))) {
            entity.discard();
        }
        quiet();
    }

    // ---- the player ----

    /** Not makeMockServerPlayerInLevel(): that one always answers "creative". */
    ServerPlayer player(GameType mode) {
        if (player == null) {
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-player"), false);
            player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        }
        player.setGameMode(mode);
        stand(new Vec3(-1, 3, -1), Direction.NORTH);
        return player;
    }

    /** Out of the way unless a test says otherwise. */
    void stand(Vec3 pos, Direction looking) {
        Vec3 at = t.absoluteVec(pos);
        player.snapTo(at.x, at.y, at.z, looking.toYRot(), 0);
    }

    /** Clicks on the floor below pos, at a distance from the middle to the player's right. */
    InteractionResult place(ItemStack stack, BlockPos pos, Direction facing, double toTheRight) {
        ServerPlayer who = player == null ? player(GameType.SURVIVAL) : player;
        stand(new Vec3(-1, 3, -1), facing);
        BlockPos floor = t.absolutePos(pos).below();
        Direction right = facing.getClockWise();
        Vec3 click = Vec3.atBottomCenterOf(floor.above()).add(right.getStepX() * toTheRight, 0, right.getStepZ() * toTheRight);
        who.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return who.gameMode.useItemOn(who, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(click, Direction.UP, floor, false));
    }

    /** Places a gate and expects it to work. Returns the state of the half at pos. */
    BlockState place(Block gate, BlockPos pos, Direction facing, double toTheRight) {
        ItemStack stack = new ItemStack(gate);
        InteractionResult result = place(stack, pos, facing, toTheRight);
        ok(result.consumesAction() && at(pos).is(gate), "not placed at " + pos + " facing " + facing + ": " + result);
        return whole(pos);
    }

    void use(BlockPos pos, Direction looking) {
        ServerPlayer who = player == null ? player(GameType.SURVIVAL) : player;
        stand(new Vec3(-1, 3, -1), looking);
        who.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockPos at = t.absolutePos(pos);
        InteractionResult result = who.gameMode.useItemOn(who, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), looking.getOpposite(), at, false));
        ok(result.consumesAction(), "the click on " + pos + " did nothing");
    }

    // ---- blocks ----

    BlockState at(BlockPos pos) {
        return level.getBlockState(t.absolutePos(pos));
    }

    void set(BlockPos pos, BlockState state) {
        level.setBlock(t.absolutePos(pos), state, Block.UPDATE_ALL);
    }

    void set(BlockPos pos, Block block) {
        set(pos, block.defaultBlockState());
    }

    void command(String format, Object... args) {
        Object[] texts = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            if (args[i] instanceof BlockPos pos) {
                BlockPos at = t.absolutePos(pos);
                texts[i] = at.getX() + " " + at.getY() + " " + at.getZ();
            } else {
                texts[i] = args[i];
            }
        }
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), format.formatted(texts));
    }

    /** A gate from pos to the right, without a player. Its left half is at pos. */
    BlockPos gate(BlockPos pos, Direction facing, boolean open) {
        BlockState left = OAK.defaultBlockState().setValue(FenceGateBlock.FACING, facing).setValue(FenceGateBlock.OPEN, open)
                .setValue(DoubleGateBlock.OPEN_STATE, open ? DoubleGateBlock.OpenState.OUTWARDS : DoubleGateBlock.OpenState.CLOSED);
        BlockPos other = pos.relative(facing.getClockWise());
        level.setBlock(t.absolutePos(pos), left, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        set(other, left.setValue(DoubleGateBlock.PART, DoubleGateBlock.Part.RIGHT));
        whole(pos);
        return other;
    }

    BlockPos partner(BlockPos pos) {
        return pos.relative(DoubleGateBlock.toPartner(at(pos)));
    }

    /** Fails unless both halves are there and agree. Returns the state at pos. */
    BlockState whole(BlockPos pos) {
        BlockState state = at(pos);
        ok(state.getBlock() instanceof DoubleGateBlock, "no gate at " + pos + " but " + state);
        BlockState other = at(partner(pos));
        ok(other == state.cycle(DoubleGateBlock.PART), "the halves differ: " + state + " and " + other);
        ok(state.getValue(FenceGateBlock.OPEN) == (state.getValue(DoubleGateBlock.OPEN_STATE) != DoubleGateBlock.OpenState.CLOSED), "open does not fit: " + state);
        return state;
    }

    void open(BlockPos pos, boolean open, String when) {
        ok(whole(pos).getValue(FenceGateBlock.OPEN) == open, (open ? "not open " : "not closed ") + when);
    }

    long halves() {
        return BlockPos.betweenClosedStream(t.absolutePos(new BlockPos(-1, 0, -1)), t.absolutePos(new BlockPos(8, 7, 8)))
                .filter(pos -> level.getBlockState(pos).getBlock() instanceof DoubleGateBlock).count();
    }

    /** Both halves are gone and so many items lie around. */
    void gone(Block gate, int items, String how) {
        ok(halves() == 0, how + ": " + halves() + " halves are left");
        items(gate, items, how);
    }

    void items(Block gate, int expected, String how) {
        int count = level.getEntitiesOfClass(ItemEntity.class, region()).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(gate.asItem())).mapToInt(ItemStack::getCount).sum();
        ok(count == expected, how + ": " + count + " items instead of " + expected);
    }

    // ---- sounds and events ----

    void quiet() {
        AABB region = region();
        Recorder.HEARD.removeIf(heard -> region.contains(heard.pos()));
    }

    List<Object> heard() {
        AABB region = region();
        return Recorder.HEARD.stream().filter(heard -> region.contains(heard.pos())).map(Recorder.Heard::what).toList();
    }

    long heard(Object what) {
        return heard().stream().filter(heard -> heard == what).count();
    }

    void ok(boolean good, String message) {
        if (!good) {
            t.fail(message);
        }
    }
}
