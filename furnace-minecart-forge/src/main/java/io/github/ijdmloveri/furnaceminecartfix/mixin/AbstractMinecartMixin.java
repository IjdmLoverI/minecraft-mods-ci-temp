package io.github.ijdmloveri.furnaceminecartfix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ijdmloveri.furnaceminecartfix.Link;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractMinecart.class)
abstract class AbstractMinecartMixin {
    /** How much this cart faces the other one, 0 to 1; under 0.8 vanilla stops here. Only changed if the two become a train. */
    @ModifyExpressionValue(method = "pushOtherMinecart", at = @At(value = "INVOKE", target = "Ljava/lang/Math;abs(D)D"))
    private double furnaceminecartfix$placed(double facing, AbstractMinecart other, double xa, double za) {
        return facing < Link.FACING && Link.onContactBeforeFirstMove((AbstractMinecart) (Object) this, other) ? 1.0 : facing;
    }

    /**
     * Vanilla first decides whether two carts push each other at all, then asks which of them is a furnace cart to hand over the
     * speed. The first isFurnace() is the point in between: the pair is accepted and nothing has changed yet.
     */
    @Inject(method = "pushOtherMinecart", cancellable = true, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/entity/vehicle/minecart/AbstractMinecart;isFurnace()Z"))
    private void furnaceminecartfix$contact(AbstractMinecart other, double xa, double za, CallbackInfo ci) {
        if (Link.onContact((AbstractMinecart) (Object) this, other)) {
            ci.cancel();
        }
    }
}
