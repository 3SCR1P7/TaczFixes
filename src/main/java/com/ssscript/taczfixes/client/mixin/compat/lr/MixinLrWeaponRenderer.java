package com.ssscript.taczfixes.client.mixin.compat.lr;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.util.GunRecolorManager;
import com.ssscript.taczfixes.client.util.LrWeaponRender;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = {
        "me.xjqsh.lrtactical.client.renderer.item.ConsumableItemRenderer",
        "me.xjqsh.lrtactical.client.renderer.item.MeleeItemRenderer",
        "me.xjqsh.lrtactical.client.renderer.item.ThrowableItemRendererWrapper",
        "me.xjqsh.lrtactical.client.renderer.item.FlashShieldItemRenderer"
}, remap = false)
public abstract class MixinLrWeaponRenderer {
    @Inject(method = "renderByItem", at = @At("HEAD"))
    private void taczfixes$beginWeapon(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                        MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
        GunRecolorManager.pushRenderStack(stack);
        if (LrWeaponRender.appliesTo(stack, context)) LrWeaponRender.applyPose();
    }

    @Inject(method = "renderByItem", at = @At("RETURN"))
    private void taczfixes$endWeapon(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                      MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
        if (LrWeaponRender.appliesTo(stack, context)) LrWeaponRender.clearPose();
        GunRecolorManager.popRenderStack();
    }
}
