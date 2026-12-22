package com.ssscript.taczfixes.client.util;

import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Objects;

/** Reusable local pose for a display model shared by multiple item stacks. */
public final class AnimatedModelPose {
    private final BedrockAnimatedModel model;
    private final BonePose[] bones;
    private final BonePose[] active;
    private final BedrockPart extraMagazine;
    private boolean magazineVisible;
    private int count;

    public AnimatedModelPose(BedrockAnimatedModel model) {
        this.model = model;
        extraMagazine = model instanceof BedrockGunModel gun ? gun.getAdditionalMagazineNode() : null;
        bones = model.getIndexBones().keySet().stream().map(model::getNode)
                .filter(Objects::nonNull).map(BonePose::new).toArray(BonePose[]::new);
        active = new BonePose[bones.length];
    }

    public boolean matches(BedrockAnimatedModel model) {
        return this.model == model;
    }

    public void capture() {
        magazineVisible = extraMagazine != null && extraMagazine.visible;
        count = 0;
        for (BonePose bone : bones) {
            bone.capture();
            active[count++] = bone;
        }
    }

    /** Gun render passes start and finish with clean transforms. Include script-driven bones too. */
    public void captureAnimatedBones() {
        magazineVisible = extraMagazine != null && extraMagazine.visible;
        count = 0;
        for (BonePose bone : bones) {
            BedrockPart part = bone.part;
            Quaternionf q = part.additionalQuaternion;
            if (part.offsetX == 0f && part.offsetY == 0f && part.offsetZ == 0f
                    && q.x == 0f && q.y == 0f && q.z == 0f && q.w == 1f
                    && part.xScale == 1f && part.yScale == 1f && part.zScale == 1f) continue;
            bone.capture();
            active[count++] = bone;
        }
    }

    // Only touch bone transforms. TaCZ's full reset also discards live first-person constraints.
    public void clearCapturedBones() {
        if (extraMagazine != null) extraMagazine.visible = false;
        for (int i = 0; i < count; i++) {
            BedrockPart part = active[i].part;
            part.offsetX = part.offsetY = part.offsetZ = 0f;
            part.additionalQuaternion.identity();
            part.xScale = part.yScale = part.zScale = 1f;
        }
    }

    public void apply() {
        if (extraMagazine != null) extraMagazine.visible = magazineVisible;
        for (int i = 0; i < count; i++) active[i].apply();
    }

    private static final class BonePose {
        private final BedrockPart part;
        private final Vector3f offset = new Vector3f();
        private final Quaternionf rotation = new Quaternionf();
        private final Vector3f scale = new Vector3f();

        BonePose(BedrockPart part) {
            this.part = part;
        }

        void capture() {
            offset.set(part.offsetX, part.offsetY, part.offsetZ);
            rotation.set(part.additionalQuaternion);
            scale.set(part.xScale, part.yScale, part.zScale);
        }

        void apply() {
            part.offsetX = offset.x;
            part.offsetY = offset.y;
            part.offsetZ = offset.z;
            part.additionalQuaternion.set(rotation);
            part.xScale = scale.x;
            part.yScale = scale.y;
            part.zScale = scale.z;
        }
    }
}
