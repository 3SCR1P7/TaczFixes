package com.ssscript.taczfixes.client.mixin.compat.ar;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.github.argon4w.acceleratedrendering.features.items.AcceleratedItemRenderingFeature", remap = false)
public abstract class MixinAcceleratedGuiItemBatching {
    @Inject(method = "shouldUseGuiItemBatching()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private static void taczfixes$disableGuiItemBatching(CallbackInfoReturnable<Boolean> result) {
        result.setReturnValue(false);
    }
}
