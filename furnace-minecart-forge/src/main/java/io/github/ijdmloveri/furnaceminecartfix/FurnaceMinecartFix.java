package io.github.ijdmloveri.furnaceminecartfix;

import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fml.common.Mod;

@Mod(FurnaceMinecartFix.ID)
public final class FurnaceMinecartFix {
    public static final String ID = "furnaceminecartfix";

    public FurnaceMinecartFix() {
        AttachCapabilitiesEvent.Entities.BUS.addListener(event -> {
            if (event.getObject() instanceof AbstractMinecart cart) {
                event.addCapability(SavedLink.ID, SavedLink.create(cart));
            }
        });
    }
}
