package com.ssscript.taczfixes.client.mixin;

import com.tacz.guns.util.math.SecondOrderDynamics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = com.tacz.guns.client.event.FirstPersonRenderGunEvent.class, remap = false)
public interface MixinFirstPersonRenderGunEventAccessor {
    @Accessor(value = "AIMING_DYNAMICS", remap = false)
    static SecondOrderDynamics taczfixes$getAimingDynamics() {
        throw new AssertionError();
    }
}
