package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.TaczFixesMod;
import com.tacz.guns.api.item.IGun;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.List;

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

    public static boolean isEnchantAllowed(Enchantment enchantment) {
        if (enchantment == null) {
            return false;
        }
        ResourceLocation key = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
        return key != null && GUN_ENCHANTMENTS.contains(key.toString());
    }

    public static int getLevel(ItemStack stack, Enchantment enchantment) {
        if (stack == null || stack.isEmpty() || enchantment == null || !isEnabled()) {
            return 0;
        }
        int base = EnchantmentHelper.getTagEnchantmentLevel(enchantment, stack);
        if (base <= 0) {
            return 0;
        }
        Enchantment eden = com.ssscript.taczfixes.TaczFixesMod.ARCANA_EDEN_ENCHANTMENT.get();
        if (eden != null && enchantment != eden && enchantment.getMaxLevel() > 1) {
            int edenLevel = EnchantmentHelper.getTagEnchantmentLevel(eden, stack);
            if (edenLevel > 0) {
                base += edenLevel;
            }
        }
        return base;
    }

    public static boolean hasEnchant(ItemStack stack, Enchantment enchantment) {
        return getLevel(stack, enchantment) > 0;
    }

    public static int getLevelFromShooter(@Nullable LivingEntity shooter, Enchantment enchantment) {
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

    public static int getLevelFromShooter(@Nullable ResourceLocation gunId, @Nullable LivingEntity shooter, Enchantment enchantment) {
        return getLevel(getGunStack(gunId, shooter), enchantment);
    }

    private static final ThreadLocal<Boolean> GUN_ENCHANTING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public static void setGunEnchanting(boolean flag) {
        GUN_ENCHANTING.set(flag);
    }

    public static boolean isGunEnchanting() {
        return isEnabled() && GUN_ENCHANTING.get();
    }

    public static int getAnvilCostMultiplier(Enchantment enchantment) {
        if (enchantment == null) {
            return -1;
        }
        ResourceLocation key = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
        if (key == null || !key.getNamespace().equals(TaczFixesMod.MOD_ID)) {
            return -1;
        }
        return switch (key.getPath()) {
            case "standard_ammo" -> Config.ENCH_STANDARD_AMMO_ANVIL_MULT.get();
            case "neurotoxin" -> Config.ENCH_NEUROTOXIN_ANVIL_MULT.get();
            case "chain_explosion" -> Config.ENCH_CHAIN_EXPLOSION_ANVIL_MULT.get();
            case "preemptive_strike" -> Config.ENCH_PREEMPTIVE_STRIKE_ANVIL_MULT.get();
            case "annihilation" -> Config.ENCH_ANNIHILATION_ANVIL_MULT.get();
            case "electromagnetic_coil" -> Config.ENCH_COIL_ANVIL_MULT.get();
            case "anti_gravity" -> Config.ENCH_ANTIGRAVITY_ANVIL_MULT.get();
            case "stability" -> Config.ENCH_STABILITY_ANVIL_MULT.get();
            case "overload" -> Config.ENCH_OVERLOAD_ANVIL_MULT.get();
            case "collector" -> Config.ENCH_COLLECTOR_ANVIL_MULT.get();
            case "explosion_expert" -> Config.ENCH_EXPLOSION_EXPERT_ANVIL_MULT.get();
            case "life_leech" -> Config.ENCH_LIFE_LEECH_ANVIL_MULT.get();
            case "sniper_elite" -> Config.ENCH_SNIPER_ELITE_ANVIL_MULT.get();
            case "pandora_paradox" -> Config.ENCH_PANDORA_PARADOX_ANVIL_MULT.get();
            case "smart_scope" -> Config.ENCH_SMART_SCOPE_ANVIL_MULT.get();
            case "deep_learning" -> Config.ENCH_DEEP_LEARNING_ANVIL_MULT.get();
            case "equalizer" -> Config.ENCH_EQUALIZER_ANVIL_MULT.get();
            case "random" -> Config.ENCH_RANDOM_ANVIL_MULT.get();
            case "decapitation" -> Config.ENCH_DECAPITATION_ANVIL_MULT.get();
            case "charge" -> Config.ENCH_CHARGE_ANVIL_MULT.get();
            case "abyssgazer" -> Config.ENCH_ABYSSGAZER_ANVIL_MULT.get();
            case "double_shot" -> Config.ENCH_DOUBLE_SHOT_ANVIL_MULT.get();
            case "focused_ammo" -> Config.ENCH_FOCUSED_AMMO_ANVIL_MULT.get();
            case "arcana_eden" -> Config.ENCH_ARCANA_EDEN_ANVIL_MULT.get();
            case "patience" -> Config.ENCH_PATIENCE_ANVIL_MULT.get();
            case "scarlet_death" -> Config.ENCH_SCARLET_DEATH_ANVIL_MULT.get();
            case "tokonagi" -> Config.ENCH_TOKONAGI_ANVIL_MULT.get();
            case "ember" -> Config.ENCH_EMBER_ANVIL_MULT.get();
            case "poised" -> Config.ENCH_POISED_ANVIL_MULT.get();
            case "seal_flare" -> Config.ENCH_SEAL_FLARE_ANVIL_MULT.get();
            default -> -1;
        };
    }

    public static boolean isConfiguredAnvilEnchantment(Enchantment enchantment) {
        return getAnvilCostMultiplier(enchantment) > 0;
    }

    public static boolean isUndead(MobType type) {
        return type == MobType.UNDEAD;
    }

    public static boolean isArthropod(MobType type) {
        return type == MobType.ARTHROPOD;
    }

    public static boolean isAquatic(LivingEntity target) {
        return target.getMobType() == MobType.WATER || target.isInWater();
    }

    public static int getGunLevel(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        return stack.getOrCreateTag().getInt("GunLevel");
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
        int level = getLevel(gun, Enchantments.BLOCK_EFFICIENCY);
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
        int level = getLevel(gun, Enchantments.BLOCK_EFFICIENCY);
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
}