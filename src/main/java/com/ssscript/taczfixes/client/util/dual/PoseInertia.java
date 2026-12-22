package com.ssscript.taczfixes.client.util.dual;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Decay the old pose's residual only at a discontinuity. Continuous keys pass through unchanged. */
final class PoseInertia {
    private static final float DURATION = 0.115f;
    private final Vector3f offset = new Vector3f();
    private final Vector3f tangent = new Vector3f();
    private final Vector3f velocity = new Vector3f();
    private final Vector3f step = new Vector3f();
    private float age = DURATION;
    private long timestamp = Long.MIN_VALUE;

    private float elapsed(long now) {
        float dt = (now - timestamp) * 1e-9f;
        timestamp = now;
        if (dt > 0f && dt < 0.2f) return dt;
        velocity.zero();
        age = DURATION;
        return 0f;
    }

    private boolean discontinuous(float dt, float threshold) {
        // Allow larger authored steps at low refresh rates and during a fast, continuous swing.
        float limit = threshold * (1f + 15f * dt) + 1.35f * dt * velocity.length();
        return step.lengthSquared() > limit * limit;
    }

    private void begin(float dt) {
        // Keep the component of the outgoing velocity that already travels toward the new key.
        float speed = -velocity.dot(offset) / Math.max(offset.lengthSquared(), 1e-8f);
        tangent.set(offset).mul(-Math.min(2f, Math.max(0f, speed) * DURATION));
        velocity.zero();
        age = dt;
    }

    private Vector3f decay() {
        float t = Math.min(1f, age / DURATION);
        float s = 1f - t;
        return step.set(offset).mul(1f + 2f * t).fma(t, tangent).mul(s * s);
    }

    static final class Position {
        private final PoseInertia motion = new PoseInertia();
        private final Vector3f raw = new Vector3f();
        private final Vector3f output = new Vector3f();

        Vector3f sample(Vector3f point, long now) {
            if (now == motion.timestamp) return output;
            float dt = motion.elapsed(now);
            point.sub(raw, motion.step);
            raw.set(point);
            if (dt > 0f && motion.discontinuous(dt, 0.075f)) {
                output.sub(point, motion.offset);
                motion.begin(dt);
            } else {
                motion.age += dt;
                if (dt > 0f) motion.velocity.set(motion.step).div(dt);
            }
            output.set(point);
            if (motion.age < DURATION) output.add(motion.decay());
            return output;
        }
    }

    static final class Rotation {
        private final PoseInertia motion = new PoseInertia();
        private final Quaternionf raw = new Quaternionf();
        private final Quaternionf output = new Quaternionf();
        private final Quaternionf delta = new Quaternionf();

        boolean blending() {
            return motion.age < DURATION;
        }

        Quaternionf at(long now) {
            return now == motion.timestamp ? output : null;
        }

        Quaternionf sample(Quaternionf target, long now, float threshold) {
            if (now == motion.timestamp) return output;
            float dt = motion.elapsed(now);
            difference(target, raw, motion.step);
            raw.set(target);
            if (dt > 0f && motion.discontinuous(dt, threshold)) {
                difference(output, target, motion.offset);
                motion.begin(dt);
            } else {
                motion.age += dt;
                if (dt > 0f) motion.velocity.set(motion.step).div(dt);
            }
            output.set(target);
            if (motion.age < DURATION) {
                Vector3f angle = motion.decay();
                float length = angle.length();
                if (length > 1e-6f) output.premul(delta.rotationAxis(length, angle.div(length))).normalize();
            }
            return output;
        }

        private void difference(Quaternionf to, Quaternionf from, Vector3f result) {
            delta.set(from).conjugate().premul(to);
            result.set(delta.x, delta.y, delta.z);
            float length = result.length();
            if (length < 1e-6f) {
                result.zero();
                return;
            }
            float halfAngle = (float) Math.atan2(length, Math.abs(delta.w));
            result.mul((delta.w < 0f ? -2f : 2f) * halfAngle / length);
        }
    }
}
