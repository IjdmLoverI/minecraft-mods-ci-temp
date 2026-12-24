package io.github.ijdmloveri.classicpigman.client;

import io.github.ijdmloveri.classicpigman.ClassicPigman;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ClassicPigman.ID, value = Dist.CLIENT)
public final class ClassicPigmanClient {
    private ClassicPigmanClient() {}

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ClassicPigman.ZOMBIE_PIGMAN.get(), ZombiePigmanRenderer::new);
    }
}
