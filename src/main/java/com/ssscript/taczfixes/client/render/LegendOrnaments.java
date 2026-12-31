package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Orbital Verdict. All sections are built in the receiver's rest frame, in model pixels. */
final class LegendOrnaments {
    private static final int BASE = 1024 + 32 * ReactiveFinish.ORBITAL_VERDICT.ordinal();
    private static final int GLASS = 0, EDGE = 1, FILAMENT = 2, VANE = 3;
    private static final int OUTBOUND = 4, INBOUND = 5, CRYSTAL = 6;
    private static final int STREAM_SEGMENTS = 24;

    private final VertexConsumer buffer;
    private final Matrix4f anchor;
    private final boolean mirrored;
    private final Vector3f[] section = new Vector3f[8];

    private LegendOrnaments(VertexConsumer buffer, Matrix4f anchor) {
        this.buffer = buffer;
        this.anchor = anchor;
        this.mirrored = anchor.determinant3x3() < 0;
        for (int i = 0; i < section.length; i++) section[i] = new Vector3f();
    }

    static void draw(VertexConsumer buffer, Matrix4f anchor, FinishGeometry.Mount mount, float visibility,
                     float clock, float inspect, float reload, float kill, float shot, float heat, float evolution) {
        LegendOrnaments mesh = new LegendOrnaments(buffer, anchor);
        float reach = -mount.muzzleZ();
        float unit = Mth.clamp(reach / 11, 0.58f, 1);
        float power = Mth.clamp(evolution / 5, 0, 1);
        // The same five-second charge and discharge drive the light in rfOrbitalVerdict.
        float phase = Mth.frac(clock / Mth.PI);
        float reveal = envelope(inspect, 0.02f, 0.29f, 0.67f, 0.96f);
        float gather = envelope(reload, 0, 0.25f, 0.56f, 0.95f);
        float impulse = envelope(kill, 0, 0.06f, 0.21f, 1);
        float idle = envelope(phase, 0.08f, 0.38f, 0.57f, 0.93f);
        float deploy = (idle + (1 - idle) * Math.max(reveal, impulse)) * (1 - gather);
        float gap = 0.19f + 0.16f * heat + 0.09f * power + 0.15f * impulse + 0.19f * deploy;
        float thickness = visibility * unit;
        float nose = -Math.min(12.8f, reach * 0.80f);
        float shoulder = Math.max(nose * 0.46f, -1.62f);
        float tail = Math.min(mount.rear(), 7.2f);
        float frontY = mount.muzzleY() * Math.min(1, -nose / reach);
        float sideY = -0.18f - 0.11f * deploy;
        float outer = mount.halfWidth() + gap * visibility;
        float slide = unit * (0.14f * shot + 0.37f * gather);
        float span = Math.min(1, reach / 8);
        float root = Math.max(1.4f, tail - 0.3f);
        float flare = (0.40f + 0.65f * deploy + 0.37f * reveal + 0.27f * impulse) * (1 - 0.82f * gather);
        for (int sign = -1; sign <= 1; sign += 2) {
            float side = sign * outer;
            // Keep a window open around the painted iris, even on a short receiver.
            mesh.panel(side, nose + slide, frontY, shoulder + slide, sideY,
                    0.105f * thickness, 0.53f * thickness, GLASS);
            mesh.panel(side + sign * 0.16f * thickness, nose * 0.93f, frontY - 0.29f * unit,
                    shoulder - 0.09f * unit, sideY - 0.31f * unit, 0.035f * thickness, 0.043f * thickness, FILAMENT);
            mesh.panel(sign * (outer - 0.06f), nose * 0.82f, frontY + 0.74f * unit,
                    shoulder - 0.37f * unit, sideY + 0.77f * unit, 0.047f * thickness, 0.047f * thickness, FILAMENT);
            if (tail > 2.6f) {
                mesh.panel(side, 1.54f, 0.16f, tail - slide, -0.20f,
                        0.092f * thickness, 0.41f * thickness, GLASS);
                mesh.panel(side, 1.87f, -0.52f, tail - 0.22f, -0.79f,
                        0.04f * thickness, 0.045f * thickness, FILAMENT);
            }
            // The aft feather unlocks first. On reload the feathers dock back into the rail.
            int count = reach < 6 ? 2 : 3;
            for (int i = 0; i < count; i++) {
                float lag = i * 0.051f;
                float open = envelope(phase, 0.06f + lag, 0.33f + lag, 0.64f - lag, 0.94f - lag);
                float fan = envelope(inspect, 0.03f + lag, 0.26f + lag, 0.76f - lag, 0.99f - lag);
                float flutter = 0.5f + 0.5f * Mth.sin(4 * clock + i * 1.4f);
                float lift = (0.13f * flutter + 0.14f * heat + 0.12f * power
                        + Math.max(0.8f * open, Math.max(1.23f * fan, impulse))) * (1 - gather);
                float lane = (float) i / count;
                float start = 0.59f - lane * 0.80f;
                float end = start + 0.36f;
                float baseZ = Mth.lerp(start, nose, shoulder) + slide;
                float tipZ = Mth.lerp(end, nose, shoulder) + slide + 0.42f * lift * thickness;
                float baseY = Mth.lerp(start, frontY, sideY) - 0.09f * unit;
                float tipY = Mth.lerp(end, frontY, sideY) - (0.33f + (1.49f - lane) * lift) * thickness;
                float baseX = outer + (0.27f + lane * 0.18f) * thickness;
                float tipX = baseX + (0.16f + lift * (0.97f - lane * 0.47f)) * thickness;
                mesh.vane(sign * baseX, baseY, baseZ, sign * tipX, tipY, tipZ, thickness);
            }
            for (int lane = 0; lane < 2; lane++) {
                mesh.stream(sign, lane, clock, outer, nose, frontY, root, thickness, flare, shot);
            }
            mesh.satellites(sign, clock, outer, thickness, span, flare, gather, power);
        }
    }

    private static float envelope(float t, float start, float peak, float release, float end) {
        float f = Mth.clamp(Math.min((t - start) / (peak - start), (end - t) / (end - release)), 0, 1);
        return f * f * (3 - 2 * f);
    }

    // The four corners of each cross section are ordered around the direction of travel.
    private void panel(float x, float z0, float y0, float z1, float y1, float w, float h, int material) {
        float inset = Math.min(0.14f * (z1 - z0), 0.82f * h);
        for (int i = 0; i < 2; i++) {
            float y = i == 0 ? y0 : y1;
            float z = i == 0 ? z0 : z1;
            float bevel = i == 0 ? inset : -inset;
            int k = 4 * i;
            anchor.transformPosition(x - w, y - h, z, section[k]);
            anchor.transformPosition(x + w, y - h, z, section[k + 1]);
            anchor.transformPosition(x + w, y + h, z + bevel, section[k + 2]);
            anchor.transformPosition(x - w, y + h, z + bevel, section[k + 3]);
        }
        int trim = material == GLASS ? EDGE : material;
        quad(trim, 0, 3, 2, 1, 0, 0);
        quad(trim, 4, 5, 6, 7, 1, 1);
        join(0, 4, trim, material, 0, 1);
    }

    // Each vane has a broad shoulder, a swept tip and a bright spine. No camera-facing quads.
    private void vane(float x0, float y0, float z0, float x1, float y1, float z1, float size) {
        crossSection(0, x0, y0, z0, 0.069f * size, 0.20f * size);
        crossSection(4, Mth.lerp(0.66f, x0, x1), Mth.lerp(0.66f, y0, y1), Mth.lerp(0.66f, z0, z1),
                0.10f * size, 0.35f * size);
        quad(EDGE, 0, 3, 2, 1, 0, 0);
        join(0, 4, FILAMENT, VANE, 0, 0.66f);
        crossSection(0, x1, y1, z1, 0.04f * size, 0.046f * size);
        join(4, 0, FILAMENT, VANE, 0.66f, 1);
        quad(FILAMENT, 0, 1, 2, 3, 1, 1);
    }

    // Both paths skirt the iris. The two packets travel in opposite directions and
    // share the moving highlight's phase in rfOrbitalPart.
    private void stream(int sign, int lane, float clock, float outer, float start, float y0, float end,
                        float size, float flare, float shot) {
        float direction = lane == 0 ? -1 : 1;
        int material = lane == 0 ? OUTBOUND : INBOUND;
        float travel = 5 * clock / Mth.TWO_PI;
        int previous = 0;
        for (int i = 0; i <= STREAM_SEGMENTS; i++) {
            float u = i / (float) STREAM_SEGMENTS;
            float z = Mth.lerp(u, start, end);
            float arc = Mth.sin(Mth.PI * u);
            float angle = 3 * clock + 9 * u + lane * 0.93f;
            float bow = arc * (flare + 0.12f * shot);
            // Seen from above and behind, the near rail projects forward across the iris.
            float gap = 1 / (1 + 0.13f * z * z);
            float bowX = arc * 0.34f + bow * (0.28f + 0.20f * Mth.cos(angle));
            float x = sign * (outer + size * (0.14f + bowX * (1 - 0.83f * gap)));
            float clearance = lane == 0 ? 1.48f : 0.94f;
            float offset = 0.31f + arc * 0.18f + clearance * gap + bow * (0.46f + 0.42f * Mth.sin(angle));
            float y = Mth.lerp(u, y0, -0.09f) + size * direction * offset;
            float packet = Math.abs(Mth.frac(1.7f * (lane == 0 ? u : 1 - u) + travel + 0.5f) - 0.5f);
            float head = Math.max(0, 1 - packet * 9);
            float radius = size * (0.023f + 0.014f * bow + 0.010f * shot + 0.056f * head);
            int k = (i & 1) * 4;
            crossSection(k, x, y, z, radius, radius);
            if (i == 0) quad(material, 0, 3, 2, 1, 0, 0);
            else join(previous, k, material, material, (i - 1f) / STREAM_SEGMENTS, u);
            previous = k;
        }
        quad(material, previous, previous + 1, previous + 2, previous + 3, 1, 1);
    }

    private void crossSection(int k, float x, float y, float z, float w, float h) {
        anchor.transformPosition(x - w, y - h, z, section[k]);
        anchor.transformPosition(x + w, y - h, z, section[k + 1]);
        anchor.transformPosition(x + w, y + h, z, section[k + 2]);
        anchor.transformPosition(x - w, y + h, z, section[k + 3]);
    }

    // Pointed satellites leave successively smaller facets along their own inclined orbits.
    private void satellites(int sign, float clock, float outer, float size, float span,
                            float flare, float gather, float power) {
        float orbit = (1 + 0.48f * flare + 0.12f * power) * (1 - 0.64f * gather);
        for (int i = 0; i < 3; i++) {
            float phase = clock * 2 + i * (Mth.TWO_PI / 3);
            float tilt = (i - 1) * 0.32f;
            for (int j = 0; j < 3; j++) {
                float a = phase - j * 0.14f;
                float sin = Mth.sin(a), cos = Mth.cos(a);
                float x = sign * (outer + size * (0.38f + orbit * (0.32f + 0.19f * cos)));
                float y = size * (orbit * (1.39f * sin + tilt * cos) - 0.23f);
                float z = 2.34f * span * orbit * cos;
                float radius = size * (0.19f + 0.06f * flare) * (1 - 0.38f * j);
                float dy = 1.39f * cos - tilt * sin, dz = -2.34f * sin;
                float scale = 1.84f * radius / Mth.sqrt(dy * dy + dz * dz);
                crystal(x, y, z, dy * scale, dz * scale, radius);
            }
        }
    }

    private void crystal(float x, float y, float z, float dy, float dz, float radius) {
        anchor.transformPosition(x + radius, y, z, section[0]);
        anchor.transformPosition(x, y + 0.50f * dz, z - 0.50f * dy, section[1]);
        anchor.transformPosition(x - radius, y, z, section[2]);
        anchor.transformPosition(x, y - 0.50f * dz, z + 0.50f * dy, section[3]);
        anchor.transformPosition(x, y - dy, z - dz, section[4]);
        anchor.transformPosition(x, y + dy, z + dz, section[5]);
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            quad(CRYSTAL, i, 4, next, 5, 0, 1);
        }
    }

    private void join(int start, int end, int edge, int face, float u0, float u1) {
        quad(edge, start + 1, end + 1, end, start, u0, u1);
        quad(face, start + 2, end + 2, end + 1, start + 1, u0, u1);
        quad(edge, start + 3, end + 3, end + 2, start + 2, u0, u1);
        quad(face, start, end, end + 3, start + 3, u0, u1);
    }

    private void quad(int material, int a, int b, int c, int d, float u0, float u1) {
        int overlay = (BASE + material) << 20 | 0x000A0000;
        ChallengeCamoVertices.ornamentVertex(buffer, section[a], u0, -1, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, section[mirrored ? d : b], mirrored ? u0 : u1, mirrored ? 1 : -1, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, section[c], u1, 1, overlay);
        ChallengeCamoVertices.ornamentVertex(buffer, section[mirrored ? b : d], mirrored ? u1 : u0, mirrored ? -1 : 1, overlay);
    }
}
