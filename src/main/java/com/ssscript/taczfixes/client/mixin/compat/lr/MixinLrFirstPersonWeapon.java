package com.ssscript.taczfixes.client.mixin.compat.lr;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.handler.FirstPersonRenderHandler;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.renderer.IFPGeoItemRenderer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.screen.LrRecolorScreen;
import com.ssscript.taczfixes.client.util.GunRecolorManager;
import com.ssscript.taczfixes.common.compat.LrWeapons;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FirstPersonRenderHandler.class, remap = false)
public abstract class MixinLrFirstPersonWeapon {
    @WrapOperation(method = "onRenderHand(Lnet/neoforged/neoforge/client/event/RenderHandEvent;)V",
            at = @At(value = "INVOKE", target = "Lcom/github/mcmodderanchor/simplebedrockmodel/v1/client/renderer/IFPGeoItemRenderer;"
                    + "renderFirstPerson(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/item/ItemStack;"
                    + "Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/MultiBufferSource;IF)V"))
    private static void taczfixes$weaponInHand(IFPGeoItemRenderer renderer, LocalPlayer player, ItemStack stack,
                                                ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                                                int light, float partialTick, Operation<Void> original) {
        if (!LrWeapons.supports(stack)) {
            original.call(renderer, player, stack, context, pose, buffers, light, partialTick);
            return;
        }
        LrRecolorScreen.preparePreview(stack);
        GunRecolorManager.pushRenderStack(stack);
        try {
            original.call(renderer, player, stack, context, pose, buffers, light, partialTick);
        } finally {
            GunRecolorManager.popRenderStack();
        }
    }
}
