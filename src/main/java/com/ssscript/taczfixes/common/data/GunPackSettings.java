package com.ssscript.taczfixes.common.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.util.AtomicTextFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 枪包启用/优先级设置, 持久化于 config/taczfixes_gunpacks.json。
 * order: 枪包 ID(namespace@文件名)列表, 越靠前优先级越高; 兼容旧的命名空间条目。
 * disabled: 被禁用的枪包 ID; 兼容旧的命名空间条目。
 */
public final class GunPackSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = Paths.get("config", "taczfixes_gunpacks.json");

    private static List<String> order = new ArrayList<>();
    private static final Set<String> disabled = new LinkedHashSet<>();
    private static boolean loaded = false;
    private static boolean readFailed;

    private GunPackSettings() {
    }

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        try {
            if (Files.notExists(FILE)) {
                loaded = true;
                return;
            }
            List<String> parsedOrder = new ArrayList<>();
            Set<String> parsedDisabled = new LinkedHashSet<>();
            JsonElement element = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8));
            if (!element.isJsonObject()) throw new IllegalArgumentException("Expected a JSON object");
            JsonObject root = element.getAsJsonObject();
            JsonArray orderArray = root.getAsJsonArray("order");
            if (orderArray != null) {
                for (JsonElement entry : orderArray) {
                    if (entry.isJsonPrimitive()) parsedOrder.add(entry.getAsString());
                }
            }
            JsonArray disabledArray = root.getAsJsonArray("disabled");
            if (disabledArray != null) {
                for (JsonElement entry : disabledArray) {
                    if (entry.isJsonPrimitive()) parsedDisabled.add(entry.getAsString());
                }
            }
            order = parsedOrder;
            disabled.clear();
            disabled.addAll(parsedDisabled);
            readFailed = false;
        } catch (Exception ex) {
            readFailed = true;
            TaczFixesMod.LOGGER.error("Cannot load gun pack settings {}", FILE, ex);
        }
        loaded = true;
    }

    private static boolean ensureWritable() {
        if (readFailed) {
            loaded = false;
            readFailed = false;
        }
        ensureLoaded();
        return !readFailed;
    }

    public static synchronized void save() {
        if (ensureWritable()) persist(order, disabled);
    }

    private static boolean persist(List<String> selected, Set<String> inactive) {
        JsonObject root = new JsonObject();
        JsonArray orderArray = new JsonArray();
        selected.forEach(orderArray::add);
        JsonArray disabledArray = new JsonArray();
        inactive.forEach(disabledArray::add);
        root.add("order", orderArray);
        root.add("disabled", disabledArray);
        try {
            Files.createDirectories(FILE.getParent());
            AtomicTextFile.write(FILE, GSON.toJson(root));
            return true;
        } catch (Exception ex) {
            TaczFixesMod.LOGGER.error("Cannot save gun pack settings {}", FILE, ex);
            return false;
        }
    }

    public static synchronized List<String> order() {
        ensureLoaded();
        return new ArrayList<>(order);
    }

    public static synchronized List<String> disabledNames() {
        ensureLoaded();
        return new ArrayList<>(disabled);
    }

    public static synchronized boolean isDisabled(String packId) {
        ensureLoaded();
        if (packId == null) return false;
        if (disabled.contains(packId)) return true;
        // 兼容旧配置: 只写命名空间时禁用该命名空间下的所有枪包。
        return disabled.contains(GunPackIds.namespaceOf(packId));
    }

    /** 把某个枪包标记为未启用: 它会显示在“可用”列表里, 由玩家自己决定是否启用。 */
    public static synchronized void addDisabled(String packId) {
        if (packId == null || packId.isBlank()) return;
        if (!ensureWritable() || disabled.contains(packId)) return;
        Set<String> inactive = new LinkedHashSet<>(disabled);
        inactive.add(packId);
        if (persist(order, inactive)) disabled.add(packId);
    }

    /** 保存当前启用顺序与禁用列表。 */
    public static synchronized boolean update(List<String> newOrder, List<String> newDisabled) {
        if (!ensureWritable()) return false;
        Set<String> inactive = new LinkedHashSet<>(newDisabled);
        if (!persist(newOrder, inactive)) return false;
        order = new ArrayList<>(newOrder);
        disabled.clear();
        disabled.addAll(inactive);
        return true;
    }

    /**
     * 枪包更新后文件名变化时, 把旧 ID 的启用状态与排序位置迁移到新 ID。
     * 旧 ID 不存在时不做任何改动。
     */
    public static synchronized void migrate(String oldId, String newId) {
        if (oldId == null || newId == null || oldId.equals(newId)) return;
        if (!ensureWritable()) return;
        int index = order.indexOf(oldId);
        if (index < 0 && !disabled.contains(oldId)) return;
        List<String> selected = new ArrayList<>(order);
        if (index >= 0) {
            if (selected.contains(newId)) selected.remove(index);
            else selected.set(index, newId);
        }
        Set<String> inactive = new LinkedHashSet<>(disabled);
        if (inactive.remove(oldId)) inactive.add(newId);
        update(selected, new ArrayList<>(inactive));
    }

    /**
     * 按设置排列发现到的枪包 ID: 已配置的高优先级在前, 新枪包按名称追加在后; 过滤掉禁用的。
     * 旧配置里的命名空间条目会匹配该命名空间下的所有枪包。
     */
    public static synchronized List<String> arrange(List<String> discovered) {
        ensureLoaded();
        LinkedHashSet<String> known = new LinkedHashSet<>();
        for (String entry : order) {
            if (entry == null) continue;
            for (String id : discovered) {
                if (id.equals(entry) || (GunPackIds.isNamespaceEntry(entry)
                        && GunPackIds.namespaceOf(id).equals(entry))) {
                    known.add(id);
                }
            }
        }
        List<String> rest = new ArrayList<>();
        for (String id : discovered) {
            if (!known.contains(id)) rest.add(id);
        }
        rest.sort(String.CASE_INSENSITIVE_ORDER);
        List<String> result = new ArrayList<>(known);
        result.addAll(rest);
        result.removeIf(GunPackSettings::isDisabled);
        return result;
    }
}
