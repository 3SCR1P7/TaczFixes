package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ssscript.taczfixes.client.util.GunRecolorManager;
import com.ssscript.taczfixes.common.util.GunCosmetics;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.model.functional.BeamRenderer;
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
    private static final List<Beam> beams = new ArrayList<>();
    private static int beamCount;
    private static int partCount;
    private static int batchCount;
    private static boolean collecting;
    private static boolean captureBloom;
    private static boolean hasEmission;
    private static boolean captureSsr;
    private static PbrRenderer.PackSurface surface;
    private static Batch lastReceiver;
    private static ItemDisplayContext display;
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
        captureSsr = PbrRenderer.ssrEnabled();
        hasEmission = false;
    }

    static boolean isCollecting() {
        return collecting && !IrisShaderCompat.isShadowPass();
    }

    static boolean capturesBloom() {
        return captureBloom && isCollecting() && PbrRenderer.canCaptureGunPart();
    }

    static VertexConsumer captureBeam() {
        if (beamCount == beams.size()) beams.add(new Beam());
        Beam beam = beams.get(beamCount++);
        beam.view.set(RenderSystem.getModelViewMatrix());
        beam.projection.set(RenderSystem.getProjectionMatrix());
        hasEmission = true;
        beam.vertices = new BufferBuilder(beam.storage, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        return new BeamEntityVertexConsumer(beam.vertices);
    }

    static boolean hasEmission() {
        return hasEmission;
    }

    private static void reset() {
        collecting = false;
        owner = item = null;
        texture = null;
        surface = null;
        lastReceiver = null;
        display = null;
        for (int i = 0; i < partCount; i++) parts.get(i).model = null;
        for (int i = 0; i < beamCount; i++) beams.get(i).reset();
        partCount = batchCount = beamCount = 0;
    }

    public static void capture(BedrockPart model, PoseStack pose, ItemDisplayContext context,
                               int light, float red, float green, float blue, float alpha) {
        if (!collecting || model.cubes.isEmpty() || alpha < 0.1f || context == ItemDisplayContext.GUI
                || !PbrRenderer.canCaptureGunPart()) return;
        ItemStack gun = GunRecolorManager.currentGun();
        if (gun.isEmpty() || IrisShaderCompat.isShadowPass()) return;
        int heat = GunBarrelHeat.packedLight(model, 0);
        if (gun != owner) {
            owner = gun;
            lastReceiver = null;
            style = GunEffectPalette.idFor(GunCosmetics.get(gun));
            item = null;
        }
        boolean illuminated = false;
        for (BedrockPart node = model; node != null; node = node.getParent()) {
            if (node.illuminated) {
                illuminated = true;
                break;
            }
        }
        ItemStack current = GunRecolorManager.currentRenderItem();
        if (current == null || current.isEmpty()) current = gun;
        if (current != item || context != display) {
            item = current;
            display = context;
            ResourceLocation base = GunRecolorManager.originalTexture(item);
            texture = base;
            if (base != null) {
                ResourceLocation dyed = GunRecolorManager.recolored(base);
                if (dyed != null) texture = dyed;
                surface = PbrRenderer.packSurface(base, context);
            }
        }
        if (texture == null) return;
        boolean glowing = illuminated || heat != 0 || surface.emitsLight() || style != 0;
        if (!surface.lighting().pbr && !(captureSsr && context.firstPerson()) && !surface.camo().visible()
                && heat == 0 && style == 0 && !(captureBloom && glowing)) return;
        hasEmission |= glowing;

        Matrix4f view = RenderSystem.getModelViewMatrix();
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        Batch batch = batchCount == 0 ? null : batches.get(batchCount - 1);
        if (batch == null || batch.surface != surface || batch.style != style || !texture.equals(batch.texture)
                || !batch.view.equals(view) || !batch.projection.equals(projection)) {
            if (batchCount == batches.size()) batches.add(new Batch());
            batch = batches.get(batchCount++);
            batch.texture = texture;
            batch.surface = surface;
            // Attachment parts have a different rest frame. Use the same unprojected fallback as direct draws.
            batch.project = surface.camo().projected() && item == gun;
            batch.style = style;
            batch.view.set(view);
            batch.projection.set(projection);
            batch.ornaments = null;
            batch.drawOrnaments = false;
            if (batch.project) {
                batch.context = context;
                var motion = surface.camo().motion();
                boolean orbital = motion != null && motion.finish() != null && motion.finish().legendary();
                // Attachments can split the same receiver across multiple material batches.
                if (orbital && lastReceiver != null && lastReceiver.context == context
                        && lastReceiver.view.equals(view) && lastReceiver.projection.equals(projection)) {
                    batch.ornaments = lastReceiver.ornaments;
                    lastReceiver.drawOrnaments = false;
                } else {
                    batch.ornaments = FinishOrnaments.create(surface.camo(), context);
                }
                batch.drawOrnaments = batch.ornaments != null;
                lastReceiver = orbital && batch.drawOrnaments ? batch : null;
            }
        }
        if (partCount == parts.size()) parts.add(new Part());
        Part part = parts.get(partCount++);
        part.model = model;
        part.pose.pose().set(pose.last().pose());
        part.pose.normal().set(pose.last().normal());
        part.light = (light & 0x00F000F0) | heat | (illuminated ? 1 : 0);
        part.red = red;
        part.green = green;
        part.blue = blue;
        part.alpha = alpha;
        batch.end = partCount;
    }

    static boolean finishCapture() {
        collecting = false;
        return batchCount > 0 || beamCount > 0;
    }

    /** Called after Iris finalizes the level, while the depth of both the world and the hands is still available. */
    static void draw(RenderTarget main) {
        if (mesh == null) mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        if (storage == null) storage = new ByteBufferBuilder(65536);
        int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        PbrRenderer.beginPackSurface(main);
        try {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            int first = 0;
            for (int i = 0; i < batchCount; i++) {
                Batch batch = batches.get(i);
                var buffer = new BufferBuilder(storage, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
                ChallengeCamoVertices projected = batch.project ? new ChallengeCamoVertices(buffer, batch.ornaments, batch.surface.camo()) : null;
                for (; first < batch.end; first++) {
                    Part part = parts.get(first);
                    PoseStack.Pose pose = projected == null ? part.pose : projected.prepare(part.model, part.pose);
                    part.emit(pose, projected == null ? buffer : projected);
                }
                if (batch.drawOrnaments) batch.ornaments.draw(buffer, batch.view, batch.projection);
                var data = buffer.build();
                if (data == null) continue;
                RenderSystem.setShaderTexture(0, batch.texture);
                batch.surface.bind(batch.style);
                mesh.bind();
                mesh.upload(data);
                mesh.drawWithShader(batch.view, batch.projection, PbrRenderer.currentGunShader());
            }
            if (beamCount > 0) {
                PbrRenderer.bindPackBeam();
                RenderSystem.setShaderTexture(0, BeamRenderer.LASER_BEAM_TEXTURE);
                for (int i = 0; i < beamCount; i++) {
                    Beam beam = beams.get(i);
                    var data = beam.vertices.build();
                    if (data == null) continue;
                    mesh.bind();
                    mesh.upload(data);
                    mesh.drawWithShader(beam.view, beam.projection, PbrRenderer.currentGunShader());
                }
            }
        } finally {
            PbrRenderer.endPackSurface();
            VertexBuffer.unbind();
            RenderSystem.depthFunc(depthFunc);
            reset();
        }
    }

    static void release() {
        reset();
        for (Beam beam : beams) beam.storage.close();
        beams.clear();
        batches.clear();
        parts.clear();
        if (mesh != null) mesh.close();
        mesh = null;
        if (storage != null) storage.close();
        storage = null;
    }

    private static final class Beam {
        final Matrix4f view = new Matrix4f();
        final Matrix4f projection = new Matrix4f();
        final ByteBufferBuilder storage = new ByteBufferBuilder(1024);
        BufferBuilder vertices;

        void reset() {
            vertices = null;
            storage.clear();
        }
    }

    private static final class Batch {
        final Matrix4f view = new Matrix4f();
        final Matrix4f projection = new Matrix4f();
        ResourceLocation texture;
        PbrRenderer.PackSurface surface;
        FinishOrnaments ornaments;
        ItemDisplayContext context;
        boolean drawOrnaments;
        boolean project;
        int style, end;
    }

    private static final class Part {
        final PoseStack.Pose pose = new PoseStack().last();
        BedrockPart model;
        int light;
        float red, green, blue, alpha;

        void emit(PoseStack.Pose pose, VertexConsumer target) {
            for (var cube : model.cubes) {
                cube.compile(pose, target, light, 0, red, green, blue, alpha);
            }
        }
    }
}
