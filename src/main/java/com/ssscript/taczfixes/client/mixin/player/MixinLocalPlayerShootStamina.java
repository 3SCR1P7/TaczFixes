package com.ssscript.taczfixes.client.mixin.player;

import com.ssscript.taczfixes.client.util.AimingStaminaClientState;
import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.tacz.guns.api.entity.ShootResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 上肢耐力不足时客户端直接拦截开火(不播放开火动作)。 */
@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.client.gameplay.LocalPlayerShoot", remap = false)
public class MixinLocalPlayerShootStamina {

    @Inject(method = "shoot", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$blockLowAimingStamina(CallbackInfoReturnable<ShootResult> cir) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        float cost = AttachmentTaczFixesManager.resolveShootCost(player.getMainHandItem());
        if (cost > 0f && AimingStaminaClientState.isInsufficient(cost)) {
            cir.setReturnValue(ShootResult.COOL_DOWN);
        }
    }
}
