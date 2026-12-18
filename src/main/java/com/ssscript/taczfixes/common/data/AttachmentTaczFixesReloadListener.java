package com.ssscript.taczfixes.common.data;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacz.guns.resource.pojo.data.attachment.Modifier;
import com.tacz.guns.util.ResourceScanner;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@SuppressWarnings({"unchecked", "deprecation", "removal", "rawtypes"})
public class AttachmentTaczFixesReloadListener implements PreparableReloadListener {
    private static final Logger LOGGER = LogManager.getLogger("taczfixes");
    private static final Gson GSON = new Gson();

    @Override
    public CompletableFuture<Void> reload(PreparableReloadListener.PreparationBarrier barrier,
                                          ResourceManager resourceManager, ProfilerFiller prepareProfiler,
                                          ProfilerFiller applyProfiler, Executor backgroundExecutor,
                                          Executor gameExecutor) {
        return CompletableFuture.supplyAsync(() -> scan(resourceManager), backgroundExecutor)
                .thenCompose(barrier::wait)
                .thenAcceptAsync(map -> { AttachmentTaczFixesManager.putAll(map); CustomSlotManager.bumpDataStamp(); }, gameExecutor);
    }

    private static Map<ResourceLocation, AttachmentTaczFixesData> scan(ResourceManager resourceManager) {
        Map<ResourceLocation, AttachmentTaczFixesData> result = new HashMap<>();
        Map<ResourceLocation, JsonElement> all = new HashMap<>();
        all.putAll(ResourceScanner.scanDirectory(resourceManager, "data/attachments", GSON));
        // 槽位适配器 data(data/<ns>/slot_adapters) 复用配件 taczfixes 格式, 使适配器能像配件一样提供加成
        all.putAll(ResourceScanner.scanDirectory(resourceManager, "data/slot_adapters", GSON));
        for (Map.Entry<ResourceLocation, JsonElement> entry : all.entrySet()) {
            JsonElement element = entry.getValue();
            if (element == null || !element.isJsonObject()) continue;
            JsonObject root = element.getAsJsonObject();
            JsonElement tfElement = root.get("taczfixes");
            if ((tfElement == null || !tfElement.isJsonObject()) && !root.has("gunsmithlib_extension")) continue;
            try {
                AttachmentTaczFixesData data = tfElement != null && tfElement.isJsonObject()
                        ? parse(tfElement.getAsJsonObject())
                        : new AttachmentTaczFixesData();
                if (data != null) {
                    if (data.shield == null) {
                        data.shield = parseGunShield(root);
                    }
                    if (data.shield != null || tfElement != null && tfElement.isJsonObject()) {
                        result.put(entry.getKey(), data);
                    }
                }
            } catch (Exception ex) {
                LOGGER.error("taczfixes: failed to parse taczfixes of attachment data {}", entry.getKey(), ex);
            }
        }
        return result;
    }

    public static AttachmentTaczFixesData parse(JsonObject tf) {
        AttachmentTaczFixesData data = GSON.fromJson(tf, AttachmentTaczFixesData.class);
        if (data == null) return null;
        data.zeroing = ZeroingSettings.parse(tf);
        JsonElement rmElement = tf.get("recoil_multiplier");
        if (rmElement != null && rmElement.isJsonObject()) {
            RecoilConfigJsonParser.collectRecoilModifiers(data.recoil_multiplier, rmElement.getAsJsonObject());
        }
        JsonElement iaElement = tf.get("inaccuracy_multiplier");
        if (iaElement != null && iaElement.isJsonObject()) {
            data.inaccuracy_multiplier = parseInaccuracyAdjust(iaElement.getAsJsonObject());
        }
        // 配件定义的槽位不支持 hidden 开关; dependence/conflict 与枪械槽一致生效。
        if (data.attachment_slots != null) {
            data.attachment_slots.hidden_unavailable = null;
            data.attachment_slots.hidden_unavailable_default = null;
        }
        return data;
    }

    /** 解析 gunsmithlib_extension.shield.taczfixes 内的枪盾配置。 */
    private static GunTaczFixesData.ShieldConfig parseGunShield(JsonObject root) {
        try {
            if (root == null || !root.has("gunsmithlib_extension")) return null;
            JsonElement gsElement = root.get("gunsmithlib_extension");
            if (gsElement == null || !gsElement.isJsonObject()) return null;
            JsonElement shieldElement = gsElement.getAsJsonObject().get("shield");
            if (shieldElement == null || !shieldElement.isJsonObject()) return null;
            JsonElement tfElement = shieldElement.getAsJsonObject().get("taczfixes");
            if (tfElement == null || !tfElement.isJsonObject()) return null;
            return GSON.fromJson(tfElement, GunTaczFixesData.ShieldConfig.class);
        } catch (Exception ex) {
            return null;
        }
    }

    private static AttachmentTaczFixesData.InaccuracyAdjust parseInaccuracyAdjust(JsonObject ia) {
        AttachmentTaczFixesData.InaccuracyAdjust adj = new AttachmentTaczFixesData.InaccuracyAdjust();
        adj.max_stack = parseModifier(ia.getAsJsonObject("max_stack"));
        adj.per_shot = parseModifier(ia.getAsJsonObject("per_shot"));
        adj.cooldown_speed = parseModifier(ia.getAsJsonObject("cooldown_speed"));
        adj.cooldown_delay = parseModifier(ia.getAsJsonObject("cooldown_delay"));
        return adj;
    }

    private static Modifier parseModifier(JsonObject obj) {
        if (obj == null) return null;
        Modifier mod = GSON.fromJson(obj, Modifier.class);
        if (mod == null) return null;
        if (obj.has("addned") && obj.get("addned").isJsonPrimitive() && !obj.has("addend")) {
            mod.setAddend(obj.get("addned").getAsDouble());
        }
        return mod;
    }
}
