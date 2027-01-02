package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import com.ssscript.taczfixes.common.util.GunArchive.KillEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

/** Static models and particle quads are uploaded on first use and animated by the shader. */
@Mod.EventBusSubscriber(modid = TaczFixesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class KillEffectRenderer {
    private static final int LIFETIME = 66;
    private static final int FINISH_LIFETIME = 40;
    private static final int MAX_ACTIVE = 12;
    private static final int PARTICLES = 96;
    private static final List<Burst> ACTIVE = new ArrayList<>();
    private static WeakReference<ClientLevel> world = new WeakReference<>(null);
    private static final Matrix4f VIEW = new Matrix4f();
    private static boolean viewCaptured;
    private static final EnumMap<KillEffect, VertexBuffer> MESHES = new EnumMap<>(KillEffect.class);
    private static ShaderInstance shader;
    private static TextureTarget scene;

    private record Burst(KillEffect effect, Vec3 origin, float scale, long start, AABB bounds) {
        int lifetime() {
            return effect.followsFinish() ? FINISH_LIFETIME : LIFETIME;
        }
    }

    private KillEffectRenderer() {}

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        MESHES.values().forEach(VertexBuffer::close);
        MESHES.clear();
        releaseScene();
        shader = null;
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(TaczFixesMod.MOD_ID, "kill_effect"), DefaultVertexFormat.POSITION_TEX),
                ShaderWarmup.afterLoad(value -> shader = value));
    }

    public static void spawn(KillEffect effect, Vec3 origin, float scale) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || effect == KillEffect.NONE) return;
        if (world.get() != level) {
            ACTIVE.clear();
            world = new WeakReference<>(level);
        }
        if (ACTIVE.size() >= MAX_ACTIVE) ACTIVE.remove(0);
        float radius = switch (effect) {
            case BLACK_HOLE -> 4.5f;
            case DAWN_FLEET -> 5f;
            default -> 3f;
        };
        float height = effect == KillEffect.ORBITAL_VERDICT ? 18 : 3;
        AABB bounds = new AABB(origin, origin.add(0, height * scale, 0)).inflate(radius * scale);
        ACTIVE.add(new Burst(effect, origin, scale, level.getGameTime(), bounds));
        switch (effect) {
            case ORBITAL_VERDICT -> {
                level.playLocalSound(origin.x, origin.y, origin.z, SoundEvents.BEACON_POWER_SELECT,
                        SoundSource.PLAYERS, 0.43f, 1.55f, false);
                playDelayed(origin, SoundEvents.FIREWORK_ROCKET_BLAST, 0.57f, 0.74f, 6);
            }
            case CHERRY_SODA -> {
                level.playLocalSound(origin.x, origin.y, origin.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP,
                        SoundSource.PLAYERS, 0.58f, 0.88f, false);
                playDelayed(origin, SoundEvents.GENERIC_SPLASH, 0.36f, 1.72f, 5);
            }
            case STARRY_NIGHT -> {
                level.playLocalSound(origin.x, origin.y, origin.z, SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.PLAYERS, 0.78f, 0.84f, false);
                playDelayed(origin, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.48f, 1.32f, 20);
            }
            case ICE_AGE -> {
                level.playLocalSound(origin.x, origin.y, origin.z, SoundEvents.AMETHYST_CLUSTER_PLACE,
                        SoundSource.PLAYERS, 0.85f, 0.62f, false);
                playDelayed(origin, SoundEvents.GLASS_BREAK, 0.80f, 0.78f, 16);
            }
            case BLACK_OBSIDIAN_STARS -> {
                level.playLocalSound(origin.x, origin.y, origin.z, SoundEvents.RESPAWN_ANCHOR_CHARGE,
                        SoundSource.PLAYERS, 0.49f, 1.24f, false);
                playDelayed(origin, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.74f, 1.27f, 23);
                playDelayed(origin, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.48f, 0.61f, 24);
            }
            case DAWN_FLEET -> {
                level.playLocalSound(origin.x, origin.y, origin.z, SoundEvents.END_PORTAL_FRAME_FILL,
                        SoundSource.PLAYERS, 0.56f, 1.47f, false);
                playDelayed(origin, SoundEvents.FIRECHARGE_USE, 0.50f, 1.63f, 10);
                playDelayed(origin, SoundEvents.FIREWORK_ROCKET_BLAST, 0.64f, 0.83f, 16);
            }
        }
    }

    private static void playDelayed(Vec3 origin, SoundEvent event, float volume, float pitch, int delay) {
        var sound = new SimpleSoundInstance(event, SoundSource.PLAYERS, volume, pitch,
                SoundInstance.createUnseededRandom(), origin.x, origin.y, origin.z);
        Minecraft.getInstance().getSoundManager().playDelayed(sound, delay);
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (ACTIVE.isEmpty()) return;
        // Forge 1.20.1 supplies the projection stack a second time in AFTER_LEVEL.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            VIEW.set(event.getPoseStack().last().pose());
            viewCaptured = true;
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        if (!viewCaptured) VIEW.rotation(event.getCamera().rotation()).transpose();
        viewCaptured = false;
        var level = Minecraft.getInstance().level;
        if (level == null || world.get() != level) ACTIVE.clear();
        else ACTIVE.removeIf(burst -> level.getGameTime() - burst.start >= burst.lifetime());
        if (ACTIVE.isEmpty()) {
            releaseScene();
            return;
        }
        if (shader == null || ACTIVE.stream().noneMatch(burst -> event.getFrustum().isVisible(burst.bounds))) return;
        Vec3 eye = event.getCamera().getPosition();
        float partial = event.getPartialTick();
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            boolean captured = false;
            for (Burst burst : ACTIVE) {
                if (burst.effect == KillEffect.BLACK_HOLE && event.getFrustum().isVisible(burst.bounds)) {
                    captureScene();
                    captured = true;
                    break;
                }
            }
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            int sceneTexture = captured ? scene.getColorTextureId() : 0;
            shader.safeGetUniform("View").set(VIEW);
            shader.safeGetUniform("Projection").set(event.getProjectionMatrix());
            for (Burst burst : ACTIVE) {
                if (!event.getFrustum().isVisible(burst.bounds)) continue;
                LegendModel fleet = burst.effect == KillEffect.DAWN_FLEET ? LegendModel.get(ReactiveFinish.DAWN_FLEET) : null;
                shader.setSampler("Sampler0", fleet != null ? fleet.atlasId() : sceneTexture);
                Vec3 relative = burst.origin.subtract(eye);
                float age = (level.getGameTime() - burst.start + partial) / burst.lifetime();
                shader.safeGetUniform("Origin").set((float) relative.x, (float) relative.y, (float) relative.z);
                shader.safeGetUniform("Effect").set(burst.effect.ordinal());
                shader.safeGetUniform("Age").set(age);
                shader.safeGetUniform("Scale").set(burst.scale);
                shader.apply();
                try {
                    if (hasSolidMesh(burst.effect) || fleet != null) {
                        // Solid parts self-occlude and hide sparks passing behind them.
                        RenderSystem.depthMask(true);
                        RenderSystem.disableBlend();
                        drawMesh(burst.effect, fleet);
                        RenderSystem.depthMask(false);
                    }
                    RenderSystem.enableBlend();
                    RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
                    drawMesh(KillEffect.NONE, null);
                } finally {
                    shader.clear();
                }
            }
        } finally {
            VertexBuffer.unbind();
            RenderSystem.bindTexture(texture);
            RenderSystem.depthFunc(depthFunc);
            RenderSystem.depthMask(depthMask);
            if (!depth) RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull();
            if (blend) RenderSystem.enableBlend();
            else RenderSystem.disableBlend();
            RenderSystem.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
        }
    }

    private static boolean hasSolidMesh(KillEffect effect) {
        return switch (effect) {
            case INFERNO, SCULK, OCEAN, CHAMPION, ICE_AGE, BLACK_OBSIDIAN_STARS -> true;
            default -> false;
        };
    }

    private static void drawMesh(KillEffect effect, LegendModel fleet) {
        VertexBuffer mesh = MESHES.get(effect);
        if (mesh == null) {
            BufferBuilder b = new BufferBuilder(32768);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            KillEffectGeometry.Vertex vertex = (x, y, z, layer, detail) ->
                    b.vertex(x, y, z).uv(layer, detail).endVertex();
            KillEffectGeometry model = new KillEffectGeometry(vertex);
            switch (effect) {
                case NONE -> model.atmosphere(PARTICLES);
                case INFERNO -> model.inferno();
                case SCULK -> model.sculk();
                case OCEAN -> model.ocean();
                case CHAMPION -> model.champion();
                case ICE_AGE -> model.iceAge();
                case BLACK_OBSIDIAN_STARS -> model.obsidianStars();
                case DAWN_FLEET -> fleet.emitStrikeWing(vertex);
                case BLACK_HOLE, ORBITAL_VERDICT, CHERRY_SODA, STARRY_NIGHT ->
                        throw new IllegalArgumentException("Effect uses only the atmosphere pass");
            }
            mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
            mesh.bind();
            mesh.upload(b.end());
            MESHES.put(effect, mesh);
        } else {
            mesh.bind();
        }
        mesh.draw();
    }

    // Never sample the active color attachment. All visible lenses share one half-resolution copy.
    private static void captureScene() {
        var main = Minecraft.getInstance().getMainRenderTarget();
        int width = Math.max(1, main.width / 2);
        int height = Math.max(1, main.height / 2);
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            if (scene == null || scene.width != width || scene.height != height) {
                releaseScene();
                try (MemoryStack memory = MemoryStack.stackPush()) {
                    var viewport = memory.mallocInt(4);
                    GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
                    scene = new TextureTarget(width, height, false, Minecraft.ON_OSX);
                    scene.setFilterMode(GL11.GL_LINEAR);
                    RenderSystem.viewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
                }
            }
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, draw);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.frameBufferId);
            GL30.glBlitFramebuffer(0, 0, main.width, main.height, 0, 0, width, height,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        }
    }

    private static void releaseScene() {
        if (scene == null) return;
        // RenderTarget.destroyBuffers unbinds both framebuffers, even on the last frame of a burst.
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        if (texture == scene.getColorTextureId()) texture = 0;
        scene.destroyBuffers();
        scene = null;
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        RenderSystem.bindTexture(texture);
    }
}
