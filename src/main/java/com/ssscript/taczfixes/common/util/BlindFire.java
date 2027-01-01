package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.data.GunTaczFixesData.BlindFireConfig;
import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.tacz.guns.api.item.IGun;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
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
    private static final Set<Player> ACTIVE = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<>()));

    private BlindFire() {}

    public static boolean canUse(Player player) {
        if (!Config.BLIND_FIRE_ENABLED.get() || !hasMainGun(player) || DualWieldEligibility.isDualWielding(player)) return false;
        ItemStack stack = player.getMainHandItem();
        ResourceLocation gunId = IGun.getIGunOrNull(stack).getGunId(stack);
        if (gunId == null || Config.BLIND_FIRE_BLACKLIST.get().contains(gunId.toString())) return false;
        BlindFireConfig data = TaczFixesDataManager.getBlindFire(gunId);
        return data == null || !Boolean.FALSE.equals(data.enable);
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

    public static boolean consumesStamina(ItemStack stack) {
        if (!Config.AIMING_STAMINA_ENABLED.get()) return false;
        IGun gun = IGun.getIGunOrNull(stack);
        BlindFireConfig data = gun == null ? null : TaczFixesDataManager.getBlindFire(gun.getGunId(stack));
        return data != null && data.consume_aiming_stamina != null
                ? data.consume_aiming_stamina : Config.BLIND_FIRE_CONSUME_AIMING_STAMINA.get();
    }

    public static double spreadMultiplier(ResourceLocation gunId) {
        BlindFireConfig data = TaczFixesDataManager.getBlindFire(gunId);
        return bounded(data == null ? null : data.spread_multiplier, Config.BLIND_FIRE_SPREAD_MULTIPLIER.get(), 0, 100);
    }

    public static float recoilMultiplier(ResourceLocation gunId) {
        BlindFireConfig data = TaczFixesDataManager.getBlindFire(gunId);
        return (float) bounded(data == null ? null : data.recoil_multiplier, Config.BLIND_FIRE_RECOIL_MULTIPLIER.get(), 0, 100);
    }

    public static Vec3 raiseMuzzle(LivingEntity shooter, Vec3 start, ResourceLocation gunId) {
        BlindFireConfig data = TaczFixesDataManager.getBlindFire(gunId);
        double offset = bounded(data == null ? null : data.bullet_y_offset, Config.BLIND_FIRE_BULLET_Y_OFFSET.get(), -4, 4);
        if (offset == 0) return start;
        Vec3 target = start.add(0, offset, 0);
        var obstacle = shooter.level().clip(new ClipContext(start, target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, shooter));
        if (obstacle.getType() == HitResult.Type.MISS) return target;
        double sign = Math.signum(offset);
        double distance = (obstacle.getLocation().y - start.y) * sign;
        return start.add(0, sign * Math.max(0, distance - 0.02), 0);
    }

    private static double bounded(Double value, double fallback, double min, double max) {
        return value != null && Double.isFinite(value) ? Mth.clamp(value, min, max) : fallback;
    }
}
