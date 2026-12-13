package com.ssscript.taczfixes.client.mixin.player;

import com.ssscript.taczfixes.client.util.dual.ThirdPersonGunCamera;
import com.tacz.guns.network.message.ClientMessagePlayerShoot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientMessagePlayerShoot.class, remap = false)
public abstract class MixinClientMessagePlayerShootShoulderAim {
    @Inject(method = "<init>(JF)V", at = @At("RETURN"), remap = false)
    private void taczfixes$sendShoulderAimBeforeShot(long timestamp, float chargeProgress, CallbackInfo ci) {
        ThirdPersonGunCamera.sendCachedShoulderShotRotation();
    }
}
