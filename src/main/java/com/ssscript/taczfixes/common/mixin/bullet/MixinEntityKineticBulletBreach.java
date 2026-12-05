package com.ssscript.taczfixes.common.mixin.bullet;

import com.ssscript.taczfixes.common.util.AbsoluteDamage;
import com.ssscript.taczfixes.common.util.GunBulletEnchants;
import com.ssscript.taczfixes.common.util.WindBurstHelper;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 风爆 / 破甲 的命中结算。
 *
 * <ul>
 *   <li>风爆: 每次命中实体时按概率触发原版风爆爆炸(见 {@link WindBurstHelper});</li>
 *   <li>破甲: 把 L/(L+2) 比例的子弹伤害改用 taczfixes:bullet_absolute 独立结算,
 *       其余部分保持 TaCZ 原有的「非穿甲 + 穿甲」两段结算。</li>
 * </ul>
 */
@Mixin(EntityKineticBullet.class)
public class MixinEntityKineticBulletBreach {
    @Shadow(remap = false)
    private float armorIgnore;

    @Inject(method = "tacAttackEntity", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$windBurstAndBreach(EntityKineticBullet.MaybeMultipartEntity parts, float damage,
                                              Pair<DamageSource, DamageSource> sources, CallbackInfo ci) {
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        GunBulletEnchants enchants = (GunBulletEnchants) (Object) this;
        if (bullet.getOwner() instanceof LivingEntity shooter) {
            WindBurstHelper.tryTrigger(bullet, shooter, parts.hitPart().position());
        }
        float ratio = enchants.taczfixes$breachAbsoluteRatio();
        if (ratio <= 0.0F || damage <= 0.0F) {
            return;
        }
        float absoluteDamage = damage * ratio;
        float normalDamage = damage - absoluteDamage;
        float armorIgnorePercent = Mth.clamp(this.armorIgnore, 0.0F, 1.0F);
        // 前段保持 TaCZ 原逻辑, 只是按 (1 - 破甲比例) 缩放。
        parts.core().invulnerableTime = 0;
        parts.hitPart().hurt(sources.getLeft(), normalDamage * (1.0F - armorIgnorePercent));
        parts.core().invulnerableTime = 0;
        parts.hitPart().hurt(sources.getRight(), normalDamage * armorIgnorePercent);
        // 后段: 绝对伤害, 无视护甲/抗性/保护/无敌帧/伤害吸收等一切减伤与限伤机制。
        DamageSource absoluteSource = AbsoluteDamage.source(bullet.registryAccess(), bullet, bullet.getOwner());
        AbsoluteDamage.hurt(parts.hitPart(), absoluteSource, absoluteDamage);
        ci.cancel();
    }
}
