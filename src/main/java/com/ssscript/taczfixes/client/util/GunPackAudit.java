package com.ssscript.taczfixes.client.util;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.annotations.SerializedName;
import com.ssscript.taczfixes.client.hud.CustomHudManager;
import com.ssscript.taczfixes.common.data.AttachmentTaczFixesData;
import com.ssscript.taczfixes.common.data.CustomSlotDefinition;
import com.ssscript.taczfixes.common.data.GunPackInfoScanner;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

public final class GunPackAudit {
    private static final Gson GSON = new Gson();
    private static final int MAX_JSON_BYTES = 8 * 1024 * 1024;
    private static final Pattern RESOURCE_PATH = Pattern.compile("(?:^|/)((?:assets|data)/[^/]+/.+)$");
    private static final Set<String> STANDARD_SLOTS = new HashSet<>();
    private static final Set<String> SLOT_OPTIONS = Set.of("hidden_unavailable", "hidden_unavailable_default");
    private static final Map<Class<?>, Map<String, Field>> SCHEMAS = new HashMap<>();

    static {
        for (AttachmentType type : AttachmentType.values()) {
            if (type != AttachmentType.NONE) STANDARD_SLOTS.add(type.name().toLowerCase(Locale.ROOT));
        }
    }

    private GunPackAudit() {
    }

    public record Issue(String file, String field, String message, List<String> details) {
        public Issue(String file, String field, String message, String... details) {
            this(file, field, message, List.of(details));
        }
    }

    public record Report(int checkedFiles, List<Issue> issues) {
    }

    public static Report scan(GunPackInfoScanner.PackInfoData selected,
                              List<GunPackInfoScanner.PackInfoData> activePacks, ResourceProvider resources)
            throws IOException {
        Set<String> available = new HashSet<>();
        List<Issue> issues = new ArrayList<>();
        Map<String, JsonObject> documents = new LinkedHashMap<>();
        int[] checked = {0};
        readPack(selected.path(), (name, input) -> {
            if (!available.add(name)) {
                issues.add(new Issue(name, "", "duplicate"));
                return;
            }
            if (!name.endsWith(".json")) return;
            checked[0]++;
            try (InputStream stream = input.open()) {
                byte[] bytes = stream.readNBytes(MAX_JSON_BYTES + 1);
                if (bytes.length > MAX_JSON_BYTES) {
                    issues.add(new Issue(name, "", "too_large"));
                    return;
                }
                JsonElement parsed = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
                if (parsed.isJsonObject()) {
                    documents.put(name, parsed.getAsJsonObject());
                } else if (isDefinition(name)) {
                    issues.add(new Issue(name, "", "object"));
                }
            } catch (IOException | RuntimeException error) {
                issues.add(new Issue(name, "", "json", error.getMessage() == null
                        ? error.getClass().getSimpleName() : error.getMessage()));
            }
        });
        for (var pack : activePacks) {
            if (pack.path().equals(selected.path())) continue;
            try {
                readPack(pack.path(), (name, input) -> available.add(name));
            } catch (IOException error) {
                issues.add(new Issue(pack.path().getFileName().toString(), "", "dependency_unreadable"));
            }
        }

        for (var document : documents.entrySet()) {
            new Definition(document.getKey(), document.getValue(), available, resources, issues).check();
        }
        issues.sort(Comparator.comparing(Issue::file).thenComparing(Issue::field).thenComparing(Issue::message));
        return new Report(checked[0], List.copyOf(issues));
    }

    private static boolean isDefinition(String name) {
        return name.equals("gunpack.meta.json") || name.matches("(?:data|assets)/[^/]+/(?:data|index|display)/.*");
    }

    private static void readPack(Path path, PackFile consumer) throws IOException {
        if (Files.isDirectory(path)) {
            try (var files = Files.walk(path)) {
                var iterator = files.filter(Files::isRegularFile).iterator();
                while (iterator.hasNext()) {
                    Path file = iterator.next();
                    String name = path.relativize(file).toString().replace('\\', '/');
                    String resource = resourcePath(name);
                    if (resource != null) consumer.accept(resource, () -> Files.newInputStream(file));
                }
            }
        } else {
            try (ZipFile zip = new ZipFile(path.toFile(), StandardCharsets.UTF_8)) {
                var entries = zip.entries();
                while (entries.hasMoreElements()) {
                    var entry = entries.nextElement();
                    if (entry.isDirectory()) continue;
                    String resource = resourcePath(entry.getName());
                    if (resource != null) consumer.accept(resource, () -> zip.getInputStream(entry));
                }
            }
        }
    }

    private static String resourcePath(String name) {
        if (name.equals("gunpack.meta.json") || name.endsWith("/gunpack.meta.json")) return "gunpack.meta.json";
        var match = RESOURCE_PATH.matcher(name);
        return match.find() ? match.group(1) : null;
    }

    private static synchronized Map<String, Field> schema(Class<?> type) {
        return SCHEMAS.computeIfAbsent(type, key -> {
            Map<String, Field> fields = new HashMap<>();
            for (Field field : key.getFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                SerializedName name = field.getAnnotation(SerializedName.class);
                fields.put(name == null ? field.getName() : name.value(), field);
                if (name != null) for (String alias : name.alternate()) fields.put(alias, field);
            }
            return Map.copyOf(fields);
        });
    }

    private record Definition(String file, JsonObject root, Set<String> available, ResourceProvider resources,
                              List<Issue> issues) {
        void check() {
            String[] path = file.split("/", 5);
            if (path.length < 5) return;
            String tree = path[0];
            String folder = path[2];
            String category = path[3];
            if (tree.equals("data") && folder.equals("index") && !category.equals("blocks")) {
                if (category.equals("guns") || category.equals("attachments") || category.equals("attachment_variants")
                        || category.equals("slot_adapters") || category.equals("ammo")) {
                    link(root.get("display"), "display", "assets", "display/" + category + "/", ".json", false);
                    if (!category.equals("ammo")) {
                        link(root.get("data"), "data", "data", "data/" + category + "/", ".json", false);
                    }
                }
            } else if (tree.equals("assets") && folder.equals("display")) {
                display(root, "");
                if (root.get("lod") instanceof JsonObject lod) display(lod, "lod.");
                if (root.get("muzzle_flash") instanceof JsonObject flash) {
                    link(flash.get("texture"), "muzzle_flash.texture", "assets", "textures/", ".png", false);
                }
                if (root.get("shell") instanceof JsonObject shell) display(shell, "shell.");
                link(root.get("animation"), "animation", "assets", "animations/", ".animation.json", false);
                link(root.get("default_animation"), "default_animation", "assets", "animations/", ".animation.json", false);
                link(root.get("state_machine"), "state_machine", "assets", "scripts/", ".lua", false);
            } else if (tree.equals("data") && folder.equals("data")) {
                if (category.equals("guns")) {
                    link(root.get("ammo"), "ammo", "data", "index/ammo/", ".json", false);
                    if (root.get("builtin_attachments") instanceof JsonObject builtin) {
                        for (var entry : builtin.entrySet()) builtin(entry.getValue(), "builtin_attachments." + entry.getKey());
                    }
                    checkExtension(GunTaczFixesData.class, true);
                } else if (category.equals("attachments") || category.equals("slot_adapters")) {
                    checkExtension(AttachmentTaczFixesData.class, false);
                }
            }
        }

        private void display(JsonObject object, String prefix) {
            link(object.get("model"), prefix + "model", "assets", "geo_models/", ".json", false);
            for (String key : List.of("texture", "slot", "hud", "hud_empty")) {
                link(object.get(key), prefix + key, "assets", "textures/", ".png", false);
            }
        }

        private void checkExtension(Class<?> type, boolean gun) {
            JsonElement extension = root.get("taczfixes");
            if (extension == null || extension.isJsonNull()) return;
            if (!(extension instanceof JsonObject object)) {
                issue("taczfixes", "object");
                return;
            }
            checkFields(object, type, "taczfixes");
            try {
                GSON.fromJson(object, type);
            } catch (RuntimeException error) {
                issue("taczfixes", "json", error.getMessage() == null
                        ? error.getClass().getSimpleName() : error.getMessage());
            }
            if (object.has("custom_hud") && !object.get("custom_hud").isJsonNull()) {
                String text = string(object.get("custom_hud"));
                ResourceLocation hud = CustomHudManager.parseHudId(text);
                if (hud == null) issue("taczfixes.custom_hud", "id", object.get("custom_hud").toString());
                else checkFile(hud, "taczfixes.custom_hud", "assets", "hud/", ".html", text);
            }
            if (object.get("attachment_slots") instanceof JsonObject slots) checkSlots(slots, gun);
        }

        private void checkFields(JsonObject object, Class<?> type, String prefix) {
            Map<String, Field> fields = schema(type);
            for (var entry : object.entrySet()) {
                String field = prefix + "." + entry.getKey();
                Field declared = fields.get(entry.getKey());
                if (declared == null) {
                    issue(field, "unknown");
                } else if (entry.getValue() instanceof JsonObject nested
                        && declared.getType().getEnclosingClass() != null
                        && declared.getType().getPackageName().equals(GunTaczFixesData.class.getPackageName())) {
                    checkFields(nested, declared.getType(), field);
                }
            }
        }

        private void checkSlots(JsonObject slots, boolean gun) {
            Map<String, Set<String>> dependencies = new HashMap<>();
            for (var entry : slots.entrySet()) {
                String slot = entry.getKey();
                String field = "taczfixes.attachment_slots." + slot;
                if (SLOT_OPTIONS.contains(slot)) continue;
                if (STANDARD_SLOTS.contains(slot.toLowerCase(Locale.ROOT))) issue(field, "reserved");
                if (!(entry.getValue() instanceof JsonObject definition)) {
                    issue(field, "object");
                    continue;
                }
                checkFields(definition, CustomSlotDefinition.class, field);
                String type = string(definition.get("type"));
                if (type != null && !type.equalsIgnoreCase("custom") && !STANDARD_SLOTS.contains(type.toLowerCase(Locale.ROOT))) {
                    issue(field + ".type", "slot_type", type);
                }
                for (String key : List.of("allow_attachments", "whitelist", "blacklist")) {
                    checkAttachments(definition.get(key), field + "." + key);
                }
                builtin(definition.get("builtin_attachments"), field + ".builtin_attachments");
                for (String key : List.of("dependence", "conflict")) {
                    if (!(definition.get(key) instanceof JsonObject conditions)) continue;
                    if (!gun) issue(field + "." + key, "unsupported");
                    for (var condition : conditions.entrySet()) {
                        String target = condition.getKey();
                        String conditionField = field + "." + key + "." + target;
                        if (slot.equals(target)) issue(conditionField, "self_reference");
                        if (condition.getValue().isJsonArray()) checkAttachments(condition.getValue(), conditionField);
                        if (key.equals("dependence") && slots.get(target) instanceof JsonObject && !slot.equals(target)
                                && (condition.getValue().isJsonNull()
                                || condition.getValue().isJsonArray()
                                || condition.getValue().isJsonPrimitive() && condition.getValue().getAsJsonPrimitive().isBoolean()
                                && condition.getValue().getAsBoolean())) {
                            dependencies.computeIfAbsent(slot, ignored -> new HashSet<>()).add(target);
                        }
                    }
                }
                Set<String> denied = attachmentSet(definition.get("blacklist"));
                for (String allowed : attachmentSet(definition.get("whitelist"))) {
                    if (denied.contains(allowed)) issue(field + ".whitelist", "allow_deny", allowed);
                }
            }
            for (String slot : dependencies.keySet()) {
                if (reaches(slot, dependencies)) issue("taczfixes.attachment_slots." + slot + ".dependence", "cycle");
            }
        }

        private boolean reaches(String start, Map<String, Set<String>> dependencies) {
            Set<String> visited = new HashSet<>();
            Deque<String> pending = new ArrayDeque<>(dependencies.get(start));
            while (!pending.isEmpty()) {
                String next = pending.pop();
                if (next.equals(start)) return true;
                if (visited.add(next)) pending.addAll(dependencies.getOrDefault(next, Set.of()));
            }
            return false;
        }

        private void builtin(JsonElement element, String field) {
            if (element instanceof JsonObject object) {
                checkAttachments(object.get("attachments"), field + ".attachments");
                link(object.get("display_attachment"), field + ".display_attachment", "data", "index/attachments/", ".json", true);
                link(object.get("default_attached"), field + ".default_attached", "data", "index/attachments/", ".json", true);
                link(object.get("default"), field + ".default", "data", "index/attachments/", ".json", true);
            } else {
                checkAttachments(element, field);
            }
        }

        private void checkAttachments(JsonElement element, String field) {
            if (element != null && element.isJsonArray()) {
                int i = 0;
                for (JsonElement value : element.getAsJsonArray()) {
                    link(value, field + "[" + i++ + "]", "data", "index/attachments/", ".json", true);
                }
            } else {
                link(element, field, "data", "index/attachments/", ".json", true);
            }
        }

        private Set<String> attachmentSet(JsonElement element) {
            Set<String> ids = new HashSet<>();
            if (element != null && element.isJsonArray()) {
                for (JsonElement value : element.getAsJsonArray()) {
                    String id = string(value);
                    if (id != null) ids.add(id);
                }
            }
            return ids;
        }

        private void link(JsonElement value, String field, String tree, String prefix, String suffix, boolean attachment) {
            if (value == null || value.isJsonNull()) return;
            String text = string(value);
            if (text == null) {
                issue(field, "id", value.toString());
                return;
            }
            if (text.isEmpty() || attachment && text.startsWith("#")) return;
            ResourceLocation id = ResourceLocation.tryParse(text);
            if (id == null) {
                issue(field, "id", text);
                return;
            }
            if (attachment && DefaultAssets.isEmptyAttachmentId(id)) return;
            checkFile(id, field, tree, prefix, suffix, text);
        }

        private void checkFile(ResourceLocation id, String field, String tree, String prefix, String suffix, String text) {
            if (field.equals("animation") && exists(tree, id, prefix, ".gltf")) return;
            if (exists(tree, id, prefix, suffix)) return;
            issue(field, "missing", text, tree + "/" + id.getNamespace() + "/" + prefix + id.getPath() + suffix);
        }

        private boolean exists(String tree, ResourceLocation id, String prefix, String suffix) {
            ResourceLocation fileId = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), prefix + id.getPath() + suffix);
            String expected = tree + "/" + fileId.getNamespace() + "/" + fileId.getPath();
            return available.contains(expected) || tree.equals("assets") && resources.getResource(fileId).isPresent();
        }

        private void issue(String field, String message, String... details) {
            issues.add(new Issue(file, field, message, details));
        }

        private static String string(JsonElement value) {
            return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                    ? value.getAsString() : null;
        }
    }

    @FunctionalInterface
    private interface PackFile {
        void accept(String name, StreamOpener input) throws IOException;
    }

    @FunctionalInterface
    private interface StreamOpener {
        InputStream open() throws IOException;
    }
}
