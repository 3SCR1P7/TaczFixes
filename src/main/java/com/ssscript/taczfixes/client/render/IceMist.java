package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.util.ArrayList;
import java.util.List;

/** Cold vapor is composited after the gun, hands and any shader-pack replay have written depth. */
final class IceMist {
    private static final List<IceMist> guns = new ArrayList<>();
    private static int count;
    private static VertexBuffer quads;
    static ShaderInstance shader;

    private final Matrix4f gunToView = new Matrix4f();
    private final Matrix4f projection = new Matrix4f();
    private float nose, tail, muzzleY, width, visibility, daylight, activity;

    static void beginFrame() {
        count = 0;
    }

    static void queue(Matrix4f anchor, Matrix4f view, Matrix4f projection, FinishGeometry.Mount mount,
                      float front, float rear, float visibility, ReactiveFinish.Motion motion) {
        if (shader == null || !PbrBloom.inLevel()) return;
        if (count == guns.size()) guns.add(new IceMist());
        IceMist gun = guns.get(count);
        view.mulAffine(anchor, gun.gunToView);
        float distance = -gun.gunToView.m32();
        if (distance <= 0 || distance >= 24) return;
        gun.projection.set(projection);
        gun.nose = Mth.clamp(mount == null ? front : mount.muzzleZ(), -16, -1);
        gun.tail = Math.min(2, mount == null ? rear : mount.rear());
        gun.width = mount == null ? 1.15f : mount.halfWidth();
        gun.muzzleY = mount == null ? 0 : mount.muzzleY() * gun.nose / mount.muzzleZ();
        gun.visibility = visibility * Mth.clamp((24 - distance) / 12, 0, 1);
        double tick = PbrRenderer.finishTick;
        gun.daylight = motion.daylight(tick);
        float refill = Mth.sin(Mth.PI * motion.reloadPhase(tick));
        float burst = motion.killSignal(tick);
        gun.activity = Mth.clamp(0.46f * motion.chargeAt(tick) + 0.67f * refill * refill + burst * burst, 0, 1);
        count++;
    }

    static void flush() {
        if (count == 0) return;
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        PbrBlendCache.save();
        try {
            bindQuads();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(false);
            float clock = (float) ((PbrRenderer.finishTick % 1200) / 1200);
            for (int i = 0; i < count; i++) {
                IceMist gun = guns.get(i);
                shader.safeGetUniform("GunToView").set(gun.gunToView);
                shader.safeGetUniform("Projection").set(gun.projection);
                shader.safeGetUniform("Barrel").set(gun.nose, gun.tail, gun.muzzleY, gun.width);
                shader.safeGetUniform("Mist").set(clock, gun.visibility, gun.daylight, gun.activity);
                shader.apply();
                try {
                    // Apply after ShaderInstance and any render hooks have set their blend state.
                    RenderSystem.enableBlend();
                    RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
                    RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                            GL11.GL_ZERO, GL11.GL_ONE);
                    quads.draw();
                } finally {
                    shader.clear();
                }
            }
        } finally {
            count = 0;
            VertexBuffer.unbind();
            RenderSystem.depthMask(depthMask);
            RenderSystem.depthFunc(depthFunc);
            if (!depth) RenderSystem.disableDepthTest();
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            RenderSystem.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
            PbrBlendCache.restore();
        }
    }

    private static void bindQuads() {
        if (quads != null) {
            quads.bind();
            return;
        }
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (int i = 0; i < 10; i++) {
            b.addVertex(-1, -1, i);
            b.addVertex(1, -1, i);
            b.addVertex(1, 1, i);
            b.addVertex(-1, 1, i);
        }
        quads = new VertexBuffer(VertexBuffer.Usage.STATIC);
        quads.bind();
        quads.upload(b.buildOrThrow());
    }

    static void release() {
        count = 0;
        guns.clear();
        if (quads != null) quads.close();
        quads = null;
    }
}
