package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.common.util.DimensionWind;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ServerMessageWind(ResourceLocation dimension, double speed, double direction, int seaLevel) {
    public static void encode(ServerMessageWind message, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(message.dimension);
        buffer.writeDouble(message.speed);
        buffer.writeDouble(message.direction);
        buffer.writeVarInt(message.seaLevel);
    }

    public static ServerMessageWind decode(FriendlyByteBuf buffer) {
        return new ServerMessageWind(buffer.readResourceLocation(), buffer.readDouble(), buffer.readDouble(), buffer.readVarInt());
    }

    public static void handle(ServerMessageWind message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DimensionWind.receive(message.dimension, message.speed, message.direction, message.seaLevel));
        context.setPacketHandled(true);
    }
}
