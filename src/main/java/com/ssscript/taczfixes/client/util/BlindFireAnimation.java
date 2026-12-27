package com.ssscript.taczfixes.client.util;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.common.util.BlindFire;
import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.api.client.animation.AnimationListener;
import com.tacz.guns.api.client.animation.AnimationPlan;
import com.tacz.guns.api.client.animation.Animations;
import com.tacz.guns.api.client.animation.ObjectAnimation;
import com.tacz.guns.api.client.animation.ObjectAnimation.PlayType;
import com.tacz.guns.api.client.animation.ObjectAnimationChannel.ChannelType;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.model.listener.camera.CameraAnimationObject;
import com.tacz.guns.client.resource.ClientAssetsManager;
import com.tacz.guns.client.resource.pojo.animation.bedrock.BedrockAnimationFile;
import com.tacz.guns.util.math.MathUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** One TaCZ animation controller per shooter, shared by all views of a frame. */
public final class BlindFireAnimation {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("taczfixes", "blind_fire");
    private static final String RAISE = "blind_fire_raise";
    private static final String HOLD = "blind_fire_hold";
    private static final String LOWER = "blind_fire_lower";
    private static final String SHOOT = "blind_fire_shoot";
    private static final String SHOOT_RIGHT = "blind_fire_shoot_right";
    private static final int STANCE = 0;
    private static final int RECOIL = 1;
    private static final Map<Player, BlindFireAnimation> PLAYERS = new WeakHashMap<>();
    private static BedrockAnimationFile loaded;
    private static List<ObjectAnimation> clips = List.of();
    private static long frame;

    private final ResourceLocation gunId;
    private final Vector3f rootOffset = new Vector3f();
    private final Quaternionf rootRotation = new Quaternionf();
    private final Vector3f thirdPersonOffset = new Vector3f();
    private final Vector3f leftShoulder = new Vector3f();
    private final Vector3f rightShoulder = new Vector3f();
    private final CameraAnimationObject camera = new CameraAnimationObject();
    private final AnimationController controller = new AnimationController(clips, this::listener);
    private float armWeight;
    private float muzzleWeight;
    private boolean raising;
    private long sampledFrame = -1;
    private long gunFrame = -1;

    private BlindFireAnimation(ResourceLocation gunId) {
        this.gunId = gunId;
        controller.setBlending(RECOIL, true);
    }

    public static void beginFrame() {
        frame++;
    }

    public static void onShot(Player player) {
        if (!BlindFire.isActive(player)) return;
        BlindFireAnimation pose = sample(player);
        if (pose == null) return;
        // Blend from the previous shot on the same track, including when the kick reverses.
        boolean kickRight = pose.controller.containPrototype(SHOOT_RIGHT) && ThreadLocalRandom.current().nextBoolean();
        pose.controller.runAnimation(RECOIL, kickRight ? SHOOT_RIGHT : SHOOT, PlayType.PLAY_ONCE_STOP, 0.0167f);
    }

    public static BlindFireAnimation sample(Player player) {
        BlindFireAnimation pose = PLAYERS.get(player);
        if (pose == null && !BlindFire.isRequested(player)) return null;
        if (pose != null && pose.sampledFrame == frame) return pose;
        if (!BlindFire.canUse(player)) {
            PLAYERS.remove(player);
            return null;
        }
        BedrockAnimationFile file = ClientAssetsManager.INSTANCE.getBedrockAnimations(ID);
        if (file != loaded) {
            loaded = file;
            clips = file == null ? List.of() : Animations.createAnimationFromBedrock(file);
            for (String name : List.of(RAISE, HOLD, LOWER, SHOOT)) {
                if (clips.stream().noneMatch(clip -> name.equals(clip.name) && clip.getMaxEndTimeS() > 0f)) {
                    clips = List.of();
                    break;
                }
            }
            PLAYERS.clear();
            pose = null;
        }
        if (clips.isEmpty()) return null;
        var stack = player.getMainHandItem();
        ResourceLocation id = IGun.getIGunOrNull(stack).getGunId(stack);
        boolean active = BlindFire.isRequested(player);
        if (pose == null || !pose.gunId.equals(id)) {
            if (!active) {
                PLAYERS.remove(player);
                return null;
            }
            pose = new BlindFireAnimation(id);
            PLAYERS.put(player, pose);
        }
        pose.sampledFrame = frame;
        if (active != pose.raising) pose.changeStance(active);
        pose.controller.update();
        var stance = pose.controller.getAnimation(STANCE);
        if (!active && (stance == null || stance.isHolding() && !stance.isTransitioning())) {
            PLAYERS.remove(player);
            return null;
        }
        var recoil = pose.controller.getAnimation(RECOIL);
        if (recoil != null && recoil.isStopped() && !recoil.isTransitioning()) {
            pose.controller.removeAnimation(RECOIL);
        }
        return pose;
    }

    private void changeStance(boolean active) {
        raising = active;
        var previous = controller.getAnimation(STANCE);
        if (active) {
            controller.queueAnimation(STANCE, new ArrayDeque<>(List.of(
                    new AnimationPlan(RAISE, PlayType.PLAY_ONCE_HOLD, 0.08f),
                    new AnimationPlan(HOLD, PlayType.LOOP, 0f))));
        } else {
            controller.runAnimation(STANCE, LOWER, PlayType.PLAY_ONCE_HOLD, 0.08f);
        }
        // Reverse a partial lift at the matching height instead of travelling to the end pose first.
        if (previous == null || previous.getTransitionTo() == null) return;
        var next = previous.getTransitionTo();
        var lift = next.getAnimation().getChannels().get("third_person");
        if (lift == null || lift.isEmpty()) return;
        var height = lift.get(0);
        float start = 0f;
        float end = height.getEndTimeS();
        float current = -thirdPersonOffset.y;
        if (active ? current <= 0f : current >= height.getResult(0f)[1]) return;
        for (int i = 0; i < 9; i++) {
            float mid = (start + end) * 0.5f;
            if (active == (height.getResult(mid)[1] < current)) start = mid;
            else end = mid;
        }
        next.setProgressNs((long) (start * 1_000_000_000L));
    }

    public Vector3f thirdPersonOffset() {
        return thirdPersonOffset;
    }

    public float armWeight() {
        return Mth.clamp(armWeight, 0f, 1f);
    }

    public float barrelRoll() {
        return 2f * (float) Math.atan2(rootRotation.z, rootRotation.w);
    }

    public Quaternionf cameraRotation() {
        return camera.rotationQuaternion;
    }

    public void applyFirstPerson(BedrockGunModel model, PoseStack stack) {
        gunFrame = frame;
        // Align the rest bore, leaving the gun pack's animated recoil and moving parts intact.
        Matrix4f muzzle = new Matrix4f(stack.last().pose());
        List<BedrockPart> path = model.getMuzzleFlashPosPath();
        if (path != null && !path.isEmpty()) {
            for (BedrockPart part : path) appendRestPose(muzzle, part);
        } else if (model.getRootNode() != null) {
            appendRestPose(muzzle, model.getRootNode());
        } else {
            stack.translate(rootOffset.x, rootOffset.y, rootOffset.z);
            stack.mulPose(rootRotation);
            return;
        }
        Vector3f pivot = muzzle.getTranslation(new Vector3f());
        Vector3f bore = muzzle.transformDirection(new Vector3f(0f, 0f, -1f));
        if (!pivot.isFinite() || !bore.isFinite() || bore.lengthSquared() < 1e-8f) return;
        float weight = Mth.clamp(muzzleWeight, 0f, 1f);
        // TaCZ flips the model about Z. Convert the Bedrock layer to view space.
        Quaternionf rotation = new Quaternionf(-rootRotation.x, -rootRotation.y, rootRotation.z, rootRotation.w);
        // Some packs turn the flash locator sideways to orient a sprite.
        if (bore.normalize().z < -0.866f) {
            Quaternionf align = new Quaternionf().rotationTo(bore.x, bore.y, bore.z, 0f, 0f, -1f);
            rotation.mul(new Quaternionf().slerp(align, weight));
        }
        // The authored X/Y are relative to the firing axis once the lift is complete.
        // Move the common parent so hands, attachments, particles and tracer origin agree.
        Matrix4f transform = new Matrix4f().rotationAround(rotation, pivot.x, pivot.y, pivot.z)
                .translateLocal(-rootOffset.x - weight * pivot.x, -rootOffset.y - weight * pivot.y, rootOffset.z);
        stack.last().pose().mulLocal(transform);
        stack.last().normal().mulLocal(new Matrix3f().rotation(rotation));
    }

    private static void appendRestPose(Matrix4f matrix, BedrockPart part) {
        matrix.translate(part.x / 16f, part.y / 16f, part.z / 16f);
        if (part.zRot != 0f || part.yRot != 0f || part.xRot != 0f) {
            matrix.rotateZYX(part.zRot, part.yRot, part.xRot);
        }
    }

    /** Rotate the final arm matrix around the grip-corrected wrist in view space. */
    public static void alignArm(Player player, HumanoidArm arm, PoseStack stack) {
        BlindFireAnimation pose = PLAYERS.get(player);
        if (pose == null || pose.gunFrame != frame || pose.armWeight <= 0f) return;
        Matrix4f matrix = stack.last().pose();
        // Vanilla arms are symmetric about X (wide: ±6 px, slim: ±5.5 px).
        Vector3f localWrist = GripHandLocator.wristCenter(HumanoidArm.LEFT);
        if (arm == HumanoidArm.RIGHT) localWrist.x = -localWrist.x;
        Vector3f wrist = matrix.transformPosition(localWrist, new Vector3f());
        Vector3f axis = matrix.transformDirection(new Vector3f(0f, -1f, 0f));
        Vector3f target = new Vector3f(arm == HumanoidArm.LEFT ? pose.leftShoulder : pose.rightShoulder).sub(wrist);
        if (!axis.isFinite() || !target.isFinite() || axis.lengthSquared() < 1e-8f || target.lengthSquared() < 1e-8f) return;
        float reach = target.length() / (0.75f * axis.length());
        Quaternionf rotation = new Quaternionf().rotationTo(axis.normalize(), target.normalize());
        float weight = pose.armWeight();
        if (weight < 1f) rotation = new Quaternionf().slerp(rotation, weight);
        matrix.mulLocal(new Matrix4f().rotationAround(rotation, wrist.x, wrist.y, wrist.z));
        stack.last().normal().mulLocal(new Matrix3f().rotation(rotation));
        // Extend only until the full sleeve clears a screen edge. Long fore-ends
        // otherwise stretch the hand all the way to an invisible shoulder target.
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        if (projection.m33() == 0f) {
            // Both elbows can leave on the same side when the head is below the stock.
            float x = projection.m00();
            float y = projection.m11();
            float horizontal = Math.min(sleeveExit(matrix, wrist, x, 0f), sleeveExit(matrix, wrist, -x, 0f));
            float vertical = Math.min(sleeveExit(matrix, wrist, 0f, y), sleeveExit(matrix, wrist, 0f, -y));
            float exit = Math.min(horizontal, vertical);
            if (Float.isFinite(exit)) reach = exit;
        }
        float lengthScale = Mth.clamp(reach, 1f, 1.8f);
        if (lengthScale > 1f) {
            stack.translate(0f, localWrist.y, 0f);
            stack.scale(1f, Mth.lerp(weight, 1f, lengthScale), 1f);
            stack.translate(0f, -localWrist.y, 0f);
        }
    }

    private static float sleeveExit(Matrix4f matrix, Vector3f wrist, float x, float y) {
        // In view space the edge is x*X + y*Y + Z = 0. Project the sleeve's
        // two transverse axes onto its normal to include the farthest corner.
        Vector3f plane = new Vector3f(x, y, 1f);
        float distance = plane.dot(wrist);
        plane.mulTransposeDirection(matrix);
        float advance = -0.75f * plane.y;
        if (advance <= 1e-5f) return Float.POSITIVE_INFINITY;
        float margin = (2.3f / 16f) * (Math.abs(plane.x) + Math.abs(plane.z));
        return (margin - distance) / advance;
    }

    private AnimationListener listener(String node, ChannelType channel) {
        if ("camera".equals(node)) return camera.supplyListeners(node, channel);
        if (channel == ChannelType.TRANSLATION) {
            return switch (node) {
                case "root" -> translation(rootOffset, -1f);
                case "third_person" -> translation(thirdPersonOffset, -1f);
                case "left_shoulder" -> translation(leftShoulder, 1f);
                case "right_shoulder" -> translation(rightShoulder, 1f);
                default -> null;
            };
        }
        if (channel == ChannelType.SCALE) {
            return switch (node) {
                case "arm_ik" -> new Listener(channel, (values, blend) -> armWeight = values[0]);
                case "muzzle_axis" -> new Listener(channel, (values, blend) -> muzzleWeight = values[0]);
                default -> null;
            };
        }
        if (channel == ChannelType.ROTATION && "root".equals(node)) {
            return new Listener(channel, (values, blend) -> {
                Quaternionf result = blend ? new Quaternionf() : rootRotation;
                if (values.length == 4) result.set(values[0], values[1], values[2], values[3]);
                else MathUtil.toQuaternion(values[0], values[1], values[2], result);
                if (blend) rootRotation.mul(result);
            });
        }
        return null;
    }

    private static AnimationListener translation(Vector3f target, float ySign) {
        return new Listener(ChannelType.TRANSLATION, (values, blend) -> {
            if (blend) target.add(values[0], ySign * values[1], values[2]);
            else target.set(values[0], ySign * values[1], values[2]);
        });
    }

    @FunctionalInterface
    private interface Apply {
        void accept(float[] values, boolean blend);
    }

    private record Listener(ChannelType channel, Apply apply) implements AnimationListener {
        @Override
        public void update(float[] values, boolean blend) {
            apply.accept(values, blend);
        }

        @Override
        public float[] initialValue() {
            return channel == ChannelType.ROTATION ? new float[]{0, 0, 0, 1} : new float[3];
        }

        @Override
        public ChannelType getType() {
            return channel;
        }
    }
}
