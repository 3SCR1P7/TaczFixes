package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Receiver crystals, meltwater and a bounded spray of loose ice per held gun. */
public final class IceAgeEffects {
    private static final int BASE = 1024 + 32 * ReactiveFinish.ICE_AGE.ordinal();
    // 0..15 chips, 16..23 snow, 24..29 prism faces, 30 hanging water, 31 falling water.
    private static final int SHARD_COUNT = 16;
    private static final float DROP_RADIUS = 0.138f;
    private static final float DROP_FALL_TICKS = 12;
    private final Shard[] shards = new Shard[SHARD_COUNT];
    private final Drop forwardDrop = new Drop();
    private final Drop aftDrop = new Drop();
    private final Vector3f[] prism = new Vector3f[13];
    private final Matrix4f bufferToSpace = new Matrix4f();
    private final Matrix4f gunToSpace = new Matrix4f();
    private final Vector3f previousCenter = new Vector3f();
    private final Vector3f previousTip = new Vector3f();
    private final Vector3f velocity = new Vector3f();
    private final Vector3f point = new Vector3f();
    private final Vector3f delta = new Vector3f();
    private final long drawnAt;
    private Vec3 origin;
    private double lastTick = -1, lastSpray = -1;
    private long lastFire = -1, lastKill = -1;
    private boolean firstPerson, released;
    private int next;

    public IceAgeEffects(long drawnAt) {
        this.drawnAt = drawnAt;
        for (int i = 0; i < shards.length; i++) shards[i] = new Shard();
        for (int i = 0; i < prism.length; i++) prism[i] = new Vector3f();
    }

    public float drawPhase(double tick) {
        return Mth.clamp((float) (tick - drawnAt) / 14, 0, 1);
    }

    private static final class Shard {
        final Vector3f start = new Vector3f();
        final Vector3f drift = new Vector3f();
        double born;
        float size, lifetime, gravity;
        boolean snow;
    }

    private static final class Drop {
        final Vector3f start = new Vector3f();
        final Vector3f drift = new Vector3f();
        float fill, fallDistance;
        double detached = -1;
    }

    private static int sprite(int index) {
        return (BASE + index) << 20 | 0x000A0000;
    }

    void draw(VertexConsumer buffer, Matrix4f anchor, Matrix4f view, FinishGeometry.Mount mount,
              float front, Vector3f right, Vector3f up, boolean hand, float visibility,
              double tick, ReactiveFinish.Motion motion) {
        float nose = Mth.clamp(mount == null ? front : mount.muzzleZ(), -16, -1);
        float muzzleY = mount == null ? 0 : mount.muzzleY() * nose / mount.muzzleZ();
        float width = mount == null ? 1.15f : mount.halfWidth();
        float dt = (float) (tick - lastTick);
        boolean reset = lastTick < 0 || dt < 0 || dt > 4 || hand != firstPerson;
        firstPerson = hand;
        // In third person undo camera motion before measuring the impulse. Keep the origin
        // nearby so sub-pixel movements remain representable far from world spawn.
        bufferToSpace.identity();
        if (!hand) {
            var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 eye = camera.getPosition();
            if (reset || origin == null || eye.distanceToSqr(origin) > 4096) {
                origin = eye;
                reset = true;
            }
            bufferToSpace.translation((float) (eye.x - origin.x), (float) (eye.y - origin.y),
                    (float) (eye.z - origin.z)).rotate(camera.rotation());
        }
        bufferToSpace.mulAffine(view);
        bufferToSpace.mulAffine(anchor, gunToSpace);
        float unit = gunToSpace.transformDirection(1, 0, 0, point).length();
        if (!Float.isFinite(unit) || unit < 1e-7f) return;
        float streak = motion.evolution(tick);
        if (mount != null) {
            growCrystals(buffer, anchor, width, visibility, streak, motion.inspectPhase(tick));
        }
        if (reset) {
            for (Shard shard : shards) shard.lifetime = 0;
            gunToSpace.getTranslation(previousCenter);
            gunToSpace.transformPosition(0, muzzleY, nose, previousTip);
            velocity.zero();
            lastSpray = tick - 4;
        }
        float shake = 0;
        if (reset || dt > 0.0001f) {
            if (!reset) shake = sampleMotion(nose, muzzleY, dt, unit);
            long fire = motion.fire();
            boolean kick = fire != lastFire && fire >= 0 && tick - fire < 4;
            lastFire = fire;
            long kill = motion.kill();
            boolean burst = kill != lastKill && kill >= 0 && tick >= kill - 5 && tick - kill < 5;
            lastKill = kill;
            boolean draw = !released && drawPhase(tick) >= 0.20f;
            if (draw) released = true;
            int count = 0;
            if (burst) count = 7 + (int) streak;
            else if (draw && drawPhase(tick) < 0.8f) count = 8;
            else if (kick && tick - lastSpray >= 1.0) count = 3;
            else if (shake > 0.54f && tick - lastSpray >= 2.5) count = shake > 1.45f ? 4 : 2;
            if (count > 0) {
                lastSpray = tick;
                for (int i = 0; i < count; i++) release(tick, unit, width, muzzleY, nose, burst && i % 3 != 2);
            }
            lastTick = tick;
        }
        bufferToSpace.invertAffine();
        // A replay of the same frame must draw the same drops without advancing them.
        float down = Mth.clamp(-2 * gunToSpace.m11() / unit, -1, 1);
        float flow = reset || dt <= 0.0001f ? 0 : dt * (1 + 1.75f * motion.chargeAt(tick)) * down;
        drip(buffer, mount == null ? null : mount.forward(), forwardDrop, right, up,
                tick, unit, flow / 108, shake, reset, visibility);
        drip(buffer, mount == null ? null : mount.aft(), aftDrop, right, up,
                tick, unit, flow / 166, shake, reset, visibility);
        for (int i = 0; i < shards.length; i++) {
            Shard shard = shards[i];
            float age = (float) (tick - shard.born);
            if (age < 0 || age >= shard.lifetime) continue;
            point.set(shard.start).fma(age, shard.drift);
            point.y -= shard.gravity * age * age;
            bufferToSpace.transformPosition(point);
            float fade = Mth.clamp(3 * (1 - age / shard.lifetime), 0, 1);
            int part = shard.snow ? 16 + i % 8 : i;
            ChallengeCamoVertices.sprite(buffer, point, right, up, visibility * fade * shard.size, sprite(part));
        }
    }

    private void drip(VertexConsumer buffer, FinishGeometry.DripPoint edge, Drop drop, Vector3f right, Vector3f up,
                      double tick, float unit, float growth, float shake, boolean reset, float visibility) {
        if (reset || edge == null) {
            drop.fill = 0;
            drop.detached = -1;
            return;
        }
        if (drop.detached < 0) {
            drop.fill = Mth.clamp(drop.fill + growth, 0, 1);
            if (drop.fill <= 0) return;
            gunToSpace.transformPosition(edge.x(), edge.y(), edge.z(), point);
            point.y -= unit * DROP_RADIUS * 0.54f * drop.fill;
            if (drop.fill >= 1 || (drop.fill > 0.66f && shake > 0.85f)) {
                // From this frame on the drop inherits the gun's velocity, not its pose.
                drop.detached = tick;
                drop.start.set(point);
                drop.drift.set(velocity).mul(1.76f);
                drop.fallDistance = unit * 5;
            }
        }
        boolean falling = drop.detached >= 0;
        float radius = DROP_RADIUS * drop.fill * visibility;
        if (falling) {
            float progress = (float) (tick - drop.detached) / DROP_FALL_TICKS;
            if (progress >= 1) {
                drop.fill = 0;
                drop.detached = -1;
                return;
            }
            point.set(drop.start).fma(progress, drop.drift);
            point.y -= drop.fallDistance * progress * progress;
            radius *= Mth.clamp((1 - progress) * 3, 0, 1);
        }
        bufferToSpace.transformPosition(point);
        ChallengeCamoVertices.sprite(buffer, point, right, up, radius, sprite(falling ? 31 : 30));
    }

    private void growCrystals(VertexConsumer buffer, Matrix4f anchor, float width, float visibility,
                              float streak, float inspect) {
        if (streak <= 0 && (inspect <= 0 || inspect >= 1)) return;
        boolean mirrored = anchor.determinant3x3() < 0;
        for (int i = 0; i < 3; i++) {
            float reveal = Math.min((inspect - i * 0.06f) / 0.28f, (1 - inspect) / 0.29f);
            float growth = Mth.clamp(Math.max(streak - 2 * i, reveal), 0, 1);
            growth = growth * growth * (3 - 2 * growth) * visibility;
            if (growth < 0.02f) continue;
            // All roots sit inside the measured receiver. The tips fan away from the sight line.
            for (int side = -1; side <= 1; side += 2) {
                float z = -0.91f + 0.39f * i + side * 0.09f;
                float length = (0.77f + 0.19f * i) * growth;
                float x = side * (0.24f * width + growth * (0.77f * width + 0.52f - i * 0.08f));
                float y = -0.06f - length * (0.68f + 0.62f * i);
                float lean = length * (1.01f * i - 1.57f);
                float radius = growth * (0.36f - 0.035f * i);
                for (int j = 0; j < 6; j++) {
                    float a = j * (Mth.PI / 3) + i * 0.71f + side * 0.33f;
                    float dy = radius * Mth.cos(a), dz = radius * Mth.sin(a);
                    anchor.transformPosition(side * 0.24f * width, -0.06f + dy, z + dz, prism[j]);
                    anchor.transformPosition(x, y + 0.83f * dy, z + lean + 0.83f * dz, prism[6 + j]);
                }
                anchor.transformPosition(x + side * 0.35f * growth, 1.36f * y, z + 1.36f * lean, prism[12]);
                boolean reverse = mirrored != (side < 0);
                for (int j = 0; j < 6; j++) {
                    int next = (j + 1) % 6;
                    int a = reverse ? next : j, b = reverse ? j : next;
                    int part = sprite(24 + j);
                    ChallengeCamoVertices.ornamentVertex(buffer, prism[a], 0, -1, part);
                    ChallengeCamoVertices.ornamentVertex(buffer, prism[b], 0, 1, part);
                    ChallengeCamoVertices.ornamentVertex(buffer, prism[6 + b], 0.74f, 1, part);
                    ChallengeCamoVertices.ornamentVertex(buffer, prism[6 + a], 0.74f, -1, part);
                    ChallengeCamoVertices.ornamentVertex(buffer, prism[6 + a], 0.74f, -1, part);
                    ChallengeCamoVertices.ornamentVertex(buffer, prism[6 + b], 0.74f, 1, part);
                    ChallengeCamoVertices.ornamentVertex(buffer, prism[12], 1, 0, part);
                    ChallengeCamoVertices.ornamentVertex(buffer, prism[12], 1, 0, part);
                }
            }
        }
    }

    // Sample two points so rotation around the receiver also dislodges crystals.
    private float sampleMotion(float nose, float muzzleY, float dt, float unit) {
        gunToSpace.getTranslation(point);
        point.sub(previousCenter, delta);
        previousCenter.set(point);
        gunToSpace.transformPosition(0, muzzleY, nose, point);
        delta.add(point).sub(previousTip).mul(0.5f / dt);
        previousTip.set(point);
        float speed = delta.length();
        if (speed > 3 * unit) delta.mul(3 * unit / speed);
        float impulse = velocity.distance(delta) / unit;
        velocity.lerp(delta, 1 - (float) Math.exp(-dt * 1.6f));
        return impulse;
    }

    private void release(double tick, float unit, float width, float muzzleY, float nose, boolean snow) {
        Shard shard = shards[next % SHARD_COUNT];
        next = (next + 1) & 4095;
        float u = Mth.frac(next * 0.618034f);
        float angle = next * 2.399963f;
        float outward = next % 2 == 0 ? 1 : -1;
        float side = outward * width * (1.06f - 0.38f * u);
        shard.born = tick;
        shard.snow = snow;
        if (snow) {
            gunToSpace.transformPosition(side, -0.42f, -2.4f * u, shard.start);
            shard.lifetime = 16 + 8 * u;
            shard.size = 0.24f + 0.20f * Mth.frac(u * 11);
            shard.gravity = 0.016f * unit;
            gunToSpace.transformDirection(outward * (0.15f + 0.14f * u), 0, -0.34f * u, shard.drift);
            shard.drift.y += (0.27f + 0.17f * Mth.sin(3 * angle)) * unit;
            return;
        }
        gunToSpace.transformPosition(side, muzzleY * u - 0.93f, nose * u * 0.86f, shard.start);
        shard.lifetime = 7 + 5 * Mth.frac(u * 7);
        shard.size = 0.16f + 0.21f * Mth.frac(u * 11);
        shard.gravity = 0.085f * unit;
        // Launch away from the side the chip was attached to, even during a tilted reload.
        gunToSpace.transformDirection(outward * (0.46f + 0.18f * Mth.cos(angle)), 0,
                0.27f * Mth.sin(angle), shard.drift);
        shard.drift.y += (0.14f + 0.59f * Mth.sin(3.0f * angle)) * unit;
        shard.drift.fma(0.26f, velocity);
    }
}
