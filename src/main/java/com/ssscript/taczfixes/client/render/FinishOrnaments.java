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
    private final FinishPlacement placement;
    private final float inverseScale;
    private final float visibility;
    private final Matrix4f anchor = new Matrix4f();
    private final ArcProfile arcProfile;
    private float best = Float.MAX_VALUE;
    private float front = Float.POSITIVE_INFINITY, rear = Float.NEGATIVE_INFINITY, top = Float.POSITIVE_INFINITY;

    static void beginFrame() {
        drawnHands = 0;
    }

    private FinishOrnaments(PbrRenderer.CamoUniforms camo, float visibility, int handBit) {
        this.handBit = handBit;
        this.motion = camo.motion();
        this.placement = camo.placement();
        this.inverseScale = 1 / placement.scale();
        this.visibility = visibility;
        this.arcProfile = motion.finish() == ReactiveFinish.STORM_BREAKER ? new ArcProfile() : null;
    }

    static FinishOrnaments create(PbrRenderer.CamoUniforms camo, ItemDisplayContext context) {
        ReactiveFinish.Motion motion = camo.motion();
        if (motion == null || motion.finish() == null || !context.firstPerson() && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return null;
        if (!PbrRenderer.canCaptureGunPart() || PbrBloom.isCapturingReticle()) return null;
        var client = Minecraft.getInstance();
        if (!context.firstPerson()) {
            // A local body model can be drawn right against the first-person camera.
            var holder = GunBarrelHeat.findRenderHolder(context);
            if (PbrRenderer.isHandGeometry() || (holder != null && holder == client.getCameraEntity()
                    && !client.gameRenderer.getMainCamera().isDetached())) return null;
            return new FinishOrnaments(camo, 1, 0);
        }
        int handBit = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? 1 : 2;
        if ((!PbrRenderer.isHandGeometry() && !ShaderPackGunEffects.isCollecting()) || (drawnHands & handBit) != 0) return null;
        float aim = 0;
        if (client.player != null) {
            float ads = IClientPlayerGunOperator.fromLocalPlayer(client.player).getClientAimingProgress(client.getTimer().getGameTimeDeltaPartialTick(false));
            aim = Math.max(ads, DualFocusAimState.getFrameProgress());
        }
        float visibility = Mth.clamp(1 - 2.5f * aim, 0, 1);
        return visibility > 0 ? new FinishOrnaments(camo, visibility, handBit) : null;
    }

    // Estimate the body axes from the part closest to the receiver, not a named bone.
    // A moving magazine or hand should not take the halo with it during a reload.
    void include(Matrix4f projection, float side, float height, float length) {
        // Sample the outline in the same coordinate frame as the paint, then undo
        // that transform once on the chosen anchor for all ornament vertices.
        side = (side - placement.side()) * inverseScale;
        height = (height - placement.height()) * inverseScale;
        length = (length - placement.length()) * inverseScale;
        if (Math.abs(side) > 4 || height < -7 || height > 7 || Math.abs(length) > 60) return;
        front = Math.min(front, length);
        rear = Math.max(rear, length);
        if (Math.abs(length - placement.focusZ()) < 7) top = Math.min(top, height);
        if (arcProfile != null) arcProfile.include(side, height, length);
        float score = Math.abs(length - placement.focusZ()) + Math.abs(height - placement.focusY()) * 2
                + Math.abs(side) * 0.3f;
        if (score < best) {
            best = score;
            anchor.set(projection);
        }
    }

    void draw(VertexConsumer buffer) {
        draw(buffer, RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix());
    }

    void draw(VertexConsumer buffer, Matrix4f view, Matrix4f projection) {
        if (best == Float.MAX_VALUE || rear - front < 2) return;
        if (!Float.isFinite(top)) top = placement.focusY();
        anchor.invertAffine();
        placement.applyTo(anchor);
        if (!anchor.isFinite()) return;
        if ((drawnHands & handBit) != 0) return;
        double tick = PbrRenderer.finishTick;
        float time = (float) ((tick % 200) / 20);
        float clock = time * Mth.TWO_PI * 0.1f;
        float pixel = anchor.transformDirection(1, 0, 0, new Vector3f()).length();
        Matrix4f camera = view.invertAffine(new Matrix4f());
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
        float center = Mth.clamp(placement.focusZ(), front, rear);
        float length = Math.min(21, (rear - front) * 0.76f);
        float gather = reloadGather(charge);
        float impulse = killImpulse(kill);
        if (motion.finish() == ReactiveFinish.CONQUEROR) {
            drawnHands |= handBit;
            drawRegalia(buffer, right, up, center, length, clock, impulse, gather, inspect);
            return;
        }
        float focus = switch (motion.finish()) {
            case FROSTFIRE -> Mth.clamp(-5.45f + 2.35f * Mth.sin(clock * 2) + 2.9f * gather, front, rear);
            default -> center;
        };
        float bob = stage ? 0.09f * Mth.sin(clock * 2) : 0.22f * Mth.sin(time * Mth.PI);
        float height = top - 1.65f - bob - inspect * 0.6f;
        // Cull the whole cluster before claiming this hand. A near-camera auxiliary
        // model can otherwise leave an enlarged partial glyph and debris at the screen edge.
        Vector4f origin = new Vector4f(0, height, focus, 1);
        origin.mul(anchor).mul(view).mul(projection);
        if (origin.w <= 0 || origin.z < -origin.w || Math.abs(origin.y) > origin.w || Math.abs(origin.x) > origin.w) return;
        drawnHands |= handBit;
        if (arcProfile != null) {
            drawLightning(new LightningRibbon(buffer, view, projection, right, up), tick, impulse, gather, inspect);
            return;
        }
        int style = motion.finish().ordinal();
        Vector3f position = new Vector3f();
        boolean vortex = motion.finish() == ReactiveFinish.CHAOS_GATE;
        boolean molten = motion.finish() == ReactiveFinish.MOLTEN_CORE;
        float power = motion.pulse().strength(tick);
        float flow = clock + Mth.TWO_PI * motion.pulse().flowOffset(tick) / 200;
        float drain = smoothStep(0.02f, 0.29f, charge) * (1 - smoothStep(0.36f, 0.70f, charge));
        int count = stage ? 12 : 16;
        // The event horizon and the lava vein live on the receiver, with no second floating emblem.
        for (int i = vortex || molten ? 1 : 0; i <= count; i++) {
            float z, side, y, radius;
            int sprite = i;
            if (i == 0) {
                z = focus;
                side = 0;
                y = height;
                radius = switch (motion.finish()) {
                    case STARS, FRACTURE, CONQUEROR -> 1.40f;
                    case NEON -> 1.93f + 0.23f * inspect;
                    case FROSTFIRE -> 1.55f;
                    case MIDNIGHT_CLOCK -> 1.44f;
                    case STORM_BREAKER, CHAOS_GATE, MOLTEN_CORE -> 0;
                    case SAKURA_MOON -> 1.30f;
                };
            } else if (stage) {
                // Keep each light in its own lane, even while reloading or inspecting.
                z = Mth.lerp((i - 0.5f) / count, front * 0.78f, rear * 0.88f);
                // Sprite 0 is the marquee. Use the other 31 slots for wave arrival times.
                float offset = z + 4.0f;
                float arrival = 0.5f - 0.43f * offset / Mth.sqrt(196 + offset * offset);
                sprite = 1 + Math.round(30 * arrival);
                float drift = time * Mth.TWO_PI * 0.2f + i * 1.17f;
                side = 0.82f * Mth.sin(i * 2.4f) + 0.12f * Mth.cos(drift);
                y = top - 0.28f - 0.13f * Mth.sin(drift);
                radius = 0.29f + 0.035f * Mth.cos(drift);
            } else {
                float seed = Mth.frac(i * 0.618034f);
                float orbit = i * 2.4f + clock * 2 + inspect * 1.5f;
                float direction = i % 2 == 0 ? 1 : -1;
                if (motion.finish() == ReactiveFinish.MIDNIGHT_CLOCK) {
                    float turn = direction * (clock + Mth.TWO_PI * charge) + (i / 2) * Mth.PI / 4;
                    float reach = (1 - 0.61f * gather) * (1 + 0.26f * impulse + 0.14f * inspect);
                    z = focus + 0.43f * length * reach * Mth.cos(turn);
                    side = direction * (1.5f + Mth.sin(turn)) * reach;
                    y = height + 0.84f * Mth.sin(2 * turn) * reach + 0.62f;
                    radius = 0.15f + 0.13f * seed;
                } else if (vortex) {
                    float life = Mth.frac(seed + time * (0.2f + 0.1f * (i % 3)));
                    float turn = i * 2.4f + life * (4.1f + life * 6.6f);
                    float reach = (1 - life * life) * (1 + 0.23f * inspect);
                    z = -3.8f + 0.57f * length * reach * Mth.cos(turn);
                    side = direction * (1.04f + 2.1f * reach) + 0.51f * Mth.sin(turn);
                    y = -1.35f + (3.6f + power) * reach * Mth.sin(turn) - reach * 1.2f;
                    radius = (0.19f + 0.13f * seed + 0.11f * power) * Mth.sin(Mth.PI * life);
                } else if (molten) {
                    float life = Mth.frac(seed + flow * (3 + i % 3) / Mth.TWO_PI);
                    z = center + (seed - 0.5f) * length + 0.52f * life * Mth.cos(orbit);
                    side = direction * (1.11f + life * (0.51f + seed));
                    y = -1.35f - life * (3.5f + power * 2.42f + inspect) + 0.27f * Mth.sin(orbit);
                    radius = (0.17f + 0.14f * power + 0.07f * inspect) * Mth.sin(Mth.PI * life) * (1 - drain);
                } else if (motion.finish() == ReactiveFinish.SAKURA_MOON) {
                    // Petals gather around the moon on reload and fan out after a kill.
                    float fall = Mth.frac(seed + time * (0.2f + 0.1f * (i % 3)));
                    float span = (1 - 0.78f * gather) * (1 + 0.38f * impulse);
                    float flutter = Mth.sin(orbit + fall * Mth.TWO_PI);
                    z = focus + ((i - 0.5f) / count - 0.5f) * length * span + flutter * 0.63f;
                    side = direction * (1.28f + 0.77f * Mth.cos(orbit) + 1.25f * impulse) * span;
                    y = height + (fall * 5.5f - 2.1f + flutter * 0.47f) * span - impulse * 0.8f;
                    radius = (0.23f + 0.13f * seed) * Mth.sin(Mth.PI * fall);
                } else if (motion.finish() == ReactiveFinish.FROSTFIRE) {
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
            int overlay = (1024 + 32 * style + sprite) << 20 | 0x000A0000;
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
        return new CrystalFrame(Mth.clamp(focus, front, rear), opening, impulse, gather, reveal);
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
            ornamentStrip(buffer, start, end, width, vertex, 4, 5, (base + i) << 20 | 0x000A0000);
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
        ornamentStrip(buffer, start, end, width, vertex, 2, 3, overlay);
    }

    private static void ornamentStrip(VertexConsumer buffer, Vector3f start, Vector3f end, Vector3f width,
                                      Vector3f vertex, float startU, float endU, int overlay) {
        ChallengeCamoVertices.ornamentVertex(buffer, start.sub(width, vertex), startU, -1, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, end.sub(width, vertex), endU, -1, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, end.add(width, vertex), endU, 1, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, start.add(width, vertex), startU, 1, overlay);
    }

    private static void shardVertex(VertexConsumer buffer, Matrix4f transform, Vector3f vertex,
                                    int corner, float v, int overlay) {
        float x = corner == 0 ? 1 : corner == 2 ? -1 : 0;
        float y = corner == 1 ? 1 : corner == 3 ? -1 : 0;
        transform.transformPosition(x, y, -0.35f, vertex);
        ChallengeCamoVertices.ornamentVertex(buffer, vertex, -0.35f, v, overlay);
    }

    // Both rendering passes sample the same discharge, regardless of frame rate.
    private static float arcNoise(int seed) {
        return Mth.murmurHash3Mixer(seed) * (1f / 2147483648f);
    }

    private static float arcBend(int seed, float position) {
        int index = (int) position;
        return Mth.lerp(position - index, arcNoise(seed + index), arcNoise(seed + index + 1));
    }

    // Track the upper outline in two-pixel sections as the gun is projected, including long bare barrels.
    private static final class ArcProfile {
        private final float[] roof = new float[61];
        private final float[] radius = new float[61];

        void include(float x, float y, float z) {
            int bin = Math.round(z * 0.5f) + 30;
            if (radius[bin] == 0 || y < roof[bin]) roof[bin] = y;
            radius[bin] = Math.max(radius[bin], Math.max(0.25f, Math.abs(x)));
        }

        void contact(float z, float angle, Vector3f point) {
            float position = z * 0.5f + 30;
            int left = (int) position, right = left + 1;
            while (left > 0 && radius[left] == 0) left--;
            while (right + 1 < radius.length && radius[right] == 0) right++;
            if (radius[left] == 0) left = right;
            if (radius[right] == 0) right = left;
            float t = left == right ? 0 : (position - left) / (right - left);
            float width = Mth.lerp(t, radius[left], radius[right]);
            float height = Mth.lerp(t, roof[left], roof[right]);
            point.set((width + 0.12f) * Mth.sin(angle),
                    height + Math.min(1.6f, width) * (1 - Mth.cos(angle)) - 0.08f, z);
        }
    }

    private void drawLightning(LightningRibbon ribbon, double tick, float impulse, float gather, float inspect) {
        float muzzle = Math.max(front * 0.95f, -28);
        float stock = Math.min(rear * 0.92f, handBit == 0 ? 13 : 6);
        float range = stock - muzzle;
        if (range <= 0) return;
        Vector3f start = new Vector3f(), end = new Vector3f(), fork = new Vector3f();
        // Jitter each start inside a four-tick window. Short and long discharges can overlap or leave a gap.
        long window = (long) Math.floor(tick / 4);
        for (long event = window - 2; event <= window; event++) {
            int seed = Mth.murmurHash3Mixer((int) event + 673 * handBit);
            float age = (float) (tick - event * 4) - 1.65f * (1 + arcNoise(seed));
            float life = 6.5f + 1.8f * arcNoise(seed + 1);
            if (age < 0 || age >= life) continue;

            float fraction = (0.34f + 0.19f * arcNoise(seed + 2)) * (1 + 0.36f * impulse - 0.24f * gather);
            float span = Math.min(range * fraction, 13);
            float z = muzzle + (range - span) * (0.5f + 0.5f * arcNoise(seed + 3));
            boolean reverse = arcNoise(seed + 4) < 0;
            float from = 1.78f * arcNoise(seed + 5);
            float to = 1.78f * arcNoise(seed + 6);
            arcProfile.contact(reverse ? z + span : z, from, start);
            arcProfile.contact(reverse ? z : z + span, to, end);
            float angle = 0.5f * (from + to);
            float reach = 1.09f + 0.42f * arcNoise(seed + 7) + 0.26f * inspect + 0.31f * impulse;
            float width = visibility * (0.22f + 0.07f * impulse);
            float phase = age / life;
            drawArc(ribbon, start, end, fork, seed, angle, reach, width, phase);
            if (arcNoise(seed + 8) < -0.26f + 0.52f * impulse && phase > 0.11f && phase < 0.72f) {
                float branchZ = Mth.clamp(fork.z + span * 0.42f * arcNoise(seed + 9), muzzle, stock);
                float branchAngle = angle + (arcNoise(seed + 10) > 0 ? 1.14f : -1.14f);
                arcProfile.contact(branchZ, Mth.clamp(branchAngle, -1.86f, 1.86f), end);
                drawArc(ribbon, fork, end, null, seed + 128, angle, 0.38f, width * 0.65f, (phase - 0.11f) / 0.61f);
            }
        }
    }

    private void drawArc(LightningRibbon ribbon, Vector3f start, Vector3f end, Vector3f fork,
                         int seed, float angle, float reach, float width, float phase) {
        int segments = fork == null ? 6 : 12;
        float echo = 0.46f + 0.07f * arcNoise(seed + 11);
        float echoStrength = 0.54f + 0.22f * arcNoise(seed + 12);
        float outward = Mth.sin(angle), lift = Mth.cos(angle);
        for (int i = 0; i <= segments; i++) {
            float t = (float) i / segments;
            float taper = 4 * t * (1 - t);
            float bend = reach * taper * (1 + 0.33f * arcBend(seed + 16, t * 4) + 0.23f * arcNoise(seed + 24 + i));
            float kink = arcNoise(seed + (phase < echo ? 40 : 56) + i);
            float drift = taper * (0.43f * arcBend(seed + 72, t * 3) + 0.17f * kink);
            float x = Mth.lerp(t, start.x, end.x) + outward * bend + lift * drift;
            float y = Mth.lerp(t, start.y, end.y) - lift * bend + outward * drift;
            float z = Mth.lerp(t, start.z, end.z) + 0.18f * taper * arcNoise(seed + 80 + i);
            if (fork != null && i == 5) fork.set(x, y, z);

            float leader = phase - t * 0.17f;
            float follow = phase - echo - (1 - t) * 0.10f;
            float flash = smoothStep(0, 0.055f, leader) * (1 - smoothStep(0.08f, 0.6f, leader));
            float afterglow = smoothStep(0, 0.06f, follow) * (1 - smoothStep(0.06f, 0.4f, follow));
            float trail = smoothStep(0, 0.09f, leader) * (1 - smoothStep(0.55f, 1, phase));
            float light = (0.83f * flash + echoStrength * afterglow + 0.29f * trail) * (0.67f + 0.33f * taper);
            anchor.transformPosition(x, y, z, ribbon.point);
            ribbon.add(i == 0, width, light);
        }
    }

    // Reuse the projection and scratch vectors for all channels and their forks.
    private static final class LightningRibbon {
        private static final int OVERLAY = (1024 + 32 * ReactiveFinish.STORM_BREAKER.ordinal()) << 20 | 0x000A0000;
        private final VertexConsumer buffer;
        private final Matrix4f clipTransform;
        private final Matrix4f projection;
        private final Vector3f right, up;
        private final Vector3f point = new Vector3f(), previous = new Vector3f(), vertex = new Vector3f();
        private final Vector4f clip = new Vector4f(), lastClip = new Vector4f();
        private final Vector3f offset = new Vector3f(), lastOffset = new Vector3f();
        private float lastX, lastY, lastLight;

        LightningRibbon(VertexConsumer buffer, Matrix4f view, Matrix4f projection, Vector3f right, Vector3f up) {
            this.buffer = buffer;
            this.projection = projection;
            this.clipTransform = projection.mul(view, new Matrix4f());
            this.right = right;
            this.up = up;
        }

        void add(boolean first, float width, float light) {
            clip.set(point, 1).mul(clipTransform);
            if (first) {
                lastX = lastY = 0;
            } else {
                // Perspective-correct perpendicular, without dividing by w at the camera plane.
                // A fixed up vector collapses vertical segments and reverses winding on leftward ones.
                float nx = (lastClip.y * clip.w - clip.y * lastClip.w) * projection.m00();
                float ny = (clip.x * lastClip.w - lastClip.x * clip.w) * projection.m11();
                float magnitude = Mth.sqrt(nx * nx + ny * ny);
                if (magnitude > 0) {
                    nx /= magnitude;
                    ny /= magnitude;
                    offset.set(right).mul(nx).fma(ny, up).mul(width);
                    float turn = lastX * ny - lastY * nx;
                    lightningCorner(buffer, previous, lastOffset, offset, vertex, turn, lastLight, OVERLAY);
                    ornamentStrip(buffer, previous, point, offset, vertex, lastLight, light, OVERLAY);
                    lastOffset.set(offset);
                    lastX = nx;
                    lastY = ny;
                }
            }
            previous.set(point);
            lastClip.set(clip);
            lastLight = light;
        }
    }

    // Only the outside of a bend needs a bevel. Repeat the center vertex for the quad buffer.
    private static void lightningCorner(VertexConsumer buffer, Vector3f center, Vector3f incoming,
                                        Vector3f outgoing, Vector3f vertex, float turn, float u, int overlay) {
        if (turn == 0) return;
        float edge = turn > 0 ? -1 : 1;
        Vector3f first = turn > 0 ? incoming : outgoing;
        Vector3f second = turn > 0 ? outgoing : incoming;
        ChallengeCamoVertices.ornamentVertex(buffer, center, u, 0, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, center.fma(edge, first, vertex), u, edge, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, center.fma(edge, second, vertex), u, edge, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, center, u, 0, overlay);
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

    private static float smoothStep(float from, float to, float x) {
        float t = Mth.clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
