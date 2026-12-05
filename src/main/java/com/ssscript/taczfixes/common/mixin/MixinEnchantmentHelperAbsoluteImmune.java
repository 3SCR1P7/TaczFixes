package com.ssscript.taczfixes.common.mixin;

import com.ssscript.taczfixes.common.util.AbsoluteDamage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 破甲绝对伤害: 护甲上的 damage_immunity 附魔效果也不能免疫该伤害(无视无敌机制)。 */
@Mixin(EnchantmentHelper.class)
public class MixinEnchantmentHelperAbsoluteImmune {

    @Inject(method = "isImmuneToDamage", at = @At("HEAD"), cancellable = true)
    private static void taczfixes$absoluteNotImmune(ServerLevel level, LivingEntity entity, DamageSource source,
                                                    CallbackInfoReturnable<Boolean> cir) {
        if (AbsoluteDamage.isAbsolute(source)) {
            cir.setReturnValue(false);
        }
    }
}
