package com.ssscript.taczfixes.common.util;

import com.tacz.guns.api.item.IGun;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.lang.ref.WeakReference;
import java.util.UUID;
import java.util.WeakHashMap;

/** 一次 GunFireEvent 的弹丸共用一份快照。新一发只替换入口，在途弹丸保留自己的来源。 */
public final class ShotOrigin {
    private static final WeakHashMap<ItemStack, ShotOrigin> CURRENT = new WeakHashMap<>();
    private final WeakReference<ItemStack> original;
    private final UUID owner;
    private final long tick;
    private final ItemStack snapshot;

    private ShotOrigin(LivingEntity shooter, ItemStack gun) {
        original = new WeakReference<>(gun);
        owner = shooter.getUUID();
        tick = shooter.level().getGameTime();
        snapshot = gun.copy();
    }

    public static synchronized void begin(LivingEntity shooter, ItemStack gun) {
        if (!gun.isEmpty()) CURRENT.put(gun, new ShotOrigin(shooter, gun));
    }

    public static synchronized ShotOrigin current(LivingEntity shooter, ItemStack gun) {
        ShotOrigin shot = CURRENT.get(gun);
        if (shot != null && shot.owner.equals(shooter.getUUID()) && shot.tick == shooter.level().getGameTime()) {
            return shot;
        }
        // 兼容绕过常规开火事件直接创建弹丸的脚本。
        return new ShotOrigin(shooter, gun);
    }

    public static ShotOrigin of(Entity bullet) {
        return bullet instanceof OffhandBulletSource source ? source.taczfixes$shotOrigin() : null;
    }

    public static ItemStack gun(Entity bullet, LivingEntity shooter) {
        ShotOrigin shot = of(bullet);
        if (shot != null) return shot.snapshot;
        return liveGun(bullet, shooter);
    }

    public static ItemStack liveGun(Entity bullet, LivingEntity shooter) {
        if (shooter == null || !(bullet instanceof OffhandBulletSource source)) return ItemStack.EMPTY;
        ShotOrigin shot = source.taczfixes$shotOrigin();
        ItemStack held = source.dualWield$isOffhandSource() ? shooter.getOffhandItem() : shooter.getMainHandItem();
        if (shot != null && (!shot.owner.equals(shooter.getUUID()) || held != shot.original.get())) return ItemStack.EMPTY;
        IGun gun = IGun.getIGunOrNull(held);
        if (gun == null || !(bullet instanceof com.tacz.guns.entity.EntityKineticBullet kinetic)
                || !gun.getGunId(held).equals(kinetic.getGunId())) return ItemStack.EMPTY;
        return held;
    }
}
