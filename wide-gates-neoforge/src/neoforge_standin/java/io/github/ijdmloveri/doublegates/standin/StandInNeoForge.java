package io.github.ijdmloveri.doublegates.standin;

import io.github.ijdmloveri.doublegates.DoubleGates;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod(DoubleGates.ID + "_standin")
public final class StandInNeoForge {
    public StandInNeoForge() {
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> StandIn.register(event.getDispatcher()));
    }
}
