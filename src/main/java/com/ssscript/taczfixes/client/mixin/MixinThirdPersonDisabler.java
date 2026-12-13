package com.ssscript.taczfixes.client.mixin;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.client.util.dual.ThirdPersonGunCamera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Options.class)
public class MixinThirdPersonDisabler {
    @Shadow private CameraType cameraType;

    @Inject(method = "getCameraType", at = @At("HEAD"), cancellable = true)
    private void taczfixes$useFirstPersonWhileAiming(CallbackInfoReturnable<CameraType> cir) {
        if (this.cameraType == CameraType.THIRD_PERSON_BACK && ThirdPersonGunCamera.shouldForceFirstPerson()) {
            cir.setReturnValue(CameraType.FIRST_PERSON);
        }
    }

    @Inject(method = "setCameraType", at = @At("HEAD"), cancellable = true)
    private void taczfixes$disableThirdPerson(CameraType type, CallbackInfo ci) {
        if (Config.DISABLE_THIRD_PERSON.get() && type != CameraType.FIRST_PERSON) {
            ci.cancel();
        }
    }
}
