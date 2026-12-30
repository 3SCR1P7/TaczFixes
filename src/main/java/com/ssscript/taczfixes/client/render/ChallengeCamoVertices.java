package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.util.camo.DynamicCamo;
import com.ssscript.taczfixes.common.util.GunStickers;
import net.minecraft.client.renderer.RenderType;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Matrix3f;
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
    private boolean valid;
    private boolean includeInOutline;

    private final FinishOrnaments ornaments;
    private final GunStickers stickers;
    private final float skewZ, skewY;
    private final Vector3f faceNormal = new Vector3f();
    private final Matrix3f restNormals = new Matrix3f();
    private final Matrix3f inverseNormals = new Matrix3f();

    public ChallengeCamoVertices(VertexConsumer parent, ItemDisplayContext context, RenderType type) {
        this(parent, context, PbrRenderer.finishUniforms(type));
    }

    private ChallengeCamoVertices(VertexConsumer parent, ItemDisplayContext context, PbrRenderer.CamoUniforms camo) {
        this(parent, FinishOrnaments.create(camo, context), camo);
    }

    ChallengeCamoVertices(VertexConsumer parent, FinishOrnaments ornaments, PbrRenderer.CamoUniforms camo) {
        super(parent);
        this.ornaments = ornaments;
        this.stickers = camo.stickers();
        boolean centered = camo.placement() != FinishPlacement.NONE;
        this.skewZ = centered ? FinishPlacement.SKEW_Z : 0.36f;
        this.skewY = centered ? FinishPlacement.SKEW_Y : 0.68f;
    }

    public boolean hasStickers() {
        return !stickers.layers().isEmpty();
    }

    public void drawOrnaments(MultiBufferSource source, RenderType type) {
        // A custom part can switch batches while drawing the weapon.
        if (ornaments != null) ornaments.draw(source.getBuffer(type));
    }

    static void sprite(VertexConsumer buffer, Vector3f center, Vector3f right, Vector3f up, float radius, int overlay) {
        for (int i = 0; i < 4; i++) {
            float u = i == 0 || i == 3 ? -1 : 1;
            float v = i < 2 ? -1 : 1;
            float x = center.x + radius * (right.x * u + up.x * v);
            float y = center.y + radius * (right.y * u + up.y * v);
            float z = center.z + radius * (right.z * u + up.z * v);
            buffer.vertex(x, y, z, 1, 1, 1, 1, u, v, overlay, 0x00F000F0, 0, 0, 1);
        }
    }

    static void ornamentVertex(VertexConsumer buffer, Vector3f position, float u, float v, int overlay) {
        buffer.vertex(position.x, position.y, position.z, 1, 1, 1, 1, u, v, overlay, 0x00F000F0, 0, 0, 1);
    }

    public void prepare(BedrockPart part, PoseStack.Pose pose) {
        valid = false;
        if (part.cubes.isEmpty()) return;
        // Bedrock cube vertices arrive in blocks, while pivots are in model pixels.
        pose.pose().invertAffine(inversePose);
        if (!restPose(projection, part)) return;
        includeInOutline = ornaments != null && FinishGeometry.canAnchor(part);
        if (hasStickers()) {
            // Normals have their own inverse-transpose path under non-uniform scale.
            // Undo exactly the matrix that BedrockCube applied before the vertex reached us.
            pose.normal().invert(inverseNormals);
            restNormals.set(projection).mul(inverseNormals);
        }
        projection.mulAffine(inversePose);
        valid = projection.isFinite();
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

    // UV1 uses only the low nibble of each short for Minecraft's 16x16 overlay.
    // Zero in the upper bits is reserved for unprojected geometry (e.g. optics).
    private static int encode(float pixels) {
        return Math.max(1, Math.min(4095, Math.round(pixels * 24) + 2048));
    }

    private static int coordinate(float pixels, int scale) {
        return Math.max(0, Math.min(4095, Math.round(pixels * scale) + 2048));
    }

    // Bits 8..11 identify the outward rest-space axis. Codes 1..6 are exact cube faces,
    // 7..12 orient the plane of an inclined face. Zero is reserved for non-gun vertices.
    private int faceCode(float nx, float ny, float nz) {
        restNormals.transform(faceNormal.set(nx, ny, nz)).normalize();
        int axis = faceNormal.maxComponent();
        float component = faceNormal.get(axis);
        int code = 1 + axis * 2 + (component < 0 ? 1 : 0);
        return Math.abs(component) > 0.999999f ? code : code + 6;
    }

    private long project(float x, float y, float z, int overlay, int light, float nx, float ny, float nz) {
        if (!valid) return pack(overlay, light);
        float side = projection.m00() * x + projection.m10() * y + projection.m20() * z + projection.m30();
        float height = projection.m01() * x + projection.m11() * y + projection.m21() * z + projection.m31();
        float length = projection.m02() * x + projection.m12() * y + projection.m22() * z + projection.m32();
        if (includeInOutline) ornaments.include(projection, side, height, length);
        if (hasStickers()) {
            // All faces share one position encoding, including the back. Reject opposite
            // faces per sticker in the shader, after the actual fold angle is known.
            int face = faceCode(nx, ny, nz);
            int depth = coordinate(length, 24);
            int position = (overlay & 0x000F000F) | (coordinate(side, 64) << 4) | (coordinate(height, 32) << 20);
            int lighting = (light & 0x00FF00FF) | (face << 8) | ((depth & 15) << 12) | ((depth >>> 4) << 24);
            return pack(position, lighting);
        }
        // A slight oblique projection carries the pattern across top and end faces as well.
        int u = encode(length + side * skewZ);
        int v = encode(height + side * skewY);
        return pack((overlay & 0x000F000F) | (u << 4) | (v << 20), light);
    }

    private static long pack(int overlay, int light) {
        return ((long) light << 32) | (overlay & 0xFFFFFFFFL);
    }

    @Override
    public void vertex(float x, float y, float z, float red, float green, float blue, float alpha,
                       float u, float v, int overlay, int light, float nx, float ny, float nz) {
        long projected = project(x, y, z, overlay, light, nx, ny, nz);
        parent.vertex(x, y, z, red, green, blue, alpha, u, v, (int) projected, (int) (projected >>> 32), nx, ny, nz);
    }
}
