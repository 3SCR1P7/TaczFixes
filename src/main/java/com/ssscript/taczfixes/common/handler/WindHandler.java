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
    private final java.util.Map<ServerLevel, ServerMessageWind> lastBroadcast = new java.util.WeakHashMap<>();
    private static final int SYNC_INTERVAL = 10;

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        DimensionWind.tick(level);
        if (level.getGameTime() % SYNC_INTERVAL != 0 || level.players().isEmpty()) return;
        ServerMessageWind message = snapshot(level);
        if (message.equals(lastBroadcast.put(level, message))) return;
        for (ServerPlayer player : level.players()) {
            send(player, message);
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncPlayer(player);
    }

    @SubscribeEvent
    public void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncPlayer(player);
    }

    private void syncPlayer(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        ServerMessageWind current = snapshot(level);
        // 新玩家可能收到两次周期广播之间的临时风况。
        if (!current.equals(lastBroadcast.get(level))) lastBroadcast.remove(level);
        send(player, current);
    }

    private static ServerMessageWind snapshot(ServerLevel level) {
        DimensionWind.Sample wind = DimensionWind.sample(level);
        return new ServerMessageWind(level.dimension().location(), wind.speed(), wind.direction(), level.getSeaLevel());
    }

    private static void send(ServerPlayer player, ServerMessageWind message) {
        NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
