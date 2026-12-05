package com.ssscript.taczfixes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ssscript.taczfixes.client.util.dual.DualWieldClient;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gui.overlay.KillAmountOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = KillAmountOverlay.class, remap = false)
public abstract class MixinKillAmountOverlayOffhand {
    @ModifyExpressionValue(method = "render", at = @At(value = "INSTANCEOF", target = "Lcom/tacz/guns/api/item/IGun;"), remap = false)
    private boolean taczfixes$allowOffhandGunKillCounter(boolean mainhandIsGun) {
        if (mainhandIsGun) {
            return true;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        return DualWieldClient.isDualMode(player)
                && IGun.getIGunOrNull(player.getOffhandItem()) != null;
    }
}
