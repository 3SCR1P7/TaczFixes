package com.ssscript.taczfixes.client.screen;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.config.ConfigSync;
import com.ssscript.taczfixes.common.util.CompatStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.components.Button;
import me.shedaniel.clothconfig2.gui.entries.BooleanListEntry;
import me.shedaniel.clothconfig2.gui.entries.IntegerSliderEntry;
import me.shedaniel.clothconfig2.gui.entries.TextFieldListEntry;
import me.shedaniel.clothconfig2.gui.entries.TooltipListEntry;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.api.Requirement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public class ConfigScreen {
    private static final String GUN_SPELL_MOD_ID = "irons_spellbooks";
    private static final String GUN_SPELL_MOD_NAME = "Iron's Spells 'n Spellbooks";

    private final Map<ForgeConfigSpec.ConfigValue<?>, AbstractConfigListEntry<?>> fields = new IdentityHashMap<>();
    private final Map<AbstractConfigListEntry<?>, Requirement> resetRequirements = new IdentityHashMap<>();
    private final Set<ForgeConfigSpec.ConfigValue<?>> missingDependencies = new HashSet<>();
    private final Map<ForgeConfigSpec.ConfigValue<?>, ConfigChange<?>> pending = new LinkedHashMap<>();
    private final Map<ForgeConfigSpec.ConfigValue<?>, Map.Entry<String, ForgeConfigSpec>> owners = new IdentityHashMap<>();
    private Screen screen;

    public static Screen create(Screen parent) {
        return new ConfigScreen().build(parent);
    }

    private Screen build(Screen parent) {
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable("config.taczfixes.title"))
                .setSavingRunnable(this::save);
        ConfigEntryBuilder entry = builder.entryBuilder();
        buildVisualEffect(builder.getOrCreateCategory(cat("visual_effect")), entry);
        buildSuppression(builder.getOrCreateCategory(cat("suppression")), entry);
        buildGunLevel(builder.getOrCreateCategory(cat("gun_level")), entry);
        buildLimbDamage(builder.getOrCreateCategory(cat("limb_damage")), entry);
        buildRicochet(builder.getOrCreateCategory(cat("ricochet")), entry);
        buildBlockPenetration(builder.getOrCreateCategory(cat("block_penetration")), entry);
        buildWind(builder.getOrCreateCategory(cat("wind")), entry);
        ConfigCategory shooting = builder.getOrCreateCategory(cat("shooting_feel"));
        sub(shooting, entry, "recoil_modifier", e -> buildRecoilModifier(e, entry));
        sub(shooting, entry, "inaccuracy", true, e -> buildInaccuracy(e, entry));
        buildDualWield(builder.getOrCreateCategory(cat("dual_wield")), entry);
        buildGunLight(builder.getOrCreateCategory(cat("gun_light")), entry);
        buildFireNoise(builder.getOrCreateCategory(cat("fire_noise")), entry);
        ConfigCategory stamina = builder.getOrCreateCategory(cat("stamina"));
        sub(stamina, entry, "stamina_general", e -> buildStamina(e, entry));
        sub(stamina, entry, "aiming_stamina", true, e -> buildAimingStamina(e, entry));
        ConfigCategory aiming = builder.getOrCreateCategory(cat("aiming"));
        sub(aiming, entry, "stepless_zoom", e -> buildSteplessZoom(e, entry));
        sub(aiming, entry, "dynamic_crosshair", true, e -> buildDynamicCrosshair(e, entry));
        buildBlocking(builder.getOrCreateCategory(cat("blocking")), entry);
        buildRefit(builder.getOrCreateCategory(cat("refit")), entry);
        buildAutoCraft(builder.getOrCreateCategory(cat("auto_craft")), entry);
        buildCompat(builder.getOrCreateCategory(cat("compat")), entry);
        buildEnchantment(builder.getOrCreateCategory(cat("enchantment")), entry);
        buildRecoilKnockback(builder.getOrCreateCategory(cat("recoil_knockback")), entry);
        screen = builder.build();
        return screen;
    }

    private void buildVisualEffect(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "visual_effect.camo", Config.GUN_CAMO);
        bool_(cat, entry, "visual_effect.enabled", Config.PBR_ENABLED);
        bool_(cat, entry, "visual_effect.third_person_reflections", Config.PBR_THIRD_PERSON);
        dbl_(cat, entry, "visual_effect.reflection_strength", Config.PBR_REFLECTION);
        dbl_(cat, entry, "visual_effect.glare_strength", Config.PBR_GLARE_STRENGTH);
        dbl_(cat, entry, "visual_effect.emission_strength", Config.PBR_EMISSION);
        dbl_(cat, entry, "visual_effect.env_strength", Config.PBR_ENV_STRENGTH);
        dbl_(cat, entry, "visual_effect.anisotropy", Config.PBR_ANISOTROPY);
        dbl_(cat, entry, "visual_effect.metalness_boost", Config.PBR_METALNESS_BOOST);
        dbl_(cat, entry, "visual_effect.roughness_boost", Config.PBR_ROUGHNESS_BOOST);
        bool_(cat, entry, "visual_effect.wet_detail", Config.PBR_WET_DETAIL);
        sub(cat, entry, "ssr", e -> {
            bool_(e, entry, "visual_effect.ssr", Config.PBR_SSR);
            dbl_(e, entry, "visual_effect.ssr_strength", Config.PBR_SSR_STRENGTH);
            intSlider_(e, entry, "visual_effect.ssr_steps", Config.PBR_SSR_STEPS, 4, 64);
            dbl_(e, entry, "visual_effect.ssr_max_distance", Config.PBR_SSR_MAX_DISTANCE);
            dbl_(e, entry, "visual_effect.ssr_hit_thickness", Config.PBR_SSR_HIT_THICKNESS);
        });
        sub(cat, entry, "default_pbr", e -> {
            bool_(e, entry, "visual_effect.fallback_material", Config.PBR_FALLBACK_MATERIAL);
            dbl_(e, entry, "visual_effect.default_roughness", Config.PBR_DEFAULT_ROUGHNESS);
            dbl_(e, entry, "visual_effect.default_metal", Config.PBR_DEFAULT_METAL);
            dbl_(e, entry, "visual_effect.default_reflection", Config.PBR_DEFAULT_REFLECTION);
        });
        sub(cat, entry, "bloom", e -> {
            bool_(e, entry, "visual_effect.bloom", Config.PBR_BLOOM);
            dbl_(e, entry, "visual_effect.bloom_strength", Config.PBR_BLOOM_STRENGTH);
            dbl_(e, entry, "visual_effect.bloom_radius", Config.PBR_BLOOM_RADIUS);
            dbl_(e, entry, "visual_effect.bloom_resolution", Config.PBR_BLOOM_RESOLUTION);
            bool_(e, entry, "visual_effect.bloom_laser", Config.PBR_BLOOM_LASER);
            bool_(e, entry, "visual_effect.bloom_wide", Config.PBR_BLOOM_WIDE);
            dbl_(e, entry, "visual_effect.bloom_wide_strength", Config.PBR_BLOOM_WIDE_STRENGTH);
            intSlider_(e, entry, "visual_effect.bloom_update_interval", Config.PBR_BLOOM_UPDATE_INTERVAL, 1, 8);
        });
        sub(cat, entry, "gun_movement", e -> {
            dbl_(e, entry, "visual_effect.max_movement_roll_angle", Config.MOVEMENT_ROLL_MAX_ANGLE);
            dbl_(e, entry, "visual_effect.movement_roll_full_speed", Config.MOVEMENT_ROLL_FULL_SPEED);
            dbl_(e, entry, "visual_effect.rotation_inertia_max_angle", Config.ROTATION_INERTIA_MAX_ANGLE);
            dbl_(e, entry, "visual_effect.rotation_inertia_follow_speed", Config.ROTATION_INERTIA_FOLLOW_SPEED);
            dbl_(e, entry, "visual_effect.rotation_inertia_aim_multiplier", Config.ROTATION_INERTIA_AIM_MULTIPLIER);
        });
        sub(cat, entry, "aim_blur", e -> {
            bool_(e, entry, "aim_blur.enabled", Config.AIM_BLUR_ENABLED);
            dbl_(e, entry, "aim_blur.strength", Config.AIM_BLUR_STRENGTH);
            dbl_(e, entry, "aim_blur.focus_transition", Config.AIM_BLUR_FOCUS_TRANSITION);
        });
        sub(cat, entry, "muzzle_heat", e -> {
            bool_(e, entry, "visual_effect.gun_barrel_heat", Config.GUN_BARREL_HEAT);
            int_(e, entry, "visual_effect.gun_barrel_heat_per_shot", Config.GUN_BARREL_HEAT_PER_SHOT);
            int_(e, entry, "visual_effect.gun_barrel_heat_decay_per_tick", Config.GUN_BARREL_HEAT_DECAY_PER_TICK);
        });
        dbl_(cat, entry, "visual_effect.enchantment_glint_strength", Config.GUN_ENCHANT_GLINT_STRENGTH);
        bool_(cat, entry, "visual_effect.muzzle_after_smoke", Config.MUZZLE_AFTER_SMOKE);
    }

    private void buildSuppression(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "suppression.enabled", Config.SUPPRESSION_ENABLED);
        dbl_(cat, entry, "suppression.detection_range", Config.SUPPRESSION_DETECTION_RANGE);
        bool_(cat, entry, "suppression.include_own_bullets", Config.SUPPRESSION_INCLUDE_OWN_BULLETS);
        bool_(cat, entry, "suppression.camera_shake_enabled", Config.SUPPRESSION_CAMERA_SHAKE_ENABLED);
        dbl_(cat, entry, "suppression.camera_shake_strength", Config.SUPPRESSION_CAMERA_SHAKE_STRENGTH);
        int_(cat, entry, "suppression.camera_shake_duration_ms", Config.SUPPRESSION_CAMERA_SHAKE_DURATION_MS);
        dbl_(cat, entry, "suppression.exposure_strength", Config.SUPPRESSION_EXPOSURE_STRENGTH);
        int_(cat, entry, "suppression.exposure_duration_ms", Config.SUPPRESSION_EXPOSURE_DURATION_MS);
        dbl_(cat, entry, "suppression.blur_strength", Config.SUPPRESSION_BLUR_STRENGTH);
        dbl_(cat, entry, "suppression.blur_range", Config.SUPPRESSION_BLUR_RANGE);
        int_(cat, entry, "suppression.blur_duration_ms", Config.SUPPRESSION_BLUR_DURATION_MS);
        dbl_(cat, entry, "suppression.darken_strength", Config.SUPPRESSION_DARKEN_STRENGTH);
        dbl_(cat, entry, "suppression.darken_range", Config.SUPPRESSION_DARKEN_RANGE);
        int_(cat, entry, "suppression.darken_duration_ms", Config.SUPPRESSION_DARKEN_DURATION_MS);
        sub(cat, entry, "suppression_hearing", e -> {
            bool_(e, entry, "suppression.hearing_enabled", Config.SUPPRESSION_HEARING_ENABLED);
            dbl_(e, entry, "suppression.hearing_filter_strength", Config.SUPPRESSION_HEARING_FILTER_STRENGTH);
            int_(e, entry, "suppression.hearing_filter_duration_ms", Config.SUPPRESSION_HEARING_FILTER_DURATION_MS);
            dbl_(e, entry, "suppression.hearing_tinnitus_strength", Config.SUPPRESSION_HEARING_TINNITUS_STRENGTH);
            int_(e, entry, "suppression.hearing_tinnitus_duration_ms", Config.SUPPRESSION_HEARING_TINNITUS_DURATION_MS);
        });
        sub(cat, entry, "heavy_weapons", e -> {
            dbl_(e, entry, "suppression.sniper_rpg_exposure_strength_multiplier",
                    Config.SUPPRESSION_SNIPER_RPG_EXPOSURE_STRENGTH_MULTIPLIER);
            dbl_(e, entry, "suppression.sniper_rpg_exposure_duration_multiplier",
                    Config.SUPPRESSION_SNIPER_RPG_EXPOSURE_MULTIPLIER);
            dbl_(e, entry, "suppression.sniper_rpg_blur_strength_multiplier",
                    Config.SUPPRESSION_SNIPER_RPG_BLUR_STRENGTH_MULTIPLIER);
            dbl_(e, entry, "suppression.sniper_rpg_blur_duration_multiplier",
                    Config.SUPPRESSION_SNIPER_RPG_BLUR_MULTIPLIER);
            dbl_(e, entry, "suppression.sniper_rpg_darken_strength_multiplier",
                    Config.SUPPRESSION_SNIPER_RPG_DARKEN_STRENGTH_MULTIPLIER);
            dbl_(e, entry, "suppression.sniper_rpg_darken_duration_multiplier",
                    Config.SUPPRESSION_SNIPER_RPG_DARKEN_DURATION_MULTIPLIER);
            dbl_(e, entry, "suppression.sniper_rpg_detection_range_multiplier",
                    Config.SUPPRESSION_SNIPER_RPG_RANGE_MULTIPLIER);
        });
    }

    private void buildDualWield(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "dual_wield.allow_other_gun_types", Config.DUAL_WIELD_ALLOW_OTHER_GUN_TYPES);
        lst_(cat, entry, "dual_wield.allowed_gun_types", Config.DUAL_WIELD_ALLOWED_TYPES);
        lst_(cat, entry, "dual_wield.allowed_gun_ids", Config.DUAL_WIELD_ALLOWED_GUNS);
        lst_(cat, entry, "dual_wield.denied_gun_ids", Config.DUAL_WIELD_DENIED_GUNS);
        dbl_(cat, entry, "dual_wield.recoil_multiplier", Config.DUAL_WIELD_RECOIL_MULTIPLIER);
        dbl_(cat, entry, "dual_wield.inaccuracy_multiplier", Config.DUAL_WIELD_INACCURACY_MULTIPLIER);
        dbl_(cat, entry, "dual_wield.focus_aim_recoil_multiplier", Config.DUAL_WIELD_FOCUS_AIM_RECOIL_MULTIPLIER);
        dbl_(cat, entry, "dual_wield.focus_aim_inaccuracy_multiplier", Config.DUAL_WIELD_FOCUS_AIM_INACCURACY_MULTIPLIER);
        dbl_(cat, entry, "dual_wield.left_offset", Config.DUAL_WIELD_LEFT_X_OFFSET);
        dbl_(cat, entry, "dual_wield.right_offset", Config.DUAL_WIELD_RIGHT_X_OFFSET);
        dbl_(cat, entry, "dual_wield.forward_offset_pistol", Config.DUAL_WIELD_FORWARD_OFFSET_PISTOL);
        dbl_(cat, entry, "dual_wield.forward_offset_other", Config.DUAL_WIELD_FORWARD_OFFSET_OTHER);
        dbl_(cat, entry, "dual_wield.melee_switch_percent", Config.DUAL_WIELD_MELEE_SWITCH_PERCENT);
        enum_(cat, entry, "dual_wield.movement_animation", Config.DUAL_WIELD_MOVEMENT_ANIMATION,
                v -> net.minecraft.network.chat.Component.translatable(v.translationKey()));
        sub(cat, entry, "blind_fire", e -> {
            bool_(e, entry, "blind_fire.enabled", Config.BLIND_FIRE_ENABLED);
            lst_(e, entry, "blind_fire.blacklist", Config.BLIND_FIRE_BLACKLIST);
            dbl_(e, entry, "blind_fire.bullet_y_offset", Config.BLIND_FIRE_BULLET_Y_OFFSET);
            dbl_(e, entry, "blind_fire.spread_multiplier", Config.BLIND_FIRE_SPREAD_MULTIPLIER);
            dbl_(e, entry, "blind_fire.recoil_multiplier", Config.BLIND_FIRE_RECOIL_MULTIPLIER);
            bool_(e, entry, "blind_fire.consume_aiming_stamina", Config.BLIND_FIRE_CONSUME_AIMING_STAMINA);
        });
    }

    private void buildStamina(List<AbstractConfigListEntry> cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "stamina.enabled", Config.STAMINA_ENABLED);
        dbl_(cat, entry, "stamina.max_stamina", Config.STAMINA_MAX);
        dbl_(cat, entry, "stamina.recovery_per_second", Config.STAMINA_RECOVERY);
        dbl_(cat, entry, "stamina.consumption_multiplier", Config.STAMINA_CONSUMPTION_MULTIPLIER);
        int_(cat, entry, "stamina.recovery_delay_ms", Config.STAMINA_RECOVERY_DELAY_MS);
        dbl_(cat, entry, "stamina.walk_recovery_multiplier", Config.STAMINA_WALK_RECOVERY_MULTIPLIER);
        dbl_(cat, entry, "stamina.jump_cost", Config.STAMINA_JUMP_COST);
        dbl_(cat, entry, "stamina.sprint_consumption_per_second", Config.STAMINA_SPRINT_CONSUMPTION_PER_SECOND);
        dbl_(cat, entry, "stamina.weight_consumption_per_kg", Config.STAMINA_WEIGHT_CONSUMPTION_PER_KG);
        dbl_(cat, entry, "stamina.parcool_consumption_multiplier", Config.STAMINA_PARCOOL_CONSUMPTION_MULTIPLIER);
        dbl_(cat, entry, "stamina.exhaustion_end", Config.STAMINA_EXHAUSTION_END);
        dbl_(cat, entry, "stamina.exhaustion_recovery_multiplier", Config.STAMINA_EXHAUSTION_RECOVERY_MULTIPLIER);
        dbl_(cat, entry, "stamina.slide_cost", Config.STAMINA_SLIDE_COST);
        enum_(cat, entry, "stamina.bar_mode", Config.STAMINA_BAR_MODE);
    }

    private void buildAimingStamina(List<AbstractConfigListEntry> cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "aiming_stamina.enabled", Config.AIMING_STAMINA_ENABLED);
        dbl_(cat, entry, "aiming_stamina.max_stamina", Config.AIMING_STAMINA_MAX);
        dbl_(cat, entry, "aiming_stamina.consumption_per_second", Config.AIMING_STAMINA_CONSUMPTION);
        dbl_(cat, entry, "aiming_stamina.consumption_multiplier", Config.AIMING_STAMINA_CONSUMPTION_MULTIPLIER);
        dbl_(cat, entry, "aiming_stamina.recovery_per_second", Config.AIMING_STAMINA_RECOVERY);
        int_(cat, entry, "aiming_stamina.recovery_delay_ms", Config.AIMING_STAMINA_RECOVERY_DELAY_MS);
        dbl_(cat, entry, "aiming_stamina.min_stamina_to_aim", Config.AIMING_STAMINA_MIN_TO_AIM);
        dbl_(cat, entry, "aiming_stamina.hold_breath_consumption_multiplier", Config.AIMING_STAMINA_HOLD_BREATH_MULTIPLIER);
        dbl_(cat, entry, "aiming_stamina.weight_consumption_per_kg", Config.AIMING_STAMINA_WEIGHT_PER_KG);
        dbl_(cat, entry, "aiming_stamina.sway_amplitude", Config.AIMING_STAMINA_SWAY_AMPLITUDE);
        dbl_(cat, entry, "aiming_stamina.sway_speed", Config.AIMING_STAMINA_SWAY_SPEED);
        dbl_(cat, entry, "aiming_stamina.sway_low_stamina_multiplier", Config.AIMING_STAMINA_SWAY_LOW_MULTIPLIER);
        dbl_(cat, entry, "aiming_stamina.sway_hold_breath_low_multiplier", Config.AIMING_STAMINA_SWAY_HOLD_BREATH_LOW_MULTIPLIER);
        dbl_(cat, entry, "aiming_stamina.sway_sneak_multiplier", Config.AIMING_STAMINA_SWAY_SNEAK_MULTIPLIER);
        dbl_(cat, entry, "aiming_stamina.sway_crawl_multiplier", Config.AIMING_STAMINA_SWAY_CRAWL_MULTIPLIER);
        dbl_(cat, entry, "aiming_stamina.melee_cost", Config.AIMING_STAMINA_MELEE_COST);
        dbl_(cat, entry, "aiming_stamina.shoot_cost", Config.AIMING_STAMINA_SHOOT_COST);
        dbl_(cat, entry, "aiming_stamina.lr_melee_light_cost", Config.AIMING_STAMINA_LR_MELEE_LIGHT_COST);
        dbl_(cat, entry, "aiming_stamina.lr_melee_heavy_cost", Config.AIMING_STAMINA_LR_MELEE_HEAVY_COST);
        int_(cat, entry, "aiming_stamina.sway_hold_breath_calm_ms", Config.AIMING_STAMINA_SWAY_CALM_MS);
        enum_(cat, entry, "aiming_stamina.bar_mode", Config.AIMING_STAMINA_BAR_MODE);
    }

    @SuppressWarnings("unchecked")
    private <T extends Enum<T>> void enum_(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
                                                  ForgeConfigSpec.EnumValue<T> v,
                                                  java.util.function.Function<T, Component> nameProvider) {
        cat.addEntry(configure(entry.startEnumSelector(label(slug, v), v.get().getDeclaringClass(), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> stage(v, n))
                .setEnumNameProvider(e -> nameProvider.apply((T) e))
                .build(), slug, v));
    }

    private <T extends Enum<T>> void enum_(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
                                                  ForgeConfigSpec.EnumValue<T> v) {
        cat.addEntry(configure(entry.startEnumSelector(label(slug, v), v.get().getDeclaringClass(), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> stage(v, n))
                .build(), slug, v));
    }

    private <T extends Enum<T>> void enum_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry,
                                                  String slug, ForgeConfigSpec.EnumValue<T> v) {
        entries.add(configure(entry.startEnumSelector(label(slug, v), v.get().getDeclaringClass(), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> stage(v, n))
                .build(), slug, v));
    }

    private Component cat(String slug) {
        return Component.translatable("config.taczfixes.category." + slug);
    }

    private Component entry(String slug) {
        return Component.translatable("config.taczfixes.entry." + slug);
    }

    private void buildGunLevel(ConfigCategory cat, ConfigEntryBuilder entry) {
        int_(cat, entry, "gun_level.max_level", Config.GUN_LEVEL_MAX_LEVEL);
        str_(cat, entry, "gun_level.xp_formula", Config.GUN_LEVEL_XP_FORMULA);
        int_(cat, entry, "gun_level.kill_xp_min", Config.GUN_KILL_XP_MIN);
        int_(cat, entry, "gun_level.kill_xp_max", Config.GUN_KILL_XP_MAX);
        int_(cat, entry, "gun_level.player_xp_bonus_min", Config.GUN_PLAYER_XP_BONUS_MIN);
        int_(cat, entry, "gun_level.player_xp_bonus_max", Config.GUN_PLAYER_XP_BONUS_MAX);
        bool_(cat, entry, "gun_level.bottle_enabled", Config.GUN_BOTTLE_ENABLED);
        int_(cat, entry, "gun_level.bottle_exp_per_bottle", Config.GUN_BOTTLE_EXP_PER_BOTTLE);
        int_(cat, entry, "gun_level.bottle_cost", Config.GUN_BOTTLE_COST);
    }
    

    private void buildLimbDamage(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "limb_damage.enabled", Config.LIMB_DAMAGE_ENABLED);
        bool_(cat, entry, "limb_damage.show_in_charts", Config.LIMB_DAMAGE_SHOW_IN_CHARTS);
        bool_(cat, entry, "limb_damage.crawl_hitbox_enabled", Config.CRAWL_HITBOX_ENABLED);
        bool_(cat, entry, "limb_damage.standing_hitbox_enabled", Config.STANDING_HITBOX_ENABLED);
        List<AbstractConfigListEntry> player = new ArrayList<>();
        dbl_(player, entry, "limb_damage.threshold_standing", Config.LIMB_THRESHOLD_STANDING);
        dbl_(player, entry, "limb_damage.threshold_sneaking", Config.LIMB_THRESHOLD_SNEAKING);
        dbl_(player, entry, "limb_damage.crawl_headshot_length", Config.CRAWL_HEADSHOT_LENGTH);
        cat.addEntry(resettableGroup(cat("player"), player, false));

        List<AbstractConfigListEntry> gunTypes = new ArrayList<>();
        dbl_(gunTypes, entry, "limb_damage.factor_default", Config.LIMB_FACTOR_DEFAULT);
        dbl_(gunTypes, entry, "limb_damage.factor_pistol", Config.GUN_TYPE_PISTOL);
        dbl_(gunTypes, entry, "limb_damage.factor_rifle", Config.GUN_TYPE_RIFLE);
        dbl_(gunTypes, entry, "limb_damage.factor_sniper", Config.GUN_TYPE_SNIPER);
        dbl_(gunTypes, entry, "limb_damage.factor_shotgun", Config.GUN_TYPE_SHOTGUN);
        dbl_(gunTypes, entry, "limb_damage.factor_smg", Config.GUN_TYPE_SMG);
        dbl_(gunTypes, entry, "limb_damage.factor_rpg", Config.GUN_TYPE_RPG);
        dbl_(gunTypes, entry, "limb_damage.factor_mg", Config.GUN_TYPE_MG);
        dbl_(gunTypes, entry, "limb_damage.factor_dmr", Config.GUN_TYPE_DMR);
        dbl_(gunTypes, entry, "limb_damage.factor_other", Config.GUN_TYPE_OTHER);
        cat.addEntry(resettableGroup(cat("gun_types"), gunTypes, false));

        List<AbstractConfigListEntry> mobs = new ArrayList<>();
        bool_(mobs, entry, "limb_damage.living_entity_enabled", Config.LIVING_ENTITY_LIMB_ENABLED);
        dbl_(mobs, entry, "limb_damage.living_entity_threshold", Config.LIVING_ENTITY_LIMB_THRESHOLD);
        lst_(mobs, entry, "limb_damage.living_entity_excluded", Config.LIVING_ENTITY_LIMB_EXCLUDED);
        cat.addEntry(resettableGroup(cat("mobs"), mobs, false));
    }

    private void buildRecoilModifier(List<AbstractConfigListEntry> cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "recoil_modifier.enabled", Config.RECOIL_FIRE_RATE_REDUCTION_ENABLED);
        dbl_(cat, entry, "recoil_modifier.factor", Config.RECOIL_FIRE_RATE_FACTOR);
        dbl_(cat, entry, "recoil_modifier.pause_factor_pitch", Config.RECOIL_FIRE_RATE_PAUSE_FACTOR_PITCH);
        dbl_(cat, entry, "recoil_modifier.pause_factor_yaw", Config.RECOIL_FIRE_RATE_PAUSE_FACTOR_YAW);
        lst_(cat, entry, "recoil_modifier.disabled_guns", Config.RECOIL_FIRE_RATE_DISABLED_GUNS);
        bool_(cat, entry, "recoil_modifier.recoil_stacking", Config.RECOIL_STACKING);
    }

    private void buildInaccuracy(List<AbstractConfigListEntry> cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "inaccuracy.enabled", Config.SPREAD_RAMP_ENABLED);
        dbl_(cat, entry, "inaccuracy.ramp_increment", Config.SPREAD_RAMP_INCREMENT);
        dbl_(cat, entry, "inaccuracy.ramp_flat_increment", Config.SPREAD_RAMP_FLAT_INCREMENT);
        int_(cat, entry, "inaccuracy.ramp_max_stacks", Config.SPREAD_RAMP_MAX_STACKS);
        dbl_(cat, entry, "inaccuracy.ramp_decay", Config.SPREAD_RAMP_DECAY);
        dbl_(cat, entry, "inaccuracy.jump_default_multiplier", Config.JUMP_INACCURACY_DEFAULT_MULTIPLIER);
        dbl_(cat, entry, "inaccuracy.jump_default_speed", Config.JUMP_INACCURACY_DEFAULT_SPEED);
        spreadBlendSelector(cat, entry, "inaccuracy.spread_blend_mode", Config.SPREAD_BLEND_MODE);
    }

    private void buildRicochet(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "ricochet.enabled", Config.BULLET_RICOCHET_ENABLE);
        dbl_(cat, entry, "ricochet.min_angle", Config.BULLET_RICOCHET_MIN_ANGLE);
        dbl_(cat, entry, "ricochet.max_angle", Config.BULLET_RICOCHET_MAX_ANGLE);
        dbl_(cat, entry, "ricochet.chance_min", Config.BULLET_RICOCHET_CHANCE_MIN);
        dbl_(cat, entry, "ricochet.chance_max", Config.BULLET_RICOCHET_CHANCE_MAX);
        lst_(cat, entry, "ricochet.block_tags", Config.BULLET_RICOCHET_BLOCK_TAGS);
        lst_(cat, entry, "ricochet.disabled_guns", Config.BULLET_RICOCHET_DISABLED_GUNS);
        dbl_(cat, entry, "ricochet.reflect_angle_ratio_min", Config.BULLET_RICOCHET_REFLECT_ANGLE_RATIO_MIN);
        dbl_(cat, entry, "ricochet.reflect_angle_ratio_max", Config.BULLET_RICOCHET_REFLECT_ANGLE_RATIO_MAX);
        bool_(cat, entry, "ricochet.top_bottom_enable", Config.BULLET_RICOCHET_TOP_BOTTOM_ENABLE);
    }

    private void buildBlockPenetration(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "block_penetration.enabled", Config.BLOCK_PENETRATION_ENABLED);
        bool_(cat, entry, "block_penetration.entity_penetration_takeover", Config.ENTITY_PENETRATION_TAKEOVER);
        dbl_(cat, entry, "block_penetration.penetration_scale", Config.BLOCK_PENETRATION_SCALE);
        dbl_(cat, entry, "block_penetration.penetration_variation", Config.BLOCK_PENETRATION_VARIATION);
        dbl_(cat, entry, "block_penetration.pierce_damage_reduction", Config.BLOCK_PENETRATION_DAMAGE_REDUCTION);
        sub(cat, entry, "penetration_type_multipliers", e ->
                Config.BLOCK_PENETRATION_TYPE_MULTIPLIERS.forEach((type, value) ->
                        dbl_(e, entry, "block_penetration.type_" + type, value)));
    }

    private void buildWind(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "wind.enabled", Config.WIND_ENABLED);
        dbl_(cat, entry, "wind.change_speed", Config.WIND_CHANGE_SPEED);
        dbl_(cat, entry, "wind.clear_min_speed", Config.WIND_CLEAR_MIN_SPEED);
        dbl_(cat, entry, "wind.clear_max_speed", Config.WIND_CLEAR_MAX_SPEED);
        dbl_(cat, entry, "wind.rain_min_speed", Config.WIND_RAIN_MIN_SPEED);
        dbl_(cat, entry, "wind.rain_max_speed", Config.WIND_RAIN_MAX_SPEED);
        dbl_(cat, entry, "wind.thunder_min_speed", Config.WIND_THUNDER_MIN_SPEED);
        dbl_(cat, entry, "wind.thunder_max_speed", Config.WIND_THUNDER_MAX_SPEED);
    }

    private void buildRecoilKnockback(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "recoil_knockback.enabled", Config.RECOIL_KNOCKBACK_ENABLED);
        dbl_(cat, entry, "recoil_knockback.multiplier", Config.RECOIL_KNOCKBACK_MULTIPLIER);
        dbl_(cat, entry, "recoil_knockback.sneak_multiplier", Config.RECOIL_KNOCKBACK_SNEAK_MULTIPLIER);
        dbl_(cat, entry, "recoil_knockback.semi_factor", Config.RECOIL_KNOCKBACK_SEMI_FACTOR);
        lst_(cat, entry, "recoil_knockback.burst_block_attachments", Config.BURST_BLOCK_ATTACHMENTS);
        bool_(cat, entry, "recoil_knockback.explosion_bullet_only", Config.EXPLOSION_BULLET_ONLY);
        lst_(cat, entry, "recoil_knockback.unpierceable_entities", Config.PENETRATION_BLOCKED_ENTITIES);
        lst_(cat, entry, "recoil_knockback.damage_reduction_entities", Config.DAMAGE_REDUCTION_ENTITIES);
        bool_(cat, entry, "recoil_knockback.ignore_entity_enable", Config.BULLET_IGNORE_ENTITY_ENABLE);
        int_(cat, entry, "recoil_knockback.ignore_entity_cooldown_ms", Config.BULLET_IGNORE_ENTITY_COOLDOWN_MS);
    }

    private void buildGunSpell(ConfigCategory cat, ConfigEntryBuilder entry) {
        String version = CompatStatus.installedVersion(GUN_SPELL_MOD_ID);
        MutableComponent title = cat("gun_spell").copy();
        appendModStatus(title, version != null);
        List<AbstractConfigListEntry> entries = new ArrayList<>();
        bool_(entries, entry, "gun_spell.enabled", Config.GUN_SPELL_ENABLED);
        int_(entries, entry, "gun_spell.count", Config.GUN_SPELL_COUNT);
        dbl_(entries, entry, "gun_spell.cooldown", Config.GUN_SPELL_COOLDOWN);
        dbl_(entries, entry, "gun_spell.mana_consume_multiplier", Config.GUN_SPELL_MANA_MULTIPLIER);
        dbl_(entries, entry, "gun_spell.cooldown_multiplier", Config.GUN_SPELL_COOLDOWN_MULTIPLIER);
        var group = resettableGroup(title, entries, false);
        group.setTooltipSupplier(() -> Optional.of(new Component[]{modStatusTooltip(GUN_SPELL_MOD_ID, version)}));
        cat.addEntry(group);
    }

    private void buildFireNoise(ConfigCategory cat, ConfigEntryBuilder entry) {
        int_(cat, entry, "fire_noise.max", Config.FIRE_NOISE_MAX);
        int_(cat, entry, "fire_noise.filter_threshold", Config.FIRE_NOISE_FILTER_THRESHOLD);
        dbl_(cat, entry, "fire_noise.filter_strength", Config.FIRE_NOISE_FILTER_STRENGTH);
        dbl_(cat, entry, "fire_noise.sound_proofing_filter_strength", Config.FIRE_NOISE_SOUND_PROOFING_FILTER_STRENGTH);
        int_(cat, entry, "fire_noise.tinnitus_threshold", Config.FIRE_NOISE_TINNITUS_THRESHOLD);
        dbl_(cat, entry, "fire_noise.tinnitus_strength", Config.FIRE_NOISE_TINNITUS_STRENGTH);
        dbl_(cat, entry, "fire_noise.suppressor_multiplier", Config.FIRE_NOISE_SUPPRESSOR_MULTIPLIER);
        sub(cat, entry, "noise_decay", e -> {
            int_(e, entry, "fire_noise.decay_per_tick_severe", Config.FIRE_NOISE_DECAY_PER_TICK_SEVERE);
            int_(e, entry, "fire_noise.decay_per_tick_mild", Config.FIRE_NOISE_DECAY_PER_TICK_MILD);
            int_(e, entry, "fire_noise.decay_per_tick_unaffected", Config.FIRE_NOISE_DECAY_PER_TICK_UNAFFECTED);
        });
        sub(cat, entry, "fire_noise_gun_types", e -> Config.FIRE_NOISE_TYPES.forEach(
                (type, value) -> int_(e, entry, "fire_noise.gun_types." + type, value)));
    }

    private void buildGunLight(ConfigCategory cat, ConfigEntryBuilder entry) {
        int_(cat, entry, "gun_light.max_lights", Config.GUN_LIGHT_MAX_LIGHTS);
        lst_(cat, entry, "gun_light.blacklist", Config.GUN_LIGHT_DISABLED_GUNS);
        addGunLightGroup(cat, entry, "gun_light_suppressor_adjust", Config.GUN_LIGHT_MUZZLE_ADJUST);
        for (java.util.Map.Entry<String, Config.GunLightTypeConfig> typeEntry : Config.GUN_LIGHT_TYPE_CONFIGS.entrySet()) {
            addGunLightGroup(cat, entry, "gun_light_type_" + typeEntry.getKey(), typeEntry.getValue());
        }
    }

    private void addGunLightGroup(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
                                         Config.GunLightTypeConfig cfg) {
        sub(cat, entry, slug, group -> {
            sub(group, entry, "gun_light_fire", e -> {
                int_(e, entry, "gun_light.fire_time", cfg.fireTime);
                int_(e, entry, "gun_light.fire_level_max", cfg.fireLevelMax);
                int_(e, entry, "gun_light.fire_level_min", cfg.fireLevelMin);
            });
            sub(group, entry, "gun_light_bullet", e -> {
                int_(e, entry, "gun_light.bullet_time", cfg.bulletTime);
                int_(e, entry, "gun_light.bullet_level_max", cfg.bulletLevelMax);
                int_(e, entry, "gun_light.bullet_level_min", cfg.bulletLevelMin);
            });
            sub(group, entry, "gun_light_explosion", e -> {
                int_(e, entry, "gun_light.explosion_time", cfg.explosionTime);
                int_(e, entry, "gun_light.explosion_level_max", cfg.explosionLevelMax);
                int_(e, entry, "gun_light.explosion_level_min", cfg.explosionLevelMin);
            });
        });
    }

    private void buildSteplessZoom(List<AbstractConfigListEntry> cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "stepless_zoom.enabled", Config.STEPLESS_ZOOM_ENABLED);
        dbl_(cat, entry, "stepless_zoom.ctrl_multiplier", Config.STEPLESS_ZOOM_CTRL_MULTIPLIER);
        dbl_(cat, entry, "stepless_zoom.alt_multiplier", Config.STEPLESS_ZOOM_ALT_MULTIPLIER);
        bool_(cat, entry, "stepless_zoom.global_enabled", Config.STEPLESS_ZOOM_GLOBAL_ENABLED);
        dbl_(cat, entry, "stepless_zoom.global_speed", Config.STEPLESS_ZOOM_GLOBAL_SPEED);
    }

    private void buildDynamicCrosshair(List<AbstractConfigListEntry> cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "dynamic_crosshair.enabled", Config.DYNAMIC_CROSSHAIR_ENABLED);
        dbl_(cat, entry, "dynamic_crosshair.factor", Config.DYNAMIC_CROSSHAIR_FACTOR);
        dbl_(cat, entry, "dynamic_crosshair.fire_expansion", Config.DYNAMIC_CROSSHAIR_FIRE_EXPANSION);
        dbl_(cat, entry, "dynamic_crosshair.recover_seconds", Config.DYNAMIC_CROSSHAIR_RECOVER_SECONDS);
        dbl_(cat, entry, "dynamic_crosshair.speed_still_factor", Config.DYNAMIC_CROSSHAIR_SPEED_STILL_FACTOR);
        dbl_(cat, entry, "dynamic_crosshair.speed_max", Config.DYNAMIC_CROSSHAIR_SPEED_MAX);
        dbl_(cat, entry, "dynamic_crosshair.speed_max_factor", Config.DYNAMIC_CROSSHAIR_SPEED_MAX_FACTOR);
        bool_(cat, entry, "dynamic_crosshair.blocked_crosshair_enabled", Config.BLOCKED_CROSSHAIR_ENABLED);
        int_(cat, entry, "dynamic_crosshair.blocked_crosshair_size", Config.BLOCKED_CROSSHAIR_SIZE);
    }

    private void buildBlocking(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "blocking.enable", Config.BLOCKING_ENABLE);
        bool_(cat, entry, "blocking.entity_enable", Config.BLOCKING_ENTITY_ENABLE);
        dbl_(cat, entry, "blocking.distance_max", Config.BLOCKING_DISTANCE_MAX);
        dbl_(cat, entry, "blocking.distance_min", Config.BLOCKING_DISTANCE_MIN);
        dbl_(cat, entry, "blocking.angle", Config.BLOCKING_ANGLE);
        dbl_(cat, entry, "blocking.back_off", Config.BLOCKING_BACK_OFF);
        dbl_(cat, entry, "blocking.offset_yaw", Config.BLOCKING_OFFSET_YAW);
        dbl_(cat, entry, "blocking.deflection", Config.BLOCKING_DEFLECTION);
        dbl_(cat, entry, "blocking.disable_fire", Config.BLOCKING_DISABLE_FIRE);
        dbl_(cat, entry, "blocking.disable_aiming", Config.BLOCKING_DISABLE_AIMING);
        dbl_(cat, entry, "blocking.facing", Config.BLOCKING_FACING);
        dbl_(cat, entry, "blocking.facing_pistol", Config.BLOCKING_FACING_PISTOL);
        dbl_(cat, entry, "blocking.facing_dual_wield", Config.BLOCKING_FACING_DUAL_WIELD);
        dbl_(cat, entry, "blocking.shot_multiplier_max", Config.BLOCKING_SHOT_MULTIPLIER_MAX);
        dbl_(cat, entry, "blocking.shot_multiplier_min", Config.BLOCKING_SHOT_MULTIPLIER_MIN);
        bool_(cat, entry, "blocking.prevent_shooting_underwater", Config.PREVENT_SHOOTING_UNDERWATER);
    }

    private void buildRefit(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "refit.pos_alter_enabled", Config.REFIT_POS_ALTER_ENABLED);
        dbl_(cat, entry, "refit.pos_alter_max", Config.REFIT_POS_ALTER_MAX);
        dbl_(cat, entry, "refit.pos_alter_min", Config.REFIT_POS_ALTER_MIN);
        bool_(cat, entry, "refit.hide_unavailable_default_slots", Config.HIDE_UNAVAILABLE_DEFAULT_SLOTS);
        enum_(cat, entry, "refit.virtual_attachments", Config.VIRTUAL_ATTACHMENTS);
        bool_(cat, entry, "refit.show_preset_buttons", Config.REFITSCREEN_SHOW_PRESET_BUTTONS);
        bool_(cat, entry, "refit.show_search_box", Config.REFITSCREEN_SHOW_SEARCH_BOX);
        bool_(cat, entry, "refit.show_recolor_button", Config.REFITSCREEN_SHOW_RECOLOR_BUTTON);
        bool_(cat, entry, "refit.attachment_property_preview", Config.REFITSCREEN_ATTACHMENT_PROPERTY_PREVIEW);
        dbl_(cat, entry, "refit.slot_size", Config.REFIT_SLOT_SIZE);
        int_(cat, entry, "refit.toast_duration_ms", Config.REFIT_TOAST_DURATION_MS);
        int_(cat, entry, "refit.toast_fade_ms", Config.REFIT_TOAST_FADE_MS);
        dbl_(cat, entry, "refit.view_zoom_min", Config.REFIT_VIEW_ZOOM_MIN);
        dbl_(cat, entry, "refit.view_zoom_max", Config.REFIT_VIEW_ZOOM_MAX);
        dbl_(cat, entry, "refit.button_opacity", Config.REFIT_BUTTON_OPACITY);
        int_(cat, entry, "refit.point_default_consume", Config.REFIT_POINT_DEFAULT_CONSUME);
        dbl_(cat, entry, "refit.recolor_hue_weight", Config.RECOLOR_HUE_WEIGHT);
        dbl_(cat, entry, "refit.recolor_saturation_weight", Config.RECOLOR_SATURATION_WEIGHT);
        dbl_(cat, entry, "refit.recolor_lightness_weight", Config.RECOLOR_LIGHTNESS_WEIGHT);
    }

    private void buildAutoCraft(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "auto_craft.enabled", Config.AUTO_CRAFT_ENABLED);
        dbl_(cat, entry, "auto_craft.base_seconds", Config.AUTO_CRAFT_BASE_SECONDS);
        dbl_(cat, entry, "auto_craft.seconds_per_type", Config.AUTO_CRAFT_SECONDS_PER_TYPE);
        dbl_(cat, entry, "auto_craft.seconds_per_item", Config.AUTO_CRAFT_SECONDS_PER_ITEM);
        dbl_(cat, entry, "auto_craft.cooldown_seconds", Config.AUTO_CRAFT_COOLDOWN_SECONDS);
        int_(cat, entry, "auto_craft.power_capacity", Config.GUN_SMITH_TABLE_POWER_MAX);
        int_(cat, entry, "auto_craft.auto_consumption", Config.GUN_SMITH_TABLE_AUTO_CONSUMPTION);
    }

    private void buildCompat(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "compat.create_contraption_bullet_collision", Config.CREATE_CONTRAPTION_BULLET_COLLISION);
        bool_(cat, entry, "compat.disable_arcana_magnification_for_sight", Config.DISABLE_ARCANA_MAGNIFICATION_FOR_SIGHT);
        bool_(cat, entry, "compat.parcool_slide_as_move_inaccuracy", Config.PARCOOL_SLIDE_AS_MOVE_INACCURACY);
        bool_(cat, entry, "compat.disable_parcool_charge_jump_animation", Config.DISABLE_PARCOOL_CHARGE_JUMP_ANIMATION);
        bool_(cat, entry, "compat.prevent_sprint_reengage_when_tilt", Config.PREVENT_SPRINT_REENGAGE_WHEN_TILT);
        bool_(cat, entry, "compat.auto_aim_when_peeking", Config.AUTO_AIM_WHEN_PEEKING);
        bool_(cat, entry, "compat.disable_tracking_after_penetration", Config.DISABLE_TRACKING_AFTER_PENETRATION);
        bool_(cat, entry, "compat.disable_ar_gui_item_batching", Config.DISABLE_AR_GUI_ITEM_BATCHING);
        dbl_(cat, entry, "compat.peek_headshot_height", Config.PEEK_HEADSHOT_HEIGHT);
        lst_(cat, entry, "compat.ammo_emc_blacklist", Config.AMMO_EMC_BLACKLIST);
        buildGunSpell(cat, entry);
        bool_(cat, entry, "compat.bullet_pierce_glass", Config.BULLET_PIERCE_GLASS);
        bool_(cat, entry, "compat.ads_interrupt_sprint", Config.ADS_INTERRUPT_SPRINT);
        bool_(cat, entry, "compat.piglin_barter_enabled", Config.PIGLIN_BARTER_ENABLED);
        bool_(cat, entry, "compat.disable_hitboxes", Config.DISABLE_HITBOXES);
        bool_(cat, entry, "compat.metal_impact_effects", Config.METAL_IMPACT_EFFECTS_ENABLED);
        bool_(cat, entry, "compat.gun_challenges", Config.GUN_CHALLENGES_ENABLED);
        bool_(cat, entry, "compat.auto_grip_hand", Config.AUTO_GRIP_HAND);
        bool_(cat, entry, "compat.gun_translucent_render", Config.GUN_TRANSLUCENT_RENDER);
        sub(cat, entry, "third_person", e -> {
            bool_(e, entry, "compat.disable_third_person", Config.DISABLE_THIRD_PERSON);
            bool_(e, entry, "compat.shoulder_view", Config.SHOULDER_VIEW_ENABLED);
            bool_(e, entry, "compat.third_person_ads", Config.THIRD_PERSON_ADS_ENABLED);
            bool_(e, entry, "compat.third_person_animation_tracking", Config.THIRD_PERSON_ANIMATION_TRACKING);
            int_(e, entry, "compat.third_person_animation_tracking_distance", Config.THIRD_PERSON_ANIMATION_TRACKING_DISTANCE);
            lst_(e, entry, "compat.third_person_animation_tracking_blacklist", Config.THIRD_PERSON_ANIMATION_TRACKING_BLACKLIST);
        });
        sub(cat, entry, "gun_pack", e -> {
            int_(e, entry, "compat.gun_pack.button_offset_x", Config.GUN_PACK_BUTTON_OFFSET_X);
            int_(e, entry, "compat.gun_pack.button_offset_y", Config.GUN_PACK_BUTTON_OFFSET_Y);
            int_(e, entry, "compat.gun_pack.button_size", Config.GUN_PACK_BUTTON_SIZE);
        });
    }

    private void buildEnchantment(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "enchantment.enabled", Config.GUN_ENCHANTMENT_ENABLED);
        int_(cat, entry, "enchantment.value", Config.GUN_ENCHANTMENT_VALUE);
        bool_(cat, entry, "enchantment.ignore_conflict", Config.GUN_ENCHANT_IGNORE_CONFLICT);

        sub(cat, entry, "general", e -> {
            dbl_(e, entry, "enchantment.power_bullet_mult", Config.ENCH_POWER_BULLET_MULT);
            dbl_(e, entry, "enchantment.smite_bullet_mult", Config.ENCH_SMITE_BULLET_MULT);
            dbl_(e, entry, "enchantment.bane_bullet_mult", Config.ENCH_BANE_BULLET_MULT);
            dbl_(e, entry, "enchantment.impaling_bullet_mult", Config.ENCH_IMPALING_BULLET_MULT);
            int_(e, entry, "enchantment.flame_ignite_ticks", Config.ENCH_FLAME_IGNITE_TICKS);
            int_(e, entry, "enchantment.pierce_per_level", Config.ENCH_PIERCE_PER_LEVEL);
            dbl_(e, entry, "enchantment.unbreaking_no_consume_chance", Config.ENCH_UNBREAKING_NO_CONSUME_CHANCE);
            int_(e, entry, "enchantment.mending_ammo_per_kill", Config.ENCH_MENDING_AMMO_PER_KILL);
            dbl_(e, entry, "enchantment.sharpness_melee_damage", Config.ENCH_SHARPNESS_MELEE_DAMAGE);
            dbl_(e, entry, "enchantment.sweeping_distance_mult", Config.ENCH_SWEEPING_DISTANCE_MULT);
            int_(e, entry, "enchantment.fire_aspect_melee_ticks", Config.ENCH_FIRE_ASPECT_MELEE_TICKS);
            dbl_(e, entry, "enchantment.quick_charge_time_reduction", Config.ENCH_QUICK_CHARGE_TIME_REDUCTION);
            dbl_(e, entry, "enchantment.fortune_headshot_chance_percent_per_level", Config.ENCH_FORTUNE_HEADSHOT_CHANCE_PERCENT_PER_LEVEL);
        });
        sub(cat, entry, "punch", e -> {
            dbl_(e, entry, "enchantment.punch_bullet_knockback_mult", Config.ENCH_PUNCH_BULLET_KNOCKBACK_MULT);
            dbl_(e, entry, "enchantment.punch_bullet_knockback_flat", Config.ENCH_PUNCH_BULLET_KNOCKBACK_FLAT);
        });
        sub(cat, entry, "knockback", e -> {
            dbl_(e, entry, "enchantment.knockback_melee_mult", Config.ENCH_KNOCKBACK_MELEE_MULT);
            dbl_(e, entry, "enchantment.knockback_melee_flat", Config.ENCH_KNOCKBACK_MELEE_FLAT);
        });
        sub(cat, entry, "channeling", e -> {
            int_(e, entry, "enchantment.cooldown_ms", Config.ENCH_STEAL_LIGHTNING_COOLDOWN_MS);
            dbl_(e, entry, "enchantment.channeling_trigger_chance", Config.ENCH_CHANNELING_TRIGGER_CHANCE);
            bool_(e, entry, "enchantment.channeling_only_thunder", Config.ENCH_CHANNELING_ONLY_THUNDER);
        });
        sub(cat, entry, "loyalty", e -> {
            int_(e, entry, "enchantment.loyalty_range_per_level", Config.ENCH_LOYALTY_RANGE_PER_LEVEL);
            int_(e, entry, "enchantment.loyalty_angle_per_level", Config.ENCH_LOYALTY_ANGLE_PER_LEVEL);
        });
        sub(cat, entry, "multishot", e -> {
            int_(e, entry, "enchantment.multishot_extra_count", Config.ENCH_MULTISHOT_EXTRA_COUNT);
            dbl_(e, entry, "enchantment.multishot_trigger_chance", Config.ENCH_MULTISHOT_TRIGGER_CHANCE);
            dbl_(e, entry, "enchantment.multishot_spread_angle", Config.ENCH_MULTISHOT_SPREAD_ANGLE);
            int_(e, entry, "enchantment.cooldown_ms", Config.ENCH_MULTISHOT_COOLDOWN_MS);
        });
        sub(cat, entry, "riptide", e -> {
            dbl_(e, entry, "enchantment.riptide_speed_mult", Config.ENCH_RIPTIDE_SPEED_MULT);
            dbl_(e, entry, "enchantment.riptide_damage_mult", Config.ENCH_RIPTIDE_DAMAGE_MULT);
        });
        sub(cat, entry, "efficiency", e -> {
            dbl_(e, entry, "enchantment.efficiency_fire_rate_percent_per_level", Config.ENCH_EFFICIENCY_FIRE_RATE_PERCENT_PER_LEVEL);
            dbl_(e, entry, "enchantment.efficiency_bolt_time_reduction_percent_per_level", Config.ENCH_EFFICIENCY_BOLT_TIME_REDUCTION_PERCENT_PER_LEVEL);
        });
        sub(cat, entry, "overload", e -> {
            dbl_(e, entry, "enchantment.damage_percent_per_level", Config.ENCH_OVERLOAD_DAMAGE_PERCENT);
            int_(e, entry, "enchantment.max_level", Config.ENCH_OVERLOAD_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_OVERLOAD_ANVIL_MULT);
        });
        sub(cat, entry, "annihilation", e -> {
            dbl_(e, entry, "enchantment.annihilation_damage_percent", Config.ENCH_ANNIHILATION_DAMAGE_PERCENT);
            int_(e, entry, "enchantment.max_level", Config.ENCH_ANNIHILATION_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_ANNIHILATION_ANVIL_MULT);
        });
        sub(cat, entry, "stability", e -> {
            dbl_(e, entry, "enchantment.stability_recoil_reduction_per_level", Config.ENCH_STABILITY_RECOIL_REDUCTION_PER_LEVEL);
            int_(e, entry, "enchantment.max_level", Config.ENCH_STABILITY_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_STABILITY_ANVIL_MULT);
        });
        sub(cat, entry, "anti_gravity", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_ANTIGRAVITY_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_ANTIGRAVITY_ANVIL_MULT);
        });
        sub(cat, entry, "electromagnetic_coil", e -> {
            dbl_(e, entry, "enchantment.coil_speed_percent", Config.ENCH_COIL_SPEED_PERCENT);
            dbl_(e, entry, "enchantment.coil_spread_reduction_percent", Config.ENCH_COIL_SPREAD_REDUCTION_PERCENT);
            dbl_(e, entry, "enchantment.coil_lightning_chance_percent", Config.ENCH_COIL_LIGHTNING_CHANCE_PERCENT);
            dbl_(e, entry, "enchantment.coil_lightning_damage_per_level", Config.ENCH_COIL_LIGHTNING_DAMAGE_PER_LEVEL);
            int_(e, entry, "enchantment.max_level", Config.ENCH_COIL_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_COIL_ANVIL_MULT);
        });
        sub(cat, entry, "standard_ammo", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_STANDARD_AMMO_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_STANDARD_AMMO_ANVIL_MULT);
        });
        sub(cat, entry, "neurotoxin", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_NEUROTOXIN_MAX_LEVEL);
            dbl_(e, entry, "enchantment.trigger_chance_percent_per_level", Config.ENCH_NEUROTOXIN_TRIGGER_CHANCE_PERCENT_PER_LEVEL);
            int_(e, entry, "enchantment.effect_duration_ticks", Config.ENCH_NEUROTOXIN_DURATION_TICKS);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_NEUROTOXIN_ANVIL_MULT);
        });
        sub(cat, entry, "chain_explosion", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_CHAIN_EXPLOSION_MAX_LEVEL);
            dbl_(e, entry, "enchantment.chain_explosion_base_chance_percent", Config.ENCH_CHAIN_EXPLOSION_BASE_CHANCE_PERCENT);
            dbl_(e, entry, "enchantment.trigger_chance_percent_per_level", Config.ENCH_CHAIN_EXPLOSION_CHANCE_PERCENT_PER_LEVEL);
            dbl_(e, entry, "enchantment.chain_explosion_radius_min", Config.ENCH_CHAIN_EXPLOSION_RADIUS_MIN);
            dbl_(e, entry, "enchantment.chain_explosion_radius_scale_per_level", Config.ENCH_CHAIN_EXPLOSION_RADIUS_SCALE_PER_LEVEL);
            dbl_(e, entry, "enchantment.chain_explosion_damage_base", Config.ENCH_CHAIN_EXPLOSION_DAMAGE_BASE);
            dbl_(e, entry, "enchantment.chain_explosion_damage_scale_per_level", Config.ENCH_CHAIN_EXPLOSION_DAMAGE_SCALE_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_CHAIN_EXPLOSION_ANVIL_MULT);
        });
        sub(cat, entry, "preemptive_strike", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_PREEMPTIVE_STRIKE_MAX_LEVEL);
            dbl_(e, entry, "enchantment.damage_percent_per_level", Config.ENCH_PREEMPTIVE_STRIKE_DAMAGE_PERCENT_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_PREEMPTIVE_STRIKE_ANVIL_MULT);
        });
        sub(cat, entry, "collector", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_COLLECTOR_MAX_LEVEL);
            dbl_(e, entry, "enchantment.collector_damage_percent_per_level", Config.ENCH_COLLECTOR_DAMAGE_PERCENT_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_COLLECTOR_ANVIL_MULT);
        });
        sub(cat, entry, "explosion_expert", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_EXPLOSION_EXPERT_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_EXPLOSION_EXPERT_ANVIL_MULT);
        });
        sub(cat, entry, "life_leech", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_LIFE_LEECH_MAX_LEVEL);
            dbl_(e, entry, "enchantment.life_leech_heal_percent_per_level", Config.ENCH_LIFE_LEECH_HEAL_PERCENT_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_LIFE_LEECH_ANVIL_MULT);
        });
        sub(cat, entry, "sniper_elite", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_SNIPER_ELITE_MAX_LEVEL);
            dbl_(e, entry, "enchantment.sniper_elite_headshot_percent_per_level", Config.ENCH_SNIPER_ELITE_HEADSHOT_PERCENT_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_SNIPER_ELITE_ANVIL_MULT);
        });
        sub(cat, entry, "pandora_paradox", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_PANDORA_PARADOX_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_PANDORA_PARADOX_ANVIL_MULT);
        });
        sub(cat, entry, "smart_scope", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_SMART_SCOPE_MAX_LEVEL);
            dbl_(e, entry, "enchantment.smart_scope_max_distance", Config.ENCH_SMART_SCOPE_MAX_DISTANCE);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_SMART_SCOPE_ANVIL_MULT);
        });
        sub(cat, entry, "deep_learning", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_DEEP_LEARNING_MAX_LEVEL);
            dbl_(e, entry, "enchantment.deep_learning_damage_percent_per_gun_level_per_level", Config.ENCH_DEEP_LEARNING_DAMAGE_PERCENT_PER_GUN_LEVEL_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_DEEP_LEARNING_ANVIL_MULT);
        });
        sub(cat, entry, "equalizer", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_EQUALIZER_MAX_LEVEL);
            dbl_(e, entry, "enchantment.trigger_chance_percent_per_level", Config.ENCH_EQUALIZER_TRIGGER_CHANCE_PERCENT_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_EQUALIZER_ANVIL_MULT);
        });
        sub(cat, entry, "random", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_RANDOM_MAX_LEVEL);
            dbl_(e, entry, "enchantment.trigger_chance_percent_per_level", Config.ENCH_RANDOM_EFFECT_CHANCE_PERCENT_PER_LEVEL);
            int_(e, entry, "enchantment.effect_duration_ticks", Config.ENCH_RANDOM_EFFECT_DURATION_TICKS);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_RANDOM_ANVIL_MULT);
        });
        sub(cat, entry, "decapitation", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_DECAPITATION_MAX_LEVEL);
            dbl_(e, entry, "enchantment.decapitation_headshot_bonus_percent_per_level", Config.ENCH_DECAPITATION_HEADSHOT_BONUS_PERCENT_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_DECAPITATION_ANVIL_MULT);
        });
        sub(cat, entry, "charge", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_CHARGE_MAX_LEVEL);
            dbl_(e, entry, "enchantment.charge_damage_percent_per_speed_per_level", Config.ENCH_CHARGE_DAMAGE_PERCENT_PER_SPEED_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_CHARGE_ANVIL_MULT);
        });
        sub(cat, entry, "abyssgazer", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_ABYSSGAZER_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_ABYSSGAZER_ANVIL_MULT);
        });
        sub(cat, entry, "double_shot", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_DOUBLE_SHOT_MAX_LEVEL);
            dbl_(e, entry, "enchantment.double_shot_chance_per_level", Config.ENCH_DOUBLE_SHOT_CHANCE_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_DOUBLE_SHOT_ANVIL_MULT);
        });
        sub(cat, entry, "focused_ammo", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_FOCUSED_AMMO_MAX_LEVEL);
            dbl_(e, entry, "enchantment.focused_ammo_damage_mult_per_level", Config.ENCH_FOCUSED_AMMO_DAMAGE_MULT_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_FOCUSED_AMMO_ANVIL_MULT);
        });
        sub(cat, entry, "arcana_eden", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_ARCANA_EDEN_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_ARCANA_EDEN_ANVIL_MULT);
        });
        sub(cat, entry, "patience", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_PATIENCE_MAX_LEVEL);
            int_(e, entry, "enchantment.patience_delay_ms", Config.ENCH_PATIENCE_DELAY_MS);
            dbl_(e, entry, "enchantment.patience_damage_percent_per_tick_per_level", Config.ENCH_PATIENCE_DAMAGE_PERCENT_PER_TICK_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_PATIENCE_ANVIL_MULT);
        });
        sub(cat, entry, "scarlet_death", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_SCARLET_DEATH_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_SCARLET_DEATH_ANVIL_MULT);
        });
        sub(cat, entry, "tokonagi", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_TOKONAGI_MAX_LEVEL);
            dbl_(e, entry, "enchantment.tokonagi_ticks_per_damage", Config.ENCH_TOKONAGI_TICKS_PER_DAMAGE);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_TOKONAGI_ANVIL_MULT);
        });
        sub(cat, entry, "ember", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_EMBER_MAX_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_EMBER_ANVIL_MULT);
        });
        sub(cat, entry, "poised", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_POISED_MAX_LEVEL);
            dbl_(e, entry, "enchantment.poised_reduction_percent_per_level", Config.ENCH_POISED_REDUCTION_PERCENT_PER_LEVEL);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_POISED_ANVIL_MULT);
        });
        sub(cat, entry, "seal_flare", e -> {
            int_(e, entry, "enchantment.max_level", Config.ENCH_SEAL_FLARE_MAX_LEVEL);
            dbl_(e, entry, "enchantment.seal_flare_damage_percent_per_heat_per_level", Config.ENCH_SEAL_FLARE_DAMAGE_PERCENT_PER_HEAT_PER_LEVEL);
            dbl_(e, entry, "enchantment.seal_flare_heat_threshold_percent", Config.ENCH_SEAL_FLARE_HEAT_THRESHOLD_PERCENT);
            dbl_(e, entry, "enchantment.seal_flare_min_fire_rate_percent", Config.ENCH_SEAL_FLARE_MIN_FIRE_RATE_PERCENT);
            int_(e, entry, "enchantment.seal_flare_ignite_ticks", Config.ENCH_SEAL_FLARE_IGNITE_TICKS);
            int_(e, entry, "enchantment.anvil_mult", Config.ENCH_SEAL_FLARE_ANVIL_MULT);
        });
    }

    private interface EntryAdder {
        void add(List<AbstractConfigListEntry> entries);
    }

    private void sub(ConfigCategory cat, ConfigEntryBuilder entry, String slug, EntryAdder adder) {
        sub(cat, entry, slug, false, adder);
    }

    private void sub(ConfigCategory cat, ConfigEntryBuilder entry, String slug, boolean expanded, EntryAdder adder) {
        List<AbstractConfigListEntry> entries = new ArrayList<>();
        adder.add(entries);
        cat.addEntry(resettableGroup(cat(slug), entries, expanded));
    }

    private void sub(List<AbstractConfigListEntry> target, ConfigEntryBuilder entry, String slug,
                            EntryAdder adder) {
        List<AbstractConfigListEntry> entries = new ArrayList<>();
        adder.add(entries);
        target.add(resettableGroup(cat(slug), entries, false));
    }

    private ResettableSubCategoryEntry resettableGroup(Component title, List<AbstractConfigListEntry> entries,
                                                     boolean expanded) {
        return new ResettableSubCategoryEntry(title, entries, expanded,
                () -> hasResettableChanges(entries), () -> reset(entries));
    }

    private void bool_(ConfigCategory cat, ConfigEntryBuilder entry, String slug, ForgeConfigSpec.BooleanValue value) {
        cat.addEntry(booleanField(entry, slug, value));
    }

    private void bool_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                       ForgeConfigSpec.BooleanValue value) {
        entries.add(booleanField(entry, slug, value));
    }

    private BooleanListEntry booleanField(ConfigEntryBuilder entry, String slug, ForgeConfigSpec.BooleanValue value) {
        return configure(entry.startBooleanToggle(label(slug, value), value.get())
                .setDefaultValue(value.getDefault())
                .setSaveConsumer(next -> stage(value, next))
                .build(), slug, value);
    }

    private void dbl_(ConfigCategory cat, ConfigEntryBuilder entry, String slug, ForgeConfigSpec.DoubleValue value) {
        cat.addEntry(doubleField(slug, value));
    }

    private void dbl_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                      ForgeConfigSpec.DoubleValue value) {
        entries.add(doubleField(slug, value));
    }

    private AbstractConfigListEntry<?> doubleField(String slug, ForgeConfigSpec.DoubleValue value) {
        return configure(ConfigNumericEntry.decimal(label(slug, value), value.get(), value.getDefault(),
                next -> stage(value, next)), slug, value);
    }

    private void int_(ConfigCategory cat, ConfigEntryBuilder entry, String slug, ForgeConfigSpec.IntValue value) {
        cat.addEntry(integerField(slug, value));
    }

    private void int_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                      ForgeConfigSpec.IntValue value) {
        entries.add(integerField(slug, value));
    }

    private AbstractConfigListEntry<?> integerField(String slug, ForgeConfigSpec.IntValue value) {
        return configure(ConfigNumericEntry.integer(label(slug, value), value.get(), value.getDefault(),
                next -> stage(value, next), () -> thresholdWarning(slug, fields.get(value))), slug, value);
    }

    private void intSlider_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                            ForgeConfigSpec.IntValue value, int min, int max) {
        entries.add(configure(entry.startIntSlider(label(slug, value), value.get(), min, max)
                .setDefaultValue(value.getDefault())
                .setSaveConsumer(next -> stage(value, next))
                .build(), slug, value));
    }

    private void str_(ConfigCategory cat, ConfigEntryBuilder entry, String slug, ForgeConfigSpec.ConfigValue<String> value) {
        cat.addEntry(configure(entry.startStrField(label(slug, value), value.get())
                .setDefaultValue(value.getDefault())
                .setSaveConsumer(next -> stage(value, next))
                .build(), slug, value));
    }

    private void spreadBlendSelector(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                                     ForgeConfigSpec.ConfigValue<String> value) {
        entries.add(configure(entry.startSelector(label(slug, value),
                        new String[]{"false", "addend", "multiplier", "percent"},
                        com.ssscript.taczfixes.common.util.SpreadBlend.normalized(value.get()))
                .setDefaultValue(com.ssscript.taczfixes.common.util.SpreadBlend.defaultMode())
                .setSaveConsumer(next -> stage(value, com.ssscript.taczfixes.common.util.SpreadBlend.normalized(next)))
                .build(), slug, value));
    }

    private void lst_(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
                      ForgeConfigSpec.ConfigValue<List<? extends String>> value) {
        cat.addEntry(listField(entry, slug, value));
    }

    private void lst_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                      ForgeConfigSpec.ConfigValue<List<? extends String>> value) {
        entries.add(listField(entry, slug, value));
    }

    private AbstractConfigListEntry<?> listField(ConfigEntryBuilder entry, String slug,
                                                  ForgeConfigSpec.ConfigValue<List<? extends String>> value) {
        return configure(entry.startStrList(label(slug, value), new ArrayList<>(value.get()))
                .setDefaultValue(new ArrayList<>(value.getDefault()))
                .setSaveConsumer(next -> stage(value, next))
                .build(), slug, value);
    }

    private Component label(String slug, ForgeConfigSpec.ConfigValue<?> value) {
        var label = entry(slug).copy();
        if (ConfigSync.isServerControlled(value)) {
            label.append(ui("server_controlled").copy().withStyle(ChatFormatting.GRAY));
        }
        String mod = compatMod(slug);
        Component unit = unit(slug);
        if (unit != null) {
            label.append(ui("unit", unit));
        }
        if (mod != null) {
            boolean installed = CompatStatus.installedVersion(mod) != null;
            if (!GUN_SPELL_MOD_ID.equals(mod)) {
                appendModStatus(label, installed);
            } else if (!installed) {
                label.withStyle(ChatFormatting.GRAY);
            }
        }
        return label;
    }

    private void appendModStatus(MutableComponent label, boolean installed) {
        label.append(ui(installed ? "mod_installed" : "mod_missing")
                .copy().withStyle(installed ? ChatFormatting.DARK_GREEN : ChatFormatting.GRAY));
        if (!installed) {
            label.withStyle(ChatFormatting.GRAY);
        }
    }

    private Component modStatusTooltip(String mod, String version) {
        String name = GUN_SPELL_MOD_ID.equals(mod) ? GUN_SPELL_MOD_NAME : mod;
        return version == null ? ui("compat_missing", name) : ui("compat_installed", name, version);
    }

    private <E extends AbstractConfigListEntry<?>> E configure(E field, String slug, ForgeConfigSpec.ConfigValue<?> value) {
        fields.put(value, field);
        var owner = findSpec(value);
        ForgeConfigSpec.ValueSpec spec = owner == null ? null : owner.getValue().getSpec().get(value.getPath());
        var range = spec == null ? null : spec.getRange();
        String mod = compatMod(slug);
        String version = mod == null ? null : CompatStatus.installedVersion(mod);
        boolean modAvailable = mod == null || version != null;
        if (!modAvailable) {
            missingDependencies.add(value);
        }
        String prerequisite = prerequisite(slug);
        Requirement requirement = () -> modAvailable && !ConfigSync.isServerControlled(value) && enabled(prerequisite);
        field.setRequirement(requirement);
        resetRequirements.put(field, requirement);
        field.setEditable(modAvailable && !ConfigSync.isServerControlled(value));
        if (spec != null) {
            field.setErrorSupplier(() -> {
                if (!modAvailable || ConfigSync.isServerControlled(value) || field.getError().isPresent()) {
                    return Optional.empty();
                }
                Object candidate = field.getValue();
                if ((candidate instanceof Double number && !Double.isFinite(number)) || !spec.test(candidate)) {
                    return Optional.of(range == null ? ui("invalid_value") : ui("invalid_range", range.getMin(), range.getMax()));
                }
                return Optional.empty();
            });
        }
        if (field instanceof TooltipListEntry<?> tooltipField) {
            List<Component> tips = new ArrayList<>();
            if (mod != null) {
                tips.add(modStatusTooltip(mod, version));
            }
            if (prerequisite != null) {
                tips.add(ui("requires", entry(prerequisite)));
            }
            if (slug.equals("fire_noise.sound_proofing_filter_strength")) {
                tips.add(ui("sound_proofing_hint"));
            }
            if (slug.equals("fire_noise.max")) {
                tips.add(ui("noise_zero_hint"));
            }
            if (slug.equals("fire_noise.suppressor_multiplier")) {
                tips.add(ui("suppressor_noise_hint"));
            }
            tooltipField.setTooltipSupplier(() -> {
                List<Component> current = new ArrayList<>(tips);
                if (ConfigSync.isServerControlled(value)) {
                    current.add(ui("server_hint"));
                }
                thresholdWarning(slug, field).ifPresent(current::add);
                field.getConfigError().ifPresent(current::add);
                return current.isEmpty() ? Optional.empty() : Optional.of(current.toArray(Component[]::new));
            });
        }
        return field;
    }

    private Map.Entry<String, ForgeConfigSpec> findSpec(ForgeConfigSpec.ConfigValue<?> value) {
        var known = owners.get(value);
        if (known != null) return known;
        var owner = Config.findSpec(value);
        if (owner != null) {
            owners.put(value, owner);
        }
        return owner;
    }

    private Optional<Component> thresholdWarning(String slug, AbstractConfigListEntry<?> field) {
        if ((slug.equals("fire_noise.filter_threshold") || slug.equals("fire_noise.tinnitus_threshold"))
                && field != null && field.getConfigError().isEmpty()
                && field.getValue() instanceof Integer threshold && draft(Config.FIRE_NOISE_MAX) <= threshold) {
            return Optional.of(ui("noise_threshold_hint").copy().withStyle(ChatFormatting.GOLD));
        }
        return Optional.empty();
    }

    private String compatMod(String slug) {
        if (slug.startsWith("gun_spell.")) {
            return GUN_SPELL_MOD_ID;
        }
        return switch (slug) {
            case "compat.create_contraption_bullet_collision" -> "create";
            case "compat.disable_arcana_magnification_for_sight" -> "taczexpands";
            case "compat.parcool_slide_as_move_inaccuracy", "compat.disable_parcool_charge_jump_animation",
                    "stamina.parcool_consumption_multiplier", "stamina.slide_cost" -> "parcool";
            case "compat.ammo_emc_blacklist" -> "projecte";
            case "compat.disable_ar_gui_item_batching" -> "acceleratedrendering";
            case "compat.disable_tracking_after_penetration", "enchantment.loyalty_range_per_level",
                    "enchantment.loyalty_angle_per_level" -> "gunsmithlib";
            case "aiming_stamina.lr_melee_light_cost", "aiming_stamina.lr_melee_heavy_cost" -> "lrtactical";
            case "compat.peek_headshot_height", "compat.auto_aim_when_peeking" -> "gd656peek";
            case "compat.prevent_sprint_reengage_when_tilt" -> "tacztweaks";
            default -> null;
        };
    }

    private String prerequisite(String slug) {
        if (slug.startsWith("blind_fire.") && !slug.equals("blind_fire.enabled")) {
            return "blind_fire.enabled";
        }
        if (slug.startsWith("visual_effect.bloom_")) {
            return slug.equals("visual_effect.bloom_wide_strength") ? "visual_effect.bloom_wide" : "visual_effect.bloom";
        }
        if (slug.startsWith("visual_effect.ssr_")) {
            return "visual_effect.ssr";
        }
        return switch (slug) {
            case "visual_effect.third_person_reflections", "visual_effect.reflection_strength",
                    "visual_effect.glare_strength", "visual_effect.env_strength",
                    "visual_effect.anisotropy", "visual_effect.wet_detail" -> "visual_effect.enabled";
            case "visual_effect.gun_barrel_heat_per_shot", "visual_effect.gun_barrel_heat_decay_per_tick"
                    -> "visual_effect.gun_barrel_heat";
            case "visual_effect.default_roughness", "visual_effect.default_metal", "visual_effect.default_reflection" -> "visual_effect.fallback_material";
            case "aim_blur.strength", "aim_blur.focus_transition" -> "aim_blur.enabled";
            case "compat.third_person_animation_tracking_distance", "compat.third_person_animation_tracking_blacklist"
                    -> "compat.third_person_animation_tracking";
            case "recoil_modifier.factor", "recoil_modifier.pause_factor_pitch", "recoil_modifier.pause_factor_yaw",
                    "recoil_modifier.disabled_guns" -> "recoil_modifier.enabled";
            default -> null;
        };
    }

    private boolean enabled(String prerequisite) {
        if (prerequisite == null) {
            return true;
        }
        return switch (prerequisite) {
            case "visual_effect.enabled" -> draft(Config.PBR_ENABLED);
            case "visual_effect.gun_barrel_heat" -> draft(Config.GUN_BARREL_HEAT);
            case "visual_effect.bloom" -> draft(Config.PBR_BLOOM);
            case "visual_effect.bloom_wide" -> draft(Config.PBR_BLOOM) && draft(Config.PBR_BLOOM_WIDE);
            case "visual_effect.ssr" -> draft(Config.PBR_SSR);
            case "visual_effect.fallback_material" -> draft(Config.PBR_FALLBACK_MATERIAL);
            case "aim_blur.enabled" -> draft(Config.AIM_BLUR_ENABLED);
            case "blind_fire.enabled" -> draft(Config.BLIND_FIRE_ENABLED);
            case "compat.third_person_animation_tracking" -> draft(Config.THIRD_PERSON_ANIMATION_TRACKING);
            case "recoil_modifier.enabled" -> draft(Config.RECOIL_FIRE_RATE_REDUCTION_ENABLED);
            default -> true;
        };
    }

    private Component unit(String slug) {
        if (slug.startsWith("suppression.") && slug.endsWith("_ms")) {
            return ui("milliseconds");
        }
        if (slug.startsWith("auto_craft.") && slug.endsWith("_seconds")) {
            return ui("seconds");
        }
        if (slug.equals("suppression.detection_range") || slug.equals("compat.third_person_animation_tracking_distance")) {
            return ui("blocks");
        }
        if (slug.startsWith("fire_noise.decay_per_tick_")) {
            return ui("per_tick");
        }
        if (slug.equals("visual_effect.bloom_resolution")
                || slug.startsWith("recoil_modifier.pause_factor_") || slug.equals("recoil_modifier.factor")) {
            return ui("multiplier");
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private <T> T draft(ForgeConfigSpec.ConfigValue<T> value) {
        AbstractConfigListEntry<?> field = fields.get(value);
        return field == null || ConfigSync.isServerControlled(value) || field.getConfigError().isPresent()
                ? value.get() : (T) field.getValue();
    }

    private void reset(List<AbstractConfigListEntry> entries) {
        for (AbstractConfigListEntry<?> field : entries) {
            if (field instanceof me.shedaniel.clothconfig2.gui.entries.SubCategoryListEntry group) {
                reset(group.getValue());
            } else if (hasResettableField(field)) {
                field.getDefaultValue().ifPresent(value -> resetField(field, value));
            }
        }
    }

    private boolean hasResettableChanges(List<AbstractConfigListEntry> entries) {
        for (AbstractConfigListEntry<?> field : entries) {
            if (field instanceof me.shedaniel.clothconfig2.gui.entries.SubCategoryListEntry group) {
                if (hasResettableChanges(group.getValue())) {
                    return true;
                }
            } else if (hasResettableField(field)
                    && !Objects.equals(field.getValue(), field.getDefaultValue().orElse(null))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasResettableField(AbstractConfigListEntry<?> field) {
        Requirement requirement = resetRequirements.get(field);
        return requirement != null && requirement.check() && field.getDefaultValue().isPresent()
                && fields.entrySet().stream().anyMatch(item -> item.getValue() == field
                        && !ConfigSync.isServerControlled(item.getKey())
                        && !missingDependencies.contains(item.getKey()));
    }

    private void resetField(AbstractConfigListEntry<?> field, Object defaultValue) {
        if (field.getValue().equals(defaultValue)) {
            return;
        }
        String resetLabel = Component.translatable("text.cloth-config.reset_value").getString();
        Optional<Button> resetButton = field.children().stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(button -> button.getMessage().getString().equals(resetLabel))
                .findFirst();
        if (resetButton.isPresent()) {
            resetButton.get().onPress();
            return;
        }
        if (field instanceof TextFieldListEntry<?> textField) {
            textField.setValue(defaultValue.toString());
        } else if (field instanceof IntegerSliderEntry slider && defaultValue instanceof Integer number) {
            slider.setValue(number);
        }
    }

    private <T> void stage(ForgeConfigSpec.ConfigValue<T> value, T next) {
        if (!missingDependencies.contains(value) && !ConfigSync.isServerControlled(value)
                && !Objects.equals(value.get(), next)) {
            pending.put(value, new ConfigChange<>(value, value.get(), next));
        } else {
            pending.remove(value);
        }
    }

    private void save() {
        if (pending.isEmpty()) {
            return;
        }
        try {
            var files = new LinkedHashMap<Map.Entry<String, ForgeConfigSpec>, List<ConfigChange<?>>>();
            for (ConfigChange<?> change : pending.values()) {
                var owner = findSpec(change.value());
                if (owner == null) {
                    throw new IllegalStateException("Missing config spec for " + change.value().getPath());
                }
                ForgeConfigSpec.ValueSpec spec = owner.getValue().getSpec().get(change.value().getPath());
                if (spec == null || !spec.test(change.next()) || ConfigSync.isServerControlled(change.value())) {
                    throw new IllegalStateException(owner.getKey() + ".toml / " + change.value().getPath());
                }
                files.computeIfAbsent(owner, key -> new ArrayList<>()).add(change.snapshot());
            }
            var written = new ArrayList<Map.Entry<String, ForgeConfigSpec>>();
            try {
                for (var file : files.entrySet()) {
                    saveFile(file.getKey(), file.getValue());
                    written.add(file.getKey());
                }
                pending.clear();
            } catch (RuntimeException failure) {
                // 保存中途失败，逆序回滚之前已提交的文件，并保留界面上的整批改动。
                List<String> failedRollback = new ArrayList<>();
                for (int index = written.size() - 1; index >= 0; index--) {
                    var owner = written.get(index);
                    try {
                        files.get(owner).forEach(ConfigChange::restore);
                        ConfigSync.saveFromConfigScreen(owner.getKey(), owner.getValue());
                    } catch (RuntimeException rollback) {
                        failure.addSuppressed(rollback);
                        failedRollback.add(owner.getKey() + ".toml");
                    }
                }
                if (!failedRollback.isEmpty()) throw new IllegalStateException(failure.getMessage()
                        + " / " + ui("rollback_failed", String.join(", ", failedRollback)).getString(), failure);
                throw failure;
            }
        } catch (RuntimeException error) {
            com.ssscript.taczfixes.TaczFixesMod.LOGGER.error("Failed to save settings", error);
            Minecraft minecraft = Minecraft.getInstance();
            String reason = Objects.toString(error.getLocalizedMessage(), error.getClass().getSimpleName());
            minecraft.tell(() -> minecraft.setScreen(new AlertScreen(() -> minecraft.setScreen(screen),
                    ui("save_failed"), ui("save_failed_reason", reason))));
        }
    }
    private record ConfigChange<T>(ForgeConfigSpec.ConfigValue<T> value, T original, T next) {
        ConfigChange<T> snapshot() {
            return new ConfigChange<>(value, value.get(), next);
        }

        void apply() {
            value.set(next);
        }

        void restore() {
            value.set(original);
        }
    }

    private void saveFile(Map.Entry<String, ForgeConfigSpec> owner, List<ConfigChange<?>> changes) {
        try {
            changes.forEach(ConfigChange::apply);
            ConfigSync.saveFromConfigScreen(owner.getKey(), owner.getValue());
        } catch (RuntimeException error) {
            for (ConfigChange<?> change : changes) {
                try {
                    change.restore();
                } catch (RuntimeException restoreError) {
                    error.addSuppressed(restoreError);
                }
            }
            throw new IllegalStateException(owner.getKey() + ".toml: "
                    + Objects.toString(error.getLocalizedMessage(), error.getClass().getSimpleName()), error);
        }
    }

    static Component ui(String key, Object... args) {
        return Component.translatable("config.taczfixes.ui." + key, args);
    }
}
