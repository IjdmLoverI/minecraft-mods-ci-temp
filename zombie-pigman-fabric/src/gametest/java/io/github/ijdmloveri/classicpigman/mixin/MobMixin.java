package io.github.ijdmloveri.classicpigman.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ijdmloveri.classicpigman.OtherMod;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
abstract class MobMixin {
    @Inject(method = "finalizeSpawn", at = @At("HEAD"))
    private void classicpigman$finalizeSpawn(CallbackInfoReturnable<SpawnGroupData> info,
            @Local(argsOnly = true) EntitySpawnReason reason, @Local(argsOnly = true) @Nullable SpawnGroupData groupData) {
        OtherMod.finalizeSpawn((Mob) (Object) this, reason, groupData);
    }

    /** Another mod that refuses a target leaves the old one. */
    @WrapMethod(method = "setTarget")
    private void classicpigman$target(@Nullable LivingEntity target, Operation<Void> original) {
        LivingEntity changed = OtherMod.target((Mob) (Object) this, target);
        if (changed != null || target == null) {
            original.call(changed);
        }
    }
}
