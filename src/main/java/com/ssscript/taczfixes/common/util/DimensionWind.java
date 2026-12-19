package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.config.Config;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/** A horizontal wind field. The bearing is the direction the wind blows from. */
public final class DimensionWind {
    private static final int TARGET_INTERVAL = 400;
    private static final Map<ServerLevel, State> SERVER = new WeakHashMap<>();
    private static final Sample CALM = new Sample(0.0, 0.0, Vec3.ZERO);
    private static ClientSample clientSample;

    private DimensionWind() {
    }

    public static void tick(ServerLevel level) {
        state(level).tick(level);
    }

    public static Sample sample(Level level) {
        if (level instanceof ServerLevel serverLevel) {
            return Config.WIND_ENABLED.get() ? state(serverLevel).sample : CALM;
        }
        ClientSample received = clientSample;
        return isCurrentDimension(level, received)
                ? received.sample : CALM;
    }

    public static int seaLevel(Level level) {
        ClientSample received = clientSample;
        return level.isClientSide() && isCurrentDimension(level, received) ? received.seaLevel : level.getSeaLevel();
    }

    private static boolean isCurrentDimension(Level level, ClientSample received) {
        return level != null && received != null && received.dimension.equals(level.dimension().location());
    }

    public static void receive(ResourceLocation dimension, double speed, double direction, int seaLevel) {
        clientSample = new ClientSample(dimension, Sample.of(speed, direction), seaLevel);
    }

    public static void clearClient() {
        clientSample = null;
    }

    private static State state(ServerLevel level) {
        return SERVER.computeIfAbsent(level, State::new);
    }

    public record Sample(double speed, double direction, Vec3 velocityPerTick) {
        private static Sample of(double speed, double direction) {
            if (!(speed > 0.0) || !Double.isFinite(speed) || !Double.isFinite(direction)) return CALM;
            double bearing = (direction % 360.0 + 360.0) % 360.0;
            double radians = Math.toRadians(bearing);
            double perTick = speed / 20.0;
            return new Sample(speed, bearing, new Vec3(-Math.sin(radians) * perTick, 0.0, Math.cos(radians) * perTick));
        }
    }

    private record ClientSample(ResourceLocation dimension, Sample sample, int seaLevel) {
    }

    private static final class State {
        private final RandomSource random = RandomSource.create();
        private double direction;
        private double targetDirection;
        private double strength;
        private double targetStrength;
        private long nextTarget;
        private Sample sample;

        private State(ServerLevel level) {
            direction = targetDirection = random.nextDouble() * 360.0;
            strength = targetStrength = random.nextDouble();
            sample = Config.WIND_ENABLED.get() ? sampleWeather(level) : CALM;
        }

        private void tick(ServerLevel level) {
            if (!Config.WIND_ENABLED.get()) {
                sample = CALM;
                return;
            }
            long time = level.getGameTime();
            if (time >= nextTarget) {
                nextTarget = time + TARGET_INTERVAL;
                targetDirection = direction + (random.nextDouble() - 0.5) * 120.0;
                targetStrength = random.nextDouble();
            }
            double follow = -Math.expm1(-Config.WIND_CHANGE_SPEED.get() / 20.0);
            direction = Mth.wrapDegrees(direction + Mth.wrapDegrees(targetDirection - direction) * follow);
            strength += (targetStrength - strength) * follow;
            sample = sampleWeather(level);
        }

        private Sample sampleWeather(ServerLevel level) {
            double rain = level.getRainLevel(1.0F);
            double thunder = Math.min(rain, level.getThunderLevel(1.0F));
            double clearSpeed = speedInRange(Config.WIND_CLEAR_MIN_SPEED.get(), Config.WIND_CLEAR_MAX_SPEED.get());
            double rainSpeed = speedInRange(Config.WIND_RAIN_MIN_SPEED.get(), Config.WIND_RAIN_MAX_SPEED.get());
            double thunderSpeed = speedInRange(Config.WIND_THUNDER_MIN_SPEED.get(), Config.WIND_THUNDER_MAX_SPEED.get());
            double speed = clearSpeed * (1.0 - rain) + rainSpeed * (rain - thunder) + thunderSpeed * thunder;
            return Sample.of(speed, direction);
        }

        private double speedInRange(double min, double max) {
            return Mth.lerp(strength, Math.min(min, max), max);
        }
    }
}
