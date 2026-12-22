package com.ssscript.taczfixes.client.util.dual;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.handler.FirstPersonRenderHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ssscript.taczfixes.client.util.GripHandLocator;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.DualWieldEligibility;
import com.tacz.guns.api.item.IGun;
import com.ssscript.taczfixes.client.util.LrWeaponRender;
import com.ssscript.taczfixes.common.compat.LrWeapons;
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
import net.minecraft.client.player.LocalPlayer;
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

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class ThirdPersonAnimationTracker {
    private static final long POSE_MAX_AGE_NANOS = 500_000_000L;
    private static final long RECENT_SHOT_NANOS = 350_000_000L;
    private static final Map<LivingEntity, EntityPose> POSES = new WeakHashMap<>();
    private static final Map<ModelPart, ArmPose> HELD_ITEM_BASELINES = new WeakHashMap<>();
    private static final Map<BedrockAnimatedModel, ModelPaths> MODEL_PATHS = new WeakHashMap<>();
    private static LivingEntity lastShotEntity;
    private static InteractionHand lastShotHand;
    private static long lastShotNanos;

    private ThirdPersonAnimationTracker() {
    }

    public static boolean drivesThirdPersonFrame(Minecraft minecraft) {
        return isThirdPersonView(minecraft) && Config.THIRD_PERSON_ANIMATION_TRACKING.get()
                && isWithinTrackingDistance(minecraft.player);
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

    public static boolean tracksRenderedGun(LivingEntity holder, ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player != holder || !drivesThirdPersonFrame(minecraft)) {
            return false;
        }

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

    /** Evaluate held guns before the camera and player model consume their pose. */
    public static void updateFrame(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!drivesThirdPersonFrame(minecraft)) {
            if (LrWeapons.loaded()) LrWeaponRender.beginFrame();
            POSES.clear();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        EntityPose pose = POSES.computeIfAbsent(player, ignored -> new EntityPose());
        pose.samples.clear();
        pose.visibleMain = resolveMainHand(player);
        if (LrWeapons.loaded()) LrWeaponRender.beginFrame();
        updateMainHand(player, pose.visibleMain, partialTick);
        if (DualThirdPersonRenderer.usesAnimatedOffhand(player)) {
            OffhandDisplayManager.updateThirdPersonAnimation(player.getOffhandItem(), partialTick);
        }
    }

    private static ItemStack resolveMainHand(LocalPlayer player) {
        ItemStack selected = player.getMainHandItem();
        if (OffhandDisplayManager.shouldSuppressMainHandRender(selected)) return ItemStack.EMPTY;
        var instance = FirstPersonRenderHandler.getActiveAnimationInstance(InteractionHand.MAIN_HAND);
        if (instance != null) {
            ItemStack visible = instance.currentItem();
            if (IGun.getIGunOrNull(visible) != null || LrWeapons.supports(visible)) return visible;
        }
        // A hotbar selection can precede the client tick that creates its instance.
        if (IGun.getIGunOrNull(selected) != null || LrWeapons.supports(selected)) return ItemStack.EMPTY;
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
        if (LrWeapons.supports(stack)) {
            BedrockAnimatedModel weapon = LrWeaponRender.sample(LrWeaponRender.renderer(stack), player, stack, partialTick, puttingAway);
            if (weapon != null) {
                try {
                    capturePose(player, InteractionHand.MAIN_HAND, stack, weapon, LrWeaponRender.transform());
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
        }
        if (!valid(palm)) {
            return null;
        }
        boolean offhand = sample.hand() == InteractionHand.OFF_HAND;
        if (offhand) {
            PoseStack prefix = new PoseStack();
            DualThirdPersonRenderer.applyThirdPersonGunAdjustment(entity, sample.stack(), true, prefix);
            palm = new Matrix4f(prefix.last().pose()).mul(palm);
        }
        return new YsmHandTarget(offhand ? HumanoidArm.LEFT : HumanoidArm.RIGHT, palm);
    }

    public static boolean tracksReloadModel(BedrockGunModel model) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (model == null || !eligible(player) || !isWithinTrackingDistance(player)) return false;
        InteractionHand hand = OffhandDisplayManager.isActiveModel(model)
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        PoseSample sample = currentSample(player, hand);
        return sample != null && sample.model() == model && valid(sample.animatedRightPalm());
    }

    public static boolean hasYsmReloadPose(LivingEntity entity, ItemStack stack) {
        if (!eligible(entity) || !isWithinTrackingDistance(entity)) {
            return false;
        }
        InteractionHand hand = stack == entity.getOffhandItem() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        PoseSample sample = currentSample(entity, hand);
        return sample != null && sameGun(sample.stack(), stack) && valid(sample.animatedRightPalm());
    }

    public record YsmHandTarget(HumanoidArm sourceArm, Matrix4f palm) {
    }

    public static Vector3f ysmHeadRotation(LivingEntity entity) {
        PoseSample sample = cameraSample(entity);
        return sample == null || sample.cameraRotation() == null || !isWithinTrackingDistance(entity) ? null
                : rotationAngles(cameraRotation(sample, entity)).mul(0.65F);
    }

    public static void clearWorld() {
        lastShotEntity = null;
        lastShotHand = null;
        lastShotNanos = 0L;
        POSES.clear();
        HELD_ITEM_BASELINES.clear();
    }

    public static void recordShot(LivingEntity entity, ItemStack stack) {
        if (entity != null && entity == Minecraft.getInstance().player && stack != null && !stack.isEmpty()) {
            lastShotEntity = entity;
            lastShotHand = stack == entity.getOffhandItem()
                    ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            lastShotNanos = System.nanoTime();
        }
    }

    public static void beginHumanoidPose(ModelPart rightArm, ModelPart leftArm) {
        restoreArm(rightArm);
        restoreArm(leftArm);
    }

    public static boolean applyHumanoidPose(LivingEntity entity, HumanoidModel<?> model, boolean slimArms,
                                             float limbSwing, float limbSwingAmount) {
        if (!eligible(entity)) {
            return false;
        }
        boolean dual = DualWieldEligibility.isDualWielding(entity);
        PoseSample main = armSample(entity, entity.getMainArm());
        PoseSample off = armSample(entity, entity.getMainArm().getOpposite());
        if (main == null && off == null) {
            return false;
        }
        ModelPart rightArm = model.rightArm;
        ModelPart leftArm = model.leftArm;
        ModelPart head = model.head;
        float swing = Mth.cos(limbSwing * 0.6662f) * limbSwingAmount;
        boolean customItemLayer = DualThirdPersonRenderer.usesAnimatedOffhand(entity);
        boolean nativeHeldItem = !dual;
        HumanoidArm mainArm = customItemLayer ? HumanoidArm.RIGHT : entity.getMainArm();
        HumanoidArm offArm = mainArm.getOpposite();
        ThirdPersonPlayerAnimatorTransforms.Pose mainPlayerAnimation =
                ThirdPersonPlayerAnimatorTransforms.capture(entity, mainArm);
        ThirdPersonPlayerAnimatorTransforms.Pose offPlayerAnimation =
                ThirdPersonPlayerAnimatorTransforms.capture(entity, offArm);
        if (main != null && LrWeapons.supports(main.stack()) && valid(main.animatedRightPalm()) && head != null) {
            applyLrPose(main, mainArm, model, slimArms, swing,
                    mainPlayerAnimation.bendMatrix(), offPlayerAnimation.bendMatrix());
        } else {
            Matrix4f mainAnchor = itemAnchor(model, entity, main, mainArm, customItemLayer,
                    nativeHeldItem, mainPlayerAnimation);
            Matrix4f offAnchor = itemAnchor(model, entity, off, offArm, customItemLayer,
                    nativeHeldItem, offPlayerAnimation);
            EntityPose pose = POSES.get(entity);
            Arm holding = new Arm(mainArm, mainArm == HumanoidArm.RIGHT ? rightArm : leftArm,
                    mainPlayerAnimation.bendMatrix(), slimArms, pose);
            Arm other = new Arm(offArm, offArm == HumanoidArm.RIGHT ? rightArm : leftArm,
                    offPlayerAnimation.bendMatrix(), slimArms, pose);
            if (main != null) {
                applyHeldPose(main, mainAnchor, holding, other, !dual && entity.getOffhandItem().isEmpty(), swing);
            }
            if (off != null && (dual || main == null)) {
                applyHeldPose(off, offAnchor, other, holding, !dual && entity.getMainHandItem().isEmpty(), swing);
            }
        }
        PoseSample camera = cameraSample(entity);
        if (camera != null && camera.cameraRotation() != null && head != null) {
            Vector3f angles = rotationAngles(cameraRotation(camera, entity));
            head.xRot += Mth.clamp(angles.x * 0.65F, -0.7F, 0.7F);
            head.yRot += Mth.clamp(angles.y * 0.65F, -0.7F, 0.7F);
            head.zRot += Mth.clamp(angles.z * 0.65F, -0.7F, 0.7F);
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

    static void capture(LocalPlayer player, InteractionHand hand, ItemStack stack, BedrockGunModel model,
                        GunDisplayInstance display) {
        TransformScale transformScale = display == null || display.getTransform() == null
                ? null : display.getTransform().getScale();
        capturePose(player, hand, stack, model, transformScale == null ? null : gunTransform(model, transformScale));
    }

    private static void capturePose(LocalPlayer player, InteractionHand hand, ItemStack stack,
                                    BedrockAnimatedModel model, Matrix4f base) {
        HumanoidArm heldArm = hand == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        Matrix4f animatedRightPalm = null;
        Matrix4f animatedLeftPalm = null;
        float foregrip = 0f;
        if (base != null) {
            ModelPaths paths = MODEL_PATHS.computeIfAbsent(model, ThirdPersonAnimationTracker::buildModelPaths);
            InteractionHand otherHand = hand == InteractionHand.MAIN_HAND
                    ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            boolean support = player.getItemInHand(otherHand).isEmpty()
                    && !DualWieldEligibility.isDualWielding(player);
            boolean slim = player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
            float handOffset = slim ? 0.34375F : 0.375F;
            animatedRightPalm = palmMatrix(base, paths.rightHandPath(), -handOffset);
            if (support) {
                animatedLeftPalm = palmMatrix(base, paths.leftHandPath(), handOffset);
                if (model instanceof BedrockGunModel gunModel) {
                    GripHandLocator.GripTarget grip = GripHandLocator.resolveGunLocalGripFrame(gunModel, stack);
                    Matrix4f mountedPalm = grip == null ? null : new Matrix4f(base).mul(grip.pose());
                    foregrip = foregripWeight(base, paths.muzzlePath(), animatedRightPalm, animatedLeftPalm);
                    if (valid(mountedPalm) && valid(animatedLeftPalm)) {
                        // The support hand can finish its return before the reload state ends.
                        float weight = grip.trackingWeight(gunModel, stack, HumanoidArm.LEFT);
                        animatedLeftPalm = blendSupportPalm(animatedLeftPalm, mountedPalm, weight, grip.automatic());
                        foregrip = Mth.lerp(weight, foregrip, 1f);
                    } else if (valid(mountedPalm) && !grip.automatic()) {
                        animatedLeftPalm = mountedPalm;
                        foregrip = 1f;
                    }
                }
            }
        }
        Quaternionf camera = new Quaternionf(model.getCameraAnimationObject().rotationQuaternion);
        PoseSample sample = new PoseSample(stack, hand, heldArm, model, animatedRightPalm,
                animatedLeftPalm, foregrip, finite(camera) ? camera : null, System.nanoTime());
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

    private static ModelPaths buildModelPaths(BedrockAnimatedModel model) {
        BedrockPart[] rightPath = buildPath(model.getNode("righthand_pos"));
        BedrockPart[] leftPath = buildPath(model.getNode("lefthand_pos"));
        BedrockPart muzzle = model.getNode("muzzle_flash");
        if (muzzle == null) muzzle = model.getNode("muzzle_pos");
        return new ModelPaths(rightPath, leftPath, buildPath(muzzle));
    }

    private static BedrockPart[] buildPath(BedrockPart node) {
        if (node == null) return null;
        Deque<BedrockPart> path = new ArrayDeque<>();
        for (BedrockPart current = node; current != null; current = current.getParent()) {
            path.push(current);
        }
        return path.toArray(BedrockPart[]::new);
    }

    private static Matrix4f gunTransform(BedrockGunModel model, TransformScale scale) {
        PoseStack pose = new PoseStack();
        pose.translate(-0.5, -0.5, -0.5);
        GunItemTransforms.apply(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, scale, model, pose);
        DualInspectAnimationFilter.applyThirdPersonGripTether(model, pose,
                ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);
        return pose.last().pose();
    }

    private static Matrix4f nodeMatrix(Matrix4f base, BedrockPart[] path) {
        PoseStack pose = new PoseStack();
        for (BedrockPart part : path) {
            part.translateAndRotateAndScale(pose);
        }
        return new Matrix4f(base).mul(pose.last().pose());
    }

    private static Matrix4f palmMatrix(Matrix4f base, BedrockPart[] path, float xOffset) {
        if (path == null) return null;
        Matrix4f palm = nodeMatrix(base, path)
                .rotate(Axis.ZP.rotationDegrees(180.0F)).translate(xOffset, 0.625F, 0.0F);
        return valid(palm) ? palm : null;
    }

    // Test the animated hand against the weapon itself. A long fore-end can place
    // the hand well beyond the player's reach even in a perfectly normal idle pose.
    private static float foregripWeight(Matrix4f base, BedrockPart[] muzzlePath, Matrix4f palm, Matrix4f support) {
        if (palm == null || support == null) return 0f;
        Vector3f grip = palm.getTranslation(new Vector3f());
        Vector3f delta = support.getTranslation(new Vector3f()).sub(grip);
        Vector3f barrel = muzzlePath == null ? new Vector3f(0f, 0f, -1f)
                : nodeMatrix(base, muzzlePath).getTranslation(new Vector3f()).sub(grip);
        float length = barrel.length();
        if (!Float.isFinite(length) || length < 1.0E-4f) return 0f;
        barrel.div(length);
        float along = delta.dot(barrel);
        float separation = delta.fma(-Mth.clamp(along, 0f, length), barrel).length();
        return fade(along, 0.02f, 0.14f) * (1f - fade(separation, 0.23f, 0.42f));
    }

    private static PoseSample armSample(LivingEntity entity, HumanoidArm arm) {
        if (!eligible(entity) || !isWithinTrackingDistance(entity)) {
            return null;
        }
        InteractionHand hand = arm == entity.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        return currentSample(entity, hand);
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
        PoseSample main = cameraSampleForHand(entity, pose, InteractionHand.MAIN_HAND);
        PoseSample off = cameraSampleForHand(entity, pose, InteractionHand.OFF_HAND);
        if (off != null && (main == null || (entity == lastShotEntity
                && lastShotHand == InteractionHand.OFF_HAND
                && System.nanoTime() - lastShotNanos <= RECENT_SHOT_NANOS))) {
            return off;
        }
        return main;
    }

    private static PoseSample cameraSampleForHand(LivingEntity entity, EntityPose pose, InteractionHand hand) {
        PoseSample sample = freshSample(pose, hand);
        if (sample == null || sample.cameraRotation() == null
                || !sameGun(sample.stack(), visibleStack(entity, hand))) {
            return null;
        }
        Quaternionf rotation = sample.cameraRotation();
        float axisLengthSquared = rotation.x() * rotation.x() + rotation.y() * rotation.y()
                + rotation.z() * rotation.z();
        return axisLengthSquared > 1.0E-10F ? sample : null;
    }

    private static PoseSample freshSample(EntityPose pose, InteractionHand hand) {
        if (pose == null) {
            return null;
        }
        PoseSample sample = pose.samples.get(hand);
        return sample != null && System.nanoTime() - sample.timestampNanos() <= POSE_MAX_AGE_NANOS
                ? sample : null;
    }

    private static Quaternionf cameraRotation(PoseSample sample, LivingEntity entity) {
        Quaternionf result = new Quaternionf(sample.cameraRotation());
        if (sample.hand() == InteractionHand.OFF_HAND) {
            result.set(result.x(), -result.y(), -result.z(), result.w());
        }
        IGun gun = IGun.getIGunOrNull(sample.stack());
        if (gun != null) {
            float aim;
            if (entity instanceof LocalPlayer player) {
                aim = sample.hand() == InteractionHand.OFF_HAND
                        ? DualFocusAimState.getEntityProgress(player)
                        : com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(player)
                        .getClientAimingProgress(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            } else {
                aim = com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(entity).getSynAimingProgress();
            }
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
        if (sample == null || (!customItemLayer && heldArm == HumanoidArm.LEFT && !LrWeapons.supports(sample.stack()))) {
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
            DualThirdPersonRenderer.applyThirdPersonGunAdjustment(entity, sample.stack(),
                    sample.hand() == InteractionHand.OFF_HAND, pose);
        }
        return new Matrix4f(pose.last().pose());
    }

    private static void applyHeldPose(PoseSample sample, Matrix4f anchor, Arm holding, Arm other,
                                      boolean support, float swing) {
        if (!valid(anchor) || !holding.usable()) return;
        // Work in the torso frame even when the player's head turns independently.
        Vector3f outward = new Vector3f(holding.shoulder).sub(other.shoulder);
        outward.y = 0f;
        float sign = holding.side == HumanoidArm.RIGHT ? -1f : 1f;
        if (outward.lengthSquared() < 1.0E-8f) outward.set(sign, 0f, 0f);
        outward.normalize();
        Vector3f forward = new Vector3f(outward.z * sign, 0f, -outward.x * sign);
        if (!valid(sample.animatedRightPalm())) return;
        Matrix4f palm = new Matrix4f(anchor).mul(sample.animatedRightPalm());
        if (!valid(palm)) return;
        Matrix4f secondPalm = support && other.usable() && valid(sample.animatedLeftPalm())
                ? new Matrix4f(anchor).mul(sample.animatedLeftPalm()) : null;
        Vector3f shift = new Vector3f();
        float foregrip = sample.foregrip();
        float weight = 0f;
        Vector3f grip = palm.getTranslation(new Vector3f());
        Vector3f direction = new Vector3f(grip).sub(holding.shoulder);
        if (direction.lengthSquared() < 1.0E-6f) direction.set(forward);
        Vector3f target = direction.normalize(holding.reach).add(holding.shoulder);
        boolean hasSupport = valid(secondPalm);
        if (hasSupport) {
            Vector3f spacing = secondPalm.getTranslation(new Vector3f()).sub(grip);
            float span = holding.reach + other.reach;
            float distance = spacing.length();
            weight = 1f - fade(distance / span, 0.48f, 0.72f);
            // Reserve room for both shoulders before fitting the two wrist positions.
            if (distance > 0.34f * span) {
                spacing.mul(Mth.lerp(foregrip, 1f, 0.34f * span / distance));
            }
            Vector3f center = new Vector3f(other.shoulder).sub(spacing);
            float error = Math.abs(target.distance(center) / other.reach - 1f);
            float fit = Mth.lerp(foregrip, weight * (1f - fade(error, 0.3f, 0.65f)), 1f);
            fit *= 1f - fade(center.distance(holding.shoulder) / span, 0.85f, 1f);
            fitSupportGrip(target, holding.shoulder, holding.reach, center, other.reach, fit);
        }
        Vector3f aim = constrainArm(target.sub(holding.shoulder), outward, forward, false);
        Quaternionf mainRotation = holding.solve(aim, forward, palm, 1f, sample.timestampNanos(), false);
        if (mainRotation == null) return;
        // Use the final wrist, including bend, twist and any angular rate limit.
        mainRotation.transform(holding.wrist, shift).add(holding.shoulder).sub(grip);
        if (!finite(shift)) return;
        setTrackedArm(holding.part, mainRotation, shift);
        if (!hasSupport) return;
        outward.negate();
        float pitch = (other.side == HumanoidArm.LEFT ? swing : -swing) - 0.1f;
        Vector3f rest = new Vector3f(0f, Mth.cos(pitch), 0f).fma(-Mth.sin(pitch), forward).fma(0.13f, outward).normalize();
        if (weight > 0f || foregrip > 0f) {
            Vector3f offset = secondPalm.getTranslation(new Vector3f()).add(shift).sub(other.shoulder);
            float length = offset.length() / other.reach;
            weight *= fade(length, 0.12f, 0.45f) * (1f - fade(length, 1.23f, 1.65f));
            weight *= fade(offset.dot(forward) / other.reach, -0.25f, 0.1f);
            weight *= 1f - fade(offset.dot(outward) / other.reach, 0.45f, 0.85f);
            if (foregrip > 0f) {
                Vector3f start = grip.add(shift).sub(other.shoulder);
                slideSupportGrip(start, offset, other.reach, foregrip);
                weight = Mth.lerp(foregrip, weight, 1f);
            }
            if (offset.lengthSquared() < 1.0E-8f) return;
            if (weight > 0f) rest.lerp(constrainArm(offset, outward, forward, true), weight);
        }
        Quaternionf rotation = other.solve(rest, forward, secondPalm, weight, sample.timestampNanos(), true);
        if (rotation != null) setTrackedArm(other.part, rotation, null);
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

    private static float fade(float value, float start, float end) {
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

    private static void applyLrPose(PoseSample sample, HumanoidArm arm, HumanoidModel<?> model,
                                     boolean slim, float swing,
                                     Matrix4f mainBend, Matrix4f supportBend) {
        Matrix4f anchor = LrWeaponRender.armAnchor(model.head, arm);
        if (!valid(anchor)) return;
        ModelPart holding = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        ModelPart supporting = arm == HumanoidArm.RIGHT ? model.leftArm : model.rightArm;
        float run = LrWeaponRender.runWeight();
        ModelPart body = model.body;
        Quaternionf torso = new Quaternionf().rotationZYX(body.zRot, body.yRot, body.xRot);
        Vector3f shoulder = lrShoulder(holding, arm, body, torso, run);
        float reach = wristOffset(holding, arm, slim, mainBend).length();
        Vector3f grip = anchor.transformPosition(sample.animatedRightPalm().getTranslation(new Vector3f()));
        Vector3f target = new Vector3f(grip).sub(shoulder);
        if (!finite(target) || target.lengthSquared() < 1.0E-8f) return;
        target.normalize(reach).add(shoulder);
        Matrix4f support = sample.animatedLeftPalm();
        Vector3f otherShoulder = null;
        float freeSwing = 0f;
        if (valid(support)) {
            otherShoulder = lrShoulder(supporting, arm.getOpposite(), body, torso, run);
            Vector3f spacing = anchor.transformPosition(support.getTranslation(new Vector3f())).sub(grip);
            float otherReach = wristOffset(supporting, arm.getOpposite(), slim, supportBend).length();
            float gripWeight = Mth.clamp((0.5f - spacing.length()) / 0.15f, 0f, 1f);
            fitSupportGrip(target, shoulder, reach, new Vector3f(otherShoulder).sub(spacing), otherReach, gripWeight);
            freeSwing = (1f - gripWeight) * run;
        }
        anchor.translateLocal(target.sub(grip));
        if (!valid(anchor)) return;
        aimArmAtPalm(holding, arm, slim, anchor, sample.animatedRightPalm(), mainBend, shoulder, null, 0f);
        if (otherShoulder != null) {
            // A released hand follows the stride, including its roll, independently of the bat.
            float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
            Quaternionf stride = torso.rotateZ(-side * 0.12f).rotateX(side * swing * 0.75f - 0.18f);
            aimArmAtPalm(supporting, arm.getOpposite(), slim, anchor, support, supportBend,
                    otherShoulder, stride, freeSwing);
        }
        LrWeaponRender.bindWeapon(anchor);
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
        if (distance < 1.0E-5f || !Float.isFinite(distance)) return;
        axis.div(distance);
        float along = (reach * reach - otherReach * otherReach + distance * distance) / (2f * distance);
        along = Mth.clamp(along, -reach, reach);
        Vector3f radial = new Vector3f(target).sub(shoulder);
        radial.fma(-radial.dot(axis), axis);
        if (radial.lengthSquared() < 1.0E-8f) return;
        float radius = Mth.sqrt(Math.max(0f, reach * reach - along * along));
        Vector3f fitted = radial.normalize(radius).fma(along, axis);
        Vector3f direction = target.sub(shoulder).lerp(fitted, weight);
        if (direction.lengthSquared() > 1.0E-8f) direction.normalize(reach);
        else direction.set(fitted);
        target.add(shoulder);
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
        if (!valid(anchor) || !valid(palm) || !valid(bend)) {
            return;
        }
        if (freeSwing >= 1f) {
            setTrackedArm(part, stride, null, shoulder);
            return;
        }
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
        setTrackedArm(part, aimed, null, shoulder);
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

    private static void setTrackedArm(ModelPart part, Quaternionf aimed, Vector3f itemShift) {
        setTrackedArm(part, aimed, itemShift, null);
    }

    private static void setTrackedArm(ModelPart part, Quaternionf aimed, Vector3f itemShift, Vector3f shoulder) {
        Vector3f tracked = modelPartAngles(aimed);
        if (aimed.isFinite() && finite(tracked)) {
            Vector3f original = null;
            if (shoulder != null) {
                original = new Vector3f(part.x, part.y, part.z);
                part.setPos(shoulder.x * 16f, shoulder.y * 16f, shoulder.z * 16f);
            }
            HELD_ITEM_BASELINES.put(part, new ArmPose(armAngles(part), tracked, itemShift, original, shoulder));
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
        return entity != null && entity == Minecraft.getInstance().player
                && Config.THIRD_PERSON_ANIMATION_TRACKING.get()
                && !Minecraft.getInstance().options.getCameraType().isFirstPerson()
                && entity.getPose() != Pose.SLEEPING && !entity.onClimbable() && !entity.isSwimming()
                && entity.getPose() != Pose.FALL_FLYING
                && !(entity.getUseItem().getItem() instanceof net.minecraft.world.item.ShieldItem);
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

    private static boolean valid(Matrix4f matrix) {
        return matrix != null && matrix.isFinite() && Float.isFinite(matrix.determinant())
                && Math.abs(matrix.determinant()) > 1.0E-8F;
    }

    private static boolean finite(Quaternionf value) {
        return value != null && Float.isFinite(value.x()) && Float.isFinite(value.y())
                && Float.isFinite(value.z()) && Float.isFinite(value.w());
    }

    private static boolean finite(Vector3f value) {
        return value != null && Float.isFinite(value.x) && Float.isFinite(value.y) && Float.isFinite(value.z);
    }

    private record ModelPaths(BedrockPart[] rightHandPath, BedrockPart[] leftHandPath, BedrockPart[] muzzlePath) {
    }

    private record ArmPose(Vector3f base, Vector3f tracked, Vector3f itemShift,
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

        Quaternionf solve(Vector3f direction, Vector3f forward, Matrix4f palm, float weight,
                          long timestamp, boolean support) {
            if (!finite(direction) || direction.lengthSquared() < 1.0E-8f) return null;
            float yaw = (float) Math.atan2(-forward.x, -forward.z);
            Quaternionf base = new Quaternionf().rotationY(yaw).rotateX(-Mth.HALF_PI);
            Vector3f source = base.transform(new Vector3f(wrist)).normalize();
            Quaternionf result = alignWrist(base, source, direction.normalize(), palm, bend, weight, true);
            if (!finite(result)) return null;
            ArmFrame previous = pose.arms.get(side);
            if (previous != null) {
                long elapsed = timestamp - previous.timestamp();
                if (elapsed == 0L) return previous.rotation();
                if (elapsed > 0L && elapsed < 200_000_000L) {
                    float seconds = elapsed * 1.0E-9f;
                    float dot = Math.abs(previous.rotation().dot(result));
                    float angle = 2f * (float) Math.acos(Math.min(dot, 1f));
                    // Follow authored movement at full speed. Only smooth abrupt keys and release.
                    float maxStep = seconds * (support ? 18f : 32f);
                    float blend = angle > maxStep ? maxStep / angle : 1f;
                    if (support && weight < 1f) {
                        blend = Math.min(blend, 1f - (1f - weight) * (float) Math.exp(-seconds / 0.045f));
                    }
                    if (blend < 1f) result = previous.rotation().slerp(result, blend, new Quaternionf()).normalize();
                }
            }
            pose.arms.put(side, new ArmFrame(timestamp, result));
            return result;
        }
    }

    private record ArmFrame(long timestamp, Quaternionf rotation) {}

    private record PoseSample(ItemStack stack, InteractionHand hand, HumanoidArm heldArm, BedrockAnimatedModel model,
                              Matrix4f animatedRightPalm,
                              Matrix4f animatedLeftPalm, float foregrip,
                              Quaternionf cameraRotation, long timestampNanos) {
    }

    private static final class EntityPose {
        private ItemStack visibleMain = ItemStack.EMPTY;
        private final EnumMap<InteractionHand, PoseSample> samples = new EnumMap<>(InteractionHand.class);
        private final EnumMap<HumanoidArm, ArmFrame> arms = new EnumMap<>(HumanoidArm.class);
    }
}
