package com.ssscript.taczfixes.common.mixin;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RangedAttribute.class)
public abstract class MixinRangedAttributeGunsmithRpm {
    private static final String GUNSMITH_RPM_DESCRIPTION_ID = "attribute.name.gunsmithlib.rpm";

    @Inject(method = "sanitizeValue", at = @At("HEAD"), cancellable = true)
    private void taczfixes$allowGunsmithRpmAbove1200(double value, CallbackInfoReturnable<Double> cir) {
        RangedAttribute attribute = (RangedAttribute) (Object) this;
        if (GUNSMITH_RPM_DESCRIPTION_ID.equals(attribute.getDescriptionId())) {
            cir.setReturnValue(Math.max(value, attribute.getMinValue()));
        }
    }
}
