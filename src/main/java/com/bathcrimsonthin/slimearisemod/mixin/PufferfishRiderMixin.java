package com.bathcrimsonthin.slimearisemod.mixin;

import com.bathcrimsonthin.slimearisemod.entity.PufferfishSlimeEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Pufferfish.class)
public abstract class PufferfishRiderMixin {

    @Inject(method = "touch", at = @At("HEAD"), cancellable = true)
    private void slimearisemod$cancelRiderMobTouch(Mob mob, CallbackInfo ci) {
        Pufferfish self = (Pufferfish) (Object) this;
        if (self.getVehicle() instanceof PufferfishSlimeEntity) {
            ci.cancel();
        }
    }

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void slimearisemod$cancelRiderPlayerTouch(Player player, CallbackInfo ci) {
        Pufferfish self = (Pufferfish) (Object) this;
        if (self.getVehicle() instanceof PufferfishSlimeEntity) {
            ci.cancel();
        }
    }
}