package io.github.ijdmloveri.classicpigman.mixin;

import io.github.ijdmloveri.classicpigman.OtherMod;
import java.util.List;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
    @Shadow @Final private ServerLevel level;

    @Inject(method = "collectSpawningChunks", at = @At("TAIL"))
    private void classicpigman$chunk(List<LevelChunk> chunks, CallbackInfo info) {
        LevelChunk chunk = OtherMod.spawningChunk(this.level);
        if (chunk != null) {
            chunks.add(chunk);
        }
    }
}
