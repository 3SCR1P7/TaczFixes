package com.ssscript.taczfixes.client.util.dual;

import com.ssscript.taczfixes.client.mixin.MixinAnimationControllerAccessor;
import com.ssscript.taczfixes.client.util.AnimatedModelPose;
import com.ssscript.taczfixes.client.util.GripHandLocator;
import com.ssscript.taczfixes.client.util.LrWeaponRender;
import com.ssscript.taczfixes.common.compat.LrWeapons;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.network.ClientMessageWeaponPose;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.util.time.GunTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Publish the controller's evaluated bones, including Lua tracks and independent offhand actions. */
public final class WeaponPoseSync {
    private static final EnumMap<InteractionHand, Sender> SENDERS = new EnumMap<>(InteractionHand.class);
    private static final Map<AbstractClientPlayer, Remote> REMOTES = new WeakHashMap<>();
    private static final long EXPIRE = 750_000_000L;
    private static long frame;

    private WeaponPoseSync() {}

    public static void clear() {
        SENDERS.clear();
        REMOTES.clear();
    }

    static void beginFrame() {
        frame++;
        if (!Config.THIRD_PERSON_ANIMATION_TRACKING.get()) clear();
    }

    public static void publish(AnimationController controller, BedrockAnimatedModel model) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (!mc.isSameThread() || player == null || mc.level == null || mc.isPaused()
                || mc.level.players().size() < 2 || !Config.THIRD_PERSON_ANIMATION_TRACKING.get()) return;
        boolean offhand = OffhandDisplayManager.isActiveModel(model);
        InteractionHand hand = offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        Sender sender = SENDERS.computeIfAbsent(hand, ignored -> new Sender());
        if (sender.tick == player.tickCount) return;
        ItemStack stack = player.getItemInHand(hand);
        WeaponGaze.Action action;
        if (model instanceof BedrockGunModel) {
            GunDisplayInstance display = offhand ? OffhandDisplayManager.getActiveFor(stack)
                    : TimelessAPI.getGunDisplay(stack).orElse(null);
            if (display == null || model != display.getGunModel() || display.getAnimationStateMachine() == null
                    || display.getAnimationStateMachine().getAnimationController() != controller) return;
            action = WeaponGaze.action(display.getAnimationStateMachine(), ShellReloadPose.reloading(hand));
        } else {
            if (!LrWeapons.supports(stack)) return;
            var renderer = LrWeaponRender.renderer(stack);
            if (renderer == null || renderer.getModel(stack) != model) return;
            action = WeaponGaze.action(renderer.getStateMachine(stack), false);
        }
        ResourceLocation weapon = ClientMessageWeaponPose.weaponId(stack);
        if (weapon == null || ThirdPersonAnimationTracker.isBlacklisted(weapon)) return;
        sender.tick = player.tickCount;
        sender.send(controller, model, hand, stack, weapon, action);
    }

    private static final class Sender {
        final ByteBuffer buffer = ByteBuffer.allocate(ClientMessageWeaponPose.MAX_BYTES);
        AnimationController controller;
        ShellReloadPose.Loops loops;
        TrackingRig rig;
        ResourceLocation previousWeapon;
        byte[] previous;
        int tick = -1;
        int sent;

        void send(AnimationController current, BedrockAnimatedModel model, InteractionHand hand,
                  ItemStack stack, ResourceLocation weapon, WeaponGaze.Action action) {
            if (controller != current) {
                controller = current;
                rig = TrackingRig.of(model);
                loops = new ShellReloadPose.Loops(((MixinAnimationControllerAccessor) current).dualWield$getPrototypes(), rig);
                previous = null;
            }
            byte[] data;
            if (model instanceof BedrockGunModel gun) {
                var root = model.getRootNode();
                if (root == null && rig.bodyPath() != null) root = rig.bodyPath()[0];
                Quaternionf saved = root == null ? null : new Quaternionf(root.additionalQuaternion);
                try {
                    ShellReloadPose reload = ShellReloadPose.sample(current, gun, loops);
                    var player = Minecraft.getInstance().player;
                    InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                    var mount = player.getItemInHand(other).isEmpty() ? GripHandLocator.resolveGunLocalGripFrame(gun, stack) : null;
                    float grip = mount == null ? 0f : mount.trackingWeight(gun, stack, HumanoidArm.LEFT);
                    data = WeaponPoseFrame.encode(buffer, model, reload, 0f, grip, action);
                } finally {
                    if (root != null) root.additionalQuaternion.set(saved);
                }
            } else {
                data = WeaponPoseFrame.encode(buffer, model, ShellReloadPose.NONE, LrWeaponRender.movementWeight(current), 0f, action);
            }
            if (weapon.equals(previousWeapon) && tick >= sent && tick - sent < 5
                    && Arrays.equals(previous, data)) return;
            NetworkHandler.CHANNEL.sendToServer(new ClientMessageWeaponPose(hand, weapon, data));
            previousWeapon = weapon;
            previous = data;
            sent = tick;
        }
    }

    public static void receive(int id, ClientMessageWeaponPose message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Config.THIRD_PERSON_ANIMATION_TRACKING.get()
                || !(mc.level.getEntity(id) instanceof AbstractClientPlayer player) || player == mc.player
                || !ThirdPersonAnimationTracker.isWithinTrackingDistance(player)) return;
        ItemStack stack = player.getItemInHand(message.hand());
        if (ThirdPersonAnimationTracker.isBlacklisted(message.weapon())
                || !message.weapon().equals(ClientMessageWeaponPose.weaponId(stack))) return;
        BedrockAnimatedModel model;
        GunDisplayInstance display = null;
        if (LrWeapons.supports(stack)) {
            if (message.hand() != InteractionHand.MAIN_HAND) return;
            var renderer = LrWeaponRender.renderer(stack);
            model = renderer == null ? null : renderer.getModel(stack);
        } else {
            display = TimelessAPI.getGunDisplay(stack).orElse(null);
            model = display == null ? null : display.getGunModel();
        }
        if (model == null) return;
        WeaponPoseFrame next = WeaponPoseFrame.decode(message.data(), model);
        if (next == null) return;
        Remote remote = REMOTES.computeIfAbsent(player, ignored -> new Remote());
        Stream stream = remote.hands.get(message.hand());
        if (stream == null || stream.model != model || stream.display != display || !message.weapon().equals(stream.weapon)) {
            stream = new Stream(message.weapon(), model, display);
            remote.hands.put(message.hand(), stream);
        }
        stream.receive(next, GunTime.nowNanos());
    }

    // Prepare only visible players, once even when armour, shadows and item layers share a frame.
    static boolean prepare(AbstractClientPlayer player) {
        Remote remote = REMOTES.get(player);
        if (remote == null) return false;
        if (remote.frame == frame) return !remote.hands.isEmpty();
        remote.frame = frame;
        long now = GunTime.nowNanos();
        Stream offhand = remote.hands.get(InteractionHand.OFF_HAND);
        ThirdPersonAnimationTracker.beginRemote(player, offhand != null && offhand.current.offhandCamera());
        var entries = remote.hands.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            Stream stream = entry.getValue();
            ItemStack stack = player.getItemInHand(entry.getKey());
            if (now < stream.arrived || now - stream.arrived > EXPIRE
                    || ThirdPersonAnimationTracker.isBlacklisted(stream.weapon) || !stream.matches(stack)) {
                entries.remove();
                continue;
            }
            stream.sample(player, entry.getKey(), stack, now);
        }
        ThirdPersonAnimationTracker.finishRemote(player);
        if (remote.hands.isEmpty()) REMOTES.remove(player);
        return !remote.hands.isEmpty();
    }

    private static final class Remote {
        final EnumMap<InteractionHand, Stream> hands = new EnumMap<>(InteractionHand.class);
        long frame = -1;
    }

    private static final class Stream {
        final ResourceLocation weapon;
        final BedrockAnimatedModel model;
        final GunDisplayInstance display;
        final AnimatedModelPose backup;
        final Quaternionf savedCamera = new Quaternionf();
        WeaponPoseFrame previous, current;
        long arrived;
        long interval;

        Stream(ResourceLocation weapon, BedrockAnimatedModel model, GunDisplayInstance display) {
            this.weapon = weapon;
            this.model = model;
            this.display = display;
            backup = new AnimatedModelPose(model);
        }

        boolean matches(ItemStack stack) {
            if (!weapon.equals(ClientMessageWeaponPose.weaponId(stack))) return false;
            if (display != null) {
                return TimelessAPI.getGunDisplay(stack).orElse(null) == display && display.getGunModel() == model;
            }
            if (!LrWeapons.supports(stack)) return false;
            var renderer = LrWeaponRender.renderer(stack);
            return renderer != null && renderer.getModel(stack) == model;
        }

        void receive(WeaponPoseFrame next, long now) {
            long elapsed = now - arrived;
            previous = current == null || elapsed < 0 || elapsed > EXPIRE ? next : current;
            current = next;
            interval = Math.max(30_000_000L, Math.min(elapsed, 75_000_000L));
            arrived = now;
        }

        void sample(AbstractClientPlayer player, InteractionHand hand, ItemStack stack, long now) {
            float t = Mth.clamp((float) (now - arrived) / interval, 0f, 1f);
            var from = previous.reload();
            var to = current.reload();
            var reload = new ShellReloadPose(to.weight() == 0f ? from.loadingHand() : to.loadingHand(),
                    Mth.lerp(t, from.weight(), to.weight()));
            Quaternionf camera = model.getCameraAnimationObject().rotationQuaternion;
            savedCamera.set(camera);
            backup.captureAnimatedBones();
            backup.clearCapturedBones();
            try {
                current.apply(model, previous, t);
                ThirdPersonAnimationTracker.captureRemote(player, hand, stack, model, display, reload,
                        Mth.lerp(t, previous.run(), current.run()), Mth.lerp(t, previous.grip(), current.grip()),
                        t < 0.5f ? previous.action() : current.action());
            } finally {
                current.clear(model, previous);
                backup.apply();
                camera.set(savedCamera);
            }
        }
    }
}
