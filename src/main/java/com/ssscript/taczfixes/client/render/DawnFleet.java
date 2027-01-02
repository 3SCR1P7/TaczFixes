package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import com.ssscript.taczfixes.common.util.GunArchive;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One squadron per held gun. The orbit and the inspection stage have independent origins. */
final class DawnFleet {
    static final int COUNT = 5;
    private static final int SCAN_TICKS = 8;
    private static final int RECALL_GAP = 4;
    private static final int LAUNCH = 28;
    private static final int LANDING_GAP = 3;
    private static final int APPROACH = 14;
    private static final int INSPECT_END = 70;
    private static final float RELOAD_HANDOFF = 0.07f;
    private static final int TRAIL_STEPS = 6;
    private static final float NOZZLE_Z = 1.63f;
    private final Fighter[] fighters = new Fighter[COUNT];
    private double tick;
    private long inspection;
    private float time;
    private float reload;
    private long lastKill = -1;
    private int lastCount;
    private int firstSlot;
    private final Matrix4f orbitToStage = new Matrix4f();
    private final Vector3f position = new Vector3f();
    private final Vector3f tangent = new Vector3f();
    private final Vector3f approach = new Vector3f();
    private final Quaternionf attitude = new Quaternionf();
    private final Vector3f right = new Vector3f(), up = new Vector3f(), normal = new Vector3f();
    private final Matrix4f sample = new Matrix4f();
    private final Exhaust port = new Exhaust(-0.31244f), starboard = new Exhaust(0.31244f);

    DawnFleet() {
        for (int i = 0; i < COUNT; i++) fighters[i] = new Fighter();
    }

    private static final class Fighter {
        double start, end = -1;
        long inspection = -1;
        boolean hand;
        final Vector3f departure = new Vector3f();
        final Quaternionf rotation = new Quaternionf();
        float scale;

        float visibility(double tick) {
            if (end < 0) return 0;
            return Mth.clamp((float) Math.min(tick - start, end + SCAN_TICKS - tick) / SCAN_TICKS, 0, 1);
        }
    }

    static float elapsed(ReactiveFinish.Motion motion, double tick) {
        return motion.inspect() < 0 ? -1 : (float) (tick - motion.inspect());
    }

    static boolean inspecting(float time) {
        return time >= 0 && time < INSPECT_END;
    }

    static boolean active(ReactiveFinish.Motion motion, double tick) {
        if (inspecting(elapsed(motion, tick))) return true;
        float reload = motion.reloadPhase(tick);
        if (reload > 0 && reload < 1) return true;
        double age = tick - motion.kill();
        int count = Math.min(COUNT, motion.streak());
        return motion.kill() >= 0 && count > 0 && age >= -5
                && age < GunArchive.FINISH_STREAK_TICKS + (count - 1) * RECALL_GAP + SCAN_TICKS;
    }

    static float deployment(float time) {
        return LegendPose.smooth(16, 30, time) * (1 - LegendPose.smooth(54, 66, time));
    }

    static float hover(float time) {
        return 0.58f * deployment(time) * Mth.sin((time - 25) * Mth.TWO_PI / 34);
    }

    static float landingPulse(float time) {
        float arrivals = (time - LAUNCH - APPROACH) / LANDING_GAP;
        if (arrivals < -0.5f || arrivals > COUNT - 0.5f) return 0;
        return 0.5f + 0.5f * Mth.cos(Mth.TWO_PI * arrivals);
    }

    // Work in camera space, before applying the animated receiver or its gun-specific scale.
    static Matrix4f handStage(Matrix4f projection, boolean left) {
        float depth = 0.58f;
        float halfHeight = depth / Math.abs(projection.m11());
        return stage(new Matrix4f().translation((left ? 0.34f : -0.34f) * halfHeight,
                0.34f * halfHeight, -depth), 0.033f * halfHeight);
    }

    static Matrix4f worldStage(LivingEntity holder, double tick, boolean left) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        float partial = (float) (tick - Math.floor(tick));
        var eye = holder.getEyePosition(partial).subtract(camera.getPosition());
        // The camera quaternion uses different forward axes across Minecraft versions.
        Matrix4f frame = new Matrix4f().setLookAlong(camera.getLookVector(), camera.getUpVector())
                .translate((float) eye.x, (float) eye.y, (float) eye.z)
                .rotateY((180 - holder.getViewYRot(partial)) * Mth.DEG_TO_RAD)
                .rotateX(-holder.getViewXRot(partial) * Mth.DEG_TO_RAD)
                .translate(left ? 0.28f : -0.28f, 0.19f, -0.94f);
        return stage(frame, 0.029f);
    }

    private static Matrix4f stage(Matrix4f frame, float size) {
        return frame.scale(-size, -size, size).rotateX(-0.34f).rotateY(-1.04f).translate(0, 5, 0);
    }

    // A single inventory update may carry several kills. Preserve scans already in progress.
    void update(ReactiveFinish.Motion motion, double tick, Matrix4f orbit, Matrix4f stage, Matrix4f view) {
        this.tick = tick;
        inspection = motion.inspect();
        time = stage == null ? -1 : elapsed(motion, tick);
        reload = stage == null ? motion.reloadPhase(tick) : 0;
        right.set(view.m00(), view.m10(), view.m20()).normalize();
        up.set(view.m01(), view.m11(), view.m21()).normalize();
        right.cross(up, normal);
        if (stage != null) stage.invertAffine(orbitToStage).mulAffine(orbit);
        int count = Mth.clamp(motion.streak(), 0, COUNT);
        long kill = motion.kill();
        if (kill < 0 || kill > tick + 5) count = 0;
        if (kill < lastKill || count == 0 && lastCount > 0) {
            for (Fighter fighter : fighters) fighter.end = -1;
            lastKill = -1;
            lastCount = firstSlot = 0;
        }
        if (count == 0 || kill == lastKill && count == lastCount) return;
        boolean continuing = lastKill >= 0 && kill - lastKill <= GunArchive.FINISH_STREAK_TICKS && count >= lastCount;
        int previous = continuing ? lastCount : 0;
        // Start a new streak in an empty slot while the previous squadron is dissolving.
        if (!continuing) firstSlot = (firstSlot + lastCount) % COUNT;
        // Start fresh scans on receipt so network latency cannot skip the blueprint.
        double received = motion.model() != null && tick - kill <= 12 ? tick : kill;
        for (int i = 0; i < count; i++) {
            Fighter fighter = fighters[(firstSlot + i) % COUNT];
            if (i >= previous) {
                float visible = fighter.visibility(tick);
                fighter.start = visible > 0 ? tick - SCAN_TICKS * visible : received + (i - previous) * 2;
            }
            fighter.end = kill + GunArchive.FINISH_STREAK_TICKS + i * RECALL_GAP;
        }
        lastKill = kill;
        lastCount = count;
    }

    private static void circle(Matrix4f result, Matrix4f orbit, double tick, int index) {
        float angle = Mth.TWO_PI * ((float) (tick % 96) / 96 + index / (float) COUNT);
        float radius = 3.65f + 0.19f * Mth.sin(2 * angle);
        result.set(orbit).rotateZ(angle).translate(radius, 0, 1.25f * Mth.sin(angle))
                .rotateZ(1.35f).rotateX(0.22f).scale(0.64f);
    }

    // Borrow the last two slots even with a full squadron. Their streak timers keep running.
    private int reloadWing(int index) {
        if (reload <= 0 || reload >= 1) return -1;
        int slot = (index - firstSlot + COUNT) % COUNT;
        return slot - (COUNT - 2);
    }

    private void figureEight(Matrix4f result, Matrix4f orbit, float phase, int wing) {
        // Fit one full eight between the blueprint handoffs, with staggered crossings.
        float cycle = 1.2f * phase + 0.15f;
        float angle = Mth.TWO_PI * (cycle + 0.56f * wing - 0.03f);
        float sin = Mth.sin(angle), cos = Mth.cos(angle);
        float wave = 2 * sin * cos;
        position.set(6.35f * sin, -4.65f + 3.05f * wave + 1.85f * sin * sin, 3.6f * cos);
        tangent.set(6.35f * cos, 6.1f * (cos * cos - sin * sin) + 1.85f * wave, -3.6f * sin);
        // Roll through each crossing to show the wing surfaces, then level out on the turn.
        followTangent(1.05f * cos + 0.35f * sin);
        result.set(orbit).translate(position).rotate(attitude).scale(0.64f);
    }

    float pose(int index, Matrix4f orbit, Matrix4f stage, Matrix4f result, boolean hand) {
        Fighter fighter = fighters[index];
        float visible = fighter.visibility(tick);
        int wing = reloadWing(index);
        if (wing >= 0) {
            float edge = Math.min(reload, 1 - reload);
            if (edge > RELOAD_HANDOFF) {
                figureEight(result, orbit, reload, wing);
                return LegendPose.smooth(RELOAD_HANDOFF, 0.17f, edge);
            }
            // Dissolve any existing patrol at its own position before changing paths.
            visible *= 1 - LegendPose.smooth(0, RELOAD_HANDOFF, edge);
        }
        float flight = time - LAUNCH - index * LANDING_GAP;
        if (stage != null) {
            if (flight >= APPROACH) return 0;
            visible = Math.max(visible, Mth.clamp((time - 2.5f * index) / SCAN_TICKS, 0, 1));
        } else if (inspection >= 0 && tick - inspection >= INSPECT_END) {
            // Restore only live streak slots after the ship has left.
            if (lastKill + GunArchive.FINISH_STREAK_TICKS < inspection + INSPECT_END) return 0;
            float sinceReturn = (float) (tick - inspection - INSPECT_END);
            visible = Math.min(visible, Mth.clamp((sinceReturn - 2 * index) / SCAN_TICKS, 0, 1));
        }
        if (visible <= 0) return 0;

        if (flight < 0) {
            circle(result, orbit, tick, index);
        } else {
            if (fighter.inspection != inspection || fighter.hand != hand) {
                // Detach once. Subsequent gun motion cannot pull the plane away from the bay.
                circle(result, orbitToStage, tick, index);
                fighter.inspection = inspection;
                fighter.hand = hand;
                result.getTranslation(fighter.departure);
                if (result.determinant3x3() < 0) result.scale(-1, 1, 1);
                result.getUnnormalizedRotation(fighter.rotation).normalize();
                fighter.scale = result.transformDirection(1, 0, 0, position).length();
            }
            land(fighter, stage, result, flight / APPROACH, index);
        }
        return visible;
    }

    private void land(Fighter fighter, Matrix4f stage, Matrix4f result, float progress, int index) {
        // Swing around the outside of the hull, then cross the port shutter along -X.
        float t = progress * progress * (2 - progress);
        float bayZ = -0.6f + (index - 2) * 0.42f;
        // The last segment of de Casteljau's construction gives both the point and its tangent.
        tangent.set(17, -11 - index, 6 - index);
        float sampleTime = LAUNCH + index * LANDING_GAP + progress * APPROACH;
        approach.set(10, -4.82f + hover(sampleTime), bayZ);
        position.set(fighter.departure).lerp(tangent, t);
        tangent.lerp(approach, t);
        approach.x = Mth.lerp(t, approach.x, 1.86f);
        position.lerp(tangent, t);
        tangent.lerp(approach, t).sub(position);
        position.fma(t, tangent);

        // The nose is -Z. Level the wings before the final stretch through the door.
        followTangent(0.48f * Mth.sin(t * Mth.PI));
        attitude.slerp(fighter.rotation, 1 - LegendPose.smooth(0, 0.24f, progress));
        float scale = Mth.lerp(LegendPose.smooth(0, 0.77f, t), fighter.scale, 0.49f);
        result.set(stage).translate(position).rotate(attitude).scale(scale);
    }

    private void followTangent(float bank) {
        float yaw = (float) Math.atan2(-tangent.x, -tangent.z);
        float pitch = (float) Math.atan2(tangent.y, Math.sqrt(tangent.x * tangent.x + tangent.z * tangent.z));
        attitude.rotationYXZ(yaw, pitch, bank);
    }

    void effects(VertexConsumer buffer, int base, int index, Matrix4f orbit, Matrix4f stage,
                 Matrix4f plane, float visibility) {
        float unit = plane.transformDirection(1, 0, 0, position).length();
        if (visibility < 1) {
            float scan = LegendPose.smooth(0, 0.28f, visibility) * (1 - LegendPose.smooth(0.67f, 1, visibility));
            plane.getTranslation(position);
            ChallengeCamoVertices.sprite(buffer, position, right, up, unit * (2.85f - 0.5f * visibility),
                    LegendPose.overlay(base, LegendModel.BLUEPRINT), 1 - scan);
        }
        float flight = time - LAUNCH - index * LANDING_GAP;
        float burn = LegendPose.smooth(0.64f, 0.94f, visibility)
                * (1 - LegendPose.smooth(APPROACH - 3, APPROACH, flight));
        if (burn < 0.02f) return;
        int wing = reloadWing(index);
        boolean weaving = wing >= 0 && Math.min(reload, 1 - reload) > RELOAD_HANDOFF;
        float boost = weaving ? 1 : LegendPose.smooth(0, 3, flight);
        float width = unit * (0.14f + 0.06f * boost) * burn;
        int nozzle = LegendPose.overlay(base, LegendModel.NOZZLE);
        port.ignite(buffer, plane, nozzle, width);
        starboard.ignite(buffer, plane, nozzle, width);

        // Resample the same paths as the fighter. No previous-frame history or camera motion in the wake.
        int trail = LegendPose.overlay(base, LegendModel.CONTRAIL);
        float duration = flight < 0 ? 7 * LegendPose.smooth(0, 3, -flight) : Math.min(1.6f, flight);
        int steps = weaving ? 10 : TRAIL_STEPS;
        float previous = 0;
        for (int step = 1; step <= steps; step++) {
            float age = step / (float) steps;
            float delay = duration * age;
            if (weaving) figureEight(sample, orbit, reload - 0.085f * age, wing);
            else if (flight < 0) circle(sample, orbit, tick - delay, index);
            else land(fighters[index], stage, sample, (flight - delay) / APPROACH, index);
            float length = 1.6f * age * (1 - boost);
            port.segment(buffer, sample, trail, previous, age, length, width);
            starboard.segment(buffer, sample, trail, previous, age, length, width);
            previous = age;
        }
    }

    private final class Exhaust {
        private final float offset;
        private final Vector3f head = new Vector3f(), tail = new Vector3f();
        private final Vector3f headWidth = new Vector3f(), tailWidth = new Vector3f();
        private final Vector3f vertex = new Vector3f();

        Exhaust(float offset) {
            this.offset = offset;
        }

        void ignite(VertexConsumer buffer, Matrix4f plane, int overlay, float width) {
            plane.transformPosition(offset, -0.009f, NOZZLE_Z, head);
            ChallengeCamoVertices.sprite(buffer, head, right, up, 3.2f * width, overlay);
            headWidth.zero();
        }

        void segment(VertexConsumer buffer, Matrix4f plane, int overlay, float previous, float age, float length, float width) {
            plane.transformPosition(offset, -0.009f, NOZZLE_Z + length, tail);
            tail.sub(head, tailWidth).cross(normal);
            if (tailWidth.lengthSquared() < 1e-15f) return;
            tailWidth.normalize(width);
            if (headWidth.lengthSquared() == 0) headWidth.set(tailWidth);
            if (headWidth.dot(tailWidth) < 0) tailWidth.negate();
            tailWidth.mul(1 - 0.85f * age);
            ChallengeCamoVertices.legendVertex(buffer, head.add(headWidth, vertex), previous, -1, overlay, 1, 1, 1);
            ChallengeCamoVertices.legendVertex(buffer, tail.add(tailWidth, vertex), age, -1, overlay, 1, 1, 1);
            ChallengeCamoVertices.legendVertex(buffer, tail.sub(tailWidth, vertex), age, 1, overlay, 1, 1, 1);
            ChallengeCamoVertices.legendVertex(buffer, head.sub(headWidth, vertex), previous, 1, overlay, 1, 1, 1);
            head.set(tail);
            headWidth.set(tailWidth);
        }
    }
}
