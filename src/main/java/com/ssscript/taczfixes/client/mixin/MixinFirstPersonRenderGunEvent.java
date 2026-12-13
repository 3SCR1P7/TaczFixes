package com.ssscript.taczfixes.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.util.dual.DualRenderContext;
import com.ssscript.taczfixes.client.util.dual.DualWieldClient;
import com.ssscript.taczfixes.client.util.dual.ThirdPersonGunCamera;
import com.ssscript.taczfixes.common.config.Config;

import com.ssscript.taczfixes.client.util.refit.ScopeSwitchState;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.util.math.SecondOrderDynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.client.event.FirstPersonRenderGunEvent", remap = false)
public class MixinFirstPersonRenderGunEvent {
    @Redirect(method = "applyFirstPersonGunTransform",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/util/math/SecondOrderDynamics;update(F)F",
                    ordinal = 1), remap = false)
    private static float taczfixes$avoidReplayingAimTransition(SecondOrderDynamics dynamics, float aimingProgress) {
        if (ThirdPersonGunCamera.shouldUseShoulderCamera()) {
            dynamics.update(aimingProgress);
            return aimingProgress;
        }
        return dynamics.update(aimingProgress);
    }

    @Inject(method = "applyFirstPersonPositioningTransform", at = @At("HEAD"), remap = false)
    private static void taczfixes$captureAimProgress(PoseStack poseStack, BedrockGunModel model, ItemStack stack, float aimingProgress, float refitScreenOpeningProgress, com.tacz.guns.client.resource.pojo.display.gun.AdsPath adsPath, CallbackInfo ci) {
        ScopeSwitchState.aimingProgressValue = aimingProgress;
    }

    /** 双持主手的前后偏移: 整枪定位完成后再平移, 使枪口粒子/模型/枪口位置缓存一致。
     *  自定义槽瞄具的开镜定位已折叠进 TaCZ 的定位矩阵, 这里不再压入额外偏移。 */
    @Inject(method = "applyFirstPersonGunTransform", at = @At("RETURN"), remap = false)
    private static void taczfixes$pushDualWieldForwardOffset(LocalPlayer player, ItemStack stack, PoseStack poseStack,
                                                             BedrockGunModel model, float partialTick, CallbackInfo ci) {
        if (model == null) return;

        if (DualWieldClient.isDualMode(player)) {
            double forwardOffset = com.ssscript.taczfixes.client.util.dual.ForwardOffsetSmoothing.mainHand(
                    com.ssscript.taczfixes.common.util.DualWieldOverrides.forwardOffset(
                            stack, Config.DUAL_WIELD_FORWARD_OFFSET_PISTOL.get(), Config.DUAL_WIELD_FORWARD_OFFSET_OTHER.get()));
            poseStack.translate(0.0d, 0.0d, -forwardOffset);
        }
    }


    @Inject(method = {"onGunFire"}, at = {@At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;", shift = At.Shift.BEFORE, remap = true)}, cancellable = true, remap = false)
    private static void dualWield$skipMainHandMuzzleForOffhandFire(GunFireEvent event, CallbackInfo callback) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || event.getShooter() != player || !DualWieldClient.isDualMode(player)) {
            return;
        }
        ItemStack firedStack = event.getGunItemStack();
        // 网络同步的 ItemStack 是新对象, 用逻辑比较判断是否为副手开火
        if (firedStack != null && com.ssscript.taczfixes.common.util.DualWieldStackId.matches(firedStack, player.getOffhandItem())) {
            callback.cancel();
        }
    }
}
