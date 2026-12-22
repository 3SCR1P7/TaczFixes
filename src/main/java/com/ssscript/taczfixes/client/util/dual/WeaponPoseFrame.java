package com.ssscript.taczfixes.client.util.dual;

import com.ssscript.taczfixes.common.network.ClientMessageWeaponPose;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.WeakHashMap;

/** Self-contained snapshots. Bone indices are stable across resource loading order. */
record WeaponPoseFrame(Bone[] bones, Quaternionf camera, ShellReloadPose reload, float run, float grip,
                       boolean magazineVisible, boolean offhandCamera, WeaponGaze.Action action) {
    private static final int MOVE = 1, TURN = 2, SCALE = 4;
    private static final int EXTRA_MAGAZINE = 0x80, OFFHAND_CAMERA = 0x40, INSPECT = 0x20, RELOAD = 0x10;
    private static final int LIMIT = 128;
    private static final Map<BedrockAnimatedModel, Layout> LAYOUTS = new WeakHashMap<>();
    private static final ShellReloadPose.LoadingHand[] HANDS = ShellReloadPose.LoadingHand.values();
    private static final Bone REST = new Bone(Integer.MAX_VALUE, new Vector3f(), new Quaternionf(), new Vector3f(1f));
    private record Bone(int index, Vector3f offset, Quaternionf rotation, Vector3f scale) {}
    private record Layout(int id, BedrockPart[] nodes) {}

    private static Layout layout(BedrockAnimatedModel model) {
        return LAYOUTS.computeIfAbsent(model, key -> {
            // Preserve the hands and the moving frame even on models with hundreds of animated parts.
            TrackingRig rig = TrackingRig.of(key);
            var priority = new HashSet<String>();
            for (var path : new BedrockPart[][] {rig.bodyPath(), rig.rightHandPath(), rig.leftHandPath()}) {
                if (path != null) for (var part : path) priority.add(part.name);
            }
            if (rig.muzzle() != null) priority.add(rig.muzzle().name);
            String[] names = key.getIndexBones().keySet().stream()
                    .sorted(Comparator.<String, Boolean>comparing(priority::contains).reversed()
                            .thenComparing(Comparator.naturalOrder())).toArray(String[]::new);
            BedrockPart[] nodes = new BedrockPart[names.length];
            for (int i = 0; i < names.length; i++) nodes[i] = key.getNode(names[i]);
            return new Layout(Arrays.hashCode(names), nodes);
        });
    }

    static byte[] encode(ByteBuffer buf, BedrockAnimatedModel model, ShellReloadPose reload, float run, float grip,
                         WeaponGaze.Action action) {
        Layout layout = layout(model);
        buf.clear();
        boolean visible = model instanceof BedrockGunModel gun && gun.getAdditionalMagazineNode() != null
                && gun.getAdditionalMagazineNode().visible;
        int state = reload.loadingHand().ordinal();
        if (visible) state |= EXTRA_MAGAZINE;
        if (action == WeaponGaze.Action.INSPECT) state |= INSPECT;
        if (action == WeaponGaze.Action.RELOAD) state |= RELOAD;
        if (ThirdPersonAnimationTracker.preferOffhandCamera()) state |= OFFHAND_CAMERA;
        buf.putInt(layout.id).put((byte) state);
        buf.put(unit(reload.weight())).put(unit(run)).put(unit(grip));
        writeRotation(buf, model.getCameraAnimationObject().rotationQuaternion);
        int countAt = buf.position();
        buf.put((byte) 0);
        int count = 0;
        for (int i = 0; i < layout.nodes.length; i++) {
            BedrockPart part = layout.nodes[i];
            if (part == null) continue;
            Quaternionf q = part.additionalQuaternion;
            int flags = 0;
            if (part.offsetX != 0f || part.offsetY != 0f || part.offsetZ != 0f) flags |= MOVE;
            if (q.x != 0f || q.y != 0f || q.z != 0f) flags |= TURN;
            if (part.xScale != 1f || part.yScale != 1f || part.zScale != 1f) flags |= SCALE;
            if (flags == 0) continue;
            if (count >= LIMIT || i >= 8192 || buf.remaining() < 22) break;
            buf.putShort((short) (i << 3 | flags));
            if ((flags & MOVE) != 0) writeVector(buf, part.offsetX, part.offsetY, part.offsetZ);
            if ((flags & TURN) != 0) writeRotation(buf, q);
            if ((flags & SCALE) != 0) writeVector(buf, part.xScale, part.yScale, part.zScale);
            count++;
        }
        buf.put(countAt, (byte) count);
        return Arrays.copyOf(buf.array(), buf.position());
    }

    static WeaponPoseFrame decode(byte[] bytes, BedrockAnimatedModel model) {
        if (bytes.length > ClientMessageWeaponPose.MAX_BYTES) return null;
        Layout layout = layout(model);
        ByteBuffer buf = ByteBuffer.wrap(bytes);
        try {
            if (buf.getInt() != layout.id) return null;
            int state = Byte.toUnsignedInt(buf.get());
            int hand = state & ~(EXTRA_MAGAZINE | OFFHAND_CAMERA | INSPECT | RELOAD);
            if ((state & (INSPECT | RELOAD)) == (INSPECT | RELOAD)) return null;
            WeaponGaze.Action action = (state & INSPECT) != 0 ? WeaponGaze.Action.INSPECT
                    : (state & RELOAD) != 0 ? WeaponGaze.Action.RELOAD : WeaponGaze.Action.NONE;
            if (hand >= HANDS.length) return null;
            ShellReloadPose reload = new ShellReloadPose(HANDS[hand], readUnit(buf));
            float run = readUnit(buf), grip = readUnit(buf);
            Quaternionf camera = readRotation(buf);
            int count = Byte.toUnsignedInt(buf.get());
            if (count > LIMIT || count > layout.nodes.length) return null;
            Bone[] bones = new Bone[count];
            int last = -1;
            for (int i = 0; i < count; i++) {
                int header = Short.toUnsignedInt(buf.getShort());
                int index = header >>> 3;
                if ((header & 7) == 0 || index <= last || index >= layout.nodes.length || layout.nodes[index] == null) return null;
                last = index;
                Vector3f offset = (header & MOVE) == 0 ? REST.offset : readVector(buf);
                Quaternionf q = (header & TURN) == 0 ? REST.rotation : readRotation(buf);
                Vector3f scale = (header & SCALE) == 0 ? REST.scale : readVector(buf);
                bones[i] = new Bone(index, offset, q, scale);
            }
            return buf.hasRemaining() ? null : new WeaponPoseFrame(bones, camera, reload, run, grip,
                    (state & EXTRA_MAGAZINE) != 0, (state & OFFHAND_CAMERA) != 0, action);
        } catch (BufferUnderflowException ignored) {
            return null;
        }
    }

    void apply(BedrockAnimatedModel model, WeaponPoseFrame from, float t) {
        BedrockPart[] nodes = layout(model).nodes;
        if (model instanceof BedrockGunModel gun && gun.getAdditionalMagazineNode() != null) {
            gun.getAdditionalMagazineNode().visible = t < 0.5f ? from.magazineVisible : magazineVisible;
        }
        int i = 0, j = 0;
        // Merge both sparse lists so released channels return to their bind transform.
        while (i < from.bones.length || j < bones.length) {
            Bone a = i < from.bones.length ? from.bones[i] : REST;
            Bone b = j < bones.length ? bones[j] : REST;
            int index = Math.min(a.index, b.index);
            if (a.index == index) i++;
            else a = REST;
            if (b.index == index) j++;
            else b = REST;
            BedrockPart part = nodes[index];
            part.offsetX = Mth.lerp(t, a.offset.x, b.offset.x);
            part.offsetY = Mth.lerp(t, a.offset.y, b.offset.y);
            part.offsetZ = Mth.lerp(t, a.offset.z, b.offset.z);
            part.additionalQuaternion.set(a.rotation).slerp(b.rotation, t).normalize();
            part.xScale = Mth.lerp(t, a.scale.x, b.scale.x);
            part.yScale = Mth.lerp(t, a.scale.y, b.scale.y);
            part.zScale = Mth.lerp(t, a.scale.z, b.scale.z);
        }
        model.getCameraAnimationObject().rotationQuaternion.set(from.camera).slerp(camera, t).normalize();
    }

    void clear(BedrockAnimatedModel model, WeaponPoseFrame from) {
        BedrockPart[] nodes = layout(model).nodes;
        reset(nodes, from.bones);
        if (this != from) reset(nodes, bones);
    }

    private static void reset(BedrockPart[] nodes, Bone[] bones) {
        for (Bone bone : bones) {
            BedrockPart part = nodes[bone.index];
            part.offsetX = part.offsetY = part.offsetZ = 0f;
            part.additionalQuaternion.identity();
            part.xScale = part.yScale = part.zScale = 1f;
        }
    }

    private static byte unit(float value) { return (byte) Math.round(Mth.clamp(value, 0f, 1f) * 255f); }
    private static float readUnit(ByteBuffer buf) { return Byte.toUnsignedInt(buf.get()) / 255f; }

    private static short fixed(float value) {
        return (short) Mth.clamp(Math.round(value * 4096f), Short.MIN_VALUE, Short.MAX_VALUE);
    }

    private static void writeVector(ByteBuffer buf, float x, float y, float z) {
        buf.putShort(fixed(x)).putShort(fixed(y)).putShort(fixed(z));
    }

    private static Vector3f readVector(ByteBuffer buf) {
        return new Vector3f(buf.getShort(), buf.getShort(), buf.getShort()).div(4096f);
    }

    private static void writeRotation(ByteBuffer buf, Quaternionf q) {
        buf.putShort(fixed(q.x)).putShort(fixed(q.y)).putShort(fixed(q.z)).putShort(fixed(q.w));
    }

    private static Quaternionf readRotation(ByteBuffer buf) {
        Quaternionf q = new Quaternionf(buf.getShort(), buf.getShort(), buf.getShort(), buf.getShort());
        return q.lengthSquared() < 1f ? q.identity() : q.normalize();
    }
}
