package com.ssscript.taczfixes.client.util.dual;

import com.ssscript.taczfixes.client.mixin.MixinAnimationControllerAccessor;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** One gaze filter per actor and model space. Camera keys are applied separately, without smoothing. */
public final class WeaponGaze {
    public interface Inspection {
        boolean taczfixes$isInspecting();
    }

    enum Action { NONE, RELOAD, INSPECT }

    static Action action(AnimationStateMachine<?> machine, boolean reloading) {
        if (reloading) return Action.RELOAD;
        if (machine == null || !machine.isInitialized()) return Action.NONE;
        if (machine instanceof Inspection state && state.taczfixes$isInspecting()) return Action.INSPECT;
        // Some scripts start a clip directly without changing state. Include the lead-in and tail of reloads.
        var controller = machine.getAnimationController();
        synchronized (controller) {
            var runners = ((MixinAnimationControllerAccessor) controller).dualWield$getCurrentRunners();
            for (int i = 0; i < runners.size(); i++) {
                var current = runners.get(i);
                if (current == null) continue;
                var runner = current.isTransitioning() ? current.getTransitionTo() : current;
                if (runner == null || !(runner.isRunning() || runner.isPausing())) continue;
                String name = runner.getAnimation().name;
                if (name == null) continue;
                if (name.regionMatches(true, 0, "inspect", 0, 7)) return Action.INSPECT;
                if (name.regionMatches(true, 0, "reload", 0, 6)) return Action.RELOAD;
            }
        }
        return Action.NONE;
    }

    private final Vector3f sum = new Vector3f();
    private int count;
    private Action action = Action.NONE;
    private long lastSample = Long.MIN_VALUE;
    private float pitch;
    private float yaw;

    void begin() {
        action = Action.NONE;
        count = 0;
        sum.zero();
    }

    void include(Action next, Vector3f point) {
        if (next == Action.NONE || !point.isFinite()) return;
        if (next == Action.RELOAD && action == Action.INSPECT) return;
        if (next != action) begin();
        action = next;
        sum.add(point);
        count++;
    }

    // Model space uses +Y down, -Z forward. Average simultaneous inspections before solving angles.
    void addRotation(Vector3f result, long timestamp, float x, float y, float z, float basePitch, float baseYaw) {
        if (lastSample != timestamp) {
            float dt = (timestamp - lastSample) * 1e-9f;
            if (lastSample == Long.MIN_VALUE || dt < 0f || dt > 0.5f) {
                pitch = yaw = 0f;
                dt = 1f / 60f;
            }
            lastSample = timestamp;
            float desiredPitch = 0f, desiredYaw = 0f;
            if (count > 0) {
                float dx = sum.x / count - x;
                float dy = sum.y / count - y;
                float dz = sum.z / count - z;
                float distance = Mth.sqrt(dx * dx + dz * dz);
                float targetPitch = (float) Math.atan2(dy, Math.max(0.16f, distance));
                float targetYaw = (float) Math.atan2(-dx, Math.max(0.12f, -dz));
                float influence = 0.6f;
                desiredPitch = influence * Mth.clamp(targetPitch - basePitch, -0.65f, 0.85f);
                desiredYaw = influence * Mth.clamp(Mth.wrapDegrees((targetYaw - baseYaw) * Mth.RAD_TO_DEG)
                        * Mth.DEG_TO_RAD, -0.85f, 0.85f);
            }
            // Keep the head from snapping when a reload/inspect clip changes camera keys.
            // A short, frame-rate independent response is still immediate enough for aiming.
            float blend = 1f - (float) Math.exp(-dt * (count == 0 ? 9f : 12f));
            pitch = Mth.lerp(blend, pitch, desiredPitch);
            yaw = Mth.lerp(blend, yaw, desiredYaw);
            if (count == 0 && Math.abs(pitch) + Math.abs(yaw) < 0.0005f) pitch = yaw = 0f;
        }
        result.add(pitch, yaw, 0f);
    }
}
