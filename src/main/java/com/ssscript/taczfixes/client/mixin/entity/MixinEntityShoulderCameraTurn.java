package com.ssscript.taczfixes.client.mixin.entity;

import com.ssscript.taczfixes.client.util.dual.ThirdPersonGunCamera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class MixinEntityShoulderCameraTurn {
    @Inject(method = "turn(DD)V", at = @At("HEAD"), cancellable = true)
    private void taczfixes$turnShoulderCamera(double yRot, double xRot, CallbackInfo ci) {
        if (ThirdPersonGunCamera.turnShoulderCamera((Entity) (Object) this, yRot, xRot)) {
            ci.cancel();
        }
    }
}
