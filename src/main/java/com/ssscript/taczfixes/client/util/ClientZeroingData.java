package com.ssscript.taczfixes.client.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.data.ZeroingSettings;
import com.ssscript.taczfixes.common.util.ZeroingHelper;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.client.sound.SoundPlayManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

public final class ClientZeroingData {
    private static final FileToIdConverter GUN_SOUNDS = new FileToIdConverter("tacz_sounds", ".ogg");
    private static Map<ResourceLocation, ZeroingSettings> syncedSettings = Map.of();

    private ClientZeroingData() {
    }

    public static void load(Map<ResourceLocation, String> attachmentJson) {
        Map<ResourceLocation, ZeroingSettings> settings = new HashMap<>();
        for (var entry : attachmentJson.entrySet()) {
            try {
                JsonElement root = JsonParser.parseString(entry.getValue());
                if (!root.isJsonObject()) continue;
                JsonElement extension = root.getAsJsonObject().get("taczfixes");
                if (extension != null && extension.isJsonObject()) {
                    settings.put(entry.getKey(), ZeroingSettings.parse(extension.getAsJsonObject()));
                }
            } catch (JsonParseException | IllegalStateException ex) {
                TaczFixesMod.LOGGER.warn("Failed to read zeroing distances for {}", entry.getKey(), ex);
            }
        }
        syncedSettings = Map.copyOf(settings);
    }

    public static void clear() {
        syncedSettings = Map.of();
    }

    public static ZeroingSettings settings(ResourceLocation optic) {
        if (optic == null) return ZeroingSettings.NONE;
        if (Minecraft.getInstance().hasSingleplayerServer()) return ZeroingHelper.settings(optic);
        ZeroingSettings settings = syncedSettings.get(optic);
        if (settings != null) return settings;

        return TimelessAPI.getCommonAttachmentIndex(optic)
                .map(index -> index.getPojo().getData())
                .map(syncedSettings::get)
                .orElse(ZeroingSettings.NONE);
    }

    public static String displayText(ItemStack stack, String slot) {
        ResourceLocation optic = ZeroingHelper.opticId(stack, slot);
        ZeroingSettings settings = settings(optic);
        double distance = ZeroingHelper.distance(stack, settings, optic);
        if (distance <= 0.0) return "";
        BigDecimal metres = BigDecimal.valueOf(distance);
        if (ZeroingHelper.isAutomatic(stack, settings, optic)) {
            metres = metres.setScale(1, RoundingMode.HALF_UP);
        }
        return metres.stripTrailingZeros().toPlainString() + " m";
    }

    public static void playSwitchSound(ResourceLocation sound) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        if (minecraft.getResourceManager().getResource(GUN_SOUNDS.idToFile(sound)).isPresent()) {
            SoundPlayManager.playClientSound(minecraft.player, sound, 1.0F, 1.0F, 16);
        } else {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(sound), 1.0F));
        }
    }
}
