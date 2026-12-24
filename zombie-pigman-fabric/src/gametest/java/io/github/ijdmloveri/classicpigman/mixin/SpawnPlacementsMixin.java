package io.github.ijdmloveri.classicpigman.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ijdmloveri.classicpigman.OtherMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpawnPlacements.class)
abstract class SpawnPlacementsMixin {
    @ModifyReturnValue(method = "checkSpawnRules", at = @At("RETURN"))
    private static boolean classicpigman$rule(boolean original, @Local(argsOnly = true) EntityType<?> type) {
        return original && OtherMod.ruleAllows(type);
    }
}
