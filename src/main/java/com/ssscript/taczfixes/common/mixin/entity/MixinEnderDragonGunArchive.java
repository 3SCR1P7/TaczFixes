package com.ssscript.taczfixes.common.mixin.entity;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.ssscript.taczfixes.common.handler.GunArchiveHandler;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.ShotOrigin;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnderDragon.class)
public abstract class MixinEnderDragonGunArchive {
    @Unique
    private static final String HURT_PART = "hurt(Lnet/minecraft/world/entity/boss/EnderDragonPart;Lnet/minecraft/world/damagesource/DamageSource;F)Z";

    @Inject(method = HURT_PART, at = @At("HEAD"))
    private void taczfixes$beforePartHit(EnderDragonPart part, DamageSource damage, float amount,
                                         CallbackInfoReturnable<Boolean> cir, @Share("dragonShot") LocalRef<ShotOrigin> origin) {
        if (damage.getEntity() instanceof ServerPlayer && !GunArchive.defeated(part.parentMob)) {
            origin.set(ShotOrigin.of(damage.getDirectEntity()));
        }
    }

    // A flying dragon returns to 1 HP in DYING. Only credit the hit that starts the transition.
    @Inject(method = HURT_PART, at = @At("RETURN"))
    private void taczfixes$afterPartHit(EnderDragonPart part, DamageSource damage, float amount,
                                        CallbackInfoReturnable<Boolean> cir, @Share("dragonShot") LocalRef<ShotOrigin> origin) {
        ShotOrigin shot = origin.get();
        if (shot == null || !cir.getReturnValueZ() || !(damage.getEntity() instanceof ServerPlayer player)) return;
        EnderDragon dragon = part.parentMob;
        if (GunArchive.defeated(dragon)) {
            GunArchiveHandler.recordKill(player, damage.getDirectEntity(), dragon, shot, shot.wasDragonHeadshot(dragon));
        }
    }
}
