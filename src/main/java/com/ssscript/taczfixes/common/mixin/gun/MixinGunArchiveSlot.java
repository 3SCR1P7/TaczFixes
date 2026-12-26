package com.ssscript.taczfixes.common.mixin.gun;

import com.ssscript.taczfixes.common.util.GunArchive;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Slot.class)
public abstract class MixinGunArchiveSlot {
    // A gun taken from a chest can be passed on directly from the cursor.
    @Inject(method = "onTake", at = @At("HEAD"))
    private void taczfixes$onTake(Player player, ItemStack taken, CallbackInfo ci) {
        if (player instanceof ServerPlayer owner) GunArchive.manufacture(taken, owner);
    }

    // Creative mode and quick moves can put a gun straight into a player slot.
    @Inject(method = "set", at = @At("RETURN"))
    private void taczfixes$onSet(ItemStack stack, CallbackInfo ci) {
        Slot slot = (Slot) (Object) this;
        if (slot.container instanceof Inventory inventory && inventory.player instanceof ServerPlayer owner) {
            GunArchive.manufacture(slot.getItem(), owner);
        }
    }
}
