package com.ssscript.taczfixes.client.mixin.compat.pa;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ssscript.taczfixes.client.util.dual.DualWieldAnimatorContext;
import com.ssscript.taczfixes.client.util.dual.ThirdPersonAnimationTracker;
import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.ref.WeakReference;

@Mixin(targets = "com.tacz.guns.compat.playeranimator.animation.PlayerAnimationLayer", remap = false)
public abstract class MixinPlayerAnimationLayer {
    @Unique
    private WeakReference<BedrockGunModel> taczfixes$actionModel;
    @Unique
    private WeakReference<LivingEntity> taczfixes$actor;

    @Inject(method = {"replaceAnimationWithFade", "setAnimationImmediately"}, at = @At("HEAD"))
    private void taczfixes$onAnimationChanged(CallbackInfo callback) {
        var action = DualWieldAnimatorContext.action();
        taczfixes$actor = action == null ? null : new WeakReference<>(action.player());
        taczfixes$actionModel = action == null ? null : new WeakReference<>(action.model());
    }

    // Suppress only the tracked bones in this weapon action. Keep torso and locomotion layers.
    @ModifyExpressionValue(method = "get3DTransform", at = @At(value = "INVOKE",
            target = "Ljava/util/function/BooleanSupplier;getAsBoolean()Z"), remap = false)
    private boolean taczfixes$skipDuplicateAction(boolean suppressed, String modelName) {
        if (suppressed || taczfixes$actor == null) return suppressed;
        return switch (modelName) {
            case "head" -> ThirdPersonAnimationTracker.tracksHeadAction(taczfixes$actor.get(), taczfixes$actionModel.get());
            case "rightArm", "leftArm", "rightItem", "leftItem" -> ThirdPersonAnimationTracker.tracksAction(
                    taczfixes$actor.get(), taczfixes$actionModel.get(), modelName.startsWith("right"));
            default -> false;
        };
    }
}
