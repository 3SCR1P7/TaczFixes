package com.ssscript.taczfixes.client.mixin.player;

import com.ssscript.taczfixes.client.util.RecoilKnockback;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gameplay.LocalPlayerShoot;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 主手开火后坐力击退。
 *
 * <p>具体算法移到 {@link RecoilKnockback}, 与副手开火(OffhandCameraController)共用;
 * 这里只负责在主手每发 {@code doShoot} 时调用。</p>
 */
@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.client.gameplay.LocalPlayerShoot", remap = false)
public class MixinLocalPlayerShootRecoilKnockback {
    @Shadow(remap = false)
    private LocalPlayer player;

    @Inject(method = "doShoot", at = @At("HEAD"), remap = false)
    private void onDoShoot(GunDisplayInstance display, IGun gun, ItemStack gunItem, GunData gunData, long coolDown, float chargeProgress, CallbackInfo ci) {
        RecoilKnockback.apply(player, gunItem, gun, gunData, InteractionHand.MAIN_HAND);
    }
}
