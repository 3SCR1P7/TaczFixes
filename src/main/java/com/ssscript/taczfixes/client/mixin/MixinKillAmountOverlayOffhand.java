package com.ssscript.taczfixes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ssscript.taczfixes.client.util.dual.DualWieldClient;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gui.overlay.KillAmountOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = KillAmountOverlay.class, remap = false)
public abstract class MixinKillAmountOverlayOffhand {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;", remap = true))
    private Item taczfixes$allowOffhandGunKillCounter(Item mainhandItem) {
        if (mainhandItem instanceof IGun) {
            return mainhandItem;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && DualWieldClient.isDualMode(player)) {
            ItemStack offhandStack = player.getOffhandItem();
            if (IGun.getIGunOrNull(offhandStack) != null) {
                return offhandStack.getItem();
            }
        }
        return mainhandItem;
    }
}
