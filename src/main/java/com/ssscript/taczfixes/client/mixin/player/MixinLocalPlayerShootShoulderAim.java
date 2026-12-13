package com.ssscript.taczfixes.client.mixin.player;

import com.ssscript.taczfixes.client.util.dual.ThirdPersonGunCamera;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gameplay.LocalPlayerShoot;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LocalPlayerShoot.class, remap = false)
public abstract class MixinLocalPlayerShootShoulderAim {
    @Shadow(remap = false)
    private LocalPlayer player;

    @Inject(method = "doShoot", at = @At("HEAD"), remap = false)
    private void taczfixes$cacheShoulderShotAim(GunDisplayInstance display, IGun gun, ItemStack gunItem,
                                                GunData gunData, long coolDown, float chargeProgress,
                                                CallbackInfo ci) {
        ThirdPersonGunCamera.updatePlayerShoulderAim(player);
    }

    @Inject(method = "lambda$doShoot$3(JLjava/lang/Runnable;Ljava/util/concurrent/atomic/AtomicInteger;Lcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/api/item/IGun;Lnet/minecraft/world/item/ItemStack;IFLcom/tacz/guns/client/resource/GunDisplayInstance;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/network/PacketDistributor;sendToServer(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;[Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V",
                    shift = At.Shift.BEFORE), remap = false)
    private void taczfixes$sendAimBeforeMainHandShot(long epoch, Runnable cancelBurst, AtomicInteger counter,
                                                      GunData gunData, IGun gun, ItemStack stack, int count,
                                                      float chargeProgress, GunDisplayInstance display,
                                                      CallbackInfo ci) {
        ThirdPersonGunCamera.sendCachedShoulderShotRotation();
    }
}
