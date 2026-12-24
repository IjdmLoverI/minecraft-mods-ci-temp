package io.github.ijdmloveri.furnaceminecartfix.test.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The test server switches the minecart experiment off; this keeps it on for the experimental runs. */
@Mixin(GameTestServer.class)
abstract class GameTestServerMixin {
    @WrapOperation(method = "<clinit>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/flag/FeatureFlagSet;subtract(Lnet/minecraft/world/flag/FeatureFlagSet;)Lnet/minecraft/world/flag/FeatureFlagSet;"))
    private static FeatureFlagSet keepMinecarts(FeatureFlagSet all, FeatureFlagSet off, Operation<FeatureFlagSet> original) {
        return original.call(all, FeatureFlagSet.of(FeatureFlags.REDSTONE_EXPERIMENTS));
    }
}
