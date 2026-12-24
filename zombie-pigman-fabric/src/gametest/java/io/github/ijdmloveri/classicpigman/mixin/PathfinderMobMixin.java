package io.github.ijdmloveri.classicpigman.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ijdmloveri.classicpigman.OtherMod;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PathfinderMob.class)
abstract class PathfinderMobMixin {
    @ModifyReturnValue(method = "checkSpawnRules", at = @At("RETURN"))
    private boolean classicpigman$mob(boolean original) {
        return original && OtherMod.mobAllows((Mob) (Object) this);
    }
}
