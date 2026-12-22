package com.ssscript.taczfixes.common.util;

import com.google.gson.Gson;
import com.ssscript.taczfixes.common.data.GunPackHooks;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

/** 编辑器读写共用 TaCZ 启用顺序。枪械和配件可在同一 ZIP 内，写入必须串行。 */
final class PackDataStorage {
    static final PackDataStorage GUN = new PackDataStorage("guns", "gun_data");
    static final PackDataStorage ATTACHMENT = new PackDataStorage("attachments", "attachment_data");
    private static final Logger LOGGER = LogManager.getLogger("taczfixes");
    private static final Gson GSON = new Gson();
    private final String folder;
    private final String cache;

    private PackDataStorage(String folder, String cache) {
        this.folder = folder;
        this.cache = cache;
    }

    private record Source(Path pack, String entry) {
        String read() throws IOException {
            if (Files.isDirectory(pack)) return Files.readString(pack.resolve(entry));
            try (ZipFile zip = new ZipFile(pack.toFile())) {
                var item = zip.getEntry(entry);
                if (item == null) throw new IOException("Missing pack entry " + entry);
                try (var input = zip.getInputStream(item)) {
                    return new String(input.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }

        void write(String text) throws Exception {
            if (Files.isDirectory(pack)) {
                Path file = pack.resolve(entry).toRealPath();
                if (!file.startsWith(pack.toRealPath())) throw new IOException("Invalid pack entry " + entry);
                AtomicTextFile.write(file, text);
                return;
            }
            if (!ZipAppendUpdater.replaceEntry(pack, entry, text.getBytes(StandardCharsets.UTF_8))) {
                throw new IOException("Could not update " + pack + " / " + entry);
            }
        }
    }

    private record Pending(String pack, String entry, String text) {}

    private Source locate(String namespace, String path) throws Exception {
        String relative = "data/" + namespace + "/data/" + folder + "/" + path + ".json";
        for (String segment : relative.split("/")) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..") || segment.contains("\\")) {
                return null;
            }
        }
        Path root = FMLPaths.GAMEDIR.get().resolve("tacz");
        for (Object pack : GunPackHooks.activePacks(root)) {
            Path file = GunPackHooks.pathOf(pack);
            if (file == null) throw new IOException("Missing gun pack path");
            List<String> entries = GunPackHooks.prefixes(pack).stream().map(prefix -> prefix + relative).toList();
            if (Files.isDirectory(file)) {
                for (String entry : entries) {
                    if (Files.isRegularFile(file.resolve(entry))) return new Source(file, entry);
                }
            } else {
                try (ZipFile zip = new ZipFile(file.toFile())) {
                    for (String entry : entries) {
                        if (zip.getEntry(entry) != null) return new Source(file, entry);
                    }
                }
            }
        }
        return null;
    }

    String read(ResourceLocation id) {
        synchronized (PackDataStorage.class) {
            try {
                Source source = locate(id.getNamespace(), id.getPath());
                return source == null ? null : source.read().replace("\r\n", "\n").replace('\r', '\n');
            } catch (Exception ex) {
                LOGGER.warn("Cannot read {} data {}", folder, id, ex);
                return null;
            }
        }
    }

    boolean save(ResourceLocation id, String text) {
        if (id == null || text == null || text.isBlank()) return false;
        synchronized (PackDataStorage.class) {
            try {
                Source source = locate(id.getNamespace(), id.getPath());
                if (source == null) {
                    LOGGER.warn("No active pack contains {} data {}", folder, id);
                    return false;
                }
                Path dir = Files.createDirectories(TaczFixesCache.dir(cache));
                String stem = id.getNamespace() + "~" + id.getPath().replace('/', '~');
                Pending edit = new Pending(source.pack.getFileName().toString(), source.entry, text);
                // 同 ID 在多个枪包或 overlay 中均可存在，分别保留失败的编辑。
                String origin = edit.pack + "\n" + edit.entry;
                UUID key = UUID.nameUUIDFromBytes(origin.getBytes(StandardCharsets.UTF_8));
                Path pending = dir.resolve(stem + "@" + key + ".pending");
                AtomicTextFile.write(pending, GSON.toJson(edit));
                Files.deleteIfExists(dir.resolve(stem + ".json"));
                if (!source.read().equals(text)) source.write(text);
                Files.delete(pending);
                return true;
            } catch (Exception ex) {
                LOGGER.warn("Cannot persist {} data {}", folder, id, ex);
                return false;
            }
        }
    }

    void applyAll() {
        synchronized (PackDataStorage.class) {
            Path dir = TaczFixesCache.dir(cache);
            if (!Files.isDirectory(dir)) return;
            try (Stream<Path> files = Files.list(dir)) {
                for (Path file : files.toList()) {
                    try {
                        apply(file);
                    } catch (Exception ex) {
                        LOGGER.warn("Could not apply {}, keeping it for retry", file, ex);
                    }
                }
            } catch (IOException ex) {
                LOGGER.warn("Cannot read pending edits in {}", dir, ex);
            }
        }
    }

    private void apply(Path file) throws Exception {
        String name = file.getFileName().toString();
        boolean pending = name.endsWith(".pending");
        if (!pending && !name.endsWith(".json")) return;
        String stem = name.substring(0, name.lastIndexOf('.'));
        int origin = stem.lastIndexOf('@');
        if (pending && origin > 0) stem = stem.substring(0, origin);
        String text = Files.readString(file);
        int split = stem.indexOf('~');
        Source source = split > 0 ? locate(stem.substring(0, split), stem.substring(split + 1).replace('~', '/')) : null;
        if (pending) {
            Pending edit = GSON.fromJson(text, Pending.class);
            if (source == null || !source.pack.getFileName().toString().equals(edit.pack)
                    || !source.entry.equals(edit.entry)) {
                LOGGER.warn("Original pack is no longer active for {}, keeping edit", file);
                return;
            }
            text = edit.text;
        } else if (source == null) {
            // 旧版 ns_path.json 的命名空间可含下划线，仅在唯一匹配时回放。
            for (int index = 1; index < stem.length(); index++) {
                if (stem.charAt(index) != '_' || (split >= 0 && index > split)) continue;
                Source candidate = locate(stem.substring(0, index), stem.substring(index + 1).replace('~', '/'));
                if (candidate == null) continue;
                if (source != null) return;
                source = candidate;
            }
        }
        if (source == null || text == null || text.isBlank()) return;
        if (!source.read().equals(text)) source.write(text);
        Files.delete(file);
    }
}
