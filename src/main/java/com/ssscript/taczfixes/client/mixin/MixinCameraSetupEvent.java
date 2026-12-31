package com.ssscript.taczfixes.client.mixin;

import com.ssscript.taczfixes.common.util.BlindFire;
import com.ssscript.taczfixes.client.util.ClientCeaseFireTiming;
import com.ssscript.taczfixes.client.util.dual.DualRecoilMultiplier;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.ssscript.taczfixes.common.util.GunEnchantmentHelper;
import com.ssscript.taczfixes.common.util.RecoilMultiplierResolver;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.GunRecoil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ViewportEvent;
import org.apache.commons.math3.analysis.polynomials.PolynomialSplineFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.client.event.CameraSetupEvent", remap = false)
public class MixinCameraSetupEvent {

    @Inject(method = "applyLevelCameraAnimation", at = @At("HEAD"), cancellable = true, remap = false)
    private static void taczfixes$applyTrackedThirdPersonCamera(ViewportEvent.ComputeCameraAngles event,
                                                                 CallbackInfo callback) {
        if (com.ssscript.taczfixes.client.util.dual.ThirdPersonAnimationTracker
                .applyCameraAnimation(event)) {
            callback.cancel();
        }
    }
    @Shadow(remap = false)
    private static long shootTimeStamp;

    @Shadow(remap = false)
    private static PolynomialSplineFunction pitchSplineFunction;

    @Shadow(remap = false)
    private static PolynomialSplineFunction yawSplineFunction;

    @Unique
    private static PolynomialSplineFunction taczfixes$lastPitchSpline;

    @Unique
    private static PolynomialSplineFunction taczfixes$lastYawSpline;

    @Unique
    private static float taczfixes$recoilMultiplierPitch = 1.0f;
    @Unique
    private static float taczfixes$recoilMultiplierYaw = 1.0f;

    @Inject(method = "initialCameraRecoil", at = @At("HEAD"), remap = false)
    private static void taczfixes$preRecoil(GunFireEvent event, CallbackInfo ci) {
        taczfixes$lastPitchSpline = pitchSplineFunction;
        taczfixes$lastYawSpline = yawSplineFunction;
        if (!Config.RECOIL_STACKING.get()) {
            com.ssscript.taczfixes.client.util.RecoilStacking.reset();
        }
        taczfixes$recoilMultiplierPitch = 1.0f;
        taczfixes$recoilMultiplierYaw = 1.0f;
        LivingEntity shooter = event.getShooter();
        if (!(shooter instanceof LocalPlayer player)) return;
        
        // 双持副手开火时事件携带的是副手枪, 稳定附魔必须从实际开火的枪读取。
        ItemStack firedStack = event.getGunItemStack();
        ItemStack stabilityStack = firedStack == null || firedStack.isEmpty() ? player.getMainHandItem() : firedStack;
        int stability = GunEnchantmentHelper.getLevel(stabilityStack, TaczFixesMod.STABILITY_ENCHANTMENT.get());
        float stabilityFactor = 1.0f;
        if (stability > 0) {
            stabilityFactor = Math.max(1.0f - (float) (Config.ENCH_STABILITY_RECOIL_REDUCTION_PER_LEVEL.get() / 100.0 * stability), 0.0f);
        }

        IGun gun = IGun.getIGunOrNull(player.getMainHandItem());
        if (gun == null) return;
        ItemStack gunItem = player.getMainHandItem();
        ResourceLocation gunId = gun.getGunId(gunItem);
        if (gunId == null) return;
        ResourceLocation dataId = TaczFixesDataManager.resolveDataId(gunId);

        FireMode mode = IGun.getMainHandFireMode(player);
        List<GunTaczFixesData.RecoilConfig> recoilConfigs = new ArrayList<>();
        GunTaczFixesData.RecoilConfig perGun = TaczFixesDataManager.resolveRecoil(dataId, mode);
        if (RecoilMultiplierResolver.isActive(perGun)) {
            recoilConfigs.add(perGun);
        }
        List<GunTaczFixesData.RecoilConfig> attachmentConfigs =
                AttachmentTaczFixesManager.resolveRecoilList(gunItem, mode);
        if (attachmentConfigs != null) {
            recoilConfigs.addAll(attachmentConfigs);
        }
        boolean useConfigMultipliers = recoilConfigs.isEmpty()
                && Config.RECOIL_FIRE_RATE_REDUCTION_ENABLED.get()
                && (mode == FireMode.AUTO || mode == FireMode.BURST)
                && !Config.RECOIL_FIRE_RATE_DISABLED_GUNS.get().contains(gunId.toString());
        long window = 0L;
        if (!recoilConfigs.isEmpty() || useConfigMultipliers) {
            window = perGun != null && perGun.window != null
                    ? perGun.window : ClientCeaseFireTiming.delay(player, InteractionHand.MAIN_HAND, gunItem, gun);
        }
        if (!recoilConfigs.isEmpty()) {
            float[] multipliers = RecoilMultiplierResolver.advance(recoilConfigs, System.currentTimeMillis(), window);
            taczfixes$recoilMultiplierPitch = multipliers[0];
            taczfixes$recoilMultiplierYaw = multipliers[1];
        } else {
            RecoilMultiplierResolver.advance(null, System.currentTimeMillis(), window);

            if (useConfigMultipliers) {
                long elapsed = com.tacz.guns.util.time.GunTime.nowMillis() - shootTimeStamp;
                if (shootTimeStamp >= 0L && elapsed >= 0L && elapsed < window) {
                    taczfixes$recoilMultiplierPitch = Config.RECOIL_FIRE_RATE_FACTOR.get().floatValue();
                    taczfixes$recoilMultiplierYaw = Config.RECOIL_FIRE_RATE_FACTOR.get().floatValue();
                } else {
                    taczfixes$recoilMultiplierPitch = Config.RECOIL_FIRE_RATE_PAUSE_FACTOR_PITCH.get().floatValue();
                    taczfixes$recoilMultiplierYaw = Config.RECOIL_FIRE_RATE_PAUSE_FACTOR_YAW.get().floatValue();
                }
            }
        }
        taczfixes$recoilMultiplierPitch *= stabilityFactor;
        taczfixes$recoilMultiplierYaw *= stabilityFactor;
        if (BlindFire.isActive(player)) {
            float blindFireMultiplier = BlindFire.recoilMultiplier(gunId);
            taczfixes$recoilMultiplierPitch *= blindFireMultiplier;
            taczfixes$recoilMultiplierYaw *= blindFireMultiplier;
        }

        // lua: api:setRecoilMultiplier(float) 设置的逐枪后坐力倍率
        float stackMultiplier = com.ssscript.taczfixes.common.util.RecoilMultiplierStorage.get(gunItem);
        if (stackMultiplier != 1.0f) {
            taczfixes$recoilMultiplierPitch *= stackMultiplier;
            taczfixes$recoilMultiplierYaw *= stackMultiplier;
        }
    }

    /** 原生调用签名 (F)。 */
    @WrapOperation(method = "initialCameraRecoil",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;genPitchSplineFunction(F)Lorg/apache/commons/math3/analysis/polynomials/PolynomialSplineFunction;"),
            require = 0, remap = false)
    private static PolynomialSplineFunction taczfixes$wrapPitchScaleV1(GunRecoil recoil, float scale,
                                                                       Operation<PolynomialSplineFunction> original) {
        return original.call(recoil, DualRecoilMultiplier.apply(Minecraft.getInstance().player, scale * taczfixes$recoilMultiplierPitch));
    }

    /** arcana 修改后的调用签名 (GunRecoil, F)。 */
    @WrapOperation(method = "initialCameraRecoil",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;genPitchSplineFunction(Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;F)Lorg/apache/commons/math3/analysis/polynomials/PolynomialSplineFunction;"),
            require = 0, remap = false)
    private static PolynomialSplineFunction taczfixes$wrapPitchScaleV2(GunRecoil recoil, float scale,
                                                                       Operation<PolynomialSplineFunction> original) {
        return original.call(recoil, DualRecoilMultiplier.apply(Minecraft.getInstance().player, scale * taczfixes$recoilMultiplierPitch));
    }

    /** 原生调用签名 (F)。 */
    @WrapOperation(method = "initialCameraRecoil",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;genYawSplineFunction(F)Lorg/apache/commons/math3/analysis/polynomials/PolynomialSplineFunction;"),
            require = 0, remap = false)
    private static PolynomialSplineFunction taczfixes$wrapYawScaleV1(GunRecoil recoil, float scale,
                                                                     Operation<PolynomialSplineFunction> original) {
        return original.call(recoil, DualRecoilMultiplier.apply(Minecraft.getInstance().player, scale * taczfixes$recoilMultiplierYaw));
    }

    /** arcana 修改后的调用签名 (GunRecoil, F)。 */
    @WrapOperation(method = "initialCameraRecoil",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;genYawSplineFunction(Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;F)Lorg/apache/commons/math3/analysis/polynomials/PolynomialSplineFunction;"),
            require = 0, remap = false)
    private static PolynomialSplineFunction taczfixes$wrapYawScaleV2(GunRecoil recoil, float scale,
                                                                     Operation<PolynomialSplineFunction> original) {
        return original.call(recoil, DualRecoilMultiplier.apply(Minecraft.getInstance().player, scale * taczfixes$recoilMultiplierYaw));
    }

    /** 后坐力叠加: 本次开火生成了新的后坐力曲线时, 把它作为一个独立图层压入叠加栈。 */
    @Inject(method = "initialCameraRecoil", at = @At("TAIL"), remap = false)
    private static void taczfixes$pushRecoilLayer(GunFireEvent event, CallbackInfo ci) {
        if (!Config.RECOIL_STACKING.get()) {
            return;
        }
        if (pitchSplineFunction == taczfixes$lastPitchSpline && yawSplineFunction == taczfixes$lastYawSpline) {
            return;
        }
        com.ssscript.taczfixes.client.util.RecoilStacking.push(pitchSplineFunction, yawSplineFunction, shootTimeStamp);
    }

    /** 后坐力叠加: 接管原生相机后坐力, 改为累加所有图层(含副手开火压入的图层)。 */
    @Inject(method = "applyCameraRecoil", at = @At("HEAD"), cancellable = true, remap = false)
    private static void taczfixes$applyStackedRecoil(ViewportEvent.ComputeCameraAngles event, CallbackInfo ci) {
        // ShoulderSurfing 会接管相机, 保持原生行为避免冲突
        if (!com.ssscript.taczfixes.client.util.RecoilStacking.handlesCamera()) {
            return;
        }
        com.ssscript.taczfixes.client.util.RecoilStacking.apply(Minecraft.getInstance().player);
        ci.cancel();
    }
}
