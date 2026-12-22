package com.ssscript.taczfixes.client.util.dual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

public final class ThirdPersonPlayerAnimatorTransforms {
    private static final Api API = Api.load();
    private static final Pose IDENTITY = new Pose(new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(1f));

    private ThirdPersonPlayerAnimatorTransforms() {
    }

    public static Pose capture(LivingEntity entity, HumanoidArm arm) {
        if (API == null) {
            return Pose.identity();
        }
        try {
            Object animation = API.animation(entity);
            if (animation == null || !API.active(animation)) {
                return Pose.identity();
            }

            String side = arm == HumanoidArm.LEFT ? "left" : "right";
            Vector3f bend = API.isBendEnabled()
                    ? API.transform(animation, side + "Arm", "BEND", 0.0F, 0.0F, 0.0F)
                    : new Vector3f();
            Vector3f position = API.transform(animation, side + "Item", "POSITION", 0.0F, 0.0F, 0.0F);
            Vector3f rotation = API.transform(animation, side + "Item", "ROTATION", 0.0F, 0.0F, 0.0F);
            Vector3f scale = API.transform(animation, side + "Item", "SCALE", 1.0F, 1.0F, 1.0F);
            return new Pose(bend, position, rotation, scale);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return Pose.identity();
        }
    }

    public static void applyArmBend(Pose pose, PoseStack poseStack) {
        if (pose == IDENTITY || pose.bend.y == 0f) return;
        Vector3f bend = pose.bend;
        float axisAngle = -bend.x;
        Vector3f axis = new Vector3f((float) Math.cos(axisAngle), 0.0F, (float) Math.sin(axisAngle));
        poseStack.translate(0.0F, 0.25F, 0.0F);
        poseStack.mulPose(new Quaternionf().rotateAxis(bend.y, axis));
        poseStack.translate(0.0F, -0.25F, 0.0F);
    }

    public static void applyHeldItem(Pose pose, PoseStack poseStack) {
        if (pose == IDENTITY) return;
        Vector3f scale = pose.itemScale;
        Vector3f position = pose.itemPosition;
        Vector3f rotation = pose.itemRotation;
        poseStack.scale(scale.x, scale.y, scale.z);
        poseStack.translate(position.x / 16.0F, position.y / 16.0F, position.z / 16.0F);
        poseStack.mulPose(Axis.ZP.rotation(rotation.z));
        poseStack.mulPose(Axis.YP.rotation(rotation.y));
        poseStack.mulPose(Axis.XP.rotation(rotation.x));
    }

    public record Pose(Vector3f bend, Vector3f itemPosition, Vector3f itemRotation, Vector3f itemScale) {
        public Pose {
            bend = new Vector3f(bend);
            itemPosition = new Vector3f(itemPosition);
            itemRotation = new Vector3f(itemRotation);
            itemScale = new Vector3f(itemScale);
        }

        @Override
        public Vector3f bend() {
            return new Vector3f(bend);
        }

        public Vector3f itemPosition() {
            return new Vector3f(itemPosition);
        }

        public Vector3f itemRotation() {
            return new Vector3f(itemRotation);
        }

        public Vector3f itemScale() {
            return new Vector3f(itemScale);
        }

        public Matrix4f bendMatrix() {
            if (bend.y == 0f) return new Matrix4f();
            float axisAngle = -bend.x;
            Vector3f axis = new Vector3f((float) Math.cos(axisAngle), 0.0F, (float) Math.sin(axisAngle));
            return new Matrix4f().translate(0.0F, 0.25F, 0.0F)
                    .rotate(new Quaternionf().rotateAxis(bend.y, axis))
                    .translate(0.0F, -0.25F, 0.0F);
        }

        public Matrix4f itemMatrix() {
            Vector3f scale = itemScale();
            Vector3f position = itemPosition();
            Vector3f rotation = itemRotation();
            return new Matrix4f().scale(scale.x, scale.y, scale.z)
                    .translate(position.x / 16.0F, position.y / 16.0F, position.z / 16.0F)
                    .rotate(Axis.ZP.rotation(rotation.z))
                    .rotate(Axis.YP.rotation(rotation.y))
                    .rotate(Axis.XP.rotation(rotation.x));
        }

        private static Pose identity() {
            return IDENTITY;
        }
    }

    private static final class Api {
        private final Class<?> playerType;
        private final Map<String, Object> transforms = new HashMap<>();
        private final Method animationMethod;
        private final Method activeMethod;
        private final Method transformMethod;
        private final Method bendEnabledMethod;
        private final Method getX;
        private final Method getY;
        private final Method getZ;
        private final Constructor<?> vectorConstructor;

        private Api(Class<?> playerType, Class<?> transformType,
                    Method animationMethod, Method activeMethod, Method transformMethod,
                    Method bendEnabledMethod, Method getX, Method getY, Method getZ,
                    Constructor<?> vectorConstructor) {
            this.playerType = playerType;
            for (Object type : transformType.getEnumConstants()) {
                transforms.put(((Enum<?>) type).name(), type);
            }
            this.animationMethod = animationMethod;
            this.activeMethod = activeMethod;
            this.transformMethod = transformMethod;
            this.bendEnabledMethod = bendEnabledMethod;
            this.getX = getX;
            this.getY = getY;
            this.getZ = getZ;
            this.vectorConstructor = vectorConstructor;
        }

        private static Api load() {
            try {
                ClassLoader loader = ThirdPersonPlayerAnimatorTransforms.class.getClassLoader();
                Class<?> player = Class.forName("dev.kosmx.playerAnim.impl.IAnimatedPlayer", false, loader);
                Class<?> processor = Class.forName("dev.kosmx.playerAnim.core.impl.AnimationProcessor", false, loader);
                Class<?> transform = Class.forName("dev.kosmx.playerAnim.api.TransformType", false, loader);
                Class<?> vector = Class.forName("dev.kosmx.playerAnim.core.util.Vec3f", false, loader);
                Method bend = null;
                try {
                    bend = Class.forName("dev.kosmx.playerAnim.impl.Helper", false, loader).getMethod("isBendEnabled");
                } catch (ReflectiveOperationException | LinkageError ignored) {
                    // Held-item transforms are independent of the optional bend implementation.
                }
                if (!transform.isEnum()) return null;
                return new Api(player, transform,
                        player.getMethod("playerAnimator_getAnimation"),
                        processor.getMethod("isActive"),
                        processor.getMethod("get3DTransform", String.class, transform, vector),
                        bend,
                        vector.getMethod("getX"), vector.getMethod("getY"), vector.getMethod("getZ"),
                        vector.getConstructor(float.class, float.class, float.class));
            } catch (ReflectiveOperationException | LinkageError exception) {
                return null;
            }
        }

        private Object animation(LivingEntity entity) throws ReflectiveOperationException {
            return playerType.isInstance(entity) ? animationMethod.invoke(entity) : null;
        }

        private boolean active(Object animation) throws ReflectiveOperationException {
            return (Boolean) activeMethod.invoke(animation);
        }

        private boolean isBendEnabled() {
            if (bendEnabledMethod == null) return false;
            try {
                return (Boolean) bendEnabledMethod.invoke(null);
            } catch (ReflectiveOperationException | LinkageError exception) {
                return false;
            }
        }

        private Vector3f transform(Object animation, String part, String transformName,
                                   float x, float y, float z) throws ReflectiveOperationException {
            Object type = transforms.get(transformName);
            if (type == null) return new Vector3f(x, y, z);
            Object fallback = vectorConstructor.newInstance(x, y, z);
            Object value = transformMethod.invoke(animation, part, type, fallback);
            if (value == null) return new Vector3f(x, y, z);
            Vector3f result = new Vector3f(((Number) getX.invoke(value)).floatValue(),
                    ((Number) getY.invoke(value)).floatValue(), ((Number) getZ.invoke(value)).floatValue());
            return result.isFinite() ? result : new Vector3f(x, y, z);
        }
    }
}
