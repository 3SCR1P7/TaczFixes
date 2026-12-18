package com.ssscript.taczfixes.common.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.TreeSet;

public record ZeroingSettings(List<Double> distances, boolean automatic, ResourceLocation switchSound) {
    public static final ZeroingSettings EMPTY = new ZeroingSettings(List.of(), false, null);

    public static ZeroingSettings parse(JsonObject extension) {
        var distances = new TreeSet<Double>();
        boolean automatic = false;
        JsonElement entries = extension.get("zeroing_distances");
        if (entries != null && entries.isJsonArray()) {
            for (JsonElement entry : entries.getAsJsonArray()) {
                if (!entry.isJsonPrimitive()) continue;
                var value = entry.getAsJsonPrimitive();
                if (value.isNumber()) {
                    double distance = value.getAsDouble();
                    if (Double.isFinite(distance) && distance > 0.0) distances.add(distance);
                } else if (value.isString() && "auto".equals(value.getAsString())) {
                    automatic = true;
                }
            }
        }
        JsonElement sound = extension.get("zeroing_switch_sound");
        ResourceLocation soundId = sound != null && sound.isJsonPrimitive() && sound.getAsJsonPrimitive().isString()
                ? ResourceLocation.tryParse(sound.getAsString()) : null;
        return new ZeroingSettings(List.copyOf(distances), automatic, soundId);
    }

    public boolean enabled() {
        return automatic || !distances.isEmpty();
    }
}
