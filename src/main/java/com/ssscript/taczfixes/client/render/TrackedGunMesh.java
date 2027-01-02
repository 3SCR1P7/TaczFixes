package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.client.model.bedrock.BedrockCube;
import com.tacz.guns.client.model.bedrock.BedrockCubeBox;
import com.tacz.guns.client.model.bedrock.BedrockCubePerFace;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Math;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Local-space quad data shared by every player rendering the same animated model part. */
public final class TrackedGunMesh {
    private static final PoseStack.Pose IDENTITY = new PoseStack().last();
    private static final Map<BedrockPart, Mesh> PARTS = new WeakHashMap<>();
    private static final int FLOATS_PER_FACE = 11;
    private static final int MAX_VERTICES_PER_CUBE = 24;
    private static boolean active;

    private TrackedGunMesh() {}

    public static boolean begin(boolean tracked) {
        boolean previous = active;
        active = tracked && !ModList.get().isLoaded("taczexpands");
        return previous;
    }

    public static void end(boolean previous) {
        active = previous;
    }

    public static void clear() {
        PARTS.clear();
    }

    public static boolean emit(BedrockPart part, PoseStack.Pose pose, VertexConsumer consumer,
                               int light, int overlay, float red, float green, float blue, float alpha) {
        if (!active || part.cubes.isEmpty()) return false;
        Mesh mesh = PARTS.get(part);
        if (mesh == null || !mesh.cubes.equals(part.cubes)) {
            mesh = bake(part, consumer);
            PARTS.put(part, mesh);
        }
        if (mesh.faces == null || mesh.emitting) return false;
        mesh.emitting = true;
        try {
            mesh.emit(pose, consumer, light, overlay, red, green, blue, alpha);
        } finally {
            mesh.emitting = false;
        }
        return true;
    }

    private static Mesh bake(BedrockPart part, VertexConsumer consumer) {
        List<BedrockCube> cubes = List.copyOf(part.cubes);
        for (BedrockCube cube : cubes) {
            if (cube.getClass() != BedrockCubeBox.class && cube.getClass() != BedrockCubePerFace.class) {
                return new Mesh(cubes, null, null, null);
            }
        }
        Collector collector = new Collector(consumer, cubes.size());
        for (BedrockCube cube : cubes) {
            collector.startCube();
            cube.compile(IDENTITY, collector, 0, 0, 1, 1, 1, 1);
        }
        return collector.end(cubes);
    }

    private static final class Mesh {
        final List<BedrockCube> cubes;
        final float[] faces, positions, transformed;
        final int[] corners;
        boolean emitting;

        Mesh(List<BedrockCube> cubes, float[] faces, float[] positions, int[] corners) {
            this.cubes = cubes;
            this.faces = faces;
            this.positions = positions;
            this.corners = corners;
            this.transformed = positions == null ? null : new float[positions.length];
        }

        void emit(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay,
                  float red, float green, float blue, float alpha) {
            Matrix4f position = pose.pose();
            Matrix3f normal = pose.normal();
            int color = net.minecraft.util.FastColor.ARGB32.colorFromFloat(alpha, red, green, blue);
            // A corner belongs to up to three faces. Transform it once, retaining the original
            // UVs and winding for each face, and leave the current render type in charge of drawing.
            for (int i = 0; i < positions.length; i += 3) {
                float x = positions[i], y = positions[i + 1], z = positions[i + 2];
                transformed[i] = Math.fma(position.m00(), x, Math.fma(position.m10(), y, Math.fma(position.m20(), z, position.m30())));
                transformed[i + 1] = Math.fma(position.m01(), x, Math.fma(position.m11(), y, Math.fma(position.m21(), z, position.m31())));
                transformed[i + 2] = Math.fma(position.m02(), x, Math.fma(position.m12(), y, Math.fma(position.m22(), z, position.m32())));
            }
            int corner = 0;
            for (int face = 0; face < faces.length; face += FLOATS_PER_FACE) {
                float nx = faces[face], ny = faces[face + 1], nz = faces[face + 2];
                float tx = Math.fma(normal.m00(), nx, Math.fma(normal.m10(), ny, normal.m20() * nz));
                float ty = Math.fma(normal.m01(), nx, Math.fma(normal.m11(), ny, normal.m21() * nz));
                float tz = Math.fma(normal.m02(), nx, Math.fma(normal.m12(), ny, normal.m22() * nz));
                for (int i = face + 3; i < face + FLOATS_PER_FACE; i += 2) {
                    int p = corners[corner++];
                    consumer.addVertex(transformed[p], transformed[p + 1], transformed[p + 2], color, faces[i], faces[i + 1], overlay, light, tx, ty, tz);
                }
            }
        }
    }

    private static final class Collector extends VertexConsumerWrapper {
        private final float[] faces;
        private final float[] positions;
        private final int[] corners;
        private int offset, positionCount, cornerCount, cubeStart;
        private int corner;

        Collector(VertexConsumer delegate, int cubeCount) {
            super(delegate);
            faces = new float[cubeCount * 6 * FLOATS_PER_FACE];
            positions = new float[cubeCount * MAX_VERTICES_PER_CUBE * 3];
            corners = new int[cubeCount * MAX_VERTICES_PER_CUBE];
        }

        void startCube() {
            cubeStart = positionCount;
        }

        @Override
        public void addVertex(float x, float y, float z, int color,
                            float u, float v, int overlay, int light, float nx, float ny, float nz) {
            if (corner == 0) {
                faces[offset++] = nx;
                faces[offset++] = ny;
                faces[offset++] = nz;
            }
            int position = cubeStart;
            while (position < positionCount && (positions[position] != x || positions[position + 1] != y
                    || positions[position + 2] != z)) {
                position += 3;
            }
            if (position == positionCount) {
                positions[positionCount++] = x;
                positions[positionCount++] = y;
                positions[positionCount++] = z;
            }
            corners[cornerCount++] = position;
            faces[offset++] = u;
            faces[offset++] = v;
            corner = (corner + 1) & 3;
        }

        Mesh end(List<BedrockCube> cubes) {
            if (corner != 0) return new Mesh(cubes, null, null, null);
            return new Mesh(cubes, Arrays.copyOf(faces, offset), Arrays.copyOf(positions, positionCount),
                    Arrays.copyOf(corners, cornerCount));
        }
    }
}
