package com.ssscript.taczfixes.common.data;

import com.ssscript.taczfixes.common.util.TaczItemCompat;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.attachment.Modifier;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.resource.pojo.data.attachment.AttachmentData;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.RecoilMultiplierResolver;
import com.ssscript.taczfixes.common.util.CustomSlotStorage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public class AttachmentTaczFixesManager {
    private static final Map<ResourceLocation, AttachmentTaczFixesData> DATA = new ConcurrentHashMap<>();

    private AttachmentTaczFixesManager() {
    }

    public static void putAll(Map<ResourceLocation, AttachmentTaczFixesData> map) {
        DATA.clear();
        for (Map.Entry<ResourceLocation, AttachmentTaczFixesData> entry : map.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                DATA.put(entry.getKey(), entry.getValue());
            }
        }
    }

    public static void put(ResourceLocation dataId, AttachmentTaczFixesData data) {
        if (dataId != null && data != null) {
            DATA.put(dataId, data);
        }
    }

    public static AttachmentTaczFixesData get(ResourceLocation dataId) {
        return dataId == null ? null : DATA.get(dataId);
    }

    /** 返回瞄具 data 声明的归零距离，过滤非有限值和非正值。 */
    public static double applyLimbFactor(ItemStack gunItem, double baseLimbFactor) {
        List<Modifier> modifiers = collectValues(gunItem, data -> data.limb_factor);
        if (modifiers.isEmpty()) {
            return baseLimbFactor;
        }
        return AttachmentPropertyManager.eval(modifiers, baseLimbFactor);
    }

    public static List<GunTaczFixesData.RecoilConfig> resolveRecoilList(ItemStack gunItem, FireMode mode) {
        String key = switch (mode) {
            case AUTO -> "auto";
            case SEMI -> "semi";
            case BURST -> "burst";
            case UNKNOWN -> null;
        };
        if (key == null) return null;
        List<GunTaczFixesData.RecoilConfig> result = new ArrayList<>();
        for (AttachmentTaczFixesData data : collectData(gunItem)) {
            if (data.recoil_multiplier == null) continue;
            GunTaczFixesData.RecoilConfig config = data.recoil_multiplier.get(key);
            if (config != null && RecoilMultiplierResolver.isActive(config)) {
                result.add(config);
            }
        }
        return result.isEmpty() ? null : result;
    }

    public static float applyFireKnockback(ItemStack gunItem, float force) {
        List<Modifier> modifiers = collectValues(gunItem, data -> data.fire_knockback_power);
        if (modifiers.isEmpty()) {
            return force;
        }
        return (float) AttachmentPropertyManager.eval(modifiers, force);
    }

    static double applyFireNoise(ItemStack gunItem, IGun gun, double base) {
        List<Modifier> modifiers = collectValues(gunItem, data -> data.fire_noise);
        for (String slotId : CustomSlotManager.getSlots(gunItem).keySet()) {
            ItemStack stack = CustomSlotStorage.get(gunItem, slotId);
            IAttachment attachment = IAttachment.getIAttachmentOrNull(stack);
            if (attachment != null) {
                AttachmentTaczFixesData data = resolveData(attachment.getAttachmentId(stack));
                if (data != null && data.fire_noise != null) {
                    modifiers.add(data.fire_noise);
                }
            }
        }
        ResourceLocation installed = gun.getAttachmentId(gunItem, AttachmentType.MUZZLE);
        ResourceLocation muzzle = muzzleId(gunItem, gun);
        AttachmentTaczFixesData data = muzzle == null ? null : resolveData(muzzle);
        Modifier muzzleNoise = data == null ? null : data.fire_noise;
        if (muzzleNoise != null && !muzzle.equals(installed)) {
            modifiers.add(muzzleNoise);
        }
        double noise = modifiers.isEmpty() ? base : AttachmentPropertyManager.eval(modifiers, base);
        return muzzleNoise == null && isSuppressor(gunItem, gun, muzzle)
                ? noise * Config.FIRE_NOISE_SUPPRESSOR_MULTIPLIER.get() : noise;
    }

    public static double applyBulletPenetration(ItemStack gunItem, double base) {
        if (gunItem == null || gunItem.isEmpty()) {
            return base;
        }

        List<Modifier> modifiers = collectValues(gunItem, data -> data.bullet_penetration);
        for (String slotId : CustomSlotManager.getSlots(gunItem).keySet()) {
            ItemStack stack = CustomSlotStorage.get(gunItem, slotId);
            IAttachment attachment = IAttachment.getIAttachmentOrNull(stack);
            if (attachment == null) continue;
            AttachmentTaczFixesData data = resolveData(attachment.getAttachmentId(stack));
            if (data != null && data.bullet_penetration != null) {
                modifiers.add(data.bullet_penetration);
            }
        }

        IGun gun = IGun.getIGunOrNull(gunItem);
        if (gun != null) {
            ResourceLocation installed = gun.getAttachmentId(gunItem, AttachmentType.MUZZLE);
            ResourceLocation muzzle = muzzleId(gunItem, gun);
            AttachmentTaczFixesData data = muzzle == null ? null : resolveData(muzzle);
            Modifier muzzlePenetration = data == null ? null : data.bullet_penetration;
            if (muzzlePenetration != null && !muzzle.equals(installed)) {
                modifiers.add(muzzlePenetration);
            }
        }

        double value = modifiers.isEmpty() ? base : AttachmentPropertyManager.eval(modifiers, base);
        return Double.isFinite(value) ? Math.max(0.0D, value) : Math.max(0.0D, base);
    }

    public static double applyPierceDamageReduction(ItemStack gunItem, double base) {
        if (gunItem == null || gunItem.isEmpty()) {
            return base;
        }
        List<Modifier> modifiers = collectValues(gunItem, data -> data.pierce_damage_reduction);
        for (String slotId : CustomSlotManager.getSlots(gunItem).keySet()) {
            ItemStack stack = CustomSlotStorage.get(gunItem, slotId);
            IAttachment attachment = IAttachment.getIAttachmentOrNull(stack);
            if (attachment == null) continue;
            AttachmentTaczFixesData data = resolveData(attachment.getAttachmentId(stack));
            if (data != null && data.pierce_damage_reduction != null) {
                modifiers.add(data.pierce_damage_reduction);
            }
        }

        IGun gun = IGun.getIGunOrNull(gunItem);
        if (gun != null) {
            ResourceLocation installed = gun.getAttachmentId(gunItem, AttachmentType.MUZZLE);
            ResourceLocation muzzle = muzzleId(gunItem, gun);
            AttachmentTaczFixesData data = muzzle == null ? null : resolveData(muzzle);
            Modifier muzzleReduction = data == null ? null : data.pierce_damage_reduction;
            if (muzzleReduction != null && !muzzle.equals(installed)) {
                modifiers.add(muzzleReduction);
            }
        }

        double value = modifiers.isEmpty() ? base : AttachmentPropertyManager.eval(modifiers, base);
        return Double.isFinite(value) ? Math.max(0.0D, Math.min(1.0D, value))
                : Math.max(0.0D, Math.min(1.0D, base));
    }

    public static float applyFriction(ItemStack gunItem, float base) {
        return applyModifier(gunItem, base, data -> data.friction);
    }

    public static double applyWindSensitivity(ItemStack stack, ResourceLocation gunId) {
        if (gunId == null) return 1.0;
        double base = TaczFixesDataManager.windSensitivity(TaczFixesDataManager.get(TaczFixesDataManager.resolveDataId(gunId)));
        return applyWindSensitivity(stack, base, CustomSlotManager.getEntries(stack),
                AttachmentTaczFixesManager::resolveData, AttachmentTaczFixesManager::get);
    }

    public static double applyWindSensitivity(ItemStack stack, double base,
                                              Map<String, CustomSlotManager.SlotEntry> slots,
                                              Function<ResourceLocation, AttachmentTaczFixesData> attachments,
                                              Function<ResourceLocation, AttachmentTaczFixesData> adapterData) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return base;
        List<Modifier> modifiers = new ArrayList<>();
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) continue;
            ResourceLocation id = gun.getAttachmentId(stack, type);
            if (id == null || DefaultAssets.isEmptyAttachmentId(id)) id = gun.getBuiltInAttachmentId(stack, type);
            if (id != null && !DefaultAssets.isEmptyAttachmentId(id)) addWindModifier(modifiers, attachments.apply(id));
            ResourceLocation adapter = com.tacz.guns.util.SlotAdapterHelper.getSlotAdapter(stack, type);
            addWindModifier(modifiers, adapterData.apply(adapterDataId(adapter)));
        }
        for (var entry : slots.entrySet()) {
            String slot = entry.getKey();
            ItemStack item = CustomSlotStorage.getEffective(stack, slot, entry.getValue().def());
            IAttachment attachment = IAttachment.getIAttachmentOrNull(item);
            if (attachment != null) {
                ResourceLocation id = attachment.getAttachmentId(item);
                if (id != null) addWindModifier(modifiers, attachments.apply(id));
            }
            ResourceLocation adapter = CustomSlotStorage.getAdapter(stack, slot);
            addWindModifier(modifiers, adapterData.apply(adapterDataId(adapter)));
        }
        double value = modifiers.isEmpty() ? base : AttachmentPropertyManager.eval(modifiers, base);
        return Math.min(100.0, Double.isFinite(value) ? Math.max(0.0, value) : base);
    }

    private static void addWindModifier(List<Modifier> result, @Nullable AttachmentTaczFixesData data) {
        if (data != null && data.wind_sensitivity != null) result.add(data.wind_sensitivity);
    }

    public static int getRefitPointConsume(ItemStack attachmentStack) {
        if (attachmentStack == null || attachmentStack.isEmpty()) return 0;
        IAttachment attachment = IAttachment.getIAttachmentOrNull(attachmentStack);
        if (attachment == null) return 0;
        ResourceLocation id = attachment.getAttachmentId(attachmentStack);
        AttachmentTaczFixesData data = resolveData(id);
        return data == null || data.refit_point_consume == null
                ? Config.REFIT_POINT_DEFAULT_CONSUME.get()
                : data.refit_point_consume;
    }

    public static int getRefitPointUsed(ItemStack gunItem) {
        int used = 0;
        IGun gun = IGun.getIGunOrNull(gunItem);
        if (gun == null) return 0;
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) continue;
            ItemStack stack = TaczItemCompat.getAttachment(gun, gunItem, type);
            if (stack.isEmpty()) continue;
            used += getRefitPointConsume(stack);
        }
        ResourceLocation gunId = gun.getGunId(gunItem);
        for (String slotId : CustomSlotManager.getSlots(gunItem).keySet()) {
            used += getRefitPointConsume(CustomSlotStorage.get(gunItem, slotId));
        }
        return used;
    }

    public static float applyGravity(ItemStack gunItem, float base) {
        return applyModifier(gunItem, base, data -> data.gravity);
    }

    public static float applyBulletLife(ItemStack gunItem, float base) {
        return applyModifier(gunItem, base, data -> data.bullet_life);
    }

    /** 拉栓时间总倍率(所有已安装配件的 manual_action_time 修饰符对基准值 1 求值)。≤0 表示时长被减为 0 或以下(直接完成)。 */
    public static double getManualActionTimeFactor(ItemStack gunItem) {
        return getTimeFactor(gunItem, data -> data.manual_action_time);
    }

    /** 换弹时间总倍率(所有已安装配件的 reload_time 修饰符对基准值 1 求值)。≤0 表示时长被减为 0 或以下(直接完成)。 */
    public static double getReloadTimeFactor(ItemStack gunItem) {
        return getTimeFactor(gunItem, data -> data.reload_time);
    }

    /** 跑射延迟(冲刺开火冷却)总倍率(所有已安装配件的 sprint_time 修饰符对基准值 1 求值)。 */
    public static double getSprintTimeFactor(ItemStack gunItem) {
        return getTimeFactor(gunItem, data -> data.sprint_time);
    }

    /** 跑射延迟最终值 = 基准值 × 总倍率。 */
    public static float applySprintTime(ItemStack gunItem, float base) {
        double factor = getSprintTimeFactor(gunItem);
        if (factor == 1.0d) {
            return base;
        }
        return (float) Math.max(0.0d, base * factor);
    }

    /**
     * 弹匣容量修饰符: 在扩容弹匣(extended mag)计算结果之后生效。
     * y = (x + Σaddend) × (1 + Σpercent) × Πmultiplier, 结果至少为 1。
     */
    public static double applyAmmoAmount(ItemStack gunItem, int base) {
        List<Modifier> modifiers = collectValues(gunItem, data -> data.ammo_amount);
        if (modifiers.isEmpty()) {
            return base;
        }
        double value = AttachmentPropertyManager.eval(modifiers, base);
        return Math.max(1.0d, value);
    }

    /**
     * 开火模式解锁/禁用: fire_mode_enable 解锁(原生集合没有的模式追加到末尾),
     * fire_mode_disable 禁用(从集合中移除); 同时出现在两者中时以禁用优先。
     * 无任何调整时返回原集合引用(null 语义由调用方以 == 判断)。
     */
    @Nullable
    public static List<FireMode> adjustFireModeSet(ItemStack gunItem, List<FireMode> original) {
        Set<FireMode> enabled = collectFireModes(gunItem, data -> data.fire_mode_enable);
        Set<FireMode> disabled = collectFireModes(gunItem, data -> data.fire_mode_disable);
        if (enabled.isEmpty() && disabled.isEmpty()) {
            return null;
        }
        LinkedHashSet<FireMode> result = new LinkedHashSet<>();
        for (FireMode mode : original) {
            if (mode != null && mode != FireMode.UNKNOWN && !disabled.contains(mode)) {
                result.add(mode);
            }
        }
        for (FireMode mode : enabled) {
            if (!disabled.contains(mode)) {
                result.add(mode);
            }
        }
        if (result.isEmpty()) {
            return null;
        }
        return new ArrayList<>(result);
    }

    private static Set<FireMode> collectFireModes(ItemStack gunItem,
                                                  Function<AttachmentTaczFixesData, List<String>> getter) {
        Set<FireMode> modes = EnumSet.noneOf(FireMode.class);
        for (List<String> names : collectValues(gunItem, getter)) {
            if (names == null) continue;
            for (String name : names) {
                FireMode mode = parseFireMode(name);
                if (mode != null) {
                    modes.add(mode);
                }
            }
        }
        return modes;
    }

    @Nullable
    private static FireMode parseFireMode(@Nullable String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        try {
            FireMode mode = FireMode.valueOf(name.trim().toUpperCase(Locale.ROOT));
            return mode == FireMode.UNKNOWN ? null : mode;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static double getTimeFactor(ItemStack gunItem,
                                        Function<AttachmentTaczFixesData, Modifier> getter) {
        List<Modifier> modifiers = collectValues(gunItem, getter);
        if (modifiers.isEmpty()) {
            return 1.0;
        }
        return AttachmentPropertyManager.eval(modifiers, 1.0);
    }

    private static float applyModifier(ItemStack gunItem, float base,
                                       Function<AttachmentTaczFixesData, Modifier> getter) {
        List<Modifier> modifiers = collectValues(gunItem, getter);
        if (modifiers.isEmpty()) {
            return base;
        }
        return (float) AttachmentPropertyManager.eval(modifiers, base);
    }

    /** 滞空散布配置调整: 用已安装配件的 jump_inaccuracy 修饰符重写 multiplier 与 speed。无调整时返回原配置。 */
    @Nullable
    public static GunTaczFixesData.JumpInaccuracyConfig adjustJumpInaccuracy(ItemStack gunItem,
                                                                             @Nullable GunTaczFixesData.JumpInaccuracyConfig base) {
        if (gunItem == null) return base;
        List<AttachmentTaczFixesData.JumpInaccuracyAdjust> adjustments =
                collectValues(gunItem, data -> data.jump_inaccuracy);
        if (adjustments.isEmpty()) return base;
        List<Modifier> multiplierMods = new ArrayList<>();
        List<Modifier> speedMods = new ArrayList<>();
        for (AttachmentTaczFixesData.JumpInaccuracyAdjust adj : adjustments) {
            if (adj.multiplier != null) multiplierMods.add(adj.multiplier);
            if (adj.speed != null) speedMods.add(adj.speed);
        }
        if (multiplierMods.isEmpty() && speedMods.isEmpty()) return base;
        GunTaczFixesData.JumpInaccuracyConfig result = new GunTaczFixesData.JumpInaccuracyConfig();
        double baseMultiplier = base == null || base.multiplier == null ? 1.0 : base.multiplier;
        double baseSpeed = base == null || base.speed == null ? 1.0 : base.speed;
        result.multiplier = multiplierMods.isEmpty() ? (base == null ? null : base.multiplier)
                : AttachmentPropertyManager.eval(multiplierMods, baseMultiplier);
        result.speed = speedMods.isEmpty() ? (base == null ? null : base.speed)
                : AttachmentPropertyManager.eval(speedMods, baseSpeed);
        return result;
    }

    public static InaccuracyParams adjustInaccuracy(ItemStack gunItem, InaccuracyParams base) {
        if (gunItem == null || base == null) return base;
        List<AttachmentTaczFixesData.InaccuracyAdjust> adjustments =
                collectValues(gunItem, data -> data.inaccuracy_multiplier);
        if (adjustments.isEmpty()) {
            return base;
        }
        List<Modifier> maxStackMods = new ArrayList<>();
        List<Modifier> perShotMods = new ArrayList<>();
        List<Modifier> speedMods = new ArrayList<>();
        List<Modifier> delayMods = new ArrayList<>();
        for (AttachmentTaczFixesData.InaccuracyAdjust adj : adjustments) {
            if (adj.max_stack != null) maxStackMods.add(adj.max_stack);
            if (adj.per_shot != null) perShotMods.add(adj.per_shot);
            if (adj.cooldown_speed != null) speedMods.add(adj.cooldown_speed);
            if (adj.cooldown_delay != null) delayMods.add(adj.cooldown_delay);
        }
        double maxStack = maxStackMods.isEmpty() ? base.maxStack
                : AttachmentPropertyManager.eval(maxStackMods, base.maxStack);
        double delay = delayMods.isEmpty() ? base.cooldownDelay
                : AttachmentPropertyManager.eval(delayMods, base.cooldownDelay);
        double speed = speedMods.isEmpty() ? base.cooldownSpeed
                : AttachmentPropertyManager.eval(speedMods, base.cooldownSpeed);
        double shotPercent = perShotMods.isEmpty() ? base.shotPercent
                : AttachmentPropertyManager.eval(perShotMods, base.shotPercent);
        double shotAddend = perShotMods.isEmpty() ? base.shotAddend
                : AttachmentPropertyManager.eval(perShotMods, base.shotAddend);
        return new InaccuracyParams(
                Math.max(0, (int) Math.round(maxStack)),
                Math.max(0, (long) Math.round(delay)),
                Math.max(0.0, speed),
                Math.max(0.0, shotPercent),
                shotAddend);
    }

    /** 上肢耐力最终数值: 枪械 data 覆盖或配置文件默认值, 再叠加所有已安装配件的修饰符。 */
    public static GunTaczFixesData.AimingStaminaConfig resolveAimingStamina(ItemStack gunItem) {
        GunTaczFixesData.AimingStaminaConfig gunCfg = TaczFixesDataManager.resolveAimingStamina(gunItem);
        double consumption = gunCfg != null && gunCfg.consumption_multiplier != null
                ? gunCfg.consumption_multiplier : 1.0;
        double recovery = gunCfg != null && gunCfg.recovery_multiplier != null
                ? gunCfg.recovery_multiplier : 1.0;
        double recoveryDelay = gunCfg != null && gunCfg.recovery_delay != null
                ? gunCfg.recovery_delay : Config.AIMING_STAMINA_RECOVERY_DELAY_MS.get();
        double minToAim = gunCfg != null && gunCfg.min_stamina_to_aim != null
                ? gunCfg.min_stamina_to_aim : Config.AIMING_STAMINA_MIN_TO_AIM.get();
        double holdBreath = gunCfg != null && gunCfg.hold_breath_consumption_multiplier != null
                ? gunCfg.hold_breath_consumption_multiplier : Config.AIMING_STAMINA_HOLD_BREATH_MULTIPLIER.get();
        double weight = gunCfg != null && gunCfg.weight_consumption != null
                ? gunCfg.weight_consumption : Config.AIMING_STAMINA_WEIGHT_PER_KG.get();
        double swayAmplitude = gunCfg != null && gunCfg.sway_amplitude != null
                ? gunCfg.sway_amplitude : Config.AIMING_STAMINA_SWAY_AMPLITUDE.get();
        double swaySpeed = gunCfg != null && gunCfg.sway_speed != null
                ? gunCfg.sway_speed : Config.AIMING_STAMINA_SWAY_SPEED.get();
        double swayLow = gunCfg != null && gunCfg.sway_low_stamina_multiplier != null
                ? gunCfg.sway_low_stamina_multiplier : Config.AIMING_STAMINA_SWAY_LOW_MULTIPLIER.get();
        double swayCalm = gunCfg != null && gunCfg.sway_hold_breath_calm != null
                ? gunCfg.sway_hold_breath_calm : Config.AIMING_STAMINA_SWAY_CALM_MS.get();
        double swayHoldLow = gunCfg != null && gunCfg.sway_hold_breath_low_multiplier != null
                ? gunCfg.sway_hold_breath_low_multiplier
                : Config.AIMING_STAMINA_SWAY_HOLD_BREATH_LOW_MULTIPLIER.get();
        double swaySneak = gunCfg != null && gunCfg.sway_sneak_multiplier != null
                ? gunCfg.sway_sneak_multiplier : Config.AIMING_STAMINA_SWAY_SNEAK_MULTIPLIER.get();
        double swayCrawl = gunCfg != null && gunCfg.sway_crawl_multiplier != null
                ? gunCfg.sway_crawl_multiplier : Config.AIMING_STAMINA_SWAY_CRAWL_MULTIPLIER.get();
        double meleeCost = gunCfg != null && gunCfg.melee_cost != null
                ? gunCfg.melee_cost : Config.AIMING_STAMINA_MELEE_COST.get();

        List<AttachmentTaczFixesData> installed = collectData(gunItem);
        consumption = applyAimingModifier(installed, consumption,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.consumption_multiplier);
        recovery = applyAimingModifier(installed, recovery,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.recovery_multiplier);
        recoveryDelay = applyAimingModifier(installed, recoveryDelay,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.recovery_delay);
        minToAim = applyAimingModifier(installed, minToAim,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.min_stamina_to_aim);
        holdBreath = applyAimingModifier(installed, holdBreath,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.hold_breath_consumption_multiplier);
        weight = applyAimingModifier(installed, weight,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.weight_consumption);
        swayAmplitude = applyAimingModifier(installed, swayAmplitude,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.sway_amplitude);
        swaySpeed = applyAimingModifier(installed, swaySpeed,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.sway_speed);
        swayLow = applyAimingModifier(installed, swayLow,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.sway_low_stamina_multiplier);
        swayCalm = applyAimingModifier(installed, swayCalm,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.sway_hold_breath_calm);
        swayHoldLow = applyAimingModifier(installed, swayHoldLow,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.sway_hold_breath_low_multiplier);
        swaySneak = applyAimingModifier(installed, swaySneak,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.sway_sneak_multiplier);
        swayCrawl = applyAimingModifier(installed, swayCrawl,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.sway_crawl_multiplier);
        meleeCost = applyAimingModifier(installed, meleeCost,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.melee_cost);

        GunTaczFixesData.AimingStaminaConfig result = new GunTaczFixesData.AimingStaminaConfig();
        result.consumption_multiplier = Math.max(0.0, consumption);
        result.recovery_multiplier = Math.max(0.0, recovery);
        result.recovery_delay = (int) Math.max(0, Math.round(recoveryDelay));
        result.min_stamina_to_aim = Math.max(0.0, minToAim);
        result.hold_breath_consumption_multiplier = Math.max(0.0, holdBreath);
        result.weight_consumption = Math.max(0.0, weight);
        result.sway_amplitude = Math.max(0.0, swayAmplitude);
        result.sway_speed = Math.max(0.0, swaySpeed);
        result.sway_low_stamina_multiplier = Math.max(1.0, swayLow);
        result.sway_hold_breath_low_multiplier = Math.max(1.0, swayHoldLow);
        result.sway_sneak_multiplier = Math.max(0.0, swaySneak);
        result.sway_crawl_multiplier = Math.max(0.0, swayCrawl);
        result.melee_cost = Math.max(0.0, meleeCost);
        result.shoot_cost = shootCost(gunCfg, installed);
        result.sway_hold_breath_calm = (int) Math.max(0, Math.round(swayCalm));
        return result;
    }

    /** 耐力最终倍率: 枪械 data 覆盖或 1.0, 再叠加所有已安装配件的修饰符。 */
    public static GunTaczFixesData.StaminaConfig resolveStamina(ItemStack gunItem) {
        GunTaczFixesData.StaminaConfig gunCfg = TaczFixesDataManager.resolveStamina(gunItem);
        double consumption = gunCfg != null && gunCfg.consumption_multiplier != null
                ? gunCfg.consumption_multiplier : 1.0;
        double recovery = gunCfg != null && gunCfg.recovery_multiplier != null
                ? gunCfg.recovery_multiplier : 1.0;
        List<AttachmentTaczFixesData> installed = collectData(gunItem);
        consumption = applyAimingModifier(installed, consumption,
                data -> data.stamina == null ? null : data.stamina.consumption_multiplier);
        recovery = applyAimingModifier(installed, recovery,
                data -> data.stamina == null ? null : data.stamina.recovery_multiplier);
        GunTaczFixesData.StaminaConfig result = new GunTaczFixesData.StaminaConfig();
        result.consumption_multiplier = Math.max(0.0, consumption);
        result.recovery_multiplier = Math.max(0.0, recovery);
        return result;
    }

    public static float resolveShootCost(ItemStack gunItem) {
        if (!Config.AIMING_STAMINA_ENABLED.get()) return 0.0F;
        return (float) shootCost(TaczFixesDataManager.resolveAimingStamina(gunItem), collectData(gunItem));
    }

    private static double shootCost(GunTaczFixesData.AimingStaminaConfig config,
                                    List<AttachmentTaczFixesData> installed) {
        double base = config != null && config.shoot_cost != null
                ? config.shoot_cost : Config.AIMING_STAMINA_SHOOT_COST.get();
        return Math.max(0.0, applyAimingModifier(installed, base,
                data -> data.aiming_stamina == null ? null : data.aiming_stamina.shoot_cost));
    }

    private static double applyAimingModifier(List<AttachmentTaczFixesData> installed, double base,
                                              Function<AttachmentTaczFixesData, Modifier> getter) {
        List<Modifier> modifiers = null;
        for (AttachmentTaczFixesData data : installed) {
            Modifier modifier = getter.apply(data);
            if (modifier == null) continue;
            if (modifiers == null) modifiers = new ArrayList<>();
            modifiers.add(modifier);
        }
        return modifiers == null ? base : AttachmentPropertyManager.eval(modifiers, base);
    }

    /**
     * 配件对动态光照的增量调整: 所有已安装配件的 light.time / level_max / level_min 累加后叠加在 base 上,
     * 时间结果 ≤ 0 表示该类型不发光, 等级钳制到 0-15。无配件调整时原样返回 base。
     */
    @Nullable
    public static GunTaczFixesData.LightConfig applyLight(@Nullable ItemStack gunItem,
                                                          @Nullable GunTaczFixesData.LightConfig base) {
        if (gunItem == null || gunItem.isEmpty()) {
            return base;
        }
        int fireTime = 0;
        int fireMax = 0;
        int fireMin = 0;
        int explosionTime = 0;
        int explosionMax = 0;
        int explosionMin = 0;
        int bulletTime = 0;
        int bulletMax = 0;
        int bulletMin = 0;
        boolean hasFire = false;
        boolean hasExplosion = false;
        boolean hasBullet = false;
        for (AttachmentTaczFixesData data : collectData(gunItem)) {
            AttachmentTaczFixesData.LightAdjust adjust = data.light;
            if (adjust == null) {
                continue;
            }
            if (adjust.fire != null) {
                fireTime += valueOrZero(adjust.fire.time);
                fireMax += valueOrZero(adjust.fire.level_max);
                fireMin += valueOrZero(adjust.fire.level_min);
                hasFire = true;
            }
            if (adjust.explosion != null) {
                explosionTime += valueOrZero(adjust.explosion.time);
                explosionMax += valueOrZero(adjust.explosion.level_max);
                explosionMin += valueOrZero(adjust.explosion.level_min);
                hasExplosion = true;
            }
            if (adjust.bullet != null) {
                bulletTime += valueOrZero(adjust.bullet.time);
                bulletMax += valueOrZero(adjust.bullet.level_max);
                bulletMin += valueOrZero(adjust.bullet.level_min);
                hasBullet = true;
            }
        }
        if (suppressorWithoutLightAdjust(gunItem)) {
            fireTime += Config.GUN_LIGHT_MUZZLE_ADJUST.fireTime.get();
            fireMax += Config.GUN_LIGHT_MUZZLE_ADJUST.fireLevelMax.get();
            fireMin += Config.GUN_LIGHT_MUZZLE_ADJUST.fireLevelMin.get();
            explosionTime += Config.GUN_LIGHT_MUZZLE_ADJUST.explosionTime.get();
            explosionMax += Config.GUN_LIGHT_MUZZLE_ADJUST.explosionLevelMax.get();
            explosionMin += Config.GUN_LIGHT_MUZZLE_ADJUST.explosionLevelMin.get();
            bulletTime += Config.GUN_LIGHT_MUZZLE_ADJUST.bulletTime.get();
            bulletMax += Config.GUN_LIGHT_MUZZLE_ADJUST.bulletLevelMax.get();
            bulletMin += Config.GUN_LIGHT_MUZZLE_ADJUST.bulletLevelMin.get();
            hasFire = true;
            hasExplosion = true;
            hasBullet = true;
        }
        if (!hasFire && !hasExplosion && !hasBullet) {
            if (base == null) return null;
            GunTaczFixesData.LightConfig scaledBase = new GunTaczFixesData.LightConfig();
            scaledBase.fire = scaleFireLight(base.fire, muzzleFlashHiderScale(gunItem));
            scaledBase.explosion = base.explosion;
            scaledBase.bullet = base.bullet;
            return scaledBase.fire == null && scaledBase.explosion == null && scaledBase.bullet == null
                    ? null : scaledBase;
        }
        GunTaczFixesData.LightConfig result = new GunTaczFixesData.LightConfig();
        result.fire = hasFire ? adjustedLightEntry(base == null ? null : base.fire, fireTime, fireMax, fireMin)
                : (base == null ? null : base.fire);
        result.explosion = hasExplosion
                ? adjustedLightEntry(base == null ? null : base.explosion, explosionTime, explosionMax, explosionMin)
                : (base == null ? null : base.explosion);
        result.bullet = hasBullet ? adjustedLightEntry(base == null ? null : base.bullet, bulletTime, bulletMax, bulletMin)
                : (base == null ? null : base.bullet);
        result.fire = scaleFireLight(result.fire, muzzleFlashHiderScale(gunItem));
        if (result.fire == null && result.explosion == null && result.bullet == null) {
            return null;
        }
        return result;
    }

    private static boolean suppressorWithoutLightAdjust(ItemStack gunItem) {
        IGun gun = IGun.getIGunOrNull(gunItem);
        if (gun == null) {
            return false;
        }
        ResourceLocation id = muzzleId(gunItem, gun);
        if (!isSuppressor(gunItem, gun, id)) {
            return false;
        }
        AttachmentTaczFixesData data = resolveData(id);
        return (data == null || data.light == null) && isSuppressor(gunItem, gun, id);
    }

    public static ResourceLocation muzzleId(ItemStack stack, IGun gun) {
        ResourceLocation id = gun.getAttachmentId(stack, AttachmentType.MUZZLE);
        if (id == null || DefaultAssets.isEmptyAttachmentId(id)) {
            id = gun.getBuiltInAttachmentId(stack, AttachmentType.MUZZLE);
        }
        return id == null || DefaultAssets.isEmptyAttachmentId(id) ? null : id;
    }

    private static boolean isSuppressor(ItemStack stack, IGun gun, @Nullable ResourceLocation id) {
        AttachmentData attachment = muzzleData(stack, gun, id);
        if (attachment == null) return false;
        var silence = attachment.getModifier().get(com.tacz.guns.resource.modifier.custom.SilenceModifier.ID);
        return (attachment.hasFlashHider() && attachment.getFlashHider() < 1.0F)
                || silence != null && silence.getValue() instanceof it.unimi.dsi.fastutil.Pair<?, ?> pair
                && Boolean.TRUE.equals(pair.right());
    }

    private static float muzzleFlashHiderScale(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return 1.0F;
        AttachmentData data = muzzleData(stack, gun, muzzleId(stack, gun));
        return data != null && data.hasFlashHider() ? data.getFlashHider() : 1.0F;
    }

    @Nullable
    private static AttachmentData muzzleData(ItemStack stack, IGun gun, @Nullable ResourceLocation id) {
        if (id == null) return null;
        return TimelessAPI.getCommonGunIndex(gun.getGunId(stack))
                .map(index -> index.getGunData().getExclusiveAttachments().get(id))
                .orElseGet(() -> TimelessAPI.getCommonAttachmentIndex(id).map(index -> index.getData()).orElse(null));
    }

    @Nullable
    private static GunTaczFixesData.LightEntry scaleFireLight(@Nullable GunTaczFixesData.LightEntry base, float scale) {
        if (base == null || !Float.isFinite(scale) || scale >= 1.0F) return base;
        int levelMax = Math.max(0, Math.round((base.level_max == null ? 15 : base.level_max) * Math.max(0.0F, scale)));
        int levelMin = Math.max(0, Math.round((base.level_min == null ? 0 : base.level_min) * Math.max(0.0F, scale)));
        GunTaczFixesData.LightEntry result = new GunTaczFixesData.LightEntry();
        result.time = base.time;
        result.level_max = levelMax;
        result.level_min = Math.min(levelMax, levelMin);
        result.color = base.color;
        return result;
    }

    private static int valueOrZero(@Nullable Integer value) {
        return value == null ? 0 : value;
    }

    @Nullable
    private static GunTaczFixesData.LightEntry adjustedLightEntry(@Nullable GunTaczFixesData.LightEntry base,
                                                                  int addTime, int addLevelMax, int addLevelMin) {
        int time = (base == null || base.time == null ? 0 : base.time) + addTime;
        if (time <= 0) {
            return null;
        }
        int levelMax = Math.max(0, Math.min(15,
                (base == null || base.level_max == null ? 15 : base.level_max) + addLevelMax));
        int levelMin = Math.max(0, Math.min(15,
                (base == null || base.level_min == null ? 0 : base.level_min) + addLevelMin));
        if (levelMax < levelMin) {
            levelMax = levelMin;
        }
        GunTaczFixesData.LightEntry entry = new GunTaczFixesData.LightEntry();
        entry.time = time;
        entry.level_max = levelMax;
        entry.level_min = levelMin;
        // 颜色只能来自枪械；配件产生的新光照仍使用原版光照。
        entry.color = base == null ? null : base.color;
        return entry;
    }

    private static <T> List<T> collectValues(ItemStack gunItem, Function<AttachmentTaczFixesData, T> getter) {
        List<T> result = new ArrayList<>();
        for (AttachmentTaczFixesData data : collectData(gunItem)) {
            T value = getter.apply(data);
            if (value != null) {
                result.add(value);
            }
        }
        return result;
    }

    private static List<AttachmentTaczFixesData> collectData(ItemStack gunItem) {
        return collectData(gunItem, AttachmentTaczFixesManager::resolveData, AttachmentTaczFixesManager::get);
    }

    private static List<AttachmentTaczFixesData> collectData(ItemStack gunItem,
                                                            Function<ResourceLocation, AttachmentTaczFixesData> attachments,
                                                            Function<ResourceLocation, AttachmentTaczFixesData> adapters) {
        List<AttachmentTaczFixesData> result = new ArrayList<>();
        if (gunItem == null) return result;
        IGun gun = IGun.getIGunOrNull(gunItem);
        if (gun == null) return result;
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) continue;
            ResourceLocation id = gun.getAttachmentId(gunItem, type);
            if (DefaultAssets.isEmptyAttachmentId(id)) continue;
            AttachmentTaczFixesData data = attachments.apply(id);
            if (data != null) {
                result.add(data);
            }
        }
        collectAdapterData(gunItem, result, adapters);
        return result;
    }

    /** 把已安装槽位适配器(标准槽 + 自定义槽)的 data 也纳入, 使其像配件一样提供加成。 */
    private static void collectAdapterData(ItemStack gunItem, List<AttachmentTaczFixesData> result,
                                           Function<ResourceLocation, AttachmentTaczFixesData> adapters) {
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) continue;
            addAdapterData(com.tacz.guns.util.SlotAdapterHelper.getSlotAdapter(gunItem, type), result, adapters);
        }
        for (String slotId : CustomSlotManager.getSlots(gunItem).keySet()) {
            addAdapterData(CustomSlotStorage.getAdapter(gunItem, slotId), result, adapters);
        }
    }

    private static void addAdapterData(@Nullable ResourceLocation adapterId, List<AttachmentTaczFixesData> result,
                                       Function<ResourceLocation, AttachmentTaczFixesData> adapters) {
        AttachmentTaczFixesData data = adapters.apply(adapterDataId(adapterId));
        if (data != null) {
            result.add(data);
        }
    }

    @Nullable
    private static ResourceLocation adapterDataId(@Nullable ResourceLocation adapterId) {
        return adapterId == null ? null : TimelessAPI.getCommonSlotAdapterIndex(adapterId)
                .map(index -> index.getPojo().getData()).orElse(null);
    }

    public static FlightProperties flightProperties(ItemStack stack, float gravity, float friction, float lifeSeconds,
                                                     Function<ResourceLocation, AttachmentTaczFixesData> attachments,
                                                     Function<ResourceLocation, AttachmentTaczFixesData> adapters) {
        var data = collectData(stack, attachments, adapters);
        float effectiveGravity = flightProperty(data, gravity, value -> value.gravity);
        float effectiveFriction = flightProperty(data, friction, value -> value.friction);
        float effectiveLife = flightProperty(data, lifeSeconds, value -> value.bullet_life);
        return new FlightProperties(effectiveGravity, effectiveFriction, (int) (effectiveLife * 20.0F));
    }

    private static float flightProperty(List<AttachmentTaczFixesData> data, float base,
                                        Function<AttachmentTaczFixesData, Modifier> field) {
        List<Modifier> modifiers = new ArrayList<>();
        for (var entry : data) {
            Modifier modifier = field.apply(entry);
            if (modifier != null) modifiers.add(modifier);
        }
        return modifiers.isEmpty() ? base : (float) AttachmentPropertyManager.eval(modifiers, base);
    }

    public record FlightProperties(float gravity, float friction, int life) {
    }

    public static AttachmentTaczFixesData resolveData(ResourceLocation attachmentId) {
        AttachmentTaczFixesData data = get(attachmentId);
        if (data != null) return data;
        ResourceLocation dataId = TimelessAPI.getCommonAttachmentIndex(attachmentId)
                .map(index -> index.getPojo().getData())
                .orElse(attachmentId);
        return get(dataId);
    }

    /** 配件 data 中的 attachment_slots 配置; 无配置返回 null。 */
    public static AttachmentSlotsConfig getSlotsConfig(ItemStack attachmentStack) {
        if (attachmentStack == null || attachmentStack.isEmpty()) return null;
        IAttachment attachment = IAttachment.getIAttachmentOrNull(attachmentStack);
        if (attachment == null) return null;
        AttachmentTaczFixesData data = resolveData(attachment.getAttachmentId(attachmentStack));
        return data == null ? null : data.attachment_slots;
    }
}
