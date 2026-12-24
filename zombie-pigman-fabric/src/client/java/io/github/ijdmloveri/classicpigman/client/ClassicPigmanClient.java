package io.github.ijdmloveri.classicpigman.client;

import io.github.ijdmloveri.classicpigman.ClassicPigman;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.entity.EntityRenderers;

public final class ClassicPigmanClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(ClassicPigman.ZOMBIE_PIGMAN, ZombiePigmanRenderer::new);
    }
}
