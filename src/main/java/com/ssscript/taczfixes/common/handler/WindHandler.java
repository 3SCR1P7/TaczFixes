package com.ssscript.taczfixes.common.handler;

import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.network.ServerMessageWind;
import com.ssscript.taczfixes.common.util.DimensionWind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.ssscript.taczfixes.common.network.PacketDistributor;

public final class WindHandler {
    private static final int SYNC_INTERVAL = 10;

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        DimensionWind.tick(level);
        if (level.getGameTime() % SYNC_INTERVAL != 0 || level.players().isEmpty()) return;
        ServerMessageWind message = snapshot(level);
        for (ServerPlayer player : level.players()) {
            send(player, message);
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) send(player, snapshot(player.serverLevel()));
    }

    @SubscribeEvent
    public void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) send(player, snapshot(player.serverLevel()));
    }

    private static ServerMessageWind snapshot(ServerLevel level) {
        DimensionWind.Sample wind = DimensionWind.sample(level);
        return new ServerMessageWind(level.dimension().location(), wind.speed(), wind.direction(), level.getSeaLevel());
    }

    private static void send(ServerPlayer player, ServerMessageWind message) {
        NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
