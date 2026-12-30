package com.ssscript.taczfixes.common.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public class NetworkHandler {
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath("taczfixes", "main"),
            () -> "8",
            "8"::equals,
            "8"::equals);

    private NetworkHandler() {
    }

    public static void init() {
        CHANNEL.registerMessage(0, ClientMessageInstallCustomSlot.class,
                ClientMessageInstallCustomSlot::encode,
                ClientMessageInstallCustomSlot::decode,
                ClientMessageInstallCustomSlot::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, ClientMessageUnloadCustomSlot.class,
                ClientMessageUnloadCustomSlot::encode,
                ClientMessageUnloadCustomSlot::decode,
                ClientMessageUnloadCustomSlot::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(2, ClientMessageCustomSlotZoom.class,
                ClientMessageCustomSlotZoom::encode,
                ClientMessageCustomSlotZoom::decode,
                ClientMessageCustomSlotZoom::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(3, ClientMessageLoadRefitPreset.class,
                ClientMessageLoadRefitPreset::encode,
                ClientMessageLoadRefitPreset::decode,
                ClientMessageLoadRefitPreset::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(4, ClientMessageCustomSlotLaserColor.class,
                ClientMessageCustomSlotLaserColor::encode,
                ClientMessageCustomSlotLaserColor::decode,
                ClientMessageCustomSlotLaserColor::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(5, ClientMessageGunPosAlter.class,
                ClientMessageGunPosAlter::encode,
                ClientMessageGunPosAlter::decode,
                ClientMessageGunPosAlter::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(6, ClientMessageSetCustomSlotAdapter.class,
                ClientMessageSetCustomSlotAdapter::encode,
                ClientMessageSetCustomSlotAdapter::decode,
                ClientMessageSetCustomSlotAdapter::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(7, ClientMessageApplyGunData.class,
                ClientMessageApplyGunData::encode,
                ClientMessageApplyGunData::decode,
                ClientMessageApplyGunData::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(8, ClientMessageInputSync.class,
                ClientMessageInputSync::encode,
                ClientMessageInputSync::decode,
                ClientMessageInputSync::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(9, ClientMessageReplaceGun.class,
                ClientMessageReplaceGun::encode,
                ClientMessageReplaceGun::decode,
                ClientMessageReplaceGun::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(10, ClientMessageHoldBreath.class,
                ClientMessageHoldBreath::encode,
                ClientMessageHoldBreath::decode,
                ClientMessageHoldBreath::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(11, ServerMessageAimingStamina.class,
                ServerMessageAimingStamina::encode,
                ServerMessageAimingStamina::decode,
                ServerMessageAimingStamina::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(12, ServerMessageStamina.class,
                ServerMessageStamina::encode,
                ServerMessageStamina::decode,
                ServerMessageStamina::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(13, ClientMessageStaminaConsume.class,
                ClientMessageStaminaConsume::encode,
                ClientMessageStaminaConsume::decode,
                ClientMessageStaminaConsume::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(14, ClientMessageStaminaConsumeRaw.class,
                ClientMessageStaminaConsumeRaw::encode,
                ClientMessageStaminaConsumeRaw::decode,
                ClientMessageStaminaConsumeRaw::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(15, ClientMessageSprintState.class,
                ClientMessageSprintState::encode,
                ClientMessageSprintState::decode,
                ClientMessageSprintState::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(16, ClientMessageOffhandShoot.class,
                ClientMessageOffhandShoot::encode,
                ClientMessageOffhandShoot::decode,
                ClientMessageOffhandShoot::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(17, ClientMessageOffhandReload.class,
                ClientMessageOffhandReload::encode,
                ClientMessageOffhandReload::decode,
                ClientMessageOffhandReload::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(18, ClientMessageOffhandCancelReload.class,
                ClientMessageOffhandCancelReload::encode,
                ClientMessageOffhandCancelReload::decode,
                ClientMessageOffhandCancelReload::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(19, ClientMessageOffhandBolt.class,
                ClientMessageOffhandBolt::encode,
                ClientMessageOffhandBolt::decode,
                ClientMessageOffhandBolt::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(20, ClientMessageOffhandFireSelect.class,
                ClientMessageOffhandFireSelect::encode,
                ClientMessageOffhandFireSelect::decode,
                ClientMessageOffhandFireSelect::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(21, ServerMessageOffhandState.class,
                ServerMessageOffhandState::encode,
                ServerMessageOffhandState::decode,
                ServerMessageOffhandState::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(22, ServerMessageOffhandActionResult.class,
                ServerMessageOffhandActionResult::encode,
                ServerMessageOffhandActionResult::decode,
                ServerMessageOffhandActionResult::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(23, ServerMessageDualWieldEligibility.class,
                ServerMessageDualWieldEligibility::encode,
                ServerMessageDualWieldEligibility::decode,
                ServerMessageDualWieldEligibility::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(24, ServerMessageGunLight.class,
                ServerMessageGunLight::encode,
                ServerMessageGunLight::decode,
                ServerMessageGunLight::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(25, ClientMessageOffhandMelee.class,
                ClientMessageOffhandMelee::encode,
                ClientMessageOffhandMelee::decode,
                ClientMessageOffhandMelee::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(26, ClientMessageOffhandShootState.class,
                ClientMessageOffhandShootState::encode,
                ClientMessageOffhandShootState::decode,
                ClientMessageOffhandShootState::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(27, ClientMessageOffhandAction.class,
                ClientMessageOffhandAction::encode,
                ClientMessageOffhandAction::decode,
                ClientMessageOffhandAction::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(28, ClientMessageInstallCustomSlotBuiltin.class,
                ClientMessageInstallCustomSlotBuiltin::encode,
                ClientMessageInstallCustomSlotBuiltin::decode,
                ClientMessageInstallCustomSlotBuiltin::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(29, ClientMessageInstallVirtualAttachment.class,
                ClientMessageInstallVirtualAttachment::encode,
                ClientMessageInstallVirtualAttachment::decode,
                ClientMessageInstallVirtualAttachment::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(30, ClientMessageApplyAttachmentData.class,
                ClientMessageApplyAttachmentData::encode,
                ClientMessageApplyAttachmentData::decode,
                ClientMessageApplyAttachmentData::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(31, ClientMessageGunColor.class,
                ClientMessageGunColor::encode,
                ClientMessageGunColor::decode,
                ClientMessageGunColor::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(32, ClientMessageOffhandItemAttack.class,
                ClientMessageOffhandItemAttack::encode,
                ClientMessageOffhandItemAttack::decode,
                ClientMessageOffhandItemAttack::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(33, ClientMessageOffhandShieldState.class,
                ClientMessageOffhandShieldState::encode,
                ClientMessageOffhandShieldState::decode,
                ClientMessageOffhandShieldState::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(34, ClientMessageOffhandUseState.class,
                ClientMessageOffhandUseState::encode,
                ClientMessageOffhandUseState::decode,
                ClientMessageOffhandUseState::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(35, ClientMessageAutoCraft.class,
                ClientMessageAutoCraft::encode,
                ClientMessageAutoCraft::decode,
                ClientMessageAutoCraft::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(36, ClientMessageAutoCraftStateRequest.class,
                ClientMessageAutoCraftStateRequest::encode,
                ClientMessageAutoCraftStateRequest::decode,
                ClientMessageAutoCraftStateRequest::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(37, ServerMessageAutoCraftState.class,
                ServerMessageAutoCraftState::encode,
                ServerMessageAutoCraftState::decode,
                ServerMessageAutoCraftState::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(38, ServerMessageManualCraftPower.class,
                ServerMessageManualCraftPower::encode,
                ServerMessageManualCraftPower::decode,
                ServerMessageManualCraftPower::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(39, ServerMessageContraptionHit.class,
                ServerMessageContraptionHit::encode,
                ServerMessageContraptionHit::decode,
                ServerMessageContraptionHit::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(40, ServerMessageSyncedConfig.class,
                ServerMessageSyncedConfig::encode,
                ServerMessageSyncedConfig::decode,
                ServerMessageSyncedConfig::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(41, ServerMessageHudParam.class,
                ServerMessageHudParam::encode,
                ServerMessageHudParam::decode,
                ServerMessageHudParam::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(42, ServerMessageTokonagiFreeze.class,
                ServerMessageTokonagiFreeze::encode,
                ServerMessageTokonagiFreeze::decode,
                ServerMessageTokonagiFreeze::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(43, ServerMessageTokonagiFreezeEntity.class,
                ServerMessageTokonagiFreezeEntity::encode,
                ServerMessageTokonagiFreezeEntity::decode,
                ServerMessageTokonagiFreezeEntity::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(44, ClientMessageSetZeroing.class,
                ClientMessageSetZeroing::encode,
                ClientMessageSetZeroing::decode,
                ClientMessageSetZeroing::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(45, ServerMessageZeroingSound.class,
                ServerMessageZeroingSound::encode,
                ServerMessageZeroingSound::decode,
                ServerMessageZeroingSound::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(46, ServerMessageWind.class,
                ServerMessageWind::encode,
                ServerMessageWind::decode,
                ServerMessageWind::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(47, ClientMessageWeaponPose.class,
                ClientMessageWeaponPose::encode, ClientMessageWeaponPose::decode, ClientMessageWeaponPose::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(48, ServerMessageWeaponPose.class,
                ServerMessageWeaponPose::encode, ServerMessageWeaponPose::decode, ServerMessageWeaponPose::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(49, ClientMessageKillEffect.class,
                ClientMessageKillEffect::encode, ClientMessageKillEffect::decode, ClientMessageKillEffect::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(50, ServerMessageKillEffect.class,
                ServerMessageKillEffect::encode, ServerMessageKillEffect::decode, ServerMessageKillEffect::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(51, ClientMessageBlindFire.class,
                ClientMessageBlindFire::encode, ClientMessageBlindFire::decode, ClientMessageBlindFire::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(52, ServerMessageBlindFire.class,
                ServerMessageBlindFire::encode, ServerMessageBlindFire::decode, ServerMessageBlindFire::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(53, ClientMessageGunStickers.class,
                ClientMessageGunStickers::encode, ClientMessageGunStickers::decode, ClientMessageGunStickers::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
}
