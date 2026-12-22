package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.client.util.dual.WeaponPoseSync;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ServerMessageWeaponPose(int entityId, ClientMessageWeaponPose frame) {
    public static void encode(ServerMessageWeaponPose message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entityId);
        ClientMessageWeaponPose.encode(message.frame, buf);
    }

    public static ServerMessageWeaponPose decode(FriendlyByteBuf buf) {
        return new ServerMessageWeaponPose(buf.readVarInt(), ClientMessageWeaponPose.decode(buf));
    }

    public static void handle(ServerMessageWeaponPose message, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> WeaponPoseSync.receive(message.entityId, message.frame));
        context.setPacketHandled(true);
    }
}
