package com.ssscript.taczfixes.client.util.dual;

import com.ssscript.taczfixes.client.mixin.MixinAnimationControllerAccessor;
import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.api.client.animation.ObjectAnimation;
import com.tacz.guns.api.client.animation.ObjectAnimationChannel;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.util.math.MathUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;

import java.util.IdentityHashMap;
import java.util.Map;

/** The loading hand moves independently of the gun throughout a sequence of shells. */
record ShellReloadPose(LoadingHand loadingHand, float weight) {
    enum LoadingHand { LEFT, RIGHT, UNKNOWN }

    static final ShellReloadPose NONE = new ShellReloadPose(LoadingHand.UNKNOWN, 0f);

    // The animation controller and these prototypes belong to one equipped model.
    static final class Loops {
        private final Map<ObjectAnimation, LoadingHand> loadingHands = new IdentityHashMap<>();
        private final TrackingRig rig;
        private final ObjectAnimation fallback;
        private final Map<ObjectAnimation, String> names = new IdentityHashMap<>();

        Loops(Map<String, ObjectAnimation> clips, TrackingRig rig) {
            this.rig = rig;
            ObjectAnimation loop = clips.get("reload_loop");
            for (var clip : clips.values()) {
                if (clip == null) continue;
                String name = TrackingRig.normalize(clip.name);
                names.put(clip, name);
                if (loop == null && isLoop(name)) loop = clip;
            }
            fallback = loop;
        }

        private static boolean isLoop(String name) {
            return name.contains("reloadloop") || name.contains("loadshell") || name.contains("insertshell")
                    || name.contains("reloadinsert") || name.contains("reloadcycle");
        }

        private static boolean isReload(String name) {
            return name.contains("reload") || name.contains("loadshell") || name.contains("insertshell")
                    || name.contains("reloadinsert") || name.contains("reloadcycle");
        }

        private LoadingHand loadingHand(ObjectAnimation loop) {
            LoadingHand cached = loadingHands.get(loop);
            if (cached != null) return cached;
            boolean right = rig.movesIndependently(loop, rig.rightHandPath());
            boolean left = rig.movesIndependently(loop, rig.leftHandPath());
            LoadingHand hand = LoadingHand.UNKNOWN;
            if (right != left) hand = right ? LoadingHand.RIGHT : LoadingHand.LEFT;
            loadingHands.put(loop, hand);
            return hand;
        }
    }

    static boolean reloading(InteractionHand hand) {
        var player = Minecraft.getInstance().player;
        return player != null && (hand == InteractionHand.OFF_HAND
                ? OffhandDisplayManager.getClientState().isReloading() || DualReloadAnimationManager.isHandActive(hand)
                : IGunOperator.fromLivingEntity(player).getSynReloadState().getStateType().isReloading());
    }

    static ShellReloadPose sample(AnimationController controller, BedrockGunModel model, Loops loops) {
        if (controller == null) return NONE;
        synchronized (controller) {
            var access = (MixinAnimationControllerAccessor) controller;
            ObjectAnimation loop = loops.fallback;
            boolean reloading = reloading(OffhandDisplayManager.isActiveModel(model)
                    ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            for (ObjectAnimationRunner current : access.dualWield$getCurrentRunners()) {
                if (current == null) continue;
                ObjectAnimationRunner runner = current.isTransitioning() ? current.getTransitionTo() : current;
                if (runner == null || runner.isStopped()) continue;
                ObjectAnimation clip = runner.getAnimation();
                ObjectAnimation source = access.dualWield$getPrototypes().getOrDefault(clip.name, clip);
                String name = loops.names.get(source);
                if (name == null) name = TrackingRig.normalize(clip.name);
                float time = runner.getProgressNs() / 1.0e9f;
                float weight;
                if (Loops.isLoop(name) || loop == null && reloading && clip.playType == ObjectAnimation.PlayType.LOOP
                        && loops.loadingHand(source) != LoadingHand.UNKNOWN) {
                    loop = source;
                    weight = 1f;
                    BedrockPart root = model.getRootNode();
                    if (root == null && loops.rig.bodyPath() != null) root = loops.rig.bodyPath()[0];
                    if (!current.isTransitioning()) sampleRootRotation(root, clip, time);
                } else if (loop != null && Loops.isReload(name)
                        && (name.contains("intro") || name.contains("start"))) {
                    weight = fade(time, clip.getMaxEndTimeS());
                } else if (loop != null && Loops.isReload(name)
                        && (name.contains("end") || name.contains("outro"))) {
                    weight = fade(clip.getMaxEndTimeS() - time, clip.getMaxEndTimeS());
                } else if (Loops.isReload(name)) {
                    // Full reload clips such as reload_empty are often one-shot animations,
                    // so they cannot be treated as reload loops. They still own the hand
                    // motion and root rotation for the complete reload sequence.
                    loop = source;
                    weight = 1f;
                    BedrockPart root = model.getRootNode();
                    if (root == null && loops.rig.bodyPath() != null) root = loops.rig.bodyPath()[0];
                    if (!current.isTransitioning()) sampleRootRotation(root, clip, time);
                } else {
                    continue;
                }
                return new ShellReloadPose(loops.loadingHand(loop), weight);
            }
        }
        return NONE;
    }

    private static float fade(float seconds, float duration) {
        if (duration <= 0f) return 0f;
        float t = Mth.clamp(seconds / (duration * 0.5f), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static void sampleRootRotation(BedrockPart root, ObjectAnimation clip, float time) {
        if (root == null) return;
        var channels = clip.getChannels().get(root.name);
        if (channels == null) return;
        for (var channel : channels) {
            if (channel.type != ObjectAnimationChannel.ChannelType.ROTATION || channel.interpolator == null
                    || channel.content.keyframeTimeS == null || channel.content.keyframeTimeS.length == 0) continue;
            float[] rotation = channel.getResult(Math.min(time, channel.getEndTimeS()));
            if (rotation.length == 3) {
                MathUtil.toQuaternion(rotation[0], rotation[1], rotation[2], root.additionalQuaternion);
            } else if (rotation.length == 4) {
                root.additionalQuaternion.set(rotation[0], rotation[1], rotation[2], rotation[3]);
            }
            return;
        }
    }
}
