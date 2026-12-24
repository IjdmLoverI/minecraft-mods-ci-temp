package io.github.ijdmloveri.furnaceminecartfix.test;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

/** Holds a piece of coal and clicks. Forge has no FakePlayer any more. */
final class TestPlayer extends Player {
    TestPlayer(ServerLevel level) {
        super(level, new GameProfile(new UUID(0, 1), "test"));
    }

    @Override
    public GameType gameMode() {
        return GameType.SURVIVAL;
    }
}
