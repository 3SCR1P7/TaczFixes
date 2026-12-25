package com.ssscript.taczfixes.client.util.dual;

import com.ssscript.taczfixes.client.mixin.MixinAnimationControllerAccessor;
import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.api.client.animation.ObjectAnimation;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.util.math.MathUtil;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Idle wrists and hand velocities are measured in the moving weapon's frame. */
final class GunGripProfile {
    private final AnimationController controller;
    private final float handOffset;
    private final TrackingRig rig;
    private ShellReloadPose.Loops loops;
    private final Contact trigger;
    private final Contact support;
    private final boolean freeAtRest;
    final boolean consumable;
    final boolean leftCarriesItem;
    private final HeldPart magazine;
    private final HeldPart spare;
    private final HeldPart separate;
    final com.ssscript.taczfixes.client.util.GripHandLocator.RemoteGrip remoteGrip =
            new com.ssscript.taczfixes.client.util.GripHandLocator.RemoteGrip();
    final PoseInertia.Position position = new PoseInertia.Position();
    final PoseInertia.Rotation rotation = new PoseInertia.Rotation();
    private long timestamp;

    GunGripProfile(AnimationController controller, float handOffset, TrackingRig rig, BedrockAnimatedModel model,
                   boolean consumable) {
        BedrockPart[] body = rig.bodyPath();
        this.rig = rig;
        this.consumable = consumable;
        this.controller = controller;
        this.handOffset = handOffset;
        ObjectAnimation idle = null;
        if (controller != null) {
            synchronized (controller) {
                var clips = ((MixinAnimationControllerAccessor) controller).dualWield$getPrototypes();
                idle = rig.idle(clips);
            }
        }
        leftCarriesItem = consumable && rig.leftCarriesItem(model, idle);
        Matrix4f reference = idle == null || body == null ? null : idleTransform(body, idle);
        if (usable(reference)) reference.invert();
        else reference = null;
        trigger = new Contact(reference, rig.rightHandPath(), idle, -handOffset);
        support = new Contact(reference, rig.leftHandPath(), idle, handOffset);
        separate = rig.separateWeapon() == null ? null : new HeldPart(rig.separateWeapon(), null);
        freeAtRest = separate == null && freeSupport(reference, idle);
        if (!(model instanceof BedrockGunModel gun) || separate != null) {
            magazine = spare = null;
            return;
        }
        BedrockPart mag = gun.getNode("magazine");
        if (mag == null) mag = gun.getNode("mag");
        BedrockPart[] magPath = TrackingRig.path(mag);
        Vector3f seat = reference == null || magPath == null ? null
                : new Matrix4f(reference).mul(idleTransform(magPath, idle)).getTranslation(new Vector3f());
        magazine = magazineBinding(magPath, seat);
        spare = magazineBinding(TrackingRig.path(gun.getAdditionalMagazineNode()), seat);
    }

    private HeldPart magazineBinding(BedrockPart[] path, Vector3f seat) {
        if (path == null || seat == null || !seat.isFinite()) return null;
        BedrockPart node = path[path.length - 1];
        if (rig.onBody(node) || inPath(node, rig.rightHandPath()) || inPath(node, rig.leftHandPath())) return null;
        return new HeldPart(path, seat);
    }

    private static boolean inPath(BedrockPart node, BedrockPart[] path) {
        if (path != null) for (BedrockPart part : path) if (part == node) return true;
        return false;
    }

    // Measure perpendicular distance in unscaled gun space. A long rifle can have widely
    // separated wrists while the forward wrist is still directly under the barrel.
    private boolean freeSupport(Matrix4f inverse, ObjectAnimation idle) {
        if (trigger.rest == null) return false;
        // A hidden (zero-scale) idle hand can still be animated during an action.
        if (support.rest == null) return true;
        Vector3f delta = new Vector3f(support.rest).sub(trigger.rest);
        if (rig.muzzle() == null) return delta.lengthSquared() > 0.65f * 0.65f;
        Vector3f barrel = new Matrix4f(inverse).mul(idleTransform(TrackingRig.path(rig.muzzle()), idle))
                .getTranslation(new Vector3f()).sub(trigger.rest);
        float length = barrel.length();
        if (length < 0.01f) return delta.lengthSquared() > 0.65f * 0.65f;
        barrel.div(length);
        delta.fma(-Mth.clamp(delta.dot(barrel), 0f, length), barrel);
        return delta.lengthSquared() > 0.43f * 0.43f;
    }

    boolean matches(AnimationController controller, float offset, TrackingRig rig, boolean consumable) {
        return this.controller == controller && handOffset == offset && this.rig == rig && this.consumable == consumable;
    }

    Vector3f idleTrigger(Matrix4f base) {
        // The item origin is the gun pack's third-person grip if no idle wrist is available.
        return trigger.idlePoint == null ? new Vector3f() : base.transformPosition(trigger.idlePoint, new Vector3f());
    }

    ShellReloadPose reload(BedrockGunModel model) {
        if (controller == null) return ShellReloadPose.NONE;
        if (loops == null) {
            synchronized (controller) {
                loops = new ShellReloadPose.Loops(((MixinAnimationControllerAccessor) controller).dualWield$getPrototypes(), rig);
            }
        }
        return ShellReloadPose.sample(controller, model, loops);
    }

    record Grips(Matrix4f body, Vector3f trigger, float right, float left, float supportMotion, HeldPart part,
                 Vector3f triggerMotion, Vector3f separateMotion) {}

    // A paired gun's idle hand spacing belongs to the first-person rig. Only transfer the
    // displacement from that hand's own rest point, including movement of its carrier.
    private static Vector3f palmMotion(Matrix4f base, Matrix4f palm, Vector3f idle) {
        if (idle == null || palm == null) return new Vector3f();
        Vector3f motion = palm.getTranslation(new Vector3f()).sub(base.transformPosition(idle, new Vector3f()));
        return motion.isFinite() ? motion : motion.zero();
    }

    Grips sample(Matrix4f base, Matrix4f body, Matrix4f right, Matrix4f left, float foregrip, float mounted,
                 ShellReloadPose reload, WeaponGaze.Action action, long now, boolean dual) {
        float dt = (now - timestamp) * 1e-9f;
        timestamp = now;
        Matrix4f inverse = usable(body) ? new Matrix4f(body).invert() : null;
        float rightWeight = trigger.update(inverse, right, 1f, dt);
        float leftWeight = freeAtRest || separate != null ? 0f : support.update(inverse, left, foregrip, dt);
        leftWeight = Math.max(mounted, leftWeight);
        // A shell loop may move the stationary wrist away from idle for the entire reload.
        if (reload.loadingHand() != ShellReloadPose.LoadingHand.UNKNOWN) {
            boolean rightLoads = reload.loadingHand() == ShellReloadPose.LoadingHand.RIGHT;
            rightWeight = Mth.lerp(reload.weight(), rightWeight, rightLoads ? 0f : 1f);
            leftWeight = Mth.lerp(reload.weight(), leftWeight, rightLoads ? 1f : 0f);
        }
        Vector3f point = inverse != null && trigger.rest != null
                ? body.transformPosition(trigger.rest, new Vector3f()) : null;
        HeldPart part = null;
        if (left != null && right != null) {
            if (separate != null) {
                part = separate;
                rightWeight = 1f;
                leftWeight = 0f;
            } else if (action == WeaponGaze.Action.RELOAD && inverse != null && reload.weight() == 0f) {
                if (magazine != null && magazine.sample(base, inverse, left, right)) part = magazine;
                if (spare != null && spare.sample(base, inverse, left, right)
                        && (part == null || spare.weight > part.weight)) part = spare;
            }
        }
        float motion = freeAtRest ? leftWeight : 1f;
        if (freeAtRest && left != null && inverse != null) {
            Vector3f hand = inverse.transformPosition(left.getTranslation(new Vector3f()));
            float departure = support.rest == null ? 1f : fade(hand.distance(support.rest), 0.08f, 0.32f);
            float proximity;
            if (rig.muzzle() == null && right != null) {
                // A knife and its sheath can move independently. Only take the second arm
                // out of its stride when the animated wrists actually come together.
                Vector3f main = inverse.transformPosition(right.getTranslation(new Vector3f()));
                proximity = 1f - fade(hand.distance(main), 0.3f, 0.55f);
            } else {
                proximity = 1f - fade(hand.distance(trigger.rest), 0.42f, 0.85f);
            }
            motion = Math.max(leftWeight, departure * Math.max(proximity, foregrip));
        }
        if (part != null) {
            part.prepare(base);
            if (!part.rightHand) motion = Math.max(motion, part.weight);
        }
        boolean split = part != null && part.weapon();
        return new Grips(body, point, rightWeight, leftWeight, motion, part,
                dual || split ? palmMotion(base, right, trigger.idlePoint) : null,
                split ? palmMotion(base, left, support.idlePoint) : null);
    }

    private static final class Contact {
        private final Vector3f idlePoint;
        private final Vector3f rest;
        private final Vector3f axis;
        private final Vector3f last = new Vector3f();
        private final Matrix4f local = new Matrix4f();
        private final Vector3f point = new Vector3f();
        private boolean initialized;
        private float weight;

        Contact(Matrix4f inverse, BedrockPart[] path, ObjectAnimation idle, float offset) {
            Matrix4f palm = null;
            if (idle != null && path != null) {
                palm = idleTransform(path, idle).rotateZ(Mth.PI).translate(offset, 0.625f, 0f);
            }
            idlePoint = usable(palm) ? palm.getTranslation(new Vector3f()) : null;
            if (inverse == null || idlePoint == null) palm = null;
            else palm.mulLocal(inverse);
            rest = usable(palm) ? palm.getTranslation(new Vector3f()) : null;
            axis = rest == null ? null : new Vector3f(palm.m10(), palm.m11(), palm.m12()).normalize();
        }

        float update(Matrix4f inverse, Matrix4f palm, float fallback, float dt) {
            if (rest == null || inverse == null || palm == null) {
                initialized = false;
                return palm == null ? 0f : fallback;
            }
            inverse.mul(palm, local);
            local.getTranslation(point);
            if (!point.isFinite()) {
                initialized = false;
                return fallback;
            }
            boolean continuous = initialized && dt > 0f && dt < 0.2f;
            float distance = point.distance(rest);
            float speed = continuous ? point.distance(last) / dt : 0f;
            last.set(point);
            float alignment = point.set(local.m10(), local.m11(), local.m12()).normalize().dot(axis);
            float orientation = Float.isFinite(alignment) ? fade(alignment, 0.1f, 0.9f) : 0f;
            float proximity = 1f - fade(distance, 0.035f, 0.235f);
            // Fast motion near the rest point (recoil or pump travel) is still a grip.
            float release = fade(speed, 0.6f, 3f) * fade(distance, 0.045f, 0.17f);
            float confidence = proximity * (0.65f + 0.35f * orientation) * (1f - 0.8f * release);
            float tau = confidence < weight ? 0.024f : 0.048f;
            weight = continuous ? Mth.lerp(1f - (float) Math.exp(-dt / tau), weight, confidence) : confidence;
            initialized = true;
            return weight;
        }
    }

    private static float fade(float value, float from, float to) {
        float t = Mth.clamp((value - from) / (to - from), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static boolean usable(Matrix4f matrix) {
        return matrix != null && matrix.isFinite() && Math.abs(matrix.determinant3x3()) > 1e-8f;
    }

    // Read the prototype without advancing the live runner or writing into the shared model.
    private static Matrix4f idleTransform(BedrockPart[] path, ObjectAnimation idle) {
        Matrix4f matrix = new Matrix4f();
        Quaternionf rotation = new Quaternionf();
        for (BedrockPart bone : path) {
            var channels = idle.getChannels().get(bone.name);
            float[] scale = null;
            rotation.identity();
            if (channels != null) {
                for (var channel : channels) {
                    if (channel.interpolator == null || channel.content.keyframeTimeS == null
                            || channel.content.keyframeTimeS.length == 0) continue;
                    float[] value = channel.getResult(0f);
                    if (value.length < 3) continue;
                    switch (channel.type) {
                        case TRANSLATION -> matrix.translate(value[0], -value[1], value[2]);
                        case SCALE -> scale = value;
                        case ROTATION -> {
                            if (value.length == 4) rotation.set(value[0], value[1], value[2], value[3]);
                            else MathUtil.toQuaternion(value[0], value[1], value[2], rotation);
                        }
                    }
                }
            }
            matrix.translate(bone.x / 16f, bone.y / 16f, bone.z / 16f)
                    .rotateZYX(bone.zRot, bone.yRot, bone.xRot).rotate(rotation);
            if (scale != null) matrix.scale(scale[0], scale[1], scale[2]);
        }
        return matrix;
    }
}
