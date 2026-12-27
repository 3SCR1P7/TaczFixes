package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.common.handler.BlindFireHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ClientMessageBlindFire(boolean active) {
    public static void encode(ClientMessageBlindFire message, FriendlyByteBuf buf) {
        buf.writeBoolean(message.active);
    }

    public static ClientMessageBlindFire decode(FriendlyByteBuf buf) {
        return new ClientMessageBlindFire(buf.readBoolean());
    }

    public static void handle(ClientMessageBlindFire message, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> {
            var player = context.getSender();
            if (player != null) BlindFireHandler.update(player, message.active);
        });
        context.setPacketHandled(true);
    }
}
