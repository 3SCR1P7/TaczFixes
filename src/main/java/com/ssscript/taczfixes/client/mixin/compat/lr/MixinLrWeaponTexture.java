package com.ssscript.taczfixes.client.mixin.compat.lr;

import com.ssscript.taczfixes.client.util.GunRecolorManager;
import com.ssscript.taczfixes.common.compat.LrWeapons;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// The flash shield inherits getTextureLocation from TaCZ.
@Mixin(targets = {
        "me.xjqsh.lrtactical.client.renderer.item.MeleeItemRenderer",
        "me.xjqsh.lrtactical.client.renderer.item.ThrowableItemRendererWrapper",
        "com.tacz.guns.client.renderer.item.AnimateGeoItemRenderer"
}, remap = false)
public abstract class MixinLrWeaponTexture {
    @Inject(method = "getTextureLocation", at = @At("RETURN"), cancellable = true)
    private void taczfixes$weaponTexture(ItemStack stack, CallbackInfoReturnable<ResourceLocation> cir) {
        if (!LrWeapons.supports(stack)) return;
        ResourceLocation replacement = GunRecolorManager.recolored(cir.getReturnValue());
        if (replacement != null) cir.setReturnValue(replacement);
    }
}
