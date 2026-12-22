package com.ssscript.taczfixes.common.util;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Map;
import java.util.zip.ZipFile;

/** 只在同目录副本上更新 ZIP，核对条目后原子替换。保留旧的调用接口。 */
public final class ZipAppendUpdater {
    private ZipAppendUpdater() {
    }

    public static synchronized boolean replaceEntry(Path zipFile, String entryName, byte[] data) throws IOException {
        Path target = zipFile.toRealPath();
        Path temp = Files.createTempFile(target.getParent(), ".taczfixes-", ".tmp");
        try {
            Files.copy(target, temp, StandardCopyOption.REPLACE_EXISTING);
            int entryCount;
            try (ZipFile original = new ZipFile(temp.toFile())) {
                if (original.getEntry(entryName) == null) return false;
                entryCount = original.size();
            }
            // ZIP 文件系统会重建中央目录，并复制未修改条目的压缩数据。
            try (var archive = FileSystems.newFileSystem(temp, Map.of())) {
                Path entry = archive.getPath("/" + entryName);
                Files.write(entry, data, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
            }
            try (ZipFile updated = new ZipFile(temp.toFile())) {
                var entry = updated.getEntry(entryName);
                if (updated.size() != entryCount || entry == null || entry.getSize() != data.length) return false;
                try (var input = updated.getInputStream(entry)) {
                    if (!Arrays.equals(data, input.readAllBytes())) return false;
                }
            }
            ZipPackHandleCloser.closeHandles(target);
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
