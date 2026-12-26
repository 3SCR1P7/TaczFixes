package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.util.camo.DynamicCamo;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Matrix4f;

/** Project the assembled gun in its rest pose, before animation or camera transforms. */
public final class ChallengeCamoVertices extends VertexConsumerWrapper {
    // Entity batching may draw with a vanilla shader that treats the packed UV1 as overlay texels.
    // Keep projected vertices with their PbrType until the model has finished drawing.
    private static MultiBufferSource.BufferSource thirdPersonBuffers;

    public static boolean needsProjection(ItemDisplayContext context, ItemStack stack) {
        if (context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) return false;
        DynamicCamo.Entry entry = DynamicCamo.appliedOn(stack);
        return entry != null && entry.id().toString().startsWith(GunArchive.REWARD_PREFIX) && PbrRenderer.enabled();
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

    public ChallengeCamoVertices(VertexConsumer parent) {
        super(parent);
    }

    public void prepare(BedrockPart part, PoseStack.Pose pose) {
        valid = false;
        if (part.cubes.isEmpty()) return;
        // Bedrock cube vertices arrive in blocks, while pivots are in model pixels.
        pose.pose().invertAffine(inversePose);
        projection.translation(0, -16, 0);
        if (!appendRestPose(part, 0)) return;
        projection.scale(16).mulAffine(inversePose);
        valid = projection.isFinite();
    }

    private boolean appendRestPose(BedrockPart part, int depth) {
        if (depth > 96) return false;
        if (part.getParent() != null && !appendRestPose(part.getParent(), depth + 1)) return false;
        projection.translate(part.x, part.y, part.z)
                .rotateZYX(part.getInitRotZ(), part.getInitRotY(), part.getInitRotX());
        return true;
    }

    // UV1 uses only the low nibble of each short for Minecraft's 16x16 overlay.
    // Zero in the upper bits is reserved for unprojected geometry (e.g. optics).
    private static int encode(float pixels) {
        return Math.max(1, Math.min(4095, Math.round(pixels * 24) + 2048));
    }

    private int project(float x, float y, float z, int overlay) {
        if (!valid) return overlay;
        float side = projection.m00() * x + projection.m10() * y + projection.m20() * z + projection.m30();
        float height = projection.m01() * x + projection.m11() * y + projection.m21() * z + projection.m31();
        float length = projection.m02() * x + projection.m12() * y + projection.m22() * z + projection.m32();
        // A slight oblique projection carries the pattern across top and end faces as well.
        int u = encode(length + side * 0.36f);
        int v = encode(height + side * 0.68f);
        return (overlay & 0x000F000F) | (u << 4) | (v << 20);
    }

    @Override
    public void vertex(float x, float y, float z, float red, float green, float blue, float alpha,
                       float u, float v, int overlay, int light, float nx, float ny, float nz) {
        parent.vertex(x, y, z, red, green, blue, alpha, u, v, project(x, y, z, overlay), light, nx, ny, nz);
    }
}
