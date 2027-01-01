package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.config.Config;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

public final class MetalImpactSparks {
    private static final int MAX_SPARK_COUNT = 12;
    private static final double BUDGET_FOR_MAX_SPARKS = 8.0D;
    private static final double DAMAGE_FOR_MAX_VOLUME = 50.0D;

    private MetalImpactSparks() {
    }

    public static void spawn(EntityKineticBullet bullet, BlockHitResult hit, BlockState state) {
        if (!Config.METAL_IMPACT_EFFECTS_ENABLED.get() || bullet == null || hit == null || hit.getType() == HitResult.Type.MISS || state == null
                || !(bullet.level() instanceof ServerLevel level) || !isMetal(state)) {
            return;
        }

        Direction face = hit.getDirection();
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
        Vec3 position = hit.getLocation().add(normal.scale(0.015D));
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double damage = bullet.getDamage(hit.getLocation());
        double intensity = Double.isFinite(damage) ? Math.max(0.0D, Math.min(1.0D, damage / DAMAGE_FOR_MAX_VOLUME)) : 0.0D;
        float volume = 0.3125F + 0.6875F * (float) intensity;
        level.playSound(null, position.x, position.y, position.z, TaczFixesMod.BULLET_HIT_METAL.get(),
                SoundSource.BLOCKS, volume, 0.96F + random.nextFloat() * 0.08F);

        double remainingBudget = BlockPenetrationLogic.getRemainingPenetrationBudget(bullet, position);
        double budgetFactor = Math.max(0.0D, Math.min(1.0D, remainingBudget / BUDGET_FOR_MAX_SPARKS));
        int sparkCount = 1 + (int) Math.round((MAX_SPARK_COUNT - 1) * budgetFactor);
        double baseSpeed = 0.1D + budgetFactor * 0.2D;

        for (int i = 0; i < sparkCount; i++) {
            Vec3 tangentCandidate = new Vec3(random.nextDouble(-1.0D, 1.0D),
                    random.nextDouble(-1.0D, 1.0D), random.nextDouble(-1.0D, 1.0D));
            Vec3 tangent = tangentCandidate.subtract(normal.scale(tangentCandidate.dot(normal)));
            if (tangent.lengthSqr() < 1.0E-6D) {
                tangent = normal.cross(Math.abs(normal.y) < 0.9D ? new Vec3(0.0D, 1.0D, 0.0D)
                        : new Vec3(1.0D, 0.0D, 0.0D));
            }
            tangent = tangent.normalize();

            double normalComponent = random.nextDouble(0.25D, 0.85D);
            double tangentComponent = Math.sqrt(1.0D - normalComponent * normalComponent);
            Vec3 direction = normal.scale(normalComponent).add(tangent.scale(tangentComponent));
            double speed = baseSpeed * random.nextDouble(0.85D, 1.15D);
            Vec3 velocity = direction.scale(speed);

            level.sendParticles(TaczFixesMod.METAL_SPARK_PARTICLE.get(),
                    position.x, position.y, position.z, 0,
                    velocity.x, velocity.y, velocity.z, 1.0D);
        }
    }

    private static boolean isMetal(BlockState state) {
        SoundType sound = state.getSoundType();
        return sound == SoundType.METAL || sound == SoundType.ANVIL;
    }
}
