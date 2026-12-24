package io.github.ijdmloveri.doublegates.standin;

import io.github.ijdmloveri.doublegates.DoubleGates;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;

@Mod(DoubleGates.ID + "_standin")
public final class StandInForge {
    public StandInForge() {
        RegisterCommandsEvent.BUS.addListener(event -> StandIn.register(event.getDispatcher()));
    }
}
