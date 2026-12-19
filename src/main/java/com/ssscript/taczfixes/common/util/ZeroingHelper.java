package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.data.AttachmentTaczFixesData;
import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.ssscript.taczfixes.common.data.CustomSlotDefinition;
import com.ssscript.taczfixes.common.data.CustomSlotManager;
import com.ssscript.taczfixes.common.data.ZeroingSettings;
import com.ssscript.taczfixes.common.mixin.bullet.MixinEntityKineticBulletAccessor;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared optic selection and air trajectory calculations for sight zeroing. */
public final class ZeroingHelper {
    private static final String TAG_KEY = "TaczFixesZeroing";
    private static final String ACTIVE_SLOT = "ActiveSlot";
    private static final String DISTANCES = "Distances";
    private static final String AUTO_DISTANCES = "AutoDistances";
    private static final double MAX_MEASUREMENT_RANGE = 512.0;
    private static final double MIN_SPEED = 1.0E-5;
    private static final double MAX_CORRECTION = Math.PI / 4.0;
    private static final int MAX_FLIGHT_TICKS = 600;

    private ZeroingHelper() {
    }

    public static ResourceLocation opticId(ItemStack stack, String slot) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return null;
        ResourceLocation id;
        if (slot == null) {
            id = gun.getAttachmentId(stack, AttachmentType.SCOPE);
            if (id == null || DefaultAssets.isEmptyAttachmentId(id)) {
                id = gun.getBuiltInAttachmentId(stack, AttachmentType.SCOPE);
            }
        } else {
            CustomSlotDefinition definition = CustomSlotManager.getSlot(stack, slot);
            if (definition == null || !CustomSlotManager.isDependenceMet(gun.getGunId(stack), stack, definition)) {
                return null;
            }
            id = CustomSlotStorage.getAttachmentId(stack, slot);
        }
        return id == null || DefaultAssets.isEmptyAttachmentId(id) ? null : id;
    }

    public static ZeroingSettings settings(ResourceLocation optic) {
        if (optic == null) return ZeroingSettings.EMPTY;
        AttachmentTaczFixesData data = AttachmentTaczFixesManager.resolveData(optic);
        return data == null ? ZeroingSettings.EMPTY : data.zeroing;
    }

    public static boolean hasSavedSlot(ItemStack stack) {
        return state(stack).contains(ACTIVE_SLOT, 8);
    }

    /** An absent or removed custom optic falls back to the standard scope slot. */
    public static String activeSlot(ItemStack stack) {
        String slot = state(stack).getString(ACTIVE_SLOT);
        return slot.isEmpty() || opticId(stack, slot) == null ? null : slot;
    }

    public static void select(ItemStack stack, String slot, ResourceLocation optic, double distance, boolean automatic) {
        updateTag(stack, tag -> {
            CompoundTag state = tag.getCompound(TAG_KEY);
            state.putString(ACTIVE_SLOT, slot == null ? "" : slot);
            if (optic != null && distance > 0.0) {
                String opticKey = optic.toString();
                CompoundTag distances = state.getCompound(DISTANCES);
                distances.putDouble(opticKey, distance);
                state.put(DISTANCES, distances);
                CompoundTag autoDistances = state.getCompound(AUTO_DISTANCES);
                if (automatic) autoDistances.putBoolean(opticKey, true);
                else autoDistances.remove(opticKey);
                if (autoDistances.isEmpty()) state.remove(AUTO_DISTANCES);
                else state.put(AUTO_DISTANCES, autoDistances);
            }
            tag.put(TAG_KEY, state);
        });
    }

    public static boolean isAutomatic(ItemStack stack, ZeroingSettings settings, ResourceLocation optic) {
        return optic != null && settings.automatic()
                && state(stack).getCompound(AUTO_DISTANCES).getBoolean(optic.toString());
    }

    public static double distance(ItemStack stack, ZeroingSettings settings, ResourceLocation optic) {
        if (optic == null || !settings.enabled()) return 0.0;
        CompoundTag state = state(stack);
        String opticKey = optic.toString();
        double saved = state.getCompound(DISTANCES).getDouble(opticKey);
        boolean savedAutomatic = state.getCompound(AUTO_DISTANCES).getBoolean(opticKey);
        if (savedAutomatic ? settings.automatic() && saved >= MIN_SPEED && saved <= MAX_MEASUREMENT_RANGE
                : settings.distances().contains(saved)) return saved;
        return settings.distances().isEmpty() ? 0.0 : settings.distances().get(0);
    }

    public static double distance(ItemStack stack, String slot) {
        ResourceLocation optic = opticId(stack, slot);
        return distance(stack, settings(optic), optic);
    }

    /** Measures the horizontal distance corresponding to the nearest visible aim-ray hit. */
    public static double measureDistance(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(MAX_MEASUREMENT_RANGE));
        ClipContext clip = new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player);
        SightTrace trace = BlockGetter.traverseBlocks(start, end, clip, (context, pos) -> {
            // Stop at the edge of loaded terrain without asking the server to load another chunk.
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) return new SightTrace(new AABB(pos).clip(start, end).orElse(start), false);
            var block = chunk.getBlockState(pos);
            var shape = context.getBlockShape(block, level, pos);
            var hit = level.clipWithInteractionOverride(start, end, pos, shape, block);
            return hit == null ? null : new SightTrace(hit.getLocation(), true);
        }, context -> new SightTrace(end, false));

        double rayLengthSquared = start.distanceToSqr(trace.end);
        if (rayLengthSquared <= MIN_SPEED * MIN_SPEED) return 0.0;
        var entity = ProjectileUtil.getEntityHitResult(player, start, trace.end, new AABB(start, trace.end).inflate(1.0),
                target -> !target.isSpectator() && target.isPickable(), rayLengthSquared);
        Vec3 hit = entity != null ? entity.getLocation() : trace.blockHit ? trace.end : null;
        if (hit == null) return 0.0;
        double distance = hit.subtract(start).horizontalDistance();
        return distance >= MIN_SPEED ? Math.min(distance, MAX_MEASUREMENT_RANGE) : 0.0;
    }

    private record SightTrace(Vec3 end, boolean blockHit) {
    }

    private static CompoundTag state(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return new CompoundTag();
        CompoundTag tag = ItemNbt.get(stack);
        return tag == null ? new CompoundTag() : tag.getCompound(TAG_KEY);
    }

    private static void updateTag(ItemStack stack, java.util.function.Consumer<CompoundTag> action) {
        ItemNbt.mutate(stack, action);
    }

    public static void apply(Projectile projectile, ItemStack stack, ShooterDataHolder shooter, float pitch, float yaw) {
        if (!(projectile instanceof EntityKineticBullet bullet) || projectile.level().isClientSide()
                || stack.isEmpty() || shooter == null || !shooter.isAiming) return;
        double distance = distance(stack, activeSlot(stack));
        if (distance <= 0.0) return;

        Vec3 velocity = projectile.getDeltaMovement();
        double speed = velocity.length();
        double horizontal = velocity.horizontalDistance();
        if (!(horizontal > MIN_SPEED) || !Double.isFinite(speed)) return;

        MixinEntityKineticBulletAccessor properties = (MixinEntityKineticBulletAccessor) (Object) bullet;
        float gravity = properties.taczfixes$getGravity();
        float friction = properties.taczfixes$getFriction();
        int life = properties.taczfixes$getLife();
        double sightElevation = -Math.toRadians(pitch);
        var level = bullet.level();
        Vec3 acceleration = WindBallistics.acceleration(DimensionWind.sample(level),
                ((WindSensitiveBullet) bullet).taczfixes$windSensitivity(), gravity, friction);
        double elevationCorrection = correction(distance, sightElevation, speed, gravity, friction, life);
        double yawCorrection = 0.0;
        if (acceleration.lengthSqr() > 0.0) {
            Vec3 forward = Vec3.directionFromRotation(0.0F, yaw);
            var flight = new WindBallistics.Flight(speed, gravity, friction, life, bullet.getY(),
                    level.getSeaLevel(), forward, acceleration);
            var zero = flight.zero(distance, sightElevation, elevationCorrection);
            if (zero != null) {
                elevationCorrection = zero.elevation();
                yawCorrection = zero.yaw();
            }
        }
        if (elevationCorrection == 0.0 && yawCorrection == 0.0) return;
        double elevation = Math.atan2(velocity.y, horizontal) + elevationCorrection;
        if (Math.abs(elevation) >= Math.PI / 2.0) return;
        double horizontalScale = speed * Math.cos(elevation) / horizontal;
        double sinYaw = Math.sin(yawCorrection);
        double cosYaw = Math.cos(yawCorrection);
        double correctedX = (velocity.x * cosYaw - velocity.z * sinYaw) * horizontalScale;
        double correctedY = speed * Math.sin(elevation);
        double correctedZ = (velocity.z * cosYaw + velocity.x * sinYaw) * horizontalScale;
        projectile.setDeltaMovement(correctedX, correctedY, correctedZ);

        float correctedYaw = (float) Math.toDegrees(Math.atan2(correctedX, correctedZ));
        float correctedPitch = (float) Math.toDegrees(Math.atan2(correctedY, Math.hypot(correctedX, correctedZ)));
        bullet.setYRot(correctedYaw);
        bullet.setXRot(correctedPitch);
        bullet.yRotO = correctedYaw;
        bullet.xRotO = correctedPitch;
    }

    public static double correction(double distance, double elevation, double speed, float gravity, float friction, int life) {
        if (!(distance > 0.0) || !(speed > MIN_SPEED) || !Double.isFinite(speed) || !Double.isFinite(elevation)
                || Math.abs(elevation) >= Math.PI / 2.0 || !(gravity > 0.0F) || !Float.isFinite(gravity)
                || !Float.isFinite(friction) || friction >= 1.0F || life <= 0) return 0.0;

        double targetHeight = Math.tan(elevation) * distance;
        double error = heightAtDistance(distance, elevation, speed, gravity, friction, life) - targetHeight;
        if (!Double.isFinite(error) || error >= -1.0E-8) return 0.0;

        double max = Math.min(MAX_CORRECTION, Math.PI / 2.0 - elevation - 1.0E-4);
        if (max <= 0.0) return 0.0;
        double low = 0.0;
        for (int step = 1; step <= 16; step++) {
            double high = max * step / 16.0;
            double height = heightAtDistance(distance, elevation + high, speed, gravity, friction, life);
            if (!Double.isFinite(height)) {
                // Near the range limit, the last reachable trajectory may land above the sight line.
                double reachable = low;
                double unreachable = high;
                for (int i = 0; i < 16; i++) {
                    double mid = (reachable + unreachable) * 0.5;
                    double value = heightAtDistance(distance, elevation + mid, speed, gravity, friction, life);
                    if (Double.isFinite(value)) reachable = mid;
                    else unreachable = mid;
                }
                high = reachable;
                height = heightAtDistance(distance, elevation + high, speed, gravity, friction, life);
                if (height < targetHeight) return 0.0;
            }
            if (height >= targetHeight) {
                for (int i = 0; i < 18; i++) {
                    double mid = (low + high) * 0.5;
                    if (heightAtDistance(distance, elevation + mid, speed, gravity, friction, life) >= targetHeight) {
                        high = mid;
                    } else {
                        low = mid;
                    }
                }
                return (low + high) * 0.5;
            }
            low = high;
        }
        return 0.0;
    }

    /** TaCZ moves along the current velocity, then applies drag and gravity. */
    public static double heightAtDistance(double distance, double elevation, double speed,
                                          float gravity, float friction, int life) {
        double horizontal = speed * Math.cos(elevation);
        double vertical = speed * Math.sin(elevation);
        double drag = 1.0F - friction;
        double height = 0.0;
        int limit = Math.min(life, MAX_FLIGHT_TICKS);
        for (int tick = 0; tick < limit && horizontal > MIN_SPEED; tick++) {
            if (distance <= horizontal) return height + vertical * distance / horizontal;
            distance -= horizontal;
            height += vertical;
            horizontal *= drag;
            vertical = vertical * drag - gravity;
        }
        return Double.NaN;
    }
}
