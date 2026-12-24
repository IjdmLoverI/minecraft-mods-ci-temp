package io.github.ijdmloveri.doublegates.test.mixin;

import io.github.ijdmloveri.doublegates.test.Recorder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the tests hear the sounds and game events, and forbid places to players as spawn protection does. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V", at = @At("HEAD"))
    private void doublegates$sound(Entity except, double x, double y, double z, Holder<SoundEvent> sound, SoundSource source, float volume, float pitch,
            long seed, CallbackInfo info) {
        Recorder.HEARD.add(new Recorder.Heard(new Vec3(x, y, z), sound.value()));
    }

    @Inject(method = "gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V", at = @At("HEAD"))
    private void doublegates$event(Holder<GameEvent> event, Vec3 pos, GameEvent.Context context, CallbackInfo info) {
        Recorder.HEARD.add(new Recorder.Heard(pos, event.value()));
    }

    @Inject(method = "mayInteract", at = @At("HEAD"), cancellable = true)
    private void doublegates$protect(Entity entity, BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        if (Recorder.FORBIDDEN.contains(pos)) {
            info.setReturnValue(false);
        }
    }
}
