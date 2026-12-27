package com.ssscript.taczfixes.client.mixin.renderer;

import com.ssscript.taczfixes.common.util.BlindFire;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class MixinBlindFireVanillaCrosshair {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void taczfixes$hideCrosshair(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        if (BlindFire.isActive(Minecraft.getInstance().player)) ci.cancel();
    }
}
