package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.client.util.ClientZeroingData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ServerMessageZeroingSound(ResourceLocation sound) {
    public static void encode(ServerMessageZeroingSound message, FriendlyByteBuf buf) {
        buf.writeResourceLocation(message.sound);
    }

    public static ServerMessageZeroingSound decode(FriendlyByteBuf buf) {
        return new ServerMessageZeroingSound(buf.readResourceLocation());
    }

    public static void handle(ServerMessageZeroingSound message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientZeroingData.playSwitchSound(message.sound)));
        context.setPacketHandled(true);
    }
}
