package com.ssscript.taczfixes.client.render;
import com.ssscript.taczfixes.client.mixin.shader.PbrCompositeAccessor;
import com.ssscript.taczfixes.client.mixin.shader.PbrStateAccessor;
import com.ssscript.taczfixes.client.mixin.shader.PbrTextureAccessor;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.ByteBuffer;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.shaders.AbstractUniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.ssscript.taczfixes.common.config.Config;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.vertex.MeshData;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.client.util.IrisShaderCompat;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.GunCosmetics;
import com.ssscript.taczfixes.common.util.GunStickers;
import com.ssscript.taczfixes.client.util.camo.CamoDefinition;
import com.ssscript.taczfixes.client.util.camo.DynamicCamo;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@net.neoforged.fml.common.EventBusSubscriber(modid = TaczFixesMod.MOD_ID, value = Dist.CLIENT)
public final class PbrRenderer {
    static ShaderInstance shader, blurShader, compositeShader, maskShader, smoothShader, particleShader, particleUpdateShader;
    private static ShaderInstance baseShader;
    private static AbstractUniform uPackPass, uPbrLighting;
    private static boolean shaderPackActive;
    private static AbstractUniform uHasSpecular, uHasNormal, uEmissionPass;
    private static AbstractUniform uGlareStrength, uEmissionStrength;
    private static AbstractUniform uGlareDepthTest, uMaterialProfile;
    private static AbstractUniform uClipLaserToScope;
    private static final int LOCAL_LIGHT_SLOTS = 4;
    private static final AbstractUniform[] uLocalLightPos = new AbstractUniform[LOCAL_LIGHT_SLOTS];
    private static final AbstractUniform[] uLocalLightColor = new AbstractUniform[LOCAL_LIGHT_SLOTS];
    private static final AbstractUniform[] uLocalLightStrength = new AbstractUniform[LOCAL_LIGHT_SLOTS];
    private static AbstractUniform uCelestialDirection, uCelestialColor, uSkyAmbient;
    private static AbstractUniform uCelestialVisibility, uLocalSkyExposure, uWetness, uWetSurface;
    private static AbstractUniform uSkyZenith, uSkyHorizon, uSunHorizon, uSunAzimuth, uSunOcclusion;
    private static AbstractUniform uDefaultMetal, uEnvStrength;
    private static AbstractUniform uWetDetail, uSSRStrength, uTime;
    private static AbstractUniform uMetalnessBoost, uRoughnessBoost;
    private static AbstractUniform uSSRSteps, uSSRMaxDistance, uSSRHitThickness, uScreenSize;
    private static AbstractUniform uSceneSkyProjMat;
    private static AbstractUniform uViewRotX, uViewRotY, uViewRotZ;
    private static AbstractUniform uCameraPos;
    private static AbstractUniform uCamoIndex, uCamoStrength, uCamoEmissive, uChallengeCamo, uFinishActions, uFinishDynamics, uFinishPlacement;
    private static AbstractUniform uCamoCombat, uCamoHandling;
    private static final AbstractUniform[] uCamoParams = new AbstractUniform[CamoDefinition.MAX_PARAMS];
    private static AbstractUniform uCamoMaterial;
    private static DynamicCamo.Entry boundCamo;
    static double finishTick;
    private static AbstractUniform uCosmeticId;
    private static AbstractUniform uBlurDirection, uCompositeStrength, uWideStrength, uHasScopeMask;
    private static AbstractUniform uHasSeparateBloomDepth;
    private static AbstractUniform uCompositeScissorRect, uCompositeScissorFade, uCompositeHasScissor;
    private static AbstractUniform uSmoothAlpha;
    private static VertexBuffer mesh;
    private static int emissionBlendOverride;
    private static boolean acceleratedPbrPass;
    private static boolean emissionReplay;
    private static final int MATERIALS_MAX = 256;

    private static int sceneColorTexture;
    private static int sceneDepthTexture;
    private static int sceneColorWidth, sceneColorHeight;
    private static int sceneDepthWidth, sceneDepthHeight;
    private static boolean sceneColorCaptured;
    private static long lastSsrConsumerAt;

    public static void beginAcceleratedPass() {
        acceleratedPbrPass = true;
    }

    public static void endAcceleratedPass() {
        acceleratedPbrPass = false;
    }

    static boolean isAcceleratedPbrPass() {
        return acceleratedPbrPass;
    }

    public static boolean isEmissionReplay() {
        return emissionReplay;
    }

    // 每次只探测一个加速批次。普通绘制、补画和其他材质都不能为它提供样本。
    private static int emissionGeneration = 1;
    private static int emissionQuery;
    private static PbrType probeOwner;
    private static boolean probeActive;
    private static boolean probeOutputsValid;
    private static boolean accelerationEnabled;
    private static long probeFrame;

    public static boolean shouldReplayEmission(RenderType type) {
        return !isEmissionReplay() && !PbrBloom.isCapturingReticle() && !isAcceleratedPbrPass()
                && PbrBloom.configured() && com.tacz.guns.compat.ar.ARCompat.shouldAccelerate()
                && resolve(type) instanceof PbrType pbr && pbr.verifiedGeneration != emissionGeneration;
    }

    private static void beginEmissionProbe(PbrType owner) {
        if (probeOwner != null || owner.verifiedGeneration == emissionGeneration || isEmissionReplay()
                || owner.nextProbeFrame > probeFrame
                || GL15.glGetQueryi(GL15.GL_SAMPLES_PASSED, GL15.GL_CURRENT_QUERY) != 0) {
            return;
        }
        if (emissionQuery == 0) emissionQuery = GL15.glGenQueries();
        probeOwner = owner;
        probeOutputsValid = false;
        GL15.glBeginQuery(GL15.GL_SAMPLES_PASSED, emissionQuery);
        probeActive = true;
    }

    public static void checkEmissionOutputs(ShaderInstance applied) {
        if (!probeActive) return;
        probeOutputsValid = applied == shader && GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) == applied.getId()
                && GL30.glGetFragDataLocation(applied.getId(), "fragEmission") == 1
                && GL30.glGetFragDataLocation(applied.getId(), "fragEmissionDepth") == 2
                && GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) == Minecraft.getInstance().getMainRenderTarget().frameBufferId
                && GL11.glGetInteger(GL20.GL_DRAW_BUFFER1) == GL30.GL_COLOR_ATTACHMENT1
                && GL11.glGetInteger(GL20.GL_DRAW_BUFFER2) == GL30.GL_COLOR_ATTACHMENT2;
    }

    private static void finishEmissionProbe() {
        if (probeActive) {
            GL15.glEndQuery(GL15.GL_SAMPLES_PASSED);
            probeActive = false;
        }
    }

    private static void pollEmissionProbe() {
        probeFrame++;
        boolean accelerated = com.tacz.guns.compat.ar.ARCompat.shouldAccelerate();
        if (probeActive || accelerationEnabled != accelerated) {
            invalidateEmissionProbe();
            accelerationEnabled = accelerated;
        }
        if (probeOwner == null || GL15.glGetQueryObjecti(emissionQuery, GL15.GL_QUERY_RESULT_AVAILABLE) == 0) return;
        if (probeOutputsValid && GL15.glGetQueryObjecti(emissionQuery, GL15.GL_QUERY_RESULT) > 0) {
            probeOwner.verifiedGeneration = emissionGeneration;
        } else {
            // 不可见或不支持 MRT 的类型延迟重试，让其他材质也有机会验证。
            probeOwner.nextProbeFrame = probeFrame + 60;
        }
        probeOwner = null;
    }

    static void invalidateEmissionProbe() {
        finishEmissionProbe();
        if (emissionQuery != 0) GL15.glDeleteQueries(emissionQuery);
        emissionQuery = 0;
        probeOwner = null;
        emissionGeneration++;
    }

    /** 本模型是否有自发光骨骼(部件或其父链), 用于避免给不可能发光的模型补画。 */
    public static boolean modelHasIlluminated(java.util.List<? extends com.tacz.guns.client.model.bedrock.BedrockPart> parts) {
        if (parts == null) {
            return false;
        }
        for (com.tacz.guns.client.model.bedrock.BedrockPart part : parts) {
            for (com.tacz.guns.client.model.bedrock.BedrockPart node = part; node != null; node = node.getParent()) {
                if (node.illuminated) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 这个渲染类型背后的材质本身是否会发光(_s 贴图 alpha / 发光迷彩)。 */
    public static boolean emissionPossible(RenderType type) {
        RenderType resolved = resolve(type);
        if (resolved instanceof PbrType pbr) {
            return pbr.emitsLight();
        }
        return false;
    }

    public static void beginEmissionReplay() {
        emissionReplay = true;
    }

    public static void endEmissionReplay() {
        emissionReplay = false;
    }

    public static void applyEmissionBlendOverride() {
        GunOpacity.applyBlend();
        if (emissionBlendOverride > 0) {
            RenderSystem.disableBlend();
        }
    }

    private static void pushEmissionBlendOverride() {
        emissionBlendOverride++;
    }

    private static void popEmissionBlendOverride() {
        if (emissionBlendOverride > 0) {
            emissionBlendOverride--;
        }
    }
    private static final Map<ResourceLocation, Optional<Material>> MATERIALS =
            new java.util.LinkedHashMap<>(MATERIALS_MAX, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<ResourceLocation, Optional<Material>> eldest) {
                    return size() > MATERIALS_MAX;
                }
            };
    private static final int TYPES_MAX = 512;
    private static final Map<TypeKey, RenderType> TYPES =
            new java.util.LinkedHashMap<>(TYPES_MAX, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<TypeKey, RenderType> eldest) {
                    return size() > TYPES_MAX;
                }
            };

    /** 不同迷彩(以及不同强度)的枪共用同一张贴图, 但必须分开成不同 RenderType, 才能各带各的 uniform。 */
    private static final int CAMO_TYPES_MAX = 256;
    private static final Map<CamoKey, RenderType> CAMO_TYPES =
            new java.util.LinkedHashMap<>(CAMO_TYPES_MAX, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<CamoKey, RenderType> eldest) {
                    return size() > CAMO_TYPES_MAX;
                }
            };
    private static volatile ShaderInstance camoShader;

    private static ShaderInstance programFor(CamoUniforms camo) {
        if (camo != null && camo.visible() && camoShader != null) {
            return camoShader;
        }
        return baseShader != null ? baseShader : shader;
    }

    private static void activateShader(ShaderInstance target) {
        if (target == null || shader == target) {
            return;
        }
        shader = target;
        cacheGunUniforms(target);
        resetDrawUniforms();
    }

    static ShaderInstance currentGunShader() {
        return shader;
    }

    static boolean isGunShader(ShaderInstance candidate) {
        return candidate != null && (candidate == baseShader || candidate == camoShader);
    }

    static void resetOpacityState() {
        resetOpacityState(baseShader);
        resetOpacityState(camoShader);
    }

    private static void resetOpacityState(ShaderInstance target) {
        if (target == null) return;
        target.safeGetUniform("OpacityPass").set(0);
        target.safeGetUniform("PlainLighting").set(0);
        target.setSampler("GunOpacityMask", 0);
    }

    private static void activateProgram(CamoUniforms camo) {
        activateShader(programFor(camo));
    }

    // Capture the pass at submission time. Accelerated draws can run after the item context is gone.
    enum Lighting {
        HAND(true, true), HAND_UNLIT(true, false), WORLD(false, true), RAIN(false, true), UNLIT(false, false);

        final boolean hand;
        final boolean pbr;

        Lighting(boolean hand, boolean pbr) {
            this.hand = hand;
            this.pbr = pbr;
        }

        static Lighting forItem(ItemDisplayContext context, boolean firstPerson) {
            boolean thirdPerson = context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                    || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            boolean enabled = Config.PBR_ENABLED.get();
            if (thirdPerson && !Config.PBR_THIRD_PERSON.get()) return UNLIT;
            if (firstPerson && !thirdPerson) return enabled ? HAND : HAND_UNLIT;
            if (!enabled) return UNLIT;
            return currentWorldRainExposed() ? RAIN : WORLD;
        }
    }

    private record CamoKey(RenderType original, CamoUniforms camo, GunCosmetics cosmetics,
                           Lighting lighting, PbrMaterialProfile profile) {
    }

    /** 同一 RenderType 按"手持物/世界物体"与"该物体是否被雨淋到"拆成变体, 湿润量来源不同。 */
    private record TypeKey(RenderType original, Lighting lighting, PbrMaterialProfile profile) {
    }

    /** -1 表示该字段沿用全局 PBR 配置。 */
    private record PbrMaterialProfile(float roughness, float metalness, float reflection, float anisotropy) {
        boolean isEmpty() {
            return roughness < 0f && metalness < 0f && reflection < 0f && anisotropy < 0f;
        }
    }

    record CamoUniforms(DynamicCamo.Entry entry, ReactiveFinish.Motion motion, GunStickers stickers,
                        FinishPlacement placement, StarryMoon moon) {
        static final CamoUniforms NONE = new CamoUniforms(null, null, GunStickers.EMPTY, FinishPlacement.NONE, null);

        static CamoUniforms stickersOnly(GunStickers stickers) {
            return stickers.layers().isEmpty() ? NONE : new CamoUniforms(null, null, stickers, FinishPlacement.NONE, null);
        }

        boolean visible() {
            return entry != null || !stickers.layers().isEmpty();
        }

        boolean projected() {
            return entry != null && entry.projected() || !stickers.layers().isEmpty();
        }

        float emissive() {
            return entry == null ? 0f : entry.emissive();
        }

        boolean volumetric() {
            return motion != null && motion.finish() == ReactiveFinish.ICE_AGE;
        }
    }

    private record Material(ResourceLocation specular, ResourceLocation normal, boolean emissive) {}

    /**
     * 本帧是否出现过真正的自发光来源: 自发光骨骼({@code *_illuminated})、自发光贴图(_s alpha)、
     * 镭射光束、曳光弹、发光迷彩。泛光链路只在这类内容存在时才跑, 没有自发光时完全跳过。
     */
    private static boolean frameEmission;

    /** 每帧开头清空自发光来源标记(由 {@link PbrBloom#beginFrame()} 调用)。 */
    public static void beginFrame() {
        resetDrawUniforms();
        GunBarrelHeat.beginFrame();
        GunEffectPalette.beginFrame();
        StarryMoon.beginFrame();
        frameEmission = false;
        shaderPackActive = IrisShaderCompat.isShaderPackInUse();
        pollEmissionProbe();
        // 这些抑制计数器是 push/pop 配对的临时状态: 万一某次渲染异常导致 pop 丢失,
        // 不清零会让迷彩/材质兜底在本局游戏里永久失效。
        materialFallbackSuppression = 0;
        camoSuppression = 0;
        emissionBlendOverride = 0;
        beginEmissionBoundsFrame();
    }

    // ----- 自发光几何的屏幕包围盒(用于泛光 mask/模糊/合成的 glScissor 裁剪) -----
    private static boolean emissionBoundsValid;
    private static boolean emissionBoundsUnknown;
    private static final org.joml.Matrix4f EMISSION_CLIP_MATRIX = new org.joml.Matrix4f();
    private static float emissionMinX, emissionMaxX, emissionMinY, emissionMaxY;
    private static boolean previousBoundsValid;
    private static float previousMinX, previousMaxX, previousMinY, previousMaxY;

    private static void beginEmissionBoundsFrame() {
        if (emissionBoundsValid && !emissionBoundsUnknown) {
            previousBoundsValid = true;
            previousMinX = emissionMinX;
            previousMaxX = emissionMaxX;
            previousMinY = emissionMinY;
            previousMaxY = emissionMaxY;
        } else {
            previousBoundsValid = false;
        }
        emissionBoundsValid = false;
        emissionBoundsUnknown = false;
        emissionMinX = Float.POSITIVE_INFINITY;
        emissionMaxX = Float.NEGATIVE_INFINITY;
        emissionMinY = Float.POSITIVE_INFINITY;
        emissionMaxY = Float.NEGATIVE_INFINITY;
    }

    /**
     * 检查这批几何是否真的产生自发光像素, 同时累积这些顶点的屏幕 NDC 包围盒。
     * 已启用发光写入的批次中, 非自发光面也可能写入眩光和深度, 所以包围盒包含整个批次。
     */
    private static boolean analyzeEmissionGeometry(MeshData data, boolean allEmitted) {
        // 泛光链路没开时发光附件不会写: 这批几何既不需要标记, 也不需要包围盒, 直接跳过整趟扫描。
        if (!PbrBloom.configured()) {
            return false;
        }
        boolean emitted = allEmitted;
        try {
            var state = data.drawState();
            var format = state.format();
            int stride = format.getVertexSize();
            int vertexCount = state.vertexCount();
            ByteBuffer buffer = data.vertexBuffer();
            if (stride <= 0 || vertexCount <= 0 || buffer == null) {
                emissionBoundsUnknown |= emitted;
                return allEmitted;
            }
            int positionOffset = -1;
            int uv2Offset = -1;
            int offset = 0;
            for (VertexFormatElement element : format.getElements()) {
                if (element.usage() == VertexFormatElement.Usage.POSITION) {
                    positionOffset = offset;
                } else if (element.usage() == VertexFormatElement.Usage.UV && element.index() == 2) {
                    uv2Offset = offset;
                }
                offset += element.byteSize();
            }
            if (!emitted && uv2Offset >= 0) {
                for (int i = 0; i < vertexCount && !emitted; i++) {
                    emitted = (buffer.getInt(i * stride + uv2Offset) & (1 | GunBarrelHeat.LIGHT_MASK)) != 0;
                }
            }
            if (!emitted || emissionBoundsUnknown) {
                return emitted;
            }
            if (positionOffset < 0) {
                emissionBoundsUnknown = true;
                return true;
            }
            var projection = EMISSION_CLIP_MATRIX.set(RenderSystem.getProjectionMatrix())
                    .mul(RenderSystem.getModelViewMatrix());
            float p00 = projection.m00(), p10 = projection.m10(), p20 = projection.m20(), p30 = projection.m30();
            float p01 = projection.m01(), p11 = projection.m11(), p21 = projection.m21(), p31 = projection.m31();
            float p03 = projection.m03(), p13 = projection.m13(), p23 = projection.m23(), p33 = projection.m33();
            float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
            float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
            for (int i = 0; i < vertexCount; i++) {
                int base = i * stride;
                float x = buffer.getFloat(base + positionOffset);
                float y = buffer.getFloat(base + positionOffset + 4);
                float z = buffer.getFloat(base + positionOffset + 8);
                float clipX = p00 * x + p10 * y + p20 * z + p30;
                float clipY = p01 * x + p11 * y + p21 * z + p31;
                float clipW = p03 * x + p13 * y + p23 * z + p33;
                if (!Float.isFinite(clipW) || clipW <= 1.0E-5F) {
                    // A primitive crossing the camera plane cannot be bounded by its projected vertices.
                    emissionBoundsUnknown = true;
                    return true;
                }
                float ndcX = clipX / clipW;
                float ndcY = clipY / clipW;
                if (!Float.isFinite(ndcX) || !Float.isFinite(ndcY)) {
                    emissionBoundsUnknown = true;
                    return true;
                }
                minX = Math.min(minX, ndcX);
                maxX = Math.max(maxX, ndcX);
                minY = Math.min(minY, ndcY);
                maxY = Math.max(maxY, ndcY);
            }
            emissionBoundsValid = true;
            emissionMinX = Math.min(emissionMinX, minX);
            emissionMaxX = Math.max(emissionMaxX, maxX);
            emissionMinY = Math.min(emissionMinY, minY);
            emissionMaxY = Math.max(emissionMaxY, maxY);
            return true;
        } catch (Throwable ignored) {
            emissionBoundsUnknown |= emitted;
            return emitted;
        }
    }

    /** 发光屏幕区域换算成指定渲染目标的 scissor 矩形; marginPixels 以主分辨率像素计。 */
    static boolean emissionScissorRect(int targetWidth, int targetHeight, int mainWidth, int mainHeight,
                                       float marginPixels, int[] out) {
        boolean hasCurrent = emissionBoundsValid;
        boolean hasPrevious = previousBoundsValid;
        if (emissionBoundsUnknown || (!hasCurrent && !hasPrevious) || targetWidth <= 0 || targetHeight <= 0
                || mainWidth <= 0 || mainHeight <= 0) {
            return false;
        }
        float minX = hasCurrent ? emissionMinX : previousMinX;
        float maxX = hasCurrent ? emissionMaxX : previousMaxX;
        float minY = hasCurrent ? emissionMinY : previousMinY;
        float maxY = hasCurrent ? emissionMaxY : previousMaxY;
        if (hasCurrent && hasPrevious) {
            minX = Math.min(minX, previousMinX);
            maxX = Math.max(maxX, previousMaxX);
            minY = Math.min(minY, previousMinY);
            maxY = Math.max(maxY, previousMaxY);
        }
        float marginX = 2.0F * marginPixels / mainWidth;
        float marginY = 2.0F * marginPixels / mainHeight;
        minX = Math.max(-1.0F, minX - marginX);
        maxX = Math.min(1.0F, maxX + marginX);
        minY = Math.max(-1.0F, minY - marginY);
        maxY = Math.min(1.0F, maxY + marginY);
        if (maxX <= minX || maxY <= minY) {
            return false;
        }
        int x0 = (int) Math.floor((minX + 1.0F) * 0.5F * targetWidth);
        int y0 = (int) Math.floor((minY + 1.0F) * 0.5F * targetHeight);
        int x1 = (int) Math.ceil((maxX + 1.0F) * 0.5F * targetWidth);
        int y1 = (int) Math.ceil((maxY + 1.0F) * 0.5F * targetHeight);
        x0 = Math.max(0, x0);
        y0 = Math.max(0, y0);
        x1 = Math.min(targetWidth, x1);
        y1 = Math.min(targetHeight, y1);
        if (x1 <= x0 || y1 <= y0) {
            return false;
        }
        out[0] = x0;
        out[1] = y0;
        out[2] = x1 - x0;
        out[3] = y1 - y0;
        return true;
    }

    /** 记录最近一次设色掩码(由 GlStateManager._colorMask 的 mixin 维护), 省掉每个部件一次 GL 查询。 */
    private static boolean colorWriteRed = true, colorWriteGreen = true, colorWriteBlue = true;

    public static void setTrackedColorMask(boolean red, boolean green, boolean blue) {
        colorWriteRed = red;
        colorWriteGreen = green;
        colorWriteBlue = blue;
    }

    /** 彩色通道是否可写; 阴影阶段(关色写)不参与 PBR 路由。 */
    public static boolean colorWritesEnabled() {
        return colorWriteRed || colorWriteGreen || colorWriteBlue;
    }

    /** 记录一个自发光来源。 */
    public static void markEmissionSource() {
        frameEmission = true;
    }

    /**
     * 从模型层兜底判断有没有自发光骨骼: 加速渲染会在部件 {@code compile()} 的 HEAD 直接接管并取消,
     * 部件层的发光标记可能拿不到, 这里按"模型 -> 部件 -> 父链"扫一遍补上。
     */
    public static void markModelEmissionSource(java.util.List<? extends com.tacz.guns.client.model.bedrock.BedrockPart> parts) {
        if (parts == null) {
            return;
        }
        for (com.tacz.guns.client.model.bedrock.BedrockPart part : parts) {
            for (com.tacz.guns.client.model.bedrock.BedrockPart node = part; node != null; node = node.getParent()) {
                if (node.illuminated) {
                    frameEmission = true;
                    return;
                }
            }
        }
    }

    /** 本帧是否有自发光内容可泛。 */
    public static boolean hasEmissionSource() {
        return frameEmission;
    }

    private static int materialFallbackSuppression;

    public static void pushMaterialFallbackSuppression() {
        materialFallbackSuppression++;
    }

    public static void popMaterialFallbackSuppression() {
        if (materialFallbackSuppression > 0) {
            materialFallbackSuppression--;
        }
    }

    /** 镜片/分划/目镜之类"镜内可见"的部件: 渲染期间禁用动态迷彩(否则开镜后镜内会看到迷彩与光晕)。 */
    private static int camoSuppression;

    public static void pushCamoSuppression() {
        camoSuppression++;
    }

    public static void popCamoSuppression() {
        if (camoSuppression > 0) camoSuppression--;
    }

    public static void updateCelestialLight(float partialTick) {
        FinishOrnaments.beginFrame();
        sceneColorCaptured = false;
        skyMaskCaptured = false;
        SCENE_SKY_PROJECTION.zero();
        var level = Minecraft.getInstance().level;
        if (level == null || shader == null) return;
        finishTick = level.getGameTime() + (double) partialTick;
        setUniform(uTime, (float) (finishTick / 20.0));
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        // 世界->视角空间的旋转必须来自相机本身。手持枪械的 ModelViewMat 还包含枪械
        // 模型自身的变换, 直接取它的旋转会让太阳/火把方向整体偏转, 于是斜对光源的
        // 面在正确角度上却看不到反光。
        var look = camera.getLookVector();
        var up = camera.getUpVector();
        var left = camera.getLeftVector();
        setUniform(uViewRotX, -left.x(), up.x(), -look.x());
        setUniform(uViewRotY, -left.y(), up.y(), -look.y());
        setUniform(uViewRotZ, -left.z(), up.z(), -look.z());
        // Starry Night also uses the camera basis with both lighting effects disabled.
        boolean recentLightUse = System.currentTimeMillis() - lastLightingDrawAt <= 500L;
        if (!recentLightUse && !Config.PBR_ENABLED.get() && !ssrEnabled()) return;
        var origin = camera.getPosition();
        boolean underwater = camera.getFluidInCamera() == FogType.WATER;
        setUniform(uCameraPos, (float) origin.x, (float) origin.y, (float) origin.z);
        float dt = frameDelta();
        if (recentLightUse) {
            updateLocalLights(level, origin, dt);
        } else {
            decayLocalLights(dt);
        }
        applyLocalLightUniforms(origin, left, up, look);
        if (!level.dimensionType().hasSkyLight()
                || level.effects().skyType() != DimensionSpecialEffects.SkyType.NORMAL) {
            setUniform(uCelestialDirection, 0f, 1f, 0f);
            setUniform(uCelestialColor, 0f, 0f, 0f);
            setUniform(uSkyAmbient, 0f);
            setUniform(uCelestialVisibility, updateCelestialVisibility(0f, dt));
            setUniform(uLocalSkyExposure, 0f);
            updateWetnessState(underwater, false, 0f, false);
            setUniform(uSkyZenith, 0.02f, 0.02f, 0.03f);
            setUniform(uSkyHorizon, 0.04f, 0.03f, 0.03f);
            setUniform(uSunHorizon, 0f, 0f, 0f);
            setUniform(uSunAzimuth, 1f, 0f);
            setUniform(uSunOcclusion, 0f);
            return;
        }
        float timeOfDay = level.getTimeOfDay(partialTick);
        var light = CelestialLight.sample(timeOfDay, level.getRainLevel(partialTick),
                level.getThunderLevel(partialTick), level.getMoonBrightness());
        setUniform(uCelestialDirection, light.x(), light.y(), 0f);
        setUniform(uCelestialColor, light.red(), light.green(), light.blue());
        setUniform(uSkyAmbient, light.ambient());
        // A bounded ray catches ceilings and walls in the light's actual direction.
        // 天空可见度本来就做了指数平滑, 射线 ~10Hz 重算 + 移动超过 1 格才重算, 省掉每帧一次 96 格拾取。
        long skyNow = System.currentTimeMillis();
        if (skyNow - skyVisibilityCheckedAt >= 100L || skyVisibilityOrigin.distanceToSqr(origin) > 1.0D
                || skyVisibilityLevel != level) {
            skyVisibilityCheckedAt = skyNow;
            skyVisibilityOrigin = origin;
            skyVisibilityLevel = level;
            var end = origin.add(new Vec3(light.x(), light.y(), 0).scale(96));
            var cameraEntity = camera.getEntity();
            skyVisibilityResult = cameraEntity == null
                    || level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, cameraEntity)).getType() == HitResult.Type.MISS;
        }
        setUniform(uCelestialVisibility, updateCelestialVisibility(skyVisibilityResult ? 1f : 0f, dt));
        float skyExposure = level.getBrightness(LightLayer.SKY, BlockPos.containing(origin)) / 15f;
        setUniform(uLocalSkyExposure, skyExposure);
        // 原版云层遮挡: 太阳/月亮被云挡住时减弱直射反光。
        // 云是连续飘动的, 直接采样会让亮度逐帧跳变, 这里做指数平滑过渡。
        float cloudTarget = cloudOcclusion(level, origin, light, partialTick);
        float cloudBlend = 1f - (float) Math.exp(-Math.max(dt, 0f) / 0.22f);
        smoothedCloudDim += (cloudTarget - smoothedCloudDim) * cloudBlend;
        if (Math.abs(cloudTarget - smoothedCloudDim) < 0.002f) {
            smoothedCloudDim = cloudTarget;
        }
        setUniform(uSunOcclusion, Math.min(skyExposure, smoothedCelestialVisibility) * smoothedCloudDim);
        var skyColor = level.getSkyColor(origin, partialTick);
        float[] sunrise = level.effects().getSunriseColor(timeOfDay, partialTick);
        float sunriseR = 0f, sunriseG = 0f, sunriseB = 0f, sunriseA = 0f;
        if (sunrise != null) {
            sunriseR = sunrise[0];
            sunriseG = sunrise[1];
            sunriseB = sunrise[2];
            sunriseA = sunrise[3];
        }
        setUniform(uSkyZenith, (float) skyColor.x, (float) skyColor.y, (float) skyColor.z);
        setUniform(uSkyHorizon,
                (float) (skyColor.x * (1f - sunriseA * 0.35f) + sunriseR * sunriseA * 0.65f),
                (float) (skyColor.y * (1f - sunriseA * 0.35f) + sunriseG * sunriseA * 0.65f),
                (float) (skyColor.z * (1f - sunriseA * 0.35f) + sunriseB * sunriseA * 0.65f));
        setUniform(uSunHorizon, sunriseR * sunriseA, sunriseG * sunriseA, sunriseB * sunriseA);
        setUniform(uSunAzimuth, light.x() >= 0f ? 1f : -1f, 0f);
        // 手持物按"玩家自己是否被雨淋到"更新(慢变), 世界里的方块/实体按全维度降雨更新,
        // 再由片元着色器用每个表面自己的天空可见度决定接触雨水量, 这样方块不会跟着玩家变湿。
        boolean raining = level.isRaining();
        var wetnessAnchor = Minecraft.getInstance().player != null
                ? Minecraft.getInstance().player.position() : origin;
        BlockPos wetPos = BlockPos.containing(wetnessAnchor.x, wetnessAnchor.y + 0.2D, wetnessAnchor.z);
        boolean rainAtPlayer = raining && level.canSeeSky(wetPos) && level.isRainingAt(wetPos);
        updateWetnessState(underwater, rainAtPlayer, level.getRainLevel(partialTick), raining);
    }

    private static com.mojang.blaze3d.platform.NativeImage cloudImage;

    /** 按原版云层坐标采样太阳射线穿过云顶的位置。 */
    private static float cloudOcclusion(net.minecraft.client.multiplayer.ClientLevel level, Vec3 origin, CelestialLight light, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || mc.options.getCloudsType() == net.minecraft.client.CloudStatus.OFF) {
            return 1f;
        }
        if (light.y() <= 0.05f || origin.y >= level.effects().getCloudHeight()) {
            return 1f;
        }
        float cloudHeight = level.effects().getCloudHeight();
        if (Float.isNaN(cloudHeight)) {
            return 1f;
        }
        double t = (cloudHeight - origin.y) / light.y();
        if (t <= 0.0D) {
            return 1f;
        }
        // Vanilla clouds use LevelRenderer's tick counter, not the world's game time.
        double drift = (float) (mc.levelRenderer.getTicks() + partialTick) * 0.03F;
        double sunX = origin.x + light.x() * t;
        double sunZ = origin.z;
        com.mojang.blaze3d.platform.NativeImage image = cloudImage;
        if (image == null) {
            return 1f;
        }
        int width = Math.max(1, image.getWidth());
        int height = Math.max(1, image.getHeight());
        // LevelRenderer maps each 256 texture units across 256 cloud cells. Scale
        // for resource packs that replace clouds.png with a different resolution.
        int u = (int) Math.floorMod((long) Math.floor((sunX + drift) / 12.0D * width / 256.0D), width);
        int v = (int) Math.floorMod((long) Math.floor((sunZ / 12.0D + 0.33D) * height / 256.0D), height);
        int pixel = image.getPixelRGBA(u, v);
        int alpha = (pixel >>> 24) & 255;
        return 1f - 0.85f * (alpha / 255f);
    }

    private static void reloadCloudTexture() {
        if (cloudImage != null) {
            cloudImage.close();
            cloudImage = null;
        }
        var manager = Minecraft.getInstance().getResourceManager();
        var location = ResourceLocation.withDefaultNamespace("textures/environment/clouds.png");
        var optional = manager.getResource(location);
        if (optional.isEmpty()) {
            return;
        }
        try (var stream = optional.get().open()) {
            cloudImage = com.mojang.blaze3d.platform.NativeImage.read(stream);
        } catch (Throwable ignored) {
        }
    }

    private static float smoothedCloudDim = 1f;
    /** 天空可见度射线节流状态(见 updateCelestialLight)。 */
    private static long skyVisibilityCheckedAt;
    private static Vec3 skyVisibilityOrigin = Vec3.ZERO;
    private static net.minecraft.world.level.Level skyVisibilityLevel;
    private static boolean skyVisibilityResult = true;
    /** 潮湿状态(暗化/降粗糙度): 淋雨 5s 变湿, 停雨 8s 阴干; 入水 1s 浸湿。 */
    private static float handWetness, worldWetness;
    /** 水膜细节(波纹): 约 1s 涨满 / 1s 退净, 明显快于潮湿状态。 */
    private static float handWetDetail, worldWetDetail;
    private static long wetnessLastNanos;
    private static boolean wetUnderwater;
    /** 第一人称手部渲染期间提交的几何 = 手持物, 湿润跟随玩家自身而非每个表面的天空可见度。 */
    private static boolean handGeometry;
    private static final float WET_SECONDS = 5.0f;
    private static final float DRY_SECONDS = 8.0f;
    private static final float SUBMERGE_WET_SECONDS = 1.0f;
    private static final float WET_DETAIL_SECONDS = 1.0f;

    /** 手部渲染开始: 期间 resolve() 出来的 RenderType 变体会带上"手持物"标记。 */
    public static void beginHandGeometry() {
        handGeometry = true;
    }

    public static void endHandGeometry() {
        handGeometry = false;
    }

    static boolean isHandGeometry() {
        return handGeometry;
    }

    private static void updateWetnessState(boolean underwater, boolean rainAtPlayer, float rainLevel,
                                           boolean raining) {
        long now = System.nanoTime();
        if (wetnessLastNanos == 0L) {
            wetnessLastNanos = now;
        }
        float dt = Math.min((now - wetnessLastNanos) / 1.0e9f, 0.25f);
        wetnessLastNanos = now;
        wetUnderwater = underwater;
        playerRainExposed = rainAtPlayer;
        handWetness = advanceWetness(handWetness, underwater ? 1f : (rainAtPlayer ? rainLevel : 0f), dt, underwater);
        worldWetness = advanceWetness(worldWetness, underwater ? 1f : (raining ? rainLevel : 0f), dt, underwater);
        handWetDetail = advanceWetDetail(handWetDetail, underwater || rainAtPlayer ? 1f : 0f, dt);
        worldWetDetail = advanceWetDetail(worldWetDetail, underwater || raining ? 1f : 0f, dt);
    }

    /** 世界物体渲染期间压入的"该物体所在位置是否被雨淋到"(原版 isRainingAt 判定, 按需惰性求值)。 */
    private static final java.util.ArrayDeque<RainProbe> RAIN_PROBE_STACK = new java.util.ArrayDeque<>();
    private static boolean playerRainExposed;

    private static final class RainProbe {
        private final java.util.function.BooleanSupplier source;
        private Boolean cached;

        RainProbe(java.util.function.BooleanSupplier source) {
            this.source = source;
        }

        boolean exposed() {
            if (cached == null) {
                cached = source.getAsBoolean();
            }
            return cached;
        }
    }

    public static void pushWorldRainProbe(java.util.function.BooleanSupplier source) {
        RAIN_PROBE_STACK.push(new RainProbe(source));
    }

    public static void popWorldRainProbe() {
        RAIN_PROBE_STACK.poll();
    }

    private static boolean currentWorldRainExposed() {
        RainProbe probe = RAIN_PROBE_STACK.peek();
        return probe == null ? playerRainExposed : probe.exposed();
    }

    private static float advanceWetness(float current, float target, float dt, boolean underwater) {
        if (target > current) {
            return Math.min(target, current + dt / (underwater ? SUBMERGE_WET_SECONDS : WET_SECONDS));
        }
        if (target < current) {
            return Math.max(target, current - dt / DRY_SECONDS);
        }
        return current;
    }

    private static float advanceWetDetail(float current, float target, float dt) {
        if (target > current) {
            return Math.min(target, current + dt / WET_DETAIL_SECONDS);
        }
        return Math.max(target, current - dt / WET_DETAIL_SECONDS);
    }

    private static final float OCCLUSION_FADE_SECONDS = 0.1f;
    private static float smoothedCelestialVisibility = 0f;
    private static long lastFrameNanos;

    private static float frameDelta() {
        long now = System.nanoTime();
        if (lastFrameNanos == 0L) {
            lastFrameNanos = now;
            return 0f;
        }
        float dt = Math.min((now - lastFrameNanos) / 1.0e9f, 0.25f);
        lastFrameNanos = now;
        return dt;
    }

    private static float updateCelestialVisibility(float target, float dt) {
        smoothedCelestialVisibility = approach(smoothedCelestialVisibility, target, dt);
        return smoothedCelestialVisibility;
    }

    private static float approach(float current, float target, float dt) {
        float step = dt / OCCLUSION_FADE_SECONDS;
        if (current < target) {
            return Math.min(target, current + step);
        }
        return Math.max(target, current - step);
    }

    private static final boolean[] activeLights = new boolean[LOCAL_LIGHT_SLOTS];
    private static final float[] lightColorR = new float[LOCAL_LIGHT_SLOTS];
    private static final float[] lightColorG = new float[LOCAL_LIGHT_SLOTS];
    private static final float[] lightColorB = new float[LOCAL_LIGHT_SLOTS];
    private static final float[] lightStrength = new float[LOCAL_LIGHT_SLOTS];
    private static final float[] lightTargetStrength = new float[LOCAL_LIGHT_SLOTS];
    private static final Vec3[] lightSlotPos = new Vec3[LOCAL_LIGHT_SLOTS];
    private static final java.util.List<LightCandidate> LIGHT_CANDIDATES = new java.util.ArrayList<>();
    private static long localLightNextScan = 0L;
    private static Vec3 lastLocalLightScanOrigin = Vec3.ZERO;
    private static net.minecraft.world.level.Level lastLocalLightScanLevel;
    private static int lastLocalLightBlockLight = -1;
    private static long lastLightingDrawAt = 0L;

    public static void clearWorld() {
        lastLightingDrawAt = 0L;
        lastSsrConsumerAt = 0L;
        sceneColorCaptured = false;
        skyVisibilityLevel = null;
        lastLocalLightScanLevel = null;
        localLightNextScan = 0L;
        LIGHT_CANDIDATES.clear();
        java.util.Arrays.fill(lightStrength, 0.0F);
        java.util.Arrays.fill(lightTargetStrength, 0.0F);
        java.util.Arrays.fill(lightSlotPos, null);
    }

    private record LightCandidate(double score, BlockPos block, Vec3 position,
                                  net.minecraft.world.level.block.state.BlockState state) {
    }

    /** 客户端方块更新(放/拆光源、放/拆遮挡物)时调用: 变化落在扫描范围内就立刻重扫。 */
    public static void invalidateLocalLights(BlockPos pos) {
        if (pos == null) {
            return;
        }
        Vec3 origin = lastLocalLightScanOrigin;
        if (Math.abs(pos.getX() - origin.x) <= 7.0D
                && Math.abs(pos.getY() - origin.y) <= 5.0D
                && Math.abs(pos.getZ() - origin.z) <= 7.0D) {
            localLightNextScan = 0L;
        }
    }

    private static void updateLocalLights(net.minecraft.world.level.Level level, Vec3 origin, float dt) {
        long now = System.currentTimeMillis();
        BlockPos center = BlockPos.containing(origin);
        int blockLight = level.getBrightness(LightLayer.BLOCK, center);
        // 附近只要有可见光源, 玩家所在格几乎一定有方块光; 方块光为 0 时不可能有可见的方块光源, 直接跳过扫描。
        // 重扫触发: 玩家移动超过 1.5 格 / 光照等级变化(放拆光源) / 超过 1s 兜底。
        boolean moved = lastLocalLightScanOrigin.distanceToSqr(origin) > 1.0D;
        boolean changed = blockLight != lastLocalLightBlockLight || lastLocalLightScanLevel != level;
        if (!moved && !changed && now < localLightNextScan) {
            updateLocalLightSlots(dt);
            return;
        }
        localLightNextScan = now + 1000L;
        lastLocalLightScanOrigin = origin;
        lastLocalLightScanLevel = level;
        lastLocalLightBlockLight = blockLight;
        LIGHT_CANDIDATES.clear();
        int count = 0;
        if (blockLight > 0) {
            Minecraft minecraft = Minecraft.getInstance();
            var player = minecraft.player;
            Vec3 visibilityAnchor = player != null ? player.getEyePosition(1.0F) : origin;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -4, -6), center.offset(6, 4, 6))) {
                var state = level.getBlockState(pos);
                int emission = state.getLightEmission(level, pos);
                if (emission <= 0) continue;
                BlockPos immutable = pos.immutable();
                double dx = immutable.getX() + 0.5D - origin.x;
                double dy = immutable.getY() + 0.5D - origin.y;
                double dz = immutable.getZ() + 0.5D - origin.z;
                double distSqr = dx * dx + dy * dy + dz * dz;
                double score = emission / (1.0D + distSqr * 0.35D);
                LIGHT_CANDIDATES.add(new LightCandidate(score, immutable, Vec3.atCenterOf(immutable), state));
            }
            // Stable sorting preserves the existing tie-breaker for equally ranked lights.
            LIGHT_CANDIDATES.sort((a, b) -> Double.compare(b.score(), a.score()));
            for (int i = 0; i < LIGHT_CANDIDATES.size() && count < LOCAL_LIGHT_SLOTS; i++) {
                LightCandidate candidate = LIGHT_CANDIDATES.get(i);
                if (isLightVisible(level, visibilityAnchor, candidate.block(), player)) {
                    LIGHT_CANDIDATES.set(count++, candidate);
                }
            }
        }
        // 开火/镭射/爆炸等动态光只照亮世界, 不参与枪身反光:
            // 枪口闪光离枪太近, 参与反光会变成逐帧闪烁的假高光。
            boolean[] used = new boolean[count];
            for (int slot = 0; slot < LOCAL_LIGHT_SLOTS; slot++) {
                Vec3 previous = lightSlotPos[slot];
                int bestIndex = -1;
                if (previous != null) {
                    double bestDistance = 2.5D * 2.5D;
                    for (int i = 0; i < count; i++) {
                        if (used[i]) continue;
                        double distance = LIGHT_CANDIDATES.get(i).position().distanceToSqr(previous);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            bestIndex = i;
                        }
                    }
                }
                if (bestIndex < 0) {
                    for (int i = 0; i < count; i++) {
                        if (!used[i]) {
                            bestIndex = i;
                            break;
                        }
                    }
                }
                if (bestIndex < 0) {
                    lightTargetStrength[slot] = 0f;
                    continue;
                }
                used[bestIndex] = true;
                LightCandidate candidate = LIGHT_CANDIDATES.get(bestIndex);
                float target = (float) Math.min(1.0D, candidate.score() / 7.0D);
                if (previous == null || previous.distanceToSqr(candidate.position()) > 6.25D) {
                    lightStrength[slot] = Math.min(lightStrength[slot], target);
                }
                int color = candidate.state().getMapColor(level, candidate.block()).col;
                float red = ((color >> 16) & 255) / 255f;
                float green = ((color >> 8) & 255) / 255f;
                float blue = (color & 255) / 255f;
                if (red + green + blue < 0.1f) {
                    red = 1.0f;
                    green = 0.86f;
                    blue = 0.67f;
                }
                lightSlotPos[slot] = candidate.position();
                lightColorR[slot] = red;
                lightColorG[slot] = green;
                lightColorB[slot] = blue;
                lightTargetStrength[slot] = target;
            }
        updateLocalLightSlots(dt);
    }

    private static void decayLocalLights(float dt) {
        java.util.Arrays.fill(lightTargetStrength, 0f);
        updateLocalLightSlots(dt);
    }

    private static void updateLocalLightSlots(float dt) {
        for (int slot = 0; slot < LOCAL_LIGHT_SLOTS; slot++) {
            lightStrength[slot] = approach(lightStrength[slot], lightTargetStrength[slot], dt);
            // Keep the last position until its highlight has faded out.
            if (lightStrength[slot] == 0f && lightTargetStrength[slot] == 0f) lightSlotPos[slot] = null;
        }
    }

    private static void applyLocalLightUniforms(Vec3 origin, org.joml.Vector3f left,
                                               org.joml.Vector3f up, org.joml.Vector3f look) {
        for (int slot = 0; slot < LOCAL_LIGHT_SLOTS; slot++) {
            Vec3 pos = lightSlotPos[slot];
            if (pos == null || lightStrength[slot] <= 0f) {
                if (activeLights[slot]) setUniform(uLocalLightStrength[slot], 0f);
                activeLights[slot] = false;
                continue;
            }
            // Subtract in double precision before transforming, including far from world origin.
            float x = (float) (pos.x - origin.x);
            float y = (float) (pos.y - origin.y);
            float z = (float) (pos.z - origin.z);
            setUniform(uLocalLightPos[slot], -left.dot(x, y, z), up.dot(x, y, z), -look.dot(x, y, z));
            setUniform(uLocalLightColor[slot], lightColorR[slot], lightColorG[slot], lightColorB[slot]);
            setUniform(uLocalLightStrength[slot], lightStrength[slot]);
            activeLights[slot] = true;
        }
    }

    private static boolean isLightVisible(net.minecraft.world.level.Level level, Vec3 from, BlockPos lightPos,
                                           Entity entity) {
        Vec3 target = new Vec3(lightPos.getX() + 0.5D, lightPos.getY() + 0.5D, lightPos.getZ() + 0.5D);
        Vec3 start = from;
        Vec3 direction = target.subtract(start);
        if (direction.lengthSqr() < 1.0E-6D) {
            return true;
        }
        Vec3 step = direction.normalize().scale(0.01D);
        for (int i = 0; i < 8; i++) {
            BlockHitResult hit = level.clip(new ClipContext(start, target, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, entity));
            if (hit.getType() == HitResult.Type.MISS) {
                return true;
            }
            if (hit.getBlockPos().equals(lightPos)) {
                return true;
            }
            if (level.getBlockState(hit.getBlockPos()).canOcclude()) {
                return false;
            }
            start = hit.getLocation().add(step);
            if (start.distanceToSqr(target) < 1.0E-6D) {
                return true;
            }
        }
        return false;
    }
    /** Direct gun draws are safe outside the shader pack's world and hand passes. */
    public static boolean enabled() {
        return shader != null && !(shaderPackActive && PbrBloom.inLevel());
    }

    static boolean shaderPackActive() {
        return shaderPackActive;
    }

    static boolean ssrEnabled() {
        return Config.PBR_SSR.get() && Config.PBR_SSR_STRENGTH.get() > 0.0D;
    }

    static boolean canCaptureGunPart() {
        return camoSuppression == 0 && colorWritesEnabled() && !isEmissionReplay();
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        GunOpacity.release();
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("taczfixes", "ice_mist"), DefaultVertexFormat.POSITION),
                ShaderWarmup.afterLoad(s -> IceMist.shader = s));
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("taczfixes", "gun_opacity"), DefaultVertexFormat.POSITION_TEX),
                ShaderWarmup.afterLoad(s -> GunOpacity.composite = s));
        MATERIALS.clear();
        TYPES.clear();
        CAMO_TYPES.clear();
        StickerRenderer.release();
        LegendModel.reload(event.getResourceProvider());
        FinishGeometry.clear();
        com.ssscript.taczfixes.client.util.camo.DynamicCamo.clear();
        if (camoShader != null) {
            try {
                camoShader.close();
            } catch (Throwable ignored) {
            }
            camoShader = null;
        }
        PbrBloom.release();
        if (mesh != null) { mesh.close(); mesh = null; }
        releaseSceneColor();
        shader = blurShader = compositeShader = maskShader = smoothShader = particleShader = particleUpdateShader = null;
        baseShader = null;
        sceneCaptureShader = null;
        clearUniformCache();
        lastResolveOriginal = null;
        lastResolveResult = null;
        lastResolveProfile = null;
        lastProfileStack = null;
        lastProfile = null;
        lastProfileResolved = false;
        reloadCloudTexture();
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("taczfixes", "gun_pbr"), DefaultVertexFormat.NEW_ENTITY), s -> {
                    baseShader = s;
                    shader = s;
                    cacheGunUniforms(s);
                    ShaderWarmup.prioritize(s);
                    // 贴纸和动态迷彩统一使用第二个程序。即使当前没有动态迷彩，
                    // 也构建这个程序，保证只有贴纸时不会退回基础程序。
                    try {
                        com.ssscript.taczfixes.client.util.camo.CamoShaderBuilder.Result camo =
                                com.ssscript.taczfixes.client.util.camo.CamoShaderBuilder.build(event.getResourceProvider());
                        com.ssscript.taczfixes.client.util.camo.DynamicCamo.publish(camo);
                        if (camo != null) {
                            camoShader = camo.shader();
                            ShaderWarmup.prioritize(camoShader);
                        }
                    } catch (Throwable t) {
                        TaczFixesMod.LOGGER.error("taczfixes: gun_pbr_camo build failed, using gun_pbr", t);
                        com.ssscript.taczfixes.client.util.camo.DynamicCamo.publish(null);
                        camoShader = null;
                    }
                });
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("taczfixes", "pbr_mask"), DefaultVertexFormat.POSITION_TEX), ShaderWarmup.afterLoad(s -> maskShader = s));
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("taczfixes", "gun_particle_update"), DefaultVertexFormat.POSITION_TEX), ShaderWarmup.afterLoad(s -> particleUpdateShader = s));
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("taczfixes", "gun_particles"), DefaultVertexFormat.POSITION_TEX), ShaderWarmup.afterLoad(s -> particleShader = s));
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("taczfixes", "pbr_blur"), DefaultVertexFormat.POSITION_TEX), ShaderWarmup.afterLoad(s -> {
                    blurShader = s;
                    uBlurDirection = s.safeGetUniform("Direction");
                }));
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("taczfixes", "pbr_composite"), DefaultVertexFormat.POSITION_TEX), ShaderWarmup.afterLoad(s -> {
                    compositeShader = s;
                    uCompositeStrength = s.safeGetUniform("Strength");
                    uWideStrength = s.safeGetUniform("WideStrength");
                    uHasScopeMask = s.safeGetUniform("HasScopeMask");
                    uHasSeparateBloomDepth = s.safeGetUniform("HasSeparateDepth");
                    uCompositeScissorRect = s.safeGetUniform("ScissorRect");
                    uCompositeScissorFade = s.safeGetUniform("ScissorFade");
                    uCompositeHasScissor = s.safeGetUniform("HasScissor");
                }));
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("taczfixes", "pbr_bloom_smooth"), DefaultVertexFormat.POSITION_TEX), ShaderWarmup.afterLoad(s -> {
                    smoothShader = s;
                    uSmoothAlpha = s.safeGetUniform("Alpha");
                }));
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("taczfixes", "pbr_scene_capture"), DefaultVertexFormat.POSITION_TEX),
                ShaderWarmup.afterLoad(s -> sceneCaptureShader = s));
    }

    private static void clearUniformCache() {
        resetDrawUniforms();
        java.util.Arrays.fill(activeLights, false);
        uHasSpecular = uHasNormal = uEmissionPass = null;
        uGlareStrength = uEmissionStrength = null;
        uGlareDepthTest = uMaterialProfile = null;
        uClipLaserToScope = null;
        uCelestialDirection = uCelestialColor = uSkyAmbient = null;
        uCelestialVisibility = uLocalSkyExposure = uWetness = uWetSurface = null;
        uSkyZenith = uSkyHorizon = uSunHorizon = uSunAzimuth = uSunOcclusion = null;
        uDefaultMetal = uEnvStrength = null;
        uWetDetail = uSSRStrength = uTime = null;
        uMetalnessBoost = uRoughnessBoost = null;
        uSSRSteps = uScreenSize = null;
        uSceneSkyProjMat = null;
        uViewRotX = uViewRotY = uViewRotZ = null;
        uCameraPos = null;
        uPackPass = uPbrLighting = null;
        uCamoIndex = uCamoStrength = uCamoEmissive = uChallengeCamo = uFinishActions = uFinishDynamics = uFinishPlacement = null;
        uCamoCombat = uCamoHandling = uCamoMaterial = null;
        java.util.Arrays.fill(uCamoParams, null);
        boundCamo = null;
        uCosmeticId = null;
        uBlurDirection = uCompositeStrength = uWideStrength = uHasScopeMask = null;
        uHasSeparateBloomDepth = null;
        uCompositeScissorRect = uCompositeScissorFade = uCompositeHasScissor = null;
        uSmoothAlpha = null;
        for (int i = 0; i < LOCAL_LIGHT_SLOTS; i++) {
            uLocalLightPos[i] = null;
            uLocalLightColor[i] = null;
            uLocalLightStrength[i] = null;
        }
    }

    private static void cacheGunUniforms(ShaderInstance s) {
        uHasSpecular = s.safeGetUniform("HasSpecular");
        uHasNormal = s.safeGetUniform("HasNormal");
        uEmissionPass = s.safeGetUniform("EmissionPass");
        uGlareStrength = s.safeGetUniform("GlareStrength");
        uGlareDepthTest = s.safeGetUniform("GlareDepthTest");
        uClipLaserToScope = s.safeGetUniform("ClipLaserToScope");
        uEmissionStrength = s.safeGetUniform("EmissionStrength");
        uMaterialProfile = s.safeGetUniform("MaterialProfile");
        for (int i = 0; i < LOCAL_LIGHT_SLOTS; i++) {
            int slot = i + 1;
            uLocalLightPos[i] = s.safeGetUniform("LocalLightPos" + slot);
            uLocalLightColor[i] = s.safeGetUniform("LocalLightColor" + slot);
            uLocalLightStrength[i] = s.safeGetUniform("LocalLightStrength" + slot);
        }
        uCelestialDirection = s.safeGetUniform("CelestialDirection");
        uCelestialColor = s.safeGetUniform("CelestialColor");
        uSkyAmbient = s.safeGetUniform("SkyAmbient");
        uCelestialVisibility = s.safeGetUniform("CelestialVisibility");
        uLocalSkyExposure = s.safeGetUniform("LocalSkyExposure");
        uWetness = s.safeGetUniform("Wetness");
        uWetSurface = s.safeGetUniform("WetSurface");
        uSkyZenith = s.safeGetUniform("SkyZenith");
        uSkyHorizon = s.safeGetUniform("SkyHorizon");
        uSunHorizon = s.safeGetUniform("SunHorizon");
        uSunAzimuth = s.safeGetUniform("SunAzimuth");
        uSunOcclusion = s.safeGetUniform("SunOcclusion");
        uDefaultMetal = s.safeGetUniform("DefaultMetal");
        uEnvStrength = s.safeGetUniform("EnvStrength");
        uMetalnessBoost = s.safeGetUniform("MetalnessBoost");
        uRoughnessBoost = s.safeGetUniform("RoughnessBoost");
        uWetDetail = s.safeGetUniform("WetDetail");
        uSSRStrength = s.safeGetUniform("SSRStrength");
        uSSRSteps = s.safeGetUniform("SSRSteps");
        uSSRMaxDistance = s.safeGetUniform("SSRMaxDistance");
        uSSRHitThickness = s.safeGetUniform("SSRHitThickness");
        uSceneSkyProjMat = s.safeGetUniform("SceneSkyProjMat");
        uScreenSize = s.safeGetUniform("ScreenSize");
        uViewRotX = s.safeGetUniform("ViewRotX");
        uViewRotY = s.safeGetUniform("ViewRotY");
        uViewRotZ = s.safeGetUniform("ViewRotZ");
        uCameraPos = s.safeGetUniform("CameraPos");
        uTime = s.safeGetUniform("Time");
        uPackPass = s.safeGetUniform("PackPass");
        uPbrLighting = s.safeGetUniform("PbrLighting");
        uCamoIndex = s.safeGetUniform("CamoIndex");
        uCamoMaterial = s.safeGetUniform("CamoMaterial");
        for (int i = 0; i < uCamoParams.length; i++) {
            uCamoParams[i] = s.safeGetUniform("CamoParam" + i);
        }
        uCamoStrength = s.safeGetUniform("CamoStrength");
        uCamoEmissive = s.safeGetUniform("CamoEmissive");
        uChallengeCamo = s.safeGetUniform("ChallengeCamo");
        uFinishActions = s.safeGetUniform("FinishActions");
        uFinishDynamics = s.safeGetUniform("FinishDynamics");
        uFinishPlacement = s.safeGetUniform("FinishPlacement");
        uCamoCombat = s.safeGetUniform("CamoCombat");
        uCamoHandling = s.safeGetUniform("CamoHandling");
        uCosmeticId = s.safeGetUniform("CosmeticId");
    }

    static void setUniform(AbstractUniform uniform, int value) {
        if (uniform != null) uniform.set(value);
    }

    static void setUniform(AbstractUniform uniform, float value) {
        if (uniform != null) uniform.set(value);
    }

    static void setUniform(AbstractUniform uniform, float x, float y) {
        if (uniform != null) uniform.set(x, y);
    }

    static void setUniform(AbstractUniform uniform, float x, float y, float z) {
        if (uniform != null) uniform.set(x, y, z);
    }

    static void setUniform(AbstractUniform uniform, org.joml.Matrix4f value) {
        if (uniform != null) uniform.set(value);
    }

    // 一帧内材质纹理经常切换，但影响着色的贴图种类和材质参数通常相同。
    private static Lighting boundLighting;
    private static PbrMaterialProfile boundProfile;
    private static boolean boundSpecular, boundNormal, boundSsr;
    private static boolean usedLighting, usedSsr;
    private static float frameSsrStrength, boundGlare;

    private static void resetDrawUniforms() {
        boundLighting = null;
        boundProfile = null;
        boundCamo = null;
        usedLighting = false;
        usedSsr = false;
    }

    private static void applyFrameUniforms() {
        setUniform(uEnvStrength, Config.PBR_ENV_STRENGTH.get().floatValue());
        setUniform(uDefaultMetal, Config.PBR_DEFAULT_METAL.get().floatValue());
        setUniform(uMetalnessBoost, Config.PBR_METALNESS_BOOST.get().floatValue());
        setUniform(uRoughnessBoost, Config.PBR_ROUGHNESS_BOOST.get().floatValue());
        setUniform(uEmissionStrength, Config.PBR_EMISSION.get().floatValue());
        frameSsrStrength = Config.PBR_SSR.get() ? Config.PBR_SSR_STRENGTH.get().floatValue() : 0f;
    }

    private static void applyLighting(Lighting lighting) {
        setUniform(uPbrLighting, lighting.pbr ? 1 : 0);
        boolean detail = lighting.pbr && Config.PBR_WET_DETAIL.get();
        float wetness = lighting.hand ? handWetness : worldWetness;
        float wetDetail = lighting.hand ? handWetDetail : worldWetDetail;
        setUniform(uWetness, lighting.pbr ? wetness : 0f);
        setUniform(uWetDetail, detail ? wetDetail : 0f);
        setUniform(uWetSurface, lighting.hand || lighting == Lighting.RAIN || wetUnderwater ? 1f : 0f);
    }

    private static void applyProfile(boolean specular, PbrMaterialProfile profile) {
        // 没有 _s 时直接传入最终的基础粗糙度、金属度和反光强度。负金属度代表按底色推导。
        float roughness = 0.6f;
        float metal = 0f;
        float reflection = 0f;
        float glare = 0f;
        if (specular) {
            reflection = Config.PBR_REFLECTION.get().floatValue() * 0.5f;
            glare = Config.PBR_GLARE_STRENGTH.get().floatValue();
        } else if (Config.PBR_FALLBACK_MATERIAL.get()) {
            roughness = profile != null && profile.roughness() >= 0f ? profile.roughness()
                    : Config.PBR_DEFAULT_ROUGHNESS.get().floatValue();
            metal = profile != null && profile.metalness() >= 0f ? Math.min(1f, profile.metalness()) : -1f;
            reflection = profile != null && profile.reflection() >= 0f ? profile.reflection()
                    : Config.PBR_DEFAULT_REFLECTION.get().floatValue();
            glare = Config.PBR_GLARE_STRENGTH.get().floatValue() * 0.6f;
        }
        float anisotropy = profile != null && profile.anisotropy() >= 0f ? profile.anisotropy()
                : Config.PBR_ANISOTROPY.get().floatValue();
        if (uMaterialProfile != null) {
            uMaterialProfile.set(Math.max(roughness, 0.045f), metal, reflection, Math.min(1f, anisotropy));
        }
        boundGlare = glare;
    }

    private static void requestSceneLights() {
        if (usedLighting) return;
        lastLightingDrawAt = System.currentTimeMillis();
        usedLighting = true;
    }

    private static void applySceneTextures(Lighting lighting, boolean firstDraw) {
        boolean ssr = lighting.hand && frameSsrStrength > 0f && sceneColorCaptured
                && sceneColorTexture != 0 && sceneDepthTexture != 0 && !isEmissionReplay()
                && !PbrBloom.isCapturingReticle();
        if (firstDraw || ssr != boundSsr) {
            setUniform(uSSRStrength, ssr ? frameSsrStrength : 0f);
            boundSsr = ssr;
        }
        if (lighting.pbr || ssr) requestSceneLights();
        if (!ssr) return;
        if (!usedSsr) {
            lastSsrConsumerAt = System.currentTimeMillis();
            setUniform(uSSRSteps, Config.PBR_SSR_STEPS.get());
            setUniform(uSSRMaxDistance, Config.PBR_SSR_MAX_DISTANCE.get().floatValue());
            setUniform(uSSRHitThickness, Config.PBR_SSR_HIT_THICKNESS.get().floatValue());
            if (uSceneSkyProjMat != null) uSceneSkyProjMat.set(SCENE_SKY_PROJECTION);
            usedSsr = true;
        }
        // 每次 clearRenderState 都会恢复纹理槽。
        RenderSystem.setShaderTexture(6, sceneColorTexture);
        RenderSystem.setShaderTexture(7, sceneDepthTexture);
    }

    static void setBlurDirection(float x, float y) {
        if (uBlurDirection != null) uBlurDirection.set(x, y);
    }

    static void setBloomStrength(float value) {
        if (uCompositeStrength != null) uCompositeStrength.set(value);
    }

    static void setWideBloomStrength(float value) {
        if (uWideStrength != null) uWideStrength.set(value);
    }

    static void setSmoothAlpha(float value) {
        if (uSmoothAlpha != null) uSmoothAlpha.set(value);
    }

    static void setHasScopeMask(int value) {
        if (uHasScopeMask != null) uHasScopeMask.set(value);
    }

    static void setSeparateBloomDepth(boolean separate) {
        setUniform(uHasSeparateBloomDepth, separate ? 1 : 0);
    }

    /** 合成 pass 的裁剪矩形(x0,y0,x1,y1 像素)与边缘淡出宽度。 */
    static void setCompositeScissor(boolean enabled, int x0, int y0, int x1, int y1, float fade) {
        if (uCompositeHasScissor != null) uCompositeHasScissor.set(enabled ? 1 : 0);
        if (!enabled) return;
        if (uCompositeScissorRect != null) uCompositeScissorRect.set((float) x0, (float) y0, (float) x1, (float) y1);
        if (uCompositeScissorFade != null) uCompositeScissorFade.set(fade);
    }

    private static void applyMaterialState(Material material, Lighting lighting,
                                           PbrMaterialProfile profile) {
        if (shader == null) {
            return;
        }
        boolean firstDraw = boundLighting == null || !PbrBloom.inLevel();
        if (firstDraw) applyFrameUniforms();
        if (firstDraw || boundLighting != lighting) applyLighting(lighting);
        applySceneTextures(lighting, firstDraw);
        boolean specular = material.specular() != null;
        boolean normal = material.normal() != null && (lighting.pbr || boundSsr);
        if (specular) RenderSystem.setShaderTexture(3, material.specular());
        if (normal) RenderSystem.setShaderTexture(4, material.normal());
        if (firstDraw || boundNormal != normal) setUniform(uHasNormal, normal ? 1 : 0);
        if (firstDraw || boundSpecular != specular) setUniform(uHasSpecular, specular ? 1 : 0);
        if (firstDraw || boundSpecular != specular || !java.util.Objects.equals(boundProfile, profile)) {
            applyProfile(specular, profile);
        }
        boundLighting = lighting;
        boundNormal = normal;
        boundSpecular = specular;
        boundProfile = profile;
        // 分划补画会暂时清零眩光，下一次绘制必须恢复。
        setUniform(uGlareStrength, lighting.pbr ? boundGlare : 0f);
        setUniform(uEmissionPass, 0);
        RenderSystem.setShader(() -> shader);
    }

    private static void bindGlareDepth() {
        var main = Minecraft.getInstance().getMainRenderTarget();
        int fbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        boolean mainTarget = fbo == main.frameBufferId;
        if (mainTarget) {
            RenderSystem.setShaderTexture(5, main.getDepthTextureId());
            setUniform(uScreenSize, (float) main.width, (float) main.height);
        }
        setUniform(uGlareDepthTest, mainTarget ? 1 : 0);
        lastDrawFramebuffer = fbo;
        lastDrawFramebufferKnown = true;
    }

    /** bindGlareDepth() 顺手记下的当前绘制 FBO, 供 draw 时复用, 省一次 GL 查询。 */
    private static int lastDrawFramebuffer = -1;
    private static boolean lastDrawFramebufferKnown;

    private static int sceneCaptureFbo = -1;
    private static boolean sceneCaptureUnavailable;
    private static VertexBuffer sceneCaptureQuad;
    static ShaderInstance sceneCaptureShader;
    private static RenderTarget skyMask;
    private static boolean skyMaskCaptured;
    private static final int[] SCENE_CAPTURE_DRAW_BUFFERS = {
            GL30.GL_COLOR_ATTACHMENT0, GL30.GL_COLOR_ATTACHMENT1};
    private static final org.joml.Matrix4f SCENE_CAPTURE_IDENTITY = new org.joml.Matrix4f();
    private static final org.joml.Matrix4f SCENE_SKY_PROJECTION = new org.joml.Matrix4f();

    private static boolean needsSceneCapture(Minecraft mc) {
        // Keep the capture alive briefly after a consumer draw, but only when a local gun
        // can actually sample it. GUI, spectator and third-person passes do not need SSR.
        if (!mc.options.getCameraType().isFirstPerson() || mc.player == null || mc.player.isSpectator()
                || mc.options.hideGui || mc.getCameraEntity() != mc.player) return false;
        if (!ssrWeapon(mc.player.getMainHandItem()) && !ssrWeapon(mc.player.getOffhandItem())) return false;
        return System.currentTimeMillis() - lastSsrConsumerAt <= 500L
                || Config.PBR_SSR_STEPS.get() > 0;
    }

    private static boolean ssrWeapon(net.minecraft.world.item.ItemStack stack) {
        return com.tacz.guns.api.item.IGun.getIGunOrNull(stack) != null
                || com.ssscript.taczfixes.common.compat.LrWeapons.supports(stack);
    }

    /** 绘云前记录无遮挡的天空，场景完成后再捕获合成后的颜色和深度。 */
    public static void onRenderLevelStage(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
        var stage = event.getStage();
        boolean beforeClouds = stage == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        if (!beforeClouds && stage != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        if (!ssrEnabled() || shader == null || sceneCaptureShader == null) {
            return;
        }
        var mc = Minecraft.getInstance();
        if (!needsSceneCapture(mc)) return;
        if (shaderPackActive()) {
            // The level event can precede Iris' final color resolve. Save the world projection now.
            if (event.getCamera().getFluidInCamera() == FogType.NONE) SCENE_SKY_PROJECTION.set(event.getProjectionMatrix());
            else SCENE_SKY_PROJECTION.zero();
            return;
        }
        if (!enabled()) return;
        var main = mc.getMainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) {
            return;
        }
        boolean skyVisible = event.getCamera().getFluidInCamera() == FogType.NONE;
        if (beforeClouds && (!skyVisible || mc.options.getCloudsType() == CloudStatus.OFF
                || mc.level == null || Float.isNaN(mc.level.effects().getCloudHeight()))) {
            return;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var viewport = stack.mallocInt(4);
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            try {
                if (beforeClouds) {
                    int width = Math.max(1, main.width / 2);
                    int height = Math.max(1, main.height / 2);
                    ensureSkyMask(width, height);
                    drawSceneCapture(main, skyMask.frameBufferId, width, height, 1);
                    skyMaskCaptured = true;
                } else if (ensureSceneCaptureTargets(main)) {
                    boolean useSkyMask = skyMaskCaptured && skyMask.width == sceneColorWidth
                            && skyMask.height == sceneColorHeight;
                    drawSceneCapture(main, sceneCaptureFbo, sceneColorWidth, sceneColorHeight, useSkyMask ? 2 : 0);
                    if (skyVisible) {
                        SCENE_SKY_PROJECTION.set(event.getProjectionMatrix());
                    } else {
                        SCENE_SKY_PROJECTION.zero();
                    }
                    sceneColorCaptured = true;
                }
            } catch (Throwable ignored) {
            } finally {
                GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
                RenderSystem.viewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
            }
        }
    }

    /** Called with the completed pack scene bound, before the gun surface pass changes any pixels. */
    static void capturePackScene(RenderTarget main) {
        if (!ssrEnabled() || sceneCaptureShader == null || !needsSceneCapture(Minecraft.getInstance())) return;
        try {
            if (ensureSceneCaptureTargets(main)) {
                drawSceneCapture(main, sceneCaptureFbo, sceneColorWidth, sceneColorHeight, 0);
                sceneColorCaptured = true;
            }
        } finally {
            main.bindWrite(true);
        }
    }

    private static void ensureSkyMask(int width, int height) {
        if (skyMask == null) {
            skyMask = new TextureTarget(width, height, false, Minecraft.ON_OSX);
        } else if (skyMask.width != width || skyMask.height != height) {
            skyMask.resize(width, height, Minecraft.ON_OSX);
        } else {
            return;
        }
        // The mask is fetched by integer texel coordinates and only uses red.
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            GlStateManager._bindTexture(skyMask.getColorTextureId());
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R8, width, height, 0,
                    GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer) null);
        } finally {
            GlStateManager._bindTexture(previousTexture);
        }
    }

    private static void drawSceneCapture(RenderTarget main, int target, int width, int height, int mode) {
        ensureSceneCaptureQuad();
        ShaderInstance previous = RenderSystem.getShader();
        int colorSlot = RenderSystem.getShaderTexture(0);
        int depthSlot = RenderSystem.getShaderTexture(1);
        int skySlot = RenderSystem.getShaderTexture(2);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        try {
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, target);
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.viewport(0, 0, width, height);
            RenderSystem.setShaderTexture(0, main.getColorTextureId());
            RenderSystem.setShaderTexture(1, main.getDepthTextureId());
            RenderSystem.setShaderTexture(2, mode == 2 ? skyMask.getColorTextureId() : 0);
            sceneCaptureShader.safeGetUniform("SkyCaptureMode").set(mode);
            RenderSystem.setShader(() -> sceneCaptureShader);
            sceneCaptureQuad.bind();
            sceneCaptureQuad.drawWithShader(SCENE_CAPTURE_IDENTITY, SCENE_CAPTURE_IDENTITY, sceneCaptureShader);
        } finally {
            VertexBuffer.unbind();
            RenderSystem.setShaderTexture(0, colorSlot);
            RenderSystem.setShaderTexture(1, depthSlot);
            RenderSystem.setShaderTexture(2, skySlot);
            RenderSystem.setShader(() -> previous);
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            if (depthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
        }
    }

    /** 半分辨率捕获目标: 颜色 RGBA8 LINEAR、打包深度 RG8 NEAREST; 两张纹理做 MRT, 一次 pass 同时写。 */
    private static boolean ensureSceneCaptureTargets(RenderTarget main) {
        if (sceneCaptureUnavailable) {
            return false;
        }
        int halfW = Math.max(1, main.width / 2);
        int halfH = Math.max(1, main.height / 2);
        if (sceneCaptureFbo >= 0 && sceneColorWidth == halfW && sceneColorHeight == halfH
                && sceneDepthWidth == halfW && sceneDepthHeight == halfH) {
            return true;
        }
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            if (sceneColorTexture == 0) {
                sceneColorTexture = com.mojang.blaze3d.platform.GlStateManager._genTexture();
            }
            com.mojang.blaze3d.platform.GlStateManager._bindTexture(sceneColorTexture);
            if (sceneColorWidth != halfW || sceneColorHeight != halfH) {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, halfW, halfH, 0,
                        GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer) null);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
                sceneColorWidth = halfW;
                sceneColorHeight = halfH;
            }
            if (sceneDepthTexture == 0) {
                sceneDepthTexture = com.mojang.blaze3d.platform.GlStateManager._genTexture();
            }
            com.mojang.blaze3d.platform.GlStateManager._bindTexture(sceneDepthTexture);
            if (sceneDepthWidth != halfW || sceneDepthHeight != halfH) {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RG8, halfW, halfH, 0,
                        GL30.GL_RG, GL11.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer) null);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
                sceneDepthWidth = halfW;
                sceneDepthHeight = halfH;
            }
            return ensureSceneCaptureFbo();
        } catch (Throwable throwable) {
            sceneCaptureUnavailable = true;
            return false;
        } finally {
            com.mojang.blaze3d.platform.GlStateManager._bindTexture(previousTexture);
        }
    }

    private static boolean ensureSceneCaptureFbo() {
        if (sceneCaptureFbo >= 0) {
            return true;
        }
        int fbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                GL11.GL_TEXTURE_2D, sceneColorTexture, 0);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT1,
                GL11.GL_TEXTURE_2D, sceneDepthTexture, 0);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            GL30.glDeleteFramebuffers(fbo);
            sceneCaptureUnavailable = true;
            return false;
        }
        GL30.glDrawBuffers(SCENE_CAPTURE_DRAW_BUFFERS);
        sceneCaptureFbo = fbo;
        return true;
    }

    private static void ensureSceneCaptureQuad() {
        if (sceneCaptureQuad != null) {
            return;
        }
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        builder.addVertex(-1, -1, 0).setUv(0, 0);
        builder.addVertex(1, -1, 0).setUv(1, 0);
        builder.addVertex(1, 1, 0).setUv(1, 1);
        builder.addVertex(-1, 1, 0).setUv(0, 1);
        sceneCaptureQuad = new VertexBuffer(VertexBuffer.Usage.STATIC);
        sceneCaptureQuad.bind();
        sceneCaptureQuad.upload(builder.buildOrThrow());
    }

    private static void releaseSceneColor() {
        if (skyMask != null) {
            skyMask.destroyBuffers();
            skyMask = null;
        }
        skyMaskCaptured = false;
        if (sceneCaptureFbo >= 0) {
            GL30.glDeleteFramebuffers(sceneCaptureFbo);
            sceneCaptureFbo = -1;
        }
        if (sceneCaptureQuad != null) {
            sceneCaptureQuad.close();
            sceneCaptureQuad = null;
        }
        sceneCaptureUnavailable = false;
        if (sceneColorTexture != 0) {
            com.mojang.blaze3d.platform.GlStateManager._deleteTexture(sceneColorTexture);
            sceneColorTexture = 0;
        }
        if (sceneDepthTexture != 0) {
            com.mojang.blaze3d.platform.GlStateManager._deleteTexture(sceneDepthTexture);
            sceneDepthTexture = 0;
        }
        sceneColorWidth = 0;
        sceneColorHeight = 0;
        sceneDepthWidth = 0;
        sceneDepthHeight = 0;
        sceneColorCaptured = false;
    }
    static CamoUniforms finishUniforms(RenderType type) {
        return type instanceof PbrType pbr ? pbr.camo : CamoUniforms.NONE;
    }

    public static boolean usesChallengeCamo(RenderType type) {
        return type instanceof PbrType pbr && pbr.camo.projected();
    }

    public static boolean isPbrType(RenderType type) {
        return type instanceof PbrType;
    }

    public static RenderType resolve(RenderType original) {
        return resolve(original, null);
    }

    public static RenderType resolve(RenderType original, ItemDisplayContext context) {
        if (!enabled() || original instanceof PbrType || original.format() != DefaultVertexFormat.NEW_ENTITY
                || !(original instanceof PbrCompositeAccessor composite)) return original;
        Lighting lighting = Lighting.forItem(context, handGeometry);
        PbrMaterialProfile profile = materialFallbackSuppression == 0 && (lighting.pbr || lighting.hand)
                ? pbrMaterialProfileForCurrentItem() : null;
        // AR flushes after the item stack has been popped. Capture the owner's style at submission.
        GunCosmetics cosmetics = camoSuppression > 0 || PbrBloom.isCapturingReticle()
                || BeamPbrRouting.isBeamType(original) ? GunCosmetics.DEFAULT
                : GunCosmetics.get(com.ssscript.taczfixes.client.util.GunRecolorManager.currentGun());
        // 绝大多数几何提交是同一个 RenderType 连续解析: 命中上一次的结果就不用再查表/建 key。
        // 动态迷彩/材质兜底抑制会改变结果, 这两类情况不走快路径。
        CamoUniforms camo = camoSuppression > 0 ? CamoUniforms.NONE : camoForCurrentItem();
        if (!lighting.pbr && !(lighting.hand && ssrEnabled()) && !Config.PBR_BLOOM.get()
                && !Config.GUN_BARREL_HEAT.get() && !cosmetics.visible() && !camo.visible()) return original;
        if (!cosmetics.visible() && !camo.visible() && camoSuppression == 0 && materialFallbackSuppression == 0) {
            if (lastResolveOriginal == original && lastResolveResult != null
                    && lastResolveLighting == lighting
                    && java.util.Objects.equals(lastResolveProfile, profile)) {
                return lastResolveResult;
            }
            RenderType resolved = TYPES.computeIfAbsent(new TypeKey(original, lighting, profile),
                    k -> resolveType(k.original(), composite, true, CamoUniforms.NONE, GunCosmetics.DEFAULT,
                            k.lighting(), k.profile()));
            lastResolveOriginal = original;
            lastResolveResult = resolved;
            lastResolveLighting = lighting;
            lastResolveProfile = profile;
            return resolved;
        }
        if (materialFallbackSuppression > 0) {
            return resolveType(original, composite, false, camo, cosmetics, lighting, null);
        }
        if (camo.visible() || cosmetics.visible()) {
            CamoKey key = new CamoKey(original, camo, cosmetics, lighting, profile);
            return CAMO_TYPES.computeIfAbsent(key,
                    k -> resolveType(k.original(), composite, true, k.camo(), k.cosmetics(),
                            k.lighting(), k.profile()));
        }
        TypeKey key = new TypeKey(original, lighting, profile);
        return TYPES.computeIfAbsent(key,
                k -> resolveType(k.original(), composite, true, camo, GunCosmetics.DEFAULT,
                        k.lighting(), k.profile()));
    }

    private static RenderType lastResolveOriginal;
    private static RenderType lastResolveResult;
    private static Lighting lastResolveLighting;
    private static PbrMaterialProfile lastResolveProfile;
    private static net.minecraft.world.item.ItemStack lastProfileStack;
    private static PbrMaterialProfile lastProfile;
    private static boolean lastProfileResolved;

    private static PbrMaterialProfile pbrMaterialProfileForCurrentItem() {
        net.minecraft.world.item.ItemStack stack =
                com.ssscript.taczfixes.client.util.GunRecolorManager.currentRenderItem();
        com.tacz.guns.api.item.IGun gun = stack == null || stack.isEmpty()
                ? null : com.tacz.guns.api.item.IGun.getIGunOrNull(stack);
        if (gun == null) {
            stack = com.ssscript.taczfixes.client.util.GunRecolorManager.currentCamoSource();
            gun = stack == null ? null : com.tacz.guns.api.item.IGun.getIGunOrNull(stack);
        }
        if (lastProfileResolved && stack == lastProfileStack) {
            return lastProfile;
        }
        lastProfileResolved = true;
        lastProfileStack = stack;
        lastProfile = null;
        if (gun == null) {
            return null;
        }
        var gunId = gun.getGunId(stack);
        if (gunId == null) {
            return null;
        }
        var dataId = com.ssscript.taczfixes.common.data.TaczFixesDataManager.resolveDataId(gunId);
        var data = com.ssscript.taczfixes.common.data.TaczFixesDataManager.get(dataId);
        var configured = data == null ? null : data.pbr_material;
        if (configured == null) {
            return null;
        }
        PbrMaterialProfile profile = new PbrMaterialProfile(
                profileValue(configured.roughness, 0.045f, 1.0f),
                profileValue(configured.metalness, 0.0f, 1.0f),
                profileValue(configured.reflection, 0.0f, 4.0f),
                profileValue(configured.anisotropy, 0.0f, 1.0f));
        lastProfile = profile.isEmpty() ? null : profile;
        return lastProfile;
    }

    private static float profileValue(Double value, float minimum, float maximum) {
        if (value == null || !Double.isFinite(value)) {
            return -1f;
        }
        return Math.max(minimum, Math.min(maximum, value.floatValue()));
    }

    public static void adjustIronView(BedrockGunModel model, ItemStack gun, Matrix4f view) {
        DynamicCamo.Entry entry = camoShader == null ? null : DynamicCamo.appliedOn(gun);
        if (entry == null || !GunArchive.BLACK_OBSIDIAN_STARS.equals(entry.id().toString())
                || !GunArchive.canSelectCamo(gun, GunArchive.BLACK_OBSIDIAN_STARS, Minecraft.getInstance().player)) return;
        FinishGeometry fit = FinishGeometry.armor(model, FinishPlacement.stockNode(gun));
        if (fit != null && fit.mount() != null && fit.mount().stock() != null) {
            BlackObsidianStarsMesh.raiseIronView(fit, view);
        }
    }

    /** 当前正在渲染的枪/配件是否挂了动态迷彩(读渲染上下文的 NBT)。 */
    private static CamoUniforms camoForCurrentItem() {
        return camoForCurrentItem(handGeometry);
    }

    private static CamoUniforms camoForCurrentItem(boolean hand) {
        GunStickers stickers = StickerRenderer.get(com.ssscript.taczfixes.client.util.GunRecolorManager.currentRenderItem());
        // 配件渲染时一律跟随它所属的枪的迷彩: 迷彩归属枪, 而不是单个配件(不再读配件自己的 NBT)。
        net.minecraft.world.item.ItemStack camoOwner =
                com.ssscript.taczfixes.client.util.GunRecolorManager.currentCamoSource();
        if (camoOwner == null) {
            camoOwner = com.ssscript.taczfixes.client.util.GunRecolorManager.currentRenderItem();
        }
        DynamicCamo.Entry entry = camoShader == null ? null : DynamicCamo.appliedOn(camoOwner);
        if (entry == null) return CamoUniforms.stickersOnly(stickers);
        ReactiveFinish finish = ReactiveFinish.find(entry.id());
        var holder = GunBarrelHeat.findRenderHolder(hand ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);
        if (finish != null && finish.legendary()
                && holder instanceof net.minecraft.world.entity.player.Player playerHolder
                && !GunArchive.canSelectCamo(camoOwner, entry.id().toString(), playerHolder)) {
            return CamoUniforms.stickersOnly(stickers);
        }
        ReactiveFinish.Motion motion = null;
        if (finish != null || entry.usesEvents()) {
            motion = ReactiveFinish.motion(finish, camoOwner, holder);
        }
        return new CamoUniforms(entry, motion, stickers,
                FinishPlacement.resolve(camoOwner, entry), finish == ReactiveFinish.STARRY_NIGHT ? StarryMoon.acquire() : null);
    }

    // The gun and its attachments share static parameters. Motion and placement are per draw.
    private static void bindCamo(DynamicCamo.Entry entry) {
        if (entry == boundCamo) return;
        setUniform(uCamoIndex, entry == null ? 0 : entry.function());
        setUniform(uCamoStrength, entry == null ? 1f : entry.strength());
        setUniform(uCamoEmissive, entry == null ? 0f : entry.emissive());
        if (entry != null) {
            setUniform(uCamoMaterial, entry.metallic(), entry.roughness());
            for (int i = 0; i < uCamoParams.length; i++) {
                float[] param = entry.params()[i];
                uCamoParams[i].set(param[0], param[1], param[2], param[3]);
            }
        }
        boundCamo = entry;
    }

    private static void applyCamoUniforms(CamoUniforms camo, boolean hand, boolean laser) {
        StickerRenderer.bind(shader, camo.stickers());
        bindCamo(camo.entry());
        // Mode 3 shares the sticker vertex layout, with XYZ coordinates in the rest pose.
        int projection = camo.entry() == null ? 0 : camo.entry().projection().shaderMode;
        setUniform(uChallengeCamo, camo.volumetric() ? 3 : projection);
        FinishPlacement placement = camo.placement();
        if (uFinishPlacement != null) {
            uFinishPlacement.set(placement.side(), placement.height(), placement.length(),
                    placement == FinishPlacement.NONE ? 0 : 1 / placement.scale());
        }
        ReactiveFinish.Motion motion = camo.motion();
        if (motion == null) return;
        if (motion.finish() == ReactiveFinish.CHERRY_SODA || motion.finish() == ReactiveFinish.ICE_AGE) requestSceneLights();
        if (motion.finish() == null) {
            setUniform(uCamoCombat, motion.killSignal(finishTick), motion.streakAt(finishTick), motion.fireSignal(finishTick));
            setUniform(uCamoHandling, motion.reloadSignal(finishTick), motion.inspectSignal(finishTick));
        } else {
            setUniform(uFinishActions, motion.killPhase(finishTick), motion.reloadPhase(finishTick), motion.inspectPhase(finishTick));
            if (motion.finish().legendary()) {
                setUniform(uCamoCombat, motion.fireSignal(finishTick), motion.evolution(finishTick), motion.chargeAt(finishTick));
                if (motion.finish().hasModel() && !laser) {
                    float retract = hand ? FinishOrnaments.aimRetraction() : 0;
                    LegendModel.bind(shader, motion, placement.mount(), retract, finishTick);
                } else if (motion.finish() == ReactiveFinish.STARRY_NIGHT) {
                    setUniform(uFinishDynamics, motion.daylight(finishTick), 0f);
                    shader.safeGetUniform("MoonFrame").set(camo.moon().frame);
                } else if (motion.finish() == ReactiveFinish.ICE_AGE) {
                    float draw = motion.ice() == null ? 1f : motion.ice().drawPhase(finishTick);
                    setUniform(uFinishDynamics, motion.daylight(finishTick), draw);
                }
            } else {
                setUniform(uFinishDynamics, motion.pulse().strength(finishTick), motion.pulse().flowOffset(finishTick));
            }
        }
    }

    // Snapshot while TaCZ still has the correct gun, attachment and shooter on its render stacks.
    record PackSurface(Material material, CamoUniforms camo, PbrMaterialProfile profile,
                       Lighting lighting) {
        boolean emitsLight() {
            return material.emissive() || camo.emissive() > 0f || camo.stickers().glowing();
        }

        void bind(int style) {
            activateProgram(camo);
            applyMaterialState(material, lighting, profile);
            applyCamoUniforms(camo, lighting.hand, false);
            setUniform(uPackPass, 1);
            setUniform(uCosmeticId, style);
        }
    }

    static PackSurface packSurface(ResourceLocation base, ItemDisplayContext context) {
        Lighting lighting = Lighting.forItem(context, context.firstPerson());
        Material surface = material(base);
        if (surface == null) surface = new Material(null, null, false);
        PbrMaterialProfile profile = materialFallbackSuppression == 0 && (lighting.pbr || lighting.hand)
                ? pbrMaterialProfileForCurrentItem() : null;
        return new PackSurface(surface, camoForCurrentItem(lighting.hand), profile, lighting);
    }

    static void beginPackSurface(RenderTarget main) {
        activateShader(baseShader);
        pushEmissionBlendOverride();
        setUniform(uPackPass, 1);
        setUniform(uClipLaserToScope, 0);
        setUniform(uGlareDepthTest, 0);
        setUniform(uScreenSize, (float) main.width, (float) main.height);
        // The resolved scene supplies illumination and depth in place of overlay and lightmap.
        RenderSystem.setShaderTexture(1, main.getColorTextureId());
        RenderSystem.setShaderTexture(2, main.getDepthTextureId());
    }

    static void bindPackBeam() {
        activateShader(baseShader);
        setUniform(uPackPass, 2);
        setUniform(uCosmeticId, 0);
        setUniform(uEmissionStrength, Config.PBR_EMISSION.get().floatValue());
    }

    static void endPackSurface() {
        activateShader(baseShader);
        setUniform(uPackPass, 0);
        popEmissionBlendOverride();
    }

    private static RenderType resolveType(RenderType original, PbrCompositeAccessor composite,
                                          boolean allowFallback, CamoUniforms camo, GunCosmetics cosmetics,
                                          Lighting lighting, PbrMaterialProfile profile) {
        var textureState = ((PbrStateAccessor) (Object) composite.taczfixes$pbrState()).taczfixes$pbrTexture();
        var texture = ((PbrTextureAccessor) textureState).taczfixes$pbrTextureLocation();
        if (texture.isEmpty()) return original;
        ResourceLocation base = com.ssscript.taczfixes.client.util.GunRecolorManager.sourceOf(texture.get());
        Material material = material(base);
        if (allowFallback && material != null && material.specular() == null && material.normal() == null) {
            ResourceLocation own = com.ssscript.taczfixes.client.util.GunRecolorManager.currentBaseTexture();
            if (own != null && !own.equals(base)) {
                Material ownMaterial = material(own);
                if (ownMaterial != null && (ownMaterial.specular() != null || ownMaterial.normal() != null)) {
                    material = ownMaterial;
                }
            }
        }
        return material == null ? original : new PbrType(original, material, camo, cosmetics, lighting, profile);
    }

    private static Material material(ResourceLocation base) {
        return MATERIALS.computeIfAbsent(base, PbrRenderer::findMaterial).orElse(null);
    }

    private static Optional<Material> findMaterial(ResourceLocation base) {
        String path = base.getPath();
        if (!path.endsWith(".png")) return Optional.empty();
        String stem = path.substring(0, path.length() - 4);
        ResourceLocation specular = ResourceLocation.fromNamespaceAndPath(base.getNamespace(), stem + "_s.png");
        ResourceLocation normal = ResourceLocation.fromNamespaceAndPath(base.getNamespace(), stem + "_n.png");
        var resources = Minecraft.getInstance().getResourceManager();
        ResourceLocation specularLocation = resources.getResource(specular).isPresent() ? specular : null;
        return Optional.of(new Material(specularLocation,
                resources.getResource(normal).isPresent() ? normal : null,
                specularLocation != null && hasEmissionPixels(specularLocation)));
    }

    /**
     * LabPBR 的 _s 贴图 alpha 通道是自发光强度: 0 与 255 都表示不发光, 1~254 才会发光。
     * 扫一遍贴图判断这张材质是否可能产生泛光, 用来在没有自发光内容的枪上完全跳过泛光链路。
     * 结果随 {@link Material} 缓存(每张贴图只扫一次), 不在渲染循环里做。
     */
    private static boolean hasEmissionPixels(ResourceLocation texture) {
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(texture);
            if (resource.isEmpty()) {
                return false;
            }
            try (var input = resource.get().open();
                 com.mojang.blaze3d.platform.NativeImage image =
                         com.mojang.blaze3d.platform.NativeImage.read(
                                 com.mojang.blaze3d.platform.NativeImage.Format.RGBA, input)) {
                // 与 GunTransparency 相同的取 alpha 方式(渲染线程上一次性执行, 随后随 Material 缓存)。
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int alpha = image.getPixelRGBA(x, y) >>> 24;
                        if (alpha > 0 && alpha < 255) {
                            return true;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // 读不出来就当没有自发光: 宁可少一层泛光也不要出错。
        }
        return false;
    }

    static void drawOpacityLayer(ShaderInstance layer) {
        ensureSceneCaptureQuad();
        RenderSystem.setShader(() -> layer);
        sceneCaptureQuad.bind();
        sceneCaptureQuad.drawWithShader(SCENE_CAPTURE_IDENTITY, SCENE_CAPTURE_IDENTITY, layer);
    }

    static RenderType opacityType(RenderType original, ItemDisplayContext context) {
        RenderType resolved = resolve(original, context);
        if (resolved instanceof PbrType pbr) {
            if (pbr.opacityVariant == null) {
                pbr.opacityVariant = new PbrType(original, pbr.material, pbr.camo, pbr.cosmetics,
                        pbr.lighting, pbr.profile);
                pbr.opacityVariant.opacity = true;
            }
            return pbr.opacityVariant;
        }
        PbrType plain = new PbrType(original, new Material(null, null, false), CamoUniforms.NONE,
                GunCosmetics.DEFAULT, Lighting.UNLIT, null);
        plain.opacity = true;
        return plain;
    }

    static final class PbrType extends RenderType {
        private boolean opacity;
        private PbrType opacityVariant;

        void prepareOpacity(int pass) {
            activateProgram(camo);
            if (enabled() && pass != 2) {
                applyMaterialState(material, lighting, profile);
                bindGlareDepth();
                applyAppearance();
            }
            setUniform(uClipLaserToScope, 0);
            setUniform(uEmissionPass, 0);
            shader.safeGetUniform("OpacityPass").set(pass);
            shader.safeGetUniform("PlainLighting").set(enabled() ? 0 : 1);
            shader.setSampler("GunOpacityMask", pass == 3 ? GunOpacity.maskTexture() : 0);
            RenderSystem.setShader(() -> shader);
        }

        private void applyLaserScopeMask() {
            int mask = laser && lighting.hand ? PbrBloom.scopeMaskTexture() : 0;
            if (mask != 0) {
                shader.setSampler("LaserScopeMask", mask);
            }
            setUniform(uClipLaserToScope, mask != 0 ? 1 : 0);
        }

        private final RenderType original;
        private final boolean laser;
        private final Material material;
        private final CamoUniforms camo;
        private final GunCosmetics cosmetics;
        private final Lighting lighting;
        private final PbrMaterialProfile profile;
        /** 本次加速绘制里是否开着发光 MRT(在 clearRenderState() 里恢复)。 */
        private boolean acceleratedEmissionWrite;
        private int verifiedGeneration;
        private long nextProbeFrame;
        /** 加速绘制前保存的纹理槽 3/4/5/6/7: 主绘制绑定了枪械贴图/主深度, 结束后必须还回去。 */
        private boolean texturesSaved;
        private int savedSpecularSlot, savedNormalSlot, savedDepthSlot, savedSceneSlot, savedSceneDepthSlot;

        PbrType(RenderType original, Material material, CamoUniforms camo, GunCosmetics cosmetics,
                Lighting lighting, PbrMaterialProfile profile) {
            super("taczfixes_pbr", original.format(), original.mode(), original.bufferSize(),
                    original.affectsCrumbling(), original.sortOnUpload(), original::setupRenderState, original::clearRenderState);
            this.original = original;
            this.laser = BeamPbrRouting.isBeamType(original);
            this.material = material;
            this.camo = camo;
            this.cosmetics = cosmetics;
            this.lighting = lighting;
            this.profile = profile;
        }

        @Override public Optional<RenderType> outline() { return original.outline(); }

        private boolean emitsLight() {
            return material.emissive() || camo.emissive() > 0f || camo.stickers().glowing() || cosmetics.visible();
        }

        private void applyAppearance() {
            applyCamoUniforms(camo, lighting.hand, laser);
            setUniform(uCosmeticId, GunEffectPalette.idFor(cosmetics));
        }

        @Override
        public void setupRenderState() {
            activateProgram(camo);
            original.setupRenderState();
            if (isAcceleratedPbrPass() && !PbrBloom.isCapturingReticle()) {
                // 主绘制会绑定枪械贴图(3/4)、主深度(5)、场景色/深度(6/7): 先记下旧值, clearRenderState() 里还回去。
                savedSpecularSlot = RenderSystem.getShaderTexture(3);
                savedNormalSlot = RenderSystem.getShaderTexture(4);
                savedDepthSlot = RenderSystem.getShaderTexture(5);
                savedSceneSlot = RenderSystem.getShaderTexture(6);
                savedSceneDepthSlot = RenderSystem.getShaderTexture(7);
                texturesSaved = true;
                applyMaterialState(material, lighting, profile);
                bindGlareDepth();
                applyLaserScopeMask();
                applyAppearance();
                // AR 的 drawBuffers 会在 setupRenderState() 之后紧接着 drawElements():
                // 这里把发光 MRT 打开, 主绘制一次就同时写出泛光光源, 不用再补画整遍几何。
                acceleratedEmissionWrite = false;
                if (emitsLight()) {
                    markEmissionSource();
                }
                if (PbrBloom.canCapture()) {
                    int fbo = lastDrawFramebufferKnown ? lastDrawFramebuffer
                            : GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
                    boolean mainTarget = fbo == Minecraft.getInstance().getMainRenderTarget().frameBufferId;
                    acceleratedEmissionWrite = PbrBloom.beginEmissionWrite(mainTarget);
                    if (acceleratedEmissionWrite) {
                        emissionBoundsUnknown = true;
                        beginEmissionProbe(this);
                    } else {
                        verifiedGeneration = 0;
                    }
                }
            } else {
                bindGlareDepth();
            }
        }

        /** AR 绘制结束后(或普通路径 draw() 收尾时)恢复单颜色附件与纹理槽。 */
        @Override
        public void clearRenderState() {
            if (acceleratedEmissionWrite) {
                if (probeOwner == this) finishEmissionProbe();
                acceleratedEmissionWrite = false;
                PbrBloom.endEmissionWrite();
            }
            if (texturesSaved) {
                texturesSaved = false;
                RenderSystem.setShaderTexture(3, savedSpecularSlot);
                RenderSystem.setShaderTexture(4, savedNormalSlot);
                RenderSystem.setShaderTexture(5, savedDepthSlot);
                RenderSystem.setShaderTexture(6, savedSceneSlot);
                RenderSystem.setShaderTexture(7, savedSceneDepthSlot);
            }
            original.clearRenderState();
        }

        @Override
        public void draw(MeshData data) {
            if (data == null) return;
            if (mesh == null) mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
            // 纹理槽的"旧值"必须在 setupRenderState() 之前读: 它会把 slot5 绑成主深度。
            int mainFbo = Minecraft.getInstance().getMainRenderTarget().frameBufferId;
            int previousFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            boolean mainTarget = previousFbo == mainFbo;
            boolean ssrActive = sceneColorCaptured && Config.PBR_SSR.get()
                    && Config.PBR_SSR_STRENGTH.get() > 0.0D;
            // 只保存本 draw 真正会改动的纹理槽位。
            int specularSlot = material.specular() != null ? RenderSystem.getShaderTexture(3) : 0;
            int normalSlot = material.normal() != null ? RenderSystem.getShaderTexture(4) : 0;
            int depthSlot = mainTarget ? RenderSystem.getShaderTexture(5) : 0;
            int sceneSlot = ssrActive ? RenderSystem.getShaderTexture(6) : 0;
            int sceneDepthSlot = ssrActive ? RenderSystem.getShaderTexture(7) : 0;
            setupRenderState();
            ShaderInstance previous = RenderSystem.getShader();
            try {
                // Read vertices before upload and use the matrices installed by setupRenderState().
                if (cosmetics.visible()) GunEffectPalette.idFor(cosmetics);
                boolean geometryEmitted = enabled() && analyzeEmissionGeometry(data, emitsLight());
                if (geometryEmitted) {
                    markEmissionSource();
                }
                VertexBuffer retained = opacity && mainTarget ? GunOpacity.retain(this, geometryEmitted) : null;
                if (retained != null) {
                    retained.bind();
                    retained.upload(data);
                    prepareOpacity(1);
                    boolean write = geometryEmitted && PbrBloom.beginEmissionWrite(true);
                    try {
                        retained.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);
                    } finally {
                        if (write) PbrBloom.endEmissionWrite();
                        shader.safeGetUniform("OpacityPass").set(0);
                        shader.safeGetUniform("PlainLighting").set(0);
                    }
                    return;
                }
                mesh.bind();
                mesh.upload(data);
                if (!enabled()) {
                    mesh.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), previous);
                    return;
                }
                applyMaterialState(material, lighting, profile);
                applyLaserScopeMask();
                applyAppearance();

                if (PbrBloom.isCapturingReticle()) {
                    if (geometryEmitted) {
                        setUniform(uGlareStrength, 0.0f);
                        setUniform(uGlareDepthTest, 0);
                        setUniform(uEmissionPass, 1);
                        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
                        pushEmissionBlendOverride();
                        try {
                            PbrBloom.bindReticleEmission();
                            mesh.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);
                            PbrBloom.markReticleEmission();
                        } finally {
                            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
                            popEmissionBlendOverride();
                            setUniform(uEmissionPass, 0);
                        }
                    }
                } else if (!emissionReplay) {
                    // MRT: 主绘制同一遍着色同时把发光写进主目标的第二颜色附件, 不再单独重画一遍几何。
                    boolean emissionWrite = geometryEmitted
                            && PbrBloom.beginEmissionWrite(mainTarget);
                    try {
                        mesh.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);
                    } finally {
                        if (emissionWrite) {
                            PbrBloom.endEmissionWrite();
                        }
                    }
                    if (!emissionWrite && geometryEmitted && mainTarget
                            && PbrBloom.mrtUnavailable() && PbrBloom.beginFallbackCapture()) {
                        try {
                            drawEmissionFallback(shader);
                        } finally {
                            com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, previousFbo);
                        }
                    }
                } else if (geometryEmitted && mainTarget && PbrBloom.beginFallbackCapture()) {
                    // 加速渲染时主绘制被跳过, 这里补画一次发光(只写发光目标, 不碰主画面)。
                    try {
                        drawEmissionFallback(shader);
                    } finally {
                        com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, previousFbo);
                    }
                }            } finally {
                VertexBuffer.unbind();
                if (material.specular() != null) RenderSystem.setShaderTexture(3, specularSlot);
                if (material.normal() != null) RenderSystem.setShaderTexture(4, normalSlot);
                if (mainTarget) RenderSystem.setShaderTexture(5, depthSlot);
                if (ssrActive) {
                    RenderSystem.setShaderTexture(6, sceneSlot);
                    RenderSystem.setShaderTexture(7, sceneDepthSlot);
                }
                RenderSystem.setShader(() -> previous);
                clearRenderState();
            }
        }

    }

        /** 只写发光目标的补画(MRT 不可用时 / 加速渲染主绘制被跳过时)。 */
        private static void drawEmissionFallback(ShaderInstance shader) {
            boolean blendWas = GL11.glIsEnabled(GL11.GL_BLEND);
            boolean depthTestWas = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
            int depthFuncWas = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
            boolean stencilWas = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
            try {
                RenderSystem.depthMask(true);
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(GL11.GL_LEQUAL);
                GL11.glDisable(GL11.GL_STENCIL_TEST);
                pushEmissionBlendOverride();
                setUniform(uEmissionPass, 1);
                mesh.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);
            } finally {
                setUniform(uEmissionPass, 0);
                popEmissionBlendOverride();
                if (blendWas) {
                    RenderSystem.enableBlend();
                } else {
                    RenderSystem.disableBlend();
                }
                if (depthTestWas) {
                    RenderSystem.enableDepthTest();
                } else {
                    RenderSystem.disableDepthTest();
                }
                RenderSystem.depthFunc(depthFuncWas);
                RenderSystem.depthMask(depthMask);
                if (stencilWas) {
                    GL11.glEnable(GL11.GL_STENCIL_TEST);
                } else {
                    GL11.glDisable(GL11.GL_STENCIL_TEST);
                }
            }
        }

    private PbrRenderer() {}
}
