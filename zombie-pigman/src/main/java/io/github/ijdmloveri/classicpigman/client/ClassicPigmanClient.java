package io.github.ijdmloveri.classicpigman.client;

import io.github.ijdmloveri.classicpigman.ClassicPigman;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = ClassicPigman.ID, value = Dist.CLIENT)
public final class ClassicPigmanClient {
    private ClassicPigmanClient() {}

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ClassicPigman.ZOMBIE_PIGMAN.get(), ZombiePigmanRenderer::new);
    }
}
