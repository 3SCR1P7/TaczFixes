package com.ssscript.taczfixes.client.util.dual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ssscript.taczfixes.client.util.GripHandLocator;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.DualWieldEligibility;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.renderer.item.GunItemRendererWrapper;
import com.tacz.guns.client.renderer.item.GunItemTransforms;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.pojo.TransformScale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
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
    private static final Map<BedrockGunModel, ModelPaths> MODEL_PATHS = new WeakHashMap<>();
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
                && sameGun(stack, entity.getItemInHand(hand));
    }

    /** Evaluate held guns before the camera and player model consume their pose. */
    public static void updateFrame(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!drivesThirdPersonFrame(minecraft)) {
            POSES.clear();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        EntityPose pose = POSES.get(player);
        if (pose != null) {
            pose.samples.clear();
        }
        updateMainHand(player, partialTick);
        if (DualThirdPersonRenderer.usesAnimatedOffhand(player)) {
            OffhandDisplayManager.updateThirdPersonAnimation(player.getOffhandItem(), partialTick);
        }
    }

    private static void updateMainHand(LocalPlayer player, float partialTick) {
        ItemStack stack = player.getMainHandItem();
        if (IGun.getIGunOrNull(stack) == null
                || !(IClientItemExtensions.of(stack.getItem()).getCustomRenderer()
                instanceof GunItemRendererWrapper renderer)) {
            return;
        }
        if (renderer.needReInit(stack)) {
            renderer.tryInit(stack, player, partialTick);
        }
        var stateMachine = renderer.getStateMachine(stack);
        BedrockGunModel model = renderer.getModel(stack);
        if (model == null || stateMachine == null || !stateMachine.isInitialized()) {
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

    public static boolean applyHumanoidPose(LivingEntity entity, ModelPart rightArm, ModelPart leftArm,
                                             ModelPart head, ArmedModel model, boolean slimArms) {
        if (!eligible(entity)) {
            return false;
        }
        boolean dual = DualWieldEligibility.isDualWielding(entity);
        PoseSample main = armSample(entity, entity.getMainArm());
        PoseSample off = armSample(entity, entity.getMainArm().getOpposite());
        if (main == null && off == null) {
            return false;
        }
        boolean customItemLayer = DualThirdPersonRenderer.usesAnimatedOffhand(entity);
        boolean nativeHeldItem = !dual;
        HumanoidArm mainArm = customItemLayer ? HumanoidArm.RIGHT : entity.getMainArm();
        HumanoidArm offArm = mainArm.getOpposite();
        ThirdPersonPlayerAnimatorTransforms.Pose mainPlayerAnimation =
                ThirdPersonPlayerAnimatorTransforms.capture(entity, mainArm);
        ThirdPersonPlayerAnimatorTransforms.Pose offPlayerAnimation =
                ThirdPersonPlayerAnimatorTransforms.capture(entity, offArm);
        Matrix4f mainAnchor = itemAnchor(model, entity, main, mainArm, customItemLayer,
                nativeHeldItem, mainPlayerAnimation);
        Matrix4f offAnchor = itemAnchor(model, entity, off, offArm, customItemLayer,
                nativeHeldItem, offPlayerAnimation);
        if (dual) {
            applyHeldPose(main, mainArm, mainAnchor, mainPlayerAnimation, rightArm, leftArm, slimArms, false);
            applyHeldPose(off, offArm, offAnchor, offPlayerAnimation, rightArm, leftArm, slimArms, false);
        } else if (main != null) {
            applyHeldPose(main, mainArm, mainAnchor, mainPlayerAnimation, rightArm, leftArm, slimArms,
                    entity.getOffhandItem().isEmpty());
        } else if (off != null) {
            applyHeldPose(off, offArm, offAnchor, offPlayerAnimation, rightArm, leftArm, slimArms,
                    entity.getMainHandItem().isEmpty());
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
        HumanoidArm heldArm = hand == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        TransformScale transformScale = display == null || display.getTransform() == null
                ? null : display.getTransform().getScale();
        Matrix4f animatedRightPalm = null;
        Matrix4f animatedLeftPalm = null;
        if (transformScale != null) {
            ModelPaths paths = MODEL_PATHS.computeIfAbsent(model, ThirdPersonAnimationTracker::buildModelPaths);
            InteractionHand otherHand = hand == InteractionHand.MAIN_HAND
                    ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            boolean support = paths.leftHandPath() != null && player.getItemInHand(otherHand).isEmpty()
                    && !DualWieldEligibility.isDualWielding(player);
            Matrix4f base = gunTransform(model, transformScale);
            boolean slim = player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
            float handOffset = slim ? 0.34375F : 0.375F;
            animatedRightPalm = palmMatrix(base, paths.rightHandPath(), -handOffset);
            if (support) {
                Matrix4f animatedSupportPalm = palmMatrix(base, paths.leftHandPath(), handOffset);
                boolean reloading = isReloading(player, hand);
                if (reloading && valid(animatedSupportPalm)) {
                    animatedLeftPalm = animatedSupportPalm;
                } else {
                    Matrix4f grip = GripHandLocator.resolveGunLocalGripFrame(model, stack);
                    if (valid(grip)) {
                        Matrix4f palm = new Matrix4f(base).mul(grip);
                        animatedLeftPalm = valid(palm) ? palm : animatedSupportPalm;
                    } else {
                        animatedLeftPalm = animatedSupportPalm;
                    }
                }
            }
        }
        Quaternionf camera = new Quaternionf(model.getCameraAnimationObject().rotationQuaternion);
        PoseSample sample = new PoseSample(stack, hand, heldArm, animatedRightPalm,
                animatedLeftPalm, finite(camera) ? camera : null, System.nanoTime());
        POSES.computeIfAbsent(player, ignored -> new EntityPose()).samples.put(hand, sample);
    }

    private static boolean isReloading(LocalPlayer player, InteractionHand hand) {
        if (DualReloadAnimationManager.isHandActive(hand)) {
            return true;
        }
        return hand == InteractionHand.MAIN_HAND
                && IGunOperator.fromLivingEntity(player).getSynReloadState().getStateType().isReloading();
    }
    private static ModelPaths buildModelPaths(BedrockGunModel model) {
        BedrockPart[] rightPath = buildPath(model.getNode("righthand_pos"));
        BedrockPart[] leftPath = buildPath(model.getNode("lefthand_pos"));
        return new ModelPaths(rightPath, leftPath);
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

    private static Matrix4f palmMatrix(Matrix4f base, BedrockPart[] path, float xOffset) {
        if (path == null) {
            return null;
        }
        PoseStack pose = new PoseStack();
        for (BedrockPart part : path) {
            part.translateAndRotateAndScale(pose);
        }
        Matrix4f palm = new Matrix4f(base).mul(pose.last().pose())
                .rotate(Axis.ZP.rotationDegrees(180.0F)).translate(xOffset, 0.625F, 0.0F);
        return valid(palm) ? palm : null;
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
        return sample != null && sameGun(sample.stack(), entity.getItemInHand(hand)) ? sample : null;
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
                || !sameGun(sample.stack(), entity.getItemInHand(hand))) {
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
        if (sample == null || (!customItemLayer && heldArm == HumanoidArm.LEFT)) {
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

    private static void applyHeldPose(PoseSample sample, HumanoidArm heldArm, Matrix4f anchor,
                                      ThirdPersonPlayerAnimatorTransforms.Pose playerAnimation,
                                      ModelPart rightArm, ModelPart leftArm, boolean slim, boolean support) {
        if (!valid(anchor)) {
            return;
        }
        ModelPart holding = heldArm == HumanoidArm.RIGHT ? rightArm : leftArm;
        ModelPart supporting = heldArm == HumanoidArm.RIGHT ? leftArm : rightArm;
        aimArmAtPalm(holding, heldArm, slim, anchor, sample.animatedRightPalm(),
                playerAnimation.bendMatrix());
        if (support) {
            aimArmAtPalm(supporting, heldArm.getOpposite(), slim, anchor, sample.animatedLeftPalm(),
                    playerAnimation.bendMatrix());
        }
    }

    private static void aimArmAtPalm(ModelPart part, HumanoidArm arm, boolean slim, Matrix4f anchor,
                                     Matrix4f palm, Matrix4f bend) {
        if (!valid(anchor) || !valid(palm) || !valid(bend)) {
            return;
        }
        Vector3f shoulder = new Vector3f(part.x, part.y, part.z).div(16.0F);
        float side = (arm == HumanoidArm.LEFT ? 1.0F : -1.0F) * (slim ? 0.5F : 1.0F) / 16.0F;
        Vector3f bentHand = bend.transformPosition(new Vector3f(side, 0.5F, 0.0F));
        Quaternionf base = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
        Matrix4f armTransform = new Matrix4f().translation(shoulder).rotate(base)
                .scale(part.xScale, part.yScale, part.zScale);
        Vector3f currentDirection = armTransform.transformPosition(bentHand).sub(shoulder);
        Matrix4f targetPalm = new Matrix4f(anchor).mul(palm);
        Vector3f targetDirection = targetPalm.getTranslation(new Vector3f()).sub(shoulder);
        if (!finite(currentDirection) || !finite(targetDirection)
                || currentDirection.lengthSquared() < 1.0E-10F || targetDirection.lengthSquared() < 1.0E-10F) {
            return;
        }
        currentDirection.normalize();
        targetDirection.normalize();
        Quaternionf aimed = new Quaternionf().rotationTo(currentDirection, targetDirection).mul(base).normalize();
        Quaternionf targetRotation = orthogonalRotation(targetPalm);
        Quaternionf bendRotation = orthogonalRotation(bend);
        if (targetRotation != null && bendRotation != null) {
            Quaternionf correction = targetRotation.mul(bendRotation.conjugate()).normalize()
                    .mul(new Quaternionf(aimed).conjugate());
            float projection = correction.x * targetDirection.x + correction.y * targetDirection.y
                    + correction.z * targetDirection.z;
            Quaternionf roll = new Quaternionf(targetDirection.x * projection, targetDirection.y * projection,
                    targetDirection.z * projection, correction.w);
            if (Float.isFinite(roll.lengthSquared()) && roll.lengthSquared() > 1.0E-10F) {
                aimed.premul(roll.normalize()).normalize();
            }
        }
        Vector3f tracked = modelPartAngles(aimed);
        if (aimed.isFinite() && finite(tracked)) {
            HELD_ITEM_BASELINES.put(part, new ArmPose(armAngles(part), tracked));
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

    public static void withHeldItemAnchor(ModelPart arm, Runnable transform) {
        ArmPose pose = HELD_ITEM_BASELINES.get(arm);
        if (pose == null) {
            transform.run();
            return;
        }
        Vector3f current = armAngles(arm);
        setArmAngles(arm, pose.base());
        try {
            transform.run();
        } finally {
            setArmAngles(arm, current);
        }
    }

    private static void restoreArm(ModelPart arm) {
        ArmPose pose = HELD_ITEM_BASELINES.remove(arm);
        if (pose != null && pose.tracked().equals(armAngles(arm))) {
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

    private record ModelPaths(BedrockPart[] rightHandPath, BedrockPart[] leftHandPath) {
    }

    private record ArmPose(Vector3f base, Vector3f tracked) {
    }

    private record PoseSample(ItemStack stack, InteractionHand hand, HumanoidArm heldArm,
                              Matrix4f animatedRightPalm,
                              Matrix4f animatedLeftPalm,
                              Quaternionf cameraRotation, long timestampNanos) {
    }

    private static final class EntityPose {
        private final EnumMap<InteractionHand, PoseSample> samples = new EnumMap<>(InteractionHand.class);
    }
}
