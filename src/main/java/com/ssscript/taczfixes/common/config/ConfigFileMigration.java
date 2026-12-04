package com.ssscript.taczfixes.common.config;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;

import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigFileMigration {
    private ConfigFileMigration() {
    }

    public static void moveAimBlur(Path configDirectory) {
        Path oldFile = configDirectory.resolve("suppression.toml");
        Path newFile = configDirectory.resolve("visual_effect.toml");
        if (!Files.exists(oldFile) || !Files.exists(newFile)) {
            return;
        }

        try (CommentedFileConfig source = CommentedFileConfig.of(oldFile);
             CommentedFileConfig target = CommentedFileConfig.of(newFile)) {
            source.load();
            target.load();
            Object section = source.get("aim_blur");
            if (section instanceof UnmodifiableConfig values && !target.contains("aim_blur")) {
                target.set("aim_blur", com.electronwill.nightconfig.core.Config.copy(values));
                source.remove("aim_blur");
                target.save();
                source.save();
            }
        } catch (RuntimeException exception) {
            com.ssscript.taczfixes.TaczFixesMod.LOGGER.warn("Could not migrate visual effect settings from suppression.toml", exception);
        }
    }
}
