package com.ssscript.taczfixes.client.mixin;

import com.ssscript.taczfixes.common.util.BlindFire;
import com.ssscript.taczfixes.client.util.dual.ThirdPersonGunCamera;
import com.tacz.guns.compat.shouldersurfing.ShoulderSurfingCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ShoulderSurfingCompat.class, remap = false)
public class MixinShoulderSurfingCrosshair {
    @Inject(method = "showCrosshair", at = @At("HEAD"), cancellable = true, remap = false)
    private static void taczfixes$showGunShoulderCrosshair(CallbackInfoReturnable<Boolean> cir) {
        if (BlindFire.isActive(net.minecraft.client.Minecraft.getInstance().player)) {
            cir.setReturnValue(false);
        } else if (ThirdPersonGunCamera.shouldUseShoulderView()) {
            cir.setReturnValue(true);
        }
    }
}
