package com.ssscript.taczfixes.client.mixin.player;

import com.ssscript.taczfixes.common.util.BlindFire;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.compat.PeekState;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.client.gameplay.LocalPlayerAim", remap = false)
public class MixinLocalPlayerAim {
    @Shadow(remap = false)
    private LocalPlayer player;

    @Redirect(method = "getAlphaProgress",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/modifier/AttachmentCacheProperty;getCache(Ljava/lang/String;)Ljava/lang/Object;",
                    remap = false), remap = false)
    private Object taczfixes$customScopeAimTime(AttachmentCacheProperty cache, String id) {
        // 直接使用 TACZ 最终解析的 ads time(含全部配件修饰), 不做自定义槽额外叠加
        return cache.getCache(id);
    }

    @Inject(method = "aim", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$onAim(boolean aiming, CallbackInfo ci) {
        if (BlindFire.isActive(player)) {
            if (aiming) ci.cancel();
            return;
        }
        if (aiming) {
            if (Config.AIMING_STAMINA_ENABLED.get()) {
                float threshold = com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager
                        .resolveAimingStamina(player.getMainHandItem()).min_stamina_to_aim.floatValue();
                if (threshold > 0f
                        && com.ssscript.taczfixes.client.util.AimingStaminaClientState.isKnown()
                        && com.ssscript.taczfixes.client.util.AimingStaminaClientState.getStamina() < threshold) {
                    ci.cancel();
                    return;
                }
            }
            if (com.ssscript.taczfixes.common.util.GunBlocking.isAimingDisabled(player, player.getMainHandItem())) {
                ci.cancel();
                return;
            }
            if (Config.ADS_INTERRUPT_SPRINT.get() && player.isSprinting()) {
                player.setSprinting(false);
            }
            return;
        }

        if (!Config.AUTO_AIM_WHEN_PEEKING.get()) return;
        if (PeekState.isPeeking) {
            ci.cancel();
        }
    }

    /** 已在开镜时进入阻挡距离, 强制退出开镜。 */
    @Inject(method = "tickAimingProgress", at = @At("HEAD"), remap = false)
    private void taczfixes$forceExitBlockedAim(CallbackInfo ci) {
        com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator operator =
                com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(player);
        if (operator.isAim() && com.ssscript.taczfixes.common.util.GunBlocking.isAimingDisabled(player, player.getMainHandItem())) {
            operator.aim(false);
        }
    }
}
