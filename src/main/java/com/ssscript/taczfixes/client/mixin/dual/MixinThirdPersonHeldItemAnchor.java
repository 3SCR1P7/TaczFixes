package com.ssscript.taczfixes.client.mixin.dual;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.util.dual.ThirdPersonAnimationTracker;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerModel.class)
public abstract class MixinThirdPersonHeldItemAnchor {
    @WrapOperation(
            method = "translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/geom/ModelPart;translateAndRotate(Lcom/mojang/blaze3d/vertex/PoseStack;)V")
    )
    private void taczfixes$keepGunAtBaseArmPose(ModelPart arm, PoseStack poseStack, Operation<Void> original) {
        ThirdPersonAnimationTracker.withHeldItemAnchor(arm, poseStack,
                () -> original.call(new Object[]{arm, poseStack}));
    }
}
