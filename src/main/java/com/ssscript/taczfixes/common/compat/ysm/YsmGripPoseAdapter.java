package com.ssscript.taczfixes.common.compat.ysm;

import com.ssscript.taczfixes.client.util.dual.ThirdPersonAnimationTracker;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Retargets the animated gun grip onto YSM's shoulder, elbow and wrist chain. */
public final class YsmGripPoseAdapter {
    private static final String[] RIGHT_CHAIN = {"rightHandBones", "oo0OoO00oOoo000O0000o0oo"};
    private static final String[] LEFT_CHAIN = {"leftHandBones", "OOOOo0O0oO0OOo0O0O0Oo0O0"};
    private static final ConcurrentMap<Class<?>, ChainAccess> CHAINS = new ConcurrentHashMap<>();
    private static final ClassValue<BoneAccess> BONES = new ClassValue<>() {
        @Override
        protected BoneAccess computeValue(Class<?> type) {
            return new BoneAccess(type);
        }
    };
    private static final Map<Object, Map<Object, AppliedRotation>> APPLIED =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<IdentityHashMap<Object, HeldState>> HELD =
            ThreadLocal.withInitial(IdentityHashMap::new);
    private static final ThreadLocal<Deque<TrackingFrame>> FRAMES = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ClassValue<Method> MODEL_ACCESS = new ClassValue<>() {
        @Override
        protected Method computeValue(Class<?> type) {
            return find(type, "getCurrentModel", "OOOoOO000000o0o0oOooo0o0");
        }
    };

    private YsmGripPoseAdapter() {
    }

    public static void beginTracking(Object model) {
        if (model == null) {
            return;
        }
        Deque<TrackingFrame> frames = FRAMES.get();
        boolean nested = frames.stream().anyMatch(frame -> frame.model() == model);
        Map<Object, AppliedRotation> previous = appliedFor(model, false);
        if (previous != null) {
            previous = new java.util.IdentityHashMap<>(previous);
            for (Object bone : previous.keySet()) {
                restoreSafely(model, bone, false);
            }
            APPLIED.remove(model);
        }
        frames.push(new TrackingFrame(model, nested ? previous : null));
    }

    public static boolean beginHeld(Object animatable) {
        Object model = model(animatable);
        Map<Object, AppliedRotation> applied = model == null ? null : appliedFor(model, false);
        if (applied == null || applied.isEmpty()) {
            return false;
        }
        IdentityHashMap<Object, HeldState> held = HELD.get();
        HeldState state = held.get(model);
        if (state != null) {
            state.depth++;
            return true;
        }
        ArrayList<Object> bones = new ArrayList<>(applied.keySet());
        for (Object bone : bones) {
            restoreSafely(model, bone, false);
        }
        held.put(model, new HeldState(bones));
        return true;
    }

    public static void endHeld(Object animatable) {
        Object model = model(animatable);
        if (model == null) {
            return;
        }
        IdentityHashMap<Object, HeldState> held = HELD.get();
        HeldState state = held.get(model);
        if (state == null || --state.depth > 0) {
            return;
        }
        for (Object bone : state.bones) {
            reapply(model, bone);
        }
        held.remove(model);
        if (held.isEmpty()) {
            HELD.remove();
        }
    }

    public static void endTracking(Object animatable) {
        Object model = model(animatable);
        if (model == null) {
            return;
        }
        Deque<TrackingFrame> frames = FRAMES.get();
        TrackingFrame frame = frames.peek();
        if (frame == null || frame.model() != model) {
            return;
        }
        frames.pop();
        Map<Object, AppliedRotation> applied = appliedFor(model, false);
        if (applied != null) {
            for (Object bone : new ArrayList<>(applied.keySet())) {
                restoreSafely(model, bone, true);
            }
        }
        if (frame.suspended() != null && !frame.suspended().isEmpty()) {
            for (Map.Entry<Object, AppliedRotation> entry : frame.suspended().entrySet()) {
                reapply(model, entry.getKey(), entry.getValue());
            }
        }
        if (frames.isEmpty()) {
            FRAMES.remove();
        }
        IdentityHashMap<Object, HeldState> held = HELD.get();
        held.remove(model);
        if (held.isEmpty()) {
            HELD.remove();
        }
    }

    public static void apply(Object model, LivingEntity entity, Object head) {
        if (model == null || entity == null) {
            return;
        }
        ThirdPersonAnimationTracker.beginYsmGaze(entity);
        var rightTarget = ThirdPersonAnimationTracker.ysmHandTarget(entity, HumanoidArm.RIGHT);
        var leftTarget = ThirdPersonAnimationTracker.ysmHandTarget(entity, HumanoidArm.LEFT);
        if (rightTarget == null && leftTarget == null) {
            return;
        }
        // Both hands use the same pre-IK gun anchor, including a supporting hand reaching for the magazine.
        ArmChain right = rightTarget != null || (leftTarget != null && leftTarget.sourceArm() == HumanoidArm.RIGHT)
                ? prepareArm(model, HumanoidArm.RIGHT) : null;
        ArmChain left = leftTarget != null || (rightTarget != null && rightTarget.sourceArm() == HumanoidArm.LEFT)
                ? prepareArm(model, HumanoidArm.LEFT) : null;
        if (head != null) {
            includeFocus(entity, head, right, rightTarget);
            includeFocus(entity, head, left, leftTarget);
        }
        applyTarget(model, entity, right, rightTarget, right, left);
        applyTarget(model, entity, left, leftTarget, right, left);
    }

    private static ArmChain prepareArm(Object model, HumanoidArm arm) {
        List<?> chainForRollback = null;
        try {
            Method getter = CHAINS.computeIfAbsent(model.getClass(), ChainAccess::new)
                    .forArm(arm);
            Object rawChain = getter.invoke(model);
            if (!(rawChain instanceof List<?> chain) || chain.size() < 4 || chain.size() > 64) {
                return null;
            }
            chainForRollback = chain;
            int shoulder = namedIndex(chain, arm == HumanoidArm.RIGHT ? "RightArm" : "LeftArm");
            int elbow = namedIndex(chain, arm == HumanoidArm.RIGHT ? "RightForeArm" : "LeftForeArm");
            int wrist = namedIndex(chain, arm == HumanoidArm.RIGHT ? "RightHand" : "LeftHand");
            int locator = namedIndex(chain, arm == HumanoidArm.RIGHT ? "RightHandLocator" : "LeftHandLocator");
            if (shoulder < 0 || elbow <= shoulder || wrist <= elbow || locator != chain.size() - 1) {
                return null;
            }
            for (int index : new int[]{shoulder, elbow, wrist}) {
                restore(model, chain.get(index), true);
            }

            Matrix4f[] frames = frames(chain);
            Matrix4f locatorFrame = frames[locator];
            if (!valid(locatorFrame) || !valid(frames[shoulder]) || !valid(frames[elbow])
                    || !valid(frames[wrist])) {
                return null;
            }
            return new ArmChain(chain, frames, shoulder, elbow, wrist, locatorFrame);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            rollback(model, chainForRollback, arm == HumanoidArm.RIGHT ? "Right" : "Left");
            return null;
        }
    }

    private static Matrix4f weaponAnchor(ArmChain source) {
        return new Matrix4f(source.locator()).translate(0.0F, -0.0625F, -0.1F).rotateX(-Mth.HALF_PI);
    }

    private static void includeFocus(LivingEntity entity, Object head, ArmChain arm,
                                     ThirdPersonAnimationTracker.YsmHandTarget target) {
        if (arm == null || target == null || target.focus() == null) return;
        try {
            Vector3f point = weaponAnchor(arm).transformPosition(target.focus(), new Vector3f());
            // Undo the common torso transform before comparing with the head's model-space pivot.
            if (arm.shoulder() > 0) {
                int parent = arm.shoulder() - 1;
                Object bone = arm.chain().get(parent);
                Vector3f pivot = BONES.get(bone.getClass()).pivot(bone).div(16f);
                new Matrix4f(arm.frames()[parent]).invert().transformPosition(point).add(pivot);
            }
            BoneAccess access = BONES.get(head.getClass());
            Vector3f eye = access.pivot(head).add(access.position(head).mul(-1f, 1f, 1f)).add(0f, 4f, 0f).div(16f);
            point.sub(eye).mul(-1f, -1f, 1f);
            ThirdPersonAnimationTracker.includeYsmTarget(entity, target.sourceArm(), point);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Custom head rigs without a readable pivot still receive camera motion.
        }
    }

    private static void applyTarget(Object model, LivingEntity entity, ArmChain arm,
                                    ThirdPersonAnimationTracker.YsmHandTarget target,
                                    ArmChain right, ArmChain left) {
        if (arm == null || target == null) {
            return;
        }
        ArmChain source = target.sourceArm() == HumanoidArm.RIGHT ? right : left;
        if (source == null) {
            return;
        }
        try {
            Matrix4f anchor = weaponAnchor(source);
            Matrix4f targetLocator = targetLocator(anchor.mul(target.palm())
                    .rotateZ((float) -Math.PI), arm.locator());
            if (targetLocator == null) {
                return;
            }
            Vector3f requested = target.carriesPart() ? targetLocator.getTranslation(new Vector3f()) : null;
            Matrix4f targetWrist = targetLocator.mul(new Matrix4f(arm.locator()).invert())
                    .mul(arm.frames()[arm.wrist()]);
            if (!valid(targetWrist)) {
                return;
            }
            if (solve(model, arm.chain(), arm.frames(), arm.shoulder(), arm.elbow(), arm.wrist(), targetWrist)) {
                if (requested != null) {
                    Matrix4f[] solved = frames(arm.chain());
                    Vector3f actual = solved[solved.length - 1].getTranslation(new Vector3f());
                    ThirdPersonAnimationTracker.followYsmHand(entity, target.sourceArm(), arm == source,
                            weaponAnchor(source), actual.sub(requested));
                }
                return;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
        }
        rollback(model, arm.chain(), arm.shoulder(), arm.elbow(), arm.wrist());
    }

    private record ArmChain(List<?> chain, Matrix4f[] frames, int shoulder, int elbow, int wrist, Matrix4f locator) {
    }

    private static void rollback(Object model, List<?> chain, String side) {
        if (chain == null) {
            return;
        }
        try {
            rollback(model, chain,
                    namedIndex(chain, side + "Arm"),
                    namedIndex(chain, side + "ForeArm"),
                    namedIndex(chain, side + "Hand"));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private static void rollback(Object model, List<?> chain, int shoulder, int elbow, int wrist) {
        if (chain == null) {
            return;
        }
        for (int index : new int[]{shoulder, elbow, wrist}) {
            if (index >= 0 && index < chain.size()) {
                try {
                    restore(model, chain.get(index), true);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
    }

    private static boolean solve(Object model, List<?> chain, Matrix4f[] frames, int shoulder, int elbow, int wrist,
                                 Matrix4f targetWrist) throws ReflectiveOperationException {
        Vector3f shoulderPosition = frames[shoulder].getTranslation(new Vector3f());
        Vector3f elbowPosition = frames[elbow].getTranslation(new Vector3f());
        Vector3f wristPosition = frames[wrist].getTranslation(new Vector3f());
        Vector3f targetPosition = targetWrist.getTranslation(new Vector3f());
        float upperLength = shoulderPosition.distance(elbowPosition);
        float lowerLength = elbowPosition.distance(wristPosition);
        Vector3f direction = targetPosition.sub(shoulderPosition, new Vector3f());
        float distance = direction.length();
        if (!finite(direction) || !Float.isFinite(distance) || distance < 1.0E-5F
                || upperLength < 1.0E-5F || lowerLength < 1.0E-5F) {
            return false;
        }
        direction.div(distance);
        float reach = Math.min(upperLength + lowerLength - 1.0E-5F,
                Math.max(Math.abs(upperLength - lowerLength) + 1.0E-5F, distance));
        Vector3f currentAxis = elbowPosition.sub(shoulderPosition, new Vector3f()).normalize();
        Vector3f bend = elbowPosition.sub(shoulderPosition, new Vector3f());
        bend.fma(-bend.dot(currentAxis), currentAxis);
        if (bend.lengthSquared() < 1.0E-8F) {
            frames[shoulder].transformDirection(new Vector3f(0.0F, 0.0F, 1.0F), bend);
            bend.fma(-bend.dot(currentAxis), currentAxis);
        }
        if (bend.lengthSquared() < 1.0E-8F) {
            frames[shoulder].transformDirection(new Vector3f(1.0F, 0.0F, 0.0F), bend);
            bend.fma(-bend.dot(currentAxis), currentAxis);
        }
        if (bend.lengthSquared() < 1.0E-8F) {
            return false;
        }
        bend.normalize();
        Vector3f bendAxis = currentAxis.cross(direction, new Vector3f());
        float bendAxisLength = bendAxis.length();
        if (bendAxisLength > 1.0E-6F) {
            float angle = (float) Math.atan2(bendAxisLength,
                    Mth.clamp(currentAxis.dot(direction), -1.0F, 1.0F));
            bend.rotateAxis(angle, bendAxis.x / bendAxisLength, bendAxis.y / bendAxisLength,
                    bendAxis.z / bendAxisLength);
        }
        bend.fma(-bend.dot(direction), direction);
        if (bend.lengthSquared() < 1.0E-8F) {
            return false;
        }
        bend.normalize();
        float along = (upperLength * upperLength - lowerLength * lowerLength + reach * reach)
                / (2.0F * reach);
        float across = (float) Math.sqrt(Math.max(0.0F, upperLength * upperLength - along * along));
        Vector3f targetElbow = new Vector3f(shoulderPosition).fma(along, direction).fma(across, bend);
        Vector3f targetReach = new Vector3f(shoulderPosition).fma(reach, direction);

        rotateJoint(model, chain.get(shoulder), frames, shoulder,
                elbowPosition.sub(shoulderPosition, new Vector3f()),
                targetElbow.sub(shoulderPosition, new Vector3f()));
        Matrix4f[] elbowFrames = frames(chain);
        Vector3f currentElbow = elbowFrames[elbow].getTranslation(new Vector3f());
        Vector3f currentWrist = elbowFrames[wrist].getTranslation(new Vector3f());
        rotateJoint(model, chain.get(elbow), elbowFrames, elbow,
                currentWrist.sub(currentElbow, new Vector3f()),
                targetReach.sub(currentElbow, new Vector3f()));
        Matrix4f[] wristFrames = frames(chain);
        Quaternionf targetRotation = orientation(targetWrist);
        Quaternionf parentRotation = wrist == 0 ? new Quaternionf() : orientation(wristFrames[wrist - 1]);
        setRotation(model, chain.get(wrist), new Quaternionf(parentRotation).invert().mul(targetRotation).normalize());
        return true;
    }

    private static void rotateJoint(Object model, Object bone, Matrix4f[] frames, int index, Vector3f currentDirection,
                                    Vector3f targetDirection) throws ReflectiveOperationException {
        if (currentDirection.lengthSquared() < 1.0E-10F || targetDirection.lengthSquared() < 1.0E-10F) {
            throw new IllegalArgumentException("Degenerate YSM arm segment");
        }
        Quaternionf currentWorld = orientation(frames[index]);
        Quaternionf delta = new Quaternionf().rotationTo(currentDirection.normalize(), targetDirection.normalize());
        Quaternionf targetWorld = delta.mul(currentWorld).normalize();
        Quaternionf parent = index == 0 ? new Quaternionf() : orientation(frames[index - 1]);
        setRotation(model, bone, new Quaternionf(parent).invert().mul(targetWorld).normalize());
    }

    private static Matrix4f[] frames(List<?> chain) throws ReflectiveOperationException {
        Matrix4f current = new Matrix4f();
        Matrix4f[] result = new Matrix4f[chain.size()];
        for (int index = 0; index < chain.size(); index++) {
            Object bone = chain.get(index);
            BoneAccess access = BONES.get(bone.getClass());
            Vector3f position = access.position(bone).div(16.0F);
            Vector3f pivot = access.pivot(bone).div(16.0F);
            Vector3f rotation = access.rotation(bone);
            Vector3f scale = access.scale(bone);
            boolean hiddenLocator = index == chain.size() - 1 && scale.lengthSquared() <= 1.0E-10F;
            if (!finite(position) || !finite(pivot) || !finite(rotation) || !finite(scale)
                    || !hiddenLocator && (scale.x <= 1.0E-6F || scale.y <= 1.0E-6F || scale.z <= 1.0E-6F)
                    || !hiddenLocator && (Math.abs(scale.x - scale.y) > 1.0E-4F
                    || Math.abs(scale.x - scale.z) > 1.0E-4F)) {
                throw new IllegalArgumentException("Unsupported YSM arm bone transform");
            }
            current.translate(-position.x, position.y, position.z).translate(pivot)
                    .rotateZYX(rotation.z, rotation.y, rotation.x);
            if (!hiddenLocator) {
                current.scale(scale);
            }
            result[index] = new Matrix4f(current);
            if (index < chain.size() - 1) {
                current.translate(-pivot.x, -pivot.y, -pivot.z);
            }
        }
        return result;
    }

    private static Matrix4f targetLocator(Matrix4f target, Matrix4f reference) {
        Vector3f up = target.getColumn(1, new Vector3f());
        Vector3f side = target.getColumn(0, new Vector3f());
        if (!finite(up) || !finite(side) || up.lengthSquared() < 1.0E-8F) {
            return null;
        }
        up.normalize();
        side.fma(-side.dot(up), up);
        if (side.lengthSquared() < 1.0E-8F) {
            return null;
        }
        side.normalize();
        Vector3f forward = side.cross(up, new Vector3f()).normalize();
        float scale = reference.getColumn(0, new Vector3f()).length();
        if (!Float.isFinite(scale) || scale < 1.0E-6F) {
            return null;
        }
        return new Matrix4f().m00(side.x * scale).m01(side.y * scale).m02(side.z * scale)
                .m10(up.x * scale).m11(up.y * scale).m12(up.z * scale)
                .m20(forward.x * scale).m21(forward.y * scale).m22(forward.z * scale)
                .m30(target.m30()).m31(target.m31()).m32(target.m32());
    }

    private static void setRotation(Object model, Object bone, Quaternionf rotation) throws ReflectiveOperationException {
        Matrix4f matrix = new Matrix4f().rotation(rotation);
        float cosY = (float) Math.sqrt(matrix.m00() * matrix.m00() + matrix.m01() * matrix.m01());
        float y = (float) Math.atan2(-matrix.m02(), cosY);
        float x = cosY > 1.0E-6F ? (float) Math.atan2(matrix.m12(), matrix.m22())
                : (float) Math.atan2(-matrix.m21(), matrix.m11());
        float z = cosY > 1.0E-6F ? (float) Math.atan2(matrix.m01(), matrix.m00()) : 0.0F;
        Vector3f target = new Vector3f(x, y, z);
        BoneAccess access = BONES.get(bone.getClass());
        Vector3f base = access.rotation(bone);
        access.setRotation(bone, target);
        appliedFor(model, true).put(bone, new AppliedRotation(base, target, target.sub(base, new Vector3f())));
    }

    private static void restore(Object model, Object bone, boolean remove) throws ReflectiveOperationException {
        Map<Object, AppliedRotation> applied = appliedFor(model, false);
        AppliedRotation previous = applied == null ? null : applied.get(bone);
        if (previous == null) {
            return;
        }
        BoneAccess access = BONES.get(bone.getClass());
        Vector3f current = access.rotation(bone);
        if (close(current, previous.target())) {
            access.setRotation(bone, previous.base());
        }
        if (remove && applied != null) {
            applied.remove(bone);
            if (applied.isEmpty()) {
                APPLIED.remove(model);
            }
        }
    }

    private static void restoreSafely(Object model, Object bone, boolean remove) {
        try {
            restore(model, bone, remove);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
    }

    private static void reapply(Object model, Object bone) {
        Map<Object, AppliedRotation> applied = appliedFor(model, false);
        AppliedRotation rotation = applied == null ? null : applied.get(bone);
        reapply(model, bone, rotation);
    }

    private static void reapply(Object model, Object bone, AppliedRotation rotation) {
        if (rotation == null) {
            return;
        }
        try {
            BoneAccess access = BONES.get(bone.getClass());
            Vector3f current = access.rotation(bone);
            if (close(current, rotation.base())) {
                access.setRotation(bone, rotation.target());
                appliedFor(model, true).put(bone, rotation);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private static Object model(Object animatable) {
        if (animatable == null) {
            return null;
        }
        try {
            return MODEL_ACCESS.get(animatable.getClass()).invoke(animatable);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static Map<Object, AppliedRotation> appliedFor(Object model, boolean create) {
        synchronized (APPLIED) {
            Map<Object, AppliedRotation> applied = APPLIED.get(model);
            if (applied == null && create) {
                applied = new WeakHashMap<>();
                APPLIED.put(model, applied);
            }
            return applied;
        }
    }

    private static int namedIndex(List<?> chain, String name) throws ReflectiveOperationException {
        int found = -1;
        for (int index = 0; index < chain.size(); index++) {
            Object bone = chain.get(index);
            if (name.equals(BONES.get(bone.getClass()).name.invoke(bone))) {
                if (found >= 0) {
                    return -1;
                }
                found = index;
            }
        }
        return found;
    }

    private static Quaternionf orientation(Matrix4f matrix) {
        return matrix.getUnnormalizedRotation(new Quaternionf()).normalize();
    }

    private static boolean valid(Matrix4f matrix) {
        if (matrix == null || !matrix.isFinite() || !Float.isFinite(matrix.determinant())
                || matrix.determinant() <= 1.0E-8F) {
            return false;
        }
        return Math.abs(matrix.m03()) < 1.0E-6F && Math.abs(matrix.m13()) < 1.0E-6F
                && Math.abs(matrix.m23()) < 1.0E-6F && Math.abs(matrix.m33() - 1.0F) < 1.0E-6F;
    }

    private static boolean finite(Vector3f value) {
        return value.isFinite() && Float.isFinite(value.lengthSquared());
    }

    private static boolean close(Vector3f first, Vector3f second) {
        return Math.abs(first.x - second.x) < 1.0E-5F && Math.abs(first.y - second.y) < 1.0E-5F
                && Math.abs(first.z - second.z) < 1.0E-5F;
    }

    private static Method find(Class<?> type, String... names) {
        for (String name : names) {
            try {
                return type.getMethod(name);
            } catch (NoSuchMethodException ignored) {
            }
        }
        throw new IllegalArgumentException("Unsupported YSM 2.6.5 member on " + type.getName());
    }

    private record ChainAccess(Method right, Method left) {
        private ChainAccess(Class<?> type) {
            this(find(type, RIGHT_CHAIN), find(type, LEFT_CHAIN));
        }

        private Method forArm(HumanoidArm arm) {
            return arm == HumanoidArm.RIGHT ? right : left;
        }
    }

    private record AppliedRotation(Vector3f base, Vector3f target, Vector3f delta) {
    }

    private record TrackingFrame(Object model, Map<Object, AppliedRotation> suspended) {
    }

    private static final class HeldState {
        private final List<Object> bones;
        private int depth = 1;

        private HeldState(List<Object> bones) {
            this.bones = bones;
        }
    }

    private static final class BoneAccess {
        private final Method name;
        private final Method[] rotation;
        private final Method[] position;
        private final Method[] scale;
        private final Method[] pivot;
        private final Method[] rotationSetters;

        private BoneAccess(Class<?> type) {
            name = find(type, "getName", "oOOo0Ooo0oOoo0O0OOOOo0oo");
            rotation = new Method[]{find(type, "getRotationX", "Oo0Oo0o00O00Oo0OOoOOoooo"),
                    find(type, "getRotationY", "o0OOooo0o0OO00OoOOOo0o0O"),
                    find(type, "getRotationZ", "O00OOOooOoooOoo0o0o0oO0O")};
            position = new Method[]{find(type, "getPositionX", "oOOOo0OOO0ooooo0O00OO0o0"),
                    find(type, "getPositionY", "OOOOo0O0oO0OOo0O0O0Oo0O0"),
                    find(type, "getPositionZ", "Ooooo0oooO0oooOOOoO0000O")};
            scale = new Method[]{find(type, "getScaleX", "oo0OoO00oOoo000O0000o0oo"),
                    find(type, "getScaleY", "oooooooOOoOOoO00OooOo00O"),
                    find(type, "getScaleZ", "Oo00o0OooOOo0ooOoo0oO0o0")};
            pivot = new Method[]{find(type, "getPivotX", "o0OOO0o0o0OOo000oO00o00O"),
                    find(type, "getPivotY", "O0OooOo0oOOoOoOoOooO000o"),
                    find(type, "getPivotZ", "ooOO000o0O0OOOoO0Oo0o0Oo")};
            rotationSetters = new Method[]{setter(type, "setRotationX", "Oo0Oo0o00O00Oo0OOoOOoooo"),
                    setter(type, "setRotationY", "o0OOooo0o0OO00OoOOOo0o0O"),
                    setter(type, "setRotationZ", "O00OOOooOoooOoo0o0o0oO0O")};
        }

        private Vector3f rotation(Object bone) throws ReflectiveOperationException { return read(bone, rotation); }
        private Vector3f position(Object bone) throws ReflectiveOperationException { return read(bone, position); }
        private Vector3f scale(Object bone) throws ReflectiveOperationException { return read(bone, scale); }
        private Vector3f pivot(Object bone) throws ReflectiveOperationException { return read(bone, pivot); }
        private Vector3f read(Object bone, Method[] methods) throws ReflectiveOperationException {
            return new Vector3f(number(methods[0], bone), number(methods[1], bone), number(methods[2], bone));
        }
        private void setRotation(Object bone, Vector3f value) throws ReflectiveOperationException {
            rotationSetters[0].invoke(bone, value.x);
            rotationSetters[1].invoke(bone, value.y);
            rotationSetters[2].invoke(bone, value.z);
        }
        private static float number(Method method, Object bone) throws ReflectiveOperationException {
            return ((Number) method.invoke(bone)).floatValue();
        }
        private static Method setter(Class<?> type, String... names) {
            for (String name : names) {
                try {
                    return type.getMethod(name, float.class);
                } catch (NoSuchMethodException ignored) {
                }
            }
            throw new IllegalArgumentException("Unsupported YSM 2.6.5 bone setter on " + type.getName());
        }
    }
}
