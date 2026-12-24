package io.github.ijdmloveri.furnaceminecartfix.test.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.ijdmloveri.furnaceminecartfix.test.Probe;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartBehavior;
import net.minecraft.world.entity.vehicle.minecart.OldMinecartBehavior;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(OldMinecartBehavior.class)
abstract class OldMinecartBehaviorMixin extends MinecartBehavior {
    private OldMinecartBehaviorMixin(AbstractMinecart minecart) {
        super(minecart);
    }

    @WrapOperation(method = "pushAndPickupEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/AABB;inflate(DDD)Lnet/minecraft/world/phys/AABB;"))
    private AABB probe(AABB box, double x, double y, double z, Operation<AABB> original) {
        double r = Probe.on(this.minecart, "reach") ? 0.8 : x;
        return original.call(box, r, Probe.on(this.minecart, "tall") ? 0.8 : y, r);
    }
}
