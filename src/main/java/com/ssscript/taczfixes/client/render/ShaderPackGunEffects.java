package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ssscript.taczfixes.client.util.GunRecolorManager;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.GunCosmetics;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.ssscript.taczfixes.client.util.IrisShaderCompat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Capture animated poses only. The shader pack owns the actual gun draw and all its G-buffer attachments. */
public final class ShaderPackGunEffects {
    private static final List<Part> parts = new ArrayList<>();
    private static final List<Batch> batches = new ArrayList<>();
    private static int partCount;
    private static int batchCount;
    private static boolean collecting;
    private static boolean captureBloom;
    private static boolean hasHeat;
    private static ItemStack owner;
    private static ItemStack item;
    private static ResourceLocation texture;
    private static int style;
    private static VertexBuffer mesh;
    private static ByteBufferBuilder storage;

    private ShaderPackGunEffects() {}

    static void beginFrame(boolean enabled, boolean bloom) {
        reset();
        collecting = enabled;
        captureBloom = bloom;
        hasHeat = false;
    }

    static boolean collectingHeat() {
        return collecting && !IrisShaderCompat.isShadowPass();
    }

    static boolean hasHeat() {
        return hasHeat;
    }

    private static void reset() {
        collecting = false;
        owner = item = null;
        texture = null;
        for (int i = 0; i < partCount; i++) parts.get(i).model = null;
        partCount = batchCount = 0;
    }

    public static void capture(BedrockPart model, PoseStack pose, ItemDisplayContext context,
                               float red, float green, float blue, float alpha) {
        if (!collecting || model.cubes.isEmpty() || alpha < 0.1f || context == ItemDisplayContext.GUI
                || !PbrRenderer.canCaptureGunPart()) return;
        ItemStack gun = GunRecolorManager.currentGun();
        if (gun.isEmpty() || IrisShaderCompat.isShadowPass()) return;
        int heat = GunBarrelHeat.packedLight(model, 0);
        if (!captureBloom && heat == 0) return;
        if (gun != owner) {
            owner = gun;
            style = captureBloom ? GunEffectPalette.idFor(GunCosmetics.get(gun)) : 0;
            item = null;
        }
        boolean illuminated = false;
        for (BedrockPart node = model; node != null; node = node.getParent()) {
            if (node.illuminated) {
                illuminated = true;
                break;
            }
        }
        if (style == 0 && !illuminated && heat == 0) return;
        ItemStack current = GunRecolorManager.currentRenderItem();
        if (current == null || current.isEmpty()) current = gun;
        if (current != item) {
            item = current;
            texture = GunRecolorManager.originalTexture(item);
        }
        if (texture == null) return;

        Matrix4f view = RenderSystem.getModelViewMatrix();
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        Batch batch = batchCount == 0 ? null : batches.get(batchCount - 1);
        if (batch == null || batch.style != style || !texture.equals(batch.texture)
                || !batch.view.equals(view) || !batch.projection.equals(projection)) {
            if (batchCount == batches.size()) batches.add(new Batch());
            batch = batches.get(batchCount++);
            batch.texture = texture;
            batch.style = style;
            batch.view.set(view);
            batch.projection.set(projection);
        }
        if (partCount == parts.size()) parts.add(new Part());
        Part part = parts.get(partCount++);
        part.model = model;
        part.pose.pose().set(pose.last().pose());
        part.pose.normal().set(pose.last().normal());
        part.light = heat | (illuminated ? 1 : 0);
        hasHeat |= heat != 0;
        part.red = red;
        part.green = green;
        part.blue = blue;
        part.alpha = alpha;
        batch.end = partCount;
    }

    static boolean finishCapture() {
        collecting = false;
        return batchCount > 0;
    }

    /** Called after Iris finalizes the level, while the depth of both the world and the hands is still available. */
    static void draw(int sceneDepth) {
        var shader = PbrRenderer.effectMaskShader;
        if (mesh == null) mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        if (storage == null) storage = new ByteBufferBuilder(65536);
        int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        try {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.setShader(() -> shader);
            shader.setSampler("SceneDepth", sceneDepth);
            shader.safeGetUniform("EmissionStrength").set(Config.PBR_EMISSION.get().floatValue());
            int first = 0;
            for (int i = 0; i < batchCount; i++) {
                Batch batch = batches.get(i);
                var buffer = new BufferBuilder(storage, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
                for (; first < batch.end; first++) parts.get(first).emit(buffer);
                var data = buffer.build();
                if (data == null) continue;
                RenderSystem.setShaderTexture(0, batch.texture);
                shader.safeGetUniform("CosmeticId").set(batch.style);
                mesh.bind();
                mesh.upload(data);
                mesh.drawWithShader(batch.view, batch.projection, shader);
            }
        } finally {
            VertexBuffer.unbind();
            RenderSystem.depthFunc(depthFunc);
            reset();
        }
    }

    static void release() {
        reset();
        batches.clear();
        parts.clear();
        if (mesh != null) mesh.close();
        mesh = null;
        if (storage != null) storage.close();
        storage = null;
    }

    private static final class Batch {
        final Matrix4f view = new Matrix4f();
        final Matrix4f projection = new Matrix4f();
        ResourceLocation texture;
        int style, end;
    }

    private static final class Part {
        final PoseStack.Pose pose = new PoseStack().last();
        BedrockPart model;
        int light;
        float red, green, blue, alpha;

        void emit(BufferBuilder target) {
            for (var cube : model.cubes) {
                cube.compile(pose, target, light, 0, red, green, blue, alpha);
            }
        }
    }
}
