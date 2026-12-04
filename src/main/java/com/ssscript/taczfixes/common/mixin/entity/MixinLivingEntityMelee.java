package com.ssscript.taczfixes.common.mixin.entity;

import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.handler.AimingStaminaHandler;
import com.ssscript.taczfixes.common.util.OffhandShooterManager;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 枪械近战消耗上肢耐力。 */
@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.entity.shooter.LivingEntityMelee", remap = false)
public class MixinLivingEntityMelee {

    @Shadow(remap = false)
    private LivingEntity shooter;

    @Shadow(remap = false)
    private ShooterDataHolder data;

    @Inject(method = "melee", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$consumeAimingStamina(CallbackInfo ci) {
        if (shooter == null || shooter.level().isClientSide) return;
        if (!(shooter instanceof ServerPlayer player)) return;
        boolean offhandMelee = OffhandShooterManager.isOffhandData(data);
        if (!offhandMelee && OffhandShooterManager.isOffhandMeleeBlockingMainHand(player)) {
            ci.cancel();
            return;
        }
        ItemStack gun = offhandMelee ? player.getOffhandItem() : player.getMainHandItem();
        GunTaczFixesData.AimingStaminaConfig cfg = AttachmentTaczFixesManager.resolveAimingStamina(gun);
        float cost = cfg.melee_cost.floatValue();
        if (AimingStaminaHandler.isInsufficient(player, cost)) {
            ci.cancel();
            return;
        }
        AimingStaminaHandler.consume(player, cost);
    }
}
