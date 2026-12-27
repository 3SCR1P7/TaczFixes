package com.ssscript.taczfixes.common.util;

import com.tacz.guns.api.item.IGun;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class BlindFire {
    public static final float RECOIL_MULTIPLIER = 2.5f;
    public static final double SPREAD_MULTIPLIER = 3.5;
    private static final double MUZZLE_LIFT = 0.5;
    private static final Set<Player> ACTIVE = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<>()));

    private BlindFire() {}

    public static boolean canUse(Player player) {
        return hasMainGun(player) && !DualWieldEligibility.isDualWielding(player);
    }

    public static boolean hasMainGun(Player player) {
        return player.isAlive() && !player.isSpectator()
                && IGun.getIGunOrNull(player.getMainHandItem()) != null
                && IGun.getIGunOrNull(player.getOffhandItem()) == null;
    }

    public static boolean isActive(LivingEntity entity) {
        return entity instanceof Player player && isRequested(player) && canUse(player);
    }

    public static boolean isRequested(Player player) {
        return ACTIVE.contains(player);
    }

    public static boolean isActive(LivingEntity entity, ItemStack gun) {
        return entity != null && gun == entity.getMainHandItem() && isActive(entity);
    }

    public static boolean setActive(Player player, boolean active) {
        return active ? ACTIVE.add(player) : ACTIVE.remove(player);
    }

    public static Vec3 raiseMuzzle(LivingEntity shooter, Vec3 start) {
        Vec3 raised = start.add(0, MUZZLE_LIFT, 0);
        var ceiling = shooter.level().clip(new ClipContext(start, raised, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, shooter));
        if (ceiling.getType() == HitResult.Type.MISS) return raised;
        // Keep the spawn on the near side of a low ceiling or overhang.
        return start.add(0, Math.max(0, ceiling.getLocation().y - start.y - 0.02), 0);
    }
}
