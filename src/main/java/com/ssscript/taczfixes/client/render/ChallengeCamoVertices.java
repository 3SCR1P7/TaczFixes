package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.util.camo.DynamicCamo;
import net.minecraft.client.renderer.RenderType;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Project the assembled gun in its rest pose, before animation or camera transforms. */
public final class ChallengeCamoVertices extends VertexConsumerWrapper {
    // Entity batching may draw with a vanilla shader that treats the packed UV1 as overlay texels.
    // Keep projected vertices with their PbrType until the model has finished drawing.
    private static MultiBufferSource.BufferSource thirdPersonBuffers;

    public static boolean needsProjection(ItemDisplayContext context, ItemStack stack) {
        if (context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) return false;
        if (!StickerRenderer.get(stack).layers().isEmpty()) return true;
        DynamicCamo.Entry entry = DynamicCamo.appliedOn(stack);
        return entry != null && entry.projected() && PbrRenderer.enabled();
    }

    public static MultiBufferSource.BufferSource thirdPersonBuffers() {
        if (thirdPersonBuffers == null) {
            thirdPersonBuffers = MultiBufferSource.immediate(new BufferBuilder(65536));
        }
        return thirdPersonBuffers;
    }

    private final Matrix4f projection = new Matrix4f();
    private final Matrix4f inversePose = new Matrix4f();
    private static final PoseStack.Pose LOCAL_POSE = new PoseStack().last();
    private PoseStack.Pose animatedPose;
    private final Vector3f position = new Vector3f();
    private final Vector3f normal = new Vector3f();
    private boolean includeInOutline;
    private float faceNormalX, faceNormalY, faceNormalZ;
    private int projectedFace;

    private final FinishOrnaments ornaments;
    private final StarryMoon moon;
    private final FinishPlacement placement;

    public ChallengeCamoVertices(VertexConsumer parent, ItemDisplayContext context, RenderType type) {
        this(parent, context, PbrRenderer.finishUniforms(type));
    }

    private ChallengeCamoVertices(VertexConsumer parent, ItemDisplayContext context, PbrRenderer.CamoUniforms camo) {
        this(parent, FinishOrnaments.create(camo, context), camo);
    }

    ChallengeCamoVertices(VertexConsumer parent, FinishOrnaments ornaments, PbrRenderer.CamoUniforms camo) {
        super(parent);
        this.ornaments = ornaments;
        this.moon = camo.moon();
        this.placement = camo.placement();
    }

    public void drawOrnaments(MultiBufferSource source, RenderType type) {
        // A custom part can switch batches while drawing the weapon.
        if (ornaments != null) ornaments.draw(source.getBuffer(type));
    }

    static void sprite(VertexConsumer buffer, Vector3f center, Vector3f right, Vector3f up, float radius, int overlay) {
        sprite(buffer, center, right, up, radius, overlay, 0);
    }

    // Sprite colors are procedural. Vertex alpha carries the opening of this particular ornament.
    static void sprite(VertexConsumer buffer, Vector3f center, Vector3f right, Vector3f up, float radius, int overlay,
                       float retract) {
        for (int i = 0; i < 4; i++) {
            float u = i == 0 || i == 3 ? -1 : 1;
            float v = i < 2 ? -1 : 1;
            float x = center.x + radius * (right.x * u + up.x * v);
            float y = center.y + radius * (right.y * u + up.y * v);
            float z = center.z + radius * (right.z * u + up.z * v);
            buffer.vertex(x, y, z, 1, 1, 1, 1 - retract, u, v, overlay, 0x00F000F0, 0, 0, 1);
        }
    }

    static void legendVertex(VertexConsumer buffer, Vector3f point, float u, float v, int overlay,
                             float power, float along, float gate) {
        legendVertex(buffer, point, u, v, overlay, power, along, gate, 0, 0, 1);
    }

    static void legendVertex(VertexConsumer buffer, Vector3f point, float u, float v, int overlay,
                             float power, float along, float gate, float nx, float ny, float nz) {
        buffer.vertex(point.x, point.y, point.z, power, along, gate, 1, u, v, overlay, 0x00F000F0, nx, ny, nz);
    }

    static void ornamentVertex(VertexConsumer buffer, Vector3f position, float u, float v, int overlay) {
        buffer.vertex(position.x, position.y, position.z, 1, 1, 1, 1, u, v, overlay, 0x00F000F0, 0, 0, 1);
    }

    public PoseStack.Pose prepare(BedrockPart part, PoseStack.Pose pose) {
        animatedPose = null;
        projectedFace = 0;
        if (part.cubes.isEmpty() || !restPose(projection, part)) return pose;
        if (moon != null || ornaments != null) {
            pose.pose().invertAffine(inversePose);
            projection.mulAffine(inversePose, inversePose);
            if (!inversePose.isFinite()) return pose;
            if (moon != null) moon.sample(part, inversePose, placement);
            includeInOutline = ornaments != null && ornaments.samplePart(part, inversePose);
        }
        // Quantize the bind pose directly. Undoing an animated pose before packing
        // would move vertices between adjacent coordinate bins as the gun sways.
        animatedPose = pose;
        return LOCAL_POSE;
    }

    static boolean restPose(Matrix4f projection, BedrockPart part) {
        projection.translation(0, -16, 0);
        if (!appendRestPose(projection, part, 0)) return false;
        projection.scale(16);
        return projection.isFinite();
    }

    private static boolean appendRestPose(Matrix4f projection, BedrockPart part, int depth) {
        if (depth > 96) return false;
        if (part.getParent() != null && !appendRestPose(projection, part.getParent(), depth + 1)) return false;
        projection.translate(part.x, part.y, part.z)
                .rotateZYX(part.getInitRotZ(), part.getInitRotY(), part.getInitRotX());
        return true;
    }

    private static int coordinate(float pixels, int scale) {
        return Math.max(0, Math.min(4095, Math.round(pixels * scale) + 2048));
    }

    // Bits 8..11 identify the outward rest-space axis. Codes 1..6 are exact cube faces,
    // 7..12 orient the plane of an inclined face. Zero is reserved for non-gun vertices.
    private int faceCode(float nx, float ny, float nz) {
        if (projectedFace != 0 && nx == faceNormalX && ny == faceNormalY && nz == faceNormalZ) {
            return projectedFace;
        }
        faceNormalX = nx;
        faceNormalY = ny;
        faceNormalZ = nz;
        projection.transformDirection(nx, ny, nz, normal).normalize();
        int axis = normal.maxComponent();
        float component = normal.get(axis);
        int code = 1 + axis * 2 + (component < 0 ? 1 : 0);
        projectedFace = Math.abs(component) > 0.999999f ? code : code + 6;
        return projectedFace;
    }

    private long project(float x, float y, float z, int overlay, int light, float nx, float ny, float nz) {
        if (animatedPose == null) return pack(overlay, light);
        float side = projection.m00() * x + projection.m10() * y + projection.m20() * z + projection.m30();
        float height = projection.m01() * x + projection.m11() * y + projection.m21() * z + projection.m31();
        float length = projection.m02() * x + projection.m12() * y + projection.m22() * z + projection.m32();
        if (includeInOutline) ornaments.include(inversePose, side, height, length);
        // Model paint and stickers share the same XYZ and face. Leave the low overlay
        // nibbles and light bytes intact for vanilla lighting, glow and barrel heat.
        int face = faceCode(nx, ny, nz);
        int depth = coordinate(length, 24);
        int position = (overlay & 0x000F000F) | (coordinate(side, 64) << 4) | (coordinate(height, 32) << 20);
        int lighting = (light & 0x00FF00FF) | (face << 8) | ((depth & 15) << 12) | ((depth >>> 4) << 24);
        return pack(position, lighting);
    }

    private static long pack(int overlay, int light) {
        return ((long) light << 32) | (overlay & 0xFFFFFFFFL);
    }

    @Override
    public void vertex(float x, float y, float z, float red, float green, float blue, float alpha,
                       float u, float v, int overlay, int light, float nx, float ny, float nz) {
        long projected = project(x, y, z, overlay, light, nx, ny, nz);
        if (animatedPose != null) {
            animatedPose.pose().transformPosition(x, y, z, position);
            animatedPose.normal().transform(nx, ny, nz, normal);
            parent.vertex(position.x, position.y, position.z, red, green, blue, alpha, u, v,
                    (int) projected, (int) (projected >>> 32), normal.x, normal.y, normal.z);
            return;
        }
        parent.vertex(x, y, z, red, green, blue, alpha, u, v, (int) projected, (int) (projected >>> 32), nx, ny, nz);
    }
}
