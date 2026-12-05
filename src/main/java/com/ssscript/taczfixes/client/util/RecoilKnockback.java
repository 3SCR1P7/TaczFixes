package com.ssscript.taczfixes.client.util;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.ssscript.taczfixes.common.util.RecoilMultiplierResolver;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.resource.pojo.data.gun.GunRecoil;
import com.tacz.guns.resource.pojo.data.gun.GunRecoilKeyFrame;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 开火后坐力击退: 主手(LocalPlayerShoot.doShoot HEAD)与副手开火共用同一份实现。
 *
 * <p>倍率链与相机后坐力一致(枪械/配件 recoil_multiplier + 稳定附魔等), 因此这里按手取
 * {@link RecoilMultiplierResolver} 的通道; 调用方必须在 {@code advance} 之前调用,
 * 此时 {@code peek} 才能读到当前这一发的连发计数。</p>
 */
@OnlyIn(Dist.CLIENT)
public final class RecoilKnockback {
    private RecoilKnockback() {
    }

    public static void apply(LocalPlayer player, ItemStack gunItem, IGun gun, GunData gunData, InteractionHand hand) {
        if (player == null || gunItem == null || gunItem.isEmpty() || gun == null || gunData == null) {
            return;
        }
        if (player.getPose() == Pose.SWIMMING) {
            return;
        }
        GunRecoil recoil = gunData.getRecoil();
        if (recoil == null) {
            return;
        }
        float maxPitch = 0.0f;
        float maxYaw = 0.0f;
        GunRecoilKeyFrame[] pitchFrames = recoil.getPitch();
        if (pitchFrames != null) {
            for (GunRecoilKeyFrame frame : pitchFrames) {
                if (frame != null && frame.getValue() != null && frame.getValue().length > 1) {
                    maxPitch = Math.max(maxPitch, frame.getValue()[1]);
                }
            }
        }
        GunRecoilKeyFrame[] yawFrames = recoil.getYaw();
        if (yawFrames != null) {
            for (GunRecoilKeyFrame frame : yawFrames) {
                if (frame != null && frame.getValue() != null && frame.getValue().length > 1) {
                    maxYaw = Math.max(maxYaw, frame.getValue()[1]);
                }
            }
        }
        if (maxPitch < 0.01f && maxYaw < 0.01f) {
            return;
        }
        ResourceLocation gunId = gun.getGunId(gunItem);
        if (gunId == null) {
            return;
        }
        ResourceLocation dataId = TaczFixesDataManager.resolveDataId(gunId);
        GunTaczFixesData.FireKnockbackConfig fireKnockback = TaczFixesDataManager.resolveFireKnockback(dataId);
        if (fireKnockback == null && !Config.RECOIL_KNOCKBACK_ENABLED.get()) {
            return;
        }
        FireMode mode = gun.getFireMode(gunItem);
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
        long window = perGun != null && perGun.window != null
                ? perGun.window : ClientCeaseFireTiming.delay(player, hand, gunItem, gun);
        RecoilMultiplierResolver.Scope scope = hand == InteractionHand.OFF_HAND
                ? RecoilMultiplierResolver.Scope.OFF_HAND : RecoilMultiplierResolver.Scope.MAIN_HAND;
        float[] multipliers = RecoilMultiplierResolver.peek(scope, recoilConfigs, System.currentTimeMillis(), window);
        float totalRecoil = maxPitch * multipliers[0] + maxYaw * multipliers[1];

        float force = totalRecoil * (player.isCrouching()
                ? fireKnockback != null && fireKnockback.power_sneak != null
                        ? fireKnockback.power_sneak.floatValue()
                        : Config.RECOIL_KNOCKBACK_SNEAK_MULTIPLIER.get().floatValue()
                : fireKnockback != null && fireKnockback.power != null
                        ? fireKnockback.power.floatValue()
                        : Config.RECOIL_KNOCKBACK_MULTIPLIER.get().floatValue());
        if (mode == FireMode.SEMI) {
            force *= fireKnockback != null && fireKnockback.multiplier_semi != null
                    ? fireKnockback.multiplier_semi.floatValue()
                    : Config.RECOIL_KNOCKBACK_SEMI_FACTOR.get().floatValue();
        } else if (mode == FireMode.BURST) {
            force *= fireKnockback != null && fireKnockback.multiplier_burst != null
                    ? fireKnockback.multiplier_burst.floatValue()
                    : 1.0f;
        }
        Vec3 lookAngle = player.getLookAngle();
        force = AttachmentTaczFixesManager.applyFireKnockback(gunItem, force);
        player.push(-lookAngle.x * force, -lookAngle.y * force, -lookAngle.z * force);
    }
}
