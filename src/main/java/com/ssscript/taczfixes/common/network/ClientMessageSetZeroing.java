package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.common.util.ZeroingHelper;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.Objects;
import java.util.function.Supplier;

/** Synchronizes the active optic and, when provided, its selected zero distance. */
public record ClientMessageSetZeroing(ResourceLocation gunId, String slot, ResourceLocation optic, double distance) {
    public static final double AUTO_DISTANCE = -1.0;

    public static void encode(ClientMessageSetZeroing message, FriendlyByteBuf buf) {
        buf.writeResourceLocation(message.gunId);
        buf.writeUtf(message.slot == null ? "" : message.slot);
        buf.writeBoolean(message.optic != null);
        if (message.optic != null) buf.writeResourceLocation(message.optic);
        buf.writeDouble(message.distance);
    }

    public static ClientMessageSetZeroing decode(FriendlyByteBuf buf) {
        ResourceLocation gunId = buf.readResourceLocation();
        String slot = buf.readUtf();
        ResourceLocation optic = buf.readBoolean() ? buf.readResourceLocation() : null;
        return new ClientMessageSetZeroing(gunId, slot.isEmpty() ? null : slot, optic, buf.readDouble());
    }

    public static void handle(ClientMessageSetZeroing message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || !player.isAlive() || player.isSpectator()) return;
            ItemStack stack = player.getMainHandItem();
            IGun gun = IGun.getIGunOrNull(stack);
            if (gun == null || !message.gunId.equals(gun.getGunId(stack))) return;
            ResourceLocation optic = ZeroingHelper.opticId(stack, message.slot);
            if (!Objects.equals(optic, message.optic) || message.slot != null && optic == null) return;
            var settings = ZeroingHelper.settings(optic);
            boolean automatic = message.distance == AUTO_DISTANCE;
            double distance = message.distance;
            if (automatic) {
                if (!settings.automatic() || !IGunOperator.fromLivingEntity(player).getDataHolder().isAiming) return;
                distance = ZeroingHelper.measureDistance(player);
                if (distance <= 0.0) return;
            } else if (distance != 0.0 && !settings.distances().contains(distance)) {
                return;
            }

            boolean changed = distance > 0.0
                    && (ZeroingHelper.distance(stack, settings, optic) != distance
                    || ZeroingHelper.isAutomatic(stack, settings, optic) != automatic);

            ZeroingHelper.select(stack, message.slot, optic, distance, automatic);
            player.containerMenu.broadcastChanges();
            if (player.containerMenu != player.inventoryMenu) player.inventoryMenu.broadcastChanges();
            if (changed && settings.switchSound() != null) {
                NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new ServerMessageZeroingSound(settings.switchSound()));
            }
        });
        context.setPacketHandled(true);
    }
}
