package io.github.ijdmloveri.doublegates.standin;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * Test only, not in the jar: a player without a client for tools/server. The console says what it does: "standin place [pos]" clicks with an oak
 * double fence gate on the floor below, "standin click [pos]" with an empty hand, "standin break [pos]" breaks a block. It looks north and is no operator.
 */
public final class StandIn {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static ServerPlayer player;

    private StandIn() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = Commands.literal("standin");
        for (String what : new String[] {"place", "click", "break"}) {
            root.then(Commands.literal(what).then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
                act(c.getSource().getLevel(), what, BlockPosArgument.getBlockPos(c, "pos"));
                return 1;
            })));
        }
        dispatcher.register(root);
    }

    private static void act(ServerLevel level, String what, BlockPos pos) {
        if (player == null) {
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "standin"), false);
            player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        }
        player.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.5, 180, 0);
        ItemStack stack = what.equals("place")
                ? new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("double_gates", "oak_double_fence_gate")), 5) : ItemStack.EMPTY;
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        String result;
        if (what.equals("break")) {
            result = String.valueOf(player.gameMode.destroyBlock(pos));
        } else {
            BlockPos target = what.equals("place") ? pos.below() : pos;
            // 0.4 to the right, which is east
            Vec3 at = what.equals("place") ? Vec3.atBottomCenterOf(pos).add(0.4, 0, 0) : Vec3.atCenterOf(pos);
            InteractionResult used = player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(at, Direction.UP, target, false));
            result = used.consumesAction() + ", items left " + stack.getCount();
        }
        LOGGER.info("[standin] {} {}: {}", what, pos.toShortString(), result);
    }
}
