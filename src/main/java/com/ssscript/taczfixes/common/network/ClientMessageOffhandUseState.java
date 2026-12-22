package com.ssscript.taczfixes.common.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

public final class ClientMessageOffhandUseState {
    private final boolean using;

    public ClientMessageOffhandUseState(boolean using) {
        this.using = using;
    }

    public static void encode(ClientMessageOffhandUseState packet, FriendlyByteBuf buffer) {
        buffer.writeBoolean(packet.using);
    }

    public static ClientMessageOffhandUseState decode(FriendlyByteBuf buffer) {
        return new ClientMessageOffhandUseState(buffer.readBoolean());
    }

    public static void handle(ClientMessageOffhandUseState packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        // 兼容旧客户端的消息编号。物品使用由原版处理。
        context.setPacketHandled(true);
    }
}
