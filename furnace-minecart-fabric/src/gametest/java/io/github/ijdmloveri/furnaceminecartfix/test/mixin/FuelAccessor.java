package io.github.ijdmloveri.furnaceminecartfix.test.mixin;

import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets a test start with little fuel. */
@Mixin(MinecartFurnace.class)
public interface FuelAccessor {
    @Accessor("fuel")
    void setFuelTicks(int fuel);

    @Accessor("fuel")
    int getFuelTicks();
}
