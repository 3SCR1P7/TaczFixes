package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import com.ssscript.taczfixes.client.util.dual.DualFocusAimState;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Ornaments submitted with the gun, sharing its depth test and emission pass. */
final class FinishOrnaments {
    private static int drawnHands;
    private final int handBit;
    private final ReactiveFinish.Motion motion;
    private final float visibility;
    private final Matrix4f anchor = new Matrix4f();
    private float best = Float.MAX_VALUE;
    private float front = 0, rear = 0, top = 0;

    static void beginFrame() {
        drawnHands = 0;
    }

    private FinishOrnaments(ReactiveFinish.Motion motion, float visibility, int handBit) {
        this.handBit = handBit;
        this.motion = motion;
        this.visibility = visibility;
    }

    static FinishOrnaments create(ReactiveFinish.Motion motion, ItemDisplayContext context) {
        if (motion == null || !context.firstPerson() && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return null;
        if (!PbrRenderer.canCaptureGunPart() || PbrBloom.isCapturingReticle()) return null;
        var client = Minecraft.getInstance();
        if (!context.firstPerson()) {
            // A local body model can be drawn right against the first-person camera.
            var holder = GunBarrelHeat.findRenderHolder(context);
            if (PbrRenderer.isHandGeometry() || (holder != null && holder == client.getCameraEntity()
                    && !client.gameRenderer.getMainCamera().isDetached())) return null;
            return new FinishOrnaments(motion, 1, 0);
        }
        int handBit = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? 1 : 2;
        if (!PbrRenderer.isHandGeometry() || (drawnHands & handBit) != 0) return null;
        float aim = 0;
        if (client.player != null) {
            float ads = IClientPlayerGunOperator.fromLocalPlayer(client.player).getClientAimingProgress(client.getTimer().getGameTimeDeltaPartialTick(false));
            aim = Math.max(ads, DualFocusAimState.getFrameProgress());
        }
        float visibility = Mth.clamp(1 - 2.5f * aim, 0, 1);
        return visibility > 0 ? new FinishOrnaments(motion, visibility, handBit) : null;
    }

    // Estimate the body axes from the part closest to the receiver, not a named bone.
    // A moving magazine or hand should not take the halo with it during a reload.
    void include(Matrix4f projection, float side, float height, float length) {
        if (Math.abs(side) > 4 || height < -7 || height > 7 || Math.abs(length) > 60) return;
        front = Math.min(front, length);
        rear = Math.max(rear, length);
        if (Math.abs(length + 3) < 7) top = Math.min(top, height);
        float score = Math.abs(length + 3) + Math.abs(height + 1.1f) * 2 + Math.abs(side) * 0.3f;
        if (score < best) {
            best = score;
            anchor.set(projection);
        }
    }

    void draw(VertexConsumer buffer) {
        if (best == Float.MAX_VALUE || rear - front < 2) return;
        anchor.invertAffine();
        if (!anchor.isFinite()) return;
        if ((drawnHands & handBit) != 0) return;
        double tick = PbrRenderer.finishTick;
        float time = (float) ((tick % 200) / 20);
        float clock = time * Mth.TWO_PI * 0.1f;
        float pixel = anchor.transformDirection(1, 0, 0, new Vector3f()).length();
        Matrix4f camera = RenderSystem.getModelViewMatrix().invertAffine(new Matrix4f());
        Vector3f right = camera.transformDirection(1, 0, 0, new Vector3f()).normalize(pixel);
        Vector3f up = camera.transformDirection(0, 1, 0, new Vector3f()).normalize(pixel);
        if (!right.isFinite() || !up.isFinite() || pixel <= 0) return;
        if (motion.finish() == ReactiveFinish.FRACTURE) {
            drawnHands |= handBit;
            drawCrystalShards(buffer, right, up, clock, tick);
            return;
        }
        float kill = motion.killPhase(tick);
        float burst = Mth.sin(Mth.PI * kill);
        float charge = motion.reloadPhase(tick);
        float inspectPhase = motion.inspectPhase(tick);
        float reload = Mth.sin(Mth.PI * charge);
        float inspect = Mth.sin(Mth.PI * inspectPhase);
        boolean stage = motion.finish() == ReactiveFinish.NEON;
        float scale = stage ? visibility : visibility * (1 + 0.42f * burst + 0.21f * inspect);
        float center = Math.max(front * 0.46f, -4.5f);
        float length = Math.min(21, (rear - front) * 0.76f);
        float gather = reloadGather(charge);
        float impulse = killImpulse(kill);
        if (motion.finish() == ReactiveFinish.CONQUEROR) {
            drawnHands |= handBit;
            drawRegalia(buffer, right, up, center, length, clock, impulse, gather, inspect);
            return;
        }
        float focus = switch (motion.finish()) {
            case FROSTFIRE -> Math.max(front * 0.74f, -5.45f + 2.35f * Mth.sin(clock * 2) + 2.9f * gather);
            default -> center;
        };
        float bob = stage ? 0.09f * Mth.sin(clock * 2) : 0.22f * Mth.sin(time * Mth.PI);
        float height = top - 1.65f - bob - inspect * 0.6f;
        // Cull the whole cluster before claiming this hand. A near-camera auxiliary
        // model can otherwise leave an enlarged partial glyph and debris at the screen edge.
        Vector4f origin = new Vector4f(0, height, focus, 1);
        origin.mul(anchor).mul(RenderSystem.getModelViewMatrix()).mul(RenderSystem.getProjectionMatrix());
        if (origin.w <= 0 || origin.z < -origin.w || Math.abs(origin.y) > origin.w || Math.abs(origin.x) > origin.w) return;
        drawnHands |= handBit;
        int style = motion.finish().ordinal();
        Vector3f position = new Vector3f();
        int count = stage ? 12 : 16;
        for (int i = 0; i <= count; i++) {
            float z, side, y, radius;
            if (i == 0) {
                z = focus;
                side = 0;
                y = height;
                radius = switch (motion.finish()) {
                    case STARS, FRACTURE, CONQUEROR -> 1.40f;
                    case NEON -> 1.93f + 0.26f * stageWave(center, kill) + 0.23f * inspect;
                    case FROSTFIRE -> 1.55f;
                };
            } else if (stage) {
                // Keep each light in its own lane, even while reloading or inspecting.
                z = Mth.lerp((i - 0.5f) / count, front * 0.78f, rear * 0.88f);
                float wave = stageWave(z, kill);
                float drift = time * Mth.TWO_PI * 0.2f + i * 1.17f;
                side = 0.82f * Mth.sin(i * 2.4f) + 0.12f * Mth.cos(drift);
                y = top - 0.28f - 0.13f * Mth.sin(drift) - 1.46f * wave;
                radius = 0.17f + 0.035f * Mth.cos(drift) + 0.20f * wave;
            } else {
                float seed = Mth.frac(i * 0.618034f);
                float orbit = i * 2.4f + clock * 2 + inspect * 1.5f;
                float direction = i % 2 == 0 ? 1 : -1;
                if (motion.finish() == ReactiveFinish.FROSTFIRE) {
                    // Shards and embers collide over the moving contact line on the receiver.
                    float phase = Mth.frac(0.3f * time - 0.095f * seed);
                    float spread = Math.max(impulse, Mth.sin(Mth.PI * Mth.sqrt(phase)));
                    float travel = spread * (0.14f + 0.37f * seed) * length;
                    z = focus + direction * (travel + impulse * 1.8f);
                    y = top - 0.54f - (1.0f + 1.65f * Mth.cos(orbit)) * (spread + 0.48f * impulse);
                    side = Mth.sin(orbit) * (1.85f + inspect) * spread;
                    radius = (0.23f + 0.21f * seed) * spread;
                } else {
                    float life = Mth.frac(seed + time * (0.5f + (i % 3) * 0.1f));
                    z = center + ((i - 0.5f) / count - 0.5f) * length * (1 - 0.54f * reload);
                    side = Mth.cos(orbit) * (2.25f + 1.6f * burst);
                    y = top + 1.35f - life * (3.5f + burst * 1.4f) + Mth.sin(orbit) * 1.1f;
                    radius = (0.23f + 0.06f * (i % 4)) * Mth.sin(Mth.PI * life);
                    if (motion.finish() == ReactiveFinish.STARS) z += (life - 0.5f) * (2 + 5 * burst);
                }
            }
            if (radius < 0.045f) continue;
            anchor.transformPosition(side, y, z, position);
            // x == 0 cannot be produced by the rest-pose encoder. The second short selects a sprite.
            int overlay = (1024 + 32 * style + i) << 20 | 0x000A0000;
            ChallengeCamoVertices.sprite(buffer, position, right, up, radius * scale, overlay);
        }
    }

    // Sample in gun space so turning the camera never pulls the trails off the gun.
    private record CrystalFrame(float focus, float opening, float impulse, float gather, float reveal) {}

    private static float killImpulse(float kill) {
        return smoothStep(0, 0.06f, kill) * (1 - smoothStep(0.21f, 1, kill));
    }

    private static float reloadGather(float charge) {
        return smoothStep(0, 0.22f, charge) * (1 - smoothStep(0.62f, 1, charge));
    }

    private CrystalFrame crystalFrame(float clock, double tick) {
        float kill = motion.killPhase(tick);
        float charge = motion.reloadPhase(tick);
        float inspect = motion.inspectPhase(tick);
        float impulse = killImpulse(kill);
        float gather = reloadGather(charge);
        float reveal = smoothStep(0, 0.28f, inspect) * (1 - smoothStep(0.66f, 1, inspect));
        float phase = Mth.frac(clock / Mth.PI + 0.03f);
        float slide = smoothStep(0.24f, 0.46f, phase) * (1 - smoothStep(0.51f, 0.83f, phase));
        float opening = Math.max(impulse, slide * (0.74f + 0.26f * reveal) * (1 - gather));
        float focus = -5.85f + 2.15f * Mth.sin(clock) + 0.92f * Mth.sin(2 * clock) + 1.25f * gather;
        return new CrystalFrame(Math.max(front * 0.71f, focus), opening, impulse, gather, reveal);
    }

    private static float shardPosition(CrystalFrame frame, int i, float seed, float span, Vector3f position) {
        float amount = smoothStep(0.18f * seed, 0.74f + 0.26f * seed, frame.opening);
        float direction = i % 2 == 0 ? -1 : 1;
        float edge = i % 4 < 2 ? -1 : 1;
        float offset = direction * (0.98f + 2.95f * seed + amount * (1 + seed * 1.8f)) * span;
        float y = -1.13f + edge * (0.55f + amount * (1.26f + 1.9f * seed)) - 0.24f * offset;
        float side = (i % 3 == 0 ? 1 : -1) * (1.1f + amount * (0.68f + seed));
        position.set(side, y, frame.focus + offset);
        return amount;
    }

    private void drawCrystalShards(VertexConsumer buffer, Vector3f right, Vector3f up, float clock, double tick) {
        CrystalFrame frame = crystalFrame(clock, tick);
        float span = Math.min(1, (rear - front) / 17);
        int base = 1024 + 32 * ReactiveFinish.FRACTURE.ordinal();
        Vector3f vertex = new Vector3f();
        Vector3f start = new Vector3f();
        Vector3f end = new Vector3f();
        Vector3f width = new Vector3f();
        Vector3f normal = right.cross(up, new Vector3f()).normalize();
        float pixel = right.length();

        // Small glints follow oblique paths on both sides, gathering into the cut on reload.
        for (int i = 0; i < 18; i++) {
            float seed = Mth.frac(i * 0.618034f + 0.13f);
            float life = Mth.frac(i * 0.413f + clock * (3 + i % 3) / Mth.TWO_PI);
            float flash = Mth.sin(Mth.PI * life);
            float radius = flash * flash * visibility * span
                    * (0.27f + 0.22f * seed + 0.23f * frame.impulse + 0.14f * frame.reveal);
            if (radius < 0.055f) continue;
            float drift = (i % 2 == 0 ? -1 : 1) * (0.5f + 5.6f * seed + 2.4f * life + 2.1f * frame.impulse);
            float offset = drift * span * (1 - 0.86f * frame.gather);
            float rise = (i % 4 < 2 ? -1 : 1) * (0.48f + life * (2.9f + 1.6f * frame.opening + frame.reveal));
            float y = -1.13f + rise * (1 - 0.7f * frame.gather) - 0.24f * offset;
            float side = (i % 5 < 2 ? -1 : 1) * (1.35f + 1.24f * seed + frame.opening);
            anchor.transformPosition(side, y, frame.focus + offset, start);
            if (i % 3 == 0) {
                float tail = radius * (1.4f + 2.6f * frame.opening + 1.6f * frame.reveal);
                float direction = i % 4 < 2 ? -1 : 1;
                end.set(start);
                anchor.transformPosition(side, y + direction * 0.49f * tail, frame.focus + offset - direction * tail, start);
                crystalTrail(buffer, start, end, normal, width, vertex, pixel * 0.24f * radius, (base + i) << 20 | 0x000A0000);
                start.set(end);
            }
            end.set(start).fma(radius, right);
            start.fma(-radius, right);
            width.set(up).mul(0.68f * radius);
            crystalStrip(buffer, start, end, width, vertex, 4, (base + i) << 20 | 0x000A0000);
        }
        if (frame.opening < 0.025f) return;

        float trailTicks = 7;
        CrystalFrame previous = crystalFrame(clock - Mth.TWO_PI * trailTicks / 200, tick - trailTicks);
        Matrix4f transform = new Matrix4f();
        for (int i = 0; i < 8; i++) {
            float seed = Mth.frac(i * 0.618034f + 0.21f);
            float amount = shardPosition(frame, i, seed, span, end);
            float scale = visibility * amount * span;
            if (scale < 0.045f) continue;
            float direction = i % 2 == 0 ? -1 : 1;
            float side = end.x, y = end.y, z = end.z;
            shardPosition(previous, i, seed, span, start);
            anchor.transformPosition(start);
            anchor.transformPosition(end);
            float trailWidth = pixel * scale * (0.16f + 0.075f * frame.impulse);
            crystalTrail(buffer, start, end, normal, width, vertex, trailWidth, (base + 4 * i) << 20 | 0x000A0000);
            float tilt = 0.29f + seed * 0.34f + 0.10f * Mth.sin(2 * clock + i);
            transform.set(anchor).translate(side, y, z).rotateX(tilt)
                    .rotateY(direction < 0 ? Mth.PI - 0.14f : 0.14f)
                    .rotateZ(2 * clock + i * 2.4f + amount * 0.68f)
                    .scale(scale * 0.19f, scale * 0.32f, scale * (0.69f + 1.09f * seed));
            for (int face = 0; face < 4; face++) {
                int overlay = (base + 4 * i + face) << 20 | 0x000A0000;
                shardVertex(buffer, transform, vertex, face, 0, overlay);
                transform.transformPosition(0, 0, -1, vertex);
                ChallengeCamoVertices.ornamentVertex(buffer, vertex, -1, 0.5f, overlay);
                shardVertex(buffer, transform, vertex, (face + 1) % 4, 1, overlay);
                transform.transformPosition(0, 0, 1, vertex);
                ChallengeCamoVertices.ornamentVertex(buffer, vertex, 1, 0.5f, overlay);
            }
        }
    }

    private static void crystalTrail(VertexConsumer buffer, Vector3f start, Vector3f end, Vector3f normal,
                                     Vector3f width, Vector3f vertex, float radius, int overlay) {
        end.sub(start, width);
        normal.cross(width, width);
        if (width.lengthSquared() <= radius * radius) return;
        width.normalize(radius);
        crystalStrip(buffer, start, end, width, vertex, 2, overlay);
    }

    // Separate U intervals share the shard material and its existing emission pass.
    private static void crystalStrip(VertexConsumer buffer, Vector3f start, Vector3f end, Vector3f width,
                                     Vector3f vertex, float u, int overlay) {
        ChallengeCamoVertices.ornamentVertex(buffer, start.sub(width, vertex), u, -1, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, end.sub(width, vertex), u + 1, -1, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, end.add(width, vertex), u + 1, 1, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, start.add(width, vertex), u, 1, overlay);
    }

    private static void shardVertex(VertexConsumer buffer, Matrix4f transform, Vector3f vertex,
                                    int corner, float v, int overlay) {
        float x = corner == 0 ? 1 : corner == 2 ? -1 : 0;
        float y = corner == 1 ? 1 : corner == 3 ? -1 : 0;
        transform.transformPosition(x, y, -0.35f, vertex);
        ChallengeCamoVertices.ornamentVertex(buffer, vertex, -0.35f, v, overlay);
    }

    private void drawRegalia(VertexConsumer buffer, Vector3f right, Vector3f up, float center, float length,
                             float clock, float impulse, float gather, float inspect) {
        int base = 1024 + 32 * motion.finish().ordinal();
        float width = Math.min(4.65f, 2.65f + length * 0.12f);
        float spread = 1 + 0.42f * impulse + 0.24f * inspect - 0.15f * gather;
        float height = top - 1.79f - 0.10f * Mth.sin(clock * 2) - 0.27f * inspect;
        Vector3f position = anchor.transformPosition(0, height, center, new Vector3f());
        // The winged halo occupies a wide, shallow rectangle above the receiver.
        ChallengeCamoVertices.sprite(buffer, position, right, new Vector3f(up).mul(0.5f),
                width * spread * visibility, base << 20 | 0x000A0000);
        for (int i = 1; i <= 12; i++) {
            int pair = (i - 1) / 2;
            float direction = i % 2 == 0 ? 1 : -1;
            float phase = clock * 2 - pair * 0.85f;
            float distance = (0.18f + 0.066f * pair) * length;
            float z = center + direction * distance * (1 + 0.23f * impulse - 0.62f * gather);
            float side = direction * (1.13f + 0.37f * Mth.sin(phase) + inspect);
            float y = top - 0.31f - 0.17f * Mth.cos(phase) - (0.11f + 0.29f * impulse) * pair;
            float radius = (0.22f + 0.095f * Mth.sin(phase) + 0.21f * impulse + 0.11f * inspect) * visibility;
            anchor.transformPosition(side, y, z, position);
            ChallengeCamoVertices.sprite(buffer, position, right, up, radius, (base + i) << 20 | 0x000A0000);
        }
    }

    // Match rfStageWave in reactive_camo.glsl, including the longer settling time.
    private static float stageWave(float length, float phase) {
        if (phase <= 0 || phase >= 1) return 0;
        float z = length + 4;
        float dt = phase - (0.5f - 0.43f * z / Mth.sqrt(196 + z * z));
        return smoothStep(-0.12f, -0.012f, dt) * (1 - smoothStep(0.012f, 0.19f, dt))
                * smoothStep(0, 0.07f, phase) * (1 - smoothStep(0.93f, 1, phase));
    }

    private static float smoothStep(float from, float to, float x) {
        float t = Mth.clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
