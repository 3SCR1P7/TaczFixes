package com.ssscript.taczfixes.common.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ssscript.taczfixes.TaczFixesMod;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** Named refit presets and portable share codes. */
public final class RefitPresetStorage {
    private static final Gson GSON = new Gson();
    private static final Gson FILE_GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_ENTRIES = 128;
    private static final int MAX_DECODED_CODE_BYTES = 262144;
    public static final int MAX_CODE_LENGTH = 43692;
    private static final String SHARE_CODE_PREFIX = "T1";
    private static final String LEGACY_NAME = "default";
    private static final Map<ResourceLocation, Map<String, PresetData>> PRESETS = new LinkedHashMap<>();
    private static boolean loaded;

    private RefitPresetStorage() {
    }

    public static List<String> getPresetNames(ResourceLocation gunId) {
        ensureLoaded();
        Map<String, PresetData> presets = PRESETS.get(gunId);
        return presets == null ? List.of() : new ArrayList<>(presets.keySet());
    }

    public static PresetData getPreset(ResourceLocation gunId, String name) {
        ensureLoaded();
        Map<String, PresetData> presets = PRESETS.get(gunId);
        PresetData preset = presets == null ? null : presets.get(name);
        return preset == null ? null : preset.copy();
    }

    public static boolean hasPreset(ResourceLocation gunId, String name) {
        ensureLoaded();
        Map<String, PresetData> presets = PRESETS.get(gunId);
        return presets != null && presets.containsKey(name);
    }

    public static void savePreset(ResourceLocation gunId, String name, PresetData preset) {
        ensureLoaded();
        PRESETS.computeIfAbsent(gunId, ignored -> new LinkedHashMap<>()).put(name, preset.copy());
        writeFile();
    }

    public static void removePreset(ResourceLocation gunId, String name) {
        ensureLoaded();
        Map<String, PresetData> presets = PRESETS.get(gunId);
        if (presets != null && presets.remove(name) != null) {
            if (presets.isEmpty()) PRESETS.remove(gunId);
            writeFile();
        }
    }

    public static String exportCode(ResourceLocation gunId, String name, PresetData preset) {
        byte[] json = GSON.toJson(toShareMap(gunId, name, preset)).getBytes(StandardCharsets.UTF_8);
        byte[] compressed = compress(json);
        boolean useCompression = compressed.length < json.length;
        byte[] payload = new byte[(useCompression ? compressed.length : json.length) + 1];
        payload[0] = (byte) (useCompression ? 1 : 0);
        System.arraycopy(useCompression ? compressed : json, 0, payload, 1, payload.length - 1);
        return SHARE_CODE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(payload);
    }

    public static String encodeForNetwork(PresetData preset) {
        return GSON.toJson(preset.copy().toMap());
    }

    public static PresetData decodeFromNetwork(String json) {
        try {
            PresetData data = GSON.fromJson(json, PresetData.class);
            return data != null && data.sanitize() ? data : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    public static ImportedCode importCode(String code) {
        if (code == null) return null;
        code = code.trim();
        if (code.length() <= SHARE_CODE_PREFIX.length()
                || code.length() > MAX_CODE_LENGTH || !code.startsWith(SHARE_CODE_PREFIX)) return null;
        try {
            byte[] payload = Base64.getUrlDecoder().decode(code.substring(SHARE_CODE_PREFIX.length()));
            if (payload.length < 2 || (payload[0] != 0 && payload[0] != 1)) return null;
            byte[] jsonBytes = payload[0] == 1
                    ? decompress(payload, 1, payload.length - 1) : copyPayload(payload);
            JsonObject json = JsonParser.parseString(new String(jsonBytes, StandardCharsets.UTF_8)).getAsJsonObject();
            ResourceLocation gunId = ResourceLocation.tryParse(json.get("g").getAsString());
            String name = json.get("n").getAsString();
            JsonObject presetJson = expandSharePreset(json);
            if (!presetJson.has("slots") || !presetJson.get("slots").isJsonObject()) return null;
            PresetData data = GSON.fromJson(presetJson, PresetData.class);
            if (gunId == null || name.isBlank() || !data.sanitize()) return null;
            return new ImportedCode(gunId, name, data);
        } catch (Exception e) {
            TaczFixesMod.LOGGER.warn("taczfixes: failed to parse refit preset code", e);
            return null;
        }
    }

    private static Map<String, Object> toShareMap(ResourceLocation gunId, String name, PresetData preset) {
        PresetData copy = preset.copy();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("g", gunId.toString());
        out.put("n", name);
        if (copy.complete) out.put("c", true);
        out.put("s", copy.slots);
        putIfPresent(out, "l", copy.laserColors);
        putIfPresent(out, "v", copy.variants);
        putIfPresent(out, "z", copy.zoomLevels);
        putIfPresent(out, "p", copy.posAlter);
        putIfPresent(out, "a", copy.adapters);
        if (copy.cosmetics != null) out.put("e", copy.cosmetics);
        if (!copy.appearance.isEmpty()) {
            Map<String, Object> appearance = new LinkedHashMap<>();
            copy.appearance.forEach((slot, value) -> {
                Map<String, Object> compact = new LinkedHashMap<>();
                if (!value.colors.isEmpty()) compact.put("c", value.colors);
                if (!value.camo.isEmpty()) compact.put("m", value.camo);
                if (!compact.isEmpty()) appearance.put(slot, compact);
            });
            if (!appearance.isEmpty()) out.put("o", appearance);
        }
        return out;
    }

    private static void putIfPresent(Map<String, Object> target, String key, Map<?, ?> value) {
        if (value != null && !value.isEmpty()) target.put(key, value);
    }

    private static JsonObject expandSharePreset(JsonObject compact) {
        JsonObject expanded = new JsonObject();
        if (compact.has("c")) expanded.add("complete", compact.get("c"));
        copyField(compact, expanded, "s", "slots");
        copyField(compact, expanded, "l", "laserColors");
        copyField(compact, expanded, "v", "variants");
        copyField(compact, expanded, "z", "zoomLevels");
        copyField(compact, expanded, "p", "posAlter");
        copyField(compact, expanded, "a", "adapters");
        copyField(compact, expanded, "e", "cosmetics");
        if (compact.has("o") && compact.get("o").isJsonObject()) {
            JsonObject appearance = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : compact.getAsJsonObject("o").entrySet()) {
                if (!entry.getValue().isJsonObject()) continue;
                JsonObject value = entry.getValue().getAsJsonObject();
                JsonObject fullValue = new JsonObject();
                copyField(value, fullValue, "c", "colors");
                copyField(value, fullValue, "m", "camo");
                appearance.add(entry.getKey(), fullValue);
            }
            expanded.add("appearance", appearance);
        }
        return expanded;
    }

    private static void copyField(JsonObject source, JsonObject target, String compact, String full) {
        if (source.has(compact)) target.add(full, source.get(compact));
    }

    private static byte[] compress(byte[] input) {
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION, true);
        deflater.setInput(input);
        deflater.finish();
        ByteArrayOutputStream output = new ByteArrayOutputStream(input.length);
        byte[] buffer = new byte[1024];
        while (!deflater.finished()) {
            int count = deflater.deflate(buffer);
            if (count == 0) break;
            output.write(buffer, 0, count);
        }
        deflater.end();
        return output.toByteArray();
    }

    private static byte[] decompress(byte[] input, int offset, int length) throws DataFormatException {
        Inflater inflater = new Inflater(true);
        inflater.setInput(input, offset, length);
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(input.length * 3, 8192));
        byte[] buffer = new byte[1024];
        try {
            while (!inflater.finished()) {
                int count = inflater.inflate(buffer);
                if (count > 0) {
                    if (output.size() + count > MAX_DECODED_CODE_BYTES) return null;
                    output.write(buffer, 0, count);
                } else if (inflater.needsDictionary() || inflater.needsInput()) {
                    return null;
                } else {
                    return null;
                }
            }
            return output.toByteArray();
        } finally {
            inflater.end();
        }
    }

    private static byte[] copyPayload(byte[] payload) {
        byte[] json = new byte[payload.length - 1];
        System.arraycopy(payload, 1, json, 0, json.length);
        return json;
    }

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        Path file = getFile();
        if (!Files.exists(file)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> gunEntry : root.entrySet()) {
                ResourceLocation gunId = ResourceLocation.tryParse(gunEntry.getKey());
                if (gunId == null || !gunEntry.getValue().isJsonObject()) continue;
                Map<String, PresetData> presets = new LinkedHashMap<>();
                JsonObject named = gunEntry.getValue().getAsJsonObject();
                boolean legacyFlat = named.size() > 0 && named.entrySet().stream()
                        .allMatch(entry -> entry.getValue().isJsonPrimitive()
                                && entry.getValue().getAsJsonPrimitive().isString());
                if (legacyFlat) {
                    PresetData data = parseStoredPreset(named);
                    if (data != null && data.sanitize()) presets.put(LEGACY_NAME, data);
                    if (!presets.isEmpty()) PRESETS.put(gunId, presets);
                    continue;
                }
                for (Map.Entry<String, JsonElement> presetEntry : named.entrySet()) {
                    PresetData data = parseStoredPreset(presetEntry.getValue());
                    if (data != null && data.sanitize()) presets.put(presetEntry.getKey(), data);
                }
                if (!presets.isEmpty()) PRESETS.put(gunId, presets);
            }
        } catch (Exception e) {
            TaczFixesMod.LOGGER.warn("taczfixes: failed to load refit presets", e);
        }
    }

    private static PresetData parseStoredPreset(JsonElement element) {
        if (!element.isJsonObject()) return null;
        JsonObject object = element.getAsJsonObject();
        if (object.has("slots") && object.get("slots").isJsonObject()) return GSON.fromJson(object, PresetData.class);
        PresetData legacy = new PresetData();
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isString()) continue;
            String value = entry.getValue().getAsString();
            if (ResourceLocation.tryParse(value) != null) legacy.slots.put(entry.getKey(), value);
        }
        return legacy.slots.isEmpty() ? null : legacy;
    }

    private static void writeFile() {
        try {
            Path file = getFile();
            Files.createDirectories(file.getParent());
            Map<String, Map<String, PresetData>> out = new TreeMap<>();
            PRESETS.forEach((gunId, presets) -> out.put(gunId.toString(), presets));
            Files.writeString(file, FILE_GSON.toJson(out));
        } catch (Exception e) {
            TaczFixesMod.LOGGER.warn("taczfixes: failed to save refit presets", e);
        }
    }

    private static Path getFile() {
        return TaczFixesCache.file("refit_presets.json");
    }

    public static final class PresetData {
        public boolean complete;
        // Missing on older presets. An explicit disabled style still restores the saved settings.
        public GunCosmetics cosmetics;
        public Map<String, Integer> laserColors = new LinkedHashMap<>();
        public Map<String, String> slots = new LinkedHashMap<>();
        public Map<String, String> variants = new LinkedHashMap<>();
        public Map<String, Integer> zoomLevels = new LinkedHashMap<>();
        public Map<String, Float> posAlter = new LinkedHashMap<>();
        public Map<String, String> adapters = new LinkedHashMap<>();
        public Map<String, Appearance> appearance = new LinkedHashMap<>();

        public PresetData copy() {
            PresetData copy = new PresetData();
            copy.complete = complete;
            copy.cosmetics = cosmetics;
            copy.laserColors.putAll(laserColors);
            copy.slots.putAll(slots);
            copy.variants.putAll(variants);
            copy.zoomLevels.putAll(zoomLevels);
            copy.posAlter.putAll(posAlter);
            copy.adapters.putAll(adapters);
            appearance.forEach((slot, value) -> copy.appearance.put(slot, value.copy()));
            return copy;
        }

        public boolean sanitize() {
            if (cosmetics != null && cosmetics.colors().stream().anyMatch(c -> c < 0 || c > 0xFFFFFF)) return false;
            if (!limit(slots) || !limit(variants) || !limit(zoomLevels) || !limit(posAlter)
                    || !limit(adapters) || !limit(appearance) || !limit(laserColors)) return false;
            slots.entrySet().removeIf(entry -> !validSlot(entry.getKey())
                    || entry.getValue() == null || ResourceLocation.tryParse(entry.getValue()) == null);
            variants.entrySet().removeIf(entry -> !validSlot(entry.getKey())
                    || entry.getValue() == null || ResourceLocation.tryParse(entry.getValue()) == null);
            zoomLevels.entrySet().removeIf(entry -> !validSlot(entry.getKey())
                    || entry.getValue() == null || entry.getValue() < 0);
            posAlter.entrySet().removeIf(entry -> !validSlot(entry.getKey()) || entry.getValue() == null
                    || !Float.isFinite(entry.getValue()));
            adapters.entrySet().removeIf(entry -> !validSlot(entry.getKey())
                    || entry.getValue() == null || ResourceLocation.tryParse(entry.getValue()) == null);
            appearance.entrySet().removeIf(entry -> !validSlot(entry.getKey()) || entry.getValue() == null
                    || !entry.getValue().sanitize());
            laserColors.entrySet().removeIf(entry -> !validSlot(entry.getKey())
                    || entry.getValue() == null || entry.getValue() < 0 || entry.getValue() > 0xFFFFFF);
            return complete || !slots.isEmpty();
        }

        private Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("slots", slots);
            if (complete) result.put("complete", true);
            if (cosmetics != null) result.put("cosmetics", cosmetics);
            if (!laserColors.isEmpty()) result.put("laserColors", laserColors);
            if (!variants.isEmpty()) result.put("variants", variants);
            if (!zoomLevels.isEmpty()) result.put("zoomLevels", zoomLevels);
            if (!posAlter.isEmpty()) result.put("posAlter", posAlter);
            if (!adapters.isEmpty()) result.put("adapters", adapters);
            if (!appearance.isEmpty()) result.put("appearance", appearance);
            return result;
        }

        private static boolean limit(Map<?, ?> map) {
            return map != null && map.size() <= MAX_ENTRIES;
        }

        private static boolean validSlot(String slot) {
            return slot != null && slot.length() <= 128;
        }
    }

    public static final class Appearance {
        public List<Integer> colors = new ArrayList<>();
        public String camo = "";

        public Appearance() {
        }

        public Appearance(int[] colors, String camo) {
            for (int color : colors) this.colors.add(color);
            this.camo = camo == null ? "" : camo;
        }

        private Appearance copy() {
            Appearance copy = new Appearance();
            copy.colors.addAll(colors);
            copy.camo = camo;
            return copy;
        }

        private boolean sanitize() {
            if (colors == null || colors.size() > GunColorStorage.MAX_CLUSTERS
                    || camo == null || camo.length() > GunColorStorage.MAX_CAMO_LENGTH) return false;
            colors.replaceAll(color -> color != null && color >= 0 && color <= 0xFFFFFF ? color : -1);
            return true;
        }

        public int[] colorArray() {
            return colors.stream().mapToInt(Integer::intValue).toArray();
        }
    }

    public record ImportedCode(ResourceLocation gunId, String name, PresetData preset) {
    }
}
