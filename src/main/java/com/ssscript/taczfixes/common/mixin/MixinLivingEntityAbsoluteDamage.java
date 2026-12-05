package com.ssscript.taczfixes.common.mixin;

import com.ssscript.taczfixes.common.util.AbsoluteDamage;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 破甲绝对伤害: 在 {@link LivingEntity#hurt} / {@link LivingEntity#actuallyHurt} 中跳过
 * Neoforge 的减伤/限伤事件钩子与伤害吸收, 使 taczfixes:bullet_absolute 的伤害原样扣除。
 */
@Mixin(LivingEntity.class)
public class MixinLivingEntityAbsoluteDamage {

    @Redirect(method = "hurt",
            at = @At(value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/common/CommonHooks;onEntityIncomingDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/neoforged/neoforge/common/damagesource/DamageContainer;)Z"))
    private static boolean taczfixes$skipIncomingDamage(LivingEntity entity, DamageContainer container) {
        if (AbsoluteDamage.isBypassing()) {
            return false;
        }
        return CommonHooks.onEntityIncomingDamage(entity, container);
    }

    @Redirect(method = "actuallyHurt",
            at = @At(value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/common/CommonHooks;onLivingDamagePre(Lnet/minecraft/world/entity/LivingEntity;Lnet/neoforged/neoforge/common/damagesource/DamageContainer;)F"))
    private static float taczfixes$skipLivingDamagePre(LivingEntity entity, DamageContainer container) {
        if (AbsoluteDamage.isBypassing()) {
            return container.getNewDamage();
        }
        return CommonHooks.onLivingDamagePre(entity, container);
    }

    @Redirect(method = "actuallyHurt",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;getAbsorptionAmount()F",
                    ordinal = 0))
    private float taczfixes$skipAbsorption(LivingEntity entity) {
        return AbsoluteDamage.isBypassing() ? 0.0F : entity.getAbsorptionAmount();
    }
}
