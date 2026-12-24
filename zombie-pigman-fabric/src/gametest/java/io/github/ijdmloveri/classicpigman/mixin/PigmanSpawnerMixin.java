package io.github.ijdmloveri.classicpigman.mixin;

import io.github.ijdmloveri.classicpigman.OtherMod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "io.github.ijdmloveri.classicpigman.PigmanSpawner")
abstract class PigmanSpawnerMixin {
    @Inject(method = "spawnGroup", at = @At("HEAD"))
    private static void classicpigman$attempt(CallbackInfoReturnable<?> info) {
        OtherMod.attempt();
    }
}
