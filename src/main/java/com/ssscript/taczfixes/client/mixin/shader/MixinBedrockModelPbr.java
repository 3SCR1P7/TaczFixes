package com.ssscript.taczfixes.client.mixin.shader;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.render.ChallengeCamoVertices;
import com.ssscript.taczfixes.client.render.PbrRenderer;
import com.ssscript.taczfixes.client.render.GunOpacity;
import com.tacz.guns.client.model.BedrockAttachmentModel;
import com.tacz.guns.client.model.BedrockGunModel;
import com.ssscript.taczfixes.client.render.GunBarrelHeat;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BedrockModel.class)
public abstract class MixinBedrockModelPbr {
    private static final String RENDER =
            "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;"
            + "Lnet/minecraft/client/renderer/RenderType;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V";

    /** 本次 render 的模型里是否有自发光骨骼(补画只对可能发光的模型做)。 */
    @Unique
    private boolean taczfixes$modelIlluminated;

    @Inject(method = RENDER, at = @At("HEAD"), remap = false)
    private void taczfixes$scanModelEmission(PoseStack pose, ItemDisplayContext context, RenderType type,
                                             int light, int overlay, float red, float green, float blue, float alpha,
                                             MultiBufferSource source, CallbackInfo ci) {
        BedrockModel model = (BedrockModel) (Object) this;
        boolean heated = GunBarrelHeat.beginModel(model, context);
        taczfixes$modelIlluminated = PbrRenderer.enabled()
                && (heated || PbrRenderer.modelHasIlluminated(model.getShouldRender()));
        if (taczfixes$modelIlluminated) {
            // 加速渲染路径下补画可能被关闭, 这里在模型层标记本帧有发光来源, 保证主绘制会打开发光 MRT。
            PbrRenderer.markEmissionSource();
        }
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, remap = false)
    private RenderType taczfixes$pbr(RenderType original, PoseStack pose, ItemDisplayContext context) {
        BedrockModel model = (BedrockModel) (Object) this;
        if (model instanceof BedrockGunModel || model instanceof BedrockAttachmentModel) {
            return GunOpacity.resolve(original, context);
        }
        return PbrRenderer.resolve(original);
    }

    @ModifyVariable(method = RENDER, at = @At("STORE"), ordinal = 0, remap = false)
    private VertexConsumer taczfixes$projectFinish(VertexConsumer consumer, PoseStack pose,
                                                     ItemDisplayContext context, RenderType type) {
        if ((Object) this instanceof BedrockGunModel && PbrRenderer.usesChallengeCamo(type)) {
            return new ChallengeCamoVertices(consumer, context, type);
        }
        return consumer;
    }

    // Append the quads to the same buffer before TaCZ flushes it or delegates to attachments.
    @Inject(method = RENDER, at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/compat/oculus/OculusCompat;endBatch(Lnet/minecraft/client/renderer/MultiBufferSource;)Z"),
            remap = false, require = 0)
    private void taczfixes$finishOrnaments(PoseStack pose, ItemDisplayContext context, RenderType type,
                                           int light, int overlay, float red, float green, float blue, float alpha,
                                           MultiBufferSource source, CallbackInfo ci, @Local(ordinal = 0) VertexConsumer consumer) {
        if (consumer instanceof ChallengeCamoVertices finish) finish.drawOrnaments(source, type);
    }

    @Inject(method = RENDER, at = @At("RETURN"), remap = false)
    private void taczfixes$replayEmission(PoseStack pose, ItemDisplayContext context, RenderType type,
                                          int light, int overlay, float red, float green, float blue, float alpha,
                                          MultiBufferSource source, CallbackInfo ci) {
        GunBarrelHeat.endModel();
        if (PbrRenderer.isEmissionReplay() || !PbrRenderer.shouldReplayEmission(type)) {
            return;
        }
        // 不可能发光的模型(没有自发光骨骼、材质也不发光)不需要补画整遍几何。
        if (!taczfixes$modelIlluminated && !PbrRenderer.emissionPossible(type)) {
            return;
        }
        PbrRenderer.beginEmissionReplay();
        com.tacz.guns.compat.ar.ARCompat.disableAcceleration();
        try {
            ((BedrockModel) (Object) this).render(pose, context, type, light, overlay,
                    red, green, blue, alpha, source);
        } finally {
            com.tacz.guns.compat.ar.ARCompat.resetAcceleration();
            PbrRenderer.endEmissionReplay();
        }
    }
}
