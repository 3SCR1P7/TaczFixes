package com.ssscript.taczfixes.common.util;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;

import java.lang.ref.WeakReference;
import java.util.UUID;
import java.util.WeakHashMap;

/** 一次 GunFireEvent 的弹丸共用一份快照。新一发只替换入口，在途弹丸保留自己的来源。 */
public final class ShotOrigin {
    private static final WeakHashMap<ItemStack, ShotOrigin> CURRENT = new WeakHashMap<>();
    private record Aim(WeakReference<ItemStack> gun, long start) {}
    private static final WeakHashMap<ShooterDataHolder, Aim> AIMING = new WeakHashMap<>();
    private final boolean aimed;
    private final boolean focused;
    private final boolean lowHealth;
    private final boolean blindFire;
    private final boolean invisible;
    private final double shooterY;
    private boolean lastRound;
    private UUID fullHealthTarget;
    private UUID alreadyDefeated;
    private UUID liveDragon;
    private boolean dragonHeadshot;
    private final WeakReference<ItemStack> original;
    private final UUID owner;
    private final long tick;
    private final ItemStack snapshot;
    private boolean shotRecorded;
    private boolean hitRecorded;
    private java.util.Set<UUID> killed;

    public int recordKill(UUID target) {
        if (killed == null) killed = new java.util.HashSet<>();
        return killed.add(target) ? killed.size() : 0;
    }

    private ShotOrigin(LivingEntity shooter, ItemStack gun) {
        original = new WeakReference<>(gun);
        owner = shooter.getUUID();
        tick = shooter.level().getGameTime();
        snapshot = gun.copy();
        lowHealth = shooter.getHealth() <= shooter.getMaxHealth() * 0.25f;
        blindFire = BlindFire.isActive(shooter, gun);
        invisible = shooter.hasEffect(MobEffects.INVISIBILITY);
        shooterY = shooter.getY();
        ShooterDataHolder data = OffhandShooterManager.findOffhandData(shooter, gun);
        if (data == null) data = IGunOperator.fromLivingEntity(shooter).getDataHolder();
        aimed = data.isAiming || data.aimingProgress > 0;
        Aim aim = AIMING.get(data);
        focused = data.isAiming && aim != null && aim.gun.get() == gun && tick - aim.start > 300;
    }

    // 按手和具体枪械计时。收镜或更换武器立即中断，即使在同一刻重新开镜。
    public static synchronized void trackAim(ServerPlayer player, ShooterDataHolder data) {
        if (!data.isAiming || data.currentGunItem == null) {
            AIMING.remove(data);
            return;
        }
        ItemStack gun = data.currentGunItem.get();
        Aim previous = AIMING.get(data);
        if (previous == null || previous.gun.get() != gun) {
            AIMING.put(data, new Aim(new WeakReference<>(gun), player.level().getGameTime()));
        }
    }

    public boolean aimed() { return aimed; }
    public boolean focused() { return focused; }
    public boolean lowHealth() { return lowHealth; }
    public boolean blindFire() { return blindFire; }
    public boolean invisible() { return invisible; }
    public double shooterY() { return shooterY; }
    public boolean lastRound() { return lastRound; }

    // GunFireEvent 在扣弹之前，第一枚弹丸进入世界时再确认这一发是否打空。
    public void captureAmmo(ServerPlayer player, ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return;
        boolean inventory = gun.useInventoryAmmo(stack);
        if (!inventory && gun.getCurrentAmmoCount(stack) > 0) return;
        if (gun.hasBulletInBarrel(stack) && TimelessAPI.getCommonGunIndex(gun.getGunId(stack))
                .map(index -> index.getGunData().getBolt() != Bolt.OPEN_BOLT).orElse(true)) return;
        if (inventory) {
            lastRound = IGunOperator.fromLivingEntity(player).needCheckAmmo()
                    && !gun.hasInventoryAmmo(player, stack, true)
                    && TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).map(index -> {
                        var reload = index.getGunData().getReloadData();
                        return reload == null || !reload.isInfinite();
                    }).orElse(false);
        } else {
            lastRound = gun.getCurrentAmmoCount(snapshot) > 0 || gun.hasBulletInBarrel(snapshot);
        }
    }

    public void beforeHit(Entity target, boolean headshot) {
        if (target instanceof EnderDragonPart part) target = part.parentMob;
        alreadyDefeated = target instanceof LivingEntity living && GunArchive.defeated(living) ? living.getUUID() : null;
        liveDragon = target instanceof EnderDragon && alreadyDefeated == null ? target.getUUID() : null;
        dragonHeadshot = liveDragon != null && headshot;
        fullHealthTarget = target instanceof LivingEntity living && living.getHealth() >= living.getMaxHealth()
                ? living.getUUID() : null;
    }

    public boolean wasDefeated(LivingEntity target) {
        return target.getUUID().equals(alreadyDefeated);
    }

    public boolean wasDragonHeadshot(EnderDragon dragon) {
        return dragonHeadshot && dragon.getUUID().equals(liveDragon);
    }

    public boolean killedDragon(EnderDragon dragon) {
        return dragon.getUUID().equals(liveDragon) && GunArchive.defeated(dragon);
    }

    public boolean wasFullHealth(LivingEntity target) {
        return target.getUUID().equals(fullHealthTarget);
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

    /** 同一发霰弹、附魔额外弹丸和贯穿多个目标共享发射与命中计数。 */
    public boolean markShot() {
        if (shotRecorded) return false;
        shotRecorded = true;
        return true;
    }

    public boolean markHit() {
        if (hitRecorded) return false;
        hitRecorded = true;
        return true;
    }

    /** 飞行中切枪时仍可写回原枪，不能按枪械 ID 猜测同型号的另一把枪。 */
    public ItemStack archiveGun(net.minecraft.world.entity.player.Player shooter) {
        ItemStack gun = original.get();
        if (gun == null || gun.isEmpty() || !owner.equals(shooter.getUUID())) return ItemStack.EMPTY;
        if (gun == shooter.getMainHandItem() || gun == shooter.getOffhandItem()) return gun;
        for (ItemStack stack : shooter.getInventory().items) {
            if (stack == gun) return gun;
        }
        return ItemStack.EMPTY;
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
