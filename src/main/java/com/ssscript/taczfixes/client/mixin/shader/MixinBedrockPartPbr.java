package com.ssscript.taczfixes.client.mixin.shader;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.render.ChallengeCamoVertices;
import com.ssscript.taczfixes.client.render.PbrRenderer;
import com.ssscript.taczfixes.client.render.GunBarrelHeat;
import com.ssscript.taczfixes.client.render.TrackedGunMesh;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BedrockPart.class)
public abstract class MixinBedrockPartPbr {
    private static final String COMPILE =
            "compile(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;"
            + "Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V";

    // Run after the HEAD hooks for projected vertices, packed light and AR mesh submission.
    @Inject(method = COMPILE, at = @At(value = "FIELD",
            target = "Lcom/tacz/guns/client/model/bedrock/BedrockPart;cubes:Lit/unimi/dsi/fastutil/objects/ObjectList;"),
            cancellable = true, remap = false)
    private void taczfixes$emitTrackedMesh(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay,
                                          float red, float green, float blue, float alpha, CallbackInfo ci) {
        if (TrackedGunMesh.emit((BedrockPart) (Object) this, pose, consumer, light, overlay, red, green, blue, alpha)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = COMPILE, at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private PoseStack.Pose taczfixes$projectFinish(PoseStack.Pose pose, PoseStack.Pose original, VertexConsumer consumer) {
        return consumer instanceof ChallengeCamoVertices finish ? finish.prepare((BedrockPart) (Object) this, pose) : pose;
    }

    /**
     * 原版(非加速)渲染路径: 给 {@code *_illuminated} 骨骼及其子部件的打包光照置最低位,
     * 着色器用 {@code UV2.x & 1} 识别发光组。
     *
     * <p>加速渲染会在 {@code compile()} 的 HEAD 直接取消方法体, 所以加速路径改用
     * {@link MixinUnshadedVertexConsumerPbr} 写进网格几何的哨兵法线。</p>
     */
    @ModifyVariable(method = COMPILE, at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private int taczfixes$pbrMarkIlluminated(int packedLight) {
        if (!PbrRenderer.enabled()) return packedLight;
        packedLight = GunBarrelHeat.packedLight((BedrockPart) (Object) this, packedLight);
        for (BedrockPart part = (BedrockPart) (Object) this; part != null; part = part.getParent()) {
            if (part.illuminated) {
                PbrRenderer.markEmissionSource();
                return packedLight | 1;
            }
        }
        return packedLight;
    }
}
