package com.ssscript.taczfixes.client.util.dual;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.BlindFire;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.AimKey;
import com.tacz.guns.compat.shouldersurfing.ShoulderSurfingCompat;
import com.ssscript.taczfixes.client.mixin.OptionsCameraTypeAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.player.Input;
import org.joml.Vector3f;

import java.lang.reflect.Method;

/**
 * Fixed shoulder view for third-person gun use. The corner-ray camera clipping
 * follows the approach used by Shoulder Surfing Reloaded (MIT), simplified to
 * the vanilla camera offset and one fixed shoulder position.
 */
public final class ThirdPersonGunCamera {
    private static final double SHOULDER_OFFSET = 0.75D;
    private static final double CAMERA_CLEARANCE = 0.08D;
    private static final double CAMERA_ORBIT_DISTANCE = 4.0D;
    private static final double AIM_RAY_DISTANCE = 128.0D;
    private static volatile ShotRotation shoulderShotRotation;
    private static LocalPlayer shoulderCameraPlayer;
    private static boolean shoulderCameraActive;
    private static boolean playerAimRotationApplied;
    private static float shoulderCameraXRot;
    private static float shoulderCameraYRot;
    private static float lastPlayerAimXRot;
    private static float lastPlayerAimYRot;
    private static Method shoulderSurfingGetInstance;
    private static Method shoulderSurfingIsActive;
    private static boolean shoulderSurfingBridgeInitialized;
    private static boolean shoulderSurfingBridgeUnavailable;

    private ThirdPersonGunCamera() {
    }

    public static boolean shouldForceFirstPerson() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        return player != null && minecraft.level != null && minecraft.screen == null
                && Config.THIRD_PERSON_ADS_ENABLED.get()
                && !player.isSpectator() && !player.isDeadOrDying()
                && hasGunInEitherHand(player) && !BlindFire.isActive(player)
                && (AimKey.AIM_KEY.isDown() || DualWieldClient.isControllerAimDown());
    }

    public static boolean shouldUseShoulderView() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        return canUseShoulderCamera(player)
                && minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK;
    }

    public static boolean shouldAimWithShoulderView() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        return canUseShoulderCamera(player);
    }

    public static boolean shouldUseShoulderCamera() {
        return canUseShoulderCamera(Minecraft.getInstance().player);
    }

    public static boolean hasGunInEitherHand(LocalPlayer player) {
        return IGun.getIGunOrNull(player.getMainHandItem()) != null
                || IGun.getIGunOrNull(player.getOffhandItem()) != null;
    }

    public static void updatePlayerShoulderAim(LocalPlayer player) {
        // 毫秒级射击任务仅发送主线程发布的旋转快照。
        if (!Minecraft.getInstance().isSameThread()) return;
        if (!canUseShoulderCamera(player) || Minecraft.getInstance().getCameraEntity() != player) {
            stopShoulderCamera(player);
            return;
        }

        activateShoulderCamera(player);
        capturePlayerRotationChange(player);

        Minecraft minecraft = Minecraft.getInstance();
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 look = directionFromRotation(shoulderCameraXRot, shoulderCameraYRot);
        Vec3 target = getShoulderCrosshairTarget(player, camera, look);
        if (target.distanceToSqr(player.getEyePosition()) < 1.0E-4D) {
            target = camera.getPosition().add(look.scale(AIM_RAY_DISTANCE));
        }

        float previousXRot = player.xRotO;
        float previousYRot = player.yRotO;
        float previousHeadYaw = player.yHeadRot;
        float previousBodyYaw = player.yBodyRot;
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target);
        float pitch = player.getXRot();
        float yaw = player.getYRot();
        player.xRotO = previousXRot;
        player.yRotO = previousYRot;
        // Keep network/aim rotation immediate while letting the rendered model
        // follow the crosshair over a few ticks instead of snapping its torso.
        player.yHeadRotO = previousHeadYaw;
        player.yBodyRotO = previousBodyYaw;
        player.yHeadRot = smoothShoulderYaw(previousHeadYaw, yaw, 0.65F, 30.0F);
        player.yBodyRot = smoothShoulderYaw(previousBodyYaw, yaw, 0.65F, 20.0F);
        lastPlayerAimXRot = pitch;
        lastPlayerAimYRot = yaw;
        playerAimRotationApplied = true;
        shoulderShotRotation = new ShotRotation(player.connection, yaw, pitch, player.onGround());
    }

    public static boolean turnShoulderCamera(Entity entity, double yRot, double xRot) {
        if (!(entity instanceof LocalPlayer player) || !canUseShoulderCamera(player)) {
            return false;
        }
        activateShoulderCamera(player);
        capturePlayerRotationChange(player);
        shoulderCameraYRot = Mth.wrapDegrees(shoulderCameraYRot + (float) yRot * 0.15F);
        shoulderCameraXRot = Mth.clamp(shoulderCameraXRot + (float) xRot * 0.15F, -90.0F, 90.0F);
        return true;
    }

    public static void rotateShoulderMovement(Input input) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!canUseShoulderCamera(player)) {
            return;
        }
        activateShoulderCamera(player);
        capturePlayerRotationChange(player);
        float angle = Mth.degreesDifference(player.getYRot(), shoulderCameraYRot) * Mth.DEG_TO_RAD;
        float cosine = Mth.cos(angle);
        float sine = Mth.sin(angle);
        float left = input.leftImpulse;
        float forward = input.forwardImpulse;
        input.leftImpulse = left * cosine - forward * sine;
        input.forwardImpulse = left * sine + forward * cosine;
    }

    public static float getShoulderCameraXRot() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (canUseShoulderCamera(player)) {
            activateShoulderCamera(player);
            capturePlayerRotationChange(player);
            return shoulderCameraXRot;
        }
        return player == null ? 0.0F : player.getXRot();
    }

    public static float getShoulderCameraYRot() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (canUseShoulderCamera(player)) {
            activateShoulderCamera(player);
            capturePlayerRotationChange(player);
            return shoulderCameraYRot;
        }
        return player == null ? 0.0F : player.getYRot();
    }

    public static void sendCachedShoulderShotRotation() {
        ShotRotation rotation = shoulderShotRotation;
        if (rotation != null && Config.SHOULDER_VIEW_ENABLED.get()) {
            rotation.connection().send(new ServerboundMovePlayerPacket.Rot(
                    rotation.yaw(), rotation.pitch(), rotation.onGround()));
        }
    }

    private static Vec3 directionFromRotation(float pitch, float yaw) {
        float pitchRadians = pitch * Mth.DEG_TO_RAD;
        float yawRadians = yaw * Mth.DEG_TO_RAD;
        float horizontalScale = Mth.cos(pitchRadians);
        return new Vec3(-Mth.sin(yawRadians) * horizontalScale,
                -Mth.sin(pitchRadians), Mth.cos(yawRadians) * horizontalScale);
    }

    private static float smoothShoulderYaw(float current, float target, float responsiveness, float maxStep) {
        float difference = Mth.wrapDegrees(target - current);
        return current + Mth.clamp(difference * responsiveness, -maxStep, maxStep);
    }

    private static boolean canUseShoulderCamera(LocalPlayer player) {
        Minecraft minecraft = Minecraft.getInstance();
        return player != null && minecraft.level != null && minecraft.screen == null
                && Config.SHOULDER_VIEW_ENABLED.get()
                && !player.isSpectator() && !player.isDeadOrDying() && !player.isSleeping()
                && hasGunInEitherHand(player)
                && ((OptionsCameraTypeAccessor) minecraft.options).taczfixes$getSelectedCameraType()
                == CameraType.THIRD_PERSON_BACK
                && !isExternalShoulderCameraActive();
    }

    private static void activateShoulderCamera(LocalPlayer player) {
        if (shoulderCameraActive && shoulderCameraPlayer == player) {
            return;
        }
        if (shoulderCameraActive && shoulderCameraPlayer != null) {
            stopShoulderCamera(shoulderCameraPlayer);
        }
        shoulderCameraPlayer = player;
        shoulderCameraXRot = player.getXRot();
        shoulderCameraYRot = player.getYRot();
        shoulderCameraActive = true;
        playerAimRotationApplied = false;
    }

    private static void stopShoulderCamera(LocalPlayer player) {
        shoulderShotRotation = null;
        if (!shoulderCameraActive || shoulderCameraPlayer != player) {
            return;
        }
        player.setXRot(shoulderCameraXRot);
        player.setYRot(shoulderCameraYRot);
        player.xRotO = shoulderCameraXRot;
        player.yRotO = shoulderCameraYRot;
        player.yHeadRot = shoulderCameraYRot;
        player.yHeadRotO = shoulderCameraYRot;
        player.yBodyRot = shoulderCameraYRot;
        player.yBodyRotO = shoulderCameraYRot;
        shoulderCameraPlayer = null;
        shoulderCameraActive = false;
        playerAimRotationApplied = false;
    }

    private static void capturePlayerRotationChange(LocalPlayer player) {
        if (!playerAimRotationApplied || shoulderCameraPlayer != player) {
            return;
        }
        float xRotDelta = Mth.degreesDifference(lastPlayerAimXRot, player.getXRot());
        float yRotDelta = Mth.degreesDifference(lastPlayerAimYRot, player.getYRot());
        shoulderCameraXRot = Mth.clamp(shoulderCameraXRot + xRotDelta, -90.0F, 90.0F);
        shoulderCameraYRot = Mth.wrapDegrees(shoulderCameraYRot + yRotDelta);
        lastPlayerAimXRot = player.getXRot();
        lastPlayerAimYRot = player.getYRot();
    }

    private static Vec3 getShoulderCrosshairTarget(LocalPlayer player, Camera camera, Vec3 look) {
        Vec3 start = camera.getPosition();
        Vec3 end = start.add(look.scale(AIM_RAY_DISTANCE));
        BlockHitResult blockHit = player.level().clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 target = blockHit.getType() == HitResult.Type.MISS ? end : blockHit.getLocation();
        double targetDistance = start.distanceToSqr(target);
        AABB searchBounds = player.getBoundingBox().expandTowards(look.scale(AIM_RAY_DISTANCE)).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(player, start, end, searchBounds,
                entity -> entity.isPickable() && !entity.isSpectator(), targetDistance);
        if (entityHit != null && start.distanceToSqr(entityHit.getLocation()) < targetDistance) {
            return entityHit.getLocation();
        }
        return target;
    }

    private record ShotRotation(ClientPacketListener connection, float yaw, float pitch, boolean onGround) {
    }

    public static Vec3 getShoulderPosition(Camera camera, Entity cameraEntity, BlockGetter level,
                                           float partialTick, Vector3f cameraLeft,
                                           float cameraXRot, float cameraYRot, double offsetScale,
                                           Vec3 interpolatedEyePosition) {
        Vec3 horizontalLeft = new Vec3(-cameraLeft.x(), 0.0D, -cameraLeft.z());
        if (horizontalLeft.lengthSqr() < 1.0E-6D) {
            return camera.getPosition();
        }

        // Camera.setup interpolates its eye height as the player changes pose.
        // Use that same anchor while rebuilding the orbit for the shoulder yaw.
        Vec3 forward = directionFromRotation(cameraXRot, cameraYRot);
        Vec3 target = interpolatedEyePosition.subtract(forward.scale(CAMERA_ORBIT_DISTANCE))
                .add(horizontalLeft.normalize().scale(SHOULDER_OFFSET * offsetScale));
        Vec3 targetOffset = target.subtract(interpolatedEyePosition);
        double allowedDistance = targetOffset.length();
        double clippedDistance = allowedDistance;

        for (int corner = 0; corner < 8; corner++) {
            Vec3 direction = new Vec3(corner & 1, (corner >> 1) & 1, (corner >> 2) & 1)
                    .scale(2.0D).subtract(1.0D, 1.0D, 1.0D);
            Vec3 fromOffset = rotateCameraOffset(direction.scale(
                    Mth.clamp(cameraEntity.getBbWidth() / 2.0D / Mth.sqrt(2.0F), 0.0D, 0.15D)),
                    cameraXRot, cameraYRot);
            Vec3 toOffset = rotateCameraOffset(direction.scale(0.15D), cameraXRot, cameraYRot);
            Vec3 from = interpolatedEyePosition.add(fromOffset);
            Vec3 to = target.add(toOffset);
            HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, cameraEntity));
            if (hit.getType() != HitResult.Type.MISS) {
                double distance = Math.max(0.0D,
                        hit.getLocation().distanceTo(interpolatedEyePosition) - CAMERA_CLEARANCE);
                clippedDistance = Math.min(clippedDistance, distance);
            }
        }

        return clippedDistance < allowedDistance
                ? interpolatedEyePosition.add(targetOffset.normalize().scale(clippedDistance))
                : target;
    }

    private static Vec3 rotateCameraOffset(Vec3 offset, float xRot, float yRot) {
        return offset.xRot(-xRot * Mth.DEG_TO_RAD).yRot(-yRot * Mth.DEG_TO_RAD);
    }

    private static boolean isExternalShoulderCameraActive() {
        if (!ShoulderSurfingCompat.isInstalled() || shoulderSurfingBridgeUnavailable) {
            return false;
        }
        try {
            if (!shoulderSurfingBridgeInitialized) {
                Class<?> api;
                try {
                    api = Class.forName("com.github.exopandora.shouldersurfing.api.client.IShoulderSurfing");
                } catch (ClassNotFoundException ignored) {
                    api = Class.forName("com.github.exopandora.shouldersurfing.api.client.ShoulderSurfing");
                }
                shoulderSurfingGetInstance = api.getMethod("getInstance");
                shoulderSurfingIsActive = api.getMethod("isShoulderSurfing");
                shoulderSurfingBridgeInitialized = true;
            }
            Object instance = shoulderSurfingGetInstance.invoke(null);
            return Boolean.TRUE.equals(shoulderSurfingIsActive.invoke(instance));
        } catch (ReflectiveOperationException | LinkageError exception) {
            shoulderSurfingBridgeUnavailable = true;
            return false;
        }
    }
}
