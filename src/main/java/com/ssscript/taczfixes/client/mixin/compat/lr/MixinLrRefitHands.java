package com.ssscript.taczfixes.client.mixin.compat.lr;

import com.ssscript.taczfixes.client.screen.LrRecolorScreen;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BedrockAnimatedModel.class, remap = false)
public abstract class MixinLrRefitHands {
    @Inject(method = "getRenderHand", at = @At("HEAD"), cancellable = true)
    private void taczfixes$hidePreviewHands(CallbackInfoReturnable<Boolean> cir) {
        if (LrRecolorScreen.isPreview((BedrockAnimatedModel) (Object) this)) cir.setReturnValue(false);
    }
}
