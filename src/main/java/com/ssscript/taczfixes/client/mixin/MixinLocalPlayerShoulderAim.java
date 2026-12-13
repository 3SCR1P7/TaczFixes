package com.ssscript.taczfixes.client.mixin;

import com.ssscript.taczfixes.client.util.dual.ThirdPersonGunCamera;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class MixinLocalPlayerShoulderAim {
    @Inject(method = "aiStep()V", at = @At("TAIL"))
    private void taczfixes$aimAtShoulderCrosshair(CallbackInfo ci) {
        ThirdPersonGunCamera.updatePlayerShoulderAim((LocalPlayer) (Object) this);
    }
}
