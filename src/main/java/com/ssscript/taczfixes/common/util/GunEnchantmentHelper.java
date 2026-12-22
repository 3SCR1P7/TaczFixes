package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.TaczFixesMod;
import com.tacz.guns.api.item.IGun;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.List;

@SuppressWarnings({"unchecked", "deprecation", "removal", "rawtypes"})
public class GunEnchantmentHelper {
    /** 固定对枪械可用的附魔(白名单配置已移除, 不再允许自定义)。 */
    private static final List<String> GUN_ENCHANTMENTS = List.of(
            "minecraft:sharpness",
            "minecraft:smite",
            "minecraft:bane_of_arthropods",
            "minecraft:knockback",
            "minecraft:fire_aspect",
            "minecraft:looting",
            "minecraft:fortune",
            "minecraft:efficiency",
            "minecraft:silk_touch",
            "minecraft:sweeping_edge",
            "minecraft:power",
            "minecraft:punch",
            "minecraft:flame",
            "minecraft:infinity",
            "minecraft:loyalty",
            "minecraft:impaling",
            "minecraft:channeling",
            "minecraft:piercing",
            "minecraft:multishot",
            "minecraft:riptide",
            "minecraft:quick_charge",
            "minecraft:density",
            "minecraft:breach",
            "minecraft:wind_burst",
            "minecraft:unbreaking",
            "minecraft:mending",
            "minecraft:vanishing_curse",
            "taczfixes:overload",
            "taczfixes:annihilation",
            "taczfixes:stability",
            "taczfixes:anti_gravity",
            "taczfixes:electromagnetic_coil",
            "taczfixes:standard_ammo",
            "taczfixes:neurotoxin",
            "taczfixes:chain_explosion",
            "taczfixes:preemptive_strike",
            "taczfixes:collector",
            "taczfixes:explosion_expert",
            "taczfixes:life_leech",
            "taczfixes:sniper_elite",
            "taczfixes:pandora_paradox",
            "taczfixes:smart_scope",
            "taczfixes:deep_learning",
            "taczfixes:equalizer",
            "taczfixes:random",
            "taczfixes:decapitation",
            "taczfixes:charge",
            "taczfixes:abyssgazer",
            "taczfixes:double_shot",
            "taczfixes:focused_ammo",
            "taczfixes:arcana_eden",
            "taczfixes:patience",
            "taczfixes:scarlet_death",
            "taczfixes:tokonagi",
            "taczfixes:ember",
            "taczfixes:poised",
            "taczfixes:seal_flare");

    private GunEnchantmentHelper() {
    }

    public static boolean isEnabled() {
        return Config.GUN_ENCHANTMENT_ENABLED.get();
    }

    public static boolean isEnchantAllowed(ResourceKey<Enchantment> enchantment) {
        if (enchantment == null) {
            return false;
        }
        ResourceLocation key = enchantment.location();
        return key != null && GUN_ENCHANTMENTS.contains(key.toString());
    }

    /** 风爆 / 致密 / 破甲 这三个原版锤类附魔。 */
    public static boolean isMaceGunEnchantment(ResourceLocation id) {
        return Enchantments.DENSITY.location().equals(id)
                || Enchantments.BREACH.location().equals(id)
                || Enchantments.WIND_BURST.location().equals(id);
    }

    /** 风爆与致密/破甲之间(以及致密与破甲之间)在枪械上互不冲突。 */
    public static boolean isMaceGunCompatible(Holder<Enchantment> first, Holder<Enchantment> second) {
        ResourceLocation firstId = first.unwrapKey().map(key -> key.location()).orElse(null);
        ResourceLocation secondId = second.unwrapKey().map(key -> key.location()).orElse(null);
        return isMaceGunEnchantment(firstId) && isMaceGunEnchantment(secondId);
    }

    public static int getLevel(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        if (stack == null || stack.isEmpty() || enchantment == null || !isEnabled()) {
            return 0;
        }
        int base = getRawLevel(stack, enchantment);
        if (base <= 0) {
            return 0;
        }
        ResourceKey<Enchantment> eden = com.ssscript.taczfixes.TaczFixesMod.ARCANA_EDEN_ENCHANTMENT.get();
        Holder<Enchantment> holder = holder(enchantment);
        if (holder != null && !enchantment.equals(eden) && holder.value().getMaxLevel() > 1) {
            int edenLevel = getRawLevel(stack, eden);
            if (edenLevel > 0) {
                base += edenLevel;
            }
        }
        return base;
    }

    private static int getRawLevel(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        Holder<Enchantment> holder = holder(enchantment);
        return holder == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(holder, stack);
    }

    @Nullable
    private static Holder<Enchantment> holder(ResourceKey<Enchantment> key) {
        RegistryAccess access = null;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            access = server.registryAccess();
        } else if (Minecraft.getInstance().level != null) {
            access = Minecraft.getInstance().level.registryAccess();
        }
        return access == null ? null : access.lookup(Registries.ENCHANTMENT)
                .flatMap(registry -> registry.get(key)).orElse(null);
    }

    public static boolean hasEnchant(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        return getLevel(stack, enchantment) > 0;
    }

    public static int getLevelFromShooter(@Nullable LivingEntity shooter, ResourceKey<Enchantment> enchantment) {
        return getLevel(getGunStack(shooter), enchantment);
    }

    /** 当前开火/近战所使用的手枪械: 副手处理上下文中用副手枪, 否则用主手枪。 */
    public static ItemStack getGunStack(@Nullable LivingEntity shooter) {
        if (shooter == null) {
            return ItemStack.EMPTY;
        }
        ItemStack offhand = OffhandShooterManager.getActiveOffhandGunStack(shooter);
        if (!offhand.isEmpty()) {
            return offhand;
        }
        return shooter.getMainHandItem();
    }

    /** 按子弹所属枪械 id 选取对应手的枪械(主手/副手), 找不到时回退到 getGunStack(shooter)。 */
    public static ItemStack getGunStack(@Nullable ResourceLocation gunId, @Nullable LivingEntity shooter) {
        if (gunId != null && shooter != null) {
            ItemStack offhand = shooter.getOffhandItem();
            IGun offhandGun = IGun.getIGunOrNull(offhand);
            if (offhandGun != null && gunId.equals(offhandGun.getGunId(offhand))) {
                return offhand;
            }
            ItemStack main = shooter.getMainHandItem();
            IGun mainGun = IGun.getIGunOrNull(main);
            if (mainGun != null && gunId.equals(mainGun.getGunId(main))) {
                return main;
            }
        }
        return getGunStack(shooter);
    }

    public static int getLevelFromShooter(@Nullable ResourceLocation gunId, @Nullable LivingEntity shooter, ResourceKey<Enchantment> enchantment) {
        return getLevel(getGunStack(gunId, shooter), enchantment);
    }

    private static final ThreadLocal<Boolean> GUN_ENCHANTING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public static void setGunEnchanting(boolean flag) {
        GUN_ENCHANTING.set(flag);
    }

    public static boolean isGunEnchanting() {
        return isEnabled() && GUN_ENCHANTING.get();
    }

    public static boolean isUndead(EntityType<?> type) {
        return type.is(EntityTypeTags.UNDEAD);
    }

    public static boolean isArthropod(EntityType<?> type) {
        return type.is(EntityTypeTags.ARTHROPOD);
    }

    public static boolean isAquatic(LivingEntity target) {
        return target.getType().is(EntityTypeTags.AQUATIC) || target.isInWater();
    }

    public static int getGunLevel(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? 0 : gun.getLevel(stack);
    }

    public static int getRiptideLevel(@Nullable LivingEntity shooter) {
        if (shooter == null || !shooter.isInWaterRainOrBubble()) {
            return 0;
        }
        return getLevelFromShooter(shooter, Enchantments.RIPTIDE);
    }

    public static float getRiptideDamageFactor(@Nullable LivingEntity shooter) {
        int level = getRiptideLevel(shooter);
        if (level <= 0) {
            return 1.0f;
        }
        return 1.0f + (float) (Config.ENCH_RIPTIDE_DAMAGE_MULT.get() * level);
    }

    public static float getRiptideSpeedFactor(@Nullable LivingEntity shooter) {
        int level = getRiptideLevel(shooter);
        if (level <= 0) {
            return 1.0f;
        }
        return 1.0f + (float) (Config.ENCH_RIPTIDE_SPEED_MULT.get() * level);
    }

    public static float getQuickChargeTimeFactor(@Nullable LivingEntity shooter) {
        int level = getLevelFromShooter(shooter, Enchantments.QUICK_CHARGE);
        if (level <= 0) {
            return 1.0f;
        }
        double reduction = Config.ENCH_QUICK_CHARGE_TIME_REDUCTION.get() * level;
        return (float) Math.max(1.0 - reduction, 0.1);
    }

    public static int getOverloadLevel(ItemStack stack) {
        return getLevel(stack, com.ssscript.taczfixes.TaczFixesMod.OVERLOAD_ENCHANTMENT.get());
    }

    public static float getEfficiencyFireRateFactor(ItemStack gun) {
        int level = getLevel(gun, Enchantments.EFFICIENCY);
        if (level <= 0) {
            return 1.0f;
        }
        return 1.0f + (float) (Config.ENCH_EFFICIENCY_FIRE_RATE_PERCENT_PER_LEVEL.get() / 100.0 * level);
    }

    /**
     * 射速因子: 效率附魔 × 封焰时刻过热降速。
     *
     * <p>{@code GunData#getShootInterval} 与副手射速解析({@link OffhandGunPropertyResolver})
     * 共用同一份计算, 保证主手/副手吃到同样的射速附魔。</p>
     */
    public static float getFireRateFactor(ItemStack gun) {
        if (gun == null || gun.isEmpty() || !isEnabled()) {
            return 1.0f;
        }
        return getEfficiencyFireRateFactor(gun) * getSealFlareFireRateFactor(gun);
    }

    /** 封焰时刻: 过热进度超过阈值后射速线性下降(1.0 -> 最低射速百分比)。没附魔/没过热时返回 1。 */
    public static float getSealFlareFireRateFactor(ItemStack gun) {
        if (GunEnchantmentUtil.level(gun, TaczFixesMod.SEAL_FLARE_ENCHANTMENT) <= 0) {
            return 1.0f;
        }
        float heat = GunEnchantmentUtil.heatProgress(gun);
        float threshold = (float) (Config.ENCH_SEAL_FLARE_HEAT_THRESHOLD_PERCENT.get() / 100.0D);
        if (heat <= threshold) {
            return 1.0f;
        }
        float minRate = (float) (Config.ENCH_SEAL_FLARE_MIN_FIRE_RATE_PERCENT.get() / 100.0D);
        float range = Math.max(1.0f - threshold, 0.0001f);
        float t = Math.min((heat - threshold) / range, 1.0f);
        return 1.0f - t * (1.0f - Math.max(minRate, 0.01f));
    }

    public static float getEfficiencyBoltTimeFactor(ItemStack gun) {
        int level = getLevel(gun, Enchantments.EFFICIENCY);
        if (level <= 0) {
            return 1.0f;
        }
        return (float) Math.max(1.0 - Config.ENCH_EFFICIENCY_BOLT_TIME_REDUCTION_PERCENT_PER_LEVEL.get() / 100.0 * level, 0.1);
    }

    public static float getCoilSpeedFactor(ItemStack stack) {
        int level = getLevel(stack, com.ssscript.taczfixes.TaczFixesMod.ELECTROMAGNETIC_COIL_ENCHANTMENT.get());
        if (level <= 0) {
            return 1.0f;
        }
        return 1.0f + (float) (Config.ENCH_COIL_SPEED_PERCENT.get() / 100.0 * level);
    }

    public static float getCoilInaccuracyFactor(ItemStack stack) {
        int level = getLevel(stack, com.ssscript.taczfixes.TaczFixesMod.ELECTROMAGNETIC_COIL_ENCHANTMENT.get());
        if (level <= 0) {
            return 1.0f;
        }
        return (float) Math.max(1.0 - Config.ENCH_COIL_SPREAD_REDUCTION_PERCENT.get() / 100.0 * level, 0.0);
    }

    /** 致密等级。 */
    public static int getDensityLevel(ItemStack gun) {
        return getLevel(gun, Enchantments.DENSITY);
    }

    /** 致密: 子弹伤害倍率 1 + 16%/级。 */
    public static float getDensityDamageFactor(ItemStack gun) {
        int level = getDensityLevel(gun);
        if (level <= 0) {
            return 1.0f;
        }
        return 1.0f + (float) (Config.ENCH_DENSITY_DAMAGE_PERCENT_PER_LEVEL.get() / 100.0 * level);
    }

    /** 致密: 弹速倍率 1 - 12%/级。 */
    public static float getDensitySpeedFactor(ItemStack gun) {
        int level = getDensityLevel(gun);
        if (level <= 0) {
            return 1.0f;
        }
        return (float) Math.max(1.0 - Config.ENCH_DENSITY_SPEED_REDUCTION_PERCENT_PER_LEVEL.get() / 100.0 * level, 0.02);
    }

    /** 致密: 子弹重力增量 0.02/级。 */
    public static float getDensityGravityBonus(ItemStack gun) {
        int level = getDensityLevel(gun);
        if (level <= 0) {
            return 0.0f;
        }
        return (float) (Config.ENCH_DENSITY_GRAVITY_PER_LEVEL.get() * level);
    }

    /** 破甲: 转换为绝对伤害的比例 L/(L+2)。 */
    public static float getBreachAbsoluteRatio(ItemStack gun) {
        int level = getLevel(gun, Enchantments.BREACH);
        return level <= 0 ? 0.0f : level / (float) (level + 2);
    }

    /** 风爆等级。 */
    public static int getWindBurstLevel(ItemStack gun) {
        return getLevel(gun, Enchantments.WIND_BURST);
    }
}