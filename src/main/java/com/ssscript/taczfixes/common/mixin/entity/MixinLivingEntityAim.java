package com.ssscript.taczfixes.common.mixin.entity;

import com.ssscript.taczfixes.common.util.BlindFire;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.ShotOrigin;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.server.level.ServerPlayer;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.util.AimingStaminaState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 服务端: 上肢耐力不足时禁止开镜。 */
@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.entity.shooter.LivingEntityAim", remap = false)
public class MixinLivingEntityAim {

    @Shadow(remap = false)
    private LivingEntity shooter;

    @Shadow(remap = false)
    private ShooterDataHolder data;

    @Inject(method = {"aim", "tickAimingProgress"}, at = @At("RETURN"), remap = false)
    private void taczfixes$trackAim(CallbackInfo ci) {
        if (shooter instanceof ServerPlayer player) ShotOrigin.trackAim(player, data);
    }

    @Inject(method = "aim", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$blockLowStamina(boolean aiming, CallbackInfo ci) {
        if (!aiming) return;
        if (BlindFire.isActive(shooter)) {
            data.isAiming = false;
            ci.cancel();
            return;
        }
        if (shooter.level().isClientSide) return;
        if (!Config.AIMING_STAMINA_ENABLED.get()) return;
        com.ssscript.taczfixes.common.data.GunTaczFixesData.AimingStaminaConfig aimCfg =
                com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager.resolveAimingStamina(shooter.getMainHandItem());
        float threshold = aimCfg.min_stamina_to_aim.floatValue();
        if (threshold <= 0f) return;
        AttributeInstance staminaAttribute = shooter.getAttribute(TaczFixesMod.AIMING_STAMINA_ATTRIBUTE.get());
        if (staminaAttribute == null) return;
        float max = (float) staminaAttribute.getValue();
        if (AimingStaminaState.getStamina(shooter.getUUID(), max) < threshold) {
            ci.cancel();
        }
    }
}
