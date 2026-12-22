package com.ssscript.taczfixes.common.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** 在目标目录内写完 UTF-8 临时文件后再替换原件。 */
public final class AtomicTextFile {
    private AtomicTextFile() {
    }

    public static void write(Path target, String text) throws IOException {
        Path temp = Files.createTempFile(target.getParent(), ".taczfixes-", ".tmp");
        try {
            Files.writeString(temp, text);
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
