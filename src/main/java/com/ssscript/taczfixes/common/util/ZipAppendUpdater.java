package com.ssscript.taczfixes.common.util;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinBase;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinNT;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.zip.ZipFile;

/** 只在同目录副本上更新 ZIP，核对条目后原子替换。保留旧的调用接口。 */
public final class ZipAppendUpdater {
    private ZipAppendUpdater() {
    }

    public static synchronized boolean replaceEntry(Path zipFile, String entryName, byte[] data) throws IOException {
        Path target = zipFile.toRealPath();
        BasicFileAttributes originalFile = Files.readAttributes(target, BasicFileAttributes.class);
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
            // A pack update or an external editor may have replaced the source while the copy was built.
            BasicFileAttributes current = Files.readAttributes(target, BasicFileAttributes.class);
            if (current.size() != originalFile.size() || !current.lastModifiedTime().equals(originalFile.lastModifiedTime())
                    || !Objects.equals(current.fileKey(), originalFile.fileKey())) {
                throw new IOException("Gun pack changed during save: " + target);
            }
            replaceArchive(temp, target);
            return true;
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void replaceArchive(Path temp, Path target) throws IOException {
        try {
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (FileSystemException failure) {
            if (java.io.File.separatorChar != '\\') throw failure;
            // Legacy FilePackResources can release its ZipFile. TaCZ's mounted ZIP file systems
            // must stay open because their resource suppliers still refer to the original archive.
            ZipPackHandleCloser.closeHandles(target);
            try {
                WindowsRename.replace(temp, target);
            } catch (IOException | LinkageError ex) {
                failure.addSuppressed(ex);
                throw failure;
            }
        }
    }

    /** Windows can atomically switch the name while existing readers finish on the old file. */
    private static final class WindowsRename {
        private static final int FILE_RENAME_INFO_EX = 22;
        private static final int REPLACE_IF_EXISTS = 1;
        private static final int POSIX_SEMANTICS = 2;

        static void replace(Path temp, Path target) throws IOException {
            var kernel = Kernel32.INSTANCE;
            var handle = kernel.CreateFile(temp.toString(), WinNT.DELETE,
                    WinNT.FILE_SHARE_READ | WinNT.FILE_SHARE_WRITE | WinNT.FILE_SHARE_DELETE,
                    null, WinNT.OPEN_EXISTING, 0, null);
            if (WinBase.INVALID_HANDLE_VALUE.equals(handle)) {
                throw new IOException("Cannot open staged gun pack, Win32 error " + kernel.GetLastError());
            }
            try {
                // FILE_RENAME_INFO: DWORD flags, aligned NULL root handle, DWORD byte count, WCHAR name[].
                byte[] name = target.toString().getBytes(StandardCharsets.UTF_16LE);
                int lengthOffset = 2 * Native.POINTER_SIZE;
                int nameOffset = lengthOffset + Integer.BYTES;
                try (var info = new Memory(nameOffset + name.length + Character.BYTES)) {
                    info.clear();
                    info.setInt(0, REPLACE_IF_EXISTS | POSIX_SEMANTICS);
                    info.setInt(lengthOffset, name.length);
                    info.write(nameOffset, name, 0, name.length);
                    if (!kernel.SetFileInformationByHandle(handle, FILE_RENAME_INFO_EX, info, new DWORD(info.size()))) {
                        throw new IOException("Cannot replace mounted gun pack, Win32 error " + kernel.GetLastError());
                    }
                }
            } finally {
                kernel.CloseHandle(handle);
            }
        }
    }
}
