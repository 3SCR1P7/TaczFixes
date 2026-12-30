package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.common.data.CustomSlotDefinition;
import com.ssscript.taczfixes.common.data.CustomSlotManager;
import com.ssscript.taczfixes.common.data.GunPosAlterManager;
import com.ssscript.taczfixes.common.util.CustomSlotStorage;
import com.ssscript.taczfixes.common.util.GunColorStorage;
import com.ssscript.taczfixes.common.util.PosAlterStorage;
import com.ssscript.taczfixes.common.util.RefitPresetStorage;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.util.SlotAdapterHelper;
import com.tacz.guns.util.VirtualOemAttachment;
import com.ssscript.taczfixes.common.util.VirtualAttachments;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import com.ssscript.taczfixes.common.util.TaczItemCompat;
import com.ssscript.taczfixes.common.util.ItemNbt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

public class ClientMessageLoadRefitPreset {
    private final ResourceLocation gunId;
    private final RefitPresetStorage.PresetData preset;

    public ClientMessageLoadRefitPreset(ResourceLocation gunId, RefitPresetStorage.PresetData preset) {
        this.gunId = gunId;
        this.preset = preset == null ? null : preset.copy();
    }

    public static void encode(ClientMessageLoadRefitPreset message, FriendlyByteBuf buf) {
        buf.writeResourceLocation(message.gunId);
        buf.writeUtf(RefitPresetStorage.encodeForNetwork(message.preset), 32767);
    }

    public static ClientMessageLoadRefitPreset decode(FriendlyByteBuf buf) {
        ResourceLocation gunId = buf.readResourceLocation();
        RefitPresetStorage.PresetData preset = RefitPresetStorage.decodeFromNetwork(buf.readUtf(32767));
        return new ClientMessageLoadRefitPreset(gunId, preset);
    }

    public static void handle(ClientMessageLoadRefitPreset message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        if (message.preset == null) {
            context.setPacketHandled(true);
            return;
        }
        context.enqueueWork(() -> handleServer(context, message));
        context.setPacketHandled(true);
    }

    private static void handleServer(NetworkEvent.Context context, ClientMessageLoadRefitPreset message) {
        ServerPlayer player = context.getSender();
        if (player == null) return;
        ItemStack gunStack = player.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return;
        if (gun.hasAttachmentLock(gunStack)) return;

        RefitPresetStorage.PresetData preset = message.preset;

        ResourceLocation gunId = gun.getGunId(gunStack);
        if (!message.gunId.equals(gunId)) return;
        Map<String, CustomSlotDefinition> initialCustomSlots = CustomSlotManager.getSlots(gunStack);
        if (!matchesLayout(gunStack, gun, preset, initialCustomSlots)) {
            List<ItemStack> removedItems = new ArrayList<>();
            try {
                replaceAttachments(player, gunStack, gun, gunId, preset, initialCustomSlots, removedItems);
            } finally {
                for (ItemStack item : removedItems) {
                    if (!item.isEmpty() && !player.getInventory().add(item)) player.drop(item, false);
                }
            }
        }
        if (preset.complete) applyCustomization(player, gunStack, gun, preset);
        CustomSlotManager.cascadeUnloadOrphans(player, gunStack);
        AttachmentPropertyManager.postChangeEvent(player, gunStack);
        player.inventoryMenu.broadcastChanges();
        com.tacz.guns.network.NetworkHandler.sendToClientPlayer(com.tacz.guns.network.message.ServerMessageRefreshRefitScreen.INSTANCE, player);
    }

    /** 相同布局只应用外观、位置等设置，避免卸下扩容弹匣时退弹。 */
    private static boolean matchesLayout(ItemStack stack, IGun gun, RefitPresetStorage.PresetData preset,
                                         Map<String, CustomSlotDefinition> customSlots) {
        Map<String, String> slots = new HashMap<>();
        Map<String, String> adapters = new HashMap<>();
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) continue;
            ItemStack item = TaczItemCompat.getAttachment(gun, stack, type);
            IAttachment attachment = IAttachment.getIAttachmentOrNull(item);
            ResourceLocation id = attachment == null ? null : attachment.getAttachmentId(item);
            if (id != null) slots.put(type.name(), id.toString());
            ResourceLocation adapter = SlotAdapterHelper.getSlotAdapter(stack, type);
            if (adapter != null) adapters.put(type.name(), adapter.toString());
        }
        for (String slot : customSlots.keySet()) {
            ResourceLocation id = CustomSlotStorage.getAttachmentId(stack, slot);
            if (id != null) slots.put(slot, id.toString());
            ResourceLocation adapter = CustomSlotStorage.getAdapter(stack, slot);
            if (adapter != null) adapters.put(slot, adapter.toString());
        }
        return slots.equals(preset.slots) && (!preset.complete || adapters.equals(preset.adapters));
    }

    private static void replaceAttachments(ServerPlayer player, ItemStack gunStack, IGun gun, ResourceLocation gunId,
                                           RefitPresetStorage.PresetData preset,
                                           Map<String, CustomSlotDefinition> initialCustomSlots, List<ItemStack> removedItems) {
        boolean virtual = VirtualAttachments.isActive(player);
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) continue;
            ItemStack removed = TaczItemCompat.getAttachment(gun, gunStack, type);
            if (removed.isEmpty()) continue;
            IAttachment removedAttachment = IAttachment.getIAttachmentOrNull(removed);
            ResourceLocation removedId = removedAttachment == null ? null : removedAttachment.getAttachmentId(removed);
            TaczItemCompat.unloadAttachment(gun, gunStack, type);
            if (type == AttachmentType.EXTENDED_MAG) {
                gun.dropAllAmmo(player, gunStack);
            }
            // 原厂内置件(虚拟 OEM 或 builtin_attachments 列表内) 与虚拟配件模式: 卸下不返还, 直接消失
            if (virtual || VirtualOemAttachment.isMarked(removed)
                    || (removedId != null && VirtualOemAttachment.isAllowedVirtualOem(gunId, removedId, type))) {
                continue;
            }
            removedItems.add(removed);
        }
        for (String slot : initialCustomSlots.keySet()) {
            ItemStack removed = CustomSlotStorage.unload(gunStack, slot);
            if (removed.isEmpty()) continue;
            if (virtual || VirtualOemAttachment.isMarked(removed)) continue;
            removedItems.add(removed);
        }

        if (preset.complete) applyStandardAdapters(gunStack, preset);
        for (Map.Entry<String, String> entry : preset.slots.entrySet()) {
            String slotKey = entry.getKey();
            ResourceLocation attachmentId = ResourceLocation.tryParse(entry.getValue());
            if (attachmentId == null) continue;
            CustomSlotDefinition def = CustomSlotManager.getSlot(gunStack, slotKey);
            if (def != null) {
                if (preset.complete) applyCustomAdapter(gunStack, slotKey, def, preset);
                installCustom(player, gun, gunStack, gunId, slotKey, def, attachmentId, removedItems);
                continue;
            }
            AttachmentType type;
            try {
                type = AttachmentType.valueOf(slotKey.toUpperCase(Locale.US));
            } catch (IllegalArgumentException ex) {
                continue;
            }
            if (type == AttachmentType.NONE) continue;
            installStandard(player, gun, gunStack, type, attachmentId, removedItems);
        }
    }

    private static void applyStandardAdapters(ItemStack gunStack, RefitPresetStorage.PresetData preset) {
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) continue;
            ResourceLocation adapter = parseId(preset.adapters.get(type.name()));
            if (adapter != null && SlotAdapterHelper.isSlotAdapterAvailable(gunStack, type, adapter)) {
                SlotAdapterHelper.setSlotAdapter(gunStack, type, adapter);
            } else {
                SlotAdapterHelper.removeSlotAdapter(gunStack, type);
            }
        }
        CustomSlotStorage.clearAdapters(gunStack);
    }

    private static void applyCustomAdapter(ItemStack gunStack, String slot, CustomSlotDefinition def,
                                           RefitPresetStorage.PresetData preset) {
        ResourceLocation adapter = parseId(preset.adapters.get(slot));
        ResourceLocation attachmentId = parseId(preset.slots.get(slot));
        ResourceLocation gunId = IGun.getIGunOrNull(gunStack).getGunId(gunStack);
        ItemStack candidate = attachmentId == null ? ItemStack.EMPTY
                : AttachmentItemBuilder.create().setId(attachmentId).build();
        IAttachment attachment = IAttachment.getIAttachmentOrNull(candidate);
        AttachmentType type = attachment == null ? slotType(def.type) : attachment.getType(candidate);
        boolean allowsAttachment = attachment != null && CustomSlotManager.matchesSlot(def, gunId,
                attachmentId, type);
        boolean adapterAvailable = adapter != null && type != null
                && SlotAdapterHelper.isSlotAdapterAvailable(gunStack, type, adapter)
                && com.tacz.guns.api.TimelessAPI.getCommonSlotAdapterIndex(adapter)
                .map(index -> index.allowsAttachment(attachmentId)).orElse(false);
        if (allowsAttachment && adapterAvailable) {
            CustomSlotStorage.setAdapter(gunStack, slot, adapter);
        }
    }

    private static void applyCustomization(ServerPlayer player, ItemStack gunStack, IGun gun,
                                           RefitPresetStorage.PresetData preset) {
        PosAlterStorage.clear(gunStack);
        preset.posAlter.forEach((slot, value) -> {
            float[] range = GunPosAlterManager.getRange(gunStack, slot);
            if (range != null) {
                PosAlterStorage.set(gunStack, slot, Math.max(range[0], Math.min(range[1], value)));
            }
        });
        applyAppearance(gunStack, preset.appearance.get(""), player);
        if (preset.cosmetics != null) preset.cosmetics.save(gunStack);

        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) continue;
            ItemStack item = TaczItemCompat.getAttachment(gun, gunStack, type);
            if (applyAttachmentSettings(item, type.name(), preset)) {
                TaczItemCompat.installAttachment(gun, gunStack, item);
            }
        }
        for (Map.Entry<String, CustomSlotDefinition> entry : CustomSlotManager.getSlots(gunStack).entrySet()) {
            String slot = entry.getKey();
            applyCustomAdapter(gunStack, slot, entry.getValue(), preset);
            ItemStack item = CustomSlotStorage.get(gunStack, slot);
            if (applyAttachmentSettings(item, slot, preset)) {
                CustomSlotStorage.install(gunStack, slot, item);
            }
        }
    }

    private static ResourceLocation parseId(String value) {
        return value == null ? null : ResourceLocation.tryParse(value);
    }

    private static AttachmentType slotType(String slot) {
        if (slot == null) return null;
        try {
            AttachmentType type = AttachmentType.valueOf(slot.toUpperCase(Locale.ROOT));
            return type == AttachmentType.NONE ? null : type;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static boolean applyAttachmentSettings(ItemStack item, String slot, RefitPresetStorage.PresetData preset) {
        IAttachment attachment = IAttachment.getIAttachmentOrNull(item);
        if (attachment == null) return false;
        ResourceLocation attachmentId = attachment.getAttachmentId(item);
        if (attachmentId == null || !attachmentId.equals(parseId(preset.slots.get(slot)))) return false;
        ResourceLocation variantId = parseId(preset.variants.get(slot));
        boolean validVariant = variantId != null && com.tacz.guns.api.TimelessAPI.getCommonAttachmentVariantIndex(variantId)
                .map(index -> index.appliesTo(attachmentId)).orElse(false);
        if (validVariant) {
            com.tacz.guns.util.VariantHelper.setVariant(item, variantId);
        } else {
            com.tacz.guns.util.VariantHelper.removeVariant(item);
        }
        int zoom = preset.zoomLevels.getOrDefault(slot, 0);
        if (attachment.getZoomNumber(item) != zoom) attachment.setZoomNumber(item, zoom);
        Integer laserColor = preset.laserColors.get(slot);
        if (laserColor != null) {
            attachment.setLaserColor(item, laserColor);
        } else if (attachment.hasCustomLaserColor(item)) {
            ItemNbt.mutate(item, tag -> tag.remove("LaserColor"));
        }
        applyAppearance(item, preset.appearance.get(slot), null);
        return true;
    }

    private static void applyAppearance(ItemStack item, RefitPresetStorage.Appearance appearance, ServerPlayer player) {
        GunColorStorage.clear(item);
        if (appearance != null) {
            GunColorStorage.set(item, appearance.colorArray());
            GunColorStorage.setCamo(item, appearance.camo, player);
        }
    }

    private static void installStandard(ServerPlayer player, IGun gun, ItemStack gunStack,
                                        AttachmentType type, ResourceLocation attachmentId, List<ItemStack> removedItems) {
        // 虚拟配件模式: 不消耗背包, 直接生成虚拟件装上
        if (com.ssscript.taczfixes.common.util.VirtualAttachments.isActive(player)) {
            ItemStack virtual = AttachmentItemBuilder.create().setId(attachmentId).build();
            IAttachment attachment = IAttachment.getIAttachmentOrNull(virtual);
            if (attachment == null || attachment.getType(virtual) != type) return;
            if (!gun.allowAttachment(gunStack, virtual)) return;
            VirtualOemAttachment.mark(virtual);
            com.ssscript.taczfixes.common.compat.arcana.ArcanaSkillBridge.markGenerated(virtual);
            ResourceLocation previousId = gun.getAttachmentId(gunStack, type);
            TaczItemCompat.installAttachment(gun, gunStack, virtual);
            com.ssscript.taczfixes.common.compat.arcana.ArcanaSkillBridge.triggerChangeAttachment(player,
                    com.tacz.guns.api.DefaultAssets.isEmptyAttachmentId(previousId) ? null : previousId.toString(),
                    attachmentId.toString());
            return;
        }
        // 原厂内置候选(builtin_attachments.attachments): 不消耗背包, 直接生成虚拟 OEM 件装上
        if (VirtualOemAttachment.isAllowedVirtualOem(gun.getGunId(gunStack), attachmentId, type)) {
            ItemStack builtin = AttachmentItemBuilder.create().setId(attachmentId).build();
            IAttachment builtinAttachment = IAttachment.getIAttachmentOrNull(builtin);
            if (builtinAttachment == null || builtinAttachment.getType(builtin) != type) return;
            if (!gun.allowAttachment(gunStack, builtin)) return;
            VirtualOemAttachment.mark(builtin);
            com.ssscript.taczfixes.common.compat.arcana.ArcanaSkillBridge.markGenerated(builtin);
            ResourceLocation previousId = gun.getAttachmentId(gunStack, type);
            TaczItemCompat.installAttachment(gun, gunStack, builtin);
            com.ssscript.taczfixes.common.compat.arcana.ArcanaSkillBridge.triggerChangeAttachment(player,
                    com.tacz.guns.api.DefaultAssets.isEmptyAttachmentId(previousId) ? null : previousId.toString(),
                    attachmentId.toString());
            return;
        }
        Inventory source = player.getInventory();
        ItemStack item = findAndTake(source, removedItems, attachmentId, gun, gunStack, type, null);
        if (item.isEmpty()) return;
        TaczItemCompat.installAttachment(gun, gunStack, item);
    }

    private static void installCustom(ServerPlayer player, IGun gun, ItemStack gunStack, ResourceLocation gunId,
                                      String slotKey, CustomSlotDefinition def, ResourceLocation attachmentId,
                                      List<ItemStack> removedItems) {
        if (CustomSlotManager.matchesBlacklist(def, attachmentId)) return;
        if (!CustomSlotManager.isBuiltinCandidate(def, attachmentId)
                && !VirtualAttachments.allowsForSlot(gunStack, slotKey, attachmentId, def)) return;
        if (!CustomSlotManager.isDependenceMet(gunId, gunStack, def)) return;
        // 自定义槽的原厂候选件: 不消耗背包, 直接装上虚拟原厂件
        if (CustomSlotManager.isBuiltinCandidate(def, attachmentId)) {
            CustomSlotStorage.installBuiltin(gunStack, slotKey, attachmentId);
            return;
        }
        // 虚拟配件模式: 不消耗背包, 直接生成虚拟件装上
        if (com.ssscript.taczfixes.common.util.VirtualAttachments.isActive(player)) {
            ItemStack virtual = AttachmentItemBuilder.create().setId(attachmentId).build();
            IAttachment attachment = IAttachment.getIAttachmentOrNull(virtual);
            if (attachment == null) return;
            if (!CustomSlotManager.matchesSlot(def, gunId, attachmentId, attachment.getType(virtual))) {
                return;
            }
            VirtualOemAttachment.mark(virtual);
            CustomSlotStorage.install(gunStack, slotKey, virtual);
            return;
        }
        Inventory source = player.getInventory();
        ItemStack item = findAndTake(source, removedItems, attachmentId, gun, gunStack, null, def);
        if (item.isEmpty()) return;
        CustomSlotStorage.install(gunStack, slotKey, item.copy());
    }

    private static ItemStack findAndTake(Inventory source, List<ItemStack> removedItems, ResourceLocation attachmentId,
                                         IGun gun, ItemStack gunStack, AttachmentType type, CustomSlotDefinition def) {
        // 先复用本次拆下的实物，再从背包补齐，最后才返还剩余配件。
        for (int i = 0; i < removedItems.size() + source.getContainerSize(); i++) {
            ItemStack stack = i < removedItems.size() ? removedItems.get(i) : source.getItem(i - removedItems.size());
            if (stack.isEmpty()) continue;
            IAttachment attachment = IAttachment.getIAttachmentOrNull(stack);
            if (attachment == null) continue;
            if (!attachmentId.equals(attachment.getAttachmentId(stack))) continue;
            if (def == null && (attachment.getType(stack) != type || !gun.allowAttachment(gunStack, stack))) continue;
            if (def != null) {
                boolean match = CustomSlotManager.matchesSlot(def, gun.getGunId(gunStack),
                        attachmentId, attachment.getType(stack));
                if (!match) continue;
            }
            return stack.split(1);
        }
        return ItemStack.EMPTY;
    }
}
