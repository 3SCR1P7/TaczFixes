package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.tacz.guns.api.item.IGun;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 跳跃散布倍率的逐玩家状态。
 *
 * <p>双持时主/副手各有一份状态: 两把枪的 {@code jump_inaccuracy} 配置可以不同,
 * 若共用一份状态, 副手开火会把主手的滞空倍率推进/复位, 两只手的数值会互相污染。</p>
 */
public class JumpInaccuracyState {
    private static final Map<Key, Entry> STATES = new ConcurrentHashMap<>();

    private record Key(UUID playerId, boolean offhand) {
    }

    private static class Entry {
        final WeakReference<LivingEntity> shooter;
        ResourceLocation dataId;
        double factor = 1.0;

        Entry(LivingEntity shooter) {
            this.shooter = new WeakReference<>(shooter);
        }
    }

    private JumpInaccuracyState() {
    }

    /** 每tick为所有记录在案的射手更新倍率。滞空时向multiplier逼近，落地后向1逼近。multiplier<1时方向相反。 */
    public static void tick() {
        for (Map.Entry<Key, Entry> pair : STATES.entrySet()) {
            Entry entry = pair.getValue();
            LivingEntity shooter = entry.shooter.get();
            if (shooter == null || !shooter.isAlive()) {
                STATES.remove(pair.getKey());
                continue;
            }
            ItemStack gunItem = pair.getKey().offhand() ? shooter.getOffhandItem() : shooter.getMainHandItem();
            ResourceLocation heldDataId = resolveDataId(gunItem);
            ResourceLocation dataId = heldDataId != null ? heldDataId : entry.dataId;
            if (dataId == null) continue;
            GunTaczFixesData.JumpInaccuracyConfig cfg = resolveConfig(dataId, gunItem);
            if (!isValid(cfg)) continue;
            entry.dataId = dataId;
            double target = shooter.onGround() ? 1.0 : cfg.multiplier;
            if (entry.factor < target) {
                entry.factor = Math.min(target, entry.factor + cfg.speed);
            } else if (entry.factor > target) {
                entry.factor = Math.max(target, entry.factor - cfg.speed);
            }
        }
    }

    /** 开火时应用当前滞空散布倍率，并记录射手与该枪械的关联(按手分开)。 */
    public static float apply(ResourceLocation dataId, ItemStack gunItem, LivingEntity shooter, float inaccuracy) {
        if (shooter == null || dataId == null) return inaccuracy;
        GunTaczFixesData.JumpInaccuracyConfig cfg = resolveConfig(dataId, gunItem);
        if (!isValid(cfg)) return inaccuracy;
        boolean offhand = usesOffhand(shooter, gunItem);
        Entry entry = STATES.computeIfAbsent(new Key(shooter.getUUID(), offhand), k -> new Entry(shooter));
        entry.dataId = dataId;
        double lower = Math.min(1.0, cfg.multiplier);
        double upper = Math.max(1.0, cfg.multiplier);
        double factor = Math.min(Math.max(entry.factor, lower), upper);
        return (float) (inaccuracy * factor);
    }

    /** 本次开火用的是不是副手枪(副手处理上下文里 getMainHandItem 会被重定向, 所以先比副手)。 */
    private static boolean usesOffhand(LivingEntity shooter, ItemStack gunItem) {
        if (gunItem == null || gunItem.isEmpty()) {
            return false;
        }
        ItemStack offhand = shooter.getOffhandItem();
        if (gunItem == offhand) {
            return true;
        }
        if (gunItem == shooter.getMainHandItem()) {
            return false;
        }
        IGun gun = IGun.getIGunOrNull(gunItem);
        IGun offhandGun = IGun.getIGunOrNull(offhand);
        if (gun == null || offhandGun == null) {
            return false;
        }
        ResourceLocation gunId = gun.getGunId(gunItem);
        return gunId != null && gunId.equals(offhandGun.getGunId(offhand));
    }

    private static GunTaczFixesData.JumpInaccuracyConfig resolveConfig(ResourceLocation dataId, ItemStack gunItem) {
        GunTaczFixesData.JumpInaccuracyConfig cfg = TaczFixesDataManager.getJumpInaccuracyConfig(dataId);
        return AttachmentTaczFixesManager.adjustJumpInaccuracy(gunItem, cfg);
    }

    private static boolean isValid(GunTaczFixesData.JumpInaccuracyConfig cfg) {
        return cfg != null && cfg.multiplier != null && cfg.speed != null
                && cfg.multiplier > 0.0 && cfg.multiplier != 1.0 && cfg.speed > 0.0;
    }

    private static ResourceLocation resolveDataId(ItemStack gunItem) {
        if (gunItem == null || gunItem.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunItem);
        if (gun == null) return null;
        ResourceLocation gunId = gun.getGunId(gunItem);
        return gunId == null ? null : TaczFixesDataManager.resolveDataId(gunId);
    }
}
