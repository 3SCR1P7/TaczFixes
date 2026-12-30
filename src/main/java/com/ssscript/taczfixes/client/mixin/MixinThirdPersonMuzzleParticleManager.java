package com.ssscript.taczfixes.client.mixin;

import com.ssscript.taczfixes.client.util.dual.DualRenderContext;
import com.ssscript.taczfixes.client.util.dual.DualWieldClient;
import com.ssscript.taczfixes.client.util.MuzzleAfterSmoke;
import com.ssscript.taczfixes.client.render.GunBarrelHeat;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import com.tacz.guns.client.particle.ThirdPersonMuzzleParticleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TaCZ 的第三人称枪口火焰按"实体"生成: 双持时两只手的模型谁先渲染就会把火焰生到谁身上,
 * 与真正开火的手无关。这里只允许"最近开火的那只手"的模型生成火焰。
 * 开火手的记录由本地预测(主手开火成功 / playOffhandShotVisual)写入, 不依赖网络同步的物品比较。
 */
@Mixin(value = ThirdPersonMuzzleParticleManager.class, remap = false)
public abstract class MixinThirdPersonMuzzleParticleManager {

    @Inject(method = "onShoot", at = @At("HEAD"))
    private static void taczfixes$recordAfterSmokeShot(LivingEntity shooter, ItemStack stack, CallbackInfo callback) {
        MuzzleAfterSmoke.onShoot(shooter, stack);
        GunBarrelHeat.onShoot(shooter, stack);
        ReactiveFinish.onShoot(shooter, stack);
        // 远端玩家也记录一次, 供第三人称火光按手过滤。
        com.ssscript.taczfixes.client.util.dual.ThirdPersonFlashHandTracker.record(shooter, stack);
    }

    @Inject(method = "resetTimestamps", at = @At("HEAD"))
    private static void taczfixes$clearAfterSmoke(CallbackInfo callback) {
        MuzzleAfterSmoke.clear();
        GunBarrelHeat.clear();
        com.ssscript.taczfixes.client.util.dual.ThirdPersonFlashHandTracker.clear();
    }

    @Inject(method = "onMuzzleRendered", at = @At("HEAD"), cancellable = true, remap = false)
    private static void dualWield$gateThirdPersonFlashByHand(LivingEntity entity, Matrix4f muzzleMatrix, CallbackInfo callback) {
        MuzzleAfterSmoke.onThirdPersonMuzzleRendered(entity, muzzleMatrix);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        DualRenderContext.HandPhase phase = DualRenderContext.getPhase();
        if (phase != DualRenderContext.HandPhase.MAIN && phase != DualRenderContext.HandPhase.OFFHAND) {
            return;
        }
        if (entity == player) {
            if (!DualWieldClient.isDualMode(player)) {
                return;
            }
            DualRenderContext.HandPhase firingHand = DualWieldClient.getThirdPersonFlashHand();
            if (firingHand == DualRenderContext.HandPhase.NONE || !DualWieldClient.isThirdPersonFlashHandFresh(1000L)) {
                return;
            }
            // 正在渲染的手不是最近开火的那只手时, 不生成第三人称枪口火焰
            if (phase != firingHand) {
                callback.cancel();
            }
            return;
        }
        // 远端玩家: 用 GunFireEvent 带来的开火枪械和双手比对, 只让开火那只手的模型冒火光。
        if (com.ssscript.taczfixes.client.util.dual.ThirdPersonFlashHandTracker.shouldSkipFlash(entity, phase)) {
            callback.cancel();
        }
    }
}
