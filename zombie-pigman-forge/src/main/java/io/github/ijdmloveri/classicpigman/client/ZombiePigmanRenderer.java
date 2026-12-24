package io.github.ijdmloveri.classicpigman.client;

import io.github.ijdmloveri.classicpigman.ClassicPigman;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.resources.Identifier;

/** The game's own zombie model with the pigman skin. */
public class ZombiePigmanRenderer extends ZombieRenderer {
    private static final Identifier ADULT = ClassicPigman.id("textures/entity/zombie_pigman.png");
    private static final Identifier BABY = ClassicPigman.id("textures/entity/zombie_pigman_baby.png");

    public ZombiePigmanRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public Identifier getTextureLocation(ZombieRenderState state) {
        return state.isBaby ? BABY : ADULT;
    }
}
