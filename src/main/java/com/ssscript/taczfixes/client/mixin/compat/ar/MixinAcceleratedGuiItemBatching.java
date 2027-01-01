package com.ssscript.taczfixes.client.mixin.compat.ar;

import com.ssscript.taczfixes.common.config.Config;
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
        if (Config.SPECS.get("compat").isLoaded() && Config.DISABLE_AR_GUI_ITEM_BATCHING.get()) {
            result.setReturnValue(false);
        }
    }
}
