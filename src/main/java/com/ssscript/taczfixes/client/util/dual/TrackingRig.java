package com.ssscript.taczfixes.client.util.dual;

import com.ssscript.taczfixes.client.util.InspectModelNames;
import com.tacz.guns.api.client.animation.ObjectAnimation;
import com.tacz.guns.api.client.animation.ObjectAnimationChannel;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/** Binding data, cached per display. Ignore empty functional nodes synthesized by TaCZ. */
public record TrackingRig(BedrockPart[] rightHandPath, BedrockPart[] leftHandPath,
                   BedrockPart[] bodyPath, BedrockPart muzzle, BedrockPart[] separateWeapon) {
    private static final Map<BedrockAnimatedModel, TrackingRig> RIGS = new WeakHashMap<>();

    public static TrackingRig of(BedrockAnimatedModel model) {
        return RIGS.computeIfAbsent(model, TrackingRig::resolve);
    }

    public BedrockPart supportHand() {
        return leftHandPath == null ? null : leftHandPath[leftHandPath.length - 1];
    }

    private static TrackingRig resolve(BedrockAnimatedModel model) {
        BedrockPart right = find(model, "righthandpos", "handrightpos", "rightwrist", "wristr", "rightpalm",
                "handrpos", "rhandpos", "armrightpos", "rightarmpos", "righthand", "handright", "handr", "rhand",
                "handposr", "palmr", "righthandik", "ikhandr");
        BedrockPart left = find(model, "lefthandpos", "handleftpos", "leftwrist", "wristl", "leftpalm",
                "handlpos", "lhandpos", "armleftpos", "leftarmpos", "lefthand", "handleft", "handl", "lhand",
                "handposl", "palml", "lefthandik", "ikhandl");
        BedrockPart muzzle = find(model, "muzzlepos", "muzzleflash", "barrelend", "muzzletip", "muzzle");
        BedrockPart body = muzzle == null ? null : muzzle.getParent();
        if (body == null) body = find(model, "receiver", "gunbody", "weaponbody", "gunroot", "weaponroot");
        if (body == null && model instanceof BedrockGunModel gun && gun.getThirdPersonHandOriginPath() != null) {
            var origin = gun.getThirdPersonHandOriginPath();
            if (origin.size() > 1) body = origin.get(origin.size() - 2);
        }
        if (body == null && model.getRootNode() != null) body = model.getRootNode();
        if (body == null && right != null) {
            for (BedrockPart node = right.getParent(); node != null; node = node.getParent()) {
                if (left == null || contains(left, node)) {
                    body = node;
                    if (left != null) break;
                }
            }
        }
        BedrockPart split = null;
        if (model instanceof BedrockGunModel && left != null && right != null) {
            BedrockPart leftBranch = independentBranch(left, right);
            BedrockPart rightBranch = independentBranch(right, left);
            if (carriesWeapon(model, leftBranch, left) && carriesWeapon(model, rightBranch, right)) {
                split = leftBranch;
                // Some paired guns place the only muzzle locator on the left weapon.
                if (!contains(body, rightBranch)) body = rightBranch;
            }
        }
        return new TrackingRig(path(right), path(left), path(body),
                muzzle != null && muzzle.getParent() == body ? muzzle : null, path(split));
    }

    private static BedrockPart independentBranch(BedrockPart hand, BedrockPart other) {
        BedrockPart branch = hand;
        while (branch.getParent() != null && !contains(other, branch.getParent())) branch = branch.getParent();
        return contains(other, branch) ? null : branch;
    }

    // Count the item's idle geometry on each side of the hand fork. Tools that appear
    // during use must not move the anchor away from the hand carrying the container.
    boolean leftCarriesItem(BedrockAnimatedModel model, ObjectAnimation idle) {
        if (leftHandPath == null) return false;
        if (rightHandPath == null) return true;
        BedrockPart left = supportHand();
        BedrockPart right = rightHandPath[rightHandPath.length - 1];
        return itemCubes(model, independentBranch(left, right), left, idle)
                > itemCubes(model, independentBranch(right, left), right, idle);
    }

    private static int itemCubes(BedrockAnimatedModel model, BedrockPart part, BedrockPart hand, ObjectAnimation idle) {
        if (part == null || part == hand || part.name == null) return 0;
        var channels = idle == null ? null : idle.getChannels().get(part.name);
        if (channels != null) {
            for (var channel : channels) {
                if (channel.type != ObjectAnimationChannel.ChannelType.SCALE || channel.interpolator == null
                        || channel.content.keyframeTimeS == null || channel.content.keyframeTimeS.length == 0) continue;
                for (float scale : channel.getResult(0f)) if (Math.abs(scale) < 1.0e-5f) return 0;
            }
        }
        var bone = model.getBone(part.name);
        int count = bone == null || bone.getCubes() == null ? 0 : bone.getCubes().size();
        for (BedrockPart child : part.children) count += itemCubes(model, child, hand, idle);
        return count;
    }

    private static boolean carriesWeapon(BedrockAnimatedModel model, BedrockPart branch, BedrockPart hand) {
        if (branch == null || branch == hand) return false;
        BranchGeometry geometry = new BranchGeometry();
        geometry.scan(model, branch, hand);
        if (geometry.cubes == 0) return false;
        // A hand carrier named "magazine_and_hand" can hold a whole second gun.
        // Require evidence of a firearm here: a moving pump or rocket isn't another weapon.
        if (geometry.ammoCarrier) return geometry.muzzle || (geometry.barrel && geometry.trigger);
        return geometry.cubes >= 2 || geometry.muzzle;
    }

    private static final class BranchGeometry {
        int cubes;
        boolean ammoCarrier, muzzle, barrel, trigger;

        void scan(BedrockAnimatedModel model, BedrockPart part, BedrockPart hand) {
            // Rotated boxes also have anonymous render children. Count the source cubes once.
            if (part == hand || part.name == null) return;
            String name = normalize(part.name);
            if (name.startsWith("scabbard") || name.startsWith("sheath") || name.startsWith("1peffect")) return;
            if (name.startsWith("muzzleflash")) {
                muzzle = true;
                return;
            }
            boolean ammo = name.startsWith("boxand") || InspectModelNames.isGeometryExcludedBranchName(part.name);
            if (ammo && !contains(hand, part)) return;
            ammoCarrier |= ammo;
            muzzle |= name.startsWith("muzzlepos");
            barrel |= name.startsWith("barrel") || name.startsWith("receiver");
            trigger |= name.startsWith("trigger");
            if (!ammo && !InspectModelNames.isPureHandGeometryName(part.name)) {
                var source = model.getBone(part.name);
                if (source != null && source.getCubes() != null) cubes += source.getCubes().size();
            }
            for (BedrockPart child : part.children) scan(model, child, hand);
        }
    }

    private static boolean contains(BedrockPart part, BedrockPart ancestor) {
        for (; part != null; part = part.getParent()) if (part == ancestor) return true;
        return false;
    }

    private static BedrockPart find(BedrockAnimatedModel model, String... aliases) {
        BedrockPart best = null;
        int rank = aliases.length;
        for (String name : model.getIndexBones().keySet()) {
            String normalized = normalize(name);
            for (int i = 0; i < rank; i++) {
                if (!normalized.equals(aliases[i])) continue;
                BedrockPart part = model.getNode(name);
                if (part == null) continue;
                if (i == 0) return part;
                best = part;
                rank = i;
                break;
            }
        }
        return best;
    }

    static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "").replace(".", "").replace(" ", "");
    }

    static BedrockPart[] path(BedrockPart node) {
        if (node == null) return null;
        var path = new ArrayDeque<BedrockPart>();
        for (; node != null; node = node.getParent()) path.push(node);
        return path.toArray(BedrockPart[]::new);
    }

    boolean onBody(BedrockPart node) {
        if (bodyPath != null) for (BedrockPart part : bodyPath) if (node == part) return true;
        return false;
    }

    public ObjectAnimation idle(Map<String, ObjectAnimation> clips) {
        ObjectAnimation standard = clips.get("static_idle");
        if (standard == null) standard = clips.get("idle");
        if (standard != null && controls(standard, rightHandPath)) return standard;
        int bestScore = 0;
        ObjectAnimation best = null;
        for (var clip : clips.values()) {
            if (clip == null || !controls(clip, rightHandPath)) continue;
            String name = normalize(clip.name);
            int score = 0;
            if (name.endsWith("idle") || name.startsWith("idle") || name.endsWith("hold")) score = 8;
            else if (controls(clip, leftHandPath) && !movesIndependently(clip, rightHandPath)
                    && !movesIndependently(clip, leftHandPath)) {
                score = clip.getMaxEndTimeS() == 0f ? 3 : 1;
            }
            if (score == 0) continue;
            if (controls(clip, leftHandPath)) score += 2;
            if (name.contains("static")) score++;
            if (score > bestScore || score == bestScore && clip.name.compareTo(best.name) < 0) {
                bestScore = score;
                best = clip;
            }
        }
        return best != null ? best : standard;
    }

    boolean movesIndependently(ObjectAnimation clip, BedrockPart[] path) {
        if (path == null) return false;
        for (BedrockPart part : path) {
            if (onBody(part)) continue;
            var channels = clip.getChannels().get(part.name);
            if (channels == null) continue;
            for (var channel : channels) {
                if (channel.type == ObjectAnimationChannel.ChannelType.SCALE) continue;
                float[][] values = channel.content.values;
                if (values == null) continue;
                for (int i = 1; i < values.length; i++) {
                    if (!Arrays.equals(values[0], values[i])) return true;
                }
            }
        }
        return false;
    }

    private boolean controls(ObjectAnimation clip, BedrockPart[] path) {
        if (path == null) return false;
        for (BedrockPart part : path) {
            if (!onBody(part) && clip.getChannels().containsKey(part.name)) return true;
        }
        return false;
    }
}
