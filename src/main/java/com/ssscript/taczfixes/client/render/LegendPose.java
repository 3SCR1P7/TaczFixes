package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.render.LegendModel.Bone;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** One sample of the same action envelopes used by the projected paint. Units are model pixels. */
final class LegendPose {
    // Slopes of the gate rim in Bedrock space after flipping Y.
    private static final float GATE_X = -0.158f;
    private static final float GATE_Y = 0.14f;

    record Fit(float width, float height, float length, float offset) {}

    static Fit fit(FinishGeometry.Mount mount) {
        if (mount == null) return new Fit(1, 1, 1, 0);
        float length = Mth.clamp(-mount.muzzleZ() / 18.25f, 0.36f, 1.2f);
        float height = Mth.clamp(length, 0.65f, 1.12f);
        float width = Math.max(height, (mount.halfWidth() + 0.5f) / 2.55f);
        return new Fit(width, height, length, Mth.clamp(mount.muzzleY() * 0.45f, -0.85f, 0.6f));
    }

    private final float clock, shot, charge, impact, inspect, fifth;
    private final int cannon;
    private final float gateX, gateY, gateZ, gateAngle, gateScale, shipTime, flight, bay;
    private final boolean departing;
    private final Vector3f center = new Vector3f();
    private final Vector3f particle = new Vector3f();
    private final Vector3f right = new Vector3f(), up = new Vector3f();
    private final Vector3f viewRight = new Vector3f(), viewUp = new Vector3f();

    LegendPose(ReactiveFinish.Motion motion, double tick) {
        clock = (float) (tick % 1200) * Mth.TWO_PI / 200;
        shot = motion.fireSignal(tick);
        charge = motion.chargeAt(tick);
        impact = envelope(motion.killPhase(tick), 0.06f, 0.21f);
        inspect = envelope(motion.inspectPhase(tick), 0.28f, 0.66f);
        fifth = smooth(4, 5, motion.evolution(tick));
        cannon = motion.shotNumber() % 3;
        shipTime = DawnFleet.elapsed(motion, tick);
        flight = DawnFleet.deployment(shipTime);
        bay = smooth(29, 36, shipTime) * (1 - smooth(54, 57, shipTime));
        departing = shipTime >= 42;
        gateZ = departing ? -17 : 12.2f;
        gateScale = departing ? envelope((shipTime - 49) / 21, 0.23f, 0.79f)
                : envelope((shipTime - 11) / 24, 0.21f, 0.79f);
        gateAngle = 0.5f * clock + 0.4f * impact;
        gateX = GATE_X * Mth.cos(gateAngle) - GATE_Y * Mth.sin(gateAngle);
        gateY = GATE_X * Mth.sin(gateAngle) + GATE_Y * Mth.cos(gateAngle);
    }

    float gateDistance(Vector3f point) {
        float distance = point.z - gateZ + gateX * point.x + gateY * (point.y + 5.5f);
        return Mth.clamp(0.5f + (departing ? -distance : distance) / 64, 0, 1);
    }

    static float smooth(float lo, float hi, float value) {
        float x = Mth.clamp((value - lo) / (hi - lo), 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static float envelope(float phase, float peak, float release) {
        return smooth(0, peak, phase) * (1 - smooth(release, 1, phase));
    }

    void apply(Bone bone) {
        bone.visible = bone.parent == null || bone.parent.visible;
        if (!bone.visible) return;
        if (bone.parent == null) bone.pose.identity();
        else bone.pose.set(bone.parent.pose);
        bone.power = bone.parent == null ? 0 : bone.parent.power;
        Vector3f pivot = bone.pivot;
        bone.pose.translate(pivot);
        fleet(bone);
        bone.power = Mth.clamp(bone.power, 0, 1);
        bone.pose.translate(-pivot.x, -pivot.y, -pivot.z);
    }

    private void fleet(Bone bone) {
        Matrix4f pose = bone.pose;
        float cruise = Mth.sin(clock * 2);
        switch (bone.name) {
            case "carrier" -> {
                // The entry gate closes astern. The exit opens ahead so the ship keeps flying forward.
                pose.translate(0, DawnFleet.hover(shipTime), (departing ? -30 : 31) * (1 - flight));
                bone.power = flight;
                bone.visible = flight > 0;
            }
            case "radar" -> pose.rotateY(clock * 5);
            case "astrolabe" -> pose.rotateX(clock + impact * 0.4f);
            case "port_hangar_shutter" -> pose.translate(0, -0.72f * bay, 0);
            case "jump_gate" -> {
                pose.translate(0, -5.5f - bone.pivot.y, gateZ - bone.pivot.z)
                        .rotateZ(gateAngle).scale(1.16f * gateScale);
                bone.visible = gateScale > 0.01f;
            }
            default -> {
                if (bone.name.endsWith("_turret")) pose.rotateY(0.13f * cruise * (1 - charge));
                if (bone.name.endsWith("_elevation")) {
                    int index = bone.name.startsWith("forward") ? 0 : bone.name.startsWith("far") ? 1 : 2;
                    bone.power = Math.max(cannon == index ? shot * shot : 0, impact * fifth);
                    float direction = bone.name.startsWith("stern") ? -1 : 1;
                    pose.translate(0, 0, direction * bone.power * 0.24f)
                            .rotateX(-direction * (0.12f * inspect + 0.09f * bone.power));
                }
            }
        }
    }

    void effects(VertexConsumer buffer, Bone bone, Matrix4f transform, Matrix4f view, int base) {
        if (bone.name.endsWith("_elevation") && bone.power > 0.06f) {
            Vector3f p = bone.pivot;
            float sign = bone.name.startsWith("stern") ? 1 : -1;
            float side = bone.name.startsWith("far") ? -0.52f : 0.59f;
            transform.transformPosition(p.x + side, p.y - 0.28f, p.z + 2 * sign, center);
            glow(buffer, transform, view, base, center, 0.65f * bone.power);
        } else if (bone.name.equals("jump_gate")) {
            float portal = gateScale * (1 - 0.54f * flight);
            if (portal > 0.01f) {
                transform.transformPosition(bone.pivot, center);
                transform.transformDirection(5.6f, 0, -5.6f * GATE_X, right);
                transform.transformDirection(0, -5.6f, 5.6f * GATE_Y, up);
                // Leave room beyond the metal rim for the expanding transit wave.
                plane(buffer, view, 1.75f, overlay(base, LegendModel.PORTAL), portal);
            }
        } else if (bone.name.equals("port_hangar") && bay > 0.01f) {
            // Project a landing lane out from the sill as the shutter opens.
            float reach = 2.7f * bay;
            transform.transformPosition(3.55f + reach, -4.31f + 0.25f * reach, -0.6f, center);
            transform.transformDirection(reach, 0.25f * reach, 0, right);
            transform.transformDirection(0, 0, 2.1f, up);
            plane(buffer, view, 1, overlay(base, LegendModel.LANDING_LIGHTS), bay);
            float beacon = bay * (0.24f + 0.33f * DawnFleet.landingPulse(shipTime));
            for (int side = -1; side <= 1; side += 2) {
                transform.transformPosition(3.72f, -4.42f, -0.6f + 1.85f * side, center);
                glow(buffer, transform, view, base, center, beacon, LegendModel.NOZZLE);
            }
        } else if (bone.name.endsWith("vector_drive")) {
            // On exit the engines are the last part through the gate.
            float output = departing ? smooth(0.12f, 0.39f, flight) : smooth(0.93f, 1, flight);
            if (output < 0.01f) return;
            Vector3f p = bone.pivot;
            float thrust = smooth(50, 55, shipTime);
            float plume = (1.55f + charge + 2.5f * thrust) * output;
            transform.transformPosition(p.x, p.y, p.z + 2.04f + plume, center);
            transform.transformDirection(0, 0, plume, right);
            transform.transformDirection(0, 0.67f + 0.25f * thrust, 0, up);
            plane(buffer, view, 1, overlay(base, LegendModel.TRAIL), 1);
            transform.transformPosition(p.x, p.y, p.z + 2.09f, center);
            glow(buffer, transform, view, base, center, (0.72f + 0.65f * thrust) * output, LegendModel.NOZZLE);
        }
    }

    // These quads lie on the model, not on camera-facing billboards. Choose the visible
    // winding once so that both culled and two-sided gun passes blend exactly one layer.
    private void plane(VertexConsumer buffer, Matrix4f view, float radius, int overlay, float visibility) {
        view.transformDirection(right, viewRight);
        view.transformDirection(up, viewUp);
        view.transformPosition(center, particle);
        if (viewRight.cross(viewUp).dot(particle) > 0) up.negate();
        ChallengeCamoVertices.sprite(buffer, center, right, up, radius, overlay, 1 - visibility);
    }

    static int overlay(int base, int material) {
        return ((base + material) << 20) | 0x000A0000;
    }

    private void glow(VertexConsumer buffer, Matrix4f transform, Matrix4f view, int base, Vector3f position, float size) {
        glow(buffer, transform, view, base, position, size, LegendModel.SPARK);
    }

    private void glow(VertexConsumer buffer, Matrix4f transform, Matrix4f view, int base, Vector3f position, float size,
                      int material) {
        if (size < 0.012f) return;
        float pixel = transform.transformDirection(1, 0, 0, right).length();
        right.set(view.m00(), view.m10(), view.m20()).normalize(pixel);
        up.set(view.m01(), view.m11(), view.m21()).normalize(pixel);
        ChallengeCamoVertices.sprite(buffer, position, right, up, size, overlay(base, material));
    }
}
