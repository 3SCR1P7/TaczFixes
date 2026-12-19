package com.ssscript.taczfixes.client.mixin;

import com.ssscript.taczfixes.client.util.dual.ThirdPersonGunCamera;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.util.math.SecondOrderDynamics;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class MixinThirdPersonGunCamera {
    @Shadow @Final private Vector3f left;
    @Shadow private float xRot;
    @Shadow private float yRot;
    @Shadow private float eyeHeight;
    @Shadow private float eyeHeightOld;
    @Shadow private BlockGetter level;
    @Shadow private Entity entity;
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void taczfixes$applyGunShoulderOffset(BlockGetter level, Entity entity, boolean detached,
                                                  boolean mirrored, float partialTick, CallbackInfo ci) {
        if (this.entity == null || this.entity != net.minecraft.client.Minecraft.getInstance().player
                || !ThirdPersonGunCamera.shouldUseShoulderCamera()) {
            return;
        }
        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(
                net.minecraft.client.Minecraft.getInstance().player);
        SecondOrderDynamics aimingDynamics =
                MixinFirstPersonRenderGunEventAccessor.taczfixes$getAimingDynamics();
        aimingDynamics.update(operator.getClientAimingProgress(partialTick));

        this.setRotation(ThirdPersonGunCamera.getShoulderCameraYRot(),
                ThirdPersonGunCamera.getShoulderCameraXRot());
        if (!ThirdPersonGunCamera.shouldUseShoulderView() || this.level == null) {
            return;
        }
        Camera camera = (Camera) (Object) this;
        net.minecraft.world.phys.Vec3 interpolatedEyePosition = this.entity.getPosition(partialTick)
                .add(0.0D, net.minecraft.util.Mth.lerp(partialTick, this.eyeHeightOld, this.eyeHeight), 0.0D);
        net.minecraft.world.phys.Vec3 position = ThirdPersonGunCamera.getShoulderPosition(
                camera, this.entity, this.level, partialTick, this.left, this.xRot, this.yRot,
                1.0D, interpolatedEyePosition);
        this.setPosition(position.x, position.y, position.z);
    }

}
