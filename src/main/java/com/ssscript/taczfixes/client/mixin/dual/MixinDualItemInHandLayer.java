package com.ssscript.taczfixes.client.mixin.dual;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.util.LrWeaponRender;
import com.ssscript.taczfixes.client.util.dual.DualThirdPersonRenderer;
import com.ssscript.taczfixes.client.util.dual.ThirdPersonAnimationTracker;
import com.ssscript.taczfixes.common.compat.LrWeapons;
import com.ssscript.taczfixes.common.network.ServerMessageOffhandActionResult;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {ItemInHandLayer.class}, priority = 1100)
public abstract class MixinDualItemInHandLayer<T extends LivingEntity, M extends EntityModel<T> & ArmedModel> extends RenderLayer<T, M> {
    protected MixinDualItemInHandLayer(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @WrapOperation(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack taczfixes$visibleMainHand(LivingEntity entity, Operation<ItemStack> original) {
        return ThirdPersonAnimationTracker.visibleMainHand(entity, original.call(entity));
    }

    @Inject(method = {"render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V"}, at = {@At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/ItemInHandLayer;renderArmWithItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", ordinal = ServerMessageOffhandActionResult.ACTION_RELOAD, shift = At.Shift.BEFORE)}, require = ServerMessageOffhandActionResult.ACTION_RELOAD)
    private void dualWield$renderOffhandBeforeTaczCancellation(PoseStack poseStack, MultiBufferSource buffer, int packedLight, LivingEntity entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo callback) {
        if (!DualThirdPersonRenderer.usesAnimatedOffhand(entity)) {
            return;
        }
        renderAtHand(entity, entity.getOffhandItem(), HumanoidArm.LEFT, poseStack, buffer, packedLight, true);
    }

    @Inject(method = {"renderArmWithItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"}, at = {@At("HEAD")}, cancellable = true)
    private void dualWield$renderPhysicalHands(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo callback) {
        if (LrWeapons.supports(stack) && LrWeaponRender.renderTracked(entity, stack, arm, displayContext, poseStack, buffer, packedLight)) {
            callback.cancel();
            return;
        }
        if (!DualThirdPersonRenderer.usesAnimatedOffhand(entity)) {
            return;
        }
        ItemStack handStack = arm == HumanoidArm.LEFT ? entity.getOffhandItem()
                : ThirdPersonAnimationTracker.visibleMainHand(entity, entity.getMainHandItem());
        boolean handGun = com.tacz.guns.api.item.IGun.getIGunOrNull(handStack) != null;
        if (arm == HumanoidArm.LEFT) {
            if (handGun) {
                callback.cancel();
            }
        } else if (handGun) {
            renderAtHand(entity, handStack, HumanoidArm.RIGHT, poseStack, buffer, packedLight, false);
            callback.cancel();
        }
    }

    private void renderAtHand(LivingEntity entity, ItemStack stack, HumanoidArm physicalArm, PoseStack poseStack, MultiBufferSource buffer, int packedLight, boolean offhand) {
        poseStack.pushPose();
        try {
            getParentModel().translateToHand(physicalArm, poseStack);
            boolean nativeHeldItem = !DualThirdPersonRenderer.isDualMode(entity);
            var playerAnimation = com.ssscript.taczfixes.client.util.dual.ThirdPersonPlayerAnimatorTransforms
                    .capture(entity, physicalArm);
            if (nativeHeldItem) {
                com.ssscript.taczfixes.client.util.dual.ThirdPersonPlayerAnimatorTransforms
                        .applyArmBend(playerAnimation, poseStack);
            }
            DualThirdPersonRenderer.applyItemInHandTransform(poseStack, physicalArm);
            if (nativeHeldItem) {
                com.ssscript.taczfixes.client.util.dual.ThirdPersonPlayerAnimatorTransforms
                        .applyHeldItem(playerAnimation, poseStack);
            }
            if (offhand) {
                DualThirdPersonRenderer.renderOffhand(entity, stack, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
            } else {
                DualThirdPersonRenderer.renderMainhand(entity, stack, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
            }
        } finally {
            poseStack.popPose();
        }
    }
}
