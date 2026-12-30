package com.ssscript.taczfixes.common.util;

import com.tacz.guns.api.item.nbt.GunItemDataAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Locale;

/** 枪械贴图调色板: 每个颜色分组的自标色(RGB, -1 = 保持原色); 同时保存动态迷彩 id。 */
public final class GunColorStorage {
    public static final String TAG_KEY = "TaczFixesGunColor";
    private static final String TARGETS_KEY = "targets";
    private static final String CAMO_KEY = "camo";
    private static final String CREATIVE_CAMO = "creative_camo";
    public static final int MAX_CLUSTERS = 32;
    /** 迷彩 id 最长长度(资源位置完整写法), 与网络包上限一致。 */
    public static final int MAX_CAMO_LENGTH = 128;

    /** 客户端注册: 迷彩 id 变化时让渲染侧的按实例缓存失效, 保证切换后立即生效。 */
    private static volatile Runnable camoChangeListener;

    private GunColorStorage() {
    }

    /** 预览与服务端共用。只更新物理配件，保留槽位的原厂件选择。 */
    public static void writeAttachment(ItemStack gun, String slotId, ItemStack attachment) {
        if (!slotId.startsWith("t:")) {
            CustomSlotStorage.updatePhysical(gun, slotId, attachment);
            return;
        }
        CompoundTag saved = ItemNbt.saveStack(attachment);
        if (saved.isEmpty()) return;
        String type = slotId.substring(2).toUpperCase(Locale.US);
        ItemNbt.mutate(gun, tag -> tag.put(GunItemDataAccessor.GUN_ATTACHMENT_BASE + type, saved));
    }

    public static void setCamoChangeListener(Runnable listener) {
        camoChangeListener = listener;
    }

    private static void notifyCamoChanged() {
        Runnable listener = camoChangeListener;
        if (listener != null) {
            listener.run();
        }
    }

    public static int[] get(ItemStack gun) {
        CompoundTag color = colorTag(gun);
        if (color == null) return new int[0];
        int[] targets = color.getIntArray(TARGETS_KEY);
        return targets.length > MAX_CLUSTERS ? Arrays.copyOf(targets, MAX_CLUSTERS) : targets;
    }

    /** 只改调色板, 保留已选的动态迷彩。 */
    public static void set(ItemStack gun, int[] targets) {
        if (gun == null || gun.isEmpty()) return;
        int[] safe = targets == null ? new int[0]
                : Arrays.copyOf(targets, Math.min(targets.length, MAX_CLUSTERS));
        ItemNbt.mutate(gun, tag -> {
            CompoundTag color = tag.getCompound(TAG_KEY);
            color.putIntArray(TARGETS_KEY, safe);
            tag.put(TAG_KEY, color);
        });
    }

    /** 当前应用的动态迷彩 id, 空串表示无迷彩。 */
    public static String getCamo(ItemStack stack) {
        String camo = storedCamo(stack);
        if (GunArchive.canUseCamo(stack, camo)) return camo;
        // Observers can render this exact creative selection without granting the challenge.
        CompoundTag color = colorTag(stack);
        return color != null && camo.equals(color.getString(CREATIVE_CAMO)) ? camo : "";
    }

    static String storedCamo(ItemStack stack) {
        CompoundTag color = colorTag(stack);
        if (color == null || !color.contains(CAMO_KEY, 8)) return "";
        String camo = color.getString(CAMO_KEY);
        return camo.length() > MAX_CAMO_LENGTH ? "" : camo;
    }

    /** 设置/清除动态迷彩, 保留调色板。 */
    public static void setCamo(ItemStack stack, String camoId) {
        setCamo(stack, camoId, null);
    }

    public static void setCamo(ItemStack stack, String camoId, Player player) {
        if (stack == null || stack.isEmpty()) return;
        String camo = camoId == null ? "" : camoId;
        if (camo.length() > MAX_CAMO_LENGTH || !GunArchive.canSelectCamo(stack, camo, player)) return;
        boolean creative = player != null && player.isCreative() && !GunArchive.canUseCamo(stack, camo);
        ItemNbt.mutate(stack, tag -> {
            CompoundTag color = tag.getCompound(TAG_KEY);
            if (camo.isEmpty()) color.remove(CAMO_KEY);
            else color.putString(CAMO_KEY, camo);
            if (creative) color.putString(CREATIVE_CAMO, camo);
            else color.remove(CREATIVE_CAMO);
            if (color.isEmpty()) {
                tag.remove(TAG_KEY);
            } else {
                tag.put(TAG_KEY, color);
            }
        });
        notifyCamoChanged();
    }

    public static void clear(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        CompoundTag tag = ItemNbt.get(stack);
        if (tag == null || !tag.contains(TAG_KEY, 10)) return;
        boolean hadCamo = !getCamo(stack).isEmpty();
        ItemNbt.mutate(stack, root -> root.remove(TAG_KEY));
        if (hadCamo) notifyCamoChanged();
    }

    private static CompoundTag colorTag(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        CompoundTag tag = ItemNbt.get(stack);
        if (tag == null || !tag.contains(TAG_KEY, 10)) return null;
        return tag.getCompound(TAG_KEY);
    }
}
