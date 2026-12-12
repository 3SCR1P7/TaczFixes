package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.mixin.bullet.MixinEntityKineticBulletAccessor;
import com.tacz.guns.config.common.AmmoConfig;
import com.tacz.guns.config.sync.SyncConfig;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.network.message.ServerMessageBulletHitBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
        BulletPenetrationAccess bulletAccess = (BulletPenetrationAccess) bullet;
        boolean enabled = Config.BLOCK_PENETRATION_ENABLED.get();
        bulletAccess.taczfixes$setBlockPenetrationOutcome(enabled, false);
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
            bulletAccess.taczfixes$setBlockPenetrationOutcome(true, previous.outcome.passThrough());
            return previous.outcome;
        }

        HitOutcome outcome = tryPenetrate(bullet, hit, state, level, tick);
        bulletAccess.taczfixes$setBlockPenetrationOutcome(true, outcome.passThrough());
        rememberImpact(bullet.getId(), tick, blockPosition, outcome);
        return outcome;
    }

    private static HitOutcome tryPenetrate(EntityKineticBullet bullet, BlockHitResult hit, BlockState state,
                                           ServerLevel level, long tick) {
        BlockPos pos = hit.getBlockPos().immutable();
        if (GlassBlockUtil.isGlass(state)
                && (!Config.BULLET_PIERCE_GLASS.get() || !AmmoConfig.DESTROY_GLASS.get())) {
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
            totalBudget = createTotalBudget(bullet, hit.getLocation(), armorIgnoreValue);
            spentBudget = 0.0D;
        } else {
            totalBudget = previousState.totalBudget;
            spentBudget = previousState.spentBudget;
        }

        double effectiveThickness = Math.max(exit.distance, 0.1D);
        double blockCost = effectiveThickness * getHardnessBudgetFactor(hardness);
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
        float damageMultiplier = (float) calculateDamageMultiplier(totalBudget, updatedSpentBudget,
                ((BulletPenetrationAccess) bullet).taczfixes$getPierceDamageReduction());
        ((BulletPenetrationAccess) bullet).taczfixes$setPenetrationDamageMultiplier(damageMultiplier);

        boolean joinedNextBlock = hasAdjacentCollision(level, exit.point, direction);
        if (!joinedNextBlock) {
            sendHitEffect(level, bullet, pos, exit.point, exit.face);
        }
        if (Config.BULLET_PIERCE_GLASS.get() && AmmoConfig.DESTROY_GLASS.get()
                && GlassBlockUtil.isGlass(state)) {
            level.destroyBlock(pos, false, bullet.getOwner());
        }
        rememberPenetration(bullet.getUUID(), new PenetrationState(totalBudget, updatedSpentBudget, tick,
                joinedNextBlock ? exit.point : null), tick);
        Vec3 nextPosition = exit.point.add(direction.scale(PASS_EPSILON)).subtract(movement);
        bullet.setPos(nextPosition.x, nextPosition.y, nextPosition.z);
        return new HitOutcome(true);
    }

    public static EntityHitPreparation prepareEntityHit(EntityKineticBullet bullet, Entity entity,
                                                        Vec3 hitPosition, Vec3 startVec, Vec3 endVec) {
        if (!Config.BLOCK_PENETRATION_ENABLED.get() || !Config.ENTITY_PENETRATION_TAKEOVER.get()
                || entity == null || hitPosition == null
                || bullet.level().isClientSide || !(bullet.level() instanceof ServerLevel level)
                || ((MixinEntityKineticBulletAccessor) bullet).taczfixes$isExplosive()) {
            return EntityHitPreparation.NONE;
        }

        long tick = level.getGameTime();
        PenetrationState state = getCurrentOrInitialState(bullet, hitPosition, tick);
        double remainingBudget = Math.max(0.0D, state.totalBudget - state.spentBudget);
        float damageMultiplier = (float) calculateDamageMultiplier(state.totalBudget, state.spentBudget,
                ((BulletPenetrationAccess) bullet).taczfixes$getPierceDamageReduction());
        double thickness = getEntityThickness(entity, hitPosition, startVec, endVec);
        double cost = thickness;
        boolean blocked = isEntityPenetrationBlocked(entity);
        boolean canContinue = !blocked && Double.isFinite(cost) && Double.isFinite(state.totalBudget)
                && cost <= remainingBudget + RAY_EPSILON;
        double updatedSpentBudget = canContinue
                ? Math.min(state.totalBudget, state.spentBudget + cost)
                : state.totalBudget;
        return new EntityHitPreparation(true, damageMultiplier, state.totalBudget, updatedSpentBudget,
                tick, canContinue);
    }

    public static void completeEntityHit(EntityKineticBullet bullet, EntityHitPreparation preparation) {
        if (preparation == null || !preparation.active()) {
            return;
        }
        rememberPenetration(bullet.getUUID(), new PenetrationState(preparation.totalBudget(),
                preparation.updatedSpentBudget(), preparation.tick(), null), preparation.tick());
    }

    public static double getRemainingPenetrationBudget(EntityKineticBullet bullet, Vec3 hitPosition) {
        if (bullet == null || hitPosition == null || bullet.level().isClientSide) {
            return 0.0D;
        }
        long tick = bullet.level().getGameTime();
        PenetrationState state = getCurrentOrInitialState(bullet, hitPosition, tick);
        return Math.max(0.0D, state.totalBudget - state.spentBudget);
    }

    public static double getRemainingPenetrationBudgetFraction(EntityKineticBullet bullet, Vec3 hitPosition) {
        if (bullet == null || hitPosition == null || bullet.level().isClientSide) {
            return 0.0D;
        }
        long tick = bullet.level().getGameTime();
        PenetrationState state = getCurrentOrInitialState(bullet, hitPosition, tick);
        if (!Double.isFinite(state.totalBudget) || state.totalBudget <= 0.0D) {
            return 0.0D;
        }
        return clampFinite((state.totalBudget - state.spentBudget) / state.totalBudget, 0.0D, 1.0D);
    }

    public static boolean consumeRicochetBudget(EntityKineticBullet bullet, Vec3 hitPosition, double cost) {
        if (bullet == null || hitPosition == null || bullet.level().isClientSide
                || !Double.isFinite(cost) || cost < 0.0D) {
            return false;
        }
        long tick = bullet.level().getGameTime();
        PenetrationState state = getCurrentOrInitialState(bullet, hitPosition, tick);
        double remainingBudget = Math.max(0.0D, state.totalBudget - state.spentBudget);
        if (!Double.isFinite(state.totalBudget) || cost > remainingBudget + RAY_EPSILON) {
            return false;
        }
        double spentBudget = Math.min(state.totalBudget, state.spentBudget + cost);
        rememberPenetration(bullet.getUUID(), new PenetrationState(state.totalBudget, spentBudget, tick, null), tick);
        return true;
    }

    public static double getHardnessBudgetFactor(double hardness) {
        if (!Double.isFinite(hardness)) {
            return Double.POSITIVE_INFINITY;
        }
        double safeHardness = Math.max(0.0D, hardness);
        return Math.sqrt(safeHardness) + 0.1D * safeHardness + 1.0D;
    }

    private static PenetrationState getCurrentOrInitialState(EntityKineticBullet bullet, Vec3 hitPosition, long tick) {
        PenetrationState current = PENETRATION_STATES.get(bullet.getUUID());
        if (current != null && tick - current.lastImpactTick <= 200L) {
            return current;
        }
        PENETRATION_STATES.remove(bullet.getUUID());
        MixinEntityKineticBulletAccessor access = (MixinEntityKineticBulletAccessor) bullet;
        Float armorIgnore = access.taczfixes$modifyProperty("armor_ignore", Float.class, 0.0F);
        double armorIgnoreValue = armorIgnore == null ? 0.0D : armorIgnore;
        double totalBudget = createTotalBudget(bullet, hitPosition, armorIgnoreValue);
        return new PenetrationState(totalBudget, 0.0D, tick, null);
    }

    private static double createTotalBudget(EntityKineticBullet bullet, Vec3 hitPosition, double armorIgnoreValue) {
        BulletPenetrationAccess access = (BulletPenetrationAccess) bullet;
        double pierce = Math.max(0, access.taczfixes$getPierceForBudget());
        double damagePower = Math.sqrt(Math.max(0.0D, bullet.getDamage(hitPosition)))
                * (1.0D + armorIgnoreValue)
                * access.taczfixes$getPenetrationAbilityMultiplier()
                * access.taczfixes$getPenetrationRandomMultiplier()
                * (1.0D + 0.2D * pierce);
        double totalBudget = damagePower * Config.BLOCK_PENETRATION_SCALE.get();
        return Double.isFinite(totalBudget) ? Math.max(0.0D, totalBudget) : 0.0D;
    }

    private static double getEntityThickness(Entity entity, Vec3 hitPosition, Vec3 startVec, Vec3 endVec) {
        Vec3 direction = endVec.subtract(startVec);
        if (direction.lengthSqr() < RAY_EPSILON) {
            return 0.1D;
        }
        direction = direction.normalize();
        RayInterval interval = intersect(hitPosition, direction, entity.getBoundingBox());
        if (interval == null || interval.exit <= RAY_EPSILON) {
            interval = intersect(startVec, direction, entity.getBoundingBox());
        }
        if (interval == null || interval.exit <= RAY_EPSILON) {
            return 0.1D;
        }
        double entry = Math.max(0.0D, interval.entry);
        return Math.max(0.1D, interval.exit - entry);
    }

    private static boolean isEntityPenetrationBlocked(Entity entity) {
        ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return entityId != null && Config.PENETRATION_BLOCKED_ENTITIES.get().contains(entityId.toString());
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

    private static double calculateDamageMultiplier(double totalBudget, double spentBudget,
                                                    double damageReduction) {
        if (totalBudget <= 0.0D) {
            return spentBudget <= 0.0D ? 1.0D : 0.0D;
        }
        double spentFraction = clampFinite(spentBudget / totalBudget, 0.0D, 1.0D);
        double reduction = clampFinite(damageReduction, 0.0D, 1.0D);
        return clampFinite(1.0D - reduction * spentFraction, 0.0D, 1.0D);
    }

    public record HitOutcome(boolean passThrough) {
        public static final HitOutcome NONE = new HitOutcome(false);
    }

    public record EntityHitPreparation(boolean active, float damageMultiplier, double totalBudget,
                                       double updatedSpentBudget, long tick, boolean canContinue) {
        public static final EntityHitPreparation NONE = new EntityHitPreparation(false, 1.0F,
                0.0D, 0.0D, 0L, true);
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
