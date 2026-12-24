package io.github.ijdmloveri.furnaceminecartfix.test.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartBehavior;
import net.minecraft.world.entity.vehicle.minecart.OldMinecartBehavior;
import net.minecraft.world.level.block.BaseRailBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** -Pbreak=twice: another mod that moves every cart twice in one tick. */
@Mixin(OldMinecartBehavior.class)
abstract class SecondMoveMixin extends MinecartBehavior {
    private SecondMoveMixin(AbstractMinecart minecart) {
        super(minecart);
    }

    @Shadow
    public abstract void moveAlongTrack(ServerLevel level);

    @Inject(method = "tick", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/entity/vehicle/minecart/OldMinecartBehavior;moveAlongTrack(Lnet/minecraft/server/level/ServerLevel;)V"))
    private void moveAgain(CallbackInfo ci) {
        if (BaseRailBlock.isRail(this.level().getBlockState(this.minecart.getCurrentBlockPosOrRailBelow()))) {
            this.moveAlongTrack((ServerLevel) this.level());
        }
    }
}
