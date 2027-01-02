package com.ssscript.taczfixes.client.mixin.renderer;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.renderer.item.GunItemRendererWrapper;
import com.tacz.guns.client.renderer.item.StaticGunRenderResult;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.ssscript.taczfixes.client.render.ChallengeCamoVertices;
import com.ssscript.taczfixes.client.render.GunBarrelHeat;
import com.ssscript.taczfixes.client.render.TrackedGunMesh;
import com.ssscript.taczfixes.client.util.dual.DualFocusAimState;
import com.ssscript.taczfixes.client.util.dual.DualMuzzleFlashState;
import com.ssscript.taczfixes.client.util.dual.DualReloadAnimationManager;
import com.ssscript.taczfixes.client.util.dual.DualRenderContext;
import com.ssscript.taczfixes.client.util.dual.DualWieldClient;
import com.ssscript.taczfixes.client.util.dual.OffhandDisplayManager;
import com.ssscript.taczfixes.client.util.dual.ThirdPersonAnimationTracker;
import com.ssscript.taczfixes.client.util.refit.CustomSlotRenderBridge;
import com.ssscript.taczfixes.client.util.GunRecolorManager;
import com.ssscript.taczfixes.common.compat.ysm.YsmHeldLayerRenderState;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.DualWieldEligibility;
import com.ssscript.taczfixes.common.util.DualWieldOverrides;
import com.ssscript.taczfixes.common.util.DualWieldStackId;
import com.ssscript.taczfixes.common.network.ServerMessageOffhandActionResult;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(value = {GunItemRendererWrapper.class}, remap = false)
public abstract class MixinGunItemRendererWrapper {

    @ModifyVariable(method = "m_108829_(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("HEAD"), argsOnly = true, remap = false)
    private PoseStack taczfixes$isolateRefitWorldRender(PoseStack pose, ItemStack stack, ItemDisplayContext context) {
        if ((context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && context != ItemDisplayContext.FIXED)
                || !(Minecraft.getInstance().screen instanceof GunRefitScreen)) {
            return pose;
        }

        // Refit updates the held gun while the world still renders its gun and attachment models.
        // Keep those model operations off the shared entity stack.
        PoseStack modelPose = new PoseStack();
        modelPose.last().pose().set(pose.last().pose());
        modelPose.last().normal().set(pose.last().normal());
        return modelPose;
    }

    @Unique
    private static final ThreadLocal<Integer> DUAL_WIELD_RENDER_INVOCATION_DEPTH = ThreadLocal.withInitial(() -> {
        return 0;
    });

    @Unique
    private static final ThreadLocal<Integer> DUAL_WIELD_ACTIVE_MAIN_RENDER_DEPTH = ThreadLocal.withInitial(() -> {
        return 0;
    });

    /** 调色: 在枪械渲染上下文中记录当前物品, 供 GunDisplayInstance.getModelTexture 替换贴图。 */
    @Inject(method = {"lambda$renderByItem$6"}, at = {@At("HEAD")}, remap = false)
    private static void taczfixes$pushRecolorStack(ItemDisplayContext transformType, PoseStack poseStack,
                                                   MultiBufferSource bufferSource, int light, int overlay,
                                                   ItemStack stack, GunDisplayInstance display, CallbackInfo callback) {
        GunRecolorManager.pushRenderStack(stack);
    }

    @Inject(method = {"lambda$renderByItem$6"}, at = {@At("RETURN")}, remap = false)
    private static void taczfixes$popRecolorStack(ItemDisplayContext transformType, PoseStack poseStack,
                                                  MultiBufferSource bufferSource, int light, int overlay,
                                                  ItemStack stack, GunDisplayInstance display, CallbackInfo callback) {
        GunRecolorManager.popRenderStack();
    }

    @Inject(method = {"lambda$renderFirstPerson$5"}, at = {@At("HEAD")}, remap = false)
    private void taczfixes$pushRecolorStackFirstPerson(ItemStack stack, LocalPlayer player, float partialTick,
                                                       PoseStack poseStack, ItemDisplayContext context, int light,
                                                       MultiBufferSource bufferSource, GunDisplayInstance display,
                                                       CallbackInfo callback) {
        GunRecolorManager.pushRenderStack(stack);
    }

    @Inject(method = {"lambda$renderFirstPerson$5"}, at = {@At("RETURN")}, remap = false)
    private void taczfixes$popRecolorStackFirstPerson(ItemStack stack, LocalPlayer player, float partialTick,
                                                      PoseStack poseStack, ItemDisplayContext context, int light,
                                                      MultiBufferSource bufferSource, GunDisplayInstance display,
                                                      CallbackInfo callback) {
        GunRecolorManager.popRenderStack();
    }

    @Redirect(method = {"m_108829_(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"}, at = @At(value = "INVOKE", target = "Lcom/tacz/guns/api/TimelessAPI;getGunDisplay(Lnet/minecraft/world/item/ItemStack;)Ljava/util/Optional;", remap = false), require = ServerMessageOffhandActionResult.ACTION_SHOOT, remap = false)
    private Optional<GunDisplayInstance> dualWield$useIndependentThirdPersonOffhandDisplay(ItemStack stack) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (DualRenderContext.getPhase() == DualRenderContext.HandPhase.OFFHAND && player != null
                && taczfixes$thirdPersonHolder(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) == player) {
            ItemStack offhandStack = player.getOffhandItem();
            UUID offhandId = DualWieldStackId.get(offhandStack);
            if (stack == offhandStack || (offhandId != null && offhandId.equals(DualWieldStackId.get(stack)))) {
                GunDisplayInstance independent = OffhandDisplayManager.getOrCreate(offhandStack);
                if (independent != null) {
                    return Optional.of(independent);
                }
            }
        }
        return TimelessAPI.getGunDisplay(stack);
    }

    // Include muzzle capture in the same pose scope as the model and attachments.
    @WrapOperation(method = "m_108829_", at = @At(value = "INVOKE",
            target = "Ljava/util/Optional;ifPresentOrElse(Ljava/util/function/Consumer;Ljava/lang/Runnable;)V",
            remap = false), remap = false)
    private void taczfixes$renderLocalPose(Optional<GunDisplayInstance> display, Consumer<GunDisplayInstance> render,
                                            Runnable missing, Operation<Void> original, ItemStack stack,
                                            ItemDisplayContext context) {
        LivingEntity holder = taczfixes$thirdPersonHolder(context);
        BedrockGunModel model = holder != null && display.isPresent()
                ? display.get().getGunModel() : null;
        boolean applied = ThirdPersonAnimationTracker.applyGunPose(holder, stack, model);
        boolean previousMesh = TrackedGunMesh.begin(applied);
        try {
            original.call(display, render, missing);
        } finally {
            TrackedGunMesh.end(previousMesh);
            if (applied) model.cleanAnimationTransform();
        }
    }

    @WrapOperation(method = "lambda$renderByItem$6", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/util/RenderDistance;inRenderHighPolyModelDistance(Lcom/mojang/blaze3d/vertex/PoseStack;)Z"),
            require = 1, remap = false)
    private static boolean taczfixes$limitThirdPersonHighPolyDistance(PoseStack pose, Operation<Boolean> original,
                                                                     ItemDisplayContext context,
                                                                     @Local(argsOnly = true) ItemStack stack) {
        if (Config.THIRD_PERSON_ANIMATION_TRACKING.get()
                && taczfixes$thirdPersonHolder(context) instanceof Player holder
                && !ThirdPersonAnimationTracker.isBlacklisted(stack)) {
            return ThirdPersonAnimationTracker.isWithinTrackingDistance(holder);
        }
        return original.call(pose);
    }

    @Unique
    private static LivingEntity taczfixes$thirdPersonHolder(ItemDisplayContext context) {
        if (context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            return null;
        }
        LivingEntity holder = YsmHeldLayerRenderState.currentEntity();
        return holder != null ? holder : GunBarrelHeat.findRenderHolder(context);
    }

    @WrapOperation(method = "lambda$renderByItem$6", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/client/renderer/item/ExternalGunItemVboRenderer;tryRender(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)Lcom/tacz/guns/client/renderer/item/StaticGunRenderResult;"),
            require = 1, remap = false)
    private static StaticGunRenderResult taczfixes$renderTrackedGunModel(ItemStack stack, ItemDisplayContext context,
            boolean outsideHighPolyDistance, PoseStack pose, MultiBufferSource buffer, int light, int overlay,
            Operation<StaticGunRenderResult> original) {
        // The static mesh does not carry the per-part rest-pose coordinates.
        if (ChallengeCamoVertices.needsProjection(context, stack)) return StaticGunRenderResult.UNSUPPORTED;
        if (!outsideHighPolyDistance
                && ThirdPersonAnimationTracker.tracksRenderedGun(taczfixes$thirdPersonHolder(context), stack)) {
            return StaticGunRenderResult.UNSUPPORTED;
        }
        return original.call(stack, context, outsideHighPolyDistance, pose, buffer, light, overlay);
    }

    /**
     * 第三人称下 TaCZ 走 SBM 外部网格(ExternalGunItemVboRenderer)时会在调用
     * renderExternalAttachmentLasers 后直接返回, 不再经过 BedrockGunModel.render,
     * 导致自定义槽配件(含 Arcana 手电)完全不渲染。这里在同一姿态下补画一次。
     */
    @Inject(method = {"lambda$renderByItem$6"}, at = {@At(value = "INVOKE", target = "Lcom/tacz/guns/client/renderer/item/GunItemRendererWrapper;renderExternalAttachmentLasers(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/client/model/BedrockGunModel;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/MultiBufferSource;)V", shift = At.Shift.AFTER, remap = false)}, require = 0, remap = false)
    private static void taczfixes$renderCustomSlotsThirdPerson(ItemDisplayContext context, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay, ItemStack stack, GunDisplayInstance display, CallbackInfo callback, @Local BedrockGunModel gunModel) {
        if (stack == null || stack.isEmpty() || gunModel == null) {
            return;
        }
        if (gunModel instanceof CustomSlotRenderBridge bridge) {
            bridge.taczfixes$renderCustomSlotsFor(stack, poseStack, context, light, overlay);
        }
    }

    @WrapOperation(method = {"lambda$renderByItem$6"}, at = {@At(value = "INVOKE", target = "Lcom/tacz/guns/client/model/BedrockGunModel;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V", remap = false)}, require = ServerMessageOffhandActionResult.ACTION_RELOAD, allow = ServerMessageOffhandActionResult.ACTION_RELOAD, remap = false)
    private static void dualWield$scopeLocalThirdPersonMainMuzzle(BedrockGunModel model, PoseStack poseStack, ItemStack stack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, float f1, float f2, float f3, float f4, MultiBufferSource bufferSource, Operation<Void> original) {
        DualRenderContext.HandPhase previousPhase = DualRenderContext.getPhase();
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStack localMainStack = player == null ? ItemStack.EMPTY : player.getMainHandItem();
        UUID renderedStackId = DualWieldStackId.get(stack);
        UUID localMainStackId = DualWieldStackId.get(localMainStack);
        boolean assignedMain = previousPhase == DualRenderContext.HandPhase.NONE && transformType == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND && DualWieldClient.isDualMode(player) && stack == localMainStack && renderedStackId != null && renderedStackId.equals(localMainStackId);
        if (assignedMain) {
            DualRenderContext.setPhase(DualRenderContext.HandPhase.MAIN);
        }
        BedrockPart additionalMagazine = model.getAdditionalMagazineNode();
        // TaCZ draws a second magazine at this animation locator during reloads.
        boolean additionalMagazineWasVisible = additionalMagazine != null && additionalMagazine.visible;
        boolean hideReloadMagazine = additionalMagazineWasVisible
                && !ThirdPersonAnimationTracker.tracksRenderedGun(taczfixes$thirdPersonHolder(transformType), stack)
                && (transformType == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                    || transformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND);
        if (hideReloadMagazine) {
            additionalMagazine.visible = false;
        }
        try {
            MultiBufferSource.BufferSource projected = ChallengeCamoVertices.needsProjection(transformType, stack)
                    ? ChallengeCamoVertices.thirdPersonBuffers() : null;
            original.call(model, poseStack, stack, transformType, renderType, light, overlay, f1, f2, f3, f4,
                    projected == null ? bufferSource : projected);
            if (projected != null) projected.endBatch();
        } finally {
            if (hideReloadMagazine) {
                additionalMagazine.visible = additionalMagazineWasVisible;
            }
            if (assignedMain) {
                DualRenderContext.clear();
            }
        }
    }

    @Inject(method = {"cacheMuzzlePosition"}, at = {@At("HEAD")})
    private static void dualWield$invalidatePerHandMuzzleBeforeCapture(PoseStack poseStack, BedrockGunModel model, CallbackInfo callback) {
        DualRenderContext.HandPhase phase = DualRenderContext.getPhase();
        if (phase == DualRenderContext.HandPhase.MAIN || phase == DualRenderContext.HandPhase.OFFHAND) {
            DualMuzzleFlashState.invalidateMuzzle(phase);
        }
    }

    @Inject(method = {"cacheMuzzlePosition"}, at = {@At("RETURN")})
    private static void dualWield$capturePerHandMuzzle(PoseStack poseStack, BedrockGunModel model, CallbackInfo callback) {
        DualRenderContext.HandPhase phase = DualRenderContext.getPhase();
        if (phase != DualRenderContext.HandPhase.MAIN && phase != DualRenderContext.HandPhase.OFFHAND) {
            return;
        }
        if (model == null || model.getMuzzleFlashPosPath() == null || model.getMuzzleFlashPosPath().isEmpty()) {
            DualMuzzleFlashState.invalidateMuzzle(phase);
        } else {
            DualMuzzleFlashState.captureMuzzle(phase, GunItemRendererWrapper.muzzleRenderOffset);
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean taczfixes$blockingMuzzlePushed;

    /** blocking 时枪口位置缓存也要跟着模型一起旋转/后退, 否则新枪口火光粒子位置不对。 */
    @Inject(method = {"cacheMuzzlePosition"}, at = {@At("HEAD")}, remap = false)
    private static void taczfixes$pushBlockingMuzzle(PoseStack poseStack, BedrockGunModel model, CallbackInfo callback) {
        taczfixes$blockingMuzzlePushed = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || model == null) {
            return;
        }
        ItemStack main = player.getMainHandItem();
        ItemStack offhand = player.getOffhandItem();
        ItemStack target = null;
        boolean forceDual = false;
        if (taczfixes$modelMatches(main, model)) {
            target = main;
        } else if (taczfixes$modelMatches(offhand, model)) {
            target = offhand;
            forceDual = true;
        }
        if (target == null) {
            return;
        }
        if (com.ssscript.taczfixes.client.util.BlockingModelTransform.apply(poseStack, model, target, player, forceDual)) {
            taczfixes$blockingMuzzlePushed = true;
        }
    }

    @Inject(method = {"cacheMuzzlePosition"}, at = {@At("RETURN")}, remap = false)
    private static void taczfixes$popBlockingMuzzle(PoseStack poseStack, BedrockGunModel model, CallbackInfo callback) {
        if (taczfixes$blockingMuzzlePushed) {
            poseStack.popPose();
            taczfixes$blockingMuzzlePushed = false;
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean taczfixes$modelMatches(ItemStack stack, BedrockGunModel model) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return com.tacz.guns.api.TimelessAPI.getGunDisplay(stack)
                .map(display -> display.getGunModel() == model)
                .orElse(false);
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean taczfixes$blockingParticlePushed;

    /** blocking 时枪口粒子生成位置也要跟着模型旋转/后退。 */
    @Inject(method = {"lambda$renderFirstPerson$5"}, at = {@At(value = "INVOKE", target = "Lcom/tacz/guns/client/particle/MuzzleParticleManager;spawnAndBind(Lcom/github/mcmodderanchor/simplebedrockmodel/v1/particle/firstperson/FirstPersonParticleSystem;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/tacz/guns/client/model/BedrockGunModel;Lnet/minecraft/world/InteractionHand;Ljava/util/List;)V", shift = At.Shift.BEFORE, remap = false)}, require = 0, remap = false)
    private void taczfixes$pushBlockingParticle(ItemStack stack, LocalPlayer player, float partialTick, PoseStack poseStack, ItemDisplayContext context, int light, MultiBufferSource bufferSource, GunDisplayInstance display, CallbackInfo callback) {
        taczfixes$blockingParticlePushed = false;
        if (player == null || stack == null || poseStack == null || display == null) {
            return;
        }
        boolean forceDual = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        if (com.ssscript.taczfixes.client.util.BlockingModelTransform.apply(
                poseStack, display.getGunModel(), stack, player, forceDual)) {
            taczfixes$blockingParticlePushed = true;
        }
    }

    @Inject(method = {"lambda$renderFirstPerson$5"}, at = {@At(value = "INVOKE", target = "Lcom/tacz/guns/client/particle/MuzzleParticleManager;spawnAndBind(Lcom/github/mcmodderanchor/simplebedrockmodel/v1/particle/firstperson/FirstPersonParticleSystem;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/tacz/guns/client/model/BedrockGunModel;Lnet/minecraft/world/InteractionHand;Ljava/util/List;)V", shift = At.Shift.AFTER, remap = false)}, require = 0, remap = false)
    private void taczfixes$popBlockingParticle(ItemStack stack, LocalPlayer player, float partialTick, PoseStack poseStack, ItemDisplayContext context, int light, MultiBufferSource bufferSource, GunDisplayInstance display, CallbackInfo callback) {
        if (taczfixes$blockingParticlePushed) {
            poseStack.popPose();
            taczfixes$blockingParticlePushed = false;
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean taczfixes$blockingEmitterBasePushed;

    /** blocking 时粒子发射器基准姿态也要跟随模型变换, 否则粒子位置不变。 */
    @Inject(method = {"updateParticleEmitterTransforms"}, at = {@At("HEAD")}, remap = false)
    private void taczfixes$pushBlockingEmitterBase(com.github.mcmodderanchor.simplebedrockmodel.v1.particle.firstperson.FirstPersonParticleSystem system, PoseStack poseStack, net.minecraft.world.InteractionHand hand, CallbackInfo callback) {
        taczfixes$blockingEmitterBasePushed = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || poseStack == null || hand == null) {
            return;
        }
        boolean offhand = hand == net.minecraft.world.InteractionHand.OFF_HAND;
        ItemStack stack = offhand ? player.getOffhandItem() : player.getMainHandItem();
        if (stack == null || stack.isEmpty()) {
            return;
        }
        BedrockGunModel model = com.tacz.guns.api.TimelessAPI.getGunDisplay(stack)
                .map(display -> display.getGunModel()).orElse(null);
        if (model == null) {
            return;
        }
        if (com.ssscript.taczfixes.client.util.BlockingModelTransform.apply(poseStack, model, stack, player, offhand)) {
            taczfixes$blockingEmitterBasePushed = true;
        }
    }

    @Inject(method = {"updateParticleEmitterTransforms"}, at = {@At("RETURN")}, remap = false)
    private void taczfixes$popBlockingEmitterBase(com.github.mcmodderanchor.simplebedrockmodel.v1.particle.firstperson.FirstPersonParticleSystem system, PoseStack poseStack, net.minecraft.world.InteractionHand hand, CallbackInfo callback) {
        if (taczfixes$blockingEmitterBasePushed) {
            poseStack.popPose();
            taczfixes$blockingEmitterBasePushed = false;
        }
    }

    /** 双持换弹: 丢枪动画结束到掏枪动画开始之间只跳过主手枪械模型渲染, 其余流程照常。 */
    @WrapOperation(method = {"lambda$renderFirstPerson$5"}, at = {@At(value = "INVOKE", target = "Lcom/tacz/guns/client/model/BedrockGunModel;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IILnet/minecraft/client/renderer/MultiBufferSource;)V", remap = false)}, require = 0, remap = false)
    private void dualWield$hideMainGunWhileReloading(BedrockGunModel model, PoseStack poseStack, ItemStack stack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, MultiBufferSource bufferSource, Operation<Void> original) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && DualWieldClient.isDualMode(player)
                && DualReloadAnimationManager.areArmsHidden(net.minecraft.world.InteractionHand.MAIN_HAND)) {
            return;
        }
        original.call(model, poseStack, stack, transformType, renderType, light, overlay, bufferSource);
    }

    @Inject(method = {"lambda$renderFirstPerson$5"}, at = {@At(value = "INVOKE", target = "Lcom/tacz/guns/client/model/BedrockGunModel;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IILnet/minecraft/client/renderer/MultiBufferSource;)V", shift = At.Shift.BEFORE, remap = false)}, require = 0, remap = false)
    private void dualWield$captureMainModelBase(ItemStack stack, LocalPlayer player, float partialTick, PoseStack poseStack, ItemDisplayContext context, int light, MultiBufferSource bufferSource, GunDisplayInstance display, CallbackInfo callback) {
        if (DualRenderContext.getPhase() != DualRenderContext.HandPhase.MAIN || display == null) {
            return;
        }
        DualRenderContext.captureMainModelBase(display.getGunModel(), poseStack.last().pose());
    }

    @Inject(method = {"lambda$renderFirstPerson$5"}, at = {@At("HEAD")})
    private void dualWield$enterMainRenderInvocation(ItemStack stack, LocalPlayer player, float partialTick, PoseStack poseStack, ItemDisplayContext context, int light, MultiBufferSource bufferSource, GunDisplayInstance display, CallbackInfo callback) {
        int invocationDepth = DUAL_WIELD_RENDER_INVOCATION_DEPTH.get().intValue();
        if (invocationDepth > 0 || DUAL_WIELD_ACTIVE_MAIN_RENDER_DEPTH.get().intValue() > 0) {
            DUAL_WIELD_RENDER_INVOCATION_DEPTH.remove();
            DUAL_WIELD_ACTIVE_MAIN_RENDER_DEPTH.remove();
            DualRenderContext.clear();
            invocationDepth = 0;
        }
        DUAL_WIELD_RENDER_INVOCATION_DEPTH.set(Integer.valueOf(invocationDepth + 1));
    }

    @Inject(method = {"lambda$renderFirstPerson$5"}, at = {@At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER, remap = true)})
    private void dualWield$beginMainRender(ItemStack stack, LocalPlayer player, float partialTick, PoseStack poseStack, ItemDisplayContext context, int light, MultiBufferSource bufferSource, GunDisplayInstance display, CallbackInfo callback) {
        int invocationDepth = DUAL_WIELD_RENDER_INVOCATION_DEPTH.get().intValue();
        if (invocationDepth <= 0 || DUAL_WIELD_ACTIVE_MAIN_RENDER_DEPTH.get().intValue() > 0) {
            return;
        }
        boolean isDualMainRender = DualWieldClient.isDualMode(player);
        boolean isPutAwayMainRender = OffhandDisplayManager.isPuttingAwayMainStack(stack);
        if ((!isDualMainRender && !isPutAwayMainRender) || DualRenderContext.getPhase() != DualRenderContext.HandPhase.NONE) {
            return;
        }
        DUAL_WIELD_ACTIVE_MAIN_RENDER_DEPTH.set(Integer.valueOf(invocationDepth));
        DualRenderContext.setPhase(DualRenderContext.HandPhase.MAIN);
        float focusProgress = DualFocusAimState.getProgress(partialTick);
        poseStack.translate(DualWieldOverrides.rightOffset(stack, DualWieldEligibility.getClientRightGunXOffset()) * (1.0f - focusProgress), 0.0d, 0.0d);
    }

    @Inject(method = {"lambda$renderFirstPerson$5"}, at = {@At("RETURN")})
    private void dualWield$leaveMainRenderInvocation(ItemStack stack, LocalPlayer player, float partialTick, PoseStack poseStack, ItemDisplayContext context, int light, MultiBufferSource bufferSource, GunDisplayInstance display, CallbackInfo callback) {
        int invocationDepth = DUAL_WIELD_RENDER_INVOCATION_DEPTH.get().intValue();
        if (DUAL_WIELD_ACTIVE_MAIN_RENDER_DEPTH.get().intValue() == invocationDepth) {
            DUAL_WIELD_ACTIVE_MAIN_RENDER_DEPTH.remove();
            DualRenderContext.clear();
        }
        if (invocationDepth <= 1) {
            DUAL_WIELD_RENDER_INVOCATION_DEPTH.remove();
        } else {
            DUAL_WIELD_RENDER_INVOCATION_DEPTH.set(Integer.valueOf(invocationDepth - 1));
        }
    }

    /**
     * F 换手过渡: 主手原本没有枪可收、换进来的主手是枪时, TaCZ 会立刻开始 draw。
     * 为了让"副手旧枪 put_away -> 主手新枪 draw"有先后顺序, 过渡期间先不渲染该主手枪,
     * 等过渡结束后由 OffhandHandSwap 补一次 draw。
     */
    @Inject(method = {"renderFirstPerson"}, at = {@At("HEAD")}, cancellable = true, remap = false)
    private void taczfixes$suppressEnteringMainGunDuringHandSwap(LocalPlayer player, ItemStack stack, net.minecraft.world.item.ItemDisplayContext context, PoseStack poseStack, MultiBufferSource bufferSource, int light, float partialTick, CallbackInfo callback) {
        if (OffhandDisplayManager.shouldSuppressMainHandRender(stack)) {
            callback.cancel();
        }
    }
}
