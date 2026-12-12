package com.ssscript.taczfixes.common.mixin.bullet;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.BulletPenetrationAccess;
import com.tacz.guns.entity.EntityKineticBullet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "me.muksc.tacztweaks.core.BulletRayTracer", remap = false)
public abstract class MixinTaczTweaksEntityPenetration {
    @Shadow(remap = false)
    @Final
    private EntityKineticBullet entity;

    @ModifyExpressionValue(method = "handle", at = @At(value = "INVOKE",
            target = "Lme/muksc/tacztweaks/data/manager/BulletInteractionManager$InteractionResult;getPierce()Z",
            ordinal = 0, remap = false), require = 0, remap = false)
    private boolean taczfixes$useEntityPenetrationBudget(boolean original) {
        if (!Config.BLOCK_PENETRATION_ENABLED.get() || !Config.ENTITY_PENETRATION_TAKEOVER.get()) {
            return original;
        }
        BulletPenetrationAccess penetration = (BulletPenetrationAccess) this.entity;
        return penetration.taczfixes$wasEntityPenetrationAttempted()
                ? penetration.taczfixes$canContinueAfterEntity() : original;
    }
}
