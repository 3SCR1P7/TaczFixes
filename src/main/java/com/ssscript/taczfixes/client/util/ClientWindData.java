package com.ssscript.taczfixes.client.util;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.data.AttachmentTaczFixesData;
import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.ssscript.taczfixes.common.data.CustomSlotManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.network.DataType;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Wind prediction uses the gun-pack data supplied by the connected server. */
public final class ClientWindData {
    private static final Gson GSON = new Gson();
    private static volatile Data data;

    private ClientWindData() {
    }

    public static void load(Map<DataType, Map<ResourceLocation, String>> cache) {
        data = new Data(read(cache, DataType.GUN_DATA, GunTaczFixesData.class),
                read(cache, DataType.ATTACHMENT_DATA, AttachmentTaczFixesData.class),
                read(cache, DataType.SLOT_ADAPTER_DATA, AttachmentTaczFixesData.class));
    }

    public static void clear() {
        data = null;
    }

    public static double sensitivity(ItemStack stack, IGun gun) {
        ResourceLocation id = gun.getGunId(stack);
        Data current = data;
        if (Minecraft.getInstance().hasSingleplayerServer() || current == null) {
            return AttachmentTaczFixesManager.applyWindSensitivity(stack, id);
        }
        ResourceLocation dataId = TaczFixesDataManager.resolveDataId(id);
        GunTaczFixesData gunData = dataId == null ? null : current.guns.get(dataId);
        var config = gunData == null ? null : gunData.attachment_slots;
        var slots = CustomSlotManager.resolveEntries(stack,
                config == null || config.slots == null ? Map.of() : config.slots, current::attachment);
        return AttachmentTaczFixesManager.applyWindSensitivity(stack, TaczFixesDataManager.windSensitivity(gunData),
                slots, current::attachment, current::adapter);
    }

    public static AttachmentTaczFixesManager.FlightProperties flightProperties(ItemStack stack, float gravity,
                                                                                float friction, float lifeSeconds) {
        Data current = data;
        if (Minecraft.getInstance().hasSingleplayerServer() || current == null) {
            return AttachmentTaczFixesManager.flightProperties(stack, gravity, friction, lifeSeconds,
                    AttachmentTaczFixesManager::resolveData, AttachmentTaczFixesManager::get);
        }
        return AttachmentTaczFixesManager.flightProperties(stack, gravity, friction, lifeSeconds,
                current::attachment, current::adapter);
    }

    private static <T> Map<ResourceLocation, T> read(Map<DataType, Map<ResourceLocation, String>> cache,
                                                    DataType type, Class<T> target) {
        Map<ResourceLocation, T> result = new HashMap<>();
        for (var entry : cache.getOrDefault(type, Map.of()).entrySet()) {
            try {
                JsonElement root = JsonParser.parseString(entry.getValue());
                if (!root.isJsonObject()) continue;
                JsonElement extension = root.getAsJsonObject().get("taczfixes");
                if (extension != null && extension.isJsonObject()) {
                    result.put(entry.getKey(), GSON.fromJson(extension, target));
                }
            } catch (JsonParseException | IllegalStateException ex) {
                TaczFixesMod.LOGGER.warn("Failed to read wind prediction data for {}", entry.getKey(), ex);
            }
        }
        return Map.copyOf(result);
    }

    private record Data(Map<ResourceLocation, GunTaczFixesData> guns,
                        Map<ResourceLocation, AttachmentTaczFixesData> attachments,
                        Map<ResourceLocation, AttachmentTaczFixesData> adapters) {
        private AttachmentTaczFixesData attachment(ResourceLocation id) {
            if (id == null) return null;
            AttachmentTaczFixesData direct = attachments.get(id);
            if (direct != null) return direct;
            return TimelessAPI.getCommonAttachmentIndex(id).map(index -> index.getPojo().getData())
                    .map(attachments::get).orElse(null);
        }

        private AttachmentTaczFixesData adapter(ResourceLocation id) {
            return id == null ? null : adapters.get(id);
        }
    }
}
