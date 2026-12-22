package com.ssscript.taczfixes.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.client.handler.SteplessZoomHandler;
import com.ssscript.taczfixes.client.util.ClientWindData;
import com.ssscript.taczfixes.client.util.ClientZeroingData;
import com.ssscript.taczfixes.client.util.RangefinderWindProjection;
import com.ssscript.taczfixes.client.util.refit.ScopeSwitchState;
import com.ssscript.taczfixes.common.util.DimensionWind;
import com.ssscript.taczfixes.common.util.GunEnchantmentHelper;
import com.ssscript.taczfixes.common.util.WindBallistics;
import com.ssscript.taczfixes.common.util.ZeroingHelper;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.resource.pojo.display.gun.Rangefinder;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Wind-aware fire control. Custom optics keep the existing centered fallback when using TaCZ's native prediction.
 */
@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.client.resource.pojo.display.gun.RangefinderManager", remap = false)
public class MixinRangefinderLock {

    @Shadow(remap = false)
    private static float impactProjectionY;

    @Shadow(remap = false)
    private static float getCurrentFov(LocalPlayer player, ItemStack stack, IGun gun) {
        throw new AssertionError();
    }

    @WrapOperation(method = "getCurrentFov", at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/api/item/IGun;getAimingZoom(Lnet/minecraft/world/item/ItemStack;)F"), remap = false)
    private static float taczfixes$activeZoom(IGun gun, ItemStack stack, Operation<Float> original) {
        float stepless = SteplessZoomHandler.getSteplessZoom(stack);
        if (stepless > 0.0F) return stepless;
        return ScopeSwitchState.getActiveSlot(stack) == null ? original.call(gun, stack) : ScopeSwitchState.aimingZoom(gun, stack);
    }

    @Inject(method = "updateImpactPrediction", at = @At("HEAD"), remap = false)
    private static void taczfixes$clearWindPrediction(LocalPlayer player, ItemStack stack, IGun gun,
                                                      Rangefinder config, double distance, CallbackInfo ci) {
        RangefinderWindProjection.clear();
    }

    @WrapOperation(method = "updateImpactPrediction", at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/client/resource/pojo/display/gun/RangefinderManager;calculateDrop(DDFFF)D"), remap = false)
    private static double taczfixes$predictWind(double distance, double lookY, float speed, float gravity, float friction,
                                               Operation<Double> original,
                                               @Local(argsOnly = true) LocalPlayer player,
                                               @Local(argsOnly = true) ItemStack stack,
                                               @Local(argsOnly = true) IGun gun,
                                               @Local Vec3 look, @Local BulletData bulletData) {
        var level = player.level();
        var wind = DimensionWind.sample(level);
        double horizontal = look.horizontalDistance();
        String slot = ScopeSwitchState.getActiveSlot(stack);
        var optic = ZeroingHelper.opticId(stack, slot);
        double zeroDistance = ZeroingHelper.distance(stack, ClientZeroingData.settings(optic), optic);
        if (horizontal < 1.0E-5 || (wind.speed() == 0.0 && zeroDistance <= 0.0)) {
            return original.call(distance, lookY, speed, gravity, friction);
        }
        double sensitivity = ClientWindData.sensitivity(stack, gun);
        var properties = ClientWindData.flightProperties(stack, gravity, friction, bulletData.getLifeSecond());
        float effectiveGravity = properties.gravity();
        float effectiveFriction = properties.friction();
        if (GunEnchantmentHelper.getLevel(stack, TaczFixesMod.ANTI_GRAVITY_ENCHANTMENT.get()) > 0) {
            effectiveGravity = 0.0F;
            effectiveFriction = 0.0F;
        }
        Vec3 acceleration = WindBallistics.acceleration(wind, sensitivity, effectiveGravity, effectiveFriction);
        boolean hasWind = acceleration.lengthSqr() > 0.0;
        if (!hasWind && zeroDistance <= 0.0) return original.call(distance, lookY, speed, gravity, friction);

        double launchSpeed = speed * GunEnchantmentHelper.getRiptideSpeedFactor(player)
                * GunEnchantmentHelper.getCoilSpeedFactor(stack);
        Vec3 forward = new Vec3(look.x / horizontal, 0.0, look.z / horizontal);
        var flight = new WindBallistics.Flight(launchSpeed, effectiveGravity, effectiveFriction, properties.life(),
                player.getEyeY(), DimensionWind.seaLevel(level), forward, acceleration);
        double sightElevation = Math.atan2(lookY, horizontal);
        double elevation = sightElevation;
        double yaw = 0.0;
        if (zeroDistance > 0.0) {
            double calmCorrection = ZeroingHelper.correction(zeroDistance, sightElevation, launchSpeed,
                    effectiveGravity, effectiveFriction, properties.life());
            var zero = hasWind ? flight.zero(zeroDistance, sightElevation, calmCorrection) : null;
            elevation += zero == null ? calmCorrection : zero.elevation();
            yaw = zero == null ? 0.0 : zero.yaw();
        }
        var impact = flight.at(distance * horizontal, elevation, yaw);
        if (impact == null || !impact.windApplied() && yaw == 0.0 && elevation == sightElevation) {
            return original.call(distance, lookY, speed, gravity, friction);
        }
        double heightError = impact.height() - distance * lookY;
        double depth = distance + heightError * lookY;
        double drop = heightError * horizontal * distance / depth;
        if (!(depth > 0.0) || !Double.isFinite(drop)
                || !RangefinderWindProjection.set(impact.side() / depth, getCurrentFov(player, stack, gun))) {
            return original.call(distance, lookY, speed, gravity, friction);
        }
        return drop;
    }

    @Inject(method = "updateImpactPrediction", at = @At("TAIL"), remap = false)
    private static void taczfixes$lockProjection(net.minecraft.client.player.LocalPlayer player,
                                                 ItemStack stack,
                                                 com.tacz.guns.api.item.IGun iGun,
                                                 com.tacz.guns.client.resource.pojo.display.gun.Rangefinder config,
                                                 double distance, CallbackInfo ci) {
        if (stack == null || stack.isEmpty()) return;
        if (!RangefinderWindProjection.isActive() && ScopeSwitchState.getActiveSlot(stack) != null) {
            impactProjectionY = 0.0F;
        }
    }
}
