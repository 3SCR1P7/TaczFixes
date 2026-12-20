package com.ssscript.taczfixes.client.mixin.compat.lr;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.screen.LrRecolorScreen;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BedrockModel.class, remap = false)
public abstract class MixinLrRefitModel {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;"
            + "Lnet/minecraft/client/renderer/RenderType;IILnet/minecraft/client/renderer/MultiBufferSource;)V",
            at = @At("HEAD"))
    private void taczfixes$positionWeapon(PoseStack pose, ItemDisplayContext context, RenderType type,
                                          int light, int overlay, MultiBufferSource buffers, CallbackInfo ci) {
        if (context.firstPerson()) LrRecolorScreen.positionWeapon((BedrockModel) (Object) this, pose);
    }
}
