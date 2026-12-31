package com.ssscript.taczfixes.common.data;

import com.ssscript.taczfixes.common.config.Config;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.InaccuracyType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class TaczFixesDataManager {
    private static volatile Map<ResourceLocation, GunTaczFixesData> serverData = new ConcurrentHashMap<>();
    private static volatile Map<ResourceLocation, GunTaczFixesData> clientData;
    private static final Map<ResourceLocation, ResourceLocation> DATA_ID_CACHE = new ConcurrentHashMap<>();

    private TaczFixesDataManager() {}

    static boolean useClientData() {
        if (clientData == null) return false;
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        // 单人世界由集成服发布包含内置数据包及覆盖项的完整快照，所有线程读取同一版本。
        // 退出单人世界后，联机客户端仍保留自己上次资源重载得到的本地枪包。
        return server == null;
    }

    public static void replace(boolean client, Map<ResourceLocation, GunTaczFixesData> values) {
        var snapshot = new ConcurrentHashMap<>(values);
        if (client) clientData = snapshot;
        else serverData = snapshot;
        DATA_ID_CACHE.clear();
        CustomSlotManager.bumpDataStamp();
        syncPosAlterRanges(client, snapshot);
    }

    public static GunTaczFixesData get(ResourceLocation dataId) {
        return getAll().get(dataId);
    }

    public static void put(ResourceLocation dataId, GunTaczFixesData data) {
        if (dataId != null && data != null) {
            getAll().put(dataId, data);
        }
    }

    public static Map<ResourceLocation, GunTaczFixesData> getAll() {
        return useClientData() ? clientData : serverData;
    }

    /** 把枪械 data 中的 pos_alter 范围同步到运行时管理器。 */
    public static void syncPosAlterRanges() {
        syncPosAlterRanges(useClientData(), getAll());
    }

    private static void syncPosAlterRanges(boolean client, Map<ResourceLocation, GunTaczFixesData> snapshot) {
        Map<ResourceLocation, Map<String, float[]>> ranges = new java.util.HashMap<>();
        for (Map.Entry<ResourceLocation, GunTaczFixesData> entry : snapshot.entrySet()) {
            Map<String, java.util.List<Double>> configured = entry.getValue() == null ? null : entry.getValue().pos_alter;
            if (configured == null || configured.isEmpty()) continue;
            Map<String, float[]> slotRanges = new java.util.HashMap<>();
            for (Map.Entry<String, java.util.List<Double>> slot : configured.entrySet()) {
                java.util.List<Double> values = slot.getValue();
                if (values == null || values.size() < 2) continue;
                Double minValue = values.get(0);
                Double maxValue = values.get(1);
                if (minValue == null || maxValue == null || !Double.isFinite(minValue.doubleValue()) || !Double.isFinite(maxValue.doubleValue())) continue;
                float min = (float) minValue.doubleValue();
                float max = (float) maxValue.doubleValue();
                slotRanges.put(slot.getKey(), new float[]{Math.min(min, max), Math.max(min, max)});
            }
            if (!slotRanges.isEmpty()) {
                ranges.put(entry.getKey(), slotRanges);
            }
        }
        try {
            for (Map.Entry<ResourceLocation, com.tacz.guns.resource.index.CommonGunIndex> gunEntry : TimelessAPI.getAllCommonGunIndex()) {
                com.tacz.guns.resource.index.CommonGunIndex gunIndex = gunEntry.getValue();
                ResourceLocation dataId = gunIndex == null || gunIndex.getPojo() == null ? null : gunIndex.getPojo().getData();
                Map<String, float[]> slotRanges = dataId == null ? null : ranges.get(dataId);
                if (slotRanges != null) {
                    ranges.put(gunEntry.getKey(), slotRanges);
                }
            }
        } catch (RuntimeException ignored) {
        }
        GunPosAlterManager.replace(client, ranges);
    }

    public static ResourceLocation resolveDataId(ResourceLocation gunId) {
        if (gunId == null) return null;
        return DATA_ID_CACHE.computeIfAbsent(gunId, id -> TimelessAPI.getCommonGunIndex(id)
                .map(index -> index.getPojo().getData())
                .orElse(id));
    }

    @Nullable
    public static GunTaczFixesData.MuzzleHeatConfig getMuzzleHeat(ResourceLocation gunId) {
        ResourceLocation dataId = resolveDataId(gunId);
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.muzzle_heat;
    }

    @Nullable
    public static GunTaczFixesData.BlindFireConfig getBlindFire(ResourceLocation gunId) {
        ResourceLocation dataId = resolveDataId(gunId);
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.blind_fire;
    }

    public static Double getLimbFactor(ResourceLocation dataId) {
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.limb_factor;
    }

    public static double windSensitivity(@Nullable GunTaczFixesData data) {
        Double value = data == null ? null : data.wind_sensitivity;
        return value != null && Double.isFinite(value) ? Math.max(0.0, value) : 1.0;
    }

    public static Integer getGunRefitPoint(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.refit_point;
    }

    /** 法术注入最终配置: 枪械 data 中的 imbuement 优先于配置文件; 各项均钳制到有效范围。 */
    public static GunTaczFixesData.ImbuementConfig resolveImbuement(ItemStack gunStack) {
        GunTaczFixesData.ImbuementConfig raw = null;
        if (gunStack != null && !gunStack.isEmpty()) {
            IGun gun = IGun.getIGunOrNull(gunStack);
            if (gun != null) {
                ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
                GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
                raw = data == null ? null : data.imbuement;
            }
        }
        boolean enable = raw != null && raw.enable != null ? raw.enable : Config.GUN_SPELL_ENABLED.get();
        int count = raw != null && raw.count != null ? raw.count : Config.GUN_SPELL_COUNT.get();
        double cooldown = raw != null && raw.cooldown != null ? raw.cooldown : Config.GUN_SPELL_COOLDOWN.get();
        double manaMultiplier = raw != null && raw.mana_consume_multiplier != null
                ? raw.mana_consume_multiplier : Config.GUN_SPELL_MANA_MULTIPLIER.get();
        double cooldownMultiplier = raw != null && raw.cooldown_multiplier != null
                ? raw.cooldown_multiplier : Config.GUN_SPELL_COOLDOWN_MULTIPLIER.get();
        GunTaczFixesData.ImbuementConfig result = new GunTaczFixesData.ImbuementConfig();
        result.enable = enable;
        result.count = Math.max(1, count);
        result.cooldown = Math.max(0.0, cooldown);
        result.mana_consume_multiplier = Math.max(0.0, manaMultiplier);
        result.cooldown_multiplier = Math.max(0.0, cooldownMultiplier);
        return result;
    }

    /** 枪械 data 中的上肢耐力覆盖配置, 未配置返回 null。 */
    @Nullable
    public static GunTaczFixesData.AimingStaminaConfig resolveAimingStamina(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.aiming_stamina;
    }

    /** 枪械 data 中的耐力倍率配置, 未配置返回 null。 */
    @Nullable
    public static GunTaczFixesData.StaminaConfig resolveStamina(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.stamina;
    }

    /** 枪械 data 中的电量配置, 未配置返回 null。 */
    @Nullable
    public static GunTaczFixesData.ChargeConfig resolveCharge(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.charge;
    }

    /** 枪械 data 中的耐久配置, 未配置返回 null。 */
    @Nullable
    public static GunTaczFixesData.DurabilityConfig resolveDurability(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.durability;
    }

    /** 枪械 data 字段 allow_shooting_underwater; 未配置返回 null(跟随配置文件)。 */
    @Nullable
    public static Boolean resolveAllowShootingUnderwater(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.allow_shooting_underwater;
    }

    /** 枪械 data 字段 blocking; 未配置返回 null(不启用阻挡)。 */
    @Nullable
    public static GunTaczFixesData.BlockingConfig resolveBlocking(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.blocking;
    }

    /** 枪械最终动态光照配置(枪械 data 或全局配置, 再叠加配件增量调整); 全部禁用或命中黑名单时返回 null。 */
    @Nullable
    public static GunTaczFixesData.LightConfig resolveLight(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        ResourceLocation gunId = gun.getGunId(gunStack);
        if (isLightDisabled(gunId, resolveDataId(gunId))) {
            return null;
        }
        return AttachmentTaczFixesManager.applyLight(gunStack, resolveLight(gunId));
    }

    /** 每发开火噪音，包含配件调整。 */
    public static double resolveFireNoise(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return 0;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return 0;
        ResourceLocation gunId = gun.getGunId(gunStack);
        ResourceLocation dataId = resolveDataId(gunId);
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        double base = data != null && data.fire_noise != null ? data.fire_noise : defaultFireNoise(gunId);
        double noise = AttachmentTaczFixesManager.applyFireNoise(gunStack, gun, base);
        return Double.isFinite(noise) ? Math.max(0.0D, noise) : 0.0D;
    }

    /** 枪械 data 中的穿透倍率覆盖类型默认值。 */
    public static double resolveBulletPenetrationMultiplier(@Nullable ResourceLocation gunId) {
        ResourceLocation dataId = resolveDataId(gunId);
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        if (data != null && data.bullet_penetration != null) {
            return Double.isFinite(data.bullet_penetration) ? Math.max(0.0D, data.bullet_penetration) : 0.0D;
        }

        String type = gunId == null ? "other" : TimelessAPI.getCommonGunIndex(gunId)
                .map(index -> index.getType()).orElse("other").toLowerCase(Locale.ROOT);
        double multiplier = Config.BLOCK_PENETRATION_TYPE_MULTIPLIERS
                .getOrDefault(type, Config.BLOCK_PENETRATION_TYPE_MULTIPLIERS.get("other")).get();
        return Double.isFinite(multiplier) ? Math.max(0.0D, multiplier) : 0.0D;
    }

    public static double resolvePierceDamageReduction(@Nullable ResourceLocation gunId) {
        ResourceLocation dataId = resolveDataId(gunId);
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        double value = data != null && data.pierce_damage_reduction != null
                ? data.pierce_damage_reduction : Config.BLOCK_PENETRATION_DAMAGE_REDUCTION.get();
        return Double.isFinite(value) ? Math.max(0.0D, Math.min(1.0D, value)) : 1.0D;
    }

    private static double defaultFireNoise(@Nullable ResourceLocation gunId) {
        String type = gunId == null ? "other" : TimelessAPI.getCommonGunIndex(gunId)
                .map(index -> index.getType()).orElse("other").toLowerCase(Locale.ROOT);
        return Config.FIRE_NOISE_TYPES.getOrDefault(type, Config.FIRE_NOISE_TYPES.get("other")).get();
    }

    /** 按枪械 id 取动态光照配置; 黑名单枪械返回 null, data 中无 light 字段时使用全局配置。 */
    @Nullable
    public static GunTaczFixesData.LightConfig resolveLight(ResourceLocation gunId) {
        ResourceLocation dataId = resolveDataId(gunId);
        if (isLightDisabled(gunId, dataId)) {
            return null;
        }
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        if (data != null && data.light != null) {
            return data.light;
        }
        return globalLight(gunId);
    }

    /** 枪械 data 中的附魔能力值(taczfixes.enchantment_ability), 未配置返回 null。 */
    @Nullable
    public static Integer getEnchantmentAbility(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return null;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.enchantment_ability;
    }

    /** gun_light.blacklist: 枪械 id 或其 data id 命中则禁用该枪所有动态光照。 */
    public static boolean isLightDisabled(@Nullable ResourceLocation gunId, @Nullable ResourceLocation dataId) {
        if (gunId == null) {
            return false;
        }
        java.util.List<? extends String> disabled = Config.GUN_LIGHT_DISABLED_GUNS.get();
        if (disabled.isEmpty()) {
            return false;
        }
        String id = gunId.toString();
        if (disabled.contains(id)) {
            return true;
        }
        return dataId != null && !dataId.equals(gunId) && disabled.contains(dataId.toString());
    }

    /**
     * 全局光照配置: 按枪械类型(gun_light.&lt;type&gt;)取该类型的值, data 中未配置 light 的枪械使用;
     * 某类 time 为 0 时该项为 null, 全部为 0 时整体返回 null。
     */
    @Nullable
    public static GunTaczFixesData.LightConfig globalLight(@Nullable ResourceLocation gunId) {
        Config.GunLightTypeConfig type = gunLightTypeConfig(gunId);
        if (type == null) {
            return null;
        }
        GunTaczFixesData.LightConfig light = new GunTaczFixesData.LightConfig();
        light.fire = globalLightEntry(type.fireTime.get(), type.fireLevelMax.get(), type.fireLevelMin.get());
        light.explosion = globalLightEntry(type.explosionTime.get(), type.explosionLevelMax.get(),
                type.explosionLevelMin.get());
        light.bullet = globalLightEntry(type.bulletTime.get(), type.bulletLevelMax.get(), type.bulletLevelMin.get());
        if (light.fire == null && light.explosion == null && light.bullet == null) {
            return null;
        }
        return light;
    }

    @Nullable
    private static Config.GunLightTypeConfig gunLightTypeConfig(@Nullable ResourceLocation gunId) {
        if (gunId == null) {
            return null;
        }
        try {
            String type = TimelessAPI.getCommonGunIndex(gunId).map(index -> index.getType()).orElse(null);
            return type == null ? null : Config.GUN_LIGHT_TYPE_CONFIGS.get(type.toLowerCase(Locale.ROOT));
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static GunTaczFixesData.LightEntry globalLightEntry(int time, int levelMax, int levelMin) {
        if (time <= 0) {
            return null;
        }
        GunTaczFixesData.LightEntry entry = new GunTaczFixesData.LightEntry();
        entry.time = time;
        entry.level_max = levelMax;
        entry.level_min = levelMin;
        return entry;
    }

    public static GunTaczFixesData.RecoilConfig resolveRecoil(ResourceLocation dataId, FireMode mode) {
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        if (data == null || data.recoil_multiplier == null || data.recoil_multiplier.isEmpty()) {
            return null;
        }
        String key = switch (mode) {
            case AUTO -> "auto";
            case SEMI -> "semi";
            case BURST -> "burst";
            case UNKNOWN -> null;
        };
        return key == null ? null : data.recoil_multiplier.get(key);
    }

    /**
     * 枪械是否允许加速拉栓/加速换弹时同步加速动画播放。
     * 未配置或无数据时默认允许(保持既有行为)。
     */
    public static boolean isAnimationZoomAllowed(@Nullable ItemStack gunStack) {
        if (gunStack == null) return true;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return true;
        ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null || data.allow_animation_zoom == null || data.allow_animation_zoom;
    }

    /** 枪械 data 字段 bullet_in_barrel: 换弹时额外装填 min(x, n) 发。未配置返回 null。 */
    @Nullable
    public static Integer getBulletInBarrel(ItemStack gunStack) {
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return null;
        ResourceLocation dataId = resolveDataId(gun.getGunId(gunStack));
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.bullet_in_barrel;
    }

    /** 枪械 data 中的双持覆盖配置, 未配置返回 null。 */
    @Nullable
    public static GunTaczFixesData.DualWieldConfig resolveDualWield(ResourceLocation gunId) {
        ResourceLocation dataId = resolveDataId(gunId);
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.dual_wield;
    }

    /** dual_wield.reload_animation: 双持换弹是否直接使用枪械自身换弹动画(未配置默认 false)。 */
    public static boolean usesNativeReloadAnimation(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) {
            return false;
        }
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) {
            return false;
        }
        GunTaczFixesData.DualWieldConfig cfg = resolveDualWield(gun.getGunId(gunStack));
        return cfg != null && Boolean.TRUE.equals(cfg.reload_animation);
    }

    /**
     * dual_wield.movement_animation: per-gun dual-wield movement animation preset override.
     * Returns the normalized value "default_1", "default_2" or "custom", or null when the field is
     * absent, invalid, or the stack is not a gun (callers then fall back to the global config).
     */
    @Nullable
    public static String resolveMovementAnimation(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) {
            return null;
        }
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) {
            return null;
        }
        GunTaczFixesData.DualWieldConfig cfg = resolveDualWield(gun.getGunId(gunStack));
        if (cfg == null || cfg.movement_animation == null) {
            return null;
        }
        String normalized = cfg.movement_animation.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "default_1", "default_2", "custom" -> normalized;
            default -> null;
        };
    }

    public static GunTaczFixesData.FireKnockbackConfig resolveFireKnockback(ResourceLocation dataId) {
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.fire_knockback;
    }

    /**
     * 枪械 data 字段 bullet_ricochet: 字段存在则覆盖配置文件(含 enable), 未填写的字段回退配置文件值。
     * data 缺省时完全使用配置文件值。仅以 gunId 为 key, 与禁用名单(disabled_guns)共同生效。
     */
    public static GunTaczFixesData.RicochetConfig resolveRicochet(ResourceLocation gunId) {
        ResourceLocation dataId = resolveDataId(gunId);
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        GunTaczFixesData.RicochetConfig gun = data == null ? null : data.bullet_ricochet;

        GunTaczFixesData.RicochetConfig result = new GunTaczFixesData.RicochetConfig();
        result.enable = gun != null && gun.enable != null ? gun.enable : Config.BULLET_RICOCHET_ENABLE.get();
        result.min_angle = gun != null && gun.min_angle != null ? gun.min_angle : Config.BULLET_RICOCHET_MIN_ANGLE.get();
        result.max_angle = gun != null && gun.max_angle != null ? gun.max_angle : Config.BULLET_RICOCHET_MAX_ANGLE.get();
        result.chance_min = gun != null && gun.chance_min != null ? gun.chance_min : Config.BULLET_RICOCHET_CHANCE_MIN.get();
        result.chance_max = gun != null && gun.chance_max != null ? gun.chance_max : Config.BULLET_RICOCHET_CHANCE_MAX.get();
        result.block_tags = java.util.List.copyOf(gun != null && gun.block_tags != null && !gun.block_tags.isEmpty()
                ? gun.block_tags : Config.BULLET_RICOCHET_BLOCK_TAGS.get());
        result.reflect_angle_ratio_min = gun != null && gun.reflect_angle_ratio_min != null ? gun.reflect_angle_ratio_min
                : Config.BULLET_RICOCHET_REFLECT_ANGLE_RATIO_MIN.get();
        result.reflect_angle_ratio_max = gun != null && gun.reflect_angle_ratio_max != null ? gun.reflect_angle_ratio_max
                : Config.BULLET_RICOCHET_REFLECT_ANGLE_RATIO_MAX.get();
        result.top_bottom_enable = gun != null && gun.top_bottom_enable != null ? gun.top_bottom_enable
                : Config.BULLET_RICOCHET_TOP_BOTTOM_ENABLE.get();
        return result;
    }

    /** 枪械 data 字段 suppression: 逐项覆盖压制效果配置; 未填写时返回 null(使用全局配置)。 */
    public static GunTaczFixesData.SuppressionConfig getSuppressionConfig(ResourceLocation dataId) {
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null ? null : data.suppression;
    }

    /** 枪械 data 字段 jump_inaccuracy: 滞空散布倍率及其涨落速度。
     * 缺失时回退到配置文件默认值(分别默认 1.0 / 0.1)。 */
    public static GunTaczFixesData.JumpInaccuracyConfig getJumpInaccuracyConfig(ResourceLocation dataId) {
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        GunTaczFixesData.JumpInaccuracyConfig cfg = data == null ? null : data.jump_inaccuracy;
        GunTaczFixesData.JumpInaccuracyConfig result = new GunTaczFixesData.JumpInaccuracyConfig();
        result.multiplier = cfg != null && cfg.multiplier != null ? cfg.multiplier
                : Config.JUMP_INACCURACY_DEFAULT_MULTIPLIER.get();
        result.speed = cfg != null && cfg.speed != null ? cfg.speed
                : Config.JUMP_INACCURACY_DEFAULT_SPEED.get();
        return result;
    }

    public static boolean usesConfiguredSpreadRecovery(ResourceLocation dataId) {
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        return data == null || data.inaccuracy_multiplier == null || data.inaccuracy_multiplier.isEmpty();
    }

    private static InaccuracyParams resolveInaccuracyParams(ResourceLocation dataId, InaccuracyType state,
                                                            long ceaseFireDelay) {
        GunTaczFixesData data = dataId == null ? null : getAll().get(dataId);
        if (data == null || data.inaccuracy_multiplier == null || data.inaccuracy_multiplier.isEmpty()) {
            return fromConfig(ceaseFireDelay);
        }
        String key = state == null ? "stand" : state.name().toLowerCase(Locale.ROOT);
        GunTaczFixesData.InaccuracyConfig cfg = data.inaccuracy_multiplier.get(key);
        GunTaczFixesData.InaccuracyConfig stand = data.inaccuracy_multiplier.get("stand");

        boolean cfgEnabled = Config.SPREAD_RAMP_ENABLED.get();
        int maxStack = pick(cfg == null ? null : cfg.max_stack,
                stand == null ? null : stand.max_stack, cfgEnabled ? Config.SPREAD_RAMP_MAX_STACKS.get() : 0);
        long cooldownDelay = pick(cfg == null ? null : cfg.cooldown_delay,
                stand == null ? null : stand.cooldown_delay, Config.SPREAD_RAMP_DECAY_DELAY_MS.get());
        double cooldownSpeed = pick(cfg == null ? null : cfg.cooldown_speed,
                stand == null ? null : stand.cooldown_speed, Config.SPREAD_RAMP_DECAY.get());
        double shotPercent = pick(cfg == null ? null : cfg.shot_percent,
                stand == null ? null : stand.shot_percent, cfgEnabled ? Config.SPREAD_RAMP_INCREMENT.get() : 0.0);
        double shotAddend = pick(cfg == null ? null : cfg.shot_addend,
                stand == null ? null : stand.shot_addend, cfgEnabled ? Config.SPREAD_RAMP_FLAT_INCREMENT.get() : 0.0);
        return new InaccuracyParams(maxStack, cooldownDelay, cooldownSpeed, shotPercent, shotAddend);
    }

    public static InaccuracyParams resolveInaccuracyParams(ResourceLocation dataId, InaccuracyType state, ItemStack gunItem) {
        return resolveInaccuracyParams(dataId, state, gunItem, 0L);
    }

    public static InaccuracyParams resolveInaccuracyParams(ResourceLocation dataId, InaccuracyType state,
                                                           ItemStack gunItem, long ceaseFireDelay) {
        InaccuracyParams base = resolveInaccuracyParams(dataId, state, ceaseFireDelay);
        if (gunItem == null) return base;
        return AttachmentTaczFixesManager.adjustInaccuracy(gunItem, base);
    }

    private static InaccuracyParams fromConfig(long ceaseFireDelay) {
        boolean enabled = Config.SPREAD_RAMP_ENABLED.get();
        return new InaccuracyParams(
                enabled ? Config.SPREAD_RAMP_MAX_STACKS.get() : 0,
                ceaseFireDelay,
                Config.SPREAD_RAMP_DECAY.get(),
                enabled ? Config.SPREAD_RAMP_INCREMENT.get() : 0.0,
                enabled ? Config.SPREAD_RAMP_FLAT_INCREMENT.get() : 0.0);
    }

    private static <T> T pick(T primary, T stand, T def) {
        if (primary != null) return primary;
        if (stand != null) return stand;
        return def;
    }
}
