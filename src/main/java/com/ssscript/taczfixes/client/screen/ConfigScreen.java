package com.ssscript.taczfixes.client.screen;

import com.ssscript.taczfixes.common.config.Config;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;

public class ConfigScreen {
    public static Screen create(Screen parent) {
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable("config.taczfixes.title"))
                .setSavingRunnable(com.ssscript.taczfixes.common.config.ConfigSync::saveAllFromConfigScreen);
        ConfigEntryBuilder entry = builder.entryBuilder();
        buildVisualEffect(builder.getOrCreateCategory(cat("visual_effect")), entry);
        buildSuppression(builder.getOrCreateCategory(cat("suppression")), entry);
        buildGunLevel(builder.getOrCreateCategory(cat("gun_level")), entry);
        buildLimbDamage(builder.getOrCreateCategory(cat("limb_damage")), entry);
        buildRecoilModifier(builder.getOrCreateCategory(cat("recoil_modifier")), entry);
        buildInaccuracy(builder.getOrCreateCategory(cat("inaccuracy")), entry);
        buildRicochet(builder.getOrCreateCategory(cat("ricochet")), entry);
        buildDualWield(builder.getOrCreateCategory(cat("dual_wield")), entry);
        buildGunLight(builder.getOrCreateCategory(cat("gun_light")), entry);
        buildFireNoise(builder.getOrCreateCategory(cat("fire_noise")), entry);
        buildAimingStamina(builder.getOrCreateCategory(cat("aiming_stamina")), entry);
        buildStamina(builder.getOrCreateCategory(cat("stamina")), entry);
        buildDynamicCrosshair(builder.getOrCreateCategory(cat("dynamic_crosshair")), entry);
        buildBlocking(builder.getOrCreateCategory(cat("blocking")), entry);
        buildRefit(builder.getOrCreateCategory(cat("refit")), entry);
        buildAutoCraft(builder.getOrCreateCategory(cat("auto_craft")), entry);
        buildCompat(builder.getOrCreateCategory(cat("compat")), entry);
        buildEnchantment(builder.getOrCreateCategory(cat("enchantment")), entry);
        buildRecoilKnockback(builder.getOrCreateCategory(cat("recoil_knockback")), entry);
        buildGunSpell(builder.getOrCreateCategory(cat("gun_spell")), entry);
        buildSteplessZoom(builder.getOrCreateCategory(cat("stepless_zoom")), entry);
        return builder.build();
    }

    private static void buildVisualEffect(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "visual_effect.enabled", Config.PBR_ENABLED);
        dbl_(cat, entry, "visual_effect.reflection_strength", Config.PBR_REFLECTION);
        dbl_(cat, entry, "visual_effect.glare_strength", Config.PBR_GLARE_STRENGTH);
        dbl_(cat, entry, "visual_effect.emission_strength", Config.PBR_EMISSION);
        dbl_(cat, entry, "visual_effect.env_strength", Config.PBR_ENV_STRENGTH);
        dbl_(cat, entry, "visual_effect.anisotropy", Config.PBR_ANISOTROPY);
        dbl_(cat, entry, "visual_effect.metalness_boost", Config.PBR_METALNESS_BOOST);
        dbl_(cat, entry, "visual_effect.roughness_boost", Config.PBR_ROUGHNESS_BOOST);
        bool_(cat, entry, "visual_effect.ssr", Config.PBR_SSR);
        dbl_(cat, entry, "visual_effect.ssr_strength", Config.PBR_SSR_STRENGTH);
        intSlider_(cat, entry, "visual_effect.ssr_steps", Config.PBR_SSR_STEPS, 4, 64);
        bool_(cat, entry, "visual_effect.wet_detail", Config.PBR_WET_DETAIL);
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
            dbl_(e, entry, "aim_blur.range", Config.AIM_BLUR_RANGE);
            dbl_(e, entry, "aim_blur.strength", Config.AIM_BLUR_STRENGTH);
            dbl_(e, entry, "aim_blur.focus_transition", Config.AIM_BLUR_FOCUS_TRANSITION);
        });
        dbl_(cat, entry, "visual_effect.enchantment_glint_strength", Config.GUN_ENCHANT_GLINT_STRENGTH);
        bool_(cat, entry, "visual_effect.muzzle_after_smoke", Config.MUZZLE_AFTER_SMOKE);
    }

    private static void buildSuppression(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "suppression.enabled", Config.SUPPRESSION_ENABLED);
        dbl_(cat, entry, "suppression.detection_range", Config.SUPPRESSION_DETECTION_RANGE);
        bool_(cat, entry, "suppression.include_own_bullets", Config.SUPPRESSION_INCLUDE_OWN_BULLETS);
        dbl_(cat, entry, "suppression.exposure_strength", Config.SUPPRESSION_EXPOSURE_STRENGTH);
        int_(cat, entry, "suppression.exposure_duration_ms", Config.SUPPRESSION_EXPOSURE_DURATION_MS);
        dbl_(cat, entry, "suppression.blur_strength", Config.SUPPRESSION_BLUR_STRENGTH);
        dbl_(cat, entry, "suppression.blur_range", Config.SUPPRESSION_BLUR_RANGE);
        int_(cat, entry, "suppression.blur_duration_ms", Config.SUPPRESSION_BLUR_DURATION_MS);
        dbl_(cat, entry, "suppression.darken_strength", Config.SUPPRESSION_DARKEN_STRENGTH);
        dbl_(cat, entry, "suppression.darken_range", Config.SUPPRESSION_DARKEN_RANGE);
        int_(cat, entry, "suppression.darken_duration_ms", Config.SUPPRESSION_DARKEN_DURATION_MS);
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

    private static void buildDualWield(ConfigCategory cat, ConfigEntryBuilder entry) {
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
    }

    private static void buildStamina(ConfigCategory cat, ConfigEntryBuilder entry) {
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

    private static void buildAimingStamina(ConfigCategory cat, ConfigEntryBuilder entry) {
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
    private static <T extends Enum<T>> void enum_(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
                                                  ForgeConfigSpec.EnumValue<T> v,
                                                  java.util.function.Function<T, Component> nameProvider) {
        cat.addEntry(entry.startEnumSelector(entry(slug), v.get().getDeclaringClass(), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .setEnumNameProvider(e -> nameProvider.apply((T) e))
                .build());
    }

    private static <T extends Enum<T>> void enum_(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
                                                  ForgeConfigSpec.EnumValue<T> v) {
        cat.addEntry(entry.startEnumSelector(entry(slug), v.get().getDeclaringClass(), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    private static <T extends Enum<T>> void enum_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry,
                                                  String slug, ForgeConfigSpec.EnumValue<T> v) {
        entries.add(entry.startEnumSelector(entry(slug), v.get().getDeclaringClass(), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    private static Component cat(String slug) {
        return Component.translatable("config.taczfixes.category." + slug);
    }

    private static Component entry(String slug) {
        return Component.translatable("config.taczfixes.entry." + slug);
    }

    private static void buildGunLevel(ConfigCategory cat, ConfigEntryBuilder entry) {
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
    

    private static void buildLimbDamage(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "limb_damage.enabled", Config.LIMB_DAMAGE_ENABLED);
        bool_(cat, entry, "limb_damage.show_in_charts", Config.LIMB_DAMAGE_SHOW_IN_CHARTS);
        bool_(cat, entry, "limb_damage.crawl_hitbox_enabled", Config.CRAWL_HITBOX_ENABLED);
        bool_(cat, entry, "limb_damage.standing_hitbox_enabled", Config.STANDING_HITBOX_ENABLED);
        List<AbstractConfigListEntry> player = new ArrayList<>();
        dbl_(player, entry, "limb_damage.threshold_standing", Config.LIMB_THRESHOLD_STANDING);
        dbl_(player, entry, "limb_damage.threshold_sneaking", Config.LIMB_THRESHOLD_SNEAKING);
        dbl_(player, entry, "limb_damage.crawl_headshot_length", Config.CRAWL_HEADSHOT_LENGTH);
        cat.addEntry(entry.startSubCategory(cat("player"), player).build());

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
        cat.addEntry(entry.startSubCategory(cat("gun_types"), gunTypes).build());

        List<AbstractConfigListEntry> mobs = new ArrayList<>();
        bool_(mobs, entry, "limb_damage.living_entity_enabled", Config.LIVING_ENTITY_LIMB_ENABLED);
        dbl_(mobs, entry, "limb_damage.living_entity_threshold", Config.LIVING_ENTITY_LIMB_THRESHOLD);
        lst_(mobs, entry, "limb_damage.living_entity_excluded", Config.LIVING_ENTITY_LIMB_EXCLUDED);
        cat.addEntry(entry.startSubCategory(cat("mobs"), mobs).build());
    }

    private static void buildRecoilModifier(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "recoil_modifier.enabled", Config.RECOIL_FIRE_RATE_REDUCTION_ENABLED);
        int_(cat, entry, "recoil_modifier.window_ms", Config.RECOIL_FIRE_RATE_WINDOW);
        dbl_(cat, entry, "recoil_modifier.factor", Config.RECOIL_FIRE_RATE_FACTOR);
        dbl_(cat, entry, "recoil_modifier.pause_factor_pitch", Config.RECOIL_FIRE_RATE_PAUSE_FACTOR_PITCH);
        dbl_(cat, entry, "recoil_modifier.pause_factor_yaw", Config.RECOIL_FIRE_RATE_PAUSE_FACTOR_YAW);
        int_(cat, entry, "recoil_modifier.min_rpm", Config.RECOIL_FIRE_RATE_MIN_RPM);
        lst_(cat, entry, "recoil_modifier.disabled_guns", Config.RECOIL_FIRE_RATE_DISABLED_GUNS);
        bool_(cat, entry, "recoil_modifier.recoil_stacking", Config.RECOIL_STACKING);
    }

    private static void buildInaccuracy(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "inaccuracy.enabled", Config.SPREAD_RAMP_ENABLED);
        dbl_(cat, entry, "inaccuracy.ramp_increment", Config.SPREAD_RAMP_INCREMENT);
        dbl_(cat, entry, "inaccuracy.ramp_flat_increment", Config.SPREAD_RAMP_FLAT_INCREMENT);
        int_(cat, entry, "inaccuracy.ramp_max_stacks", Config.SPREAD_RAMP_MAX_STACKS);
        dbl_(cat, entry, "inaccuracy.ramp_decay", Config.SPREAD_RAMP_DECAY);
        dbl_(cat, entry, "inaccuracy.jump_default_multiplier", Config.JUMP_INACCURACY_DEFAULT_MULTIPLIER);
        dbl_(cat, entry, "inaccuracy.jump_default_speed", Config.JUMP_INACCURACY_DEFAULT_SPEED);
        spreadBlendSelector(cat, entry, "inaccuracy.spread_blend_mode", Config.SPREAD_BLEND_MODE);
    }

    private static void buildRicochet(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "ricochet.enabled", Config.BULLET_RICOCHET_ENABLE);
        dbl_(cat, entry, "ricochet.min_angle", Config.BULLET_RICOCHET_MIN_ANGLE);
        dbl_(cat, entry, "ricochet.max_angle", Config.BULLET_RICOCHET_MAX_ANGLE);
        dbl_(cat, entry, "ricochet.chance_min", Config.BULLET_RICOCHET_CHANCE_MIN);
        dbl_(cat, entry, "ricochet.chance_max", Config.BULLET_RICOCHET_CHANCE_MAX);
        lst_(cat, entry, "ricochet.block_tags", Config.BULLET_RICOCHET_BLOCK_TAGS);
        lst_(cat, entry, "ricochet.disabled_guns", Config.BULLET_RICOCHET_DISABLED_GUNS);
        dbl_(cat, entry, "ricochet.damage_multiplier", Config.BULLET_RICOCHET_DAMAGE_MULTIPLIER);
        dbl_(cat, entry, "ricochet.reflect_angle_ratio_min", Config.BULLET_RICOCHET_REFLECT_ANGLE_RATIO_MIN);
        dbl_(cat, entry, "ricochet.reflect_angle_ratio_max", Config.BULLET_RICOCHET_REFLECT_ANGLE_RATIO_MAX);
        bool_(cat, entry, "ricochet.top_bottom_enable", Config.BULLET_RICOCHET_TOP_BOTTOM_ENABLE);
    }

    private static void buildRecoilKnockback(ConfigCategory cat, ConfigEntryBuilder entry) {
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

    private static void buildGunSpell(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "gun_spell.enabled", Config.GUN_SPELL_ENABLED);
        int_(cat, entry, "gun_spell.count", Config.GUN_SPELL_COUNT);
        dbl_(cat, entry, "gun_spell.cooldown", Config.GUN_SPELL_COOLDOWN);
        dbl_(cat, entry, "gun_spell.mana_consume_multiplier", Config.GUN_SPELL_MANA_MULTIPLIER);
        dbl_(cat, entry, "gun_spell.cooldown_multiplier", Config.GUN_SPELL_COOLDOWN_MULTIPLIER);
    }

    private static void buildFireNoise(ConfigCategory cat, ConfigEntryBuilder entry) {
        int_(cat, entry, "fire_noise.max", Config.FIRE_NOISE_MAX);
        int_(cat, entry, "fire_noise.filter_threshold", Config.FIRE_NOISE_FILTER_THRESHOLD);
        dbl_(cat, entry, "fire_noise.filter_strength", Config.FIRE_NOISE_FILTER_STRENGTH);
        dbl_(cat, entry, "fire_noise.sound_proofing_filter_strength", Config.FIRE_NOISE_SOUND_PROOFING_FILTER_STRENGTH);
        int_(cat, entry, "fire_noise.tinnitus_threshold", Config.FIRE_NOISE_TINNITUS_THRESHOLD);
        dbl_(cat, entry, "fire_noise.tinnitus_strength", Config.FIRE_NOISE_TINNITUS_STRENGTH);
        int_(cat, entry, "fire_noise.decay_per_tick_severe", Config.FIRE_NOISE_DECAY_PER_TICK_SEVERE);
        int_(cat, entry, "fire_noise.decay_per_tick_mild", Config.FIRE_NOISE_DECAY_PER_TICK_MILD);
        int_(cat, entry, "fire_noise.decay_per_tick_unaffected", Config.FIRE_NOISE_DECAY_PER_TICK_UNAFFECTED);
        dbl_(cat, entry, "fire_noise.suppressor_multiplier", Config.FIRE_NOISE_SUPPRESSOR_MULTIPLIER);
        sub(cat, entry, "fire_noise_gun_types", group -> Config.FIRE_NOISE_TYPES.forEach(
                (type, value) -> int_(group, entry, "fire_noise.gun_types." + type, value)));
    }

    private static void buildGunLight(ConfigCategory cat, ConfigEntryBuilder entry) {
        int_(cat, entry, "gun_light.max_lights", Config.GUN_LIGHT_MAX_LIGHTS);
        lst_(cat, entry, "gun_light.blacklist", Config.GUN_LIGHT_DISABLED_GUNS);
        addGunLightGroup(cat, entry, "gun_light_suppressor_adjust", Config.GUN_LIGHT_MUZZLE_ADJUST);
        for (java.util.Map.Entry<String, Config.GunLightTypeConfig> typeEntry : Config.GUN_LIGHT_TYPE_CONFIGS.entrySet()) {
            addGunLightGroup(cat, entry, "gun_light_type_" + typeEntry.getKey(), typeEntry.getValue());
        }
    }

    private static void addGunLightGroup(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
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

    private static void buildSteplessZoom(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "stepless_zoom.enabled", Config.STEPLESS_ZOOM_ENABLED);
        dbl_(cat, entry, "stepless_zoom.ctrl_multiplier", Config.STEPLESS_ZOOM_CTRL_MULTIPLIER);
        dbl_(cat, entry, "stepless_zoom.alt_multiplier", Config.STEPLESS_ZOOM_ALT_MULTIPLIER);
        bool_(cat, entry, "stepless_zoom.global_enabled", Config.STEPLESS_ZOOM_GLOBAL_ENABLED);
        dbl_(cat, entry, "stepless_zoom.global_speed", Config.STEPLESS_ZOOM_GLOBAL_SPEED);
    }

    private static void buildDynamicCrosshair(ConfigCategory cat, ConfigEntryBuilder entry) {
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

    private static void buildBlocking(ConfigCategory cat, ConfigEntryBuilder entry) {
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

    private static void buildRefit(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "refit.pos_alter_enabled", Config.REFIT_POS_ALTER_ENABLED);
        dbl_(cat, entry, "refit.pos_alter_max", Config.REFIT_POS_ALTER_MAX);
        dbl_(cat, entry, "refit.pos_alter_min", Config.REFIT_POS_ALTER_MIN);
        bool_(cat, entry, "refit.hide_unavailable_default_slots", Config.HIDE_UNAVAILABLE_DEFAULT_SLOTS);
        enum_(cat, entry, "refit.virtual_attachments", Config.VIRTUAL_ATTACHMENTS);
        bool_(cat, entry, "refit.show_preset_buttons", Config.REFITSCREEN_SHOW_PRESET_BUTTONS);
        bool_(cat, entry, "refit.show_search_box", Config.REFITSCREEN_SHOW_SEARCH_BOX);
        bool_(cat, entry, "refit.show_recolor_button", Config.REFITSCREEN_SHOW_RECOLOR_BUTTON);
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

    private static void buildAutoCraft(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "auto_craft.enabled", Config.AUTO_CRAFT_ENABLED);
        dbl_(cat, entry, "auto_craft.base_seconds", Config.AUTO_CRAFT_BASE_SECONDS);
        dbl_(cat, entry, "auto_craft.seconds_per_type", Config.AUTO_CRAFT_SECONDS_PER_TYPE);
        dbl_(cat, entry, "auto_craft.seconds_per_item", Config.AUTO_CRAFT_SECONDS_PER_ITEM);
        dbl_(cat, entry, "auto_craft.cooldown_seconds", Config.AUTO_CRAFT_COOLDOWN_SECONDS);
        int_(cat, entry, "auto_craft.power_capacity", Config.GUN_SMITH_TABLE_POWER_MAX);
        int_(cat, entry, "auto_craft.auto_consumption", Config.GUN_SMITH_TABLE_AUTO_CONSUMPTION);
    }

    private static void buildCompat(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "compat.create_contraption_bullet_collision", Config.CREATE_CONTRAPTION_BULLET_COLLISION);
        bool_(cat, entry, "compat.bullet_pierce_glass", Config.BULLET_PIERCE_GLASS);
        bool_(cat, entry, "compat.disable_arcana_magnification_for_sight", Config.DISABLE_ARCANA_MAGNIFICATION_FOR_SIGHT);
        bool_(cat, entry, "compat.parcool_slide_as_move_inaccuracy", Config.PARCOOL_SLIDE_AS_MOVE_INACCURACY);
        bool_(cat, entry, "compat.disable_parcool_charge_jump_animation", Config.DISABLE_PARCOOL_CHARGE_JUMP_ANIMATION);
        bool_(cat, entry, "compat.disable_tracking_after_penetration", Config.DISABLE_TRACKING_AFTER_PENETRATION);
        dbl_(cat, entry, "compat.peek_headshot_height", Config.PEEK_HEADSHOT_HEIGHT);
        bool_(cat, entry, "compat.ads_interrupt_sprint", Config.ADS_INTERRUPT_SPRINT);
        bool_(cat, entry, "compat.prevent_sprint_reengage_when_tilt", Config.PREVENT_SPRINT_REENGAGE_WHEN_TILT);
        bool_(cat, entry, "compat.piglin_barter_enabled", Config.PIGLIN_BARTER_ENABLED);
        bool_(cat, entry, "compat.auto_aim_when_peeking", Config.AUTO_AIM_WHEN_PEEKING);
        bool_(cat, entry, "compat.disable_hitboxes", Config.DISABLE_HITBOXES);
        bool_(cat, entry, "compat.disable_third_person", Config.DISABLE_THIRD_PERSON);
        bool_(cat, entry, "compat.gun_translucent_render", Config.GUN_TRANSLUCENT_RENDER);
        lst_(cat, entry, "compat.ammo_emc_blacklist", Config.AMMO_EMC_BLACKLIST);
        sub(cat, entry, "gun_pack", e -> {
            int_(e, entry, "compat.gun_pack.button_offset_x", Config.GUN_PACK_BUTTON_OFFSET_X);
            int_(e, entry, "compat.gun_pack.button_offset_y", Config.GUN_PACK_BUTTON_OFFSET_Y);
            int_(e, entry, "compat.gun_pack.button_size", Config.GUN_PACK_BUTTON_SIZE);
        });
    }

    private static void buildEnchantment(ConfigCategory cat, ConfigEntryBuilder entry) {
        bool_(cat, entry, "enchantment.enabled", Config.GUN_ENCHANTMENT_ENABLED);
        int_(cat, entry, "enchantment.value", Config.GUN_ENCHANTMENT_VALUE);
        lst_(cat, entry, "enchantment.whitelist", Config.GUN_ENCHANT_WHITELIST);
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

    private static void sub(ConfigCategory cat, ConfigEntryBuilder entry, String slug, EntryAdder adder) {
        List<AbstractConfigListEntry> entries = new ArrayList<>();
        adder.add(entries);
        cat.addEntry(entry.startSubCategory(cat(slug), entries).build());
    }

    private static void sub(List<AbstractConfigListEntry> target, ConfigEntryBuilder entry, String slug,
                            EntryAdder adder) {
        List<AbstractConfigListEntry> entries = new ArrayList<>();
        adder.add(entries);
        target.add(entry.startSubCategory(cat(slug), entries).build());
    }

    private static void bool_(ConfigCategory cat, ConfigEntryBuilder entry, String slug, ForgeConfigSpec.BooleanValue v) {
        cat.addEntry(entry.startBooleanToggle(entry(slug), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    private static void bool_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                              ForgeConfigSpec.BooleanValue v) {
        entries.add(entry.startBooleanToggle(entry(slug), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    private static void dbl_(ConfigCategory cat, ConfigEntryBuilder entry, String slug, ForgeConfigSpec.DoubleValue v) {
        cat.addEntry(entry.startDoubleField(entry(slug), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    private static void dbl_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                             ForgeConfigSpec.DoubleValue v) {
        entries.add(entry.startDoubleField(entry(slug), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    private static void int_(ConfigCategory cat, ConfigEntryBuilder entry, String slug, ForgeConfigSpec.IntValue v) {
        cat.addEntry(entry.startIntField(entry(slug), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    private static void intSlider_(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
                                   ForgeConfigSpec.IntValue v, int min, int max) {
        cat.addEntry(entry.startIntSlider(entry(slug), v.get(), min, max)
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    private static void str_(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
                             ForgeConfigSpec.ConfigValue<String> v) {
        cat.addEntry(entry.startStrField(entry(slug), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    /** 散布混合模式: 在 false/addend/multiplier/percent 之间循环切换。 */
    private static void spreadBlendSelector(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
                                            ForgeConfigSpec.ConfigValue<String> v) {
        cat.addEntry(entry.startSelector(entry(slug),
                        new String[]{"false", "addend", "multiplier", "percent"},
                        com.ssscript.taczfixes.common.util.SpreadBlend.normalized(v.get()))
                .setDefaultValue(com.ssscript.taczfixes.common.util.SpreadBlend.defaultMode())
                .setSaveConsumer(n -> safeSet(() -> v.set(
                        com.ssscript.taczfixes.common.util.SpreadBlend.normalized(n))))
                .build());
    }

    private static void intSlider_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                                   ForgeConfigSpec.IntValue v, int min, int max) {
        entries.add(entry.startIntSlider(entry(slug), v.get(), min, max)
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    private static void int_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                             ForgeConfigSpec.IntValue v) {
        entries.add(entry.startIntField(entry(slug), v.get())
                .setDefaultValue(v.getDefault())
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    /** 捕获所有设置/写盘异常(文件被占用、范围非法等)，避免配置保存崩溃。 */
    private static void safeSet(Runnable setter) {
        try {
            setter.run();
        } catch (Exception ignored) {
        }
    }

    private static void lst_(ConfigCategory cat, ConfigEntryBuilder entry, String slug,
                             ForgeConfigSpec.ConfigValue<List<? extends String>> v) {
        cat.addEntry(entry.startStrList(entry(slug), new ArrayList<>(v.get()))
                .setDefaultValue(new ArrayList<>(v.getDefault()))
                .setSaveConsumer(n -> safeSet(() -> v.set(n)))
                .build());
    }

    private static void lst_(List<AbstractConfigListEntry> entries, ConfigEntryBuilder entry, String slug,
                             ForgeConfigSpec.ConfigValue<List<? extends String>> v) {
        entries.add(entry.startStrList(entry(slug), new ArrayList<>(v.get()))
                .setDefaultValue(new ArrayList<>(v.getDefault()))
                .setSaveConsumer(v::set)
                .build());
    }
}
