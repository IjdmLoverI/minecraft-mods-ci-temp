package io.github.ijdmloveri.furnaceminecartfix.test.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ijdmloveri.furnaceminecartfix.test.Probe;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractMinecart.class)
abstract class AbstractMinecartMixin {
    @ModifyExpressionValue(method = "pushOtherMinecart", at = @At(value = "INVOKE", target = "Ljava/lang/Math;abs(D)D"))
    private double probe(double dot, AbstractMinecart other, double xa, double za) {
        return Probe.facing((AbstractMinecart) (Object) this, other, dot);
    }

    @Inject(method = "pushOtherMinecart", at = @At("HEAD"), cancellable = true)
    private void probeAlong(AbstractMinecart other, double xa, double za, CallbackInfo ci) {
        if (Probe.pushAlongRails((AbstractMinecart) (Object) this, other)) {
            ci.cancel();
        }
    }

    @Inject(method = "pushOtherMinecart", at = @At("RETURN"))
    private void probeCalm(AbstractMinecart other, double xa, double za, CallbackInfo ci) {
        Probe.calm((AbstractMinecart) (Object) this);
        Probe.calm(other);
    }

    @ModifyReturnValue(method = "getMaxSpeed", at = @At("RETURN"))
    private double probeSpeed(double speed) {
        AbstractMinecart self = (AbstractMinecart) (Object) this;
        return !self.isFurnace() && Probe.on(self, "slow") ? speed * 0.5 : speed;
    }
}
