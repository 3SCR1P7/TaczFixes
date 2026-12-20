package com.ssscript.taczfixes.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.mixin.compat.lr.MixinLrRefitDynamics;
import com.ssscript.taczfixes.client.util.GunRecolorGuiState;
import com.ssscript.taczfixes.client.util.LrWeaponRender;
import com.ssscript.taczfixes.client.util.refit.RefitViewMode;
import com.ssscript.taczfixes.common.compat.LrWeapons;
import com.tacz.guns.client.animation.screen.RefitTransform;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Use TaCZ's refit lifecycle, with only the recolor panel enabled. */
public final class LrRecolorScreen extends GunRefitScreen {
    private static LrRecolorScreen active;
    private final ItemStack original;
    private CameraType previousCamera;
    private BedrockAnimatedModel preview;
    private BedrockPart[] parts;
    private final Vector3f center = new Vector3f();
    private float diameter;
    private float progress;

    public LrRecolorScreen(ItemStack stack) {
        original = stack.copy();
    }

    @Override
    public void init() {
        if (previousCamera == null) {
            previousCamera = active == null ? minecraft.options.getCameraType() : active.previousCamera;
            active = this;
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            RefitViewMode.reset();
            GunRecolorGuiState.open();
        }
        clearWidgets();
        GunRecolorGuiState.buildPanel(this, this::addRenderableWidget, () -> {
            if (GunRecolorGuiState.isOpen()) rebuildWidgets();
            else onClose();
        });
    }

    @Override
    public void tick() {
        if (!matchesPlayerItem()) onClose();
    }

    private boolean matchesPlayerItem() {
        return minecraft.player != null && !minecraft.player.isSpectator()
                && LrWeapons.matches(original, minecraft.player.getMainHandItem());
    }

    @Override
    public void removed() {
        if (matchesPlayerItem()) GunRecolorGuiState.closeAndSend();
        else GunRecolorGuiState.close();
        RefitViewMode.beginResetQuick();
        super.removed();
    }

    // The screen is already gone while TaCZ animates the held item back into the hand.
    public static void updateFrame() {
        if (active == null) return;
        Minecraft mc = Minecraft.getInstance();
        float opening = RefitTransform.getOpeningProgress();
        active.progress = Mth.clamp(MixinLrRefitDynamics.taczfixes$openingDynamics().update(opening), 0f, 1f);
        if (mc.screen != active && (mc.screen != null || !active.matchesPlayerItem()
                || (opening <= 0f && active.progress < 0.001f))) {
            if (mc.options.getCameraType().isFirstPerson()) mc.options.setCameraType(active.previousCamera);
            active = null;
            RefitViewMode.reset();
        }
    }

    public static void preparePreview(ItemStack stack) {
        if (active == null || !LrWeapons.matches(active.original, stack)) return;
        var renderer = LrWeaponRender.renderer(stack);
        var model = renderer == null ? null : renderer.getModel(stack);
        if (model != null && active.preview != model) active.measure(model);
    }

    public static boolean isPreview(BedrockModel model) {
        return active != null && active.preview == model;
    }

    public static void positionWeapon(BedrockModel model, PoseStack pose) {
        if (!isPreview(model)) return;
        active.applyView(pose);
    }

    private void applyView(PoseStack pose) {
        RefitViewMode.updateTransition();
        // LR packs usually have no refit_view. Blend out their camera-relative idle pose
        // before framing the geometry, keeping the actual hand renderer and material.
        float weight = 1f - progress;
        Quaternionf identity = new Quaternionf();
        for (BedrockPart part : parts) {
            part.offsetX *= weight;
            part.offsetY *= weight;
            part.offsetZ *= weight;
            part.additionalQuaternion.slerp(identity, progress);
        }
        var projection = RenderSystem.getProjectionMatrix();
        float halfWidth = 1f / Math.abs(projection.m00());
        float halfHeight = 1f / Math.abs(projection.m11());
        float panel = Math.min(0.9f, 176f / width);
        float size = Math.min(halfWidth * (1f - panel), halfHeight) * 1.32f;
        float scale = Mth.lerp(progress, 1f, size * RefitViewMode.getDistance() / diameter);
        Vector3f target = new Vector3f(halfWidth * panel + RefitViewMode.getPanX(), -RefitViewMode.getPanY(), -1f);
        Quaternionf orientation = new Quaternionf().rotateY((float) Math.toRadians(75f + RefitViewMode.getYawDeg()))
                .rotateX((float) Math.toRadians(RefitViewMode.getRollDeg())).rotateZ(Mth.PI);
        var current = pose.last().pose();
        Vector3f position = current.transformPosition(new Vector3f(center)).lerp(target, progress);
        Quaternionf rotation = current.getUnnormalizedRotation(new Quaternionf()).slerp(orientation, progress);
        current.translation(position).rotate(rotation).scale(scale).translate(-center.x, -center.y, -center.z);
        pose.last().normal().rotation(rotation);
    }

    private void measure(BedrockAnimatedModel model) {
        preview = model;
        parts = model.getIndexBones().keySet().stream().map(model::getNode)
                .filter(java.util.Objects::nonNull).toArray(BedrockPart[]::new);
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        for (var bone : model.getIndexBones().values()) {
            String name = bone.getName();
            if (bone.getCubes() == null || name.endsWith("hand_pos") || name.startsWith("1p_effect")) continue;
            for (var cube : bone.getCubes()) {
                var origin = cube.getOrigin();
                var size = cube.getSize();
                Vector3f point = new Vector3f(origin.get(0), origin.get(1), origin.get(2));
                min.min(point);
                max.max(point.add(size.get(0), size.get(1), size.get(2)));
            }
        }
        if (!min.isFinite() || !max.isFinite()) {
            center.set(0, 1, 0);
            diameter = 1;
            return;
        }
        center.set(min).add(max).div(32f);
        center.y = 1.5f - center.y;
        diameter = Math.max(0.05f, min.distance(max) / 16f);
    }
}
