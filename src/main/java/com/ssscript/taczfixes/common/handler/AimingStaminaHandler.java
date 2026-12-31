package com.ssscript.taczfixes.common.handler;

import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.network.ServerMessageAimingStamina;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData.AimingStaminaConfig;
import com.ssscript.taczfixes.common.util.AimingStaminaState;
import com.ssscript.taczfixes.common.util.BlindFire;
import com.tacz.guns.api.entity.IGunOperator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;

/** 服务端: 上肢耐力消耗/恢复、归零强制收镜、同步到客户端。 */
public class AimingStaminaHandler {

    private static final UUID MAX_MODIFIER_ID = UUID.fromString("6b3f5d1e-8a2c-4e6f-9d10-2c7a4b8e5f01");
    private static final UUID CONSUMPTION_MODIFIER_ID = UUID.fromString("6b3f5d1e-8a2c-4e6f-9d10-2c7a4b8e5f02");
    private static final UUID RECOVERY_MODIFIER_ID = UUID.fromString("6b3f5d1e-8a2c-4e6f-9d10-2c7a4b8e5f03");

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        if (!Config.AIMING_STAMINA_ENABLED.get()) return;

        UUID uuid = player.getUUID();
        float max = (float) player.getAttributeValue(TaczFixesMod.AIMING_STAMINA_ATTRIBUTE.get());
        if (max <= 0) max = 1;
        float consumption = Config.AIMING_STAMINA_CONSUMPTION.get().floatValue();
        float consumptionMultiplier = (float) player.getAttributeValue(TaczFixesMod.AIMING_STAMINA_CONSUMPTION_ATTRIBUTE.get());
        float recovery = (float) player.getAttributeValue(TaczFixesMod.AIMING_STAMINA_RECOVERY_ATTRIBUTE.get());

        IGunOperator operator = IGunOperator.fromLivingEntity(player);
        boolean blindFire = BlindFire.isActive(player);
        boolean aiming = !blindFire && operator != null && operator.getSynIsAiming();
        boolean blindFireConsumes = blindFire && BlindFire.consumesStamina(player.getMainHandItem());
        long gameTime = player.level().getGameTime();
        float stamina = AimingStaminaState.getStamina(uuid, max);
        if (stamina > max) stamina = max;

        AimingStaminaConfig aimCfg = AttachmentTaczFixesManager.resolveAimingStamina(player.getMainHandItem());

        if (aiming || blindFireConsumes) {
            float consumptionMul = aimCfg.consumption_multiplier.floatValue();
            float weightPerKg = aimCfg.weight_consumption.floatValue();
            float weightFactor = 1f + gunWeight(player) * weightPerKg;
            float holdMultiplier = AimingStaminaState.isHoldingBreath(uuid)
                    ? aimCfg.hold_breath_consumption_multiplier.floatValue() : 1f;
            stamina -= consumption * consumptionMultiplier * consumptionMul * weightFactor * holdMultiplier / 20f;
            AimingStaminaState.setLastAimTick(uuid, gameTime);
            if (stamina <= 0f) {
                stamina = 0f;
                if (blindFireConsumes) {
                    BlindFireHandler.stop(player);
                } else if (operator != null) {
                    operator.aim(false);
                }
            }
        } else {
            long lastAim = AimingStaminaState.getLastAimTick(uuid);
            long delayTicks = Math.max(0, aimCfg.recovery_delay) / 50L;
            float recoveryMul = aimCfg.recovery_multiplier.floatValue();
            if (lastAim < 0 || gameTime - lastAim >= delayTicks) {
                stamina = Math.min(max, stamina + recovery * recoveryMul / 20f);
            }
        }

        AimingStaminaState.setStamina(uuid, stamina);

        float lastSynced = AimingStaminaState.getLastSynced(uuid);
        if (Float.isNaN(lastSynced) || Math.abs(lastSynced - stamina) > 0.005f) {
            AimingStaminaState.setLastSynced(uuid, stamina);
            sendToPlayer(player, stamina, max);
        }
    }

    public static boolean hasStaminaToAim(LivingEntity shooter) {
        if (!Config.AIMING_STAMINA_ENABLED.get()) return true;
        var attribute = shooter.getAttribute(TaczFixesMod.AIMING_STAMINA_ATTRIBUTE.get());
        if (attribute == null) return true;
        float threshold = AttachmentTaczFixesManager.resolveAimingStamina(shooter.getMainHandItem())
                .min_stamina_to_aim.floatValue();
        float stamina = AimingStaminaState.getStamina(shooter.getUUID(), (float) attribute.getValue());
        return stamina > 0f && stamina >= threshold;
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        applyConfigModifiers(player);
        float max = (float) player.getAttributeValue(TaczFixesMod.AIMING_STAMINA_ATTRIBUTE.get());
        AimingStaminaState.setStamina(player.getUUID(), max);
        sendToPlayer(player, max, max);
    }

    private static void sendToPlayer(ServerPlayer player, float stamina, float max) {
        NetworkHandler.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new ServerMessageAimingStamina(stamina, max));
    }

    /** 消耗上肢耐力(服务端)并立即同步。功能禁用时不做任何扣减与同步。 */
    public static void consume(ServerPlayer player, float amount) {
        if (player == null || amount <= 0f) return;
        if (!Config.AIMING_STAMINA_ENABLED.get()) return;
        float max = (float) player.getAttributeValue(TaczFixesMod.AIMING_STAMINA_ATTRIBUTE.get());
        if (max <= 0f) max = 1f;
        float value = Math.max(0f, AimingStaminaState.getStamina(player.getUUID(), max) - amount);
        AimingStaminaState.setStamina(player.getUUID(), value);
        // 近战/开火等消耗后同样需要等待恢复延迟
        AimingStaminaState.setLastAimTick(player.getUUID(), player.level().getGameTime());
        sendToPlayer(player, value, max);
    }

    /** 上肢耐力是否不足以支付该消耗。功能禁用时永不不足, 避免拦截动作。 */
    public static boolean isInsufficient(ServerPlayer player, float cost) {
        if (player == null || cost <= 0f) return false;
        if (!Config.AIMING_STAMINA_ENABLED.get()) return false;
        float max = (float) player.getAttributeValue(TaczFixesMod.AIMING_STAMINA_ATTRIBUTE.get());
        if (max <= 0f) max = 1f;
        return AimingStaminaState.getStamina(player.getUUID(), max) < cost;
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        applyConfigModifiers(player);
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AimingStaminaState.remove(player.getUUID());
        }
    }

    /** 用 config 中的默认值修正 attribute 基础值(config 在注册表事件之后才加载, 无法直接作为 attribute 默认值)。 */
    private static void applyConfigModifiers(ServerPlayer player) {
        StaminaModifiers.apply(player, TaczFixesMod.AIMING_STAMINA_ATTRIBUTE.get(), MAX_MODIFIER_ID,
                Config.AIMING_STAMINA_MAX.get());
        StaminaModifiers.apply(player, TaczFixesMod.AIMING_STAMINA_CONSUMPTION_ATTRIBUTE.get(), CONSUMPTION_MODIFIER_ID,
                Config.AIMING_STAMINA_CONSUMPTION_MULTIPLIER.get());
        StaminaModifiers.apply(player, TaczFixesMod.AIMING_STAMINA_RECOVERY_ATTRIBUTE.get(), RECOVERY_MODIFIER_ID,
                Config.AIMING_STAMINA_RECOVERY.get());
    }

    private static float gunWeight(ServerPlayer player) {
        return com.ssscript.taczfixes.common.util.StaminaHelper.gunWeight(player);
    }
}
