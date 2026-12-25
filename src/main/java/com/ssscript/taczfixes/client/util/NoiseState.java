package com.ssscript.taczfixes.client.util;

import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.ssscript.taczfixes.common.util.CeaseFireTiming;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.util.time.GunTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;

public final class NoiseState {
    private static final double NEARBY_SHOT_RANGE_SQUARED = 16.0D * 16.0D;
    private static final double NEARBY_FULL_NOISE_RANGE_SQUARED = 4.0D * 4.0D;
    private static final long OCCLUSION_CACHE_MS = 100L;
    private static final Map<UUID, Occlusion> OCCLUSION_CACHE = new HashMap<>();
    private static final SoundEvent RING = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(TaczFixesMod.MOD_ID, "fire_noise_ring"));
    private static double value;
    private static long mainStopAt;
    private static long offhandStopAt;
    private static long nearbyStopAt;
    private static LocalPlayer owner;
    private static RingingSound ringing;
    private static volatile float filterIntensity;
    private static volatile float soundProofingFilterIntensity;
    private static volatile float soundProofingVolumeMultiplier = 1.0F;
    private static volatile float suppressionFilterIntensity;
    private static float ringVolume;
    private static float fireNoiseRingVolume;
    private static float suppressionRingPeak;
    private static float suppressionFilterPeak;
    private static long suppressionRingStartedAt;
    private static long suppressionFilterStartedAt;
    private static long suppressionRingDurationMs;
    private static long suppressionFilterDurationMs;

    private NoiseState() {
    }

    public static void onShot(LocalPlayer player, InteractionHand hand, ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread()) {
            minecraft.execute(() -> onShot(player, hand, stack));
            return;
        }
        IGun gun = IGun.getIGunOrNull(stack);
        if (player != minecraft.player || !player.isAlive() || gun == null) {
            return;
        }
        updateOwner(player);
        int max = Config.FIRE_NOISE_MAX.get();
        if (max <= 0) {
            return;
        }
        long stopAt = GunTime.nowMillis() + ClientCeaseFireTiming.delay(player, hand, stack, gun);
        if (hand == InteractionHand.MAIN_HAND) {
            mainStopAt = stopAt;
        } else {
            offhandStopAt = stopAt;
        }
        addNoise(player, TaczFixesDataManager.resolveFireNoise(stack), max);
    }

    public static void onNearbyShot(LivingEntity shooter, ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread()) {
            minecraft.execute(() -> onNearbyShot(shooter, stack));
            return;
        }
        LocalPlayer player = minecraft.player;
        if (player == null || player == shooter || !player.isAlive() || player.level() != shooter.level()) {
            return;
        }
        double distanceSquared = player.distanceToSqr(shooter);
        if (distanceSquared > NEARBY_SHOT_RANGE_SQUARED) {
            return;
        }
        int max = Config.FIRE_NOISE_MAX.get();
        IGun gun = IGun.getIGunOrNull(stack);
        if (max <= 0 || gun == null) {
            return;
        }
        double attenuation = NEARBY_FULL_NOISE_RANGE_SQUARED / Math.max(NEARBY_FULL_NOISE_RANGE_SQUARED, distanceSquared);
        attenuation *= occlusionAttenuation(player, shooter);
        double noise = TaczFixesDataManager.resolveFireNoise(stack) * attenuation;
        if (noise <= 0.0D) {
            return;
        }
        updateOwner(player);
        long stopAt = GunTime.nowMillis() + CeaseFireTiming.delay(shooter, stack, gun, false);
        nearbyStopAt = Math.max(nearbyStopAt, stopAt);
        addNoise(player, noise, max);
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        updateOwner(player);
        if (player == null || !player.isAlive()) {
            reset();
            return;
        }
        double soundProofing = soundProofing(player);
        soundProofingFilterIntensity = (float) (soundProofing * Config.FIRE_NOISE_SOUND_PROOFING_FILTER_STRENGTH.get());
        soundProofingVolumeMultiplier = (float) (1.0D - 0.5D * soundProofing);
        if (Config.SUPPRESSION_ENABLED.get() && Config.SUPPRESSION_HEARING_ENABLED.get()) {
            updateSuppressionHearing(System.nanoTime());
        } else {
            clearSuppressionHearing();
        }
        if (minecraft.isPaused() || value <= 0.0D) {
            updateRingingVolume();
            ensureRingingSound(minecraft);
            return;
        }

        int max = Config.FIRE_NOISE_MAX.get();
        value = Math.min(value, max);
        long now = GunTime.nowMillis();
        if (now > Math.max(nearbyStopAt, Math.max(mainStopAt, offhandStopAt))
                && !ClientCeaseFireTiming.hasPendingShot(player, InteractionHand.MAIN_HAND, now, mainStopAt)
                && !ClientCeaseFireTiming.hasPendingShot(player, InteractionHand.OFF_HAND, now, offhandStopAt)) {
            boolean filterThresholdReached = value >= Config.FIRE_NOISE_FILTER_THRESHOLD.get();
            boolean tinnitusThresholdReached = value >= Config.FIRE_NOISE_TINNITUS_THRESHOLD.get();
            int decay;
            if (filterThresholdReached && tinnitusThresholdReached) {
                decay = Config.FIRE_NOISE_DECAY_PER_TICK_SEVERE.get();
            } else if (filterThresholdReached || tinnitusThresholdReached) {
                decay = Config.FIRE_NOISE_DECAY_PER_TICK_MILD.get();
            } else {
                decay = Config.FIRE_NOISE_DECAY_PER_TICK_UNAFFECTED.get();
            }
            value = Math.max(0.0D, value - decay);
        }
        updateIntensity(max);

        ensureRingingSound(minecraft);
    }

    public static float filterIntensity() {
        return filterIntensity;
    }

    public static float soundProofingFilterIntensity() {
        return soundProofingFilterIntensity;
    }

    public static float soundProofingVolumeMultiplier() {
        return soundProofingVolumeMultiplier;
    }

    public static float suppressionFilterIntensity() {
        return suppressionFilterIntensity;
    }

    public static void onSuppressionHearing(float strength) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!Config.SUPPRESSION_HEARING_ENABLED.get() || player == null || !player.isAlive()) {
            return;
        }
        if (!minecraft.isSameThread()) {
            minecraft.execute(() -> onSuppressionHearing(strength));
            return;
        }

        updateOwner(player);
        long now = System.nanoTime();
        updateSuppressionHearing(now);
        double protection = soundProofing(player);
        float protectedStrength = (float) (strength * (1.0D - 0.8D * protection));

        long filterDuration = Config.SUPPRESSION_HEARING_FILTER_DURATION_MS.get();
        if (filterDuration > 0L) {
            suppressionFilterPeak = Math.max(suppressionFilterIntensity,
                    protectedStrength * Config.SUPPRESSION_HEARING_FILTER_STRENGTH.get().floatValue());
            suppressionFilterStartedAt = now;
            suppressionFilterDurationMs = filterDuration;
        }

        long ringDuration = Config.SUPPRESSION_HEARING_TINNITUS_DURATION_MS.get();
        if (ringDuration > 0L) {
            suppressionRingPeak = Math.max(currentSuppressionRing(now),
                    protectedStrength * Config.SUPPRESSION_HEARING_TINNITUS_STRENGTH.get().floatValue());
            suppressionRingStartedAt = now;
            suppressionRingDurationMs = ringDuration;
        }
        updateSuppressionHearing(now);
    }

    public static void reset() {
        if (ringing != null) {
            Minecraft.getInstance().getSoundManager().stop(ringing);
            ringing = null;
        }
        owner = null;
        OCCLUSION_CACHE.clear();
        value = 0.0D;
        mainStopAt = offhandStopAt = nearbyStopAt = 0L;
        filterIntensity = soundProofingFilterIntensity = ringVolume = 0.0F;
        soundProofingVolumeMultiplier = 1.0F;
        suppressionFilterIntensity = 0.0F;
        fireNoiseRingVolume = suppressionRingPeak = suppressionFilterPeak = 0.0F;
        suppressionRingStartedAt = suppressionFilterStartedAt = 0L;
        suppressionRingDurationMs = suppressionFilterDurationMs = 0L;
    }

    private static void updateOwner(LocalPlayer player) {
        if (owner != player) {
            reset();
            owner = player;
        }
    }

    private static void addNoise(LocalPlayer player, double noise, int max) {
        value = Math.min(max, value + noise * (1.0D - soundProofing(player)));
        updateIntensity(max);
    }

    private static double soundProofing(LocalPlayer player) {
        double value = player.getAttributeValue(TaczFixesMod.SOUND_PROOFING_ATTRIBUTE.get());
        return Double.isFinite(value) ? Math.max(0.0D, Math.min(1.0D, value)) : 0.0D;
    }

    /**
     * Sound occlusion is intentionally cached for a short period. Gunfire events can arrive
     * several times in one client tick, and tracing every event would make busy firefights
     * needlessly expensive. The cache is keyed by the shooter and invalidated when either
     * endpoint changes block position.
     */
    private static double occlusionAttenuation(LocalPlayer listener, LivingEntity shooter) {
        long now = GunTime.nowMillis();
        UUID id = shooter.getUUID();
        Occlusion cached = OCCLUSION_CACHE.get(id);
        int listenerPos = listener.blockPosition().hashCode();
        int shooterPos = shooter.blockPosition().hashCode();
        if (cached != null && now - cached.time <= OCCLUSION_CACHE_MS
                && cached.listenerPos == listenerPos && cached.shooterPos == shooterPos) {
            return cached.attenuation;
        }

        Vec3 start = listener.getEyePosition();
        Vec3 end = shooter.getEyePosition();
        BlockHitResult hit = listener.level().clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, listener));
        double attenuation = 1.0D;
        if (hit.getType() != HitResult.Type.MISS) {
            var state = listener.level().getBlockState(hit.getBlockPos());
            if (!state.isAir()) {
                double hardness = state.getDestroySpeed(listener.level(), hit.getBlockPos());
                if (hardness < 0.0D) {
                    attenuation = 0.12D;
                } else if (state.isSolidRender(listener.level(), hit.getBlockPos())) {
                    attenuation = 0.30D + 0.18D / (1.0D + Math.sqrt(Math.max(0.0D, hardness)));
                } else {
                    attenuation = 0.72D;
                }
            }
        }
        attenuation = Math.max(0.08D, Math.min(1.0D, attenuation));
        OCCLUSION_CACHE.put(id, new Occlusion(now, listenerPos, shooterPos, attenuation));
        return attenuation;
    }

    private record Occlusion(long time, int listenerPos, int shooterPos, double attenuation) {
    }


    private static void updateIntensity(int max) {
        filterIntensity = clamp01(Config.FIRE_NOISE_FILTER_STRENGTH.get().floatValue()
                * intensity(Config.FIRE_NOISE_FILTER_THRESHOLD.get(), max));
        fireNoiseRingVolume = clamp01(Config.FIRE_NOISE_TINNITUS_STRENGTH.get().floatValue()
                * intensity(Config.FIRE_NOISE_TINNITUS_THRESHOLD.get(), max));
        updateRingingVolume();
    }

    private static void updateSuppressionHearing(long now) {
        suppressionFilterIntensity = currentSuppressionFilter(now);
        updateRingingVolume();
    }

    private static void clearSuppressionHearing() {
        suppressionFilterIntensity = 0.0F;
        suppressionRingPeak = suppressionFilterPeak = 0.0F;
        suppressionRingStartedAt = suppressionFilterStartedAt = 0L;
        suppressionRingDurationMs = suppressionFilterDurationMs = 0L;
        updateRingingVolume();
    }

    private static float currentSuppressionFilter(long now) {
        return decay(suppressionFilterPeak, suppressionFilterStartedAt, suppressionFilterDurationMs, now);
    }

    private static float currentSuppressionRing(long now) {
        return decay(suppressionRingPeak, suppressionRingStartedAt, suppressionRingDurationMs, now);
    }

    private static float decay(float peak, long startedAt, long durationMs, long now) {
        if (peak <= 0.0F || durationMs <= 0L || startedAt == 0L) {
            return 0.0F;
        }
        double elapsedMs = Math.max(0L, now - startedAt) / 1.0E6D;
        return (float) (peak * Math.max(0.0D, 1.0D - elapsedMs / durationMs));
    }

    private static void updateRingingVolume() {
        ringVolume = Math.max(fireNoiseRingVolume, suppressionRingPeak <= 0.0F
                ? 0.0F : currentSuppressionRing(System.nanoTime()));
    }

    private static void ensureRingingSound(Minecraft minecraft) {
        var soundManager = minecraft.getSoundManager();
        if (ringVolume > 0.0F && (ringing == null || !soundManager.isActive(ringing))) {
            ringing = new RingingSound();
            soundManager.play(ringing);
        }
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static float intensity(int threshold, int max) {
        if (value <= threshold || max <= threshold) {
            return 0.0F;
        }
        return (float) ((value - threshold) / (max - threshold));
    }

    private static final class RingingSound extends AbstractTickableSoundInstance {
        private RingingSound() {
            super(RING, SoundSource.PLAYERS, RandomSource.create());
            volume = ringVolume;
            looping = true;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public void tick() {
            volume = ringVolume;
            if (volume <= 0.0F) {
                stop();
            }
        }
    }
}

