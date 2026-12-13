package com.ssscript.taczfixes.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.functional.LeftHandRender;
import com.ssscript.taczfixes.client.util.GripHandLocator;
import com.ssscript.taczfixes.client.util.dual.DualReloadAnimationManager;
import com.ssscript.taczfixes.client.util.dual.DualRenderContext;
import com.ssscript.taczfixes.client.util.dual.FirstPersonArmRenderHelper;
import com.ssscript.taczfixes.common.util.DualWieldOverrides;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {LeftHandRender.class}, remap = false)
public abstract class MixinLeftHandRender {

    @Shadow(remap = false)
    @Final
    private BedrockAnimatedModel bedrockGunModel;

    @Inject(method = {"render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/item/ItemDisplayContext;IILnet/minecraft/client/renderer/MultiBufferSource;)V"}, at = {@At("HEAD")}, cancellable = true)
    private void taczfixes$renderConfiguredLeftArm(PoseStack poseStack, VertexConsumer vertexBuffer, ItemDisplayContext transformType, int light, int overlay, MultiBufferSource bufferSource, CallbackInfo callback) {
        DualRenderContext.HandPhase phase = DualRenderContext.getPhase();
        if (!transformType.firstPerson()) {
            return;
        }
        if (phase != DualRenderContext.HandPhase.MAIN && phase != DualRenderContext.HandPhase.OFFHAND) {
            GripHandLocator.applyNativeLeftArmCorrection(poseStack, this.bedrockGunModel);
            return;
        }
        boolean offhand = phase == DualRenderContext.HandPhase.OFFHAND;
        if (DualReloadAnimationManager.areArmsHidden(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND)) {
            callback.cancel();
            return;
        }
        DualWieldOverrides.HandPos handPos = offhand ? DualRenderContext.offhandHandPos() : DualRenderContext.mainHandPos();
        if (handPos.anchor() == DualWieldOverrides.ArmAnchor.UNSET) {
            if (!handPos.mirror()) {
                GripHandLocator.applyNativeLeftArmCorrection(poseStack, this.bedrockGunModel);
                return;
            }
            callback.cancel();
            if (this.bedrockGunModel.getRenderHand()) {
                FirstPersonArmRenderHelper.render(this.bedrockGunModel, poseStack, bufferSource, light, DualRenderContext.getPhase() == DualRenderContext.HandPhase.OFFHAND ? HumanoidArm.LEFT : HumanoidArm.RIGHT, null, true, DualRenderContext.getPhase() == DualRenderContext.HandPhase.MAIN, true);
            }
            return;
        }
        callback.cancel();
        boolean render = handPos.anchor() == DualWieldOverrides.ArmAnchor.LEFT
                || handPos.anchor() == DualWieldOverrides.ArmAnchor.BOTH;
        if (!render || !this.bedrockGunModel.getRenderHand()) {
            return;
        }
        FirstPersonArmRenderHelper.render(this.bedrockGunModel, poseStack, bufferSource, light, DualRenderContext.getPhase() == DualRenderContext.HandPhase.OFFHAND ? HumanoidArm.LEFT : HumanoidArm.RIGHT, handPos.offset(), handPos.mirror(), DualRenderContext.getPhase() == DualRenderContext.HandPhase.MAIN, true);
    }
}
