package com.ssscript.taczfixes.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.mixin.model.attachment.MixinBedrockAttachmentModelScopeSuppress;
import com.ssscript.taczfixes.client.util.RangefinderWindProjection;
import com.ssscript.taczfixes.client.util.dual.DualRenderContext;
import com.ssscript.taczfixes.client.util.refit.ScopeCullHelper;
import com.ssscript.taczfixes.client.util.refit.ScopeSwitchState;
import com.ssscript.taczfixes.common.util.ZeroingHelper;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.resource.pojo.display.gun.RangefinderManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wind correction for the active optic's native TaCZ impact marker. */
@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.client.model.functional.RangefinderImpactPredictionRender", remap = false)
public class MixinRangefinderProjection {

    @Shadow @Final
    private BedrockModel bedrockModel;

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/item/ItemDisplayContext;IILnet/minecraft/client/renderer/MultiBufferSource;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$skipInactiveOptics(PoseStack pose, VertexConsumer consumer, ItemDisplayContext transform,
                                              int light, int overlay, MultiBufferSource buffers, CallbackInfo ci) {
        if (!transform.firstPerson() || ScopeCullHelper.isStandbyOpticPass()
                || DualRenderContext.getPhase() == DualRenderContext.HandPhase.OFFHAND) {
            ci.cancel();
            return;
        }
        var player = Minecraft.getInstance().player;
        if (player != null && bedrockModel instanceof MixinBedrockAttachmentModelScopeSuppress attachmentModel) {
            ItemStack gun = player.getMainHandItem();
            var active = ZeroingHelper.opticId(gun, ScopeSwitchState.getActiveSlot(gun));
            ItemStack optic = attachmentModel.taczfixes$attachmentItem();
            IAttachment attachment = optic == null ? null : IAttachment.getIAttachmentOrNull(optic);
            if (active != null && attachment != null && !active.equals(attachment.getAttachmentId(optic))) ci.cancel();
        }
    }

    @WrapOperation(method = "lambda$render$0",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/client/model/functional/RangefinderImpactPredictionRender;getCalibratedYOffset(Lorg/joml/Matrix4f;)F",
                    remap = false), remap = false)
    private static float taczfixes$lockedYOffset(Matrix4f pose, Operation<Float> original) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !mc.player.getMainHandItem().isEmpty()) {
            ItemStack gun = mc.player.getMainHandItem();
            if (ScopeSwitchState.getActiveSlot(gun) != null) {
                return RangefinderManager.getImpactProjectionY() * 80.0F;
            }
        }
        return original.call(pose);
    }

    @WrapOperation(method = "lambda$render$0", at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/client/model/functional/RangefinderImpactPredictionRender;renderBox(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lorg/joml/Matrix4f;FIF)V"), remap = false)
    private static void taczfixes$renderWindImpact(VertexConsumer consumer, Matrix4f pose, float y,
                                                  int color, float scale, Operation<Void> original) {
        Matrix4f windPose = RangefinderWindProjection.offset(RenderSystem.getProjectionMatrix(), pose, y);
        original.call(consumer, windPose, y, color, scale);
    }
}
