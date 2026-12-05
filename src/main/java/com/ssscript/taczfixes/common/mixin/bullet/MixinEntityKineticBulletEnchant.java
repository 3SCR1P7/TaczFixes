package com.ssscript.taczfixes.common.mixin.bullet;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.util.GunBulletEnchants;
import com.ssscript.taczfixes.common.util.GunEnchantmentHelper;
import com.ssscript.taczfixes.common.util.GunEnchantmentUtil;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityKineticBullet.class)
public class MixinEntityKineticBulletEnchant implements GunBulletEnchants {
    @Shadow(remap = false)
    private int pierce;
    @Shadow(remap = false)
    private float knockback;
    @Shadow(remap = false)
    private boolean igniteEntity;
    @Shadow(remap = false)
    private int igniteEntityTime;
    @Shadow(remap = false)
    private float gravity;
    @Shadow(remap = false)
    private float friction;

    /** 致密: 子弹伤害倍率(1 + 每级16%), 生成时固化。 */
    @Unique
    private float taczfixes$densityDamageFactorValue = 1.0F;
    /** 破甲: 绝对伤害比例 L/(L+2), 生成时固化。 */
    @Unique
    private float taczfixes$breachAbsoluteRatioValue;
    /** 风爆: 附魔等级, 生成时固化。 */
    @Unique
    private int taczfixes$windBurstLevelValue;

    @Override
    public float taczfixes$densityDamageFactor() {
        return this.taczfixes$densityDamageFactorValue > 0.0F ? this.taczfixes$densityDamageFactorValue : 1.0F;
    }

    @Override
    public float taczfixes$breachAbsoluteRatio() {
        return Math.max(this.taczfixes$breachAbsoluteRatioValue, 0.0F);
    }

    @Override
    public int taczfixes$windBurstLevel() {
        return Math.max(this.taczfixes$windBurstLevelValue, 0);
    }

    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;ZLcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;)V", at = @At("TAIL"), remap = false)
    private void taczfixes$applyBulletEnchants(EntityType<? extends Projectile> type, Level worldIn, LivingEntity throwerIn,
                                               ItemStack gunItem, ResourceLocation ammoId, ResourceLocation gunId,
                                               ResourceLocation gunDisplayId, boolean isTracerAmmo,
                                               GunData gunData, BulletData bulletData, CallbackInfo ci) {
        this.taczfixes$densityDamageFactorValue = 1.0F;
        this.taczfixes$breachAbsoluteRatioValue = 0.0F;
        this.taczfixes$windBurstLevelValue = 0;
        if (gunItem.isEmpty()) {
            return;
        }
        int piercing = GunEnchantmentHelper.getLevel(gunItem, Enchantments.PIERCING);
        if (piercing > 0) {
            this.pierce += piercing * Config.ENCH_PIERCE_PER_LEVEL.get();
        }
        int punch = GunEnchantmentHelper.getLevel(gunItem, Enchantments.PUNCH);
        if (punch > 0) {
            double mult = Config.ENCH_PUNCH_BULLET_KNOCKBACK_MULT.get() * punch;
            double flat = Config.ENCH_PUNCH_BULLET_KNOCKBACK_FLAT.get() * punch;
            this.knockback = (float) (this.knockback * (1.0 + mult) + flat);
        }
        int flame = GunEnchantmentHelper.getLevel(gunItem, Enchantments.FLAME);
        if (flame > 0) {
            this.igniteEntity = true;
            this.igniteEntityTime += flame * Config.ENCH_FLAME_IGNITE_TICKS.get();
        }
        // 致密: 重力 +0.02/级, 伤害 +16%/级(初速在 doBulletSpread 里按开火那只手缩放)。
        int density = GunEnchantmentHelper.getLevel(gunItem, Enchantments.DENSITY);
        if (density > 0) {
            this.gravity += GunEnchantmentHelper.getDensityGravityBonus(gunItem);
            this.taczfixes$densityDamageFactorValue = GunEnchantmentHelper.getDensityDamageFactor(gunItem);
        }
        // 破甲 / 风爆: 把数值固化在子弹上, 命中时不再依赖射手手里的枪(切枪、副手都不影响)。
        this.taczfixes$breachAbsoluteRatioValue = GunEnchantmentHelper.getBreachAbsoluteRatio(gunItem);
        this.taczfixes$windBurstLevelValue = GunEnchantmentHelper.getWindBurstLevel(gunItem);
        if (GunEnchantmentHelper.getLevel(gunItem, TaczFixesMod.ANTI_GRAVITY_ENCHANTMENT.get()) > 0) {
            this.gravity = 0.0f;
            this.friction = 0.0f;
        }
        // 封焰时刻: 过热>70% 时子弹点燃目标。
        int sealFlare = GunEnchantmentUtil.level(gunItem, TaczFixesMod.SEAL_FLARE_ENCHANTMENT);
        if (sealFlare > 0 && GunEnchantmentUtil.heatProgress(gunItem)
                > (float) (Config.ENCH_SEAL_FLARE_HEAT_THRESHOLD_PERCENT.get() / 100.0D)) {
            this.igniteEntity = true;
            this.igniteEntityTime = Math.max(this.igniteEntityTime, Config.ENCH_SEAL_FLARE_IGNITE_TICKS.get());
        }
    }
}