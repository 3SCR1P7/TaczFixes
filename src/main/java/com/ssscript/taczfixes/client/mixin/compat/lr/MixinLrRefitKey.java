package com.ssscript.taczfixes.client.mixin.compat.lr;

import com.ssscript.taczfixes.client.screen.LrRecolorScreen;
import com.ssscript.taczfixes.client.util.GunRecolorManager;
import com.ssscript.taczfixes.common.compat.LrWeapons;
import com.ssscript.taczfixes.common.config.Config;
import com.tacz.guns.client.input.RefitKey;
import com.tacz.guns.util.InputExtraCheck;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RefitKey.class, remap = false)
public abstract class MixinLrRefitKey {
    @Inject(method = "onRefitPress", at = @At("HEAD"), cancellable = true)
    private static void taczfixes$openWeaponColors(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (!InputExtraCheck.isInGame() || mc.player == null || mc.player.isSpectator()
                || !Config.REFITSCREEN_SHOW_RECOLOR_BUTTON.get()) return;
        var stack = mc.player.getMainHandItem();
        if (LrWeapons.supports(stack) && GunRecolorManager.originalTexture(stack) != null) {
            mc.setScreen(new LrRecolorScreen(stack));
            ci.cancel();
        }
    }
}
