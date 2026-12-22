package com.ssscript.taczfixes.common.util;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class WaterSplashEffect {
    private WaterSplashEffect() {
    }

    /** 复用 TaCZ 正在遍历的方块，记录第一次入水，仍由原版决定弹道碰撞。 */
    public static final class Trace extends net.minecraft.world.level.ClipContext {
        private Vec3 entry;

        public Trace(Vec3 start, Vec3 end, net.minecraft.world.entity.Entity bullet) {
            super(start, end, Block.COLLIDER, Fluid.NONE, bullet);
        }

        @Override
        public net.minecraft.world.phys.shapes.VoxelShape getFluidShape(net.minecraft.world.level.material.FluidState fluid,
                net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
            if (entry == null && fluid.is(net.minecraft.tags.FluidTags.WATER)) {
                var hit = fluid.getShape(level, pos).clip(getFrom(), getTo(), pos);
                if (hit != null) entry = hit.getLocation();
            }
            return super.getFluidShape(fluid, level, pos);
        }

        public boolean reached(Vec3 end) {
            return entry != null && getFrom().distanceToSqr(entry) <= getFrom().distanceToSqr(end);
        }

        public Vec3 entry() {
            return entry;
        }
    }

    public static void spawn(ServerLevel level, Vec3 position, double speed) {
        int count = Mth.clamp((int) (8.0 + speed * 2.0), 8, 32);
        level.sendParticles(ParticleTypes.SPLASH,
                position.x, position.y + 0.05, position.z,
                count, 0.2, 0.3, 0.2, 0.1);
        level.sendParticles(ParticleTypes.BUBBLE,
                position.x, position.y, position.z,
                Math.max(2, count / 3), 0.1, 0.15, 0.1, 0.05);
        level.playSound(null, position.x, position.y, position.z,
                SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL,
                1.0F, 0.85F + level.random.nextFloat() * 0.3F);
    }
}
