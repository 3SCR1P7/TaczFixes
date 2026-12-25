package com.ssscript.taczfixes.client.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ssscript.taczfixes.client.mixin.MixinAnimationControllerAccessor;
import com.ssscript.taczfixes.client.mixin.compat.lr.MixinLrShieldTransforms;
import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import com.tacz.guns.client.animation.statemachine.ItemAnimationStateContext;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.renderer.item.AnimateGeoItemRenderer;
import me.xjqsh.lrtactical.api.LrTacticalAPI;
import me.xjqsh.lrtactical.api.item.IConsumable;
import me.xjqsh.lrtactical.api.item.IThrowable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** LRTactical display models are shared by every stack of the same weapon. */
public final class LrWeaponRender {
    private static BedrockAnimatedModel model;
    private static ItemStack held;
    private static AnimatedModelPose bones;
    private static Matrix4f transform;
    private static Matrix4f heldTransform;
    private static float runWeight;

    private static final Map<LivingEntity, RemoteWeapon> REMOTE = new WeakHashMap<>();

    private static final class RemoteWeapon {
        final BedrockAnimatedModel model;
        final AnimatedModelPose bones;
        Matrix4f transform;
        Matrix4f heldTransform;
        float run;

        RemoteWeapon(BedrockAnimatedModel model) {
            this.model = model;
            bones = new AnimatedModelPose(model);
        }
    }

    private LrWeaponRender() {}

    public static void clearWorld() {
        REMOTE.clear();
        beginFrame();
    }

    public static void removeRemote(LivingEntity player) {
        REMOTE.remove(player);
    }

    public static void beginRemote(LivingEntity player) {
        RemoteWeapon remote = REMOTE.get(player);
        if (remote != null) remote.heldTransform = null;
    }

    public static Matrix4f sampleRemote(LivingEntity player, ItemStack stack, BedrockAnimatedModel current, float run) {
        var renderer = renderer(stack);
        if (renderer == null || renderer.getModel(stack) != current) return null;
        RemoteWeapon remote = REMOTE.get(player);
        if (remote == null || remote.model != current) {
            remote = new RemoteWeapon(current);
            REMOTE.put(player, remote);
        }
        remote.run = run;
        remote.bones.captureAnimatedBones();
        remote.transform = displayTransform(renderer, stack, player.getMainArm());
        return remote.transform;
    }

    public static AnimateGeoItemRenderer<?, ?> renderer(ItemStack stack) {
        return IClientItemExtensions.of(stack.getItem()).getCustomRenderer() instanceof AnimateGeoItemRenderer<?, ?> r ? r : null;
    }

    public static void beginFrame() {
        held = null;
        heldTransform = null;
    }

    public static Matrix4f transform() {
        return transform;
    }

    public static <C extends ItemAnimationStateContext> BedrockAnimatedModel sample(
            AnimateGeoItemRenderer<?, C> renderer, LocalPlayer player, ItemStack stack, float partialTick, boolean puttingAway) {
        if (renderer == null) return null;
        if (!puttingAway && renderer.needReInit(stack)) renderer.tryInit(stack, player, partialTick);
        var machine = renderer.getStateMachine(stack);
        var current = renderer.getModel(stack);
        if (current == null || machine == null || (!puttingAway && !machine.isInitialized())) return null;
        if (current != model) {
            model = current;
            bones = new AnimatedModelPose(model);
        }
        model.cleanAnimationTransform();
        model.cleanCameraAnimationTransform();
        machine.processContextIfExist(ctx -> renderer.updateContext(ctx, stack, player, partialTick));
        machine.update();
        runWeight = movementWeight(machine.getAnimationController());
        bones.capture();
        transform = displayTransform(renderer, stack, player.getMainArm());
        held = stack;
        return model;
    }

    public static float runWeight(LivingEntity player) {
        RemoteWeapon remote = REMOTE.get(player);
        return remote == null ? runWeight : remote.run;
    }

    // Authored transitions take precedence over the sprint flag, which changes before the blend ends.
    public static float movementWeight(AnimationController controller) {
        synchronized (controller) {
            var access = (MixinAnimationControllerAccessor) controller;
            for (var runner : access.dualWield$getCurrentRunners()) {
                if (runner == null) continue;
                float weight = runWeight(runner);
                if (runner.isTransitioning()) {
                    float next = runWeight(runner.getTransitionTo());
                    if (weight < 0f && next < 0f) continue;
                    float blend = (float) runner.getTransitionProgressNs() / Math.max(1L, runner.getTransitionTimeNs());
                    return Mth.lerp(Mth.clamp(blend, 0f, 1f), Math.max(0f, weight), Math.max(0f, next));
                }
                if (weight >= 0f) return weight;
            }
            var clips = access.dualWield$getPrototypes();
            if (clips.containsKey("run") || clips.containsKey("sprint")) return 0f;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.isSprinting() ? Mth.clamp(player.walkAnimation.speed() * 2f, 0f, 1f) : 0f;
    }

    // Negative means this track carries no identifiable sprint motion.
    private static float runWeight(ObjectAnimationRunner runner) {
        if (runner == null || runner.isStopped()) return -1f;
        var animation = runner.getAnimation();
        return switch (animation.name) {
            case "run", "run_hold", "sprint", "sprint_hold", "sprint_loop", "run_loop" -> 1f;
            case "run_start", "run_end", "sprint_start", "sprint_end" -> {
                float progress = Mth.clamp(runner.getProgressNs() / Math.max(1f, animation.getMaxEndTimeS() * 1.0e9f), 0f, 1f);
                yield animation.name.endsWith("_start") ? progress : 1f - progress;
            }
            default -> -1f;
        };
    }

    private static Matrix4f displayTransform(AnimateGeoItemRenderer<?, ?> renderer, ItemStack stack, HumanoidArm arm) {
        ItemTransforms transforms = null;
        Vector3f offset = null;
        if (renderer instanceof MixinLrShieldTransforms shield) {
            transforms = shield.taczfixes$transforms();
            offset = shield.taczfixes$displayOffset();
        } else if (stack.getItem() instanceof IConsumable) {
            var display = LrTacticalAPI.getConsumableDisplay(stack).orElse(null);
            if (display != null) {
                transforms = display.getTransforms();
                offset = display.getDisplayOffset();
            }
        } else if (stack.getItem() instanceof IThrowable) {
            var display = LrTacticalAPI.getThrowableDisplay(stack).orElse(null);
            if (display != null) {
                transforms = display.getTransforms();
                offset = display.getDisplayOffset();
            }
        } else {
            var display = LrTacticalAPI.getMeleeDisplay(stack).orElse(null);
            if (display != null) {
                transforms = display.getTransforms();
                offset = display.getDisplayOffset();
            }
        }
        PoseStack pose = new PoseStack();
        ItemDisplayContext context = arm == HumanoidArm.RIGHT ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                : ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        // Match LRTactical's renderByItem sequence exactly. The half-block translations
        // surround ItemTransform, so omitting them changes the pivot for scaled/rotated
        // consumables and makes them float in third person.
        pose.translate(0.5f, 0.5f, 0.5f);
        if (transforms != null) transforms.getTransform(context).apply(false, pose);
        pose.translate(-0.5f, -0.5f, -0.5f);
        if (offset != null) pose.translate(offset.x, offset.y, offset.z);
        pose.translate(0.5f, 1.5f, 0.5f);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        return pose.last().pose();
    }

    /** Convert the actual LR idle camera to player-model space once. The hand paths
     * already include the item's display transform, so remove it before solving reach. */
    public static Matrix4f armAnchor(LivingEntity player, ModelPart head, HumanoidArm arm) {
        RemoteWeapon remote = REMOTE.get(player);
        BedrockAnimatedModel weapon = remote == null ? model : remote.model;
        Matrix4f display = remote == null ? transform : remote.transform;
        Matrix4f view = new Matrix4f().translation(head.x / 16f, head.y / 16f, head.z / 16f)
                .rotateZYX(head.zRot, head.yRot, head.xRot).translate(0f, -2f / 16f, 0f);
        if (arm == HumanoidArm.LEFT) view.scale(-1f, 1f, 1f);
        view.mul(AnimateGeoItemRenderer.getPositioningNodeInverse(weapon.getIdleSightPath()))
                .translate(0f, -1.5f, 0f);
        return view.mul(new Matrix4f(display).invert());
    }

    public static void bindWeapon(LivingEntity player, Matrix4f anchor) {
        RemoteWeapon remote = REMOTE.get(player);
        if (remote == null) heldTransform = new Matrix4f(anchor).mul(transform);
        else remote.heldTransform = new Matrix4f(anchor).mul(remote.transform);
    }

    // Draw from the same solved frame as the wrists. Going through translateToHand
    // here would add the vanilla arm and Player Animator item transforms a second time.
    public static boolean renderTracked(LivingEntity entity, ItemStack stack, HumanoidArm arm,
                                        ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light) {
        if (arm != entity.getMainArm()) return false;
        boolean local = entity == Minecraft.getInstance().player;
        RemoteWeapon remote = REMOTE.get(entity);
        if (local ? !appliesTo(stack, context) : remote == null || stack != entity.getMainHandItem()
                || !com.ssscript.taczfixes.client.util.dual.ThirdPersonAnimationTracker.hasTrackedPose(entity, stack)) return false;
        Matrix4f anchor = local ? heldTransform : remote.heldTransform;
        BedrockAnimatedModel weapon = local ? model : remote.model;
        if (anchor == null) return false;
        var itemRenderer = renderer(stack);
        if (itemRenderer == null || itemRenderer.getModel(stack) != weapon) return false;
        pose.pushPose();
        GunRecolorManager.pushRenderStack(stack);
        try {
            pose.last().pose().mul(anchor);
            pose.last().normal().mul(new Matrix3f(anchor).invert().transpose());
            (local ? bones : remote.bones).apply();
            weapon.render(pose, context, itemRenderer.getRenderType(stack), light, OverlayTexture.NO_OVERLAY, buffers);
        } finally {
            weapon.cleanAnimationTransform();
            GunRecolorManager.popRenderStack();
            pose.popPose();
        }
        return true;
    }

    public static boolean appliesTo(ItemStack stack, ItemDisplayContext context) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || held != stack) return false;
        return context == (player.getMainArm() == HumanoidArm.RIGHT
                ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND);
    }

    public static void applyPose() {
        bones.apply();
    }

    public static void clearPose() {
        model.cleanAnimationTransform();
    }
}
