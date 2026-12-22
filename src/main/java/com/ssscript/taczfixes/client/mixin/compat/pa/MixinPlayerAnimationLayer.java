package com.ssscript.taczfixes.client.mixin.compat.pa;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ssscript.taczfixes.client.util.dual.DualWieldAnimatorContext;
import com.ssscript.taczfixes.client.util.dual.ThirdPersonAnimationTracker;
import com.tacz.guns.client.model.BedrockGunModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.ref.WeakReference;

@Mixin(targets = "com.tacz.guns.compat.playeranimator.animation.PlayerAnimationLayer", remap = false)
public abstract class MixinPlayerAnimationLayer {
    @Unique
    private WeakReference<BedrockGunModel> taczfixes$reloadModel;

    @Inject(method = {"replaceAnimationWithFade", "setAnimationImmediately"}, at = @At("HEAD"))
    private void taczfixes$onAnimationChanged(CallbackInfo callback) {
        BedrockGunModel model = DualWieldAnimatorContext.reloadModel();
        taczfixes$reloadModel = model == null ? null : new WeakReference<>(model);
    }

    // Keep the looping hold pose as the anchor. The tracked gun already carries
    // the reload rotation, including when the camera switches mid-animation.
    @ModifyExpressionValue(method = "get3DTransform", at = @At(value = "INVOKE",
            target = "Ljava/util/function/BooleanSupplier;getAsBoolean()Z"), remap = false)
    private boolean taczfixes$skipDuplicateReload(boolean suppressed, String modelName) {
        if (suppressed || taczfixes$reloadModel == null) return suppressed;
        return switch (modelName) {
            case "rightArm", "leftArm", "rightItem", "leftItem" ->
                    ThirdPersonAnimationTracker.tracksReloadModel(taczfixes$reloadModel.get());
            default -> false;
        };
    }
}
