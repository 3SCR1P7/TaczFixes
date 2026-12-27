package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.ssscript.taczfixes.client.mixin.shader.PbrCompositeAccessor;
import com.ssscript.taczfixes.client.mixin.shader.PbrStateAccessor;
import com.ssscript.taczfixes.client.mixin.shader.PbrTextureAccessor;
import com.ssscript.taczfixes.client.util.GunTransparency;
import com.ssscript.taczfixes.common.config.Config;
import com.tacz.guns.compat.ar.ARCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/** A gun and its attachments share one opacity mask. Only translucent batches are retained. */
public final class GunOpacity {
    private static final List<Batch> pool = new ArrayList<>();
    private static final float[] CLEAR = new float[4];
    private static final int[] OUTPUTS = {GL30.GL_COLOR_ATTACHMENT3, GL30.GL_COLOR_ATTACHMENT1,
            GL30.GL_COLOR_ATTACHMENT2};
    private static int nesting, count, mask, color, width, height;
    private static boolean forcedVanilla, collecting;
    private static int pass;
    static ShaderInstance composite;

    private GunOpacity() {}

    private static final class Batch {
        final VertexBuffer mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        final Matrix4f view = new Matrix4f();
        final Matrix4f projection = new Matrix4f();
        final float[] tint = new float[4];
        PbrRenderer.PbrType type;
        boolean emission;
    }

    public static void begin(RenderType type) {
        if (++nesting != 1) return;
        collecting = Config.GUN_TRANSLUCENT_RENDER.get() && composite != null && PbrRenderer.shader != null
                && !PbrRenderer.shaderPackActive();
        if (collecting && translucent(type)) useImmediateBuffers();
    }

    private static boolean translucent(RenderType type) {
        if (!(type instanceof PbrCompositeAccessor compositeType)) return false;
        var state = (PbrStateAccessor) (Object) compositeType.taczfixes$pbrState();
        var texture = ((PbrTextureAccessor) state.taczfixes$pbrTexture()).taczfixes$pbrTextureLocation();
        return texture.isPresent() && GunTransparency.needsTranslucent(texture.get());
    }

    private static void useImmediateBuffers() {
        if (!forcedVanilla && ARCompat.shouldAccelerate()) {
            ARCompat.disableAcceleration();
            forcedVanilla = true;
        }
    }

    public static RenderType resolve(RenderType type, ItemDisplayContext context) {
        if (!collecting || !PbrRenderer.canCaptureGunPart() || PbrBloom.isCapturingReticle()
                || !translucent(type)) return PbrRenderer.resolve(type, context);
        useImmediateBuffers();
        return PbrRenderer.opacityType(type, context);
    }

    static VertexBuffer retain(PbrRenderer.PbrType type, boolean emission) {
        if (!collecting || PbrRenderer.isEmissionReplay() || PbrBloom.isCapturingReticle()) return null;
        if (count == pool.size()) pool.add(new Batch());
        Batch batch = pool.get(count++);
        batch.view.set(RenderSystem.getModelViewMatrix());
        batch.projection.set(RenderSystem.getProjectionMatrix());
        System.arraycopy(RenderSystem.getShaderColor(), 0, batch.tint, 0, 4);
        batch.type = type;
        batch.emission = emission;
        return batch.mesh;
    }

    // TaCZ clears the optic stencil before returning from the non-accelerated path.
    public static void flush() {
        if (nesting != 1 || count == 0) return;
        try {
            finish();
        } finally {
            for (int i = 0; i < count; ++i) pool.get(i).type = null;
            count = 0;
        }
    }

    public static void end() {
        if (nesting == 0) return;
        if (nesting > 1) {
            nesting--;
            return;
        }
        collecting = false;
        try {
            flush();
        } finally {
            nesting = 0;
            if (forcedVanilla) {
                forcedVanilla = false;
                ARCompat.resetAcceleration();
            }
        }
    }

    // ShaderInstance.apply installs the program's blend state immediately before the draw.
    static void applyBlend() {
        if (pass == 2) {
            RenderSystem.enableBlend();
            RenderSystem.blendEquation(GL14.GL_MAX);
        } else if (pass == 3) {
            RenderSystem.disableBlend();
        }
    }

    private static void finish() {
        var main = Minecraft.getInstance().getMainRenderTarget();
        int previous = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        ShaderInstance shader = RenderSystem.getShader();
        int[] textures = new int[8];
        for (int i = 0; i < textures.length; i++) textures[i] = RenderSystem.getShaderTexture(i);
        float[] tint = RenderSystem.getShaderColor().clone();
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcA = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA), dstA = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        PbrBlendCache.save();
        try {
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.frameBufferId);
            ensureTextures(main.width, main.height);
            // Keep TaCZ's depth and optic stencil tests for the same pixels as the opaque pass.
            attach(mask);
            pass = 2;
            drawBatches();
            RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
            attach(color);
            pass = 3;
            PbrRenderer.shader.setSampler("GunOpacityMask", mask);
            drawBatches();
            pass = 0;
            detach();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderTexture(0, color);
            PbrRenderer.drawOpacityLayer(composite);
        } finally {
            pass = 0;
            detach();
            VertexBuffer.unbind();
            PbrRenderer.shader.safeGetUniform("OpacityPass").set(0);
            PbrRenderer.shader.safeGetUniform("PlainLighting").set(0);
            PbrRenderer.shader.setSampler("GunOpacityMask", 0);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previous);
            for (int i = 0; i < textures.length; i++) RenderSystem.setShaderTexture(i, textures[i]);
            RenderSystem.setShaderColor(tint[0], tint[1], tint[2], tint[3]);
            RenderSystem.setShader(() -> shader);
            RenderSystem.depthMask(depthMask);
            RenderSystem.depthFunc(depthFunc);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            RenderSystem.blendFuncSeparate(src, dst, srcA, dstA);
            PbrBlendCache.restore();
        }
    }

    private static void drawBatches() {
        for (int i = 0; i < count; i++) {
            Batch batch = pool.get(i);
            batch.type.setupRenderState();
            boolean emission = false;
            try {
                batch.type.prepareOpacity(pass);
                float[] tint = batch.tint;
                RenderSystem.setShaderColor(tint[0], tint[1], tint[2], tint[3]);
                RenderSystem.depthMask(pass == 3);
                emission = pass == 3 && batch.emission && PbrBloom.beginEmissionWrite(true);
                if (emission) GL30.glDrawBuffers(OUTPUTS);
                else GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT3);
                batch.mesh.bind();
                batch.mesh.drawWithShader(batch.view, batch.projection, PbrRenderer.shader);
            } finally {
                if (emission) PbrBloom.endEmissionWrite();
                batch.type.clearRenderState();
            }
        }
    }

    private static void attach(int texture) {
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT3, GL11.GL_TEXTURE_2D, texture, 0);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT3);
        GL30.glClearBufferfv(GL11.GL_COLOR, 0, CLEAR);
    }

    private static void detach() {
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT3, GL11.GL_TEXTURE_2D, 0, 0);
    }

    private static void ensureTextures(int w, int h) {
        if (width == w && height == h) return;
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            mask = allocate(mask, w, h, GL30.GL_R8);
            color = allocate(color, w, h, GL11.GL_RGBA8);
            width = w;
            height = h;
        } finally {
            GlStateManager._bindTexture(previous);
        }
    }

    private static int allocate(int texture, int w, int h, int format) {
        if (texture == 0) texture = GL11.glGenTextures();
        GlStateManager._bindTexture(texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, format, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        return texture;
    }

    static void release() {
        for (Batch batch : pool) batch.mesh.close();
        pool.clear();
        if (mask != 0) GlStateManager._deleteTexture(mask);
        if (color != 0) GlStateManager._deleteTexture(color);
        mask = color = width = height = count = nesting = 0;
        composite = null;
    }
}
