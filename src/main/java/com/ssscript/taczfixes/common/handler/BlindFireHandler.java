package com.ssscript.taczfixes.common.handler;

import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.network.ServerMessageBlindFire;
import com.ssscript.taczfixes.common.util.BlindFire;
import com.tacz.guns.api.entity.IGunOperator;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import com.ssscript.taczfixes.common.network.PacketDistributor;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class BlindFireHandler {
    public static void update(ServerPlayer player, boolean requested) {
        boolean active = requested && BlindFire.canUse(player);
        if (!BlindFire.setActive(player, active)) return;
        if (active) IGunOperator.fromLivingEntity(player).aim(false);
        NetworkHandler.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player),
                new ServerMessageBlindFire(player.getId(), active));
    }

    @SubscribeEvent
    public void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer player
                && BlindFire.isActive(player)) {
            NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer),
                    new ServerMessageBlindFire(player.getId(), true));
        }
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player
                && BlindFire.isRequested(player) && !BlindFire.canUse(player)) {
            update(player, false);
        }
    }

    @SubscribeEvent
    public void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) BlindFire.setActive(player, false);
    }
}
