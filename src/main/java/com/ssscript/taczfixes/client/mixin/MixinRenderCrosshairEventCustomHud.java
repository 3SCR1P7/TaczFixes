package com.ssscript.taczfixes.client.mixin;

import com.ssscript.taczfixes.common.util.BlindFire;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.Window;
import com.ssscript.taczfixes.client.hud.CustomHudManager;
import com.ssscript.taczfixes.client.util.dual.DualWieldClient;
import com.ssscript.taczfixes.client.util.dual.OffhandDisplayManager;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.event.RenderCrosshairEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderCrosshairEvent.class)
public class MixinRenderCrosshairEventCustomHud {

    @Shadow(remap = false)
    private static void renderCrosshair(GuiGraphics graphics, Window window) {
        throw new AssertionError();
    }

    @Shadow(remap = false)
    private static void renderHitMarker(GuiGraphics graphics, Window window) {
        throw new AssertionError();
    }

    /**
     * TACZ only replaces the crosshair when the main hand holds a gun. When the
     * gun is in the offhand, draw the same TACZ crosshair instead of vanilla's.
     */
    @Inject(method = "onRenderCrosshair", at = @At("HEAD"), cancellable = true, remap = false)
    private static void taczfixes$renderOffhandGunCrosshair(RenderGuiLayerEvent.Pre event, CallbackInfo ci) {
        if (!event.getName().equals(VanillaGuiLayers.CROSSHAIR)) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator() || Minecraft.getInstance().screen != null) {
            return;
        }
        if (IGun.getIGunOrNull(player.getMainHandItem()) != null
                || IGun.getIGunOrNull(player.getOffhandItem()) == null) {
            return;
        }
        if (CustomHudManager.isApricityRendering() || OffhandDisplayManager.getClientState().isReloading()) {
            return;
        }
        event.setCanceled(true);
        renderHitMarker(event.getGuiGraphics(), Minecraft.getInstance().getWindow());
        renderCrosshair(event.getGuiGraphics(), Minecraft.getInstance().getWindow());
        ci.cancel();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true, remap = false)
    private static void taczfixes$hideTaczCrosshair(GuiGraphics graphics, Window window, CallbackInfo ci) {
        if (BlindFire.isActive(Minecraft.getInstance().player)) {
            ci.cancel();
            return;
        }
        // 副手自定义 HUD 没有接管主手准星, 保留准星绘制。
        if (CustomHudManager.isApricityRendering() && !CustomHudManager.isApricityOffhand()) {
            ci.cancel();
            return;
        }
        if (com.ssscript.taczfixes.client.util.crosshair.CrosshairBlockIndicator.render(graphics, window)) {
            ci.cancel();
            return;
        }
        if (com.ssscript.taczfixes.client.util.crosshair.DynamicCrosshair.render(graphics, window)) {
            ci.cancel();
        }
    }

    @ModifyExpressionValue(method = "onRenderCrosshair", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/api/entity/ReloadState$StateType;isReloading()Z"), remap = false)
    private static boolean taczfixes$dualReloadCrosshair(boolean reloading) {
        if (!reloading) {
            return false;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !DualWieldClient.isDualMode(player)) {
            return true;
        }
        return OffhandDisplayManager.getClientState().isReloading();
    }

    @ModifyExpressionValue(method = "lambda$onRenderCrosshair$0", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/api/client/animation/statemachine/AnimationStateContext;shouldHideCrossHair()Z"), remap = false)
    private static boolean taczfixes$dualAnimationCrosshair(boolean hide) {
        if (!hide) {
            return false;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !DualWieldClient.isDualMode(player)) {
            return true;
        }
        return OffhandDisplayManager.getClientState().isReloading();
    }
}
