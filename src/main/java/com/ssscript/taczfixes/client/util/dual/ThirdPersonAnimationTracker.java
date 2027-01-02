package com.ssscript.taczfixes.client.util.dual;

import com.ssscript.taczfixes.client.util.BlindFireAnimation;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.handler.FirstPersonRenderHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.util.AnimatedModelPose;
import com.ssscript.taczfixes.client.util.GripHandLocator;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.network.ClientMessageWeaponPose;
import com.ssscript.taczfixes.common.util.DualWieldEligibility;
import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.api.client.other.ThirdPersonManager;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.compat.playeranimator.PlayerAnimatorCompat;
import com.tacz.guns.util.time.GunTime;
import com.ssscript.taczfixes.client.util.LrWeaponRender;
import com.ssscript.taczfixes.common.compat.LrWeapons;
import com.ssscript.taczfixes.common.compat.ysm.YsmHeldLayerRenderState;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.renderer.item.GunItemRendererWrapper;
import com.tacz.guns.client.renderer.item.GunItemTransforms;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.pojo.TransformScale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class ThirdPersonAnimationTracker {
    private static final long POSE_MAX_AGE_NANOS = 500_000_000L;
    private static final Map<LivingEntity, EntityPose> POSES = new WeakHashMap<>();
    private static final Map<ModelPart, ArmPose> HELD_ITEM_BASELINES = new WeakHashMap<>();

    private ThirdPersonAnimationTracker() {
    }

    public static boolean drivesThirdPersonFrame(Minecraft minecraft) {
        return isThirdPersonView(minecraft) && Config.THIRD_PERSON_ANIMATION_TRACKING.get()
                && isWithinTrackingDistance(minecraft.player);
    }

    public static boolean isBlacklisted(ItemStack stack) {
        if (stack.isEmpty() || Config.THIRD_PERSON_ANIMATION_TRACKING_BLACKLIST.get().isEmpty()) return false;
        return isBlacklisted(ClientMessageWeaponPose.weaponId(stack));
    }

    static boolean isBlacklisted(ResourceLocation weapon) {
        var blacklist = Config.THIRD_PERSON_ANIMATION_TRACKING_BLACKLIST.get();
        return weapon != null && !blacklist.isEmpty() && blacklist.contains(weapon.toString());
    }

    public static boolean isThirdPersonView(Minecraft minecraft) {
        return minecraft.player != null && minecraft.level != null
                && minecraft.getCameraEntity() == minecraft.player
                && !minecraft.options.getCameraType().isFirstPerson();
    }

    public static boolean isWithinTrackingDistance(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        double distance = Config.THIRD_PERSON_ANIMATION_TRACKING_DISTANCE.get();
        return distance > 0.0 && minecraft.gameRenderer.getMainCamera().getPosition()
                .distanceToSqr(entity.getEyePosition(1.0F)) <= distance * distance;
    }

    // Player Animator selects its loop on the client tick. Use the last rendered pose here
    // so checking a distant player's sprint never evaluates their weapon between frames.
    public static boolean tracksDualMovement(AbstractClientPlayer player) {
        if (!Config.THIRD_PERSON_ANIMATION_TRACKING.get() || !isWithinTrackingDistance(player)
                || !DualWieldEligibility.isDualWielding(player)) return false;
        if (player == Minecraft.getInstance().player && !isThirdPersonView(Minecraft.getInstance())) return false;
        return currentSample(player, InteractionHand.MAIN_HAND) != null
                || currentSample(player, InteractionHand.OFF_HAND) != null;
    }

    public static boolean tracksRenderedGun(LivingEntity holder, ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(holder instanceof AbstractClientPlayer player)) return false;
        if (player == minecraft.player ? !drivesThirdPersonFrame(minecraft) : !eligible(player)) return false;
        EntityPose pose = POSES.get(player);
        if (pose == null) {
            return false;
        }
        if (DualRenderContext.getPhase() == DualRenderContext.HandPhase.OFFHAND) {
            return hasFreshGunPose(pose, player, InteractionHand.OFF_HAND, stack);
        }
        if (DualRenderContext.getPhase() == DualRenderContext.HandPhase.MAIN) {
            return hasFreshGunPose(pose, player, InteractionHand.MAIN_HAND, stack);
        }
        return hasFreshGunPose(pose, player, InteractionHand.MAIN_HAND, stack)
                || hasFreshGunPose(pose, player, InteractionHand.OFF_HAND, stack);
    }

    private static boolean hasFreshGunPose(EntityPose pose, LivingEntity entity, InteractionHand hand, ItemStack stack) {
        PoseSample sample = freshSample(pose, hand);
        return sample != null && sameGun(sample.stack(), stack)
                && sameGun(stack, visibleStack(entity, hand));
    }

    public static boolean applyGunPose(LivingEntity holder, ItemStack stack, BedrockGunModel model) {
        if (model == null || !tracksRenderedGun(holder, stack)) return false;
        EntityPose pose = POSES.get(holder);
        boolean off = holder == Minecraft.getInstance().player ? OffhandDisplayManager.isActiveModel(model)
                : DualRenderContext.getPhase() == DualRenderContext.HandPhase.OFFHAND || stack == holder.getOffhandItem();
        InteractionHand hand = off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        PoseSample sample = currentSample(holder, hand);
        AnimatedModelPose gun = pose.guns.get(hand);
        if (gun == null || sample == null || sample.model() != model || !sameGun(sample.stack(), stack)) return false;
        gun.apply();
        if (sample.grips() != null && sample.grips().part() != null) {
            sample.grips().part().apply(YsmHeldLayerRenderState.currentEntity() == holder);
        }
        return true;
    }

    /** Evaluate held guns before the camera and player model consume their pose. */
    public static void updateFrame(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        WeaponPoseSync.beginFrame();
        if (!drivesThirdPersonFrame(minecraft)) {
            if (LrWeapons.loaded()) LrWeaponRender.beginFrame();
            if (player == null || !Config.THIRD_PERSON_ANIMATION_TRACKING.get()) POSES.clear();
            else POSES.remove(player);
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        EntityPose pose = POSES.computeIfAbsent(player, ignored -> new EntityPose());
        pose.samples.clear();
        pose.playerAnimations.clear();
        pose.visibleMain = resolveMainHand(player);
        if (LrWeapons.loaded()) LrWeaponRender.beginFrame();
        if (!isBlacklisted(pose.visibleMain)) updateMainHand(player, pose.visibleMain, partialTick);
        if (DualThirdPersonRenderer.usesAnimatedOffhand(player) && !isBlacklisted(player.getOffhandItem())) {
            OffhandDisplayManager.updateThirdPersonAnimation(player.getOffhandItem(), partialTick, true);
        }
        prune(pose);
    }

    private static void prune(EntityPose pose) {
        pose.guns.keySet().retainAll(pose.samples.keySet());
        PoseSample main = pose.samples.get(InteractionHand.MAIN_HAND);
        if (main != null && LrWeapons.canTrack(main.stack())) pose.guns.remove(InteractionHand.MAIN_HAND);
        pose.profiles.keySet().retainAll(pose.samples.keySet());
        pose.reloadAnchors.keySet().retainAll(pose.guns.keySet());
        pose.arms.values().removeIf(arm -> !pose.profiles.containsValue(arm.profile()));
    }

    private static ItemStack resolveMainHand(LocalPlayer player) {
        ItemStack selected = player.getMainHandItem();
        if (isBlacklisted(selected)) return selected;
        if (OffhandDisplayManager.shouldSuppressMainHandRender(selected)) return ItemStack.EMPTY;
        var instance = FirstPersonRenderHandler.getActiveAnimationInstance(InteractionHand.MAIN_HAND);
        if (instance != null) {
            ItemStack visible = instance.currentItem();
            if (isBlacklisted(visible)) return selected;
            if (IGun.getIGunOrNull(visible) != null || LrWeapons.canTrack(visible)) return visible;
        }
        // A hotbar selection can precede the client tick that creates its instance.
        if (IGun.getIGunOrNull(selected) != null || LrWeapons.canTrack(selected)) return ItemStack.EMPTY;
        return selected;
    }

    public static ItemStack visibleMainHand(LivingEntity entity, ItemStack selected) {
        if (entity != Minecraft.getInstance().player) return selected;
        EntityPose pose = POSES.get(entity);
        return pose == null ? selected : pose.visibleMain;
    }

    private static ItemStack visibleStack(LivingEntity entity, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? visibleMainHand(entity, entity.getMainHandItem()) : entity.getOffhandItem();
    }

    private static void updateMainHand(LocalPlayer player, ItemStack stack, float partialTick) {
        boolean puttingAway = FirstPersonRenderHandler.shouldLockVanilla(InteractionHand.MAIN_HAND);
        if (LrWeapons.canTrack(stack)) {
            var renderer = LrWeaponRender.renderer(stack);
            BedrockAnimatedModel weapon = LrWeaponRender.sample(renderer, player, stack, partialTick, puttingAway);
            if (weapon != null) {
                try {
                    var machine = renderer.getStateMachine(stack);
                    captureLr(player, InteractionHand.MAIN_HAND, stack, weapon, LrWeaponRender.transform(),
                            machine.getAnimationController(), WeaponGaze.action(machine, false));
                } finally {
                    weapon.cleanAnimationTransform();
                    weapon.cleanCameraAnimationTransform();
                }
            }
            return;
        }
        if (IGun.getIGunOrNull(stack) == null
                || !(IClientItemExtensions.of(stack.getItem()).getCustomRenderer()
                instanceof GunItemRendererWrapper renderer)) {
            return;
        }
        // Recover a reloaded display only after SBM has equipped it. An exited
        // machine still owns the old gun's put_away animation controller.
        if (!puttingAway && renderer.needReInit(stack)) {
            renderer.tryInit(stack, player, partialTick);
        }
        var stateMachine = renderer.getStateMachine(stack);
        BedrockGunModel model = renderer.getModel(stack);
        if (model == null || stateMachine == null || (!puttingAway && !stateMachine.isInitialized())) {
            return;
        }
        model.cleanAnimationTransform();
        model.cleanCameraAnimationTransform();
        stateMachine.processContextIfExist(context -> renderer.updateContext(context, stack, player, partialTick));
        try {
            stateMachine.update();
            capture(player, InteractionHand.MAIN_HAND, stack, model,
                    com.tacz.guns.api.TimelessAPI.getGunDisplay(stack).orElse(null));
        } finally {
            model.cleanCameraAnimationTransform();
        }
    }

    public static YsmHandTarget ysmHandTarget(LivingEntity entity, HumanoidArm arm) {
        if (!eligible(entity) || !isWithinTrackingDistance(entity)) {
            return null;
        }
        // YSM binds the main-hand item to RightHandLocator and the offhand item to LeftHandLocator.
        InteractionHand hand = arm == HumanoidArm.RIGHT ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        PoseSample sample = currentSample(entity, hand);
        Matrix4f palm = sample == null ? null : sample.animatedRightPalm();
        if (sample == null && entity.getItemInHand(hand).isEmpty()) {
            InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            sample = currentSample(entity, other);
            palm = sample == null ? null : sample.animatedLeftPalm();
            if (sample != null && !sample.profile().consumable && sample.grips() != null
                    && sample.grips().supportMotion() < 0.05f) return null;
        }
        if (!valid(palm)) {
            return null;
        }
        boolean offhand = sample.hand() == InteractionHand.OFF_HAND;
        boolean holding = palm == sample.holdingPalm();
        Vector3f focus = holding ? sample.focus() : null;
        HeldPart part = sample.grips() == null ? null : sample.grips().part();
        if (offhand) {
            PoseStack prefix = new PoseStack();
            DualThirdPersonRenderer.applyMinigunPitchCorrection(entity, sample.stack(), prefix);
            palm = new Matrix4f(prefix.last().pose()).mul(palm);
            if (focus != null) focus = prefix.last().pose().transformPosition(focus, new Vector3f());
        }
        return new YsmHandTarget(offhand ? HumanoidArm.LEFT : HumanoidArm.RIGHT, palm, focus,
                part != null && part.rightHand == holding);
    }

    public static boolean tracksAction(LivingEntity player, BedrockGunModel model, boolean right) {
        if (model == null || !eligible(player) || !isWithinTrackingDistance(player)) return false;
        HumanoidArm main = DualThirdPersonRenderer.usesAnimatedOffhand(player) ? HumanoidArm.RIGHT : player.getMainArm();
        InteractionHand hand = (main == HumanoidArm.RIGHT) == right ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        PoseSample sample = currentSample(player, hand);
        if (sample == null && player.getItemInHand(hand).isEmpty()) {
            InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            sample = currentSample(player, other);
            if (sample == null || !valid(sample.animatedLeftPalm())) return false;
        }
        if (sample == null || !valid(sample.animatedRightPalm())) return false;
        return matchesActionModel(sample, player, model);
    }

    private static boolean matchesActionModel(PoseSample sample, LivingEntity player, BedrockGunModel model) {
        if (sample.model() == model) return true;
        // The independent offhand renderer uses a private copy of the display model.
        if (sample.hand() != InteractionHand.OFF_HAND || player != Minecraft.getInstance().player) return false;
        var display = com.tacz.guns.api.TimelessAPI.getGunDisplay(sample.stack()).orElse(null);
        return display != null && display.getGunModel() == model;
    }

    public static boolean hasPose(LivingEntity entity) {
        return eligible(entity) && (currentSample(entity, InteractionHand.MAIN_HAND) != null
                || currentSample(entity, InteractionHand.OFF_HAND) != null);
    }

    public static boolean ownsThirdPersonArmPose(LivingEntity entity) {
        if (!eligible(entity) || !isWithinTrackingDistance(entity)) {
            return false;
        }
        PoseSample main = currentSample(entity, InteractionHand.MAIN_HAND);
        PoseSample off = currentSample(entity, InteractionHand.OFF_HAND);
        return (main != null && valid(main.holdingPalm()))
                || (off != null && valid(off.holdingPalm()));
    }

    public static boolean ownsThirdPersonHeadPose(LivingEntity entity) {
        if (!eligible(entity) || !isWithinTrackingDistance(entity)) {
            return false;
        }
        return ownsHeadPose(currentSample(entity, InteractionHand.MAIN_HAND))
                || ownsHeadPose(currentSample(entity, InteractionHand.OFF_HAND));
    }

    private static boolean ownsHeadPose(PoseSample sample) {
        return sample != null && sample.action() != WeaponGaze.Action.NONE
                && (sample.focus() != null || hasCameraMotion(sample));
    }

    public static boolean hasTrackedPose(LivingEntity entity, ItemStack stack) {
        if (!eligible(entity) || !isWithinTrackingDistance(entity)) {
            return false;
        }
        InteractionHand hand = stack == entity.getOffhandItem() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        PoseSample sample = currentSample(entity, hand);
        return sample != null && sameGun(sample.stack(), stack) && valid(sample.holdingPalm());
    }

    public record YsmHandTarget(HumanoidArm sourceArm, Matrix4f palm, Vector3f focus, boolean carriesPart) {
    }

    public static void followYsmHand(LivingEntity entity, HumanoidArm source, boolean holding,
                                     Matrix4f anchor, Vector3f error) {
        InteractionHand hand = source == HumanoidArm.RIGHT ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        PoseSample sample = currentSample(entity, hand);
        if (sample == null || sample.grips() == null) return;
        HeldPart part = sample.grips().part();
        if (part == null || part.rightHand != holding) return;
        if (hand == InteractionHand.OFF_HAND) {
            PoseStack prefix = new PoseStack();
            DualThirdPersonRenderer.applyMinigunPitchCorrection(entity, sample.stack(), prefix);
            anchor.mul(prefix.last().pose());
        }
        part.follow(anchor, error, true);
    }

    public static boolean tracksHeadAction(LivingEntity player, BedrockGunModel model) {
        if (model == null || !eligible(player) || !isWithinTrackingDistance(player)) return false;
        return matchesHeadAction(currentSample(player, InteractionHand.MAIN_HAND), player, model)
                || matchesHeadAction(currentSample(player, InteractionHand.OFF_HAND), player, model);
    }

    private static boolean matchesHeadAction(PoseSample sample, LivingEntity player, BedrockGunModel model) {
        return sample != null && sample.action() != WeaponGaze.Action.NONE
                && (sample.focus() != null || hasCameraMotion(sample)) && matchesActionModel(sample, player, model);
    }

    public static void beginYsmGaze(LivingEntity entity) {
        EntityPose pose = POSES.get(entity);
        if (pose != null) pose.ysmGaze.begin();
    }

    public static void includeYsmTarget(LivingEntity entity, HumanoidArm side, Vector3f target) {
        InteractionHand hand = side == HumanoidArm.RIGHT ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        PoseSample sample = currentSample(entity, hand);
        if (sample != null) POSES.get(entity).ysmGaze.include(sample.action(), target);
    }

    public static Vector3f ysmHeadRotation(LivingEntity entity, float pitch, float yaw) {
        EntityPose pose = POSES.get(entity);
        if (pose == null || !isWithinTrackingDistance(entity)) return null;
        return headRotation(entity, pose.ysmGaze, 0f, 0f, 0f, -pitch, -yaw).mul(-1f, -1f, 1f);
    }

    private static Vector3f headRotation(LivingEntity entity, WeaponGaze gaze, float x, float y, float z,
                                         float pitch, float yaw) {
        PoseSample main = currentSample(entity, InteractionHand.MAIN_HAND);
        PoseSample off = currentSample(entity, InteractionHand.OFF_HAND);
        if (main == null && off == null) return new Vector3f();
        PoseSample camera = selectCamera(entity, main, off, true);
        Vector3f angles = new Vector3f();
        if (camera != null) {
            angles = rotationAngles(cameraRotation(camera, entity).normalize());
            // Preserve the timing of camera keys. Boost small movements, easing into the head's range of motion.
            angles.set(headAngle(angles.x), headAngle(angles.y), headAngle(angles.z));
        }
        long timestamp = (main != null ? main : off).timestampNanos();
        gaze.addRotation(angles, timestamp, x, y, z, pitch, yaw);
        angles.x = Mth.clamp(angles.x, -1.05f, 1.05f);
        angles.y = Mth.clamp(angles.y, -1.1f, 1.1f);
        return angles;
    }

    private static float headAngle(float value) {
        return 0.82f * (float) Math.tanh(value * 2.0f / 0.82f);
    }

    public static void clearWorld() {
        POSES.clear();
        HELD_ITEM_BASELINES.clear();
        WeaponPoseSync.clear();
        if (LrWeapons.loaded()) LrWeaponRender.clearWorld();
    }

    static boolean preferOffhandCamera() {
        return DualWieldClient.getThirdPersonFlashHand() == DualRenderContext.HandPhase.OFFHAND
                && DualWieldClient.isThirdPersonFlashHandFresh(350L);
    }

    public static void beginHumanoidPose(ModelPart rightArm, ModelPart leftArm) {
        restoreArm(rightArm);
        restoreArm(leftArm);
    }

    public static ThirdPersonPlayerAnimatorTransforms.Pose playerAnimation(LivingEntity entity, HumanoidArm side) {
        EntityPose pose = POSES.get(entity);
        if (pose == null || pose.samples.isEmpty()) return ThirdPersonPlayerAnimatorTransforms.capture(entity, side);
        return pose.playerAnimations.computeIfAbsent(side, arm -> ThirdPersonPlayerAnimatorTransforms.capture(entity, arm));
    }

    public static boolean applyHumanoidPose(LivingEntity entity, HumanoidModel<?> model, boolean slimArms,
                                             float limbSwing, float limbSwingAmount) {
        if (!eligible(entity) || !isWithinTrackingDistance(entity)) return false;
        PoseSample main = currentSample(entity, InteractionHand.MAIN_HAND);
        PoseSample off = currentSample(entity, InteractionHand.OFF_HAND);
        if (main == null && off == null) {
            return false;
        }
        boolean dual = DualWieldEligibility.isDualWielding(entity);
        ModelPart rightArm = model.rightArm;
        ModelPart leftArm = model.leftArm;
        ModelPart head = model.head;
        EntityPose pose = POSES.get(entity);
        pose.gaze.begin();
        float swing = Mth.cos(limbSwing * 0.6662f) * limbSwingAmount;
        boolean customItemLayer = DualThirdPersonRenderer.usesAnimatedOffhand(entity);
        boolean nativeHeldItem = !dual;
        HumanoidArm mainArm = customItemLayer ? HumanoidArm.RIGHT : entity.getMainArm();
        HumanoidArm offArm = mainArm.getOpposite();
        ThirdPersonPlayerAnimatorTransforms.Pose mainPlayerAnimation =
                playerAnimation(entity, mainArm);
        ThirdPersonPlayerAnimatorTransforms.Pose offPlayerAnimation =
                playerAnimation(entity, offArm);
        if (main != null && LrWeapons.canTrack(main.stack()) && valid(main.holdingPalm()) && head != null) {
            applyLrPose(entity, main, mainArm, model, slimArms, swing,
                    mainPlayerAnimation.bendMatrix(), offPlayerAnimation.bendMatrix());
        } else {
            Matrix4f mainAnchor = itemAnchor(model, entity, main, mainArm, customItemLayer,
                    nativeHeldItem, mainPlayerAnimation);
            Matrix4f offAnchor = itemAnchor(model, entity, off, offArm, customItemLayer,
                    nativeHeldItem, offPlayerAnimation);
            Arm holding = new Arm(mainArm, mainArm == HumanoidArm.RIGHT ? rightArm : leftArm,
                    mainPlayerAnimation.bendMatrix(), slimArms, pose);
            Arm other = new Arm(offArm, offArm == HumanoidArm.RIGHT ? rightArm : leftArm,
                    offPlayerAnimation.bendMatrix(), slimArms, pose);
            if (main != null) {
                applyHeldPose(entity, main, mainAnchor, head, holding, other, !dual && entity.getOffhandItem().isEmpty(), swing);
            }
            if (off != null && (dual || main == null)) {
                applyHeldPose(entity, off, offAnchor, head, other, holding, !dual && entity.getMainHandItem().isEmpty(), swing);
            }
        }
        if (head != null) {
            Vector3f angles = headRotation(entity, pose.gaze, head.x / 16f, (head.y - 4f) / 16f,
                    head.z / 16f, head.xRot, head.yRot);
            head.xRot += angles.x;
            head.yRot += angles.y;
            head.zRot += angles.z;
        }
        return true;
    }

    public static boolean applyCameraAnimation(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.getCameraType().isFirstPerson()
                || !minecraft.options.bobView().get() || !Config.THIRD_PERSON_ANIMATION_TRACKING.get()) {
            return false;
        }
        PoseSample sample = cameraSample(player);
        if (sample == null || sample.cameraRotation() == null) {
            return false;
        }
        Vector3f angles = rotationAngles(cameraRotation(sample, player));
        event.setYaw(event.getYaw() + (float) Math.toDegrees(angles.y));
        event.setPitch(event.getPitch() + (float) Math.toDegrees(angles.x));
        event.setRoll(event.getRoll() + (float) Math.toDegrees(angles.z));
        return true;
    }

    static void beginRemote(AbstractClientPlayer player, boolean offhandCamera) {
        EntityPose pose = POSES.computeIfAbsent(player, ignored -> new EntityPose());
        pose.samples.clear();
        pose.playerAnimations.clear();
        pose.offhandCamera = offhandCamera;
        if (LrWeapons.loaded()) LrWeaponRender.beginRemote(player);
    }

    static void finishRemote(AbstractClientPlayer player) {
        EntityPose pose = POSES.get(player);
        PoseSample main = pose.samples.get(InteractionHand.MAIN_HAND);
        if (LrWeapons.loaded() && (main == null || !LrWeapons.canTrack(main.stack()))) {
            LrWeaponRender.removeRemote(player);
        }
        if (pose.samples.isEmpty()) POSES.remove(player);
        else prune(pose);
    }

    static void captureRemote(AbstractClientPlayer player, InteractionHand hand, ItemStack stack,
                              BedrockAnimatedModel model, GunDisplayInstance display, ShellReloadPose reload,
                              float run, float mounted, WeaponGaze.Action action) {
        com.ssscript.taczfixes.client.util.camo.ReactiveFinish.action(player, hand, stack,
                action == WeaponGaze.Action.RELOAD, action == WeaponGaze.Action.INSPECT, true);
        if (display != null && model instanceof BedrockGunModel gun) {
            captureGun(player, hand, stack, gun, display, reload, mounted, action);
        } else if (LrWeapons.canTrack(stack)) {
            Matrix4f transform = LrWeaponRender.sampleRemote(player, stack, model, run);
            var renderer = LrWeaponRender.renderer(stack);
            var machine = renderer == null ? null : renderer.getStateMachine(stack);
            captureLr(player, hand, stack, model, transform,
                    machine == null ? null : machine.getAnimationController(), action);
        }
    }

    private static void captureLr(AbstractClientPlayer player, InteractionHand hand, ItemStack stack,
                                  BedrockAnimatedModel model, Matrix4f transform, AnimationController controller,
                                  WeaponGaze.Action action) {
        float offset = handOffset(player);
        EntityPose pose = POSES.computeIfAbsent(player, ignored -> new EntityPose());
        GunGripProfile profile = gripProfile(pose, hand, model, controller, offset, LrWeapons.isConsumable(stack));
        capturePose(player, hand, stack, model, transform, ShellReloadPose.NONE, profile, offset, 0f, action, null, false);
    }

    private static GunGripProfile gripProfile(EntityPose pose, InteractionHand hand, BedrockAnimatedModel model,
                                              AnimationController controller, float offset, boolean consumable) {
        TrackingRig paths = TrackingRig.of(model);
        GunGripProfile profile = pose.profiles.get(hand);
        if (profile == null || !profile.matches(controller, offset, paths, consumable)) {
            profile = new GunGripProfile(controller, offset, paths, model, consumable);
            pose.profiles.put(hand, profile);
            pose.reloadAnchors.remove(hand);
        }
        return profile;
    }

    static void capture(LocalPlayer player, InteractionHand hand, ItemStack stack, BedrockGunModel model,
                        GunDisplayInstance display) {
        try {
            var machine = display == null ? null : display.getAnimationStateMachine();
            captureGun(player, hand, stack, model, display, null, -1f,
                    WeaponGaze.action(machine, ShellReloadPose.reloading(hand)));
        } finally {
            model.cleanAnimationTransform();
        }
    }

    private static void captureGun(AbstractClientPlayer player, InteractionHand hand, ItemStack stack,
                                   BedrockGunModel model, GunDisplayInstance display,
                                   ShellReloadPose remoteReload, float remoteGrip, WeaponGaze.Action action) {
        TransformScale transformScale = display == null || display.getTransform() == null
                ? null : display.getTransform().getScale();
        var machine = display == null ? null : display.getAnimationStateMachine();
        var controller = machine == null ? null : machine.getAnimationController();
        // These events belong to the first-person particle renderer. Do not
        // replay an entire third-person session on the next camera switch.
        if (remoteReload == null && controller != null) controller.consumePendingParticles();
        EntityPose pose = POSES.computeIfAbsent(player, ignored -> new EntityPose());
        AnimatedModelPose gun = pose.guns.get(hand);
        if (gun == null || !gun.matches(model)) {
            gun = new AnimatedModelPose(model);
            pose.guns.put(hand, gun);
            pose.profiles.remove(hand);
        }
        float offset = handOffset(player);
        GunGripProfile profile = gripProfile(pose, hand, model, controller, offset, LrWeapons.isConsumable(stack));
        ShellReloadPose reload = remoteReload == null ? profile.reload(model) : remoteReload;
        if (reload.weight() <= 0f) pose.reloadAnchors.remove(hand);
        // Shell reloads can replace the root rotation. Mirror the final pose once for both gun and wrists.
        if (hand == InteractionHand.OFF_HAND) {
            DualInspectAnimationFilter.applyOffhandMirror(model, remoteReload == null ? null : action);
        }
        gun.captureAnimatedBones();
        Matrix4f base = transformScale == null ? null : gunTransform(model, transformScale, remoteReload == null);
        boolean defaultHold = base != null && display != null && !PlayerAnimatorCompat.isInstalled()
                && ThirdPersonManager.getAnimation(display.getThirdPersonAnimation()) == ThirdPersonManager.getAnimation("default");
        boolean playerAnimator3rd = display != null
                && PlayerAnimatorCompat.hasPlayerAnimator3rd(player, display);
        capturePose(player, hand, stack, model, base, reload, profile, offset, remoteGrip, action,
                defaultHold ? profile.idleTrigger(base) : null, playerAnimator3rd);
    }

    private static float handOffset(AbstractClientPlayer player) {
        boolean slim = player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        return slim ? 0.34375F : 0.375F;
    }

    private static void capturePose(AbstractClientPlayer player, InteractionHand hand, ItemStack stack,
                                    BedrockAnimatedModel model, Matrix4f base, ShellReloadPose reload,
                                    GunGripProfile profile, float handOffset, float remoteGrip, WeaponGaze.Action action,
                                    Vector3f idleTrigger, boolean playerAnimator3rd) {
        long now = GunTime.nowNanos();
        GunGripProfile.Grips grips = null;
        Matrix4f animatedRightPalm = null;
        Matrix4f animatedLeftPalm = null;
        Vector3f focus = null;
        float foregrip = 0f;
        if (base != null) {
            TrackingRig paths = TrackingRig.of(model);
            InteractionHand otherHand = hand == InteractionHand.MAIN_HAND
                    ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            boolean dual = DualWieldEligibility.isDualWielding(player);
            boolean support = player.getItemInHand(otherHand).isEmpty() && !dual;
            float mounted = 0f;
            Matrix4f body = paths.bodyPath() == null ? null : nodeMatrix(base, paths.bodyPath());
            animatedRightPalm = palmMatrix(base, paths.rightHandPath(), -handOffset);
            Matrix4f muzzle = body == null || paths.muzzle() == null || !support && action == WeaponGaze.Action.NONE ? null
                    : appendBone(new Matrix4f(body), paths.muzzle());
            if (support || profile.leftCarriesItem) {
                animatedLeftPalm = palmMatrix(base, paths.leftHandPath(), handOffset);
                if (model instanceof BedrockGunModel gunModel && paths.separateWeapon() == null) {
                    GripHandLocator.GripTarget grip = remoteGrip >= 0f ? profile.remoteGrip.resolve(gunModel, stack)
                            : GripHandLocator.resolveGunLocalGripFrame(gunModel, stack);
                    Matrix4f mountedPalm = grip == null ? null : new Matrix4f(base).mul(grip.pose());
                    foregrip = foregripWeight(muzzle, animatedRightPalm, animatedLeftPalm);
                    if (valid(mountedPalm) && valid(animatedLeftPalm)) {
                        // The support hand can finish its return before the reload state ends.
                        float weight = remoteGrip >= 0f ? remoteGrip : grip.trackingWeight(gunModel, stack, HumanoidArm.LEFT);
                        animatedLeftPalm = blendSupportPalm(animatedLeftPalm, mountedPalm, weight, grip.automatic());
                        mounted = weight;
                        foregrip = Mth.lerp(weight, foregrip, 1f);
                    } else if (valid(mountedPalm) && !grip.automatic()) {
                        animatedLeftPalm = mountedPalm;
                        mounted = 1f;
                        foregrip = 1f;
                    }
                }
            }
            grips = profile.sample(base, body, animatedRightPalm, animatedLeftPalm, foregrip, mounted, reload, action, now, dual);
            if (action != WeaponGaze.Action.NONE && profile.leftCarriesItem && valid(animatedLeftPalm)) {
                focus = animatedLeftPalm.getTranslation(new Vector3f());
            } else if (action != WeaponGaze.Action.NONE && valid(animatedRightPalm)) {
                // Aim slightly ahead of the trigger, even when the loading hand leaves the weapon.
                focus = grips != null && grips.trigger() != null ? new Vector3f(grips.trigger())
                        : animatedRightPalm.getTranslation(new Vector3f());
                if (valid(muzzle)) {
                    Vector3f barrel = muzzle.getTranslation(new Vector3f()).sub(focus);
                    float fraction = action == WeaponGaze.Action.INSPECT ? 0.36f : 0.17f;
                    focus.fma(Math.min(fraction, 0.28f / Math.max(0.01f, barrel.length())), barrel);
                }
            }
        }
        Quaternionf camera = new Quaternionf(model.getCameraAnimationObject().rotationQuaternion);
        PoseSample sample = new PoseSample(stack, hand, model, animatedRightPalm,
                animatedLeftPalm, foregrip, reload, grips, profile, idleTrigger, action, focus,
                finite(camera) ? camera : null, playerAnimator3rd, now);
        POSES.computeIfAbsent(player, ignored -> new EntityPose()).samples.put(hand, sample);
    }

    private static Matrix4f blendSupportPalm(Matrix4f palm, Matrix4f mount, float weight, boolean automatic) {
        if (weight <= 0f) return palm;
        if (!automatic && weight >= 1f) return mount;
        Vector3f wrist = palm.getTranslation(new Vector3f()).lerp(mount.getTranslation(new Vector3f()), weight);
        // Only an authored locator supplies a hand orientation for YSM.
        if (!automatic) {
            Quaternionf rotation = palm.getUnnormalizedRotation(new Quaternionf());
            rotation.slerp(mount.getUnnormalizedRotation(new Quaternionf()), weight);
            if (finite(rotation)) {
                Vector3f scale = palm.getScale(new Vector3f());
                palm.rotation(rotation).scale(scale);
            }
        }
        return palm.setTranslation(wrist);
    }

    private static Matrix4f gunTransform(BedrockGunModel model, TransformScale scale, boolean local) {
        PoseStack pose = new PoseStack();
        pose.translate(-0.5, -0.5, -0.5);
        GunItemTransforms.apply(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, scale, model, pose);
        if (local) DualInspectAnimationFilter.applyThirdPersonGripTether(model, pose,
                ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);
        return pose.last().pose();
    }

    static Matrix4f nodeMatrix(Matrix4f base, BedrockPart[] path) {
        Matrix4f matrix = new Matrix4f(base);
        for (BedrockPart part : path) appendBone(matrix, part);
        return matrix;
    }

    static Matrix4f appendBone(Matrix4f matrix, BedrockPart part) {
        matrix.translate(part.offsetX + part.x / 16f, part.offsetY + part.y / 16f, part.offsetZ + part.z / 16f);
        if (part.zRot != 0f || part.yRot != 0f || part.xRot != 0f) matrix.rotateZYX(part.zRot, part.yRot, part.xRot);
        return matrix.rotate(part.additionalQuaternion).scale(part.xScale, part.yScale, part.zScale);
    }

    private static Matrix4f palmMatrix(Matrix4f base, BedrockPart[] path, float xOffset) {
        if (path == null) return null;
        Matrix4f palm = nodeMatrix(base, path)
                .rotateZ(Mth.PI).translate(xOffset, 0.625F, 0.0F);
        return valid(palm) ? palm : null;
    }

    // Test the animated hand against the weapon itself. A long fore-end can place
    // the hand well beyond the player's reach even in a perfectly normal idle pose.
    private static float foregripWeight(Matrix4f muzzle, Matrix4f palm, Matrix4f support) {
        if (palm == null || support == null) return 0f;
        Vector3f grip = palm.getTranslation(new Vector3f());
        Vector3f delta = support.getTranslation(new Vector3f()).sub(grip);
        Vector3f barrel = muzzle == null ? new Vector3f(0f, 0f, -1f)
                : muzzle.getTranslation(new Vector3f()).sub(grip);
        float length = barrel.length();
        if (!Float.isFinite(length) || length < 1.0E-4f) return 0f;
        barrel.div(length);
        float along = delta.dot(barrel);
        float separation = delta.fma(-Mth.clamp(along, 0f, length), barrel).length();
        return fade(along, 0.02f, 0.14f) * (1f - fade(separation, 0.23f, 0.42f));
    }

    private static PoseSample currentSample(LivingEntity entity, InteractionHand hand) {
        PoseSample sample = freshSample(POSES.get(entity), hand);
        return sample != null && sameGun(sample.stack(), visibleStack(entity, hand)) ? sample : null;
    }

    private static PoseSample cameraSample(LivingEntity entity) {
        if (!eligible(entity)) {
            return null;
        }
        EntityPose pose = POSES.get(entity);
        if (pose == null) {
            return null;
        }
        return selectCamera(entity, currentSample(entity, InteractionHand.MAIN_HAND),
                currentSample(entity, InteractionHand.OFF_HAND), false);
    }

    private static PoseSample selectCamera(LivingEntity entity, PoseSample main, PoseSample off, boolean forHead) {
        if (!hasCameraMotion(main)) return hasCameraMotion(off) ? off : null;
        if (!hasCameraMotion(off)) return main;
        if (forHead && main.action() != off.action()) {
            if (off.action() == WeaponGaze.Action.INSPECT || main.action() == WeaponGaze.Action.NONE) return off;
            return main;
        }
        boolean preferOffhand = entity == Minecraft.getInstance().player ? preferOffhandCamera() : POSES.get(entity).offhandCamera;
        return preferOffhand ? off : main;
    }

    private static boolean hasCameraMotion(PoseSample sample) {
        if (sample == null || sample.cameraRotation() == null) return false;
        Quaternionf rotation = sample.cameraRotation();
        float axisLengthSquared = rotation.x() * rotation.x() + rotation.y() * rotation.y()
                + rotation.z() * rotation.z();
        return axisLengthSquared > 1.0E-10F && Float.isFinite(rotation.lengthSquared());
    }

    private static PoseSample freshSample(EntityPose pose, InteractionHand hand) {
        if (pose == null) {
            return null;
        }
        PoseSample sample = pose.samples.get(hand);
        if (sample == null) return null;
        if (Minecraft.getInstance().isPaused()) return isBlacklisted(sample.stack()) ? null : sample;
        long age = GunTime.nowNanos() - sample.timestampNanos();
        return age >= 0L && age <= POSE_MAX_AGE_NANOS ? sample : null;
    }

    private static float aimingProgress(PoseSample sample, LivingEntity entity) {
        if (entity instanceof LocalPlayer player) {
            return sample.hand() == InteractionHand.OFF_HAND ? DualFocusAimState.getEntityProgress(player)
                    : com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(player)
                    .getClientAimingProgress(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        }
        return com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(entity).getSynAimingProgress();
    }

    private static Quaternionf cameraRotation(PoseSample sample, LivingEntity entity) {
        Quaternionf result = new Quaternionf(sample.cameraRotation());
        if (sample.hand() == InteractionHand.OFF_HAND) {
            result.set(result.x(), -result.y(), -result.z(), result.w());
        }
        IGun gun = IGun.getIGunOrNull(sample.stack());
        if (gun != null) {
            float aim = aimingProgress(sample, entity);
            float zoom = gun.getAimingZoom(sample.stack());
            if (Float.isFinite(zoom) && zoom > 0.0F) {
                aim = Mth.clamp(aim, 0.0F, 1.0F);
                result = new Quaternionf().slerp(result, 1.0F - aim + aim / Mth.sqrt(zoom));
            }
        }
        return finite(result) ? result : new Quaternionf();
    }

    private static Matrix4f itemAnchor(ArmedModel model, LivingEntity entity, PoseSample sample,
                                       HumanoidArm heldArm, boolean customItemLayer, boolean nativeHeldItem,
                                       ThirdPersonPlayerAnimatorTransforms.Pose playerAnimation) {
        if (sample == null || (!customItemLayer && heldArm == HumanoidArm.LEFT && !LrWeapons.canTrack(sample.stack()))) {
            return null;
        }
        PoseStack pose = new PoseStack();
        model.translateToHand(heldArm, pose);
        if (nativeHeldItem) {
            ThirdPersonPlayerAnimatorTransforms.applyArmBend(playerAnimation, pose);
        }
        DualThirdPersonRenderer.applyItemInHandTransform(pose, heldArm);
        if (nativeHeldItem) {
            ThirdPersonPlayerAnimatorTransforms.applyHeldItem(playerAnimation, pose);
        }
        if (customItemLayer) {
            DualThirdPersonRenderer.applyMinigunPitchCorrection(entity, sample.stack(), pose);
        }
        return new Matrix4f(pose.last().pose());
    }

    // The player animation layer can also rotate the item. Keep one pre-IK
    // orientation relative to the player's look across all shells of a reload.
    // The authored gun motion is applied downstream of this transform.
    private static Quaternionf reloadAnchorCorrection(PoseSample sample, Matrix4f anchor, ModelPart head, Arm holding) {
        float weight = sample.reload().weight();
        if (weight <= 0f || head == null) return null;
        Quaternionf current = orthogonalRotation(anchor);
        if (current == null) return null;
        Quaternionf look = new Quaternionf().rotationY(head.yRot).rotateX(head.xRot);
        Quaternionf relative = holding.pose.reloadAnchors.get(sample.hand());
        if (relative == null) {
            holding.pose.reloadAnchors.put(sample.hand(), look.conjugate().mul(current));
            return null;
        }
        Quaternionf delta = look.mul(relative).mul(current.conjugate()).normalize();
        if (!finite(delta)) return null;
        Quaternionf correction = new Quaternionf().slerp(delta, weight);
        anchor.rotateLocal(correction);
        return correction;
    }

    private static void applyHeldPose(LivingEntity entity, PoseSample sample, Matrix4f anchor, ModelPart head,
                                      Arm holding, Arm other, boolean support, float swing) {
        if (!valid(anchor) || !holding.usable()) return;
        if (!valid(sample.animatedRightPalm())) return;
        GunGripProfile.Grips grips = sample.grips();
        if (grips == null) return;
        Vector3f holdAngles = null;
        Quaternionf correction;
        if (sample.idleTrigger() != null && head != null) {
            holdAngles = armAngles(holding.part);
            // TaCZ angles the arm inward to bring the hand across the chest. The barrel
            // follows the look direction, while only the wrist needs that inward angle.
            float aim = Mth.clamp(aimingProgress(sample, entity), 0f, 1f);
            float drop = sample.hand() == InteractionHand.OFF_HAND ? DualFocusAimState.getEntityProgress(entity) : 0f;
            Quaternionf original = new Quaternionf().rotationZYX(holdAngles.z, holdAngles.y, holdAngles.x);
            Quaternionf aligned = new Quaternionf().rotationY(head.yRot).rotateX(head.xRot - Mth.HALF_PI);
            if (drop > 0f) aligned.slerp(original, drop);
            correction = aligned.mul(original.conjugate()).normalize();
            anchor.rotateLocal(correction);
            float inward = grips.triggerMotion() == null ? 0.5f : 0.3f;
            float yaw = head.yRot + (holding.side == HumanoidArm.RIGHT ? -inward : inward);
            float pitch = Mth.clamp(head.xRot - Mth.lerp(aim, 1.15f, 1.52f), -1.95f, -0.65f);
            yaw = Mth.wrapDegrees(yaw * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            yaw = Mth.clamp(yaw, -2.25f, 2.25f);
            holdAngles.lerp(new Vector3f(pitch, yaw, 0f), 1f - drop);
        } else {
            correction = reloadAnchorCorrection(sample, anchor, head, holding);
        }
        if (valid(grips.body())) {
            Quaternionf body = orthogonalRotation(new Matrix4f(anchor).mul(grips.body()));
            if (body != null) {
                PoseInertia.Rotation rotation = sample.profile().rotation;
                Quaternionf smooth = rotation.sample(body, sample.timestampNanos(), 0.48f);
                if (rotation.blending()) {
                    Quaternionf delta = new Quaternionf(smooth).mul(body.conjugate()).normalize();
                    anchor.rotateLocal(delta);
                    correction = correction == null ? delta : delta.mul(correction);
                }
            }
        }
        Matrix4f palm = new Matrix4f(anchor).mul(sample.animatedRightPalm());
        if (!valid(palm)) return;
        Matrix4f secondPalm = support && other.usable() && valid(sample.animatedLeftPalm())
                ? new Matrix4f(anchor).mul(sample.animatedLeftPalm()) : null;
        HeldPart part = grips.part();
        if (grips.triggerMotion() != null) {
            // Solve each weapon around its own shoulder before applying the torso constraints
            // for a shared fore-end. Keep Player Animator's independent shoulder positions.
            if (holdAngles == null) holdAngles = armAngles(holding.part);
            Quaternionf base = new Quaternionf().rotationZYX(holdAngles.z, holdAngles.y, holdAngles.x);
            Vector3f shift = holding.trackWeapon(base, anchor, palm, grips.triggerMotion(), sample, correction);
            if (shift == null) return;
            if (sample.focus() != null) {
                holding.pose.gaze.include(sample.action(), anchor.transformPosition(sample.focus(), new Vector3f()).add(shift));
            }
            if (part != null && part.weapon() && valid(secondPalm)) {
                Quaternionf mirrored = new Quaternionf().rotationZYX(-holdAngles.z, 2f * head.yRot - holdAngles.y, holdAngles.x);
                // Express the left animation in its own aiming frame. Keep the original palm
                // position for the branch correction, which is measured in model space.
                Quaternionf toLeft = new Quaternionf(mirrored).mul(base.conjugate());
                Vector3f original = secondPalm.getTranslation(new Vector3f());
                secondPalm.rotateLocal(toLeft).setTranslation(original);
                Matrix4f leftAnchor = new Matrix4f(anchor).rotateLocal(toLeft);
                Vector3f secondShift = other.trackWeapon(mirrored, leftAnchor, secondPalm, grips.separateMotion(), sample, null);
                // The separate branch already inherits the translation applied to the whole model.
                if (secondShift != null) part.follow(anchor, secondShift.sub(shift), false);
            }
            return;
        }
        // Work in the torso frame even when the player's head turns independently.
        Vector3f outward = new Vector3f(holding.shoulder).sub(other.shoulder);
        outward.y = 0f;
        float sign = holding.side == HumanoidArm.RIGHT ? -1f : 1f;
        if (outward.lengthSquared() < 1.0E-8f) outward.set(sign, 0f, 0f);
        outward.normalize();
        Vector3f forward = new Vector3f(outward.z * sign, 0f, -outward.x * sign);
        Vector3f wrist = palm.getTranslation(new Vector3f());
        Vector3f pivot = grips.trigger() == null ? new Vector3f(wrist)
                : anchor.transformPosition(grips.trigger(), new Vector3f()).lerp(wrist, grips.right());
        Vector3f second = valid(secondPalm) ? secondPalm.getTranslation(new Vector3f()) : null;
        Vector3f outside = new Vector3f(outward).negate();
        float contact = grips.left();
        // Rebase both animated palms by the same amount. Keep the original pivot for
        // the final item translation so the rendered grip and the wrist coincide.
        Vector3f rebase = null;
        if (holdAngles != null) {
            rebase = new Quaternionf().rotationZYX(holdAngles.z, holdAngles.y, holdAngles.x)
                    .transform(new Vector3f(holding.wrist)).add(holding.shoulder)
                    .sub(anchor.transformPosition(sample.idleTrigger(), new Vector3f()));
        }
        Vector3f desired = rebase == null ? pivot : new Vector3f(pivot).add(rebase);
        Vector3f target = reachableGrip(desired, holding, outward, forward, false);
        if (second != null && contact > 0f) {
            float followLeft = contact * (1f - grips.right());
            if (followLeft > 0f) {
                Vector3f desiredLeft = rebase == null ? second : new Vector3f(second).add(rebase);
                Vector3f leftTarget = reachableGrip(desiredLeft, other, outside, forward, true);
                target.lerp(leftTarget.sub(second).add(pivot), followLeft);
            }
            float both = contact * grips.right();
            if (both > 0f) {
                fitGun(target, pivot, second, holding, other, both, sample.foregrip());
                Vector3f reachable = reachableGrip(target, holding, outward, forward, false);
                target.lerp(reachable, grips.right());
            }
        }
        // Resolve the gun first. Neither a released hand nor an arm's previous rotation can drag it.
        if (!finite(target)) return;
        Vector3f position = sample.profile().position.sample(target, sample.timestampNanos());
        Vector3f shift = new Vector3f(position).sub(pivot);
        if (!finite(shift)) return;
        Vector3f aim = new Vector3f(wrist).add(shift).sub(holding.shoulder);
        if (aim.lengthSquared() < 1e-8f) aim.set(forward);
        constrainArm(aim, outward, forward, false);
        Quaternionf mainRotation = holding.solve(aim, forward, palm, 1f, sample, false);
        if (mainRotation == null) return;
        setTrackedArm(holding.part, mainRotation, shift, null, correction);
        if (part != null && part.rightHand) {
            part.follow(anchor, holding.wristError(mainRotation, wrist, shift), false);
        }
        if (sample.focus() != null) {
            Vector3f focus = anchor.transformPosition(sample.focus(), new Vector3f()).add(shift);
            holding.pose.gaze.include(sample.action(), focus);
        }
        if (!support || !other.usable()) return;

        float pitch = (other.side == HumanoidArm.LEFT ? swing : -swing) - 0.1f;
        Vector3f rest = new Vector3f(0f, Mth.cos(pitch), 0f).fma(-Mth.sin(pitch), forward).fma(0.13f, outside).normalize();
        if (second == null || grips.supportMotion() <= 0f) {
            Quaternionf free = other.solve(rest, forward, null, 0f, sample, true);
            if (free != null) setTrackedArm(other.part, free, null, null, null);
            return;
        }
        Vector3f offset = new Vector3f(second).add(shift).sub(other.shoulder);
        float length = offset.length() / other.reach;
        float weight = fade(length, 0.12f, 0.45f) * (1f - fade(length, 1.23f, 1.65f));
        weight *= fade(offset.dot(forward) / other.reach, -0.25f, 0.1f);
        weight *= 1f - fade(offset.dot(outside) / other.reach, 0.45f, 0.85f);
        // A free hand can still operate a bolt or insert a shell inside its reach.
        float reloadMotion = sample.action() == WeaponGaze.Action.RELOAD ? sample.reload().weight() : 0f;
        weight = Math.max(weight, reloadMotion);
        weight = Mth.lerp(contact, weight, 1f) * grips.supportMotion();
        if (part != null && !part.rightHand) weight = Math.max(weight, part.weight);
        if (sample.foregrip() > 0f) {
            Vector3f start = new Vector3f(position).sub(other.shoulder);
            slideSupportGrip(start, offset, other.reach, sample.foregrip() * contact);
        }
        if (offset.lengthSquared() > 1e-8f && weight > 0f) {
            rest.lerp(constrainArm(offset, outside, forward, true), weight);
        }
        Quaternionf rotation = other.solve(rest, forward, secondPalm, weight, sample, true);
        if (rotation != null) {
            setTrackedArm(other.part, rotation, null, null, null);
            if (part != null && !part.rightHand) {
                part.follow(anchor, other.wristError(rotation, second, shift), false);
            }
        }
    }

    private static Vector3f reachableGrip(Vector3f point, Arm arm, Vector3f outward, Vector3f forward, boolean support) {
        Vector3f direction = new Vector3f(point).sub(arm.shoulder);
        if (direction.lengthSquared() < 1e-8f) direction.set(forward);
        return constrainArm(direction, outward, forward, support).mul(arm.reach).add(arm.shoulder);
    }

    private static void fitGun(Vector3f target, Vector3f pivot, Vector3f second, Arm holding, Arm other,
                               float weight, float foregrip) {
        // The two wrist spheres must intersect. Project long fore-ends onto their usable segment
        // using the actual shoulder spacing, arm lengths and barrel direction.
        float span = holding.reach + other.reach;
        Vector3f start = new Vector3f(holding.shoulder).sub(other.shoulder);
        Vector3f offset = new Vector3f(second).sub(pivot).add(start);
        if (foregrip > 0f) slideSupportGrip(start, offset, span * 0.9f, foregrip);
        float fit = weight * (1f - fade(offset.length() / span, 0.9f, 1f));
        Vector3f center = new Vector3f(holding.shoulder).sub(offset);
        fitSupportGrip(target, holding.shoulder, holding.reach, center, other.reach, fit);
    }

    private static void slideSupportGrip(Vector3f start, Vector3f offset, float reach, float weight) {
        if (offset.lengthSquared() <= reach * reach) return;
        // Intersect the line between grips with the support arm's reach sphere.
        // When the whole segment is out of reach, aim at its closest usable point.
        Vector3f axis = new Vector3f(offset).sub(start);
        float length = axis.length();
        if (length < 1.0E-5f) return;
        axis.div(length);
        float closest = -start.dot(axis);
        float discriminant = closest * closest + reach * reach - start.lengthSquared();
        float contact = closest + Mth.sqrt(Math.max(0f, discriminant));
        float distance = Mth.clamp(contact, Math.min(length, 0.14f), length);
        offset.fma((distance - length) * weight, axis);
    }

    static float fade(float value, float start, float end) {
        float t = Mth.clamp((value - start) / (end - start), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static Vector3f constrainArm(Vector3f direction, Vector3f outward, Vector3f forward, boolean support) {
        direction.normalize();
        float lateral = direction.dot(outward);
        float ahead = direction.dot(forward);
        // A cross-body strike must clear the chest. Allow wider arcs for the weapon arm.
        float rearLimit = support ? 0.04f : Mth.lerp(fade(-ahead, 0.25f, 0.9f), -0.18f, 0.3f);
        float chestClearance = (-lateral - 0.1f) * 0.9f;
        float outsideLimit = lateral * (support ? 1.15f : 0.43f) - 0.2f * Math.abs(direction.y);
        float minForward = Math.max(rearLimit, Math.max(chestClearance, outsideLimit));
        return direction.fma(Math.max(0f, minForward - ahead), forward).normalize();
    }

    private static void applyLrPose(LivingEntity entity, PoseSample sample, HumanoidArm arm, HumanoidModel<?> model,
                                     boolean slim, float swing,
                                     Matrix4f mainBend, Matrix4f supportBend) {
        // A model's authored left hand normally maps to the player's off arm.
        // With that arm occupied, mirror the whole pose onto the main arm instead.
        boolean left = sample.usesLeftPalm();
        boolean offArmFree = entity.getOffhandItem().isEmpty();
        HumanoidArm viewArm = left && !offArmFree ? arm.getOpposite() : arm;
        Matrix4f anchor = LrWeaponRender.armAnchor(entity, model.head, viewArm);
        if (left && offArmFree) {
            arm = arm.getOpposite();
            Matrix4f swap = mainBend;
            mainBend = supportBend;
            supportBend = swap;
        }
        if (!valid(anchor)) return;
        ModelPart holding = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        ModelPart supporting = arm == HumanoidArm.RIGHT ? model.leftArm : model.rightArm;
        float run = LrWeaponRender.runWeight(entity);
        ModelPart body = model.body;
        Quaternionf torso = new Quaternionf().rotationZYX(body.zRot, body.yRot, body.xRot);
        Vector3f shoulder = lrShoulder(holding, arm, body, torso, run);
        float reach = wristOffset(holding, arm, slim, mainBend).length();
        Vector3f grip = anchor.transformPosition(sample.holdingPalm().getTranslation(new Vector3f()));
        Vector3f target = new Vector3f(grip).sub(shoulder);
        if (!finite(target) || target.lengthSquared() < 1.0E-8f) return;
        target.normalize(reach).add(shoulder);
        Matrix4f support = left ? sample.animatedRightPalm() : sample.animatedLeftPalm();
        Vector3f otherShoulder = null;
        float freeSwing = 0f;
        if (offArmFree) {
            otherShoulder = lrShoulder(supporting, arm.getOpposite(), body, torso, run);
            float motion = 0f;
            if (valid(support)) {
                if (sample.profile().consumable) motion = 1f;
                else if (sample.grips() != null) motion = sample.grips().supportMotion();
            }
            freeSwing = 1f;
            if (motion > 0f) {
                Vector3f spacing = anchor.transformPosition(support.getTranslation(new Vector3f())).sub(grip);
                float otherReach = wristOffset(supporting, arm.getOpposite(), slim, supportBend).length();
                float gripWeight = Mth.clamp((0.5f - spacing.length()) / 0.15f, 0f, 1f);
                fitSupportGrip(target, shoulder, reach, new Vector3f(otherShoulder).sub(spacing), otherReach, gripWeight * motion);
                freeSwing = 1f - motion * (1f - (1f - gripWeight) * run);
            }
        }
        if (sample.focus() != null) POSES.get(entity).gaze.include(sample.action(), target);
        anchor.translateLocal(target.sub(grip));
        if (!valid(anchor)) return;
        aimArmAtPalm(holding, arm, slim, anchor, sample.holdingPalm(), mainBend, shoulder, null, 0f);
        if (otherShoulder != null) {
            // A released hand follows the stride, including its roll, independently of the bat.
            float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
            Quaternionf stride = torso.rotateZ(-side * 0.12f).rotateX(side * swing * 0.75f - 0.18f);
            aimArmAtPalm(supporting, arm.getOpposite(), slim, anchor, support, supportBend,
                    otherShoulder, stride, freeSwing);
        }
        LrWeaponRender.bindWeapon(entity, anchor);
    }

    private static Vector3f lrShoulder(ModelPart part, HumanoidArm side, ModelPart body, Quaternionf torso, float run) {
        Vector3f shoulder = shoulderPosition(part);
        if (run <= 0f) return shoulder;
        // LR's third-person run keys translate the pivot to compensate for their own
        // arm rotation. With first-person rotations the pivot belongs on the torso.
        Vector3f joint = new Vector3f(side == HumanoidArm.RIGHT ? -5f : 5f, 2f, 0f);
        torso.transform(joint).add(body.x, body.y, body.z).div(16f);
        return shoulder.lerp(joint, run);
    }

    // For a two-handed grip the main wrist must lie on both arms' reach spheres,
    // with the second sphere shifted by the animated distance between the palms.
    private static void fitSupportGrip(Vector3f target, Vector3f shoulder, float reach,
                                       Vector3f otherCenter, float otherReach, float weight) {
        if (weight <= 0f) return;
        Vector3f axis = otherCenter.sub(shoulder);
        float distance = axis.length();
        if (distance < 1.0E-5f || !Float.isFinite(distance) || reach < 1.0E-5f) return;
        axis.div(distance);
        float along = (reach * reach - otherReach * otherReach + distance * distance) / (2f * distance);
        along = Mth.clamp(along, -reach, reach);
        Vector3f radial = new Vector3f(target).sub(shoulder);
        radial.fma(-radial.dot(axis), axis);
        // The nearest point on the circle flips sides as the wrist crosses
        // its axis. Fade the support constraint before its direction vanishes.
        weight *= fade(radial.lengthSquared() / (reach * reach), 0.0001f, 0.0225f);
        if (weight <= 0f) return;
        float radius = Mth.sqrt(Math.max(0f, reach * reach - along * along));
        Vector3f fitted = radial.normalize(radius).fma(along, axis);
        // Work in an explicit shoulder-relative frame before restoring world position.
        // Keeping this vector separate avoids aliasing the target during the constraint solve.
        Vector3f direction = new Vector3f(target).sub(shoulder).lerp(fitted, weight);
        if (direction.lengthSquared() > 1.0E-8f) direction.normalize(reach);
        else direction.set(fitted);
        target.set(direction).add(shoulder);
    }

    private static Vector3f shoulderPosition(ModelPart part) {
        return new Vector3f(part.x, part.y, part.z).div(16f);
    }

    private static Vector3f wristOffset(ModelPart part, HumanoidArm arm, boolean slim, Matrix4f bend) {
        float side = (arm == HumanoidArm.LEFT ? 1f : -1f) * (slim ? 0.5f : 1f) / 16f;
        return bend.transformPosition(new Vector3f(side, 0.5f, 0f)).mul(part.xScale, part.yScale, part.zScale);
    }

    private static void aimArmAtPalm(ModelPart part, HumanoidArm arm, boolean slim, Matrix4f anchor,
                                     Matrix4f palm, Matrix4f bend, Vector3f shoulder,
                                     Quaternionf stride, float freeSwing) {
        if (freeSwing >= 1f) {
            setTrackedArm(part, stride, null, shoulder, null);
            return;
        }
        if (!valid(anchor) || !valid(palm) || !valid(bend)) return;
        Quaternionf base = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
        Vector3f currentDirection = base.transform(wristOffset(part, arm, slim, bend));
        Matrix4f targetPalm = new Matrix4f(anchor).mul(palm);
        Vector3f targetDirection = targetPalm.getTranslation(new Vector3f()).sub(shoulder);
        if (!finite(currentDirection) || !finite(targetDirection)
                || currentDirection.lengthSquared() < 1.0E-10F || targetDirection.lengthSquared() < 1.0E-10F) {
            return;
        }
        Quaternionf aimed = alignWrist(base, currentDirection.normalize(), targetDirection.normalize(),
                targetPalm, bend, 1f, false);
        if (freeSwing > 0f) aimed.slerp(stride, freeSwing);
        setTrackedArm(part, aimed, null, shoulder, null);
    }

    private static Quaternionf alignWrist(Quaternionf base, Vector3f currentDirection, Vector3f targetDirection,
                                          Matrix4f targetPalm, Matrix4f bend, float weight, boolean limitTwist) {
        Quaternionf aimed = new Quaternionf().rotationTo(currentDirection, targetDirection).mul(base).normalize();
        if (weight <= 0f || targetPalm == null) return aimed;
        Quaternionf targetRotation = orthogonalRotation(targetPalm);
        Quaternionf bendRotation = orthogonalRotation(bend);
        if (targetRotation != null && bendRotation != null) {
            Quaternionf correction = targetRotation.mul(bendRotation.conjugate()).normalize()
                    .mul(new Quaternionf(aimed).conjugate());
            float projection = correction.x * targetDirection.x + correction.y * targetDirection.y
                    + correction.z * targetDirection.z;
            float norm = projection * projection + correction.w * correction.w;
            if (limitTwist) {
                // sin(twist) is continuous across +/-pi and leaves the wrist on the grip.
                float twist = 2f * projection * correction.w / (norm + 0.015f);
                aimed.premul(new Quaternionf().rotationAxis(twist * weight, targetDirection)).normalize();
            } else if (norm > 1.0E-10f) {
                aimed.premul(new Quaternionf(targetDirection.x * projection, targetDirection.y * projection,
                        targetDirection.z * projection, correction.w).normalize()).normalize();
            }
        }
        return aimed;
    }

    private static void setTrackedArm(ModelPart part, Quaternionf aimed, Vector3f itemShift,
                                      Vector3f shoulder, Quaternionf itemRotation) {
        Vector3f tracked = modelPartAngles(aimed);
        if (aimed.isFinite() && finite(tracked)) {
            Vector3f original = null;
            if (shoulder != null) {
                original = new Vector3f(part.x, part.y, part.z);
                part.setPos(shoulder.x * 16f, shoulder.y * 16f, shoulder.z * 16f);
            }
            HELD_ITEM_BASELINES.put(part, new ArmPose(armAngles(part), tracked, itemShift, itemRotation, original, shoulder));
            setArmAngles(part, tracked);
        }
    }

    private static Quaternionf orthogonalRotation(Matrix4f matrix) {
        Vector3f x = new Vector3f(matrix.m00(), matrix.m01(), matrix.m02());
        Vector3f y = new Vector3f(matrix.m10(), matrix.m11(), matrix.m12());
        if (!finite(x) || !finite(y) || x.lengthSquared() < 1.0E-10F) {
            return null;
        }
        x.normalize();
        y.fma(-x.dot(y), x);
        if (!finite(y) || y.lengthSquared() < 1.0E-10F) {
            return null;
        }
        y.normalize();
        Vector3f z = new Vector3f(x).cross(y).normalize();
        Matrix4f rotation = new Matrix4f().m00(x.x).m01(x.y).m02(x.z)
                .m10(y.x).m11(y.y).m12(y.z).m20(z.x).m21(z.y).m22(z.z);
        Quaternionf result = rotation.getNormalizedRotation(new Quaternionf()).normalize();
        return result.isFinite() ? result : null;
    }

    private static Vector3f modelPartAngles(Quaternionf rotation) {
        Matrix4f matrix = new Matrix4f().rotate(rotation);
        double horizontal = Math.sqrt((double) matrix.m00() * matrix.m00()
                + (double) matrix.m01() * matrix.m01());
        float y = (float) Math.atan2(-matrix.m02(), horizontal);
        if (horizontal <= 1.0E-6) {
            return new Vector3f(0.0F, y, (float) Math.atan2(-matrix.m10(), matrix.m11()));
        }
        return new Vector3f((float) Math.atan2(matrix.m12(), matrix.m22()), y,
                (float) Math.atan2(matrix.m01(), matrix.m00()));
    }

    public static boolean applyBlindFirePose(LivingEntity entity, HumanoidModel<?> model, boolean slim) {
        if (!(entity instanceof net.minecraft.world.entity.player.Player player)) return false;
        if (player == Minecraft.getInstance().player && !isThirdPersonView(Minecraft.getInstance())) return false;
        BlindFireAnimation pose = BlindFireAnimation.sample(player);
        if (pose == null || pose.thirdPersonOffset().lengthSquared() < 1.0e-8f) return false;

        HumanoidArm side = player.getMainArm();
        ModelPart holding = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        ModelPart support = side == HumanoidArm.RIGHT ? model.leftArm : model.rightArm;
        Matrix4f bend = playerAnimation(entity, side).bendMatrix();
        Quaternionf base = new Quaternionf().rotationZYX(holding.zRot, holding.yRot, holding.xRot);
        Vector3f wrist = base.transform(wristOffset(holding, side, slim, bend));
        if (wrist.lengthSquared() < 1.0e-6f || !finite(wrist)) return false;
        // Fit the arm to the animated gun position with the same wrist geometry used for weapon tracking.
        Vector3f offset = new Vector3f(pose.thirdPersonOffset());
        if (side == HumanoidArm.LEFT) offset.x = -offset.x;
        offset.rotateY(model.head.yRot);
        Vector3f targetWrist = new Vector3f(wrist).add(offset);
        if (targetWrist.lengthSquared() < 1.0e-6f) return false;
        Vector3f direction = targetWrist.normalize();
        Quaternionf raised = new Quaternionf().rotationTo(new Vector3f(wrist).normalize(), direction).mul(base);

        // Roll about the actual held gun axis, before the arm is raised. The item layer
        // maps the gun's forward direction onto the original arm's local +Y.
        ArmPose held = HELD_ITEM_BASELINES.get(holding);
        Vector3f angles = held == null ? armAngles(holding) : held.base();
        Quaternionf anchor = new Quaternionf().rotationZYX(angles.z, angles.y, angles.x);
        if (held != null && held.itemRotation() != null) anchor.premul(held.itemRotation());
        Vector3f axis = anchor.transform(new Vector3f(0f, -1f, 0f));
        float roll = side == HumanoidArm.LEFT ? -pose.barrelRoll() : pose.barrelRoll();
        Quaternionf cant = new Quaternionf().rotationAxis(roll, axis);

        // Raise the shoulders and let the grip settle near the end of the hand.
        // Work before the common shoulder lift so both wrists use the same frame.
        float weight = pose.armWeight();
        float lift = -1.75f / 16f * weight;
        Vector3f pivot = shoulderPosition(holding).add(wrist);
        Vector3f grip = shoulderPosition(holding).fma(wrist.length() + 1.25f / 16f * weight, direction);
        Vector3f shift = held == null || held.itemShift() == null ? new Vector3f() : new Vector3f(held.itemShift());
        shift.sub(pivot).rotate(cant).add(grip);
        Quaternionf itemRotation = new Quaternionf(cant);
        if (held != null && held.itemRotation() != null) itemRotation.mul(held.itemRotation());
        // translateToHand applies the item rotation before translating to the shoulder.
        shift.y += lift;
        shift.sub(itemRotation.transform(new Vector3f(0f, lift, 0f)));
        applyBlindFireArm(holding, raised, lift, shift, itemRotation);

        if (player.getOffhandItem().isEmpty()) {
            HumanoidArm supportSide = side.getOpposite();
            Quaternionf supportRotation = new Quaternionf().rotationZYX(support.zRot, support.yRot, support.xRot);
            Matrix4f supportBend = playerAnimation(entity, supportSide).bendMatrix();
            Vector3f supportWrist = supportRotation.transform(wristOffset(support, supportSide, slim, supportBend));
            Vector3f shoulder = shoulderPosition(support);
            Vector3f target = new Vector3f(supportWrist).add(shoulder).sub(pivot).rotate(cant).add(grip).sub(shoulder);
            if (finite(target) && target.lengthSquared() > 1.0e-6f && supportWrist.lengthSquared() > 1.0e-6f) {
                Quaternionf adjusted = new Quaternionf().rotationTo(supportWrist.normalize(), target.normalize())
                        .mul(supportRotation);
                applyBlindFireArm(support, adjusted, lift, null, null);
            }
        }
        return true;
    }

    private static void applyBlindFireArm(ModelPart arm, Quaternionf rotation, float lift,
                                          Vector3f shift, Quaternionf itemRotation) {
        Vector3f shoulder = shoulderPosition(arm).add(0f, lift, 0f);
        ArmPose pose = HELD_ITEM_BASELINES.get(arm);
        if (pose == null) {
            setTrackedArm(arm, rotation, shift, shoulder, itemRotation);
            return;
        }
        Vector3f angles = modelPartAngles(rotation);
        if (!finite(angles)) return;
        Vector3f original = pose.originalPivot() == null ? new Vector3f(arm.x, arm.y, arm.z) : pose.originalPivot();
        arm.setPos(shoulder.x * 16f, shoulder.y * 16f, shoulder.z * 16f);
        HELD_ITEM_BASELINES.put(arm, new ArmPose(pose.base(), angles, shift, itemRotation, original, shoulder));
        setArmAngles(arm, angles);
    }

    public static void withHeldItemAnchor(ModelPart arm, PoseStack stack, Runnable transform) {
        ArmPose pose = HELD_ITEM_BASELINES.get(arm);
        if (pose == null) {
            transform.run();
            return;
        }
        Vector3f current = armAngles(arm);
        setArmAngles(arm, pose.base());
        try {
            Vector3f shift = pose.itemShift();
            if (shift != null) stack.translate(shift.x, shift.y, shift.z);
            if (pose.itemRotation() != null) stack.mulPose(pose.itemRotation());
            transform.run();
        } finally {
            setArmAngles(arm, current);
        }
    }

    private static void restoreArm(ModelPart arm) {
        ArmPose pose = HELD_ITEM_BASELINES.remove(arm);
        if (pose == null) return;
        if (pose.shoulder() != null && pose.shoulder().equals(shoulderPosition(arm))) {
            Vector3f original = pose.originalPivot();
            arm.setPos(original.x, original.y, original.z);
        }
        if (pose.tracked().equals(armAngles(arm))) {
            setArmAngles(arm, pose.base());
        }
    }

    private static Vector3f armAngles(ModelPart arm) {
        return new Vector3f(arm.xRot, arm.yRot, arm.zRot);
    }

    private static void setArmAngles(ModelPart arm, Vector3f angles) {
        arm.xRot = angles.x;
        arm.yRot = angles.y;
        arm.zRot = angles.z;
    }

    private static Vector3f rotationAngles(Quaternionf rotation) {
        Matrix4f matrix = new Matrix4f().rotation(rotation);
        float y = (float) Math.asin(Mth.clamp(-matrix.m02(), -1.0F, 1.0F));
        if (Math.abs(matrix.m00()) + Math.abs(matrix.m01()) > 1.0E-5F) {
            return new Vector3f((float) Math.atan2(matrix.m12(), matrix.m22()), y,
                    (float) Math.atan2(matrix.m01(), matrix.m00()));
        }
        return new Vector3f((float) Math.atan2(-matrix.m21(), matrix.m11()), y, 0.0F);
    }

    private static boolean eligible(LivingEntity entity) {
        if (!(entity instanceof AbstractClientPlayer player) || !Config.THIRD_PERSON_ANIMATION_TRACKING.get()
                || entity.getPose() == Pose.SLEEPING || entity.onClimbable() || entity.isSwimming()
                || entity.getPose() == Pose.FALL_FLYING || entity.getUseItem().getItem() instanceof net.minecraft.world.item.ShieldItem) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player) return !mc.options.getCameraType().isFirstPerson();
        return entity.level() == mc.level && isWithinTrackingDistance(entity) && WeaponPoseSync.prepare(player);
    }

    private static boolean sameGun(ItemStack first, ItemStack second) {
        if (first == second) {
            return true;
        }
        if (LrWeapons.matches(first, second)) return true;
        IGun firstGun = IGun.getIGunOrNull(first);
        IGun secondGun = IGun.getIGunOrNull(second);
        return firstGun != null && secondGun != null && firstGun.getGunId(first) != null
                && firstGun.getGunId(first).equals(secondGun.getGunId(second));
    }

    static boolean valid(Matrix4f matrix) {
        if (matrix == null || !matrix.isFinite()) return false;
        float determinant = matrix.determinant3x3();
        return Float.isFinite(determinant) && Math.abs(determinant) > 1.0E-8F;
    }

    private static boolean finite(Quaternionf value) {
        return value != null && Float.isFinite(value.x()) && Float.isFinite(value.y())
                && Float.isFinite(value.z()) && Float.isFinite(value.w());
    }

    private static boolean finite(Vector3f value) {
        return value != null && Float.isFinite(value.x) && Float.isFinite(value.y) && Float.isFinite(value.z);
    }

    private record ArmPose(Vector3f base, Vector3f tracked, Vector3f itemShift, Quaternionf itemRotation,
                           Vector3f originalPivot, Vector3f shoulder) {
    }

    private static final class Arm {
        private final HumanoidArm side;
        private final ModelPart part;
        private final Matrix4f bend;
        private final Vector3f shoulder;
        private final Vector3f wrist;
        private final float reach;
        private final EntityPose pose;

        Arm(HumanoidArm side, ModelPart part, Matrix4f bend, boolean slim, EntityPose pose) {
            this.side = side;
            this.part = part;
            this.bend = bend;
            this.shoulder = shoulderPosition(part);
            this.wrist = wristOffset(part, side, slim, bend);
            this.reach = wrist.length();
            this.pose = pose;
        }

        boolean usable() {
            return Float.isFinite(reach) && reach > 1.0E-5f && finite(shoulder) && valid(bend);
        }

        Vector3f wristError(Quaternionf rotation, Vector3f animated, Vector3f shift) {
            return rotation.transform(new Vector3f(wrist)).add(shoulder).sub(animated).sub(shift);
        }

        Vector3f trackWeapon(Quaternionf base, Matrix4f anchor, Matrix4f palm, Vector3f motion,
                             PoseSample sample, Quaternionf correction) {
            Vector3f direction = base.transform(new Vector3f(wrist));
            Vector3f displacement = anchor.transformDirection(motion, new Vector3f());
            // A large backwards translation during an action must not flip the arm through its shoulder.
            float along = displacement.dot(direction) / (reach * reach);
            if (along < -0.75f) displacement.fma(-0.75f - along, direction);
            direction.add(displacement);
            Quaternionf rotation = solve(direction, base, palm, 1f, sample, false);
            if (rotation == null) return null;
            Vector3f shift = rotation.transform(new Vector3f(wrist)).add(shoulder).sub(palm.getTranslation(new Vector3f()));
            if (!finite(shift)) return null;
            setTrackedArm(part, rotation, shift, null, correction);
            return shift;
        }

        Quaternionf solve(Vector3f direction, Vector3f forward, Matrix4f palm, float weight,
                          PoseSample sample, boolean support) {
            float yaw = (float) Math.atan2(-forward.x, -forward.z);
            Quaternionf base = new Quaternionf().rotationY(yaw).rotateX(-Mth.HALF_PI);
            return solve(direction, base, palm, weight, sample, support);
        }

        private Quaternionf solve(Vector3f direction, Quaternionf base, Matrix4f palm, float weight,
                                  PoseSample sample, boolean support) {
            long timestamp = sample.timestampNanos();
            ArmFrame previous = pose.arms.get(side);
            if (previous == null || previous.profile() != sample.profile() || previous.support() != support) {
                previous = new ArmFrame(sample.profile(), support, new PoseInertia.Rotation());
                pose.arms.put(side, previous);
            }
            Quaternionf cached = previous.motion().at(timestamp);
            if (cached != null) return cached;
            if (!finite(direction) || direction.lengthSquared() < 1.0E-8f) return null;
            Vector3f source = base.transform(new Vector3f(wrist)).normalize();
            Quaternionf result = alignWrist(base, source, direction.normalize(), palm, bend, weight, true);
            if (!finite(result)) return null;
            return previous.motion().sample(result, timestamp, support ? 0.32f : 0.42f);
        }
    }

    private record ArmFrame(GunGripProfile profile, boolean support, PoseInertia.Rotation motion) {}

    private record PoseSample(ItemStack stack, InteractionHand hand, BedrockAnimatedModel model,
                              Matrix4f animatedRightPalm,
                              Matrix4f animatedLeftPalm, float foregrip, ShellReloadPose reload,
                              GunGripProfile.Grips grips, GunGripProfile profile, Vector3f idleTrigger,
                              WeaponGaze.Action action, Vector3f focus, Quaternionf cameraRotation,
                              boolean playerAnimator3rd, long timestampNanos) {
        boolean usesLeftPalm() {
            return profile.consumable && valid(animatedLeftPalm) && (profile.leftCarriesItem || !valid(animatedRightPalm));
        }

        Matrix4f holdingPalm() {
            return usesLeftPalm() ? animatedLeftPalm : animatedRightPalm;
        }
    }

    private static final class EntityPose {
        private final WeaponGaze gaze = new WeaponGaze();
        private final WeaponGaze ysmGaze = new WeaponGaze();
        private final EnumMap<HumanoidArm, ThirdPersonPlayerAnimatorTransforms.Pose> playerAnimations = new EnumMap<>(HumanoidArm.class);
        private ItemStack visibleMain = ItemStack.EMPTY;
        private boolean offhandCamera;
        private final EnumMap<InteractionHand, Quaternionf> reloadAnchors = new EnumMap<>(InteractionHand.class);
        private final EnumMap<InteractionHand, GunGripProfile> profiles = new EnumMap<>(InteractionHand.class);
        private final EnumMap<InteractionHand, AnimatedModelPose> guns = new EnumMap<>(InteractionHand.class);
        private final EnumMap<InteractionHand, PoseSample> samples = new EnumMap<>(InteractionHand.class);
        private final EnumMap<HumanoidArm, ArmFrame> arms = new EnumMap<>(HumanoidArm.class);
    }
}
