package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.common.util.GunStickers;
import com.tacz.guns.api.item.IGun;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ClientMessageGunStickers(ResourceLocation gunId, int slot, GunStickers stickers) {
    public static void encode(ClientMessageGunStickers message, FriendlyByteBuf buf) {
        buf.writeResourceLocation(message.gunId);
        buf.writeByte(message.slot);
        buf.writeByteArray(message.stickers.encode());
    }

    public static ClientMessageGunStickers decode(FriendlyByteBuf buf) {
        return new ClientMessageGunStickers(buf.readResourceLocation(), buf.readUnsignedByte(),
                GunStickers.decode(buf.readByteArray(GunStickers.MAX_BYTES)));
    }

    public static void handle(ClientMessageGunStickers message, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || message.stickers == null || player.getInventory().selected != message.slot) return;
            ItemStack stack = player.getMainHandItem();
            IGun gun = IGun.getIGunOrNull(stack);
            if (gun == null || !message.gunId.equals(gun.getGunId(stack))) return;
            GunStickers previous = GunStickers.decode(GunStickers.stored(stack));
            if (previous != null && !message.stickers.keepsPositions(previous)) return;
            message.stickers.save(stack);
            player.inventoryMenu.broadcastChanges();
        });
        context.setPacketHandled(true);
    }
}
