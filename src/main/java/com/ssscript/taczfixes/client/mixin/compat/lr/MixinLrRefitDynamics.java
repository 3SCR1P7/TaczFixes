package com.ssscript.taczfixes.client.mixin.compat.lr;

import com.tacz.guns.client.event.FirstPersonRenderGunEvent;
import com.tacz.guns.util.math.SecondOrderDynamics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = FirstPersonRenderGunEvent.class, remap = false)
public interface MixinLrRefitDynamics {
    @Accessor("REFIT_OPENING_DYNAMICS")
    static SecondOrderDynamics taczfixes$openingDynamics() {
        throw new AssertionError();
    }
}
