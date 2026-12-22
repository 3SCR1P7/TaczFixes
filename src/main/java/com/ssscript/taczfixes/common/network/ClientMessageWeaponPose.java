package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.common.compat.LrWeapons;
import com.tacz.guns.api.item.IGun;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/** Visual transforms only. The server supplies the actor and checks the equipped weapon. */
public record ClientMessageWeaponPose(InteractionHand hand, ResourceLocation weapon, byte[] data) {
    public static final int MAX_BYTES = 2048;
    private static final Map<ServerPlayer, Budget[]> SENDERS = new WeakHashMap<>();

    public static ResourceLocation weaponId(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? LrWeapons.weaponId(stack) : gun.getGunId(stack);
    }

    public static void encode(ClientMessageWeaponPose frame, FriendlyByteBuf buf) {
        buf.writeBoolean(frame.hand == InteractionHand.OFF_HAND);
        buf.writeResourceLocation(frame.weapon);
        buf.writeByteArray(frame.data);
    }

    public static ClientMessageWeaponPose decode(FriendlyByteBuf buf) {
        InteractionHand hand = buf.readBoolean() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return new ClientMessageWeaponPose(hand, buf.readResourceLocation(), buf.readByteArray(MAX_BYTES));
    }

    public static void handle(ClientMessageWeaponPose frame, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || !player.isAlive() || player.isSpectator()) return;
            Budget[] hands = SENDERS.computeIfAbsent(player, key -> new Budget[]{new Budget(), new Budget()});
            if (!hands[frame.hand.ordinal()].accept(player.tickCount)) return;
            if (!frame.weapon.equals(weaponId(player.getItemInHand(frame.hand)))) return;
            NetworkHandler.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player),
                    new ServerMessageWeaponPose(player.getId(), frame));
        });
        context.setPacketHandled(true);
    }

    // One sample per tick and hand, with room for packets arriving in a short burst.
    private static final class Budget {
        private int tick;
        private int remaining = 3;

        boolean accept(int now) {
            remaining = Math.min(3, remaining + Math.max(0, now - tick));
            tick = now;
            if (remaining == 0) return false;
            remaining--;
            return true;
        }
    }
}
