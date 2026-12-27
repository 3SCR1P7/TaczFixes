package com.ssscript.taczfixes.client.mixin.shader;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.render.ShaderPackGunEffects;
import com.tacz.guns.client.model.FunctionalBedrockPart;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {BedrockPart.class, FunctionalBedrockPart.class}, remap = false)
public abstract class MixinShaderPackGunParts {
    // Both render implementations call compile directly. Capture before AR can substitute a cached mesh.
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;"
            + "Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/client/model/bedrock/BedrockPart;"
                    + "compile(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"))
    private void taczfixes$captureShaderPackPart(PoseStack pose, ItemDisplayContext context, VertexConsumer consumer,
                                                int light, int overlay, float red, float green, float blue, float alpha,
                                                MultiBufferSource buffers, CallbackInfo ci) {
        ShaderPackGunEffects.capture((BedrockPart) (Object) this, pose, context, light, red, green, blue, alpha);
    }
}
