package io.github.ijdmloveri.classicpigman.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.ijdmloveri.classicpigman.OtherMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(NaturalSpawner.class)
abstract class NaturalSpawnerMixin {
    @WrapMethod(method = "isValidPositionForMob")
    private static boolean classicpigman$position(ServerLevel level, Mob mob, double distance, Operation<Boolean> original) {
        return OtherMod.positionAllows(mob) && original.call(level, mob, distance);
    }
}
