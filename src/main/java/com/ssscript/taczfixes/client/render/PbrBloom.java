package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.client.util.refit.ScopeSwitchState;
import com.ssscript.taczfixes.client.handler.AimSwayHandler;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.system.MemoryStack;


/**
 * 枪械自发光泛光(MRT 实现)。
 *
 * <p>发光不再单独画一遍几何: PBR 着色器在主绘制时把 {@code glow + glare} 和发光像素深度
 * 写进主渲染目标的第二/第三颜色附件(全分辨率), 泛光链路只做遮罩、模糊和合成:</p>
 * <ol>
 *   <li>PBR 主绘制: 同一次着色同时写出主颜色、发光颜色、发光像素的打包深度;</li>
 *   <li>可见性遮罩: 用发光深度和最终场景深度比较, 被后画的前景(第一人称手臂、瞄具玻璃等)挡住的部分
 *       不参与泛光, 所以手臂能挡住泛光;</li>
 *   <li>金字塔高斯: 遮罩结果在半分辨率/四分之一分辨率上模糊(光晕是低频信号, 与全分辨率模糊一致),
 *       最后全分辨率合成。</li>
 * </ol>
 */
public final class PbrBloom {
    private static RenderTarget emission, emissionDepth, masked, narrowA, narrowB, wideA, wideB, scopeMask;
    private static RenderTarget smoothNarrow, smoothWide;
    private static RenderTarget reticleEmission;
    private static RenderTarget particleLayer, particleState, nextParticleState;
    private static long lastParticleMillis = -1;
    private static long lastParticleFrame;
    private static final int[] particleBounds = new int[4];
    private static final int[] previousParticleBounds = new int[4];
    private static long boundsSecond;
    private static boolean useParticleBounds;
    private static boolean capturingReticle, reticleDirty;
    private static int reticleStencil;
    private static VertexBuffer quad, maskQuad;
    private static boolean active, dirty, scopeMaskValid;
    private static boolean thirdPerson;
    private static boolean shaderPackEffects;
    private static boolean bloomEnabled;
    private static RenderTarget packSurface;
    private static final int[] PACK_DRAW_BUFFERS = {
            GL30.GL_COLOR_ATTACHMENT2, GL30.GL_COLOR_ATTACHMENT0, GL30.GL_COLOR_ATTACHMENT1};
    /** 当前是否处于"发光 MRT 写入"状态(beginEmissionWrite 与 endEmissionWrite 之间)。 */
    private static boolean emissionWriteActive;
    private static final Matrix4f IDENTITY = new Matrix4f();

    /** 宽层高斯核相对窄层的倍数。旧实现是"窄层结果再乘 2.4 倍半径", 总 sigma = sqrt(1 + 2.4^2) ≈ 2.6。 */
    private static final float WIDE_SIGMA_FACTOR = 2.6f;

    /** 发光附件当前挂在哪个主 FBO 上(主目标重建后需要重新挂)。 */
    private static int attachedFrameBufferId = -1;
    /** MRT 不可用时(驱动/FBO 不完整)退回"单独补画一次发光", 保证不崩、不丢泛光。 */
    private static boolean mrtUnavailable;
    private static int fallbackFbo = -1;
    private static boolean fallbackUnavailable;

    private static final int[] MRT_DRAW_BUFFERS = {
            GL30.GL_COLOR_ATTACHMENT0, GL30.GL_COLOR_ATTACHMENT1, GL30.GL_COLOR_ATTACHMENT2};
    private static final int[] FALLBACK_DRAW_BUFFERS = {
            GL30.GL_COLOR_ATTACHMENT0, GL30.GL_COLOR_ATTACHMENT1};
    private static final int[] SINGLE_DRAW_BUFFER = {GL30.GL_COLOR_ATTACHMENT0};

    /** 泛光链路隔帧更新: 光环是低频信号, 30Hz 更新几乎看不出, 但整条链路(含发光 MRT 写入)开销减半。 */
    private static boolean buildThisFrame;
    private static boolean chainValid;
    private static boolean smoothValid;
    private static long bloomFrameCounter;

    public static void beginFrame() {
        PbrRenderer.beginFrame();
        IceMist.beginFrame();
        active = true;
        dirty = false;
        scopeMaskValid = false;
        reticleDirty = false;
        boolean worldView = !Minecraft.getInstance().options.getCameraType().isFirstPerson();
        useParticleBounds = false;
        if (thirdPerson != worldView) {
            lastParticleMillis = -1;
            chainValid = false;
            smoothValid = false;
        }
        thirdPerson = worldView;
        // 上一帧若因异常没走到 endEmissionWrite, 这里兜底复位, 避免残留的"发光写入中"状态。
        emissionWriteActive = false;
        int interval = Math.max(1, Config.PBR_BLOOM_UPDATE_INTERVAL.get());
        buildThisFrame = (bloomFrameCounter++ % interval) == 0L || thirdPerson;
        bloomEnabled = bloomReady();
        if (!bloomEnabled && masked != null) releaseBlurTargets();
        boolean pack = PbrRenderer.shaderPackActive() && PbrRenderer.shader != null
                && PbrRenderer.compositeShader != null;
        if (pack != shaderPackEffects) {
            release();
            shaderPackEffects = pack;
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
        ShaderPackGunEffects.beginFrame(pack, bloomEnabled);
    }

    static boolean inLevel() {
        return active;
    }

    static boolean configured() {
        return active && PbrRenderer.enabled() && PbrRenderer.compositeShader != null
                && (bloomEnabled || GunEffectPalette.hasStyles());
    }

    static boolean directBloom() {
        return active && PbrRenderer.enabled() && bloomEnabled;
    }

    private static boolean bloomReady() {
        return Config.PBR_BLOOM.get()
                && Config.PBR_BLOOM_STRENGTH.get() > 0
                && PbrRenderer.blurShader != null && PbrRenderer.compositeShader != null
                && PbrRenderer.maskShader != null;
    }

    /**
     * 本帧是否值得跑泛光链路: 配置就绪, 且这一帧真的画了自发光内容。
     * 没有自发光(枪身没有 *_illuminated 骨骼、_s 贴图 alpha 全 0/255、没有镭射/曳光/发光迷彩)时,
     * 第二/第三颜色附件不启用、遮罩/模糊/合成全部跳过, 不产生任何额外开销。
     */
    public static boolean canCapture() {
        return configured() && PbrRenderer.hasEmissionSource();
    }

    /**
     * 主绘制前调用: 让接下来这次绘制同时写出"发光颜色 + 发光深度"(绑定到主目标的第二/第三颜色附件)。
     * 不需要时返回 false, 调用方按普通单目标绘制即可。
     */
    public static boolean beginEmissionWrite(boolean mainTarget) {
        if (!mainTarget || !canCapture()) {
            return false;
        }
        var main = Minecraft.getInstance().getMainRenderTarget();
        ensureTargets(main);
        if (!ensureAttached(main)) {
            return false;
        }
        if (!dirty) {
            clearEmissionTargets(main);
            dirty = true;
        }
        GL30.glDrawBuffers(MRT_DRAW_BUFFERS);
        // 发光深度附件(draw buffer 2)必须"替换"写入: 镭射/曳光等透明发光几何用加法混合绘制,
        // 若跟着混合, 24 位打包深度会被相邻面片累加(饱和到 1), 遮罩就认为该处光源比整个场景还远,
        // 整块泛光被丢弃(镭射不再泛光)。颜色附件 0/1 的混合保持不变。
        emissionWriteActive = true;
        disableEmissionDepthBlend();
        return true;
    }

    /** 主绘制后调用: 恢复单颜色附件绘制状态。 */
    public static void endEmissionWrite() {
        emissionWriteActive = false;
        // 恢复默认的按索引混合状态, 供下一次 MRT 写入/其它模组使用。
        try {
            GL30.glEnablei(GL11.GL_BLEND, 2);
        } catch (Throwable ignored) {
            // 驱动不支持按索引开关混合时忽略: 上面的状态本来也是默认值。
        }
        GL30.glDrawBuffers(SINGLE_DRAW_BUFFER);
    }

    private static void disableEmissionDepthBlend() {
        try {
            GL30.glDisablei(GL11.GL_BLEND, 2);
        } catch (Throwable ignored) {
            // 按索引开关混合是 GL 3.0 核心功能, 正常驱动不会失败; 失败时退化为旧行为(只是泛光判定偏保守)。
        }
    }

    /**
     * {@link ShaderInstance#apply()} 会按着色器 JSON 的 blend 配置重新打开全局混合(对所有 draw buffer 生效),
     * 所以发光 MRT 期间每次 shader apply 之后都要重新关掉发光深度附件的混合。
     */
    public static void applyEmissionDepthBlendFix() {
        if (!emissionWriteActive) {
            return;
        }
        disableEmissionDepthBlend();
    }

    /** MRT 是否不可用(驱动/FBO 不完整等); 不可用时退回单独补画一次发光。 */
    public static boolean mrtUnavailable() {
        return mrtUnavailable;
    }

    /**
     * 加速渲染补画(AR 加速时主绘制被跳过, 没有 MRT 写入)、或 MRT 不可用时的补画: 绑定补画 FBO,
     * 只把发光颜色和发光深度画进两个附件, 不碰主画面。
     */
    public static boolean beginFallbackCapture() {
        if (!canCapture()) return false;
        return bindFallbackTarget();
    }

    private static boolean bindFallbackTarget() {
        var main = Minecraft.getInstance().getMainRenderTarget();
        ensureTargets(main);
        if (!dirty) {
            clearEmissionTargets(main);
            dirty = true;
        }
        if (!ensureFallbackFbo()) {
            return false;
        }
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fallbackFbo);
        GL30.glDrawBuffers(shaderPackEffects ? PACK_DRAW_BUFFERS : FALLBACK_DRAW_BUFFERS);
        if (shaderPackEffects) GL30.glClearBufferfv(GL11.GL_COLOR, 0, CLEAR_COLOR);
        return true;
    }

    private static void clearEmissionTargets(RenderTarget main) {
        // 用各自的 FBO 清色+深度, 再把主目标绑回来。
        emission.bindWrite(true);
        emission.clear(Minecraft.ON_OSX);
        emissionDepth.bindWrite(true);
        emissionDepth.clear(Minecraft.ON_OSX);
        main.bindWrite(true);
    }

    private static void ensureTargets(RenderTarget main) {
        if (emission != null && emission.width == main.width && emission.height == main.height) return;
        releaseTargets();
        emission = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        emission.setClearColor(0, 0, 0, 0);
        emission.setFilterMode(GL11.GL_LINEAR);
        emissionDepth = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
        emissionDepth.setClearColor(0, 0, 0, 0);
        emissionDepth.setFilterMode(GL11.GL_NEAREST);
        if (shaderPackEffects) {
            packSurface = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
            packSurface.setFilterMode(GL11.GL_NEAREST);
        }
    }

    private static void ensureBlurTargets(RenderTarget main) {
        int halfW = scaledSize(main.width, narrowScale());
        int halfH = scaledSize(main.height, narrowScale());
        int quarterW = scaledSize(main.width, wideScale());
        int quarterH = scaledSize(main.height, wideScale());
        if (masked != null && masked.width == halfW && masked.height == halfH
                && wideA.width == quarterW && wideA.height == quarterH) return;
        releaseBlurTargets();
        // 可见性遮罩按"窄层"分辨率(默认半分辨率)做: 泛光本身是低频信号, 遮罩边缘略粗看不出,
        // 但遮罩 pass 的像素数和写带宽直接降到 1/4。
        masked = new TextureTarget(halfW, halfH, false, Minecraft.ON_OSX);
        masked.setClearColor(0, 0, 0, 0);
        masked.setFilterMode(GL11.GL_LINEAR);
        narrowA = new TextureTarget(halfW, halfH, false, Minecraft.ON_OSX);
        narrowB = new TextureTarget(halfW, halfH, false, Minecraft.ON_OSX);
        wideA = new TextureTarget(quarterW, quarterH, false, Minecraft.ON_OSX);
        wideB = new TextureTarget(quarterW, quarterH, false, Minecraft.ON_OSX);
        smoothNarrow = new TextureTarget(halfW, halfH, false, Minecraft.ON_OSX);
        smoothWide = new TextureTarget(quarterW, quarterH, false, Minecraft.ON_OSX);
        RenderTarget[] targets = {masked, narrowA, narrowB, wideA, wideB, smoothNarrow, smoothWide};
        for (RenderTarget target : targets) {
            target.setClearColor(0, 0, 0, 0);
            target.setFilterMode(GL11.GL_LINEAR);
        }
        // Keep color and its weighted depth precise after filtering thin beams.
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            for (RenderTarget target : new RenderTarget[]{masked, narrowA, narrowB, wideA, wideB}) {
                GlStateManager._bindTexture(target.getColorTextureId());
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, target.width, target.height, 0,
                        GL11.GL_RGBA, GL11.GL_FLOAT, (java.nio.ByteBuffer) null);
            }
        } finally {
            GlStateManager._bindTexture(previousTexture);
        }
    }

    /** 把发光颜色/发光深度挂到主 FBO 的 COLOR_ATTACHMENT1/2 上(主目标重建后自动重挂)。 */
    private static boolean ensureAttached(RenderTarget main) {
        if (mrtUnavailable || emission == null || emissionDepth == null) {
            return false;
        }
        if (attachedFrameBufferId == main.frameBufferId) {
            return true;
        }
        try {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.frameBufferId);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT1,
                    GL11.GL_TEXTURE_2D, emission.getColorTextureId(), 0);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT2,
                    GL11.GL_TEXTURE_2D, emissionDepth.getColorTextureId(), 0);
            int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                detachFromMainTarget();
                mrtUnavailable = true;
                return false;
            }
            attachedFrameBufferId = main.frameBufferId;
            return true;
        } catch (Throwable throwable) {
            mrtUnavailable = true;
            return false;
        }
    }

    /** 补画 FBO: COLOR0 = 发光颜色, COLOR1 = 发光打包深度, 深度附件用发光目标的深度。 */
    private static boolean ensureFallbackFbo() {
        if (fallbackFbo >= 0) {
            return true;
        }
        if (fallbackUnavailable || emission == null || emissionDepth == null) {
            return false;
        }
        int previous = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            int fbo = GL30.glGenFramebuffers();
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                    GL11.GL_TEXTURE_2D, emission.getColorTextureId(), 0);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT1,
                    GL11.GL_TEXTURE_2D, emissionDepth.getColorTextureId(), 0);
            if (packSurface != null) {
                GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT2,
                        GL11.GL_TEXTURE_2D, packSurface.getColorTextureId(), 0);
            }
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                    GL11.GL_TEXTURE_2D, emission.getDepthTextureId(), 0);
            int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                GL30.glDeleteFramebuffers(fbo);
                fallbackUnavailable = true;
                return false;
            }
            GL30.glDrawBuffers(FALLBACK_DRAW_BUFFERS);
            fallbackFbo = fbo;
            return true;
        } catch (Throwable throwable) {
            fallbackUnavailable = true;
            return false;
        } finally {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
        }
    }

    /** 窄层缓冲相对主分辨率的比例(0.5 × 质量系数)。 */
    private static double narrowScale() {
        return 0.5D * quality();
    }

    /** 宽层缓冲相对主分辨率的比例(0.25 × 质量系数)。 */
    private static double wideScale() {
        return 0.25D * quality();
    }

    private static double quality() {
        double value = Config.PBR_BLOOM_RESOLUTION.get();
        if (value > 1.0D) value = 1.0D;
        if (value < 0.25D) value = 0.25D;
        return value;
    }

    private static int scaledSize(int mainSize, double scale) {
        return Math.max(1, (int) Math.round(mainSize * scale));
    }

    public static void beforeHandDepthClear() {
        // Iris renders both hands inside the level pass. Vanilla clears their shared depth here.
        if (thirdPerson || shaderPackEffects) {
            endFrame();
        } else {
            // Remote guns must use the world depth before it is cleared for the hands.
            IceMist.flush();
        }
    }

    public static void endFrame() {
        if (!active) return;
        try {
            if (shaderPackEffects) {
                if (!ShaderPackGunEffects.finishCapture()) {
                    chainValid = smoothValid = false;
                    return;
                }
            }
            composite();
            IceMist.flush();
        } finally {
            active = false;
            dirty = false;
        }
    }

    private static final int[] SCISSOR_RECT = new int[4];
    private static final float[] CLEAR_COLOR = {0f, 0f, 0f, 0f};
    private static final java.nio.IntBuffer SCISSOR_BOX = BufferUtils.createIntBuffer(4);
    private static boolean scissorActive;
    private static boolean scissorWasEnabled;
    /** 裁剪矩形相对发光包围盒的膨胀量(主分辨率像素): 覆盖两级模糊尾巴。 */
    private static float scissorMarginPixels = 96f;

    /** 开始把泛光 pass 限制在发光包围盒内; 恢复逻辑在 composite() 的 finally 里。 */
    private static void beginPassScissor() {
        scissorWasEnabled = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        if (scissorWasEnabled) {
            SCISSOR_BOX.clear();
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, SCISSOR_BOX);
        }
        scissorActive = true;
    }

    private static void endPassScissor() {
        if (!scissorActive) {
            return;
        }
        scissorActive = false;
        if (scissorWasEnabled) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(SCISSOR_BOX.get(0), SCISSOR_BOX.get(1), SCISSOR_BOX.get(2), SCISSOR_BOX.get(3));
        } else {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }

    private static boolean findPassScissor(RenderTarget target) {
        if (shaderPackEffects) return false;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (useParticleBounds) {
            int left = Math.min(particleBounds[0], previousParticleBounds[0]);
            int bottom = Math.min(particleBounds[1], previousParticleBounds[1]);
            int right = Math.max(particleBounds[2], previousParticleBounds[2]);
            int top = Math.max(particleBounds[3], previousParticleBounds[3]);
            if (left == 0 && bottom == 0 && right == main.width && top == main.height) return false;
            SCISSOR_RECT[0] = left * target.width / main.width;
            SCISSOR_RECT[1] = bottom * target.height / main.height;
            SCISSOR_RECT[2] = (right * target.width + main.width - 1) / main.width - SCISSOR_RECT[0];
            SCISSOR_RECT[3] = (top * target.height + main.height - 1) / main.height - SCISSOR_RECT[1];
            return true;
        }
        return main != null && PbrRenderer.emissionScissorRect(target.width, target.height,
                main.width, main.height, scissorMarginPixels, SCISSOR_RECT);
    }

    private static void enablePassScissor() {
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(SCISSOR_RECT[0], SCISSOR_RECT[1], SCISSOR_RECT[2], SCISSOR_RECT[3]);
    }

    public static void composite() {
        if (!shaderPackEffects && !canCapture()) {
            chainValid = smoothValid = dirty = false;
            return;
        }
        if (thirdPerson && !dirty && !shaderPackEffects) return;
        int scopeTexture = scopeMaskTexture();
        if (scopeTexture != 0) smoothValid = false;
        boolean blur = bloomEnabled && (!shaderPackEffects || ShaderPackGunEffects.hasEmission());
        if (!blur) chainValid = smoothValid = false;
        boolean drawReticle = blur && scopeTexture != 0 && reticleDirty;
        if (GunEffectPalette.prepare()) {
            lastParticleMillis = -1;
            chainValid = smoothValid = false;
        }
        boolean build = blur && (buildThisFrame || !chainValid || scopeTexture != 0) && (dirty || shaderPackEffects);
        boolean drawScene = shaderPackEffects || dirty || (scopeTexture == 0 && chainValid);
        if (!drawScene && !drawReticle) { dirty = false; return; }
        var main = Minecraft.getInstance().getMainRenderTarget();
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        int stencilFunc = stencil ? GL11.glGetInteger(GL11.GL_STENCIL_FUNC) : 0;
        int stencilRef = stencil ? GL11.glGetInteger(GL11.GL_STENCIL_REF) : 0;
        int stencilMask = stencil ? GL11.glGetInteger(GL11.GL_STENCIL_VALUE_MASK) : 0;
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA), dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        PbrBlendCache.save();
        int[] textures = new int[shaderPackEffects ? 8 : 3];
        for (int i = 0; i < textures.length; i++) textures[i] = RenderSystem.getShaderTexture(i);
        ShaderInstance previous = RenderSystem.getShader();
        try {
            beginPassScissor();
            if (shaderPackEffects) {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
                GL11.glDisable(GL11.GL_STENCIL_TEST);
                RenderSystem.disableCull();
                RenderSystem.disableBlend();
                RenderSystem.depthMask(true);
                PbrRenderer.capturePackScene(main);
                if (!bindFallbackTarget()) {
                    chainValid = smoothValid = false;
                    return;
                }
                ShaderPackGunEffects.draw(main);
            }
            if (!drawScene) ensureTargets(main);
            if (blur) {
                ensureBlurTargets(main);
                if (drawScene && dirty && !chainValid) build = true;
            }
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            ensureQuad();
            float radius = Config.PBR_BLOOM_RADIUS.get().floatValue();
            // Include the widest Gaussian support plus padding for round-up and linear filtering.
            scissorMarginPixels = radius * (float) WIDE_SIGMA_FACTOR * 2.0F + 96.0F;
            // Advance particle lifetimes even when reusing the previous blur.
            int particleTexture = drawScene && dirty && GunEffectPalette.hasParticles()
                    ? drawParticles(main, scopeTexture) : 0;
            float strength = blur ? Config.PBR_BLOOM_STRENGTH.get().floatValue() : 0f;
            boolean wide = blur && wideB != null && Config.PBR_BLOOM_WIDE.get()
                    && Config.PBR_BLOOM_WIDE_STRENGTH.get() > 0.0D;
            if (build) {
                // 1) 可见性遮罩(半分辨率): 发光深度 vs 最终场景深度, 手臂等后画的前景会挡住泛光。
                RenderSystem.setShaderTexture(0, emission.getColorTextureId());
                RenderSystem.setShaderTexture(1, emissionDepth.getColorTextureId());
                RenderSystem.setShaderTexture(2, main.getDepthTextureId());
                PbrRenderer.maskShader.setSampler("ScopeMask", scopeTexture);
                PbrRenderer.maskShader.safeGetUniform("HasScopeMask").set(scopeTexture != 0 ? 1 : 0);
                PbrRenderer.maskShader.safeGetUniform("StrictDepth").set(thirdPerson ? 1 : 0);
                GunEffectPalette.bind(PbrRenderer.maskShader, true, particleTexture);
                PbrRenderer.maskShader.setSampler("ParticleState", particleTexture == 0 ? 0 : particleState.getColorTextureId());
                PbrRenderer.blurShader.safeGetUniform("StrictDepth").set(thirdPerson ? 1 : 0);
                draw(emission, masked, PbrRenderer.maskShader);
                RenderSystem.setShaderTexture(1, 0);
                RenderSystem.setShaderTexture(2, 0);
                // 2) 可分离高斯: 窄层半分辨率、宽层 1/4 分辨率。方向按主分辨率归一化, on-screen 半径不变。
                blurBloom(masked, main, radius, wide);
                chainValid = true;
            }
            // 3) 更新间隔 > 1 时, 把最新链结果按指数平滑进两张常驻纹理, 合成始终采样平滑结果:
            //    这样光晕是逐帧连续变化的, 隔帧重建不会造成亮度/位置来回跳造成闪烁。
            int interval = Math.max(1, Config.PBR_BLOOM_UPDATE_INTERVAL.get());
            // When only sharp effects are active the composite shader skips both blur samplers.
            RenderTarget narrowSource = blur ? narrowB : emission;
            RenderTarget wideSource = wide ? wideB : narrowSource;
            if (blur && drawScene && interval > 1 && !thirdPerson && scopeTexture == 0) {
                smoothBloom(narrowSource, wideSource, wide, smoothAlpha(interval));
                narrowSource = smoothNarrow;
                wideSource = wide ? smoothWide : smoothNarrow;
            }
            // 4) 全分辨率合成: 直接采样两张低分辨率模糊结果(线性放大), 加法混合到主画面。
            // Only sharp surfaces contribute coverage. Bloom blends additively.
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
            main.bindWrite(true);
            float wideStrength = wide ? strength * Config.PBR_BLOOM_WIDE_STRENGTH.get().floatValue() : 0f;
            // 模糊链的 alpha 里存着"光源窗口深度": 合成时用它和场景深度比较, 被后画前景(手臂)挡住
            // 的光晕不会漏到前景上。平滑链只平滑颜色, 深度直接取最新一条链的结果。
            int sceneDepthTexture = main.getDepthTextureId();
            int narrowDepthTexture = narrowB != null ? narrowB.getColorTextureId() : 0;
            int wideDepthTexture = wide && wideB != null ? wideB.getColorTextureId() : narrowDepthTexture;
            if (drawScene) {
                compositeToMain(narrowSource, wideSource, PbrRenderer.compositeShader, scopeTexture,
                        strength, wideStrength, sceneDepthTexture, narrowDepthTexture, wideDepthTexture, particleTexture, false);
            }
            if (drawReticle) {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
                RenderSystem.disableBlend();
                PbrRenderer.blurShader.safeGetUniform("StrictDepth").set(0);
                blurBloom(reticleEmission, main, radius, wide);
                main.bindWrite(true);
                compositeToMain(narrowB, wide ? wideB : narrowB, PbrRenderer.compositeShader, scopeTexture,
                        strength, wideStrength, sceneDepthTexture, narrowDepthTexture, wideDepthTexture, 0, true);
                // The blur targets were reused for the reticle and no longer contain the scene result.
                chainValid = false;
            }
        } finally {
            dirty = false;
            endPassScissor();
            VertexBuffer.unbind();
            main.bindWrite(true);
            for (int i = 0; i < textures.length; i++) RenderSystem.setShaderTexture(i, textures[i]);
            RenderSystem.setShader(() -> previous);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            RenderSystem.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            // Restoring GL alone leaves ShaderInstance's BlendMode cache pointing at
            // our additive pass. The next vanilla HUD shader would then override the
            // vignette's ZERO/ONE_MINUS_SRC_COLOR factors with alpha blending, painting
            // its opaque black/grey texture over the entire world.
            PbrBlendCache.restore();
            RenderSystem.depthMask(depthMask);
            if (stencil) {
                GL11.glEnable(GL11.GL_STENCIL_TEST);
                GL11.glStencilFunc(stencilFunc, stencilRef, stencilMask);
            } else {
                GL11.glDisable(GL11.GL_STENCIL_TEST);
            }
        }
    }

    /** 指数平滑系数: 间隔越小越跟手, 间隔大时每条链结果占的权重也变小。 */
    private static float smoothAlpha(int interval) {
        return Math.max(0.2f, 1.0f / interval);
    }

    /** 把最新链结果按 alpha 混合进常驻平滑纹理(首帧 alpha=1 直接覆盖)。 */
    private static void smoothBloom(RenderTarget narrow, RenderTarget wide, boolean wideEnabled, float alpha) {
        float a = smoothValid ? alpha : 1.0f;
        RenderSystem.enableBlend();
        RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
        RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
        smoothPass(narrow, smoothNarrow, a);
        if (wideEnabled) {
            smoothPass(wide, smoothWide, a);
        }
        smoothValid = true;
    }

    private static void smoothPass(RenderTarget input, RenderTarget output, float alpha) {
        output.bindWrite(true);
        RenderSystem.setShaderTexture(0, input.getColorTextureId());
        PbrRenderer.setSmoothAlpha(alpha);
        RenderSystem.setShader(() -> PbrRenderer.smoothShader);
        quad.bind();
        quad.drawWithShader(IDENTITY, IDENTITY, PbrRenderer.smoothShader);
    }

    private static void compositeToMain(RenderTarget narrow, RenderTarget wide, ShaderInstance shader,
                                        int maskTexture, float strength, float wideStrength,
                                        int sceneDepthTexture, int narrowDepthTexture, int wideDepthTexture,
                                        int particleTexture, boolean reticleOnly) {
        // Apply the shader first, then establish the actual draw state. ShaderInstance
        // and third-party hooks may otherwise replace factors set before apply().
        int narrowTexture = narrow.getColorTextureId();
        boolean separateDepth = narrowTexture != narrowDepthTexture;
        shader.setSampler("Sampler0", narrowTexture);
        shader.setSampler("Wide", wide.getColorTextureId());
        shader.setSampler("ScopeMask", maskTexture);
        shader.safeGetUniform("ReticleOnly").set(reticleOnly ? 1 : 0);
        shader.setSampler("SceneDepth", sceneDepthTexture);
        shader.safeGetUniform("StrictDepth").set(thirdPerson ? 1 : 0);
        shader.setSampler("NarrowDepth", separateDepth ? narrowDepthTexture : 0);
        shader.setSampler("WideDepth", separateDepth ? wideDepthTexture : 0);
        GunEffectPalette.bind(shader, !reticleOnly && dirty, particleTexture);
        shader.setSampler("ParticleState", particleTexture == 0 ? 0 : particleState.getColorTextureId());
        shader.setSampler("OutlineDepth", emissionDepth == null ? 0 : emissionDepth.getColorTextureId());
        boolean surface = shaderPackEffects && !reticleOnly;
        shader.setSampler("GunSurface", surface ? packSurface.getColorTextureId() : 0);
        shader.safeGetUniform("HasGunSurface").set(surface ? 1 : 0);
        PbrRenderer.setBloomStrength(strength);
        PbrRenderer.setWideBloomStrength(wideStrength);
        PbrRenderer.setHasScopeMask(maskTexture != 0 ? 1 : 0);
        PbrRenderer.setSeparateBloomDepth(separateDepth);
        quad.bind();
        RenderTarget mainTarget = Minecraft.getInstance().getMainRenderTarget();
        boolean scissored = findPassScissor(mainTarget);
        if (scissored) {
            enablePassScissor();
        } else {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
        PbrRenderer.setCompositeScissor(scissored, SCISSOR_RECT[0], SCISSOR_RECT[1],
                SCISSOR_RECT[0] + SCISSOR_RECT[2], SCISSOR_RECT[1] + SCISSOR_RECT[3],
                Math.max(16.0F, Math.min(scissorMarginPixels, 0.45F * Math.min(SCISSOR_RECT[2], SCISSOR_RECT[3]))));
        shader.apply();
        try {
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
            RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
            quad.draw();
        } finally {
            shader.clear();
        }
    }

    // Keep the current and preceding second of emission bounds. A particle can
    // still be visible for one second after its source leaves the current crop.
    private static void trackParticleBounds(RenderTarget main, long now, boolean reset) {
        long second = now / 1000L;
        if (reset || second != boundsSecond) {
            if (reset) {
                previousParticleBounds[0] = main.width;
                previousParticleBounds[1] = main.height;
                previousParticleBounds[2] = previousParticleBounds[3] = 0;
            } else {
                System.arraycopy(particleBounds, 0, previousParticleBounds, 0, 4);
            }
            particleBounds[0] = main.width;
            particleBounds[1] = main.height;
            particleBounds[2] = particleBounds[3] = 0;
            boundsSecond = second;
        }
        if (PbrRenderer.emissionScissorRect(main.width, main.height, main.width, main.height,
                scissorMarginPixels, SCISSOR_RECT)) {
            particleBounds[0] = Math.min(particleBounds[0], SCISSOR_RECT[0]);
            particleBounds[1] = Math.min(particleBounds[1], SCISSOR_RECT[1]);
            particleBounds[2] = Math.max(particleBounds[2], SCISSOR_RECT[0] + SCISSOR_RECT[2]);
            particleBounds[3] = Math.max(particleBounds[3], SCISSOR_RECT[1] + SCISSOR_RECT[3]);
        } else {
            particleBounds[0] = particleBounds[1] = 0;
            particleBounds[2] = main.width;
            particleBounds[3] = main.height;
        }
        useParticleBounds = true;
    }

    private static RenderTarget createParticleState(int columns, int rows) {
        RenderTarget target = new TextureTarget(columns, rows * 2, false, Minecraft.ON_OSX);
        target.setFilterMode(GL11.GL_NEAREST);
        GlStateManager._bindTexture(target.getColorTextureId());
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, target.width, target.height, 0,
                GL11.GL_RGBA, GL11.GL_FLOAT, (java.nio.ByteBuffer) null);
        GlStateManager._bindTexture(0);
        return target;
    }

    private static void bindParticleInputs(ShaderInstance shader, RenderTarget main, int scopeTexture) {
        shader.setSampler("ParticleState", particleState.getColorTextureId());
        shader.setSampler("OutlineDepth", emissionDepth.getColorTextureId());
        shader.setSampler("SceneDepth", main.getDepthTextureId());
        shader.setSampler("ScopeMask", scopeTexture);
        shader.safeGetUniform("HasScopeMask").set(scopeTexture != 0 ? 1 : 0);
    }

    private static int drawParticles(RenderTarget main, int scopeTexture) {
        ShaderInstance update = PbrRenderer.particleUpdateShader;
        ShaderInstance shader = PbrRenderer.particleShader;
        if (shader == null || update == null) return 0;
        if (particleLayer == null) {
            int columns = (main.width + 31) / 32;
            int rows = (main.height + 31) / 32;
            particleLayer = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
            particleLayer.setFilterMode(GL11.GL_NEAREST);
            particleState = createParticleState(columns, rows);
            nextParticleState = createParticleState(columns, rows);
        }
        long now = GunEffectPalette.frameMillis();
        boolean reset = lastParticleMillis < 0 || now - lastParticleMillis >= 1000L
                || bloomFrameCounter > lastParticleFrame + 1;
        trackParticleBounds(main, now, reset);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        quad.bind();
        try {
            // One texel per probe, never read the attachment currently being written.
            nextParticleState.bindWrite(true);
            bindParticleInputs(update, main, scopeTexture);
            GunEffectPalette.bindParticleUpdate(update);
            update.safeGetUniform("PreviousTime").set(reset ? -1f : (lastParticleMillis % 300000L) / 1000f);
            update.apply();
            try {
                RenderSystem.disableBlend();
                quad.draw();
            } finally {
                update.clear();
            }
            RenderTarget old = particleState;
            particleState = nextParticleState;
            nextParticleState = old;
            lastParticleMillis = now;
            lastParticleFrame = bloomFrameCounter;

            particleLayer.bindWrite(true);
            GL30.glClearBufferfv(GL11.GL_COLOR, 0, CLEAR_COLOR);
            bindParticleInputs(shader, main, scopeTexture);
            GunEffectPalette.bindParticles(shader);
            shader.apply();
            try {
                RenderSystem.disableBlend();
                GL31.glDrawArraysInstanced(GL11.GL_TRIANGLE_FAN, 0, 4, particleState.width * particleState.height);
            } finally {
                shader.clear();
            }
        } finally {
            if (scissorWasEnabled) GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }
        return particleLayer.getColorTextureId();
    }

    private static void draw(RenderTarget input, RenderTarget output, ShaderInstance shader) {
        output.bindWrite(true);
        boolean cropped = !scissorWasEnabled && findPassScissor(output)
                && 4L * SCISSOR_RECT[2] * SCISSOR_RECT[3] < 3L * output.width * output.height;
        if (cropped) {
            // Clear outside the new bounds so the next filter pass never reads an old halo.
            GL30.glClearBufferfv(GL11.GL_COLOR, 0, CLEAR_COLOR);
            enablePassScissor();
        }
        try {
            RenderSystem.setShaderTexture(0, input.getColorTextureId());
            RenderSystem.setShader(() -> shader);
            quad.bind();
            quad.drawWithShader(IDENTITY, IDENTITY, shader);
        } finally {
            if (cropped) {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
            }
        }
    }

    private static void blurBloom(RenderTarget input, RenderTarget main, float radius, boolean wide) {
        drawBlurPass(input, narrowA, radius / main.width, 0f);
        drawBlurPass(narrowA, narrowB, 0f, radius / main.height);
        if (wide) {
            float sigma = radius * WIDE_SIGMA_FACTOR;
            drawBlurPass(input, wideA, sigma / main.width, 0f);
            drawBlurPass(wideA, wideB, 0f, sigma / main.height);
        }
    }

    /** 可分离高斯的一遍。 */
    private static void drawBlurPass(RenderTarget input, RenderTarget output, float directionX, float directionY) {
        PbrRenderer.setBlurDirection(directionX, directionY);
        draw(input, output, PbrRenderer.blurShader);
    }

    private static void ensureQuad() {
        if (quad != null) return;
        BufferBuilder b = new BufferBuilder(128);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.vertex(-1, -1, 0).uv(0, 0).endVertex();
        b.vertex(1, -1, 0).uv(1, 0).endVertex();
        b.vertex(1, 1, 0).uv(1, 1).endVertex();
        b.vertex(-1, 1, 0).uv(0, 1).endVertex();
        quad = new VertexBuffer(VertexBuffer.Usage.STATIC);
        quad.bind();
        quad.upload(b.end());
    }

    private static void releaseTargets() {
        PbrRenderer.invalidateEmissionProbe();
        detachFromMainTarget();
        if (fallbackFbo >= 0) {
            GL30.glDeleteFramebuffers(fallbackFbo);
            fallbackFbo = -1;
        }
        if (emission != null) emission.destroyBuffers();
        if (emissionDepth != null) emissionDepth.destroyBuffers();
        if (packSurface != null) packSurface.destroyBuffers();
        packSurface = null;
        releaseBlurTargets();
        if (particleLayer != null) {
            particleState.destroyBuffers();
            nextParticleState.destroyBuffers();
            particleState = nextParticleState = null;
            lastParticleMillis = -1;
            useParticleBounds = false;
            particleLayer.destroyBuffers();
            particleLayer = null;
        }
        emission = emissionDepth = null;
        attachedFrameBufferId = -1;
        dirty = false;
    }

    private static void releaseBlurTargets() {
        if (masked != null) masked.destroyBuffers();
        if (narrowA != null) narrowA.destroyBuffers();
        if (narrowB != null) narrowB.destroyBuffers();
        if (wideA != null) wideA.destroyBuffers();
        if (wideB != null) wideB.destroyBuffers();
        if (smoothNarrow != null) smoothNarrow.destroyBuffers();
        if (smoothWide != null) smoothWide.destroyBuffers();
        masked = narrowA = narrowB = wideA = wideB = null;
        smoothNarrow = smoothWide = null;
        chainValid = false;
        smoothValid = false;
    }

    /** 销毁发光贴图前先从主目标上摘掉, 避免主 FBO 因为附件被删除而变成不完整。 */
    private static void detachFromMainTarget() {
        if (attachedFrameBufferId < 0) {
            return;
        }
        try {
            int previous = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, attachedFrameBufferId);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT1,
                    GL11.GL_TEXTURE_2D, 0, 0);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT2,
                    GL11.GL_TEXTURE_2D, 0, 0);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
        } catch (Throwable ignored) {
        }
        attachedFrameBufferId = -1;
    }

    public static void release() {
        ShaderPackGunEffects.release();
        IceMist.release();
        GunEffectPalette.release();
        releaseTargets();
        releaseScopeMask();
        if (quad != null) { quad.close(); quad = null; }
        if (maskQuad != null) { maskQuad.close(); maskQuad = null; }
        mrtUnavailable = false;
        fallbackUnavailable = false;
    }

    static int scopeMaskTexture() {
        return scopeMaskValid && scopeMask != null ? scopeMask.getColorTextureId() : 0;
    }

    public static boolean pureScopeAiming() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !player.isAlive()) return false;
        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (operator == null || operator.getClientAimingProgress(mc.getFrameTime()) < 0.01f) return false;
        // Only the currently active scope view occludes bloom. A sight (or the
        // sight view of a combined optic) must keep its own bloom.
        if (!AimSwayHandler.isScopeActive(player)) return false;
        ItemStack gun = player.getMainHandItem();
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun == null) return false;
        ResourceLocation id = activeScopeId(iGun, gun);
        return id != null && TimelessAPI.getClientAttachmentIndex(id).isPresent();
    }
    private static boolean isActiveScopeItem(ItemStack attachment) {
        if (attachment == null || attachment.isEmpty()) return false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        ItemStack gun = player.getMainHandItem();
        IAttachment iAttachment = IAttachment.getIAttachmentOrNull(attachment);
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iAttachment == null || iGun == null) return false;
        ResourceLocation id = iAttachment.getAttachmentId(attachment);
        ResourceLocation active = activeScopeId(iGun, gun);
        return id != null && active != null && id.equals(active);
    }

    private static ResourceLocation activeScopeId(IGun iGun, ItemStack gun) {
        ResourceLocation id = ScopeSwitchState.attachmentId(iGun, gun, AttachmentType.SCOPE);
        if (id == null || DefaultAssets.isEmptyAttachmentId(id)) {
            id = iGun.getBuiltInAttachmentId(gun, AttachmentType.SCOPE);
        }
        return id == null || DefaultAssets.isEmptyAttachmentId(id) ? null : id;
    }

    public static void captureScopeMask(ItemStack attachment, Runnable drawReticles) {
        if (!active || (!shaderPackEffects && !configured()) || thirdPerson || !pureScopeAiming()
                || !isActiveScopeItem(attachment)) {
            return;
        }
        var main = Minecraft.getInstance().getMainRenderTarget();
        int source = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if (source == 0 || GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER,
                GL30.GL_STENCIL_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE) == GL11.GL_NONE) {
            return;
        }
        int width = main.width;
        int height = main.height;
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        if (viewport[0] != 0 || viewport[1] != 0 || viewport[2] != width || viewport[3] != height) {
            return;
        }
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        int stencilFunc = GL11.glGetInteger(GL11.GL_STENCIL_FUNC);
        int stencilRef = GL11.glGetInteger(GL11.GL_STENCIL_REF);
        int stencilValueMask = GL11.glGetInteger(GL11.GL_STENCIL_VALUE_MASK);
        int stencilFail = GL11.glGetInteger(GL11.GL_STENCIL_FAIL);
        int stencilDepthFail = GL11.glGetInteger(GL11.GL_STENCIL_PASS_DEPTH_FAIL);
        int stencilDepthPass = GL11.glGetInteger(GL11.GL_STENCIL_PASS_DEPTH_PASS);
        int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA), dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        int[] scissorBox = new int[4];
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissorBox);
        boolean[] colorMask = new boolean[4];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var mask = stack.malloc(4);
            GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
            for (int i = 0; i < colorMask.length; i++) colorMask[i] = mask.get(i) != 0;
        }
        PbrBlendCache.save();
        ShaderInstance previous = RenderSystem.getShader();
        try {
            if (scopeMask == null || scopeMask.width != width || scopeMask.height != height) {
                releaseScopeMask();
                scopeMask = new TextureTarget(width, height, true, Minecraft.ON_OSX);
                scopeMask.enableStencil();
                scopeMask.setFilterMode(GL11.GL_NEAREST);
            }
            RenderSystem.disableScissor();
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scopeMask.frameBufferId);
            GL30.glBlitFramebuffer(0, 0, main.width, main.height, 0, 0, scopeMask.width, scopeMask.height,
                    GL11.GL_STENCIL_BUFFER_BIT, GL11.GL_NEAREST);
            scopeMask.bindWrite(true);
            RenderSystem.colorMask(true, true, true, true);
            GL30.glClearBufferfv(GL11.GL_COLOR, 0, CLEAR_COLOR);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();
            GL11.glEnable(GL11.GL_STENCIL_TEST);
            // TaCZ inverts the ocular index within the lens aperture, setting its high bit.
            GL11.glStencilFunc(GL11.GL_EQUAL, 0x80, 0x80);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
            ensureMaskQuad();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            ShaderInstance shader = RenderSystem.getShader();
            maskQuad.bind();
            maskQuad.drawWithShader(IDENTITY, IDENTITY, shader);
            VertexBuffer.unbind();
            if (directBloom()) captureReticleEmission(drawReticles);
        } finally {
            GL30.glBindVertexArray(previousVao);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, source);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            if (scissor) {
                RenderSystem.enableScissor(scissorBox[0], scissorBox[1], scissorBox[2], scissorBox[3]);
            } else {
                RenderSystem.disableScissor();
            }
            RenderSystem.colorMask(colorMask[0], colorMask[1], colorMask[2], colorMask[3]);
            RenderSystem.setShader(() -> previous);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            RenderSystem.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            PbrBlendCache.restore();
            RenderSystem.depthMask(depthMask);
            RenderSystem.depthFunc(depthFunc);
            GL11.glStencilFunc(stencilFunc, stencilRef, stencilValueMask);
            GL11.glStencilOp(stencilFail, stencilDepthFail, stencilDepthPass);
            if (!stencil) GL11.glDisable(GL11.GL_STENCIL_TEST);
        }
        scopeMaskValid = true;
    }

    private static void captureReticleEmission(Runnable drawReticles) {
        if (reticleEmission == null) {
            reticleEmission = new TextureTarget(scopeMask.width, scopeMask.height, false, Minecraft.ON_OSX);
            reticleEmission.setFilterMode(GL11.GL_LINEAR);
        }
        scopeMask.bindWrite(true);
        // Share the copied aperture stencil while writing into a separate color texture.
        GlStateManager._glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                GL11.GL_TEXTURE_2D, reticleEmission.getColorTextureId(), 0);
        try {
            if (!reticleDirty) GL30.glClearBufferfv(GL11.GL_COLOR, 0, CLEAR_COLOR);
            capturingReticle = true;
            drawReticles.run();
        } finally {
            capturingReticle = false;
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scopeMask.frameBufferId);
            GlStateManager._glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                    GL11.GL_TEXTURE_2D, scopeMask.getColorTextureId(), 0);
        }
    }

    static boolean isCapturingReticle() {
        return capturingReticle;
    }

    public static void selectReticle(int index) {
        reticleStencil = ~(index + 1) & 0xff;
    }

    static void bindReticleEmission() {
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scopeMask.frameBufferId);
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilFunc(GL11.GL_EQUAL, reticleStencil, 0xff);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
    }

    static void markReticleEmission() {
        reticleDirty = true;
    }

    private static void ensureMaskQuad() {
        if (maskQuad != null) return;
        BufferBuilder b = new BufferBuilder(128);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        b.vertex(-1, -1, 0).color(255, 255, 255, 255).endVertex();
        b.vertex(1, -1, 0).color(255, 255, 255, 255).endVertex();
        b.vertex(1, 1, 0).color(255, 255, 255, 255).endVertex();
        b.vertex(-1, 1, 0).color(255, 255, 255, 255).endVertex();
        maskQuad = new VertexBuffer(VertexBuffer.Usage.STATIC);
        maskQuad.bind();
        maskQuad.upload(b.end());
    }

    private static void releaseScopeMask() {
        if (reticleEmission != null) {
            reticleEmission.destroyBuffers();
            reticleEmission = null;
        }
        reticleDirty = false;
        if (scopeMask != null) {
            scopeMask.destroyBuffers();
            scopeMask = null;
        }
        scopeMaskValid = false;
    }

    private PbrBloom() {}
}
