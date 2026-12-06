package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.mixin.bullet.MixinEntityKineticBulletAccessor;
import com.tacz.guns.config.common.AmmoConfig;
import com.tacz.guns.config.sync.SyncConfig;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.network.message.ServerMessageBulletHitBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BlockPenetrationLogic {
    private static final double PASS_EPSILON = 0.006D;
    private static final double RAY_EPSILON = 1.0E-7D;
    private static final Map<Integer, ImpactStamp> RECENT_IMPACTS = new HashMap<>();
    private static final Map<UUID, PenetrationState> PENETRATION_STATES = new HashMap<>();

    private BlockPenetrationLogic() {
    }

    public static HitOutcome onBlockHit(EntityKineticBullet bullet, BlockHitResult hit, BlockState state) {
        if (!Config.BLOCK_PENETRATION_ENABLED.get() || hit == null || hit.getType() == HitResult.Type.MISS
                || bullet.level().isClientSide || !(bullet.level() instanceof ServerLevel level)) {
            return HitOutcome.NONE;
        }

        long tick = level.getGameTime();
        long blockPosition = hit.getBlockPos().asLong();
        PenetrationState penetrationState = PENETRATION_STATES.get(bullet.getUUID());
        if (penetrationState != null && tick - penetrationState.lastImpactTick > 200L) {
            PENETRATION_STATES.remove(bullet.getUUID());
        }
        ImpactStamp previous = RECENT_IMPACTS.get(bullet.getId());
        if (previous != null && previous.tick == tick && previous.position == blockPosition) {
            return previous.outcome;
        }

        HitOutcome outcome = tryPenetrate(bullet, hit, state, level, tick);
        rememberImpact(bullet.getId(), tick, blockPosition, outcome);
        return outcome;
    }

    private static HitOutcome tryPenetrate(EntityKineticBullet bullet, BlockHitResult hit, BlockState state,
                                           ServerLevel level, long tick) {
        BlockPos pos = hit.getBlockPos().immutable();
        if (Config.BULLET_PIERCE_GLASS.get() && AmmoConfig.DESTROY_GLASS.get()
                && GlassBlockUtil.isGlass(state)) {
            return HitOutcome.NONE;
        }
        if (!canPenetrate(level, bullet.getOwner(), pos, state)) {
            return HitOutcome.NONE;
        }

        Vec3 movement = bullet.getDeltaMovement();
        if (movement.lengthSqr() < 1.0E-8D) {
            return HitOutcome.NONE;
        }
        Vec3 direction = movement.normalize();
        if (((MixinEntityKineticBulletAccessor) bullet).taczfixes$isExplosive()) {
            return HitOutcome.NONE;
        }
        Exit exit = findExit(hit.getLocation(), direction, state.getCollisionShape(level, pos), pos);
        if (exit == null || !Double.isFinite(exit.distance) || exit.distance <= 0.0D) {
            return HitOutcome.NONE;
        }

        MixinEntityKineticBulletAccessor access = (MixinEntityKineticBulletAccessor) bullet;
        double hardness = state.getDestroySpeed(level, pos);
        PenetrationState previousState = PENETRATION_STATES.get(bullet.getUUID());
        double totalBudget;
        double spentBudget;
        if (previousState == null) {
            Float armorIgnore = access.taczfixes$modifyProperty("armor_ignore", Float.class, 0.0F);
            double armorIgnoreValue = armorIgnore == null ? 0.0D : armorIgnore;
            BulletPenetrationAccess bulletAccess = (BulletPenetrationAccess) bullet;
            double damagePower = Math.sqrt(Math.max(0.0D, bullet.getDamage(hit.getLocation())))
                    * (1.0D + armorIgnoreValue)
                    * bulletAccess.taczfixes$getPenetrationAbilityMultiplier()
                    * bulletAccess.taczfixes$getPenetrationRandomMultiplier();
            totalBudget = damagePower * Config.BLOCK_PENETRATION_SCALE.get();
            spentBudget = 0.0D;
        } else {
            totalBudget = previousState.totalBudget;
            spentBudget = previousState.spentBudget;
        }

        double effectiveThickness = Math.max(exit.distance, 0.1D);
        double blockCost = effectiveThickness * (Math.sqrt(hardness) + 0.1D * hardness + 1.0D);
        double remainingBudget = totalBudget - spentBudget;
        if (!Double.isFinite(blockCost) || !Double.isFinite(totalBudget)
                || blockCost > remainingBudget + RAY_EPSILON) {
            return HitOutcome.NONE;
        }

        boolean joinedPreviousBlock = previousState != null && previousState.lastExitPoint != null
                && hit.getLocation().distanceToSqr(previousState.lastExitPoint) <= 0.05D * 0.05D;
        if (!joinedPreviousBlock) {
            sendHitEffect(level, bullet, pos, hit.getLocation(), hit.getDirection());
        }

        double updatedSpentBudget = Math.min(totalBudget, spentBudget + blockCost);
        double updatedRemainingBudget = totalBudget - updatedSpentBudget;
        float damageMultiplier = (float) clampFinite(updatedRemainingBudget / totalBudget, 0.0D, 1.0D);
        ((BulletPenetrationAccess) bullet).taczfixes$setPenetrationDamageMultiplier(damageMultiplier);

        boolean joinedNextBlock = hasAdjacentCollision(level, exit.point, direction);
        if (!joinedNextBlock) {
            sendHitEffect(level, bullet, pos, exit.point, exit.face);
        }
        rememberPenetration(bullet.getUUID(), new PenetrationState(totalBudget, updatedSpentBudget, tick,
                joinedNextBlock ? exit.point : null), tick);
        Vec3 nextPosition = exit.point.add(direction.scale(PASS_EPSILON)).subtract(movement);
        bullet.setPos(nextPosition.x, nextPosition.y, nextPosition.z);
        return new HitOutcome(true);
    }

    private static boolean canPenetrate(ServerLevel level, Entity owner, BlockPos pos, BlockState state) {
        if (state.isAir() || state.hasBlockEntity() || state.getRenderShape() != RenderShape.MODEL
                || state.getDestroySpeed(level, pos) < 0.0F || state.getCollisionShape(level, pos).isEmpty()
                || !level.getWorldBorder().isWithinBounds(pos)) {
            return false;
        }
        return !(owner instanceof Player player) || player.mayBuild() && level.mayInteract(player, pos);
    }

    private static Exit findExit(Vec3 start, Vec3 direction, VoxelShape shape, BlockPos pos) {
        List<RayInterval> intervals = new ArrayList<>();
        for (AABB localBox : shape.toAabbs()) {
            AABB box = localBox.move(pos);
            RayInterval interval = intersect(start, direction, box);
            if (interval != null && interval.exit > RAY_EPSILON) {
                intervals.add(interval);
            }
        }
        intervals.sort(Comparator.comparingDouble(RayInterval::entry));

        RayInterval merged = null;
        for (RayInterval interval : intervals) {
            if (merged == null) {
                if (interval.entry <= RAY_EPSILON) {
                    merged = interval;
                }
                continue;
            }
            if (interval.entry > merged.exit + RAY_EPSILON) {
                break;
            }
            if (interval.exit > merged.exit) {
                merged = new RayInterval(merged.entry, interval.exit, interval.exitFace);
            }
        }
        if (merged == null || merged.exit <= RAY_EPSILON || merged.exitFace == null) {
            return null;
        }
        return new Exit(start.add(direction.scale(merged.exit)), merged.exit, merged.exitFace);
    }

    private static RayInterval intersect(Vec3 start, Vec3 direction, AABB box) {
        double entry = Double.NEGATIVE_INFINITY;
        double exit = Double.POSITIVE_INFINITY;
        Direction exitFace = null;
        double[] origin = {start.x, start.y, start.z};
        double[] vector = {direction.x, direction.y, direction.z};
        double[] minimum = {box.minX, box.minY, box.minZ};
        double[] maximum = {box.maxX, box.maxY, box.maxZ};
        Direction[] positiveFaces = {Direction.EAST, Direction.UP, Direction.SOUTH};
        Direction[] negativeFaces = {Direction.WEST, Direction.DOWN, Direction.NORTH};

        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(vector[axis]) < RAY_EPSILON) {
                if (origin[axis] < minimum[axis] - RAY_EPSILON
                        || origin[axis] > maximum[axis] + RAY_EPSILON) {
                    return null;
                }
                continue;
            }

            double near = (minimum[axis] - origin[axis]) / vector[axis];
            double far = (maximum[axis] - origin[axis]) / vector[axis];
            if (near > far) {
                double swap = near;
                near = far;
                far = swap;
            }
            entry = Math.max(entry, near);
            if (far < exit) {
                exit = far;
                exitFace = vector[axis] > 0.0D ? positiveFaces[axis] : negativeFaces[axis];
            }
            if (entry > exit + RAY_EPSILON) {
                return null;
            }
        }
        return exitFace == null ? null : new RayInterval(entry, exit, exitFace);
    }

    private static boolean hasAdjacentCollision(ServerLevel level, Vec3 exitPoint, Vec3 direction) {
        double segmentLength = PASS_EPSILON * 2.0D;
        Vec3 start = exitPoint.subtract(direction.scale(PASS_EPSILON));
        BlockPos nextPos = BlockPos.containing(exitPoint.add(direction.scale(RAY_EPSILON * 4.0D)));
        BlockState nextState = level.getBlockState(nextPos);
        VoxelShape nextShape = nextState.getCollisionShape(level, nextPos);
        if (nextShape.isEmpty()) {
            return false;
        }
        for (AABB localBox : nextShape.toAabbs()) {
            RayInterval interval = intersect(start, direction, localBox.move(nextPos));
            if (interval != null && interval.exit > RAY_EPSILON
                    && interval.entry <= segmentLength + RAY_EPSILON) {
                return true;
            }
        }
        return false;
    }

    private static void rememberPenetration(UUID bulletId, PenetrationState state, long tick) {
        PENETRATION_STATES.put(bulletId, state);
        if (PENETRATION_STATES.size() > 512) {
            Iterator<Map.Entry<UUID, PenetrationState>> iterator = PENETRATION_STATES.entrySet().iterator();
            while (iterator.hasNext()) {
                if (iterator.next().getValue().lastImpactTick < tick - 200L) {
                    iterator.remove();
                }
            }
        }
    }

    public static void sendHitEffect(ServerLevel level, EntityKineticBullet bullet, BlockPos pos,
                                     Vec3 position, Direction face) {
        if (bullet.getAmmoId() == null || bullet.getGunId() == null || bullet.getGunDisplayId() == null) {
            return;
        }
        ServerMessageBulletHitBlock message = new ServerMessageBulletHitBlock(position, face, pos,
                bullet.getAmmoId().toString(), bullet.getGunId().toString(), bullet.getGunDisplayId().toString(),
                ((MixinEntityKineticBulletAccessor) bullet).taczfixes$isIncendiary());
        int maxDistance = SyncConfig.BULLET_HIT_BLOCK_EFFECT_SEND_DISTANCE.get();
        double maxDistanceSqr = (double) maxDistance * maxDistance;
        for (ServerPlayer player : level.players()) {
            if (maxDistance <= 0 || player == bullet.getOwner()
                    || player.distanceToSqr(position) <= maxDistanceSqr) {
                com.tacz.guns.network.NetworkHandler.CHANNEL.send(
                        net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player), message);
            }
        }
    }

    private static void rememberImpact(int bulletId, long tick, long position, HitOutcome outcome) {
        RECENT_IMPACTS.put(bulletId, new ImpactStamp(tick, position, outcome));
        if (RECENT_IMPACTS.size() > 512) {
            Iterator<Map.Entry<Integer, ImpactStamp>> iterator = RECENT_IMPACTS.entrySet().iterator();
            while (iterator.hasNext()) {
                if (iterator.next().getValue().tick < tick - 2L) {
                    iterator.remove();
                }
            }
        }
    }

    private static double clampFinite(double value, double minimum, double maximum) {
        return Double.isFinite(value) ? Math.max(minimum, Math.min(maximum, value)) : minimum;
    }

    public record HitOutcome(boolean passThrough) {
        public static final HitOutcome NONE = new HitOutcome(false);
    }

    private record Exit(Vec3 point, double distance, Direction face) {
    }

    private record RayInterval(double entry, double exit, Direction exitFace) {
    }

    private record ImpactStamp(long tick, long position, HitOutcome outcome) {
    }

    private record PenetrationState(double totalBudget, double spentBudget, long lastImpactTick,
                                    Vec3 lastExitPoint) {
    }
}
