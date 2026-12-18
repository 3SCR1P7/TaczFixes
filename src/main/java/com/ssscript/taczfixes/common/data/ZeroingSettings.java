package com.ssscript.taczfixes.common.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.TreeSet;

public record ZeroingSettings(List<Double> distances, boolean automatic, ResourceLocation switchSound) {
    public static final ZeroingSettings NONE = new ZeroingSettings(List.of(), false, null);

    public static ZeroingSettings parse(JsonObject extension) {
        JsonElement entries = extension.get("zeroing_distances");
        if (!(entries instanceof JsonArray array)) return NONE;

        TreeSet<Double> distances = new TreeSet<>();
        boolean automatic = false;
        for (JsonElement entry : array) {
            if (!entry.isJsonPrimitive()) continue;
            var value = entry.getAsJsonPrimitive();
            if (value.isNumber()) {
                double distance = value.getAsDouble();
                if (Double.isFinite(distance) && distance > 0.0) distances.add(distance);
            } else if (value.isString() && "auto".equals(value.getAsString())) {
                automatic = true;
            }
        }

        JsonElement sound = extension.get("zeroing_switch_sound");
        ResourceLocation switchSound = sound != null && sound.isJsonPrimitive() && sound.getAsJsonPrimitive().isString()
                ? ResourceLocation.tryParse(sound.getAsString()) : null;
        return new ZeroingSettings(List.copyOf(distances), automatic, switchSound);
    }

    public boolean enabled() {
        return automatic || !distances.isEmpty();
    }
}
