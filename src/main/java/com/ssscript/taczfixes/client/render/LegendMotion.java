package com.ssscript.taczfixes.client.render;

import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Per held stack. Keep only motion relative to the receiver, never a reference to its owner. */
public final class LegendMotion {
    private final long drawn;
    private final Vector3f previous = new Vector3f();
    private final Vector3f velocity = new Vector3f();
    private final Vector3f lag = new Vector3f();
    private double last = -1;
    private boolean local;
    private DawnFleet fleet;

    public LegendMotion(long drawn) {
        this.drawn = drawn;
    }

    float draw(double tick) {
        return Mth.clamp((float) (tick - drawn) / 15, 0, 1);
    }

    DawnFleet fleet() {
        if (fleet == null) fleet = new DawnFleet();
        return fleet;
    }

    // Critically damped response to the change in barrel direction in camera space.
    // Replays within a frame must not step the spring twice.
    Vector3f follow(Matrix4f frame, double tick, boolean firstPerson) {
        if (last == tick && local == firstPerson) return lag;
        Vector3f direction = frame.transformDirection(0, 0, -1, new Vector3f()).normalize();
        float delta = (float) (tick - last);
        if (last < 0 || local != firstPerson || delta <= 0 || delta > 4 || direction.dot(previous) < 0.6f) {
            lag.zero();
            velocity.zero();
        } else {
            lag.add(previous).sub(direction);
            if (lag.lengthSquared() > 0.04f) lag.normalize(0.2f);
            float decay = (float) Math.exp(-0.54f * delta);
            velocity.fma(0.54f, lag);
            lag.fma(delta, velocity).mul(decay);
            velocity.mul(decay).fma(-0.54f, lag);
        }
        previous.set(direction);
        local = firstPerson;
        last = tick;
        return lag;
    }
}
