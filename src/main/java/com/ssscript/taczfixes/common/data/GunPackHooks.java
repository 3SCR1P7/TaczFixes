package com.ssscript.taczfixes.common.data;

import java.nio.file.Path;
import java.util.List;

/** 反射访问 TaCZ 的私有 GunPack 记录(path/name)。 */
public final class GunPackHooks {
    /** 置位时 scanExtensions 返回未经本模组过滤/排序的原始列表(供枪包管理界面使用)。 */
    public static final ThreadLocal<Boolean> RAW_SCAN = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static volatile List<?> activePacks;

    public static void rememberActivePacks(List<?> packs) {
        activePacks = List.copyOf(packs);
        // Replay after resolving pack priority, before TaCZ mounts a snapshot of each ZIP.
        com.ssscript.taczfixes.common.util.GunDataOverrideStorage.applyAll();
        com.ssscript.taczfixes.common.util.AttachmentDataOverrideStorage.applyAll();
    }

    public static List<?> activePacks(Path directory) throws ReflectiveOperationException {
        List<?> loaded = activePacks;
        if (loaded != null) return loaded;
        // 启动时可能先回放上次未写入的编辑，此时也使用 TaCZ 的过滤和排序。
        var scan = Class.forName("com.tacz.guns.resource.GunPackLoader")
                .getDeclaredMethod("scanExtensions", Path.class);
        scan.setAccessible(true);
        return (List<?>) scan.invoke(null, directory);
    }

    /** 按资源查找顺序返回包内前缀，最后启用的 overlay 优先。 */
    public static List<String> prefixes(Object pack) throws ReflectiveOperationException {
        try {
            List<?> overlays = (List<?>) pack.getClass().getMethod("overlays").invoke(pack);
            var paths = new java.util.ArrayList<String>();
            for (int index = overlays.size() - 1; index >= 0; index--) paths.add(overlays.get(index) + "/");
            paths.add("");
            return paths;
        } catch (NoSuchMethodException ignored) {
            return List.of("");
        }
    }

    private GunPackHooks() {
    }

    public static String nameOf(Object gunPack) {
        if (gunPack == null) return null;
        try {
            Object value = gunPack.getClass().getMethod("name").invoke(gunPack);
            return value instanceof String name ? name : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Path pathOf(Object gunPack) {
        if (gunPack == null) return null;
        try {
            Object value = gunPack.getClass().getMethod("path").invoke(gunPack);
            return value instanceof Path path ? path : null;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
