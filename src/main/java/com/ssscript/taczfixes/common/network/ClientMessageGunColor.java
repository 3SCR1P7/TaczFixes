package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.common.util.TaczItemCompat;
import com.ssscript.taczfixes.common.util.ItemNbt;
import com.ssscript.taczfixes.common.util.CustomSlotStorage;
import com.ssscript.taczfixes.common.util.GunColorStorage;
import com.ssscript.taczfixes.common.compat.LrWeapons;
import com.ssscript.taczfixes.common.util.GunCosmetics;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.Supplier;

/** 客户端改装界面把调色板与动态迷彩同步到服务端。 slotId 为空表示枪械本体, 否则为配件。 */
public class ClientMessageGunColor {
    private final String slotId;
    private final int[] targets;
    private final String camo;
    private final GunCosmetics cosmetics;

    public ClientMessageGunColor(String slotId, int[] targets) {
        this(slotId, targets, "");
    }

    public ClientMessageGunColor(String slotId, int[] targets, String camo) {
        this(slotId, targets, camo, null);
    }

    public ClientMessageGunColor(String slotId, int[] targets, String camo, GunCosmetics cosmetics) {
        this.slotId = slotId == null ? "" : slotId;
        this.targets = targets == null ? new int[0] : targets;
        String safe = camo == null ? "" : camo;
        this.camo = safe.length() > GunColorStorage.MAX_CAMO_LENGTH
                ? safe.substring(0, GunColorStorage.MAX_CAMO_LENGTH) : safe;
        this.cosmetics = cosmetics;
    }

    public static void encode(ClientMessageGunColor message, FriendlyByteBuf buf) {
        buf.writeUtf(message.slotId);
        buf.writeVarIntArray(message.targets);
        buf.writeUtf(message.camo, GunColorStorage.MAX_CAMO_LENGTH);
        if (message.cosmetics != null) message.cosmetics.encode(buf);
    }

    public static ClientMessageGunColor decode(FriendlyByteBuf buf) {
        String slotId = buf.readUtf();
        int[] targets = buf.readVarIntArray();
        String camo = buf.readUtf(GunColorStorage.MAX_CAMO_LENGTH);
        GunCosmetics cosmetics = buf.isReadable() ? GunCosmetics.decode(buf) : null;
        return new ClientMessageGunColor(slotId, targets, camo, cosmetics);
    }

    public static void handle(ClientMessageGunColor message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> handleServer(context, message));
        context.setPacketHandled(true);
    }

    private static void handleServer(NetworkEvent.Context context, ClientMessageGunColor message) {
        ServerPlayer player = context.getSender();
        if (player == null) return;
        ItemStack gunStack = player.getMainHandItem();
        if (IGun.getIGunOrNull(gunStack) == null
                && (!message.slotId.isEmpty() || !LrWeapons.supports(gunStack))) return;
        int[] targets = message.targets;
        if (targets.length > GunColorStorage.MAX_CLUSTERS) {
            targets = Arrays.copyOf(targets, GunColorStorage.MAX_CLUSTERS);
        }
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (message.slotId.isEmpty()) {
            GunColorStorage.set(gunStack, targets);
            GunColorStorage.setCamo(gunStack, message.camo);
            if (message.cosmetics != null) message.cosmetics.save(gunStack);
        } else if (message.slotId.startsWith("t:")) {
            AttachmentType type;
            try {
                type = AttachmentType.valueOf(message.slotId.substring(2).toUpperCase(Locale.US));
            } catch (IllegalArgumentException ex) {
                return;
            }
            ItemStack item = gun == null ? ItemStack.EMPTY : TaczItemCompat.getAttachment(gun, gunStack, type);
            if (item.isEmpty()) return;
            GunColorStorage.set(item, targets);
            GunColorStorage.setCamo(item, message.camo);
            CompoundTag tag = ItemNbt.getOrCreate(gunStack);
            CompoundTag attachmentTag = new CompoundTag();
            item.save(com.ssscript.taczfixes.common.util.RegistryAccessHelper.provider(), attachmentTag);
            tag.put(com.tacz.guns.api.item.nbt.GunItemDataAccessor.GUN_ATTACHMENT_BASE + type.name(), attachmentTag);
        } else {
            ItemStack item = CustomSlotStorage.getPhysical(gunStack, message.slotId);
            if (item.isEmpty()) return;
            GunColorStorage.set(item, targets);
            GunColorStorage.setCamo(item, message.camo);
            CompoundTag tag = ItemNbt.getOrCreate(gunStack);
            CompoundTag slots = tag.contains(CustomSlotStorage.TAG_KEY, 10)
                    ? tag.getCompound(CustomSlotStorage.TAG_KEY) : new CompoundTag();
            slots.put(message.slotId, ItemNbt.saveStack(item));
            tag.put(CustomSlotStorage.TAG_KEY, slots);
        }
        player.inventoryMenu.broadcastChanges();
    }
}
