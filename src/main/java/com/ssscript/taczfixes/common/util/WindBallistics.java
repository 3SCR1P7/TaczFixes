package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.mixin.bullet.MixinEntityKineticBulletAccessor;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.world.phys.Vec3;

/** TaCZ air travel in ticks: move, apply drag and gravity, then accelerate with the wind. */
public final class WindBallistics {
    private static final double MAX_ELEVATION = Math.PI / 2.0 - 1.0E-4;
    private static final double MAX_CORRECTION = Math.PI / 4.0;
    private static final int MAX_TICKS = 600;
    private static final double PROBE = 1.0E-4;
    private static final double REFERENCE_FRICTION = 0.02;
    private static final double WIND_RESPONSE = 0.2;

    private WindBallistics() {
    }

    public static void apply(EntityKineticBullet bullet) {
        var level = bullet.level();
        if (bullet.isRemoved() || bullet.getY() < DimensionWind.seaLevel(level)) return;
        var wind = DimensionWind.sample(level);
        if (wind.speed() == 0.0) return;
        var properties = (MixinEntityKineticBulletAccessor) (Object) bullet;
        double sensitivity = ((WindSensitiveBullet) bullet).taczfixes$windSensitivity();
        Vec3 acceleration = acceleration(wind, sensitivity, properties.taczfixes$getGravity(), properties.taczfixes$getFriction());
        if (acceleration != Vec3.ZERO) bullet.setDeltaMovement(bullet.getDeltaMovement().add(acceleration));
    }

    public static Vec3 acceleration(DimensionWind.Sample wind, double sensitivity, float gravity, float friction) {
        if (wind.speed() == 0.0 || !(sensitivity > 0.0) || !Float.isFinite(gravity) || !Float.isFinite(friction)
                || friction <= 0.0F) return Vec3.ZERO;
        // A square-root response strengthens low-drag rounds without over-amplifying high-drag rounds.
        double dragResponse = Math.sqrt(Math.min(friction, 1.0F) / REFERENCE_FRICTION);
        double response = WIND_RESPONSE * sensitivity * dragResponse / (1.0 + 9.0 * Math.abs(gravity));
        return wind.velocityPerTick().scale(response);
    }

    public record Flight(double speed, float gravity, float friction, int life, double launchY, int seaLevel,
                         Vec3 forward, Vec3 acceleration) {
        /** Measures vertical and lateral displacement at a plane perpendicular to the horizontal sight line. */
        public Impact at(double distance, double elevation, double yaw) {
            if (!(distance > 0.0) || !(speed > 0.0) || !Double.isFinite(speed)
                    || !Float.isFinite(gravity) || !Float.isFinite(friction) || friction >= 1.0F
                    || !(Math.abs(elevation) < Math.PI / 2.0)) return null;
            double drag = 1.0F - friction;
            double horizontal = speed * Math.cos(elevation);
            double forwardSpeed = horizontal * Math.cos(yaw);
            double sideSpeed = horizontal * Math.sin(yaw);
            double verticalSpeed = speed * Math.sin(elevation);
            double forwardAcceleration = acceleration.x * forward.x + acceleration.z * forward.z;
            double sideAcceleration = acceleration.z * forward.x - acceleration.x * forward.z;
            double height = 0.0;
            double side = 0.0;
            boolean windApplied = false;
            int limit = Math.min(life, MAX_TICKS);
            for (int tick = 0; tick < limit && forwardSpeed > 1.0E-5; tick++) {
                if (distance <= forwardSpeed) {
                    double partial = distance / forwardSpeed;
                    return new Impact(height + verticalSpeed * partial, side + sideSpeed * partial, windApplied);
                }
                distance -= forwardSpeed;
                height += verticalSpeed;
                side += sideSpeed;
                forwardSpeed *= drag;
                sideSpeed *= drag;
                verticalSpeed = verticalSpeed * drag - gravity;
                if (launchY + height >= seaLevel && acceleration != Vec3.ZERO) {
                    forwardSpeed += forwardAcceleration;
                    sideSpeed += sideAcceleration;
                    windApplied = true;
                }
            }
            return null;
        }

        /** Solve for the launch angles near the original zero using finite differences. */
        public Angles zero(double distance, double sightElevation, double calmCorrection) {
            double targetHeight = Math.tan(sightElevation) * distance;
            double elevation = sightElevation + calmCorrection;
            double yaw = 0.0;
            for (int i = 0; i < 6; i++) {
                Impact hit = at(distance, elevation, yaw);
                if (hit == null && i == 0 && calmCorrection != 0.0) {
                    elevation = sightElevation;
                    hit = at(distance, elevation, yaw);
                }
                if (hit == null || i == 0 && !hit.windApplied) return null;
                double heightError = targetHeight - hit.height;
                double sideError = -hit.side;
                if (Math.abs(heightError) <= 0.005 && Math.abs(sideError) <= 0.005) {
                    return new Angles(elevation - sightElevation, yaw);
                }
                double elevationProbe = elevation + PROBE < MAX_ELEVATION ? PROBE : -PROBE;
                Impact higher = at(distance, elevation + elevationProbe, yaw);
                Impact right = at(distance, elevation, yaw + PROBE);
                if (higher == null || right == null) return null;
                double heightByElevation = (higher.height - hit.height) / elevationProbe;
                double sideByElevation = (higher.side - hit.side) / elevationProbe;
                double heightByYaw = (right.height - hit.height) / PROBE;
                double sideByYaw = (right.side - hit.side) / PROBE;
                double determinant = heightByElevation * sideByYaw - heightByYaw * sideByElevation;
                if (!(Math.abs(determinant) > 1.0E-8)) return null;
                elevation += (heightError * sideByYaw - sideError * heightByYaw) / determinant;
                yaw += (sideError * heightByElevation - heightError * sideByElevation) / determinant;
                if (!(Math.abs(elevation) < MAX_ELEVATION) || Math.abs(elevation - sightElevation) > MAX_CORRECTION
                        || !(Math.abs(yaw) <= MAX_CORRECTION)) return null;
            }
            return null;
        }
    }

    public record Impact(double height, double side, boolean windApplied) {
    }

    public record Angles(double elevation, double yaw) {
    }
}
