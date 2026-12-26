package com.ssscript.taczfixes.common.mixin.gun;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.ssscript.taczfixes.common.handler.GunSmithTableAutoCraftHandler;
import com.ssscript.taczfixes.common.util.GunArchive;
import net.minecraft.world.item.ItemStack;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.network.ServerMessageManualCraftPower;
import com.ssscript.taczfixes.common.util.GunSmithTableEnergy;
import com.ssscript.taczfixes.common.util.GunSmithTablePosAccess;
import com.tacz.guns.inventory.GunSmithTableMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import com.ssscript.taczfixes.common.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GunSmithTableMenu.class)
public abstract class MixinGunSmithTableMenu implements GunSmithTablePosAccess {

    @Unique
    @Nullable
    private BlockPos taczfixes$tablePos;

    // 仅标记实际交付的副本，避免将制造者写进共享配方结果。
    @ModifyExpressionValue(method = "lambda$doCraft$4", remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lnet/minecraft/world/item/ItemStack;split(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack taczfixes$stampGun(ItemStack result, @Local(argsOnly = true) Player player) {
        if (player instanceof ServerPlayer maker) GunArchive.manufacture(result, maker);
        return result;
    }

    @Override
    public void taczfixes$setTablePos(BlockPos pos) {
        this.taczfixes$tablePos = pos;
    }

    @Override
    @Nullable
    public BlockPos taczfixes$getTablePos() {
        return this.taczfixes$tablePos;
    }

    @Inject(method = "doCraft", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$consumeManualEnergy(ResourceLocation recipeId, Player player, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer serverPlayer) || this.taczfixes$tablePos == null) {
            return;
        }
        GunSmithTableEnergy.ManualResult result = GunSmithTableEnergy.consumeManualIfPossible(
                player.level(), this.taczfixes$tablePos, recipeId, player);
        if (result == GunSmithTableEnergy.ManualResult.NO_POWER) {
            NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> serverPlayer),
                    new ServerMessageManualCraftPower(((GunSmithTableMenu) (Object) this).containerId));
            ci.cancel();
        } else if (result == GunSmithTableEnergy.ManualResult.NO_MATERIALS) {
            ci.cancel();
        }
    }

    @Inject(method = "doCraft", at = @At("RETURN"), remap = false)
    private void taczfixes$refreshEnergy(ResourceLocation recipeId, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) {
            GunSmithTableAutoCraftHandler.query(serverPlayer, ((GunSmithTableMenu) (Object) this).containerId);
        }
    }
}
