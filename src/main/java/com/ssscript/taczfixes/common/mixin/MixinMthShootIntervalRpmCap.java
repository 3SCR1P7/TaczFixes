package com.ssscript.taczfixes.common.mixin;

import com.ssscript.taczfixes.common.util.ShootIntervalClampScope;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mth.class)
public abstract class MixinMthShootIntervalRpmCap {
    @Inject(method = "clamp(III)I", at = @At("HEAD"), cancellable = true)
    private static void taczfixes$removeShootIntervalRpmCap(
            int value, int min, int max, CallbackInfoReturnable<Integer> cir) {
        if (ShootIntervalClampScope.isActive() && max == 1200) {
            cir.setReturnValue(Math.max(value, min));
        }
    }
}
