package com.ssscript.taczfixes.client.util.dual;

import com.tacz.guns.client.model.bedrock.BedrockPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Retarget a movable branch from the first-person palm to the wrist actually reached by the model. */
final class HeldPart {
    private final BedrockPart[] path;
    private final BedrockPart node;
    private final Vector3f seat;
    private final Matrix4f parent = new Matrix4f();
    private final Vector3f offset = new Vector3f();
    private final Vector3f ysmOffset = new Vector3f();
    private final Vector3f original = new Vector3f();
    private final Vector3f pivot = new Vector3f();
    boolean rightHand;
    float weight = 1f;

    HeldPart(BedrockPart[] path, Vector3f seat) {
        this.path = path;
        node = path[path.length - 1];
        this.seat = seat;
    }

    boolean weapon() {
        return seat == null;
    }

    boolean sample(Matrix4f base, Matrix4f inverseBody, Matrix4f left, Matrix4f right) {
        if (!node.visible) return false;
        Matrix4f frame = ThirdPersonAnimationTracker.nodeMatrix(base, path);
        if (!ThirdPersonAnimationTracker.valid(frame)) return false;
        inverseBody.transformPosition(frame.getTranslation(pivot));
        float travel = pivot.distance(seat);
        if (travel <= 0.035f) return false;
        float leftDistance = inverseBody.transformPosition(left.getTranslation(new Vector3f())).distance(pivot);
        float rightDistance = inverseBody.transformPosition(right.getTranslation(new Vector3f())).distance(pivot);
        // During insertion the trigger hand is often close to the magazine well.
        rightHand = rightDistance + 0.09f < leftDistance;
        float distance = rightHand ? rightDistance : leftDistance;
        weight = ThirdPersonAnimationTracker.fade(travel, 0.035f, 0.23f)
                * (1f - ThirdPersonAnimationTracker.fade(distance, 0.24f, 0.47f));
        return weight > 0f;
    }

    void prepare(Matrix4f base) {
        offset.zero();
        ysmOffset.zero();
        original.set(node.offsetX, node.offsetY, node.offsetZ);
        parent.set(base);
        for (int i = 0; i < path.length - 1; i++) ThirdPersonAnimationTracker.appendBone(parent, path[i]);
    }

    void follow(Matrix4f anchor, Vector3f error, boolean ysm) {
        Vector3f delta = ysm ? ysmOffset : offset;
        delta.zero();
        Matrix4f frame = new Matrix4f(anchor).mul(parent);
        if (!ThirdPersonAnimationTracker.valid(frame) || !error.isFinite()) return;
        // Preserve the authored rotation and hand-to-grip offset. Fade out at the seat or on release.
        float length = error.length();
        if (!weapon() && length > 0.55f) error.mul(0.55f / length);
        frame.invert().transformDirection(error, delta).mul(weight);
        if (!delta.isFinite()) delta.zero();
    }

    void apply(boolean ysm) {
        Vector3f delta = ysm ? ysmOffset : offset;
        node.offsetX = original.x + delta.x;
        node.offsetY = original.y + delta.y;
        node.offsetZ = original.z + delta.z;
    }
}
