package io.github.ijdmloveri.furnaceminecartfix.mixin;

import io.github.ijdmloveri.furnaceminecartfix.Link;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartBehavior;
import net.minecraft.world.entity.vehicle.minecart.OldMinecartBehavior;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla still moves the cart and does everything a rail does; a pulled cart only gets another length of its step. */
@Mixin(OldMinecartBehavior.class)
abstract class OldMinecartBehaviorMixin extends MinecartBehavior {
    /** Set while a pulled cart moves, null for every other cart. */
    @Unique
    private @Nullable Link furnaceminecartfix$link;

    private OldMinecartBehaviorMixin(AbstractMinecart minecart) {
        super(minecart);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void furnaceminecartfix$before(CallbackInfo ci) {
        this.furnaceminecartfix$link = Link.beforeMove(this.minecart);
    }

    /** Forge has moved this call out of moveAlongTrack into a method of its own, which only moveAlongTrack calls. */
    @ModifyArg(method = "moveMinecartOnRail", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/vehicle/minecart/AbstractMinecart;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private Vec3 furnaceminecartfix$step(Vec3 step) {
        return this.furnaceminecartfix$link == null ? step : this.furnaceminecartfix$link.step(this.minecart, step);
    }

    @Inject(method = "moveAlongTrack", at = @At("RETURN"))
    private void furnaceminecartfix$after(CallbackInfo ci) {
        if (this.furnaceminecartfix$link != null) {
            this.furnaceminecartfix$link.afterMove(this.minecart);
            // Another mod may move the cart a second time in this tick. That move is vanilla.
            this.furnaceminecartfix$link = null;
        }
    }
}
