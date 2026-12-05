package com.ssscript.taczfixes.client.render;

import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.client.util.NoiseState;
import com.ssscript.taczfixes.common.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TaczFixesMod.MOD_ID, value = Dist.CLIENT)
public final class SuppressionFeedback {
    private static long shakeStartedAt;
    private static long shakeDurationNanos;
    private static float shakeYaw;
    private static float shakePitch;
    private static float shakeRoll;

    private SuppressionFeedback() {
    }

    public static void trigger(Vec3 closestPoint, Vec3 eyePosition, float strength) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || strength <= 0.0F
                || !Config.SUPPRESSION_ENABLED.get()) {
            return;
        }
        if (!minecraft.isSameThread()) {
            minecraft.execute(() -> trigger(closestPoint, eyePosition, strength));
            return;
        }

        if (Config.SUPPRESSION_CAMERA_SHAKE_ENABLED.get() && minecraft.options.getCameraType().isFirstPerson()) {
            addCameraImpulse(minecraft.player, closestPoint, eyePosition, strength, System.nanoTime());
        }
        NoiseState.onSuppressionHearing(strength);
    }

    private static void addCameraImpulse(LocalPlayer player, Vec3 closestPoint,
                                         Vec3 eyePosition, float strength, long now) {
        float remaining = shakeOffset(shakeProgress(now));
        Vec3 forward = Vec3.directionFromRotation(0.0F, player.getYRot());
        Vec3 right = forward.cross(new Vec3(0.0D, 1.0D, 0.0D));
        Vec3 relative = closestPoint.subtract(eyePosition);
        double distance = Math.max(0.25D, relative.length());
        float side = clamp((float) (relative.dot(right) / distance), -1.0F, 1.0F);
        float vertical = clamp((float) (relative.y / distance), -1.0F, 1.0F);
        float amount = strength * Config.SUPPRESSION_CAMERA_SHAKE_STRENGTH.get().floatValue();

        // Keep a vertical kick even when the bullet passes straight ahead at eye height.
        float pitchKick = Math.copySign(0.9F + 1.2F * Math.abs(vertical), -vertical);
        shakeYaw = clamp(shakeYaw * remaining - side * amount * 2.4F, -4.0F, 4.0F);
        shakePitch = clamp(shakePitch * remaining + pitchKick * amount, -3.0F, 3.0F);
        shakeRoll = clamp(shakeRoll * remaining - side * amount * 3.0F, -5.0F, 5.0F);
        shakeStartedAt = now;
        shakeDurationNanos = Config.SUPPRESSION_CAMERA_SHAKE_DURATION_MS.get() * 1_000_000L;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || event.getCamera().getEntity() != minecraft.player
                || !minecraft.options.getCameraType().isFirstPerson()
                || !Config.SUPPRESSION_ENABLED.get() || !Config.SUPPRESSION_CAMERA_SHAKE_ENABLED.get()) {
            clearCameraImpulse();
            return;
        }
        double progress = shakeProgress(System.nanoTime());
        if (progress >= 1.0D) {
            clearCameraImpulse();
            return;
        }
        float offset = shakeOffset(progress);
        event.setYaw(event.getYaw() + shakeYaw * offset);
        event.setPitch(event.getPitch() + shakePitch * offset);
        event.setRoll(event.getRoll() + shakeRoll * offset);
    }

    private static double shakeProgress(long now) {
        if (shakeDurationNanos <= 0L || shakeStartedAt == 0L) {
            return 1.0D;
        }
        double elapsed = Math.max(0L, now - shakeStartedAt);
        return Math.min(1.0D, elapsed / shakeDurationNanos);
    }

    private static float shakeOffset(double progress) {
        double remaining = 1.0D - progress;
        return (float) (remaining * remaining * Math.cos(progress * Math.PI * 4.0D));
    }

    private static void clearCameraImpulse() {
        shakeYaw = shakePitch = shakeRoll = 0.0F;
        shakeStartedAt = shakeDurationNanos = 0L;
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clearCameraImpulse();
        }
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
