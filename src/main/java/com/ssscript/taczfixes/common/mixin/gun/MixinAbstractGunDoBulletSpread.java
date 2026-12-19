package com.ssscript.taczfixes.common.mixin.gun;

import com.ssscript.taczfixes.common.util.GunEnchantmentHelper;
import com.ssscript.taczfixes.common.util.MultishotHelper;
import com.ssscript.taczfixes.common.util.ZeroingHelper;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.api.item.gun.AbstractGunItem", remap = false)
public class MixinAbstractGunDoBulletSpread {
    @ModifyVariable(method = "doBulletSpread", at = @At("HEAD"), argsOnly = true, index = 8)
    private float taczfixes$blockingPitch(float pitch, ShooterDataHolder dataHolder, ItemStack gunItem,
                                          LivingEntity shooter, Projectile projectile, int bulletCnt,
                                          float processedSpeed, float inaccuracy, float originalPitch,
                                          float yaw) {
        if (shooter instanceof net.minecraft.world.entity.player.Player player) {
            float[] rotated = com.ssscript.taczfixes.common.util.GunBlocking.rotateShotAngles(
                    pitch, yaw, player, gunItem);
            if (rotated != null) {
                return rotated[0];
            }
        }
        return pitch;
    }

    @ModifyVariable(method = "doBulletSpread", at = @At("HEAD"), argsOnly = true, index = 9)
    private float taczfixes$blockingYaw(float yaw, ShooterDataHolder dataHolder, ItemStack gunItem,
                                        LivingEntity shooter, Projectile projectile, int bulletCnt,
                                        float processedSpeed, float inaccuracy, float pitch) {
        if (shooter instanceof net.minecraft.world.entity.player.Player player) {
            float[] rotated = com.ssscript.taczfixes.common.util.GunBlocking.rotateShotAngles(
                    pitch, yaw, player, gunItem);
            if (rotated != null) {
                return rotated[1];
            }
        }
        return yaw;
    }

    @ModifyVariable(method = "doBulletSpread", at = @At("HEAD"), argsOnly = true, index = 7)
    private float taczfixes$coilInaccuracy(float inaccuracy, ShooterDataHolder dataHolder, ItemStack gunItem,
                                           LivingEntity shooter, Projectile projectile, int bulletCnt,
                                           float processedSpeed, float originalInaccuracy, float pitch, float yaw) {
        if (gunItem == null) {
            return inaccuracy;
        }
        float coilFactor = GunEnchantmentHelper.getCoilInaccuracyFactor(gunItem);
        return coilFactor != 1.0f ? inaccuracy * coilFactor : inaccuracy;
    }

    @Inject(method = "doBulletSpread", at = @At("HEAD"), remap = false)
    private void taczfixes$multishotAndRiptide(ShooterDataHolder dataHolder, ItemStack gunItem, LivingEntity shooter,
                                               Projectile projectile, int bulletCnt, float processedSpeed,
                                               float inaccuracy, float pitch, float yaw, CallbackInfo ci) {
        if (shooter == null || projectile == null) {
            return;
        }
        MultishotHelper.spawnExtraBullets(dataHolder, shooter, gunItem, projectile, bulletCnt, processedSpeed, inaccuracy, pitch, yaw);
        com.ssscript.taczfixes.common.util.DoubleShotHelper.spawnExtraBullet(dataHolder, shooter, gunItem, projectile,
                processedSpeed, inaccuracy, pitch, yaw);
        com.ssscript.taczfixes.common.util.PatienceHelper.onShot(shooter, gunItem, projectile);
    }

    @Inject(method = "doBulletSpread", at = @At("TAIL"), remap = false)
    private void taczfixes$riptideSpeed(ShooterDataHolder dataHolder, ItemStack gunItem, LivingEntity shooter,
                                        Projectile projectile, int bulletCnt, float processedSpeed,
                                        float inaccuracy, float pitch, float yaw, CallbackInfo ci) {
        if (shooter == null || projectile == null) {
            return;
        }
        float factor = GunEnchantmentHelper.getRiptideSpeedFactor(shooter);
        factor *= GunEnchantmentHelper.getCoilSpeedFactor(gunItem);
        if (factor != 1.0f) {
            Vec3 motion = projectile.getDeltaMovement();
            projectile.setDeltaMovement(motion.scale(factor));
        }
        ZeroingHelper.apply(projectile, gunItem, dataHolder, pitch, yaw);
    }
}
