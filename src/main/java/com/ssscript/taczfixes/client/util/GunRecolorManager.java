package com.ssscript.taczfixes.client.util;

import com.ssscript.taczfixes.common.util.ItemNbt;
import com.mojang.blaze3d.platform.NativeImage;
import com.ssscript.taczfixes.common.data.CustomSlotManager;
import com.ssscript.taczfixes.common.util.CustomSlotStorage;
import com.ssscript.taczfixes.common.util.GunColorStorage;
import com.tacz.guns.api.TimelessAPI;
import com.ssscript.taczfixes.common.compat.LrWeapons;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import com.tacz.guns.resource.CommonAssetsManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import com.ssscript.taczfixes.common.data.GunPackHooks;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 枪械贴图调色: 把贴图像素按 Lab 颜色聚类分组, 每组可指定目标色,
 * 重着色时保留像素相对组均值的饱和度/明度偏移(渐变不丢失), 结果上传为 DynamicTexture。
 * 算法参考独立 HTML 工具(相同流程: Lab + k-means + 合并 + 256x256 s/l 查表)。
 */
public final class GunRecolorManager {
    public static final int MIN_CLUSTERS = 2;
    public static final int MAX_CLUSTERS = 12;
    private static final int DEFAULT_GUN_CLUSTERS = 6;
    private static final int DEFAULT_ATTACHMENT_CLUSTERS = 3;
    private static final int SAMPLE_MAX = 12000;
    /** 聚类距离阈值(加权 HSL 空间)。 */
    private static final float MERGE_DISTANCE = 0.22f;
    private static final int CACHE_LIMIT = 16;
    private static final long KMEANS_SEED = 0x5EEDL;

    /** 调色面板当前显示的分组数(跟随面板目标类型)。 */
    private static int uiClusterCount = DEFAULT_GUN_CLUSTERS;

    /** 查询原始贴图时置位, 阻止 getModelTexture 的调色拦截递归/串用。 */
    private static final ThreadLocal<Boolean> SOURCE_LOOKUP = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final ThreadLocal<Deque<ItemStack>> RENDER_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);
    /** 与 RENDER_STACK 同步的"是否禁用本模组调色"标记(安装了涂装模块的枪械)。 */
    private static final ThreadLocal<Deque<Boolean>> SUPPRESS_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);
    /** 配件渲染时它所属的枪: 配件自身没有迷彩 NBT 时, 动态迷彩跟随枪。 */
    private static final ThreadLocal<Deque<ItemStack>> CAMO_SOURCE_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);
    // 像素数组按实际字节计费。单张超大贴图允许独占缓存，避免每帧重做聚类。
    private static final long TEXTURE_BUDGET = 64L * 1024 * 1024;
    private static final Map<String, TextureData> TEXTURES = new LinkedHashMap<>(16, 0.75F, true);
    private static long textureBytes;
    private static final LinkedHashMap<String, Recached> RECACHED = new LinkedHashMap<>();
    /** 重着色贴图 -> 原始贴图, 供 PBR 查找原 _s/_n 贴图。 */
    private static final Map<ResourceLocation, ResourceLocation> SOURCES = new HashMap<>();

    public record Cluster(int rgb, float r, float g, float b, float h, float s, float l, int count) {
    }

    private record Recached(ResourceLocation rl, DynamicTexture texture) {
    }

    private static final class TextureData {
        final int width;
        final int height;
        final int[] argb;
        final byte[] assign;
        final byte[] pixS;
        final byte[] pixL;
        final List<Cluster> clusters;

        TextureData(int width, int height, int[] argb, byte[] assign, byte[] pixS, byte[] pixL,
                    List<Cluster> clusters) {
            this.width = width;
            this.height = height;
            this.argb = argb;
            this.assign = assign;
            this.pixS = pixS;
            this.pixL = pixL;
            this.clusters = clusters;
        }
    }

    private GunRecolorManager() {
    }

    public static int clusterCount() {
        return uiClusterCount;
    }

    public static void applyClusterCountFor(ItemStack target) {
        uiClusterCount = countFor(target);
    }

    /** 用调色板长度记录请求分组数。聚类合并后的空位以 -1 补齐，网络和改装码沿用同一数组。 */
    public static void setClusterCount(ItemStack target, int value) {
        uiClusterCount = Math.max(MIN_CLUSTERS, Math.min(MAX_CLUSTERS, value));
        GunColorStorage.set(target, palette(new int[0], uiClusterCount));
    }

    private static int countFor(ItemStack item) {
        int stored = GunColorStorage.get(item).length;
        if (stored > 0) return Math.max(MIN_CLUSTERS, Math.min(MAX_CLUSTERS, stored));
        return isAttachment(item) ? DEFAULT_ATTACHMENT_CLUSTERS : DEFAULT_GUN_CLUSTERS;
    }

    private static boolean isAttachment(ItemStack item) {
        return item != null && !item.isEmpty() && !(item.getItem() instanceof IGun)
                && IAttachment.getIAttachmentOrNull(item) != null;
    }

    // ---------------- 渲染上下文 ----------------

    public static void pushRenderStack(ItemStack stack) {
        // 仅按当前物品自身判断: 枪械装了涂装模块时只禁用枪械本体的调色, 配件仍可调色。
        SUPPRESS_STACK.get().push(Boolean.valueOf(hasPaintModule(stack)));
        RENDER_STACK.get().push(stack);
    }

    public static void popRenderStack() {
        Deque<ItemStack> stack = RENDER_STACK.get();
        if (!stack.isEmpty()) stack.pop();
        Deque<Boolean> suppress = SUPPRESS_STACK.get();
        if (!suppress.isEmpty()) suppress.pop();
    }

    private static ItemStack currentStack() {
        Deque<ItemStack> stack = RENDER_STACK.get();
        return stack.isEmpty() ? null : stack.peek();
    }

    /** 当前渲染上下文里的物品(动态迷彩据此读取 NBT)。 */
    public static ItemStack currentRenderItem() {
        return currentStack();
    }

    /** Native attachments pass their owner explicitly. Custom slots may only push the attachment. */
    public static ItemStack currentGun() {
        ItemStack owner = currentCamoSource();
        if (owner != null && owner.getItem() instanceof IGun) return owner;
        for (ItemStack item : RENDER_STACK.get()) {
            if (item.getItem() instanceof IGun || LrWeapons.supports(item)) return item;
        }
        return ItemStack.EMPTY;
    }

    /** 渲染配件模型期间记录它所属的枪, 供动态迷彩兜底。 */
    public static void pushCamoSource(ItemStack gunStack) {
        CAMO_SOURCE_STACK.get().push(gunStack);
    }

    public static void popCamoSource() {
        Deque<ItemStack> stack = CAMO_SOURCE_STACK.get();
        if (!stack.isEmpty()) stack.pop();
    }

    /** 配件渲染时它所属的枪; 没有枪在渲染(或枪是空栈)时返回 null。 */
    public static ItemStack currentCamoSource() {
        Deque<ItemStack> stack = CAMO_SOURCE_STACK.get();
        if (stack.isEmpty()) {
            return null;
        }
        ItemStack source = stack.peek();
        return source == null || source.isEmpty() ? null : source;
    }

    /** 当前渲染上下文是否因"涂装模块"(arcana 调色喷罐附件)而禁用本模组调色。 */
    public static boolean isSuppressed() {
        Deque<Boolean> suppress = SUPPRESS_STACK.get();
        return !suppress.isEmpty() && Boolean.TRUE.equals(suppress.peek());
    }

    /**
     * 该物品是否属于/安装了涂装模块(tacz:paint_module 标签)。
     * 涂装模块由 arcana 自行上色, 此时本模组调色让位, 避免两边互相覆盖。
     */
    public static boolean hasPaintModule(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof IGun gun) {
            return gunHasPaintModule(stack, gun);
        }
        IAttachment attachment = IAttachment.getIAttachmentOrNull(stack);
        return attachment != null && isPaintModule(attachment.getAttachmentId(stack));
    }

    private static boolean gunHasPaintModule(ItemStack gunStack, IGun gun) {
        Set<String> modules = paintModuleIds();
        if (modules.isEmpty()) {
            return false;
        }
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) {
                continue;
            }
            ResourceLocation id = gun.getAttachmentId(gunStack, type);
            if (id != null && modules.contains(id.toString())) {
                return true;
            }
        }
        for (String slotId : CustomSlotManager.getSlots(gunStack).keySet()) {
            ResourceLocation id = CustomSlotStorage.getAttachmentId(gunStack, slotId);
            if (id != null && modules.contains(id.toString())) {
                return true;
            }
        }
        // 兜底: 扫描枪械 NBT 中所有配件物品(含第三方槽位/自定义存储)。
        CompoundTag tag = ItemNbt.get(gunStack);
        return tag != null && taczfixes$nbtHasPaintModule(tag, modules, 0);
    }

    private static boolean taczfixes$nbtHasPaintModule(CompoundTag tag, Set<String> modules, int depth) {
        if (depth > 3) {
            return false;
        }
        for (String key : tag.getAllKeys()) {
            int type = tag.getTagType(key);
            if (type == 10) {
                CompoundTag child = tag.getCompound(key);
                if (taczfixes$isPaintModuleStack(child, modules) || taczfixes$nbtHasPaintModule(child, modules, depth + 1)) {
                    return true;
                }
            } else if (type == 9) {
                ListTag list = tag.getList(key, 10);
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag child = list.getCompound(i);
                    if (taczfixes$isPaintModuleStack(child, modules) || taczfixes$nbtHasPaintModule(child, modules, depth + 1)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean taczfixes$isPaintModuleStack(CompoundTag child, Set<String> modules) {
        if (!child.contains("id", 8)) {
            return false;
        }
        try {
            ItemStack stack = com.ssscript.taczfixes.common.util.ItemNbt.parseStack(child);
            if (stack.isEmpty()) {
                return false;
            }
            IAttachment attachment = IAttachment.getIAttachmentOrNull(stack);
            return attachment != null && modules.contains(String.valueOf(attachment.getAttachmentId(stack)));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isPaintModule(ResourceLocation id) {
        if (id == null) {
            return false;
        }
        Set<String> modules = paintModuleIds();
        return !modules.isEmpty() && modules.contains(id.toString());
    }

    /** tacz:paint_module 标签里的配件 id 集合; 未安装涂装包时为空。 */
    private static Set<String> paintModuleIds() {
        try {
            Set<String> ids = CommonAssetsManager.get()
                    .getAttachmentTags(ResourceLocation.fromNamespaceAndPath("tacz", "paint_module"));
            return ids == null ? Set.of() : ids;
        } catch (Throwable ignored) {
            return Set.of();
        }
    }

    /**
     * 由 GunDisplayInstance.getModelTexture() 调用。当前渲染物品有调色数据时返回重着色贴图, 否则 null。
     */
    public static ResourceLocation recolored(ResourceLocation original) {
        if (original == null || Boolean.TRUE.equals(SOURCE_LOOKUP.get())) return null;
        if (isSuppressed()) return null;
        ItemStack stack = currentStack();
        if (stack == null || stack.isEmpty()) return null;
        if (!(stack.getItem() instanceof IGun) && !(stack.getItem() instanceof IAttachment)
                && !LrWeapons.supports(stack)) return null;
        int[] stored = GunColorStorage.get(stack);
        if (!hasAnyTarget(stored)) return null;
        // 只允许用物品自己的贴图做调色, 防止残留/错误的渲染上下文把别的调色板套到当前贴图上
        ResourceLocation own = originalTexture(stack);
        if (own == null || !own.equals(original)) return null;
        int count = countFor(stack);
        String key = original + "@" + count + "#" + Arrays.hashCode(stored);
        Recached cached = RECACHED.get(key);
        if (cached != null) return cached.rl();
        TextureData data = textureData(original, count);
        if (data == null || data.clusters.isEmpty()) return null;
        int size = data.clusters.size();
        int[] targets = stored.length == size ? stored : palette(stored, size);
        if (stored.length > size && !hasAnyTarget(targets)) return null;
        NativeImage image = generate(data, targets);
        if (image == null) return null;
        DynamicTexture texture = new DynamicTexture(image);
        texture.setFilter(false, false);
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath("taczfixes",
                "recolor/" + sanitize(original) + "_" + count + "_" + Integer.toHexString(Arrays.hashCode(stored)));
        Minecraft.getInstance().getTextureManager().register(rl, texture);
        RECACHED.put(key, new Recached(rl, texture));
        SOURCES.put(rl, original);
        trimCache();
        return rl;
    }

    /** 当前渲染物品的基础模型贴图(供 PBR 在贴图被第三方运行时替换时找回 _s/_n)。 */
    public static ResourceLocation currentBaseTexture() {
        return originalTexture(currentStack());
    }

    /** 重着色贴图对应的原始贴图(非重着色贴图原样返回), PBR 用它定位 _s/_n。 */
    public static ResourceLocation sourceOf(ResourceLocation texture) {
        if (texture == null) return null;
        ResourceLocation source = SOURCES.get(texture);
        return source == null ? texture : source;
    }

    // ---------------- 调色盘 API ----------------

    public static List<Cluster> clustersOf(ItemStack gun) {
        ResourceLocation texture = originalTexture(gun);
        if (texture == null) return List.of();
        TextureData data = textureData(texture, countFor(gun));
        return data == null ? List.of() : data.clusters;
    }

    /** 读取枪械已保存的调色板(长度自动补齐到当前分组数, -1 表示原色)。 */
    public static int[] targetsOf(ItemStack gun) {
        List<Cluster> clusters = clustersOf(gun);
        if (clusters.isEmpty()) return new int[0];
        return palette(gun, clusters.size());
    }

    /** 原始(未补长度)保存值, 用于网络同步。 */
    public static int[] rawTargets(ItemStack gun) {
        return GunColorStorage.get(gun);
    }

    public static void setTarget(ItemStack gun, int index, int rgb) {
        List<Cluster> clusters = clustersOf(gun);
        if (index < 0 || index >= clusters.size()) return;
        int[] targets = palette(gun, countFor(gun));
        targets[index] = rgb & 0xFFFFFF;
        GunColorStorage.set(gun, targets);
    }

    public static void resetTarget(ItemStack gun, int index) {
        List<Cluster> clusters = clustersOf(gun);
        if (index < 0 || index >= clusters.size()) return;
        int[] targets = palette(gun, countFor(gun));
        targets[index] = -1;
        GunColorStorage.set(gun, targets);
    }

    public static void resetAll(ItemStack gun) {
        GunColorStorage.set(gun, palette(new int[0], countFor(gun)));
    }

    public static void clearTextures() {
        TEXTURES.clear();
        textureBytes = 0L;
        releaseAll();
    }

    private static void releaseAll() {
        for (Recached cached : RECACHED.values()) {
            Minecraft.getInstance().getTextureManager().release(cached.rl());
        }
        RECACHED.clear();
        SOURCES.clear();
    }

    public static ResourceLocation originalTexture(ItemStack item) {
        if (item == null || item.isEmpty()) return null;
        SOURCE_LOOKUP.set(Boolean.TRUE);
        try {
            if (item.getItem() instanceof IGun) {
                return TimelessAPI.getGunDisplay(item).map(GunDisplayInstance::getModelTexture).orElse(null);
            }
            if (LrWeapons.supports(item)) {
                var renderer = LrWeaponRender.renderer(item);
                return renderer == null ? null : renderer.getTextureLocation(item);
            }
            IAttachment attachment = IAttachment.getIAttachmentOrNull(item);
            if (attachment == null) return null;
            ResourceLocation id = attachment.getAttachmentId(item);
            if (id == null) return null;
            return TimelessAPI.getClientAttachmentIndex(id)
                    .map(ClientAttachmentIndex::getModelTexture).orElse(null);
        } finally {
            SOURCE_LOOKUP.set(Boolean.FALSE);
        }
    }

    // ---------------- 数据装载 ----------------

    /** Skip transparent UV islands during refit picking. Never run color clustering for a hit test. */
    public static boolean visibleTexel(ResourceLocation texture, float u, float v) {
        if (texture == null) return true;
        TextureData data = TEXTURES.get(texture + "@" + uiClusterCount);
        if (data == null) return true;
        int x = Math.floorMod((int) Math.floor(u * data.width), data.width);
        int y = Math.floorMod((int) Math.floor(v * data.height), data.height);
        return (data.argb[y * data.width + x] >>> 24) >= 26;
    }

    private static TextureData textureData(ResourceLocation rl, int count) {
        // 按 (贴图, 分组数) 缓存: 枪械与配件使用各自的分组数, 互不影响。
        String key = rl + "@" + count;
        if (TEXTURES.containsKey(key)) return TEXTURES.get(key);
        TextureData data = buildTextureData(rl, count);
        TEXTURES.put(key, data);
        textureBytes += pixelBytes(data);
        while (TEXTURES.size() > 1 && (textureBytes > TEXTURE_BUDGET || TEXTURES.size() > 128)) {
            String oldest = TEXTURES.keySet().iterator().next();
            textureBytes -= pixelBytes(TEXTURES.remove(oldest));
        }
        return data;
    }

    private static long pixelBytes(TextureData data) {
        if (data == null) return 0L;
        return 4L * data.argb.length + data.assign.length + data.pixS.length + data.pixL.length;
    }

    private static TextureData buildTextureData(ResourceLocation rl, int clusterTarget) {
        NativeImage image = readTexture(rl);
        if (image == null) return null;
        int width = image.getWidth();
        int height = image.getHeight();
        int n = width * height;
        int[] argb = new int[n];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int abgr = image.getPixelRGBA(x, y);
                int a = (abgr >>> 24) & 255;
                int b = (abgr >>> 16) & 255;
                int g = (abgr >>> 8) & 255;
                int r = abgr & 255;
                argb[y * width + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        image.close();

        // 1. 每像素 HSV(聚类在"色相权重更高"的空间进行, 权重可配置)
        float[] hsl = new float[n * 3];
        byte[] pixS = new byte[n];
        byte[] pixL = new byte[n];
        for (int i = 0; i < n; i++) {
            int p = argb[i];
            if (((p >>> 24) & 255) < 10) continue;
            float[] c = rgbToHsv(((p >>> 16) & 255) / 255.0f, ((p >>> 8) & 255) / 255.0f, (p & 255) / 255.0f);
            hsl[i * 3] = c[0];
            hsl[i * 3 + 1] = c[1];
            hsl[i * 3 + 2] = c[2];
            pixS[i] = (byte) (int) (c[1] * 255.0f);
            pixL[i] = (byte) (int) (c[2] * 255.0f);
        }

        // 2. 采样
        int step = Math.max(1, n / SAMPLE_MAX);
        int sampleCount = 0;
        for (int i = 0; i < n; i += step) {
            if (((argb[i] >>> 24) & 255) >= 10) sampleCount++;
        }
        float[] samples = new float[sampleCount * 3];
        int si = 0;
        for (int i = 0; i < n; i += step) {
            if (((argb[i] >>> 24) & 255) < 10) continue;
            samples[si++] = hsl[i * 3];
            samples[si++] = hsl[i * 3 + 1];
            samples[si++] = hsl[i * 3 + 2];
        }

        // 3. k-means + 合并
        int k = Math.max(1, Math.min(clusterTarget, si / 3));
        List<float[]> centers = kmeans(samples, si / 3, k);
        centers = mergeCenters(centers, MERGE_DISTANCE);
        int clusterN = Math.max(1, centers.size());

        // 4. 归类 + 统计
        int[] sumR = new int[clusterN];
        int[] sumG = new int[clusterN];
        int[] sumB = new int[clusterN];
        double[] sumS = new double[clusterN];
        double[] sumL = new double[clusterN];
        int[] count = new int[clusterN];
        byte[] assign = new byte[n];
        Arrays.fill(assign, (byte) -1);
        for (int i = 0; i < n; i++) {
            int p = argb[i];
            if (((p >>> 24) & 255) < 10) continue;
            float h = hsl[i * 3];
            float s = hsl[i * 3 + 1];
            float l = hsl[i * 3 + 2];
            int best = 0;
            float bestDist = Float.MAX_VALUE;
            for (int c = 0; c < clusterN; c++) {
                float[] center = centers.get(c);
                float dist = weightedDistanceSq(h, s, l, center[0], center[1], center[2]);
                if (dist < bestDist) {
                    bestDist = dist;
                    best = c;
                }
            }
            assign[i] = (byte) best;
            sumR[best] += (p >>> 16) & 255;
            sumG[best] += (p >>> 8) & 255;
            sumB[best] += p & 255;
            sumS[best] += s;
            sumL[best] += l;
            count[best]++;
        }

        // 5. 分组信息
        List<Cluster> clusters = new ArrayList<>();
        for (int c = 0; c < clusterN; c++) {
            if (count[c] == 0) continue;
            float r = sumR[c] / (float) count[c];
            float g = sumG[c] / (float) count[c];
            float b = sumB[c] / (float) count[c];
            float h = rgbToHsv(r / 255.0f, g / 255.0f, b / 255.0f)[0];
            clusters.add(new Cluster(((int) r << 16) | ((int) g << 8) | (int) b,
                    r, g, b, h, (float) (sumS[c] / count[c]), (float) (sumL[c] / count[c]), count[c]));
        }
        // 空簇被跳过, 重新映射 assign
        if (clusters.size() != clusterN) {
            int[] remap = new int[clusterN];
            Arrays.fill(remap, -1);
            int next = 0;
            for (int c = 0; c < clusterN; c++) {
                if (count[c] > 0) remap[c] = next++;
            }
            for (int i = 0; i < n; i++) {
                int c = assign[i];
                if (c >= 0) assign[i] = (byte) remap[c];
            }
        }
        return new TextureData(width, height, argb, assign, pixS, pixL, clusters);
    }

    private static NativeImage generate(TextureData data, int[] targets) {
        int n = data.width * data.height;
        NativeImage out = new NativeImage(NativeImage.Format.RGBA, data.width, data.height, false);
        int clusterN = data.clusters.size();
        int[][] tables = new int[clusterN][];
        for (int c = 0; c < clusterN; c++) {
            if (c >= targets.length || targets[c] < 0) continue;
            Cluster cluster = data.clusters.get(c);
            float[] hsl = rgbToHsv(((targets[c] >> 16) & 255) / 255.0f,
                    ((targets[c] >> 8) & 255) / 255.0f, (targets[c] & 255) / 255.0f);
            tables[c] = buildTable(hsl[0], hsl[1] - cluster.s(), hsl[2] - cluster.l());
        }
        for (int i = 0; i < n; i++) {
            int p = data.argb[i];
            int a = (p >>> 24) & 255;
            int c = data.assign[i];
            int rgb = p & 0xFFFFFF;
            if (a >= 10 && c >= 0 && c < clusterN && tables[c] != null) {
                int ti = ((data.pixS[i] & 255) << 8) | (data.pixL[i] & 255);
                rgb = tables[c][ti];
            }
            int x = i % data.width;
            int y = i / data.width;
            out.setPixelRGBA(x, y, (a << 24) | (((rgb) & 255) << 16) | (((rgb >>> 8) & 255) << 8) | ((rgb >>> 16) & 255));
        }
        return out;
    }

    // ---------------- 算法工具 ----------------

    /** 加权距离平方: 色相权重最大(按双方饱和度衰减, 灰色不参与色相较), 饱和度/亮度权重次之。 */
    private static float weightedDistanceSq(float h1, float s1, float l1, float h2, float s2, float l2) {
        float dh = Math.abs(h1 - h2);
        if (dh > 0.5f) dh = 1.0f - dh;
        float hueWeight = com.ssscript.taczfixes.common.config.Config.RECOLOR_HUE_WEIGHT.get().floatValue();
        float satWeight = com.ssscript.taczfixes.common.config.Config.RECOLOR_SATURATION_WEIGHT.get().floatValue();
        float lightWeight = com.ssscript.taczfixes.common.config.Config.RECOLOR_LIGHTNESS_WEIGHT.get().floatValue();
        float wh = dh * hueWeight * Math.min(s1, s2);
        float ws = (s1 - s2) * satWeight;
        float wl = (l1 - l2) * lightWeight;
        return wh * wh + ws * ws + wl * wl;
    }

    private static List<float[]> kmeans(float[] samples, int n, int k) {
        k = Math.min(k, Math.max(1, n));
        List<float[]> centers = new ArrayList<>();
        if (n <= 0) return centers;
        Random random = new Random(KMEANS_SEED);
        int first = random.nextInt(n);
        centers.add(new float[]{samples[first * 3], samples[first * 3 + 1], samples[first * 3 + 2]});
        float[] d2 = new float[n];
        Arrays.fill(d2, Float.MAX_VALUE);
        for (int c = 1; c < k; c++) {
            float[] last = centers.get(c - 1);
            float total = 0.0f;
            for (int i = 0; i < n; i++) {
                float dist = weightedDistanceSq(samples[i * 3], samples[i * 3 + 1], samples[i * 3 + 2],
                        last[0], last[1], last[2]);
                if (dist < d2[i]) d2[i] = dist;
                total += d2[i];
            }
            int chosen = random.nextInt(n);
            if (total > 1.0E-12f) {
                float r = random.nextFloat() * total;
                float acc = 0.0f;
                for (int i = 0; i < n; i++) {
                    acc += d2[i];
                    if (acc >= r) {
                        chosen = i;
                        break;
                    }
                }
            }
            centers.add(new float[]{samples[chosen * 3], samples[chosen * 3 + 1], samples[chosen * 3 + 2]});
        }

        float[] sumS = new float[k];
        float[] sumL = new float[k];
        float[] sumHx = new float[k];
        float[] sumHy = new float[k];
        int[] counts = new int[k];
        for (int iter = 0; iter < 20; iter++) {
            Arrays.fill(sumS, 0.0f);
            Arrays.fill(sumL, 0.0f);
            Arrays.fill(sumHx, 0.0f);
            Arrays.fill(sumHy, 0.0f);
            Arrays.fill(counts, 0);
            for (int i = 0; i < n; i++) {
                float h = samples[i * 3];
                float s = samples[i * 3 + 1];
                float l = samples[i * 3 + 2];
                int best = 0;
                float bestDist = Float.MAX_VALUE;
                for (int c = 0; c < k; c++) {
                    float[] center = centers.get(c);
                    float dist = weightedDistanceSq(h, s, l, center[0], center[1], center[2]);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = c;
                    }
                }
                double angle = h * Math.PI * 2.0;
                sumHx[best] += (float) Math.cos(angle);
                sumHy[best] += (float) Math.sin(angle);
                sumS[best] += s;
                sumL[best] += l;
                counts[best]++;
            }
            for (int c = 0; c < k; c++) {
                if (counts[c] > 0) {
                    float[] center = centers.get(c);
                    if (sumHx[c] != 0.0f || sumHy[c] != 0.0f) {
                        float h = (float) (Math.atan2(sumHy[c], sumHx[c]) / (Math.PI * 2.0));
                        if (h < 0.0f) h += 1.0f;
                        center[0] = h;
                    }
                    center[1] = sumS[c] / counts[c];
                    center[2] = sumL[c] / counts[c];
                }
            }
        }
        return centers;
    }

    private static List<float[]> mergeCenters(List<float[]> centers, float threshold) {
        float thresholdSq = threshold * threshold;
        List<float[]> out = new ArrayList<>();
        for (float[] center : centers) out.add(center.clone());
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int i = 0; i < out.size() && !changed; i++) {
                for (int j = i + 1; j < out.size(); j++) {
                    if (weightedDistanceSq(out.get(i)[0], out.get(i)[1], out.get(i)[2],
                            out.get(j)[0], out.get(j)[1], out.get(j)[2]) < thresholdSq) {
                        float[] a = out.get(i);
                        float[] b = out.get(j);
                        double ax = Math.cos(a[0] * Math.PI * 2.0);
                        double ay = Math.sin(a[0] * Math.PI * 2.0);
                        double bx = Math.cos(b[0] * Math.PI * 2.0);
                        double by = Math.sin(b[0] * Math.PI * 2.0);
                        if (ax + bx != 0.0 || ay + by != 0.0) {
                            float h = (float) (Math.atan2(ay + by, ax + bx) / (Math.PI * 2.0));
                            if (h < 0.0f) h += 1.0f;
                            a[0] = h;
                        }
                        a[1] = (a[1] + b[1]) / 2.0f;
                        a[2] = (a[2] + b[2]) / 2.0f;
                        out.remove(j);
                        changed = true;
                        break;
                    }
                }
            }
        }
        return out;
    }

    private static int[] buildTable(float h, float dS, float dL) {
        int[] table = new int[65536];
        for (int si = 0; si < 256; si++) {
            float s = clamp01(si / 255.0f + dS);
            int base = si << 8;
            for (int li = 0; li < 256; li++) {
                float l = clamp01(li / 255.0f + dL);
                table[base | li] = hsvToRgb(h, s, l);
            }
        }
        return table;
    }

    /** HSV(色相/饱和度/明度) 转 RGB; 明度 v=1 即满饱和色, 与调色滑块一致。 */
    public static int hsvToRgb(float h, float s, float v) {
        h = h - (float) Math.floor(h);
        s = clamp01(s);
        v = clamp01(v);
        if (s <= 1.0E-6f) {
            int gray = Math.round(v * 255.0f);
            return (gray << 16) | (gray << 8) | gray;
        }
        float hh = h * 6.0f;
        int i = (int) Math.floor(hh);
        float f = hh - i;
        float p = v * (1.0f - s);
        float q = v * (1.0f - s * f);
        float t = v * (1.0f - s * (1.0f - f));
        float r;
        float g;
        float b;
        switch (i % 6) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return (Math.round(r * 255.0f) << 16) | (Math.round(g * 255.0f) << 8) | Math.round(b * 255.0f);
    }

    public static float[] rgbToHsv(float r, float g, float b) {
        float mx = Math.max(r, Math.max(g, b));
        float mn = Math.min(r, Math.min(g, b));
        float d = mx - mn;
        float h = 0.0f;
        if (d > 1.0E-6f) {
            if (mx == r) {
                h = (g - b) / d + (g < b ? 6.0f : 0.0f);
            } else if (mx == g) {
                h = (b - r) / d + 2.0f;
            } else {
                h = (r - g) / d + 4.0f;
            }
            h /= 6.0f;
        }
        float s = mx <= 1.0E-6f ? 0.0f : d / mx;
        return new float[]{h, s, mx};
    }

    private static float clamp01(float v) {
        return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
    }

    private static boolean hasAnyTarget(int[] targets) {
        for (int target : targets) {
            if (target >= 0) return true;
        }
        return false;
    }

    private static int[] palette(ItemStack gun, int size) {
        return palette(GunColorStorage.get(gun), size);
    }

    private static int[] palette(int[] stored, int size) {
        int[] targets = new int[size];
        Arrays.fill(targets, -1);
        System.arraycopy(stored, 0, targets, 0, Math.min(stored.length, size));
        return targets;
    }

    private static void trimCache() {
        while (RECACHED.size() > CACHE_LIMIT) {
            String oldest = RECACHED.keySet().iterator().next();
            Recached removed = RECACHED.remove(oldest);
            if (removed != null) {
                Minecraft.getInstance().getTextureManager().release(removed.rl());
                SOURCES.remove(removed.rl());
            }
        }
    }

    private static String sanitize(ResourceLocation rl) {
        return (rl.getNamespace() + "_" + rl.getPath()).replaceAll("[^a-z0-9_./-]", "_");
    }

    private static NativeImage readTexture(ResourceLocation rl) {
        Path gameDir = Minecraft.getInstance().gameDirectory.toPath();
        Path taczDir = gameDir.resolve("tacz");
        String path = rl.getPath();
        String relative;
        if (path.startsWith("textures/")) {
            relative = "assets/" + rl.getNamespace() + "/" + path + (path.endsWith(".png") ? "" : ".png");
        } else if (path.endsWith(".png")) {
            relative = "assets/" + rl.getNamespace() + "/" + path;
        } else {
            relative = "assets/" + rl.getNamespace() + "/textures/" + path + ".png";
        }
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(rl);
            if (resource.isPresent()) {
                try (InputStream in = resource.get().open()) {
                    return NativeImage.read(NativeImage.Format.RGBA, in);
                }
            }
        } catch (Exception ignored) {
        }
        // 动态注册的枪包资源不一定出现在原版资源管理器中。
        try {
            for (Object pack : GunPackHooks.activePacks(taczDir)) {
                Path file = GunPackHooks.pathOf(pack);
                if (file == null) continue;
                for (String prefix : GunPackHooks.prefixes(pack)) {
                    NativeImage image = readFromPath(file, prefix + relative);
                    if (image != null) return image;
                }
            }
        } catch (ReflectiveOperationException ex) {
            com.ssscript.taczfixes.TaczFixesMod.LOGGER.warn("Could not resolve texture {}", rl, ex);
        }
        return null;
    }

    private static NativeImage readFromPath(Path child, String relative) {
        try {
            if (Files.isDirectory(child)) {
                Path file = child.resolve(relative);
                if (!Files.isRegularFile(file)) return null;
                try (InputStream in = Files.newInputStream(file)) {
                    return NativeImage.read(NativeImage.Format.RGBA, in);
                }
            } else if (Files.isRegularFile(child)) {
                try (ZipFile zip = new ZipFile(child.toFile())) {
                    ZipEntry entry = zip.getEntry(relative);
                    if (entry == null) return null;
                    try (InputStream in = zip.getInputStream(entry)) {
                        return NativeImage.read(NativeImage.Format.RGBA, in);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
