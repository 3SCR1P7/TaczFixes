package com.ssscript.taczfixes.common.mixin;

import com.tacz.guns.api.item.IGun;
import moze_intel.projecte.api.ItemInfo;
import moze_intel.projecte.emc.components.processor.DamageProcessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Let the TaCZ ProjectE processor handle gun durability when GunsmithLib is installed. */
@Pseudo
@Mixin(value = DamageProcessor.class, remap = false)
public abstract class MixinProjectEDamageProcessorGunCompatibility {

    @Inject(method = "recalculateEMC", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$deferGunDurability(ItemInfo info, long currentEMC,
                                              CallbackInfoReturnable<Long> cir) {
        if (info.getItem().value() instanceof IGun) {
            cir.setReturnValue(currentEMC);
        }
    }
}
