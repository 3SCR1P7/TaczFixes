package com.ssscript.taczfixes.common.data;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.tacz.guns.util.ResourceScanner;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Stream;

public class TaczFixesDataReloadListener implements PreparableReloadListener {
    private static final Logger LOGGER = LogManager.getLogger("taczfixes");
    private static final Gson GSON = new Gson();

    @Override
    public CompletableFuture<Void> reload(PreparableReloadListener.PreparationBarrier barrier,
                                          ResourceManager resourceManager, ProfilerFiller prepareProfiler,
                                          ProfilerFiller applyProfiler, Executor backgroundExecutor,
                                          Executor gameExecutor) {
        return CompletableFuture.supplyAsync(() -> scan(resourceManager), backgroundExecutor)
                .thenCompose(barrier::wait)
                .thenAcceptAsync(result -> {
                    TaczFixesDataManager.replace(false, result.gunData);
                    CustomSlotManager.putAllTags(result.allowTags);
                }, gameExecutor);
    }

    private static ScanResult scan(ResourceManager resourceManager) {
        ScanResult result = new ScanResult();
        Map<ResourceLocation, JsonElement> all = ResourceScanner.scanDirectory(resourceManager, "data/guns", GSON);
        // 原版资源管理器已经处理数据包覆盖，只从实际启用包补充缺失的 ID。
        addPackFiles(all);
        parseGuns(all, result);
        Map<ResourceLocation, JsonElement> tags =
                ResourceScanner.scanDirectory(resourceManager, "tacz_tags/attachments/allow_attachments", GSON);
        for (Map.Entry<ResourceLocation, JsonElement> entry : tags.entrySet()) {
            JsonElement element = entry.getValue();
            if (element == null || !element.isJsonArray()) continue;
            Set<ResourceLocation> ids = new HashSet<>();
            JsonArray array = element.getAsJsonArray();
            for (JsonElement item : array) {
                if (item == null || !item.isJsonPrimitive()) continue;
                ResourceLocation id = ResourceLocation.tryParse(item.getAsString());
                if (id != null) {
                    ids.add(id);
                }
            }
            result.allowTags.put(entry.getKey(), ids);
        }
        return result;
    }

    private static void parseGuns(Map<ResourceLocation, JsonElement> all, ScanResult result) {
        for (Map.Entry<ResourceLocation, JsonElement> entry : all.entrySet()) {
            JsonElement element = entry.getValue();
            if (element == null || !element.isJsonObject()) continue;
            JsonObject root = element.getAsJsonObject();
            if (!root.has("taczfixes") && !root.has("gunsmithlib_extension")) continue;
            try {
                JsonElement resolvedTaczFixes = resolveTaczFixes(entry.getKey(), all, new HashSet<>());
                GunTaczFixesData data = resolvedTaczFixes != null
                        ? GSON.fromJson(resolvedTaczFixes, GunTaczFixesData.class)
                        : new GunTaczFixesData();
                if (data != null) {
                    JsonElement tfElement = resolvedTaczFixes;
                    if (tfElement != null && tfElement.isJsonObject()) {
                        JsonElement rmElement = tfElement.getAsJsonObject().get("recoil_multiplier");
                        if (rmElement != null && rmElement.isJsonObject()) {
                            RecoilConfigJsonParser.collectRecoilModifiers(data.recoil_multiplier, rmElement.getAsJsonObject());
                        }
                    }
                    if (data.shield == null) {
                        data.shield = parseGunShield(root);
                    }
                    if (data.shield != null || tfElement != null && tfElement.isJsonObject()) {
                        result.gunData.put(entry.getKey(), data);
                    }
                }
            } catch (Exception ex) {
                LOGGER.error("taczfixes: failed to parse taczfixes of gun data {}", entry.getKey(), ex);
            }
        }
    }

    private static JsonElement resolveTaczFixes(ResourceLocation id, Map<ResourceLocation, JsonElement> all, Set<ResourceLocation> visiting) {
        JsonElement element = all.get(id);
        if (element == null || !element.isJsonObject()) return null;
        JsonElement raw = element.getAsJsonObject().get("taczfixes");
        if (raw == null || !raw.isJsonObject()) return raw;
        JsonObject child = raw.getAsJsonObject().deepCopy();
        JsonElement inherit = child.get("inherit");
        if (inherit == null || !inherit.isJsonPrimitive() || !visiting.add(id)) return child;
        ResourceLocation parent = ResourceLocation.tryParse(inherit.getAsString());
        JsonElement parentResolved = parent == null ? null : resolveTaczFixes(parent, all, visiting);
        if (parent != null && parentResolved == null) {
            LOGGER.warn("taczfixes: inherited data {} references missing gun data {}", id, parent);
        }
        visiting.remove(id);
        if (parentResolved != null && parentResolved.isJsonObject()) {
            JsonObject merged = parentResolved.getAsJsonObject().deepCopy();
            for (var entry : child.entrySet()) merged.add(entry.getKey(), entry.getValue());
            return merged;
        }
        return child;
    }

    public static Map<ResourceLocation, GunTaczFixesData> scanFileSystemGunData() {
        Map<ResourceLocation, JsonElement> all = new HashMap<>();
        addPackFiles(all);
        ScanResult result = new ScanResult();
        parseGuns(all, result);
        return result.gunData;
    }

    private static void addPackFiles(Map<ResourceLocation, JsonElement> all) {
        Path dir = FMLPaths.GAMEDIR.get().resolve("tacz");
        if (!Files.isDirectory(dir)) return;
        try {
            for (Object pack : GunPackHooks.activePacks(dir)) {
                Path file = GunPackHooks.pathOf(pack);
                if (file == null) continue;
                try {
                    if (Files.isDirectory(file)) {
                        scanPack(file, pack, all);
                    } else {
                        try (var zip = java.nio.file.FileSystems.newFileSystem(file, Map.of())) {
                            scanPack(zip.getPath("/"), pack, all);
                        }
                    }
                } catch (Exception ex) {
                    LOGGER.error("Failed to scan enabled gun pack {}", file, ex);
                }
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot enumerate active gun packs", ex);
        }
    }

    private static void scanPack(Path root, Object pack, Map<ResourceLocation, JsonElement> all)
            throws IOException, ReflectiveOperationException {
        for (String prefix : GunPackHooks.prefixes(pack)) {
            Path data = root.resolve(prefix + "data");
            if (!Files.isDirectory(data)) continue;
            try (Stream<Path> namespaces = Files.list(data)) {
                for (Path namespace : namespaces.toList()) {
                    Path guns = namespace.resolve("data/guns");
                    if (!Files.isDirectory(guns)) continue;
                    try (Stream<Path> files = Files.walk(guns)) {
                        for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                            String name = guns.relativize(file).toString().replace('\\', '/');
                            ResourceLocation id = ResourceLocation.tryParse(namespace.getFileName() + ":" + name.substring(0, name.length() - 5));
                            if (id == null || all.containsKey(id)) continue;
                            try {
                                all.put(id, parseLenientJson(file));
                            } catch (Exception error) {
                                all.put(id, com.google.gson.JsonNull.INSTANCE);
                                LOGGER.error("Cannot read gun data {} in {}", file, GunPackHooks.pathOf(pack), error);
                            }
                        }
                    }
                }
            }
        }
    }

    /** 解析 gunsmithlib_extension.shield.taczfixes 内的枪盾配置。 */
    private static GunTaczFixesData.ShieldConfig parseGunShield(JsonObject root) {
        try {
            if (root == null || !root.has("gunsmithlib_extension")) return null;
            JsonElement gsElement = root.get("gunsmithlib_extension");
            if (gsElement == null || !gsElement.isJsonObject()) return null;
            JsonElement shieldElement = gsElement.getAsJsonObject().get("shield");
            if (shieldElement == null || !shieldElement.isJsonObject()) return null;
            JsonElement tfElement = shieldElement.getAsJsonObject().get("taczfixes");
            if (tfElement == null || !tfElement.isJsonObject()) return null;
            return GSON.fromJson(tfElement, GunTaczFixesData.ShieldConfig.class);
        } catch (Exception ex) {
            return null;
        }
    }

    private static JsonObject parseLenientJson(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonReader jr = new JsonReader(reader);
            jr.setLenient(true);
            return JsonParser.parseReader(jr).getAsJsonObject();
        }
    }

    private static class ScanResult {
        private final Map<ResourceLocation, GunTaczFixesData> gunData = new HashMap<>();
        private final Map<ResourceLocation, Set<ResourceLocation>> allowTags = new HashMap<>();
    }
}
