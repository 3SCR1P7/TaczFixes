package com.ssscript.taczfixes.client.mixin.model;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.util.refit.RefitViewMode;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.animation.screen.RefitTransform;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Mixin(BedrockGunModel.class)
public abstract class MixinBedrockGunModelViewRotate {

    private static final String RENDER = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;"
            + "IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V";

    @Unique
    private static final Map<ResourceLocation, float[]> taczfixes$pivotCache = new HashMap<>();

    @Inject(method = RENDER, at = @At("HEAD"), remap = false)
    private void taczfixes$beginRender(PoseStack pose, ItemStack stack, ItemDisplayContext context,
                                      RenderType renderType, int light, int overlay, float red, float green,
                                      float blue, float alpha, MultiBufferSource buffers, CallbackInfo ci,
                                      @Share("modelTransformPushed") LocalBooleanRef pushed) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean offhand = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        boolean inRefit = minecraft.screen instanceof GunRefitScreen;
        if ((inRefit || RefitTransform.getOpeningProgress() > 0f)
                && taczfixes$applyViewTransform(pose, stack)) {
            pushed.set(true);
            return;
        }

        if (!context.firstPerson()) return;
        LocalPlayer player = minecraft.player;
        if (player != null && (offhand || !inRefit)) {
            pushed.set(com.ssscript.taczfixes.client.util.BlockingModelTransform.apply(
                    pose, (BedrockGunModel) (Object) this, stack, player, offhand));
        }
    }

    @Inject(method = RENDER, at = @At("RETURN"), remap = false)
    private void taczfixes$finishRender(PoseStack pose, ItemStack stack, ItemDisplayContext context,
                                       RenderType renderType, int light, int overlay, float red, float green,
                                       float blue, float alpha, MultiBufferSource buffers, CallbackInfo ci,
                                       @Share("modelTransformPushed") LocalBooleanRef pushed) {
        if (pushed.get()) pose.popPose();
    }

    @Unique
    private boolean taczfixes$applyViewTransform(PoseStack pose, ItemStack stack) {
        Screen screen = Minecraft.getInstance().screen;
        boolean inRefit = screen instanceof GunRefitScreen;
        // 退出改装界面时收枪动画期间仍应用变换, 使重置能缓动完成
        if (!inRefit && RefitTransform.getOpeningProgress() <= 0f) return false;
        RefitViewMode.updateTransition();
        if (RefitViewMode.isIdentity()) return false;
        float[] center = taczfixes$modelCenter((BedrockGunModel) (Object) this, stack);
        if (center == null) return false;
        pose.pushPose();
        // 左右摆动: 显示空间绕屏幕竖直轴(不受横滚影响); 横滚: 模型本地绕枪身轴; 无俯仰。
        float yawRad = (float) Math.toRadians(RefitViewMode.getYawDeg());
        float rollRad = (float) Math.toRadians(RefitViewMode.getRollDeg());
        Quaternionf baseRot = new Quaternionf().setFromUnnormalized(pose.last().pose()).normalize();
        Quaternionf localRot = new Quaternionf(baseRot).conjugate()
                .mul(new Quaternionf().rotationY(yawRad))
                .mul(baseRot)
                .mul(new Quaternionf().rotationZ(rollRad));
        pose.translate(center[0], center[1], center[2]);
        pose.mulPose(localRot);
        float distance = RefitViewMode.getDistance();
        if (distance != 1f) {
            pose.scale(distance, distance, distance);
        }
        pose.translate(-center[0], -center[1], -center[2]);
        float panX = RefitViewMode.getPanX();
        float panY = RefitViewMode.getPanY();
        if (panX != 0f || panY != 0f) {
            // 平移量本身按屏幕像素累积; pose 反变换后最终屏幕位移与模型缩放无关,
            // 因此不能再乘 distance 相关系数(否则缩小视角时过快、放大时过慢)。
            float px = panX;
            float py = panY;
            Matrix4f mat = pose.last().pose();
            net.minecraft.client.Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vector3f screenRight = new Vector3f(camera.getLeftVector()).negate();
            Vector3f screenDown = new Vector3f(camera.getUpVector()).negate();
            Vector3f screenOffset = new Vector3f(screenRight).mul(px)
                    .add(new Vector3f(screenDown).mul(py));
            Vector3f offset = new Matrix3f(mat).invert().transform(screenOffset);
            pose.translate(offset.x, offset.y, offset.z);
        }
        return true;
    }

    @Unique
    private static float[] taczfixes$modelCenter(BedrockGunModel model, ItemStack stack) {
        float[] ground = taczfixes$groundXZ(stack);
        BedrockPart root = model.getRootNode();
        if (root == null) return null;
        PoseStack pose = new PoseStack();
        root.translateAndRotateAndScale(pose);
        Matrix4f mat = pose.last().pose();
        return new float[]{ground[0], mat.m31(), ground[1]};
    }

    @Unique
    private static float[] taczfixes$groundXZ(ItemStack stack) {
        if (stack.getItem() instanceof IGun gun) {
            ResourceLocation gunId = gun.getGunId(stack);
            if (gunId != null) {
                float[] cached = taczfixes$pivotCache.get(gunId);
                if (cached != null) return cached;
                float[] pivot = taczfixes$readJsonPivot(gunId);
                if (pivot != null) {
                    taczfixes$pivotCache.put(gunId, pivot);
                    return pivot;
                }
            }
        }
        return new float[]{0f, 0f};
    }

    @Unique
    private static float[] taczfixes$readJsonPivot(ResourceLocation gunId) {
        ResourceLocation geoPath = ResourceLocation.fromNamespaceAndPath(gunId.getNamespace(),
                "geo_models/gun/" + gunId.getPath() + "_geo.json");
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(geoPath);
        if (res.isEmpty()) return null;
        try (InputStream in = res.get().open();
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject root = new Gson().fromJson(reader, JsonObject.class);
            JsonArray geometries = null;
            if (root.has("minecraft:geometry")) {
                geometries = root.getAsJsonArray("minecraft:geometry");
            } else if (root.has("geometry_model")) {
                geometries = new JsonArray();
                geometries.add(root.getAsJsonObject("geometry_model"));
            }
            if (geometries == null || geometries.size() == 0) return null;
            JsonArray bones = geometries.get(0).getAsJsonObject().getAsJsonArray("bones");
            float[] out = new float[]{0f, 0f};
            for (JsonElement e : bones) {
                JsonObject bone = e.getAsJsonObject();
                if (!bone.has("name")) continue;
                String name = bone.get("name").getAsString();
                if (!"ground".equals(name)) continue;
                float[] pivot = taczfixes$readPivot(bone);
                if (pivot == null) break;
                out[0] = pivot[0] / 16f;
                out[1] = pivot[2] / 16f;
                break;
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    @Unique
    private static float[] taczfixes$readPivot(JsonObject bone) {
        JsonArray pivot = bone.has("pivot") ? bone.getAsJsonArray("pivot")
                : (bone.has("position") ? bone.getAsJsonArray("position") : null);
        if (pivot == null || pivot.size() < 3) return null;
        return new float[]{pivot.get(0).getAsFloat(), pivot.get(1).getAsFloat(), pivot.get(2).getAsFloat()};
    }
}
