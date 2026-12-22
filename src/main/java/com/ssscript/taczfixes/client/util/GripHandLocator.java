package com.ssscript.taczfixes.client.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.mixin.MixinAnimationControllerAccessor;
import com.ssscript.taczfixes.client.util.dual.OffhandDisplayManager;
import com.ssscript.taczfixes.client.util.dual.TrackingRig;
import com.ssscript.taczfixes.client.util.refit.StandbySlotBuffer;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.AttachmentGroupOffsetHelper;
import com.ssscript.taczfixes.common.util.TaczItemCompat;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.api.client.animation.ObjectAnimation;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import com.tacz.guns.api.client.animation.statemachine.LuaAnimationStateMachine;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.BedrockAttachmentModel;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.index.ClientAttachmentVariantIndex;
import com.tacz.guns.util.SlotAdapterHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.lang.ref.WeakReference;

/** Applies an attachment's grip locator to the arm pose while TaCZ renders it. */
public final class GripHandLocator {
    private static final String NODE = "grip_hand";
    private static final float POSITION_FADE_DISTANCE = 7.0F / 16.0F;
    private static final float RELEASE_FADE_SECONDS = 0.10F;
    private static final Vector3f WIDE_LEFT_WRIST = new Vector3f(6.0F / 16.0F, 12.0F / 16.0F, 0.0F);
    private static final Vector3f WIDE_RIGHT_WRIST = new Vector3f(-5.0F / 16.0F, 12.0F / 16.0F, 0.0F);
    private static final Vector3f SLIM_LEFT_WRIST = new Vector3f(5.5F / 16.0F, 12.5F / 16.0F, 0.0F);
    private static final Vector3f SLIM_RIGHT_WRIST = new Vector3f(-5.5F / 16.0F, 12.5F / 16.0F, 0.0F);
    private static final Map<BedrockAnimatedModel, GripSetup> SETUPS = new WeakHashMap<>();
    private static final String[] SLOT_KEYS = java.util.Arrays.stream(AttachmentType.values())
            .map(type -> "Attachment" + type.name()).toArray(String[]::new);

    public static void clear() {
        SETUPS.clear();
    }

    private GripHandLocator() {
    }

    /** Applies the current grip translation correction to TaCZ's native left arm. */
    public static void applyNativeLeftArmCorrection(PoseStack poseStack, BedrockAnimatedModel animatedModel) {
        if (poseStack == null) return;
        Matrix4f handNodePose = new Matrix4f(poseStack.last().pose());
        Matrix4f armPose = new Matrix4f(handNodePose)
                .rotate(com.mojang.math.Axis.ZP.rotationDegrees(180.0F));
        GripTarget gripPose = resolveGripFrame(animatedModel, handNodePose);
        if (gripPose == null) return;
        if (applyGripLocatorCorrection(armPose, gripPose, animatedModel, HumanoidArm.LEFT)) {
            poseStack.last().pose().setTranslation(armPose.m30(), armPose.m31(), armPose.m32());
        }
    }

    /** Resolves the locator in the same render space as the incoming hand-node pose. */
    public static GripTarget resolveGripFrame(BedrockAnimatedModel animatedModel, Matrix4f handNodePose) {
        if (!(animatedModel instanceof BedrockGunModel gunModel) || handNodePose == null) return null;
        ItemStack gunStack = gunModel.getCurrentGunItem();
        if (gunStack == null || gunStack.isEmpty()) return null;
        GripTarget target = resolveGunLocalGripFrame(gunModel, gunStack);
        if (target == null) return null;
        Matrix4f gunPose = resolveGunPose(gunModel, handNodePose);
        if (gunPose == null) return null;
        target.pose().mulLocal(gunPose);
        return target;
    }

    /** Resolves the animated hand node's model-space parent transform. */
    public static Matrix4f resolveGunPose(BedrockAnimatedModel animatedModel, Matrix4f handNodePose) {
        if (!(animatedModel instanceof BedrockGunModel gunModel) || handNodePose == null) return null;
        BedrockPart handNode = TrackingRig.of(gunModel).supportHand();
        if (handNode == null) return null;
        PoseStack localHandPose = new PoseStack();
        StandbySlotBuffer.applyNodePathTransform(handNode, localHandPose);
        Matrix4f handInGun = new Matrix4f(localHandPose.last().pose());
        if (!finite(handInGun) || Math.abs(handInGun.determinant()) < 1.0E-8F) return null;
        Matrix4f gunPose = new Matrix4f(handNodePose).mul(handInGun.invert());
        return finite(gunPose) ? gunPose : null;
    }

    /** Both views use the same attachment-local point and the current mount transform. */
    public static GripTarget resolveGunLocalGripFrame(BedrockGunModel gunModel, ItemStack gunStack) {
        if (gunModel == null || gunStack == null || gunStack.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        GripSetup setup = SETUPS.get(gunModel);
        if (setup == null || !setup.matches(gunStack, gun)) {
            setup = new GripSetup(gunStack, gun);
            SETUPS.put(gunModel, setup);
        }
        return resolveMount(gunModel, gunStack, setup);
    }

    /** Remote displays may share a model with the local first-person gun. */
    public static final class RemoteGrip {
        private GripSetup setup;

        public GripTarget resolve(BedrockGunModel model, ItemStack stack) {
            IGun gun = IGun.getIGunOrNull(stack);
            if (gun == null) return null;
            if (setup == null || !setup.matches(stack, gun)) setup = new GripSetup(stack, gun);
            return resolveMount(model, stack, setup);
        }
    }

    private static GripTarget resolveMount(BedrockGunModel gunModel, ItemStack gunStack, GripSetup setup) {
        LocatorMount locatorMount = setup.locator;
        if (locatorMount == null) return null;
        BedrockPart locator = findLocator(locatorMount.model());
        String slotKey = locatorMount.type().name().toLowerCase(Locale.ROOT);
        BedrockPart mount = gunModel.getNode(slotKey + "_pos");
        if (mount == null) return null;
        AutomaticGripLocator.Grip inferred = null;
        if (locator == null) {
            if (locatorMount.type() != AttachmentType.GRIP || !Config.AUTO_GRIP_HAND.get()) return null;
            inferred = AutomaticGripLocator.find(locatorMount.model());
            if (inferred == null) return null;
        }
        Matrix4f pose = resolveTarget(gunStack, locatorMount, mount, locator, inferred);
        if (pose == null) return null;
        return new GripTarget(pose, mount, inferred != null, inferred == null ? 1f : inferred.weight());
    }

    /** Aligns the wrist to the grip locator, fading only when lefthand_pos moves from idle. */
    public static boolean applyGripLocatorCorrection(Matrix4f armPose, GripTarget target,
                                                     BedrockAnimatedModel model, HumanoidArm arm) {
        if (!(model instanceof BedrockGunModel gunModel) || target == null
                || !finite(armPose) || !finite(target.pose())) return false;
        ItemStack gunStack = gunModel.getCurrentGunItem();
        if (gunStack == null || gunStack.isEmpty()) return false;
        Vector3f wristPosition = armPose.transformPosition(wristCenter(arm));
        Vector3f locatorPosition = target.pose().getTranslation(new Vector3f());
        if (!wristPosition.isFinite() || !locatorPosition.isFinite()) return false;

        float correctionWeight = target.trackingWeight(gunModel, gunStack, arm);
        Vector3f worldCorrection = locatorPosition.sub(wristPosition).mul(correctionWeight);
        if (!worldCorrection.isFinite()) return false;
        armPose.setTranslation(armPose.m30() + worldCorrection.x,
                armPose.m31() + worldCorrection.y, armPose.m32() + worldCorrection.z);
        return finite(armPose);
    }

    private static float animationWeight(BedrockGunModel model, ItemStack gunStack, HumanoidArm arm, BedrockPart mount) {
        BedrockPart handNode = TrackingRig.of(model).supportHand();
        if (handNode == null) return 0f;
        GripSetup setup = SETUPS.get(model);
        if (setup == null) return 0f;
        GripState state = setup.arms.computeIfAbsent(arm, ignored -> new GripState(handNode, mount));
        Matrix4f relativeHandPose = pathMatrix(state.handPath, 0);
        if (!finite(relativeHandPose)) return 0f;
        Vector3f relativeHandPosition = relativeHandPose.getTranslation(new Vector3f());
        Boolean idlePose = getIdlePose(model, gunStack, state);
        if (state.idleHandPosition == null && Boolean.FALSE.equals(idlePose)) return 0f;
        if (state.idleHandPosition == null || Boolean.TRUE.equals(idlePose)) {
            state.idleHandPosition = relativeHandPosition;
        }
        float distance = state.idleHandPosition.distance(relativeHandPosition);
        float positionWeight = 1.0F - smoothStep(distance / POSITION_FADE_DISTANCE);
        return updateCorrectionWeight(state, positionWeight);
    }

    private static float updateCorrectionWeight(GripState state, float targetWeight) {
        long now = System.nanoTime();
        // The return stroke already eases into idle through smoothStep. A second
        // time filter would leave the wrist at the bare gun before sliding to the grip.
        if (state.lastCorrectionUpdateNanos == 0L || targetWeight >= state.correctionWeight) {
            state.correctionWeight = targetWeight;
        } else {
            float elapsedSeconds = Math.min(0.1F,
                    (now - state.lastCorrectionUpdateNanos) / 1_000_000_000.0F);
            float blend = 1.0F - (float) Math.exp(-elapsedSeconds / RELEASE_FADE_SECONDS);
            state.correctionWeight += (targetWeight - state.correctionWeight) * blend;
        }
        state.lastCorrectionUpdateNanos = now;
        return state.correctionWeight;
    }

    private static float smoothStep(float value) {
        float clamped = Math.max(0.0F, Math.min(1.0F, value));
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }

    private static Vector3f wristCenter(HumanoidArm arm) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean slim = minecraft.player != null
                && minecraft.player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        if (slim) {
            return new Vector3f(arm == HumanoidArm.LEFT ? SLIM_LEFT_WRIST : SLIM_RIGHT_WRIST);
        }
        return new Vector3f(arm == HumanoidArm.LEFT ? WIDE_LEFT_WRIST : WIDE_RIGHT_WRIST);
    }

    /** 比较序列化槽位，只有配置发生变化时才解码物品、查询变体和定位骨骼。 */
    private static final class GripSetup {
        final ResourceLocation gunId;
        final LocatorMount locator;
        final Map<HumanoidArm, GripState> arms = new EnumMap<>(HumanoidArm.class);
        final net.minecraft.nbt.Tag[] slots = new net.minecraft.nbt.Tag[SLOT_KEYS.length];
        final net.minecraft.nbt.Tag custom;

        GripSetup(ItemStack stack, IGun gun) {
            gunId = gun.getGunId(stack);
            locator = findInstalledLocatorModel(stack, gun);
            var tag = com.ssscript.taczfixes.common.util.ItemNbt.get(stack);
            for (int index = 0; index < slots.length; index++) {
                var value = tag == null ? null : tag.get(SLOT_KEYS[index]);
                if (value != null) slots[index] = value.copy();
            }
            var value = tag == null ? null : tag.get("TaczFixesCustomSlots");
            custom = value == null ? null : value.copy();
        }

        boolean matches(ItemStack stack, IGun gun) {
            if (!Objects.equals(gunId, gun.getGunId(stack))) return false;
            var tag = com.ssscript.taczfixes.common.util.ItemNbt.get(stack);
            for (int index = 0; index < slots.length; index++) {
                if (!Objects.equals(slots[index], tag == null ? null : tag.get(SLOT_KEYS[index]))) return false;
            }
            return Objects.equals(custom, tag == null ? null : tag.get("TaczFixesCustomSlots"));
        }
    }

    private static Boolean getIdlePose(BedrockAnimatedModel model, ItemStack gunStack, GripState state) {
        GunDisplayInstance display = TimelessAPI.getGunDisplay(gunStack).orElse(null);
        if (display == null || display.getGunModel() != model) {
            display = OffhandDisplayManager.getActiveFor(gunStack);
        }
        LuaAnimationStateMachine<?> stateMachine = display == null ? null : display.getAnimationStateMachine();
        if (stateMachine == null || !stateMachine.isInitialized()) return null;
        AnimationController controller = stateMachine.getAnimationController();
        if (controller == null) return null;
        synchronized (controller) {
            var access = (MixinAnimationControllerAccessor) controller;
            if (state.controller == null || state.controller.get() != controller) {
                state.controller = new WeakReference<>(controller);
                ObjectAnimation idle = TrackingRig.of(model).idle(access.dualWield$getPrototypes());
                state.idleName = idle == null ? null : idle.name;
                state.idleHandPosition = null;
            }
            for (ObjectAnimationRunner runner : access.dualWield$getCurrentRunners()) {
                if (runner == null || runner.isStopped()) continue;
                if (state.movesHand(runner.getAnimation())) return false;
                ObjectAnimationRunner transition = runner.getTransitionTo();
                if (transition != null && !transition.isStopped() && state.movesHand(transition.getAnimation())) return false;
            }
        }
        return true;
    }

    private static boolean isIdle(ObjectAnimation animation) {
        if (animation == null || animation.name == null) return false;
        return "idle".equals(animation.name) || "static_idle".equals(animation.name);
    }

    private static Matrix4f resolveTarget(ItemStack gunStack, LocatorMount locatorMount,
                                          BedrockPart mount, BedrockPart locator, AutomaticGripLocator.Grip inferred) {
        String slotKey = locatorMount.type().name().toLowerCase(Locale.ROOT);
        PoseStack pose = new PoseStack();
        StandbySlotBuffer.applyNodePathTransform(mount, pose);
        pose.translate(0.0F, -1.5F, 0.0F);
        AttachmentGroupOffsetHelper.applyForGun(pose, gunStack, slotKey);
        StandbySlotBuffer.applyPosAlter(mount, gunStack, pose, slotKey);
        ResourceLocation adapter = SlotAdapterHelper.getEffectiveSlotAdapter(gunStack, locatorMount.type(), locatorMount.id());
        if (adapter != null) {
            TimelessAPI.getClientSlotAdapterIndex(adapter).ifPresent(index -> applyOffset(pose, index.getMountOffset()));
        }
        applyOffset(pose, locatorMount.overlayOffset());
        if (locator != null) {
            StandbySlotBuffer.applyNodePathTransform(locator, pose);
        } else {
            // The wrist approaches from the left of the gun. Keep it just off the shaft's centre.
            float clearance = inferred.radius() * 0.7f;
            pose.translate((inferred.x() - clearance) / 16f, (24f + inferred.y()) / 16f, inferred.z() / 16f);
        }
        Matrix4f result = new Matrix4f(pose.last().pose());
        return finite(result) ? result : null;
    }

    private static void applyOffset(PoseStack pose, Vector3f offset) {
        if (offset != null) pose.translate(offset.x / 16f, -offset.y / 16f, offset.z / 16f);
    }

    private static List<BedrockPart> nodePath(BedrockPart node) {
        ArrayList<BedrockPart> path = new ArrayList<>();
        for (BedrockPart current = node; current != null; current = current.getParent()) path.add(current);
        java.util.Collections.reverse(path);
        return path;
    }

    private static Matrix4f pathMatrix(List<BedrockPart> path, int startIndex) {
        PoseStack pose = new PoseStack();
        for (int i = Math.max(0, startIndex); i < path.size(); i++) {
            path.get(i).translateAndRotateAndScale(pose);
        }
        return new Matrix4f(pose.last().pose());
    }

    private static BedrockPart findLocator(BedrockModel model) {
        if (model == null) return null;
        BedrockPart node = model.getNode(NODE);
        return node == null ? model.getNode("grip_locator") : node;
    }

    private static LocatorMount findInstalledLocatorModel(ItemStack gunStack, IGun gun) {
        LocatorMount gripAttachment = findLocatorForType(gunStack, gun, AttachmentType.GRIP);
        if (gripAttachment != null && findLocator(gripAttachment.model()) != null) return gripAttachment;
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.GRIP || type == AttachmentType.NONE) continue;
            LocatorMount mount = findLocatorForType(gunStack, gun, type);
            if (mount != null && findLocator(mount.model()) != null) return mount;
        }
        return gripAttachment;
    }

    private static LocatorMount findLocatorForType(ItemStack gunStack, IGun gun, AttachmentType type) {
        ItemStack attachmentStack = TaczItemCompat.getAttachment(gun, gunStack, type);
        IAttachment attachment = attachmentStack == null || attachmentStack.isEmpty()
                ? null : IAttachment.getIAttachmentOrNull(attachmentStack);
        ResourceLocation id = attachment == null ? null : attachment.getAttachmentId(attachmentStack);
        if (id == null || com.tacz.guns.api.DefaultAssets.isEmptyAttachmentId(id)) {
            id = gun.getBuiltInAttachmentId(gunStack, type);
        }
        if (id == null || com.tacz.guns.api.DefaultAssets.isEmptyAttachmentId(id)) return null;
        BedrockAttachmentModel model = TimelessAPI.getClientAttachmentIndex(id)
                .map(index -> index.getAttachmentModel()).orElse(null);
        ClientAttachmentVariantIndex variant = attachment == null ? null
                : TimelessAPI.getClientAttachmentVariantIndex(attachmentStack).orElse(null);
        if (variant != null && variant.isReplaceMode() && variant.getAttachmentModel() != null
                && variant.getModelTexture() != null) {
            model = variant.getAttachmentModel();
        }
        Vector3f overlayOffset = variant != null && variant.isOverlayMode() ? variant.getMountOffset() : null;
        return model == null ? null : new LocatorMount(model, type, id, overlayOffset);
    }

    private static boolean finite(Matrix4f matrix) {
        return matrix != null
                && Float.isFinite(matrix.m00()) && Float.isFinite(matrix.m01()) && Float.isFinite(matrix.m02())
                && Float.isFinite(matrix.m10()) && Float.isFinite(matrix.m11()) && Float.isFinite(matrix.m12())
                && Float.isFinite(matrix.m20()) && Float.isFinite(matrix.m21()) && Float.isFinite(matrix.m22())
                && Float.isFinite(matrix.m30()) && Float.isFinite(matrix.m31()) && Float.isFinite(matrix.m32());
    }

    private record LocatorMount(BedrockAttachmentModel model, AttachmentType type, ResourceLocation id,
                                Vector3f overlayOffset) {
    }

    public record GripTarget(Matrix4f pose, BedrockPart mount, boolean automatic, float strength) {
        public float trackingWeight(BedrockGunModel model, ItemStack stack, HumanoidArm arm) {
            return strength * animationWeight(model, stack, arm, mount);
        }
    }

    private static final class GripState {
        private final List<BedrockPart> handPath;
        private WeakReference<AnimationController> controller;
        private String idleName;
        private Vector3f idleHandPosition;
        private long lastCorrectionUpdateNanos;
        private float correctionWeight;

        // 常驻相机、呼吸和根节点轨道不影响握持基准。只检查相对骨骼链上会移动腕部的轨道。
        private boolean movesHand(ObjectAnimation animation) {
            if (animation == null || isIdle(animation) || animation.name.equals(idleName)) return false;
            for (int index = 0; index < handPath.size(); index++) {
                var channels = animation.getChannels().get(handPath.get(index).name);
                if (channels == null || channels.isEmpty()) continue;
                if (index < handPath.size() - 1) return true;
                for (var channel : channels) {
                    if (channel.type == com.tacz.guns.api.client.animation.ObjectAnimationChannel.ChannelType.TRANSLATION) return true;
                }
            }
            return false;
        }

        private GripState(BedrockPart hand, BedrockPart mount) {
            List<BedrockPart> path = nodePath(hand);
            List<BedrockPart> mountPath = nodePath(mount);
            int first = 0;
            while (first < path.size() && first < mountPath.size() && path.get(first) == mountPath.get(first)) first++;
            handPath = List.copyOf(path.subList(first, path.size()));
        }
    }

}
