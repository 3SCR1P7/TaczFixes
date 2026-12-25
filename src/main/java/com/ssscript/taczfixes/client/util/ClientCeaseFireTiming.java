package com.ssscript.taczfixes.client.util;

import com.ssscript.taczfixes.client.util.dual.ClientOffhandState;
import com.ssscript.taczfixes.client.util.dual.DualWieldClient;
import com.ssscript.taczfixes.client.util.dual.OffhandDisplayManager;
import com.ssscript.taczfixes.common.util.CeaseFireTiming;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gameplay.LocalPlayerDataHolder;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class ClientCeaseFireTiming {
    private static final long PENDING_SHOT_GRACE_MS = 50L;

    private ClientCeaseFireTiming() {
    }

    public static long delay(LivingEntity shooter, InteractionHand hand, ItemStack stack, IGun gun) {
        return CeaseFireTiming.delay(shooter, stack, gun, hand == InteractionHand.MAIN_HAND);
    }

    // Give a shot already queued by the client one tick to reach the effects that consume it.
    public static boolean hasPendingShot(LivingEntity shooter, InteractionHand hand, long now, long stopAt) {
        if (stopAt <= 0L || now - stopAt > PENDING_SHOT_GRACE_MS
                || !(shooter instanceof LocalPlayer player) || !player.isAlive()) {
            return false;
        }
        if (hand == InteractionHand.OFF_HAND) {
            ClientOffhandState state = OffhandDisplayManager.getClientState();
            return DualWieldClient.isDualMode(player) && !state.isDrawing() && !state.isReloading() && !state.isBolting()
                    && DualWieldClient.hasPendingOffhandShotSequence();
        }

        IGunOperator operator = IGunOperator.fromLivingEntity(player);
        LocalPlayerDataHolder data = IClientPlayerGunOperator.fromLocalPlayer(player).getDataHolder();
        if (data.clientReloadStarting || operator.getSynReloadState().getStateType().isReloading()
                || operator.getSynDrawCoolDown() > 0L || data.isBolting || operator.getSynIsBolting()) {
            return false;
        }
        // A scheduled future can survive a reload or a held input for several ticks.
        // Only a recent real shoot timestamp may extend the cease-fire window.
        long lastShot = data.clientShootTimestamp;
        return lastShot >= 0L && lastShot > stopAt - PENDING_SHOT_GRACE_MS
                && now - lastShot <= PENDING_SHOT_GRACE_MS;
    }
}
