package com.ssscript.taczfixes.client.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ssscript.taczfixes.client.mixin.MixinAnimationControllerAccessor;
import com.ssscript.taczfixes.client.mixin.compat.lr.MixinLrShieldTransforms;
import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import com.tacz.guns.client.animation.statemachine.ItemAnimationStateContext;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.renderer.item.AnimateGeoItemRenderer;
import me.xjqsh.lrtactical.api.LrTacticalAPI;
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
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** LRTactical display models are shared by every stack of the same weapon. */
public final class LrWeaponRender {
    private static BedrockAnimatedModel model;
    private static ItemStack held;
    private static BonePose[] bones;
    private static Matrix4f transform;
    private static Matrix4f heldTransform;
    private static float runWeight;

    private LrWeaponRender() {}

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
            bones = model.getIndexBones().keySet().stream().map(model::getNode)
                    .filter(java.util.Objects::nonNull).map(BonePose::new).toArray(BonePose[]::new);
        }
        model.cleanAnimationTransform();
        model.cleanCameraAnimationTransform();
        machine.processContextIfExist(ctx -> renderer.updateContext(ctx, stack, player, partialTick));
        machine.update();
        runWeight = movementWeight(machine.getAnimationController());
        for (BonePose bone : bones) bone.capture();
        transform = displayTransform(renderer, stack, player.getMainArm());
        held = stack;
        return model;
    }

    public static float runWeight() {
        return runWeight;
    }

    // Follow the movement track through run_start, airborne holds and run_end.
    // The player's sprint flag changes before the corresponding motion finishes.
    private static float movementWeight(AnimationController controller) {
        synchronized (controller) {
            for (var runner : ((MixinAnimationControllerAccessor) controller).dualWield$getCurrentRunners()) {
                if (runner == null) continue;
                float weight = runWeight(runner);
                if (runner.isTransitioning()) {
                    float blend = (float) runner.getTransitionProgressNs() / Math.max(1L, runner.getTransitionTimeNs());
                    weight = Mth.lerp(Mth.clamp(blend, 0f, 1f), weight, runWeight(runner.getTransitionTo()));
                }
                if (weight > 0f) return weight;
            }
        }
        return 0f;
    }

    private static float runWeight(ObjectAnimationRunner runner) {
        if (runner == null || runner.isStopped()) return 0f;
        var animation = runner.getAnimation();
        return switch (animation.name) {
            case "run", "run_hold" -> 1f;
            case "run_start", "run_end" -> {
                float progress = Mth.clamp(runner.getProgressNs() / Math.max(1f, animation.getMaxEndTimeS() * 1.0e9f), 0f, 1f);
                yield "run_start".equals(animation.name) ? progress : 1f - progress;
            }
            default -> 0f;
        };
    }

    private static Matrix4f displayTransform(AnimateGeoItemRenderer<?, ?> renderer, ItemStack stack, HumanoidArm arm) {
        ItemTransforms transforms = null;
        Vector3f offset = null;
        if (renderer instanceof MixinLrShieldTransforms shield) {
            transforms = shield.taczfixes$transforms();
            offset = shield.taczfixes$displayOffset();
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
        // Vanilla's -0.5 item origin cancels the renderer's pivot translation.
        if (transforms != null) transforms.getTransform(context).apply(false, pose);
        if (offset != null) pose.translate(offset.x, offset.y, offset.z);
        pose.translate(0, 1, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        return pose.last().pose();
    }

    /** Convert the actual LR idle camera to player-model space once. The hand paths
     * already include the item's display transform, so remove it before solving reach. */
    public static Matrix4f armAnchor(ModelPart head, HumanoidArm arm) {
        Matrix4f view = new Matrix4f().translation(head.x / 16f, head.y / 16f, head.z / 16f)
                .rotateZYX(head.zRot, head.yRot, head.xRot).translate(0f, -2f / 16f, 0f);
        if (arm == HumanoidArm.LEFT) view.scale(-1f, 1f, 1f);
        view.mul(AnimateGeoItemRenderer.getPositioningNodeInverse(model.getIdleSightPath()))
                .translate(0f, -1.5f, 0f);
        return view.mul(new Matrix4f(transform).invert());
    }

    public static void bindWeapon(Matrix4f anchor) {
        heldTransform = new Matrix4f(anchor).mul(transform);
    }

    // Draw from the same solved frame as the wrists. Going through translateToHand
    // here would add the vanilla arm and Player Animator item transforms a second time.
    public static boolean renderTracked(LivingEntity entity, ItemStack stack, HumanoidArm arm,
                                        ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light) {
        if (heldTransform == null || entity != Minecraft.getInstance().player || arm != entity.getMainArm()
                || !appliesTo(stack, context)) return false;
        var itemRenderer = renderer(stack);
        if (itemRenderer == null || itemRenderer.getModel(stack) != model) return false;
        pose.pushPose();
        GunRecolorManager.pushRenderStack(stack);
        try {
            pose.last().pose().mul(heldTransform);
            pose.last().normal().mul(new Matrix3f(heldTransform).invert().transpose());
            applyPose();
            model.render(pose, context, itemRenderer.getRenderType(stack), light, OverlayTexture.NO_OVERLAY, buffers);
        } finally {
            clearPose();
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
        for (BonePose bone : bones) bone.apply();
    }

    public static void clearPose() {
        model.cleanAnimationTransform();
    }

    private static final class BonePose {
        private final BedrockPart part;
        private final Vector3f offset = new Vector3f();
        private final Quaternionf rotation = new Quaternionf();
        private final Vector3f scale = new Vector3f();

        BonePose(BedrockPart part) {
            this.part = part;
        }

        void capture() {
            offset.set(part.offsetX, part.offsetY, part.offsetZ);
            rotation.set(part.additionalQuaternion);
            scale.set(part.xScale, part.yScale, part.zScale);
        }

        void apply() {
            part.offsetX = offset.x;
            part.offsetY = offset.y;
            part.offsetZ = offset.z;
            part.additionalQuaternion.set(rotation);
            part.xScale = scale.x;
            part.yScale = scale.y;
            part.zScale = scale.z;
        }
    }
}
