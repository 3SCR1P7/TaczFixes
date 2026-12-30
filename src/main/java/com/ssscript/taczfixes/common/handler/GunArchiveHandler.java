package com.ssscript.taczfixes.common.handler;

import com.ssscript.taczfixes.common.util.BulletPenetrationAccess;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.OffhandBulletSource;
import com.ssscript.taczfixes.common.util.ShotOrigin;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.AnvilRepairEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class GunArchiveHandler {
    @SubscribeEvent
    public void onPlayerTick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            GunArchive.sampleMotion(player);
        }
    }

    @SubscribeEvent
    public void onCraft(net.minecraftforge.event.entity.player.PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) GunArchive.manufacture(event.getCrafting(), player);
    }

    @SubscribeEvent
    public void onAnvilTake(AnvilRepairEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            GunArchive.levelChanged(event.getOutput(), player, GunArchive.level(event.getLeft()), GunArchive.level(event.getOutput()));
        }
    }

    // GunFireEvent 早于扣弹，等第一枚弹丸进入世界后再统计。
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onSpawn(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof EntityKineticBullet bullet) || event.getLevel().isClientSide()
                || !(bullet.getOwner() instanceof ServerPlayer player)) return;
        ShotOrigin shot = ShotOrigin.of(bullet);
        if (shot == null || !shot.markShot()) return;
        ItemStack gun = shot.archiveGun(player);
        if (gun.isEmpty()) return;
        shot.captureAmmo(player, gun);
        GunArchive.fire(gun, player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void beforeHit(EntityHurtByGunEvent.Pre event) {
        if (!(event.getAttacker() instanceof ServerPlayer)) return;
        ShotOrigin shot = ShotOrigin.of(event.getBullet());
        if (shot != null) shot.beforeHit(event.getHurtEntity(), event.isHeadShot());
    }

    @SubscribeEvent
    public void onHit(EntityHurtByGunEvent.Post event) {
        if (!(event.getAttacker() instanceof ServerPlayer player)) return;
        ShotOrigin shot = ShotOrigin.of(event.getBullet());
        if (shot == null) return;
        Entity target = event.getHurtEntity();
        if (target instanceof EnderDragonPart part) target = part.parentMob;
        if (target instanceof EnderDragon dragon && shot.killedDragon(dragon)) {
            recordKill(player, event.getBullet(), dragon, shot, event.isHeadShot());
            return;
        }
        ItemStack gun = shot.archiveGun(player);
        if (!gun.isEmpty() && shot.markHit()) GunArchive.hit(gun, player, shot);
    }

    @SubscribeEvent
    public void onKill(EntityKillByGunEvent event) {
        if (!(event.getAttacker() instanceof ServerPlayer player) || event.getKilledEntity() == null) return;
        ShotOrigin shot = ShotOrigin.of(event.getBullet());
        if (shot == null || shot.wasDefeated(event.getKilledEntity())) return;
        recordKill(player, event.getBullet(), event.getKilledEntity(), shot, event.isHeadShot());
    }

    public static void recordKill(ServerPlayer player, Entity bullet, LivingEntity target, ShotOrigin shot,
                                  boolean headshot) {
        if (!(bullet instanceof OffhandBulletSource source) || !(bullet instanceof BulletPenetrationAccess path)) return;
        ItemStack gun = shot.archiveGun(player);
        if (gun.isEmpty()) return;
        GunArchive.kill(gun, player, target, source.taczfixes$shotStart(), shot, headshot,
                path.taczfixes$hasPenetratedBlock(), path.taczfixes$hasRicocheted());
    }
}
