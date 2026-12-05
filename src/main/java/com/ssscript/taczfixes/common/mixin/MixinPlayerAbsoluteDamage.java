package com.ssscript.taczfixes.common.mixin;

import com.ssscript.taczfixes.common.util.AbsoluteDamage;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 破甲绝对伤害: Player 重写了 actuallyHurt, 需要单独跳过减伤事件与伤害吸收。 */
@Mixin(Player.class)
public class MixinPlayerAbsoluteDamage {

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
                    target = "Lnet/minecraft/world/entity/player/Player;getAbsorptionAmount()F",
                    ordinal = 0))
    private float taczfixes$skipAbsorption(Player player) {
        return AbsoluteDamage.isBypassing() ? 0.0F : player.getAbsorptionAmount();
    }
}
