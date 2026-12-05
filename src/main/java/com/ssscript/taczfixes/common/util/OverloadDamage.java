package com.ssscript.taczfixes.common.util;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「超载」附魔的伤害倍率。
 *
 * <p>每发开火消耗额外弹药后得到一个伤害倍率, 同一发/同一 burst 的多颗弹丸共享这份倍率。
 * 双持时主手与副手各算各的: 倍率按 (玩家, 手) 分开记录, 并在子弹生成时把当前这一发的倍率
 * 直接记到子弹上; 命中结算伤害时只读子弹自己的倍率, 不再受 250ms 窗口或另一只手的开火干扰。</p>
 */
public class OverloadDamage {
    private record Key(UUID playerId, boolean offhand) {
    }

    private static final Map<Key, Float> FACTORS = new ConcurrentHashMap<>();
    private static final Map<Key, Long> SET_AT = new ConcurrentHashMap<>();
    /** 子弹生成时携带的超载倍率。 */
    private static final Map<EntityKineticBullet, Float> BULLET_FACTORS =
            Collections.synchronizedMap(new WeakHashMap<>());
    /** 倍率只在"刚消耗完超载弹"的一小段时间内有效: 子弹在这段时间内生成。 */
    private static final long MAX_AGE_MS = 250L;

    private OverloadDamage() {
    }

    public static void setFactor(LivingEntity shooter, boolean offhand, float factor) {
        if (shooter == null) {
            return;
        }
        Key key = new Key(shooter.getUUID(), offhand);
        if (factor <= 1.0F) {
            FACTORS.remove(key);
            SET_AT.remove(key);
        } else {
            FACTORS.put(key, factor);
            SET_AT.put(key, System.currentTimeMillis());
        }
    }

    /** 指定手最近一发消耗超载弹后的倍率(250ms 内有效)。 */
    public static float getFactor(LivingEntity shooter, boolean offhand) {
        if (shooter == null) {
            return 1.0F;
        }
        Key key = new Key(shooter.getUUID(), offhand);
        Float factor = FACTORS.get(key);
        if (factor == null) {
            return 1.0F;
        }
        Long setAt = SET_AT.get(key);
        if (setAt == null || System.currentTimeMillis() - setAt > MAX_AGE_MS) {
            FACTORS.remove(key);
            SET_AT.remove(key);
            return 1.0F;
        }
        return factor;
    }

    /** 当前开火上下文是否在副手上(副手处理上下文内 getMainHandItem 会被重定向, 不能靠它判断)。 */
    public static boolean isOffhandContext(LivingEntity shooter) {
        return !OffhandShooterManager.getActiveOffhandGunStack(shooter).isEmpty();
    }

    /** 子弹生成时把当前这一发的超载倍率记到子弹上(即使为 1.0 也记录, 用于区分"未记录"的旧子弹)。 */
    public static void stampBullet(EntityKineticBullet bullet, LivingEntity shooter) {
        if (bullet == null || shooter == null) {
            return;
        }
        BULLET_FACTORS.put(bullet, getFactor(shooter, isOffhandContext(shooter)));
    }

    /** 命中结算伤害时读取该子弹生成时携带的倍率。 */
    public static float getBulletFactor(EntityKineticBullet bullet) {
        if (bullet == null) {
            return 1.0F;
        }
        Float factor = BULLET_FACTORS.get(bullet);
        if (factor != null) {
            return factor;
        }
        // 兜底: 没有被 stamp 的子弹(例如从存档/网络反序列化出来、或构造注入未匹配)仍按旧的
        // "250ms 窗口 + 子弹枪械 id 判断手"来取, 避免超载附魔直接失效。
        if (bullet.getOwner() instanceof LivingEntity shooter) {
            return getFactor(shooter, isOffhandBullet(bullet, shooter));
        }
        return 1.0F;
    }

    private static boolean isOffhandBullet(EntityKineticBullet bullet, LivingEntity shooter) {
        ResourceLocation bulletGunId;
        try {
            bulletGunId = ((com.ssscript.taczfixes.common.mixin.bullet.MixinEntityKineticBulletAccessor) bullet)
                    .taczfixes$getGunId();
        } catch (ClassCastException | LinkageError exception) {
            return false;
        }
        if (bulletGunId == null) {
            return false;
        }
        ItemStack offhand = shooter.getOffhandItem();
        if (offhand.isEmpty()) {
            return false;
        }
        com.tacz.guns.api.item.IGun offhandGun = com.tacz.guns.api.item.IGun.getIGunOrNull(offhand);
        return offhandGun != null && bulletGunId.equals(offhandGun.getGunId(offhand));
    }

    /** 玩家退出登录时清理: 否则超载倍率会跨会话残留。 */
    public static void clear(java.util.UUID player) {
        if (player != null) {
            FACTORS.keySet().removeIf(key -> key.playerId().equals(player));
            SET_AT.keySet().removeIf(key -> key.playerId().equals(player));
        }
    }
}
