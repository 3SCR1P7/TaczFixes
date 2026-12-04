package com.ssscript.taczfixes.client.mixin.player;

import com.ssscript.taczfixes.common.util.BrainyShotContext;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.client.gameplay.LocalPlayerShoot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = LocalPlayerShoot.class, remap = false)
public abstract class MixinLocalPlayerShootBrainy {
    @ModifyVariable(method = "doShoot", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private float taczfixes$markBrainyReleaseShot(float chargeProgress) {
        return BrainyShotContext.isReleaseShot()
                ? BrainyShotContext.markChargeProgress(chargeProgress)
                : chargeProgress;
    }

    @ModifyConstant(method = "preCheck", constant = @Constant(longValue = 50L), remap = false)
    private long taczfixes$allowImmediateBrainyReleaseShot(long delayMillis) {
        return BrainyShotContext.isReleaseShot() ? 0L : delayMillis;
    }

    @ModifyReturnValue(
            method = "getCoolDown(Lcom/tacz/guns/api/item/IGun;Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)J",
            at = @At("RETURN"), remap = false)
    private long taczfixes$bypassBrainyReleaseCooldown(long cooldown) {
        return BrainyShotContext.isReleaseShot() ? 0L : cooldown;
    }
}
