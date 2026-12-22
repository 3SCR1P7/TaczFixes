package com.ssscript.taczfixes.common.util;

import net.minecraft.resources.ResourceLocation;

/** 配件 data 编辑与启动时重试。 */
public final class AttachmentDataOverrideStorage {
    private AttachmentDataOverrideStorage() {
    }

    public static boolean save(ResourceLocation dataId, String fullText) {
        return PackDataStorage.ATTACHMENT.save(dataId, fullText);
    }

    /** 启动/重载时应用所有覆盖并清理。 */
    public static void applyAll() {
        PackDataStorage.ATTACHMENT.applyAll();
    }
}
