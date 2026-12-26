package com.ssscript.taczfixes.common.mixin.gun;

import com.tacz.guns.item.ModernKineticGunItem;
import com.ssscript.taczfixes.common.util.DualWieldEligibility;
import com.ssscript.taczfixes.common.util.GunArchive;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {ModernKineticGunItem.class}, remap = false)
public abstract class MixinModernKineticGunItemInventoryCooling {

    @Inject(method = {"inventoryTick", "m_6883_"}, at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void taczfixes$onGunInventoryTick(ItemStack stack, Level level, Entity entity, int slot,
                                              boolean selected, CallbackInfo callback) {
        if (!(entity instanceof ServerPlayer player)) return;
        GunArchive.manufacture(stack, player);
        if (stack == player.getOffhandItem() && DualWieldEligibility.isDualWielding(player)) {
            callback.cancel();
        }
    }
}
