package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.tacz.guns.api.item.IGun;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** 枪械 data 编辑与启动时重试。 */
public final class GunDataOverrideStorage {
    private GunDataOverrideStorage() {
    }

    public static boolean save(ResourceLocation dataId, String fullText) {
        return PackDataStorage.GUN.save(dataId, fullText);
    }

    public static boolean save(ItemStack gunItem, String fullText) {
        if (gunItem == null || gunItem.isEmpty()) return false;
        IGun gun = IGun.getIGunOrNull(gunItem);
        if (gun == null) return false;
        ResourceLocation gunId = gun.getGunId(gunItem);
        if (gunId == null) return false;
        return save(TaczFixesDataManager.resolveDataId(gunId), fullText);
    }

    /** 启动/重载时应用所有覆盖并清理。 */
    public static void applyAll() {
        PackDataStorage.GUN.applyAll();
    }
}
