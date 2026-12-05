package com.ssscript.taczfixes.common.util;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 破甲：{@code taczfixes:bullet_absolute} 绝对伤害。
 *
 * <p>伤害类型通过数据包标签加入原版的 bypasses_armor / effects / enchantments /
 * resistance / shield / cooldown / invulnerability 列表，因此不吃护甲、保护附魔、
 * 抗性、护盾、无敌帧和无敌标志；同时 {@code MixinLivingEntityAbsoluteDamage} /
 * {@code MixinPlayerAbsoluteDamage} 在这段伤害期间跳过 Neoforge 的
 * LivingIncomingDamageEvent / LivingDamageEvent.Pre（减伤/限伤钩子）并跳过伤害吸收，
 * 保证最终扣除的血量不被任何机制削减。</p>
 */
public final class AbsoluteDamage {
    public static final ResourceKey<DamageType> BULLET_ABSOLUTE = ResourceKey.create(
            Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("taczfixes", "bullet_absolute"));

    /** 只在 {@link #hurt} 调用期间为 true，供 Neoforge 事件重定向判断。 */
    private static final ThreadLocal<Boolean> BYPASSING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private AbsoluteDamage() {
    }

    public static boolean isBypassing() {
        return BYPASSING.get();
    }

    public static boolean isAbsolute(@Nullable DamageSource source) {
        return source != null && source.is(BULLET_ABSOLUTE);
    }

    /** 构建绝对伤害来源: 直接实体为子弹, 造成者为射手(击杀归属/死亡信息)。 */
    public static DamageSource source(RegistryAccess access, Entity bullet, @Nullable Entity owner) {
        return new DamageSource(access.registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BULLET_ABSOLUTE),
                bullet, owner);
    }

    /** 以绝对伤害类型扣除目标血量, 期间屏蔽一切减伤/限伤/无敌机制。 */
    public static void hurt(Entity target, DamageSource source, float amount) {
        if (amount <= 0.0F) {
            return;
        }
        if (target.level().isClientSide) {
            return;
        }
        // 无敌帧归零: 不吃无敌帧, 也不会因为本次伤害小于上一下而被完全忽略。
        if (target instanceof LivingEntity living) {
            living.invulnerableTime = 0;
        }
        BYPASSING.set(Boolean.TRUE);
        try {
            target.hurt(source, amount);
        } finally {
            BYPASSING.set(Boolean.FALSE);
        }
    }
}
