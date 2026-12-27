package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.client.handler.BlindFireClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ServerMessageBlindFire(int entityId, boolean active) {
    public static void encode(ServerMessageBlindFire message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entityId);
        buf.writeBoolean(message.active);
    }

    public static ServerMessageBlindFire decode(FriendlyByteBuf buf) {
        return new ServerMessageBlindFire(buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(ServerMessageBlindFire message, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> BlindFireClient.receive(message.entityId, message.active));
        context.setPacketHandled(true);
    }
}
