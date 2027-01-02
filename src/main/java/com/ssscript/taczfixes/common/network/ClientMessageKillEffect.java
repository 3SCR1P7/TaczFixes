package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.GunArchive.KillEffect;
import com.tacz.guns.api.item.IGun;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

public record ClientMessageKillEffect(ResourceLocation gunId, int slot, KillEffect effect, int size,
                                      Set<EntityType<?>> targets) {
    // Outside the valid range [25, 200]. An older server ignores a finish update entirely.
    private static final int FINISH_EXTENSION = 0;
    private static final int NEW_FINISH_EXTENSION = 1;

    public static void encode(ClientMessageKillEffect message, FriendlyByteBuf buf) {
        buf.writeResourceLocation(message.gunId);
        buf.writeByte(message.slot);
        // Preserve the legacy selection and target list before the optional finish extension.
        buf.writeEnum(message.effect.followsFinish() ? KillEffect.NONE : message.effect);
        int marker = message.effect.usesExtendedId() ? NEW_FINISH_EXTENSION : FINISH_EXTENSION;
        buf.writeByte(message.effect.followsFinish() ? marker : message.size);
        if (message.targets != null) {
            buf.writeVarInt(message.targets.size());
            for (EntityType<?> type : message.targets) buf.writeVarInt(BuiltInRegistries.ENTITY_TYPE.getId(type));
        } else if (message.effect.followsFinish()) {
            buf.writeVarInt(0);
        }
        if (message.effect.followsFinish()) {
            buf.writeEnum(message.effect);
            buf.writeByte(message.size);
            buf.writeBoolean(message.targets != null);
        }
    }

    public static ClientMessageKillEffect decode(FriendlyByteBuf buf) {
        ResourceLocation gunId = buf.readResourceLocation();
        int slot = buf.readUnsignedByte();
        KillEffect effect = buf.readEnum(KillEffect.class);
        // Older clients sent only the selection. Preserve the existing size in that case.
        int size = buf.isReadable() ? buf.readUnsignedByte() : -1;
        Set<EntityType<?>> targets = buf.isReadable() ? readTargets(buf) : null;
        if (effect == KillEffect.NONE && (size == FINISH_EXTENSION || size == NEW_FINISH_EXTENSION) && buf.isReadable()) {
            effect = buf.readEnum(KillEffect.class);
            size = buf.readUnsignedByte();
            if (!buf.readBoolean()) targets = null;
        }
        return new ClientMessageKillEffect(gunId, slot, effect, size, targets);
    }

    // Use synced registry indices only on the wire. The gun stores namespaced IDs.
    private static Set<EntityType<?>> readTargets(FriendlyByteBuf buf) {
        var registry = BuiltInRegistries.ENTITY_TYPE;
        int count = buf.readVarInt();
        if (count < 0 || count > registry.size()) throw new IllegalArgumentException("Invalid kill effect target count");
        Set<EntityType<?>> targets = new HashSet<>();
        for (int i = 0; i < count; i++) {
            int id = buf.readVarInt();
            EntityType<?> type = registry.byId(id);
            if (type == null || registry.getId(type) != id || !DefaultAttributes.hasSupplier(type)) {
                throw new IllegalArgumentException("Invalid kill effect target");
            }
            targets.add(type);
        }
        return Set.copyOf(targets);
    }

    public static void handle(ClientMessageKillEffect message, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || player.getInventory().selected != message.slot) return;
            ItemStack stack = player.getMainHandItem();
            IGun gun = IGun.getIGunOrNull(stack);
            if (gun == null || !message.gunId.equals(gun.getGunId(stack))) return;
            int size = message.size == -1 ? GunArchive.effectSize(stack) : message.size;
            GunArchive.selectEffect(player, stack, message.effect, size, message.targets);
            player.inventoryMenu.broadcastChanges();
        });
        context.setPacketHandled(true);
    }
}
