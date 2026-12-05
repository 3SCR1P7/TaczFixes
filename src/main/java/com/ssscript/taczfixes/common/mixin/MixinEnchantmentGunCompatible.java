package com.ssscript.taczfixes.common.mixin;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.GunEnchantmentHelper;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Enchantment.class)
public class MixinEnchantmentGunCompatible {

    @Inject(method = "areCompatible", at = @At("HEAD"), cancellable = true)
    private static void taczfixes$allowGunConflicts(Holder<Enchantment> first, Holder<Enchantment> second,
                                                    CallbackInfoReturnable<Boolean> cir) {
        if (!GunEnchantmentHelper.isGunEnchanting()) {
            return;
        }
        if (Config.GUN_ENCHANT_IGNORE_CONFLICT.get()) {
            cir.setReturnValue(true);
            return;
        }
        // 风爆/致密/破甲 三者在枪械上互不冲突(原版里致密与破甲同属 exclusive_set/damage)。
        if (GunEnchantmentHelper.isMaceGunCompatible(first, second)) {
            cir.setReturnValue(true);
        }
    }
}
