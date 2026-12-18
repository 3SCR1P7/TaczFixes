package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.client.util.ClientZeroingData;
import com.ssscript.taczfixes.common.util.DistExecutor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;

import java.util.function.Supplier;

public record ServerMessageZeroingSound(ResourceLocation sound) {
    public static void encode(ServerMessageZeroingSound message, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(message.sound);
    }

    public static ServerMessageZeroingSound decode(FriendlyByteBuf buffer) {
        return new ServerMessageZeroingSound(buffer.readResourceLocation());
    }

    public static void handle(ServerMessageZeroingSound message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientZeroingData.playSwitchSound(message.sound)));
        context.setPacketHandled(true);
    }
}
