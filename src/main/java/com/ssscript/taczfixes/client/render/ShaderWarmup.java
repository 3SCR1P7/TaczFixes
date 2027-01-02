package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.ProgramManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.client.mixin.shader.ShaderSamplerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Exercise the actual linked programs once, using a small offscreen draw while in the menu. */
public final class ShaderWarmup {
    private static final int SIZE = 32;
    // Minecraft's GlStateManager keeps exactly twelve texture-unit cache entries.
    private static final int MAX_TEXTURE_UNITS = 12;
    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final ArrayDeque<ShaderInstance> PENDING = new ArrayDeque<>();
    private static final Map<VertexFormat, VertexBuffer> QUADS = new HashMap<>();
    private static TextureTarget target;
    private static int sampleTexture;
    private static int additionalColor;
    private static int emissionDepth;

    private ShaderWarmup() {}

    static Consumer<ShaderInstance> afterLoad(Consumer<ShaderInstance> loaded) {
        return shader -> {
            loaded.accept(shader);
            PENDING.addLast(shader);
        };
    }

    static void prioritize(ShaderInstance shader) {
        PENDING.remove(shader);
        PENDING.addFirst(shader);
    }

    public static void reset() {
        PENDING.clear();
        release();
    }

    public static void prewarmMenuFrame() {
        if (PENDING.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.getOverlay() instanceof net.minecraft.client.gui.screens.LoadingOverlay)
                && (minecraft.level != null || minecraft.getOverlay() != null || minecraft.screen == null)) return;

        ShaderInstance shader = PENDING.removeFirst();
        long start = System.nanoTime();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            warm(shader, stack);
            long millis = (System.nanoTime() - start) / 1_000_000;
            if (millis >= 100) TaczFixesMod.LOGGER.info("Prewarmed shader {} in {} ms", shader.getName(), millis);
        } catch (RuntimeException exception) {
            TaczFixesMod.LOGGER.warn("Could not prewarm shader {}", shader.getName(), exception);
        } finally {
            if (PENDING.isEmpty()) release();
        }
    }

    private static void warm(ShaderInstance shader, MemoryStack stack) {
        boolean gun = PbrRenderer.isGunShader(shader);
        var access = (ShaderSamplerAccessor) shader;
        var samplers = access.taczfixes$samplerMap();
        var originalSamplers = new HashMap<>(samplers);
        var names = access.taczfixes$samplerNames();
        if (names.size() > MAX_TEXTURE_UNITS) {
            TaczFixesMod.LOGGER.warn("Skipping shader warmup for {}: {} samplers exceed Minecraft's {} texture units",
                    shader.getName(), names.size(), MAX_TEXTURE_UNITS);
            return;
        }
        var bindings = stack.mallocInt(names.size());
        var viewport = stack.mallocInt(4);
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int array = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunc = gun ? GL11.glGetInteger(GL11.GL_DEPTH_FUNC) : 0;
        boolean blendDepth = gun && GL30.glIsEnabledi(GL11.GL_BLEND, 2);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        var colorMask = stack.malloc(4);
        GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, colorMask);
        // The first texture unit is also used to allocate the offscreen targets.
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        int texture0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        for (int i = 0; i < names.size(); i++) {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0 + i);
            bindings.put(i, GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D));
        }
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        PbrBlendCache.save();
        try {
            prepareTarget();
            target.bindWrite(true);
            RenderSystem.disableBlend();
            RenderSystem.disableCull();
            RenderSystem.disableScissor();
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            RenderSystem.colorMask(true, true, true, true);
            if (gun) {
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(GL11.GL_LEQUAL);
                RenderSystem.depthMask(true);
                GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            } else {
                RenderSystem.disableDepthTest();
                RenderSystem.depthMask(false);
            }
            int attachments = gun ? 3 : shader == PbrRenderer.sceneCaptureShader ? 2 : 1;
            var outputs = stack.mallocInt(attachments);
            for (int i = 0; i < attachments; i++) outputs.put(i, GL30.GL_COLOR_ATTACHMENT0 + i);
            GL20.glDrawBuffers(outputs);
            VertexBuffer quad = QUADS.computeIfAbsent(shader.getVertexFormat(), ShaderWarmup::makeQuad);
            quad.bind();
            for (String name : names) shader.setSampler(name, sampleTexture);
            // Use the shader's loaded uniforms, plus the transforms needed to reach rasterization.
            shader.safeGetUniform("ModelViewMat").set(IDENTITY);
            shader.safeGetUniform("ProjMat").set(IDENTITY);
            try {
                shader.apply();
                // Match PbrBloom's unblended packed depth after ShaderInstance applies its blend mode.
                // Drivers can compile a separate executable on the first depth-tested draw.
                if (gun) {
                    RenderSystem.enableBlend();
                    GL30.glDisablei(GL11.GL_BLEND, 2);
                    quad.draw();
                    GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
                }
                quad.draw();
            } finally {
                shader.clear();
            }
        } finally {
            samplers.clear();
            samplers.putAll(originalSamplers);
            VertexBuffer.unbind();
            GlStateManager._glBindVertexArray(vao);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, array);
            ProgramManager.glUseProgram(program);
            for (int i = 0; i < names.size(); i++) {
                GlStateManager._activeTexture(GL13.GL_TEXTURE0 + i);
                GlStateManager._bindTexture(bindings.get(i));
            }
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GlStateManager._bindTexture(texture0);
            int restoredActiveTexture = activeTexture >= GL13.GL_TEXTURE0
                    && activeTexture < GL13.GL_TEXTURE0 + MAX_TEXTURE_UNITS ? activeTexture : GL13.GL_TEXTURE0;
            GlStateManager._activeTexture(restoredActiveTexture);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            RenderSystem.viewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
            RenderSystem.colorMask(colorMask.get(0) != 0, colorMask.get(1) != 0,
                    colorMask.get(2) != 0, colorMask.get(3) != 0);
            RenderSystem.depthMask(depthMask);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            RenderSystem.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            if (gun) {
                RenderSystem.depthFunc(depthFunc);
                if (blendDepth) GL30.glEnablei(GL11.GL_BLEND, 2); else GL30.glDisablei(GL11.GL_BLEND, 2);
            }
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
            if (stencil) GL11.glEnable(GL11.GL_STENCIL_TEST);
            PbrBlendCache.restore();
        }
    }

    private static void prepareTarget() {
        if (target != null) return;
        target = new TextureTarget(SIZE, SIZE, true, Minecraft.ON_OSX);
        target.bindWrite(false);
        additionalColor = attach(GL30.GL_COLOR_ATTACHMENT1, GL11.GL_RGBA8);
        emissionDepth = attach(GL30.GL_COLOR_ATTACHMENT2, GL11.GL_RGBA8);
        sampleTexture = GlStateManager._genTexture();
        GlStateManager._bindTexture(sampleTexture);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var pixels = stack.mallocInt(SIZE * SIZE);
            for (int i = 0; i < pixels.capacity(); i++) pixels.put(i, -1);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, SIZE, SIZE, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        }
        nearest();
    }

    private static int attach(int attachment, int format) {
        int texture = GlStateManager._genTexture();
        GlStateManager._bindTexture(texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, format, SIZE, SIZE, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer) null);
        nearest();
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, texture, 0);
        return texture;
    }

    private static void nearest() {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
    }

    private static VertexBuffer makeQuad(VertexFormat format) {
        try (ByteBufferBuilder storage = new ByteBufferBuilder(256)) {
            BufferBuilder builder = new BufferBuilder(storage, VertexFormat.Mode.QUADS, format);
            for (int i = 0; i < 4; i++) {
                float u = i == 0 || i == 3 ? 0 : 1;
                float v = i < 2 ? 0 : 1;
                var vertex = builder.addVertex(u * 2 - 1, v * 2 - 1, 0);
                if (format == DefaultVertexFormat.PARTICLE) {
                    vertex.setUv(u, v).setColor(255, 255, 255, 255).setLight(LightTexture.FULL_BRIGHT);
                } else if (format == DefaultVertexFormat.NEW_ENTITY) {
                    vertex.setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
                } else if (format == DefaultVertexFormat.POSITION_TEX) {
                    vertex.setUv(u, v);
                }
            }
            VertexBuffer mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
            mesh.bind();
            mesh.upload(builder.buildOrThrow());
            return mesh;
        }
    }

    private static void release() {
        for (VertexBuffer quad : QUADS.values()) quad.close();
        QUADS.clear();
        if (target == null) return;
        // RenderTarget.destroyBuffers binds framebuffer zero; the caller may have its own target.
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        target.destroyBuffers();
        target = null;
        GlStateManager._deleteTexture(sampleTexture);
        GlStateManager._deleteTexture(additionalColor);
        GlStateManager._deleteTexture(emissionDepth);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        GlStateManager._bindTexture(texture);
    }
}
