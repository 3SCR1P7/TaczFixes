package com.ssscript.taczfixes.client.mixin.dual;

import com.ssscript.taczfixes.client.util.dual.DualThirdPersonArmPose;
import com.ssscript.taczfixes.client.util.dual.ThirdPersonAnimationTracker;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {PlayerModel.class}, priority = 800)
public abstract class MixinDualPlayerModel<T extends LivingEntity> extends HumanoidModel<T> {

    @Unique
    private boolean taczfixes$trackedLastPose;
    @Unique
    private float taczfixes$baseHeadRoll;

    protected MixinDualPlayerModel(ModelPart root) {
        super(root);
    }

    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"}, at = {@At("HEAD")})
    private void taczfixes$beginThirdPersonTracking(T entity, float limbSwing, float limbSwingAmount,
                                                   float ageInTicks, float netHeadYaw, float headPitch,
                                                   CallbackInfo callback) {
        if (taczfixes$trackedLastPose) {
            head.zRot = taczfixes$baseHeadRoll;
            taczfixes$trackedLastPose = false;
        }
        ThirdPersonAnimationTracker.beginHumanoidPose(rightArm, leftArm);
    }

    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"}, at = {@At("TAIL")})
    private void dualWield$mirrorPlayerArm(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo callback) {
        taczfixes$baseHeadRoll = head.zRot;
        if (DualThirdPersonArmPose.mirrorRightArm(entity, this.body, this.head, this.rightArm, this.leftArm)) {
            ((PlayerModel<?>) (Object) this).leftSleeve.copyFrom(this.leftArm);
        }
        boolean slimArms = entity instanceof AbstractClientPlayer player
                && player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        taczfixes$trackedLastPose = ThirdPersonAnimationTracker.applyHumanoidPose(entity, this,
                slimArms, limbSwing, limbSwingAmount);
        if (ThirdPersonAnimationTracker.applyBlindFirePose(entity, this, slimArms) || taczfixes$trackedLastPose) {
            PlayerModel<?> model = (PlayerModel<?>) (Object) this;
            model.rightSleeve.copyFrom(rightArm);
            model.leftSleeve.copyFrom(leftArm);
            model.hat.copyFrom(head);
        }
    }
}
