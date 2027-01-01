package com.ssscript.taczfixes.common.config;

import com.ssscript.taczfixes.TaczFixesMod;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = TaczFixesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Config {
    public static final ForgeConfigSpec.BooleanValue MUZZLE_AFTER_SMOKE;
    public static final ForgeConfigSpec.BooleanValue GUN_BARREL_HEAT;
    public static final ForgeConfigSpec.IntValue GUN_BARREL_HEAT_PER_SHOT;
    public static final ForgeConfigSpec.IntValue GUN_BARREL_HEAT_DECAY_PER_TICK;
    public static final ForgeConfigSpec.BooleanValue PBR_ENABLED;
    public static final ForgeConfigSpec.BooleanValue PBR_THIRD_PERSON;
    public static final ForgeConfigSpec.BooleanValue GUN_CAMO;
    public static final ForgeConfigSpec.BooleanValue PBR_BLOOM;
    public static final ForgeConfigSpec.DoubleValue PBR_REFLECTION;
    public static final ForgeConfigSpec.DoubleValue PBR_GLARE_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue PBR_EMISSION;
    public static final ForgeConfigSpec.DoubleValue PBR_BLOOM_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue PBR_BLOOM_RADIUS;
    public static final ForgeConfigSpec.DoubleValue PBR_BLOOM_RESOLUTION;
    public static final ForgeConfigSpec.BooleanValue PBR_BLOOM_LASER;
    public static final ForgeConfigSpec.BooleanValue PBR_FALLBACK_MATERIAL;
    public static final ForgeConfigSpec.DoubleValue PBR_DEFAULT_ROUGHNESS;
    public static final ForgeConfigSpec.DoubleValue PBR_DEFAULT_METAL;
    public static final ForgeConfigSpec.DoubleValue PBR_DEFAULT_REFLECTION;
    public static final ForgeConfigSpec.DoubleValue PBR_ENV_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue PBR_ANISOTROPY;
    public static final ForgeConfigSpec.DoubleValue PBR_METALNESS_BOOST;
    public static final ForgeConfigSpec.DoubleValue PBR_ROUGHNESS_BOOST;
    public static final ForgeConfigSpec.BooleanValue PBR_SSR;
    public static final ForgeConfigSpec.DoubleValue PBR_SSR_STRENGTH;
    public static final ForgeConfigSpec.IntValue PBR_SSR_STEPS;
    public static final ForgeConfigSpec.DoubleValue PBR_SSR_MAX_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue PBR_SSR_HIT_THICKNESS;
    public static final ForgeConfigSpec.BooleanValue PBR_WET_DETAIL;
    public static final ForgeConfigSpec.BooleanValue PBR_BLOOM_WIDE;
    public static final ForgeConfigSpec.IntValue PBR_BLOOM_UPDATE_INTERVAL;
    public static final ForgeConfigSpec.DoubleValue PBR_BLOOM_WIDE_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue GUN_ENCHANT_GLINT_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue MOVEMENT_ROLL_MAX_ANGLE;
    public static final ForgeConfigSpec.DoubleValue MOVEMENT_ROLL_FULL_SPEED;
    public static final ForgeConfigSpec.DoubleValue ROTATION_INERTIA_MAX_ANGLE;
    public static final ForgeConfigSpec.DoubleValue ROTATION_INERTIA_FOLLOW_SPEED;
    public static final ForgeConfigSpec.DoubleValue ROTATION_INERTIA_AIM_MULTIPLIER;
    private static ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    /** One spec per ConfigScreen page, keyed by its category ID. */
    public static final Map<String, ForgeConfigSpec> SPECS = new java.util.LinkedHashMap<>();
    public static final ForgeConfigSpec.DoubleValue LIMB_THRESHOLD_STANDING;
    public static final ForgeConfigSpec.DoubleValue LIMB_THRESHOLD_SNEAKING;
    public static final ForgeConfigSpec.DoubleValue CRAWL_HEADSHOT_LENGTH;
    public static final ForgeConfigSpec.BooleanValue LIMB_DAMAGE_ENABLED;
    public static final ForgeConfigSpec.BooleanValue LIMB_DAMAGE_SHOW_IN_CHARTS;
    public static final ForgeConfigSpec.BooleanValue CRAWL_HITBOX_ENABLED;
    public static final ForgeConfigSpec.BooleanValue STANDING_HITBOX_ENABLED;
    public static final ForgeConfigSpec.DoubleValue LIMB_FACTOR_DEFAULT;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> BURST_BLOCK_ATTACHMENTS;
    public static final ForgeConfigSpec.BooleanValue LIVING_ENTITY_LIMB_ENABLED;
    public static final ForgeConfigSpec.DoubleValue LIVING_ENTITY_LIMB_THRESHOLD;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> LIVING_ENTITY_LIMB_EXCLUDED;
    public static final ForgeConfigSpec.DoubleValue GUN_TYPE_PISTOL;
    public static final ForgeConfigSpec.DoubleValue GUN_TYPE_RIFLE;
    public static final ForgeConfigSpec.DoubleValue GUN_TYPE_SNIPER;
    public static final ForgeConfigSpec.DoubleValue GUN_TYPE_SHOTGUN;
    public static final ForgeConfigSpec.DoubleValue GUN_TYPE_SMG;
    public static final ForgeConfigSpec.DoubleValue GUN_TYPE_RPG;
    public static final ForgeConfigSpec.DoubleValue GUN_TYPE_MG;
    public static final ForgeConfigSpec.DoubleValue GUN_TYPE_DMR;
    public static final ForgeConfigSpec.DoubleValue GUN_TYPE_OTHER;
    public static final ForgeConfigSpec.BooleanValue CREATE_CONTRAPTION_BULLET_COLLISION;
    public static final ForgeConfigSpec.BooleanValue BULLET_PIERCE_GLASS;
    public static final ForgeConfigSpec.BooleanValue DISABLE_ARCANA_MAGNIFICATION_FOR_SIGHT;
    public static final ForgeConfigSpec.BooleanValue PARCOOL_SLIDE_AS_MOVE_INACCURACY;
    public static final ForgeConfigSpec.BooleanValue DISABLE_PARCOOL_CHARGE_JUMP_ANIMATION;
    public static final ForgeConfigSpec.BooleanValue DISABLE_TRACKING_AFTER_PENETRATION;
    public static final ForgeConfigSpec.DoubleValue PEEK_HEADSHOT_HEIGHT;
    public static final ForgeConfigSpec.BooleanValue AUTO_AIM_WHEN_PEEKING;
    public static final ForgeConfigSpec.BooleanValue ADS_INTERRUPT_SPRINT;
    public static final ForgeConfigSpec.BooleanValue PREVENT_SPRINT_REENGAGE_WHEN_TILT;
    public static final ForgeConfigSpec.BooleanValue PIGLIN_BARTER_ENABLED;
    public static final ForgeConfigSpec.BooleanValue AUTO_CRAFT_ENABLED;
    public static final ForgeConfigSpec.DoubleValue AUTO_CRAFT_BASE_SECONDS;
    public static final ForgeConfigSpec.DoubleValue AUTO_CRAFT_SECONDS_PER_TYPE;
    public static final ForgeConfigSpec.DoubleValue AUTO_CRAFT_SECONDS_PER_ITEM;
    public static final ForgeConfigSpec.DoubleValue AUTO_CRAFT_COOLDOWN_SECONDS;
    public static final ForgeConfigSpec.IntValue GUN_SMITH_TABLE_POWER_MAX;
    public static final ForgeConfigSpec.IntValue GUN_SMITH_TABLE_AUTO_CONSUMPTION;
    public static final ForgeConfigSpec.BooleanValue REFITSCREEN_SHOW_PRESET_BUTTONS;
    public static final ForgeConfigSpec.BooleanValue REFITSCREEN_SHOW_SEARCH_BOX;
    public static final ForgeConfigSpec.BooleanValue REFITSCREEN_SHOW_RECOLOR_BUTTON;
    public static final ForgeConfigSpec.BooleanValue REFITSCREEN_ATTACHMENT_PROPERTY_PREVIEW;
    public static final ForgeConfigSpec.BooleanValue REFIT_POS_ALTER_ENABLED;
    public static final ForgeConfigSpec.DoubleValue REFIT_POS_ALTER_MAX;
    public static final ForgeConfigSpec.DoubleValue REFIT_POS_ALTER_MIN;
    public static final ForgeConfigSpec.DoubleValue REFIT_SLOT_SIZE;
    public static final ForgeConfigSpec.BooleanValue SPREAD_RAMP_ENABLED;
    public static final ForgeConfigSpec.DoubleValue SPREAD_RAMP_INCREMENT;
    public static final ForgeConfigSpec.DoubleValue SPREAD_RAMP_FLAT_INCREMENT;
    public static final ForgeConfigSpec.IntValue SPREAD_RAMP_MAX_STACKS;
    public static final ForgeConfigSpec.IntValue SPREAD_RAMP_DECAY_DELAY_MS;
    public static final ForgeConfigSpec.DoubleValue SPREAD_RAMP_DECAY;
    public static final ForgeConfigSpec.ConfigValue<String> SPREAD_BLEND_MODE;
    public static final ForgeConfigSpec.DoubleValue JUMP_INACCURACY_DEFAULT_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue JUMP_INACCURACY_DEFAULT_SPEED;
    public static final ForgeConfigSpec.BooleanValue EXPLOSION_BULLET_ONLY;
    public static final ForgeConfigSpec.BooleanValue PREVENT_SHOOTING_UNDERWATER;
    public static final ForgeConfigSpec.BooleanValue BLOCK_PENETRATION_ENABLED;
    public static final ForgeConfigSpec.BooleanValue WIND_ENABLED;
    public static final ForgeConfigSpec.DoubleValue WIND_CHANGE_SPEED;
    public static final ForgeConfigSpec.DoubleValue WIND_CLEAR_MIN_SPEED;
    public static final ForgeConfigSpec.DoubleValue WIND_CLEAR_MAX_SPEED;
    public static final ForgeConfigSpec.DoubleValue WIND_RAIN_MIN_SPEED;
    public static final ForgeConfigSpec.DoubleValue WIND_RAIN_MAX_SPEED;
    public static final ForgeConfigSpec.DoubleValue WIND_THUNDER_MIN_SPEED;
    public static final ForgeConfigSpec.DoubleValue WIND_THUNDER_MAX_SPEED;
    public static final ForgeConfigSpec.BooleanValue ENTITY_PENETRATION_TAKEOVER;
    public static final ForgeConfigSpec.DoubleValue BLOCK_PENETRATION_SCALE;
    public static final ForgeConfigSpec.DoubleValue BLOCK_PENETRATION_VARIATION;
    public static final ForgeConfigSpec.DoubleValue BLOCK_PENETRATION_DAMAGE_REDUCTION;
    public static final java.util.Map<String, ForgeConfigSpec.DoubleValue> BLOCK_PENETRATION_TYPE_MULTIPLIERS = new java.util.LinkedHashMap<>();
    public static final ForgeConfigSpec.BooleanValue HIDE_UNAVAILABLE_DEFAULT_SLOTS;
    public static final ForgeConfigSpec.EnumValue<VirtualAttachmentsMode> VIRTUAL_ATTACHMENTS;
    public static final ForgeConfigSpec.DoubleValue RECOLOR_HUE_WEIGHT;
    public static final ForgeConfigSpec.DoubleValue RECOLOR_SATURATION_WEIGHT;
    public static final ForgeConfigSpec.DoubleValue RECOLOR_LIGHTNESS_WEIGHT;
    public static final ForgeConfigSpec.BooleanValue BLOCKING_ENABLE;
    public static final ForgeConfigSpec.BooleanValue BLOCKING_ENTITY_ENABLE;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_DISTANCE_MAX;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_DISTANCE_MIN;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_ANGLE;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_BACK_OFF;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_OFFSET_YAW;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_DEFLECTION;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_DISABLE_FIRE;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_DISABLE_AIMING;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_FACING;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_FACING_PISTOL;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_FACING_DUAL_WIELD;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_SHOT_MULTIPLIER_MAX;
    public static final ForgeConfigSpec.DoubleValue BLOCKING_SHOT_MULTIPLIER_MIN;
    public static final ForgeConfigSpec.IntValue GUN_LIGHT_MAX_LIGHTS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> GUN_LIGHT_DISABLED_GUNS;
    public static final String[] GUN_LIGHT_TYPE_NAMES = {"pistol", "sniper", "rifle", "shotgun", "smg", "rpg", "mg", "dmr"};
    public static final java.util.Map<String, GunLightTypeConfig> GUN_LIGHT_TYPE_CONFIGS = new java.util.LinkedHashMap<>();
    public static final GunLightTypeConfig GUN_LIGHT_MUZZLE_ADJUST;
    public static final ForgeConfigSpec.IntValue FIRE_NOISE_MAX;
    public static final ForgeConfigSpec.IntValue FIRE_NOISE_FILTER_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue FIRE_NOISE_FILTER_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue FIRE_NOISE_SOUND_PROOFING_FILTER_STRENGTH;
    public static final ForgeConfigSpec.IntValue FIRE_NOISE_TINNITUS_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue FIRE_NOISE_TINNITUS_STRENGTH;
    public static final ForgeConfigSpec.IntValue FIRE_NOISE_DECAY_PER_TICK_SEVERE;
    public static final ForgeConfigSpec.IntValue FIRE_NOISE_DECAY_PER_TICK_MILD;
    public static final ForgeConfigSpec.IntValue FIRE_NOISE_DECAY_PER_TICK_UNAFFECTED;
    public static final ForgeConfigSpec.DoubleValue FIRE_NOISE_SUPPRESSOR_MULTIPLIER;
    public static final java.util.Map<String, ForgeConfigSpec.IntValue> FIRE_NOISE_TYPES;
    public static final ForgeConfigSpec.BooleanValue RECOIL_FIRE_RATE_REDUCTION_ENABLED;
    public static final ForgeConfigSpec.DoubleValue RECOIL_FIRE_RATE_FACTOR;
    public static final ForgeConfigSpec.DoubleValue RECOIL_FIRE_RATE_PAUSE_FACTOR_PITCH;
    public static final ForgeConfigSpec.DoubleValue RECOIL_FIRE_RATE_PAUSE_FACTOR_YAW;
    public static final ForgeConfigSpec.IntValue GUN_LEVEL_MAX_LEVEL;
    public static final ForgeConfigSpec.ConfigValue<String> GUN_LEVEL_XP_FORMULA;
    public static final ForgeConfigSpec.IntValue GUN_KILL_XP_MIN;
    public static final ForgeConfigSpec.IntValue GUN_KILL_XP_MAX;
    public static final ForgeConfigSpec.IntValue GUN_PLAYER_XP_BONUS_MIN;
    public static final ForgeConfigSpec.IntValue GUN_PLAYER_XP_BONUS_MAX;
    public static final ForgeConfigSpec.BooleanValue BULLET_RICOCHET_ENABLE;
    public static final ForgeConfigSpec.DoubleValue BULLET_RICOCHET_MIN_ANGLE;
    public static final ForgeConfigSpec.DoubleValue BULLET_RICOCHET_MAX_ANGLE;
    public static final ForgeConfigSpec.DoubleValue BULLET_RICOCHET_CHANCE_MIN;
    public static final ForgeConfigSpec.DoubleValue BULLET_RICOCHET_CHANCE_MAX;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> BULLET_RICOCHET_BLOCK_TAGS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> BULLET_RICOCHET_DISABLED_GUNS;
    public static final ForgeConfigSpec.DoubleValue BULLET_RICOCHET_REFLECT_ANGLE_RATIO_MIN;
    public static final ForgeConfigSpec.DoubleValue BULLET_RICOCHET_REFLECT_ANGLE_RATIO_MAX;
    public static final ForgeConfigSpec.BooleanValue BULLET_RICOCHET_TOP_BOTTOM_ENABLE;
    public static final ForgeConfigSpec.BooleanValue RECOIL_KNOCKBACK_ENABLED;
    public static final ForgeConfigSpec.DoubleValue RECOIL_KNOCKBACK_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue RECOIL_KNOCKBACK_SNEAK_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue RECOIL_KNOCKBACK_SEMI_FACTOR;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> RECOIL_FIRE_RATE_DISABLED_GUNS;
    public static final ForgeConfigSpec.BooleanValue RECOIL_STACKING;
    public static final ForgeConfigSpec.IntValue REFIT_TOAST_DURATION_MS;
    public static final ForgeConfigSpec.IntValue REFIT_TOAST_FADE_MS;
    public static final ForgeConfigSpec.DoubleValue REFIT_BUTTON_OPACITY;
    public static final ForgeConfigSpec.DoubleValue REFIT_VIEW_ZOOM_MIN;
    public static final ForgeConfigSpec.DoubleValue REFIT_VIEW_ZOOM_MAX;
    public static final ForgeConfigSpec.IntValue REFIT_POINT_DEFAULT_CONSUME;

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> PENETRATION_BLOCKED_ENTITIES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DAMAGE_REDUCTION_ENTITIES;
    public static final ForgeConfigSpec.BooleanValue BULLET_IGNORE_ENTITY_ENABLE;
    public static final ForgeConfigSpec.IntValue BULLET_IGNORE_ENTITY_COOLDOWN_MS;
    public static final ForgeConfigSpec.BooleanValue DISABLE_HITBOXES;
    public static final ForgeConfigSpec.BooleanValue DISABLE_THIRD_PERSON;
    public static final ForgeConfigSpec.BooleanValue SHOULDER_VIEW_ENABLED;
    public static final ForgeConfigSpec.BooleanValue THIRD_PERSON_ADS_ENABLED;
    public static final ForgeConfigSpec.BooleanValue METAL_IMPACT_EFFECTS_ENABLED;
    public static final ForgeConfigSpec.BooleanValue GUN_CHALLENGES_ENABLED;
    public static final ForgeConfigSpec.BooleanValue DISABLE_AR_GUI_ITEM_BATCHING;
    public static final ForgeConfigSpec.BooleanValue THIRD_PERSON_ANIMATION_TRACKING;
    public static final ForgeConfigSpec.IntValue THIRD_PERSON_ANIMATION_TRACKING_DISTANCE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> THIRD_PERSON_ANIMATION_TRACKING_BLACKLIST;
    public static final ForgeConfigSpec.BooleanValue AUTO_GRIP_HAND;
    public static final ForgeConfigSpec.BooleanValue GUN_TRANSLUCENT_RENDER;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AMMO_EMC_BLACKLIST;
    public static final ForgeConfigSpec.IntValue GUN_PACK_BUTTON_OFFSET_X;
    public static final ForgeConfigSpec.IntValue GUN_PACK_BUTTON_OFFSET_Y;
    public static final ForgeConfigSpec.IntValue GUN_PACK_BUTTON_SIZE;
    public static final ForgeConfigSpec.BooleanValue DYNAMIC_CROSSHAIR_ENABLED;
    public static final ForgeConfigSpec.DoubleValue DYNAMIC_CROSSHAIR_FACTOR;
    public static final ForgeConfigSpec.DoubleValue DYNAMIC_CROSSHAIR_FIRE_EXPANSION;
    public static final ForgeConfigSpec.DoubleValue DYNAMIC_CROSSHAIR_RECOVER_SECONDS;
    public static final ForgeConfigSpec.DoubleValue DYNAMIC_CROSSHAIR_SPEED_STILL_FACTOR;
    public static final ForgeConfigSpec.DoubleValue DYNAMIC_CROSSHAIR_SPEED_MAX;
    public static final ForgeConfigSpec.DoubleValue DYNAMIC_CROSSHAIR_SPEED_MAX_FACTOR;
    public static final ForgeConfigSpec.BooleanValue BLOCKED_CROSSHAIR_ENABLED;
    public static final ForgeConfigSpec.IntValue BLOCKED_CROSSHAIR_SIZE;
    public static final ForgeConfigSpec.BooleanValue GUN_SPELL_ENABLED;
    public static final ForgeConfigSpec.IntValue GUN_SPELL_COUNT;
    public static final ForgeConfigSpec.DoubleValue GUN_SPELL_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue GUN_SPELL_MANA_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue GUN_SPELL_COOLDOWN_MULTIPLIER;

    public static final ForgeConfigSpec.BooleanValue GUN_ENCHANTMENT_ENABLED;
    public static final ForgeConfigSpec.IntValue GUN_ENCHANTMENT_VALUE;
    public static final ForgeConfigSpec.BooleanValue GUN_ENCHANT_IGNORE_CONFLICT;
    public static final ForgeConfigSpec.DoubleValue ENCH_POWER_BULLET_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_SMITE_BULLET_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_BANE_BULLET_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_IMPALING_BULLET_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_PUNCH_BULLET_KNOCKBACK_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_PUNCH_BULLET_KNOCKBACK_FLAT;
    public static final ForgeConfigSpec.IntValue ENCH_FLAME_IGNITE_TICKS;
    public static final ForgeConfigSpec.IntValue ENCH_PIERCE_PER_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_UNBREAKING_NO_CONSUME_CHANCE;
    public static final ForgeConfigSpec.IntValue ENCH_MENDING_AMMO_PER_KILL;
    public static final ForgeConfigSpec.DoubleValue ENCH_SHARPNESS_MELEE_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue ENCH_SWEEPING_DISTANCE_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_KNOCKBACK_MELEE_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_KNOCKBACK_MELEE_FLAT;
    public static final ForgeConfigSpec.IntValue ENCH_FIRE_ASPECT_MELEE_TICKS;
    public static final ForgeConfigSpec.IntValue ENCH_STEAL_LIGHTNING_COOLDOWN_MS;
    public static final ForgeConfigSpec.DoubleValue ENCH_CHANNELING_TRIGGER_CHANCE;
    public static final ForgeConfigSpec.BooleanValue ENCH_CHANNELING_ONLY_THUNDER;
    public static final ForgeConfigSpec.IntValue ENCH_LOYALTY_RANGE_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_LOYALTY_ANGLE_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_MULTISHOT_EXTRA_COUNT;
    public static final ForgeConfigSpec.DoubleValue ENCH_MULTISHOT_TRIGGER_CHANCE;
    public static final ForgeConfigSpec.DoubleValue ENCH_MULTISHOT_SPREAD_ANGLE;
    public static final ForgeConfigSpec.IntValue ENCH_MULTISHOT_COOLDOWN_MS;
    public static final ForgeConfigSpec.DoubleValue ENCH_RIPTIDE_SPEED_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_RIPTIDE_DAMAGE_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_QUICK_CHARGE_TIME_REDUCTION;
    public static final ForgeConfigSpec.DoubleValue ENCH_EFFICIENCY_FIRE_RATE_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_EFFICIENCY_BOLT_TIME_REDUCTION_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_OVERLOAD_DAMAGE_PERCENT;
    public static final ForgeConfigSpec.IntValue ENCH_OVERLOAD_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_ANNIHILATION_DAMAGE_PERCENT;
    public static final ForgeConfigSpec.IntValue ENCH_ANNIHILATION_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_STABILITY_RECOIL_REDUCTION_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_STABILITY_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_ANTIGRAVITY_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_COIL_SPEED_PERCENT;
    public static final ForgeConfigSpec.DoubleValue ENCH_COIL_SPREAD_REDUCTION_PERCENT;
    public static final ForgeConfigSpec.DoubleValue ENCH_COIL_LIGHTNING_CHANCE_PERCENT;
    public static final ForgeConfigSpec.DoubleValue ENCH_COIL_LIGHTNING_DAMAGE_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_COIL_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_STANDARD_AMMO_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_FORTUNE_HEADSHOT_CHANCE_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_NEUROTOXIN_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_NEUROTOXIN_TRIGGER_CHANCE_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_NEUROTOXIN_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue ENCH_CHAIN_EXPLOSION_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_CHAIN_EXPLOSION_BASE_CHANCE_PERCENT;
    public static final ForgeConfigSpec.DoubleValue ENCH_CHAIN_EXPLOSION_CHANCE_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_CHAIN_EXPLOSION_RADIUS_MIN;
    public static final ForgeConfigSpec.DoubleValue ENCH_CHAIN_EXPLOSION_RADIUS_SCALE_PER_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_CHAIN_EXPLOSION_DAMAGE_BASE;
    public static final ForgeConfigSpec.DoubleValue ENCH_CHAIN_EXPLOSION_DAMAGE_SCALE_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_PREEMPTIVE_STRIKE_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_PREEMPTIVE_STRIKE_DAMAGE_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_COLLECTOR_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_COLLECTOR_DAMAGE_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_STANDARD_AMMO_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_EXPLOSION_EXPERT_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_LIFE_LEECH_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_LIFE_LEECH_HEAL_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_SNIPER_ELITE_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_SNIPER_ELITE_HEADSHOT_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_PANDORA_PARADOX_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_NEUROTOXIN_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_CHAIN_EXPLOSION_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_PREEMPTIVE_STRIKE_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_ANNIHILATION_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_COIL_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_ANTIGRAVITY_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_STABILITY_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_OVERLOAD_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_COLLECTOR_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_EXPLOSION_EXPERT_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_LIFE_LEECH_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_SNIPER_ELITE_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_PANDORA_PARADOX_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_SMART_SCOPE_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_SMART_SCOPE_MAX_DISTANCE;
    public static final ForgeConfigSpec.IntValue ENCH_DEEP_LEARNING_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_DEEP_LEARNING_DAMAGE_PERCENT_PER_GUN_LEVEL_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_EQUALIZER_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_EQUALIZER_TRIGGER_CHANCE_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_RANDOM_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_RANDOM_EFFECT_CHANCE_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_RANDOM_EFFECT_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue ENCH_DECAPITATION_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_DECAPITATION_HEADSHOT_BONUS_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_SMART_SCOPE_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_DEEP_LEARNING_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_EQUALIZER_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_RANDOM_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_DECAPITATION_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_CHARGE_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_CHARGE_DAMAGE_PERCENT_PER_SPEED_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_CHARGE_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_ABYSSGAZER_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_ABYSSGAZER_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_DOUBLE_SHOT_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_DOUBLE_SHOT_CHANCE_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_DOUBLE_SHOT_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_FOCUSED_AMMO_MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_FOCUSED_AMMO_DAMAGE_MULT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_FOCUSED_AMMO_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_ARCANA_EDEN_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_ARCANA_EDEN_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_PATIENCE_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_PATIENCE_DELAY_MS;
    public static final ForgeConfigSpec.DoubleValue ENCH_PATIENCE_DAMAGE_PERCENT_PER_TICK_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_PATIENCE_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_SCARLET_DEATH_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_SCARLET_DEATH_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_TOKONAGI_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_TOKONAGI_ANVIL_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_TOKONAGI_TICKS_PER_DAMAGE;
    public static final ForgeConfigSpec.IntValue ENCH_EMBER_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_EMBER_ANVIL_MULT;
    public static final ForgeConfigSpec.IntValue ENCH_POISED_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_POISED_ANVIL_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_POISED_REDUCTION_PERCENT_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_SEAL_FLARE_MAX_LEVEL;
    public static final ForgeConfigSpec.IntValue ENCH_SEAL_FLARE_ANVIL_MULT;
    public static final ForgeConfigSpec.DoubleValue ENCH_SEAL_FLARE_DAMAGE_PERCENT_PER_HEAT_PER_LEVEL;
    public static final ForgeConfigSpec.DoubleValue ENCH_SEAL_FLARE_HEAT_THRESHOLD_PERCENT;
    public static final ForgeConfigSpec.DoubleValue ENCH_SEAL_FLARE_MIN_FIRE_RATE_PERCENT;
    public static final ForgeConfigSpec.IntValue ENCH_SEAL_FLARE_IGNITE_TICKS;
    public static final ForgeConfigSpec.BooleanValue AIMING_STAMINA_ENABLED;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_MAX;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_CONSUMPTION;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_CONSUMPTION_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_RECOVERY;
    public static final ForgeConfigSpec.IntValue AIMING_STAMINA_RECOVERY_DELAY_MS;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_MIN_TO_AIM;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_HOLD_BREATH_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_WEIGHT_PER_KG;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_SWAY_AMPLITUDE;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_SWAY_SPEED;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_SWAY_LOW_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_SWAY_HOLD_BREATH_LOW_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_SWAY_SNEAK_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_SWAY_CRAWL_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_MELEE_COST;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_SHOOT_COST;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_LR_MELEE_LIGHT_COST;
    public static final ForgeConfigSpec.DoubleValue AIMING_STAMINA_LR_MELEE_HEAVY_COST;
    public static final ForgeConfigSpec.IntValue AIMING_STAMINA_SWAY_CALM_MS;
    public static final ForgeConfigSpec.EnumValue<AimingStaminaBarMode> AIMING_STAMINA_BAR_MODE;

    public static final ForgeConfigSpec.BooleanValue STAMINA_ENABLED;
    public static final ForgeConfigSpec.DoubleValue STAMINA_MAX;
    public static final ForgeConfigSpec.DoubleValue STAMINA_RECOVERY;
    public static final ForgeConfigSpec.DoubleValue STAMINA_CONSUMPTION_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue STAMINA_RECOVERY_DELAY_MS;
    public static final ForgeConfigSpec.DoubleValue STAMINA_WALK_RECOVERY_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue STAMINA_JUMP_COST;
    public static final ForgeConfigSpec.DoubleValue STAMINA_SPRINT_CONSUMPTION_PER_SECOND;
    public static final ForgeConfigSpec.DoubleValue STAMINA_WEIGHT_CONSUMPTION_PER_KG;
    public static final ForgeConfigSpec.DoubleValue STAMINA_PARCOOL_CONSUMPTION_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue STAMINA_EXHAUSTION_END;
    public static final ForgeConfigSpec.DoubleValue STAMINA_EXHAUSTION_RECOVERY_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue STAMINA_SLIDE_COST;
    public static final ForgeConfigSpec.EnumValue<AimingStaminaBarMode> STAMINA_BAR_MODE;

    public static final ForgeConfigSpec.BooleanValue GUN_BOTTLE_ENABLED;
    public static final ForgeConfigSpec.IntValue GUN_BOTTLE_EXP_PER_BOTTLE;
    public static final ForgeConfigSpec.IntValue GUN_BOTTLE_COST;

    public static final ForgeConfigSpec.BooleanValue STEPLESS_ZOOM_ENABLED;
    public static final ForgeConfigSpec.DoubleValue STEPLESS_ZOOM_CTRL_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue STEPLESS_ZOOM_ALT_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue STEPLESS_ZOOM_GLOBAL_ENABLED;
    public static final ForgeConfigSpec.DoubleValue STEPLESS_ZOOM_GLOBAL_SPEED;
    public static final ForgeConfigSpec.BooleanValue AIM_BLUR_ENABLED;
    public static final ForgeConfigSpec.DoubleValue AIM_BLUR_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue AIM_BLUR_FOCUS_TRANSITION;
    public static final ForgeConfigSpec.BooleanValue SUPPRESSION_ENABLED;
    public static final ForgeConfigSpec.BooleanValue SUPPRESSION_CAMERA_SHAKE_ENABLED;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_CAMERA_SHAKE_STRENGTH;
    public static final ForgeConfigSpec.IntValue SUPPRESSION_CAMERA_SHAKE_DURATION_MS;
    public static final ForgeConfigSpec.BooleanValue SUPPRESSION_HEARING_ENABLED;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_HEARING_FILTER_STRENGTH;
    public static final ForgeConfigSpec.IntValue SUPPRESSION_HEARING_FILTER_DURATION_MS;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_HEARING_TINNITUS_STRENGTH;
    public static final ForgeConfigSpec.IntValue SUPPRESSION_HEARING_TINNITUS_DURATION_MS;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_DETECTION_RANGE;
    public static final ForgeConfigSpec.BooleanValue SUPPRESSION_INCLUDE_OWN_BULLETS;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_EXPOSURE_STRENGTH;
    public static final ForgeConfigSpec.IntValue SUPPRESSION_EXPOSURE_DURATION_MS;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_BLUR_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_BLUR_RANGE;
    public static final ForgeConfigSpec.IntValue SUPPRESSION_BLUR_DURATION_MS;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_DARKEN_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_DARKEN_RANGE;
    public static final ForgeConfigSpec.IntValue SUPPRESSION_DARKEN_DURATION_MS;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_SNIPER_RPG_EXPOSURE_STRENGTH_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_SNIPER_RPG_EXPOSURE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_SNIPER_RPG_BLUR_STRENGTH_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_SNIPER_RPG_BLUR_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_SNIPER_RPG_DARKEN_STRENGTH_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_SNIPER_RPG_DARKEN_DURATION_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue SUPPRESSION_SNIPER_RPG_RANGE_MULTIPLIER;

    public static final ForgeConfigSpec.BooleanValue DUAL_WIELD_ALLOW_OTHER_GUN_TYPES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DUAL_WIELD_ALLOWED_TYPES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DUAL_WIELD_ALLOWED_GUNS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DUAL_WIELD_DENIED_GUNS;
    public static final ForgeConfigSpec.DoubleValue DUAL_WIELD_RECOIL_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue DUAL_WIELD_INACCURACY_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue DUAL_WIELD_FOCUS_AIM_RECOIL_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue DUAL_WIELD_FOCUS_AIM_INACCURACY_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue DUAL_WIELD_LEFT_X_OFFSET;
    public static final ForgeConfigSpec.DoubleValue DUAL_WIELD_RIGHT_X_OFFSET;
    public static final ForgeConfigSpec.DoubleValue DUAL_WIELD_FORWARD_OFFSET_PISTOL;
    public static final ForgeConfigSpec.DoubleValue DUAL_WIELD_FORWARD_OFFSET_OTHER;
    public static final ForgeConfigSpec.DoubleValue DUAL_WIELD_MELEE_SWITCH_PERCENT;
    public static final ForgeConfigSpec.BooleanValue BLIND_FIRE_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> BLIND_FIRE_BLACKLIST;
    public static final ForgeConfigSpec.DoubleValue BLIND_FIRE_BULLET_Y_OFFSET;
    public static final ForgeConfigSpec.DoubleValue BLIND_FIRE_SPREAD_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue BLIND_FIRE_RECOIL_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue BLIND_FIRE_CONSUME_AIMING_STAMINA;
    public static final ForgeConfigSpec.EnumValue<com.ssscript.taczfixes.common.config.DualMovementAnimation> DUAL_WIELD_MOVEMENT_ANIMATION;

    static {
        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("gun_level");
        GUN_LEVEL_MAX_LEVEL = BUILDER
                .comment("枪械的等级上限。默认值：500")
                .defineInRange("max_level", 500, 1, 10000);
        GUN_LEVEL_XP_FORMULA = BUILDER
                .comment("升到 x 级所需的枪械经验值 y。",
                        "默认值: y = 100 * x ^ 2 + 600 * x - 600")
                .define("xp_formula", com.ssscript.taczfixes.common.util.GunLevelFormula.DEFAULT_EXPRESSION);
        GUN_KILL_XP_MIN = BUILDER
                .comment("每次用枪械击杀实体获得的枪械经验最小值。默认值：75")
                .defineInRange("kill_xp_min", 75, 0, 1000000);
        GUN_KILL_XP_MAX = BUILDER
                .comment("每次用枪械击杀实体获得的枪械经验最大值。默认值：125")
                .defineInRange("kill_xp_max", 125, 0, 1000000);
        GUN_PLAYER_XP_BONUS_MIN = BUILDER
                .comment("每掉落 1 点经验, 额外获得的枪械经验最小值。默认值：15")
                .defineInRange("player_xp_bonus_min", 15, 0, 1000000);
        GUN_PLAYER_XP_BONUS_MAX = BUILDER
                .comment("每掉落 1 点经验, 额外获得的枪械经验最大值。默认值：25")
                .defineInRange("player_xp_bonus_max", 25, 0, 1000000);
        GUN_BOTTLE_ENABLED = BUILDER
                .comment("是否启用铁砧使用附魔之瓶为枪械增加经验。默认值：true")
                .define("bottle_enabled", true);
        GUN_BOTTLE_EXP_PER_BOTTLE = BUILDER
                .comment("每瓶附魔之瓶增加的枪械经验值。默认值：500")
                .defineInRange("bottle_exp_per_bottle", 500, 1, 1000000);
        GUN_BOTTLE_COST = BUILDER
                .comment("铁砧使用附魔之瓶消耗的玩家经验等级。默认值：1")
                .defineInRange("bottle_cost", 1, 0, 100);
        BUILDER.pop();
        SPECS.put("gun_level", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("limb_damage_multiplier");

        LIMB_DAMAGE_ENABLED = BUILDER
                .comment("是否启用四肢伤害。默认值：true")
                .define("enabled", true);
        LIMB_DAMAGE_SHOW_IN_CHARTS = BUILDER
                .comment("是否在枪械 tooltip 和改装界面属性图表中显示四肢伤害。默认值：true")
                .define("show_in_charts", true);
        CRAWL_HITBOX_ENABLED = BUILDER
                .comment("是否启用更好的爬行受击碰撞箱（爬行与游泳共用）。默认值：true")
                .define("crawl_hitbox_enabled", true);
        STANDING_HITBOX_ENABLED = BUILDER
                .comment("是否启用更好的站立碰撞箱：开启后受击判定箱会随玩家面朝方向旋转（判定箱大小与原版一致，玩家非游泳且非爬行时生效）。默认值：false")
                .define("standing_hitbox_enabled", false);

        BUILDER.push("player");
        LIMB_THRESHOLD_STANDING = BUILDER
                .comment("玩家在站立时，碰撞箱低于此高度的部分将视为四肢。默认值：0.8")
                .defineInRange("limb_threshold_standing", 0.8, 0.0, 1.0);
        LIMB_THRESHOLD_SNEAKING = BUILDER
                .comment("玩家在潜行时，碰撞箱低于此高度的部分将视为四肢。默认值：0.6")
                .defineInRange("limb_threshold_sneaking", 0.6, 0.0, 1.0);
        CRAWL_HEADSHOT_LENGTH = BUILDER
                .comment("爬行受击碰撞箱前端判定为头部(爆头)的长度，单位为格。默认值：0.5")
                .defineInRange("crawl_headshot_length", 0.5, 0.0, 1.8);
        BUILDER.pop();

        BUILDER.push("gun_types");
        LIMB_FACTOR_DEFAULT = BUILDER
                .comment("默认的四肢伤害倍率。默认值：0.6")
                .defineInRange("default", 0.6, 0.0, 1.0);
        GUN_TYPE_PISTOL = BUILDER
                .comment("手枪的默认四肢伤害倍率。默认值：0.55")
                .defineInRange("pistol", 0.55, 0.0, 1.0);
        GUN_TYPE_RIFLE = BUILDER
                .comment("步枪的默认四肢伤害倍率。默认值：0.6")
                .defineInRange("rifle", 0.6, 0.0, 1.0);
        GUN_TYPE_SNIPER = BUILDER
                .comment("狙击枪的默认四肢伤害倍率。默认值：0.72")
                .defineInRange("sniper", 0.72, 0.0, 1.0);
        GUN_TYPE_SHOTGUN = BUILDER
                .comment("霰弹枪的默认四肢伤害倍率。默认值：0.8")
                .defineInRange("shotgun", 0.8, 0.0, 1.0);
        GUN_TYPE_SMG = BUILDER
                .comment("冲锋枪的默认四肢伤害倍率。默认值：0.55")
                .defineInRange("smg", 0.55, 0.0, 1.0);
        GUN_TYPE_RPG = BUILDER
                .comment("重型武器的默认四肢伤害倍率。默认值：0.88")
                .defineInRange("rpg", 0.88, 0.0, 1.0);
        GUN_TYPE_MG = BUILDER
                .comment("机枪的默认四肢伤害倍率。默认值：0.64")
                .defineInRange("mg", 0.64, 0.0, 1.0);
        GUN_TYPE_DMR = BUILDER
                .comment("射手步枪的默认四肢伤害倍率。默认值：0.68")
                .defineInRange("dmr", 0.68, 0.0, 1.0);
        GUN_TYPE_OTHER = BUILDER
                .comment("其他类型枪械的默认四肢伤害倍率。默认值：0.6")
                .defineInRange("other", 0.6, 0.0, 1.0);
        BUILDER.pop();

        BUILDER.push("mobs");
        LIVING_ENTITY_LIMB_ENABLED = BUILDER
                .comment("是否对非玩家实体启用四肢伤害倍率。默认值：true")
                .define("enabled", true);
        LIVING_ENTITY_LIMB_THRESHOLD = BUILDER
                .comment("生物的碰撞箱的下半部分按此比例视为四肢。默认值：0.4")
                .defineInRange("threshold", 0.4, 0.0, 1.0);
        LIVING_ENTITY_LIMB_EXCLUDED = BUILDER
                .comment("禁用四肢伤害倍率的实体列表。",
                        "Example: [\"minecraft:ender_dragon\"]")
                .defineList("excluded", List.of("minecraft:ender_dragon"), it -> it instanceof String);
        BUILDER.pop();

        BUILDER.pop();
        SPECS.put("limb_damage", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("recoil_modifier");
        RECOIL_FIRE_RATE_REDUCTION_ENABLED = BUILDER
                .comment("是否启用首发后坐力倍率。默认值：false")
                .define("enabled", false);
        RECOIL_FIRE_RATE_FACTOR = BUILDER
                .comment("非首次开火的后坐力倍率。默认值：1.0")
                .defineInRange("factor", 1.0, 0.0, 1.0);
        RECOIL_FIRE_RATE_PAUSE_FACTOR_PITCH = BUILDER
                .comment("首次开火的竖直后坐力倍率。默认值：3.0")
                .defineInRange("pause_factor_pitch", 3.0, 1.0, 10.0);
        RECOIL_FIRE_RATE_PAUSE_FACTOR_YAW = BUILDER
                .comment("首次开火的水平后坐力倍率。默认值：1.5")
                .defineInRange("pause_factor_yaw", 1.5, 1.0, 10.0);
        RECOIL_FIRE_RATE_DISABLED_GUNS = BUILDER
                .comment("禁用首发后坐力倍率的枪械列表。",
                        "Example: [\"rfp:m2hb\", \"rfp:dshkm\"]")
                .defineList("disabled_guns", List.of("rfp:m2hb", "rfp:dshkm"), it -> it instanceof String);
        RECOIL_STACKING = BUILDER
                .comment("后坐力叠加。默认值：false",
                        "false：保持原逻辑，下一次开火打断上一次开火的后坐力上抬。",
                        "true：每一发开火向上的后坐力作为独立图层叠加；向下的回正部分会被下一发开火打断，",
                        "停火后只有最后一发的向下段生效(相机回落约最后一发的抬升量，之前叠加的抬升保留)。")
                .define("recoil_stacking", false);
        BUILDER.pop();
        BUILDER.push("inaccuracy_modifier");
        SPREAD_RAMP_ENABLED = BUILDER
                .comment("是否启用连射惩罚。默认值：false")
                .define("enabled", false);
        SPREAD_RAMP_INCREMENT = BUILDER
                .comment("每次开火增加的散布比例。默认值：0.03")
                .defineInRange("increment", 0.03, 0.0, 1.0);
        SPREAD_RAMP_FLAT_INCREMENT = BUILDER
                .comment("每次开火增加的散布。默认值：0.02")
                .defineInRange("flat_increment", 0.02, 0.0, 10.0);
        SPREAD_RAMP_MAX_STACKS = BUILDER
                .comment("连射惩罚的最大应用次数。默认值：30")
                .defineInRange("max_stacks", 30, 0, 1000);
        SPREAD_RAMP_DECAY_DELAY_MS = BUILDER
                .comment("枪械 data 声明连射惩罚但省略 cooldown_delay 时使用的毫秒数。默认值：200")
                .defineInRange("decay_delay_ms", 200, 0, 10000);
        SPREAD_RAMP_DECAY = BUILDER
                .comment("回正散布的速度。默认值：0.1")
                .defineInRange("decay", 0.10, 0.0, 1.0);
        SPREAD_BLEND_MODE = BUILDER
                .comment("枪械散布混合状态。可选：false / addend / multiplier / percent。默认值：false",
                        "false：保持原逻辑，按优先级只取一个状态。",
                        "addend：Σ(所有非 STAND 状态散布) − (N−1)×STAND。",
                        "percent：最小散布状态散布 × Σ(其它状态散布/STAND)。",
                        "multiplier：最小散布状态散布 × ∏(其它状态散布/STAND)。")
                .define("spread_blend_mode", com.ssscript.taczfixes.common.util.SpreadBlend.defaultMode());
        JUMP_INACCURACY_DEFAULT_MULTIPLIER = BUILDER
                .comment("默认滞空散布倍率。默认值：1.2")
                .defineInRange("jump_default_multiplier", 1.2, 0.0, 10.0);
        JUMP_INACCURACY_DEFAULT_SPEED = BUILDER
                .comment("默认滞空散布回正速度。默认值：0.2")
                .defineInRange("jump_default_speed", 0.2, 0.01, 1.0);
        BUILDER.pop();
        SPECS.put("shooting_feel", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("bullet_ricochet");
        BULLET_RICOCHET_ENABLE = BUILDER
                .comment("是否启用跳弹。默认值：true")
                .define("enable", true);
        BULLET_RICOCHET_MIN_ANGLE = BUILDER
                .comment("跳弹所需的最小入射角。默认值：60")
                .defineInRange("min_angle", 60.0, 0.0, 90.0);
        BULLET_RICOCHET_MAX_ANGLE = BUILDER
                .comment("超出此入射角后跳弹概率等同于最大跳弹概率。默认值：90")
                .defineInRange("max_angle", 90.0, 0.0, 90.0);
        BULLET_RICOCHET_CHANCE_MIN = BUILDER
                .comment("以跳弹所需的最小入射角撞击方块时发生跳弹的概率。默认值：0")
                .defineInRange("chance_min", 0.0, 0.0, 1.0);
        BULLET_RICOCHET_CHANCE_MAX = BUILDER
                .comment("最大跳弹概率。默认值：1")
                .defineInRange("chance_max", 1.0, 0.0, 1.0);
        BULLET_RICOCHET_BLOCK_TAGS = BUILDER
                .comment("子弹碰撞方块时，会发生跳弹的方块列表。",
                        "Example: [\"minecraft:mineable/pickaxe\"]")
                .defineList("block_tags", List.of("minecraft:mineable/pickaxe"), it -> it instanceof String);
        BULLET_RICOCHET_DISABLED_GUNS = BUILDER
                .comment("禁用跳弹的枪械列表。",
                        "Example: [\"ts:c4\"]")
                .defineList("disabled_guns", List.of("ts:c4"), it -> it instanceof String);
        BULLET_RICOCHET_REFLECT_ANGLE_RATIO_MIN = BUILDER
                .comment("每次跳弹时，反射角的余角与入射角的余角之比的最小值。默认值：0.25")
                .defineInRange("reflect_angle_ratio_min", 0.25, 0.0, 1.0);
        BULLET_RICOCHET_REFLECT_ANGLE_RATIO_MAX = BUILDER
                .comment("每次跳弹时，反射角的余角与入射角的余角之比的最大值。默认值：1.0")
                .defineInRange("reflect_angle_ratio_max", 1.0, 0.0, 1.0);
        BULLET_RICOCHET_TOP_BOTTOM_ENABLE = BUILDER
                .comment("是否允许子弹在命中方块顶面或底面时发生跳弹。默认值：false")
                .define("top_bottom_enable", false);
        BUILDER.pop();
        SPECS.put("ricochet", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("block_penetration");
        BLOCK_PENETRATION_ENABLED = BUILDER
                .comment("是否允许子弹根据伤害、穿甲能力和方块硬度穿透方块。默认值：true")
                .define("enabled", true);
        ENTITY_PENETRATION_TAKEOVER = BUILDER
                .comment("是否使用本模组的穿透预算接管 TaCZ 实体穿透。默认值：true")
                .define("entity_penetration_takeover", true);
        BLOCK_PENETRATION_SCALE = BUILDER
                .comment("子弹穿透能力倍率。默认值：0.25")
                .defineInRange("penetration_scale", 0.25, 0.01, 2.0);
        BLOCK_PENETRATION_VARIATION = BUILDER
                .comment("穿透能力倍率的随机浮动值。最终倍率在 1.0 上下浮动此值。默认值：0.5")
                .defineInRange("penetration_variation", 0.5, 0.0, 1.0);
        BLOCK_PENETRATION_DAMAGE_REDUCTION = BUILDER
                .comment("穿透预算耗尽时伤害的衰减比例。0.0 不衰减，1.0 衰减至 0。默认值：1.0")
                .defineInRange("pierce_damage_reduction", 1.0, 0.0, 1.0);
        BUILDER.push("type_multipliers");
        BLOCK_PENETRATION_TYPE_MULTIPLIERS.put("sniper", BUILDER
                .comment("狙击枪穿透类型倍率。默认值：2.0")
                .defineInRange("type_sniper_multiplier", 2.0, 0.0, 10.0));
        BLOCK_PENETRATION_TYPE_MULTIPLIERS.put("rifle", BUILDER
                .comment("步枪穿透类型倍率。默认值：1.0")
                .defineInRange("type_rifle_multiplier", 1.0, 0.0, 10.0));
        BLOCK_PENETRATION_TYPE_MULTIPLIERS.put("dmr", BUILDER
                .comment("射手步枪穿透类型倍率。默认值：1.5")
                .defineInRange("type_dmr_multiplier", 1.5, 0.0, 10.0));
        BLOCK_PENETRATION_TYPE_MULTIPLIERS.put("mg", BUILDER
                .comment("机枪穿透类型倍率。默认值：1.25")
                .defineInRange("type_mg_multiplier", 1.25, 0.0, 10.0));
        BLOCK_PENETRATION_TYPE_MULTIPLIERS.put("shotgun", BUILDER
                .comment("霰弹枪穿透类型倍率。默认值：0.5")
                .defineInRange("type_shotgun_multiplier", 0.5, 0.0, 10.0));
        BLOCK_PENETRATION_TYPE_MULTIPLIERS.put("smg", BUILDER
                .comment("冲锋枪穿透类型倍率。默认值：0.5")
                .defineInRange("type_smg_multiplier", 0.5, 0.0, 10.0));
        BLOCK_PENETRATION_TYPE_MULTIPLIERS.put("pistol", BUILDER
                .comment("手枪穿透类型倍率。默认值：0.75")
                .defineInRange("type_pistol_multiplier", 0.75, 0.0, 10.0));
        BLOCK_PENETRATION_TYPE_MULTIPLIERS.put("rpg", BUILDER
                .comment("火箭筒穿透类型倍率。默认值：2.0")
                .defineInRange("type_rpg_multiplier", 2.0, 0.0, 10.0));
        BLOCK_PENETRATION_TYPE_MULTIPLIERS.put("other", BUILDER
                .comment("其它枪械穿透类型倍率。默认值：1.0")
                .defineInRange("type_other_multiplier", 1.0, 0.0, 10.0));
        BUILDER.pop();
        BUILDER.pop();
        SPECS.put("block_penetration", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("wind");
        WIND_ENABLED = BUILDER.comment("是否启用子弹风偏。").define("enabled", true);
        WIND_CHANGE_SPEED = BUILDER.comment("风向和风速向目标值变化的速率（每秒）。0 表示保持初始状态。")
                .defineInRange("change_speed", 0.1, 0.0, 2.0);
        WIND_CLEAR_MIN_SPEED = BUILDER.comment("晴天最低风速（米/秒）。")
                .defineInRange("clear_min_speed", 2.0, 0.0, 100.0);
        WIND_CLEAR_MAX_SPEED = BUILDER.comment("晴天最高风速（米/秒）。")
                .defineInRange("clear_max_speed", 10.0, 0.0, 100.0);
        WIND_RAIN_MIN_SPEED = BUILDER.comment("雨天最低风速（米/秒）。")
                .defineInRange("rain_min_speed", 10.0, 0.0, 100.0);
        WIND_RAIN_MAX_SPEED = BUILDER.comment("雨天最高风速（米/秒）。")
                .defineInRange("rain_max_speed", 20.0, 0.0, 100.0);
        WIND_THUNDER_MIN_SPEED = BUILDER.comment("雷暴最低风速（米/秒）。")
                .defineInRange("thunder_min_speed", 20.0, 0.0, 100.0);
        WIND_THUNDER_MAX_SPEED = BUILDER.comment("雷暴最高风速（米/秒）。")
                .defineInRange("thunder_max_speed", 40.0, 0.0, 100.0);
        BUILDER.pop();
        SPECS.put("wind", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("recoil_knockback");
        RECOIL_KNOCKBACK_ENABLED = BUILDER
                .comment("是否启用开火击退。默认值：false")
                .define("enable", false);
        RECOIL_KNOCKBACK_MULTIPLIER = BUILDER
                .comment("开火击退的力度大小。默认值：0.01")
                .defineInRange("multiplier", 0.01, 0.0, 1.0);
        RECOIL_KNOCKBACK_SNEAK_MULTIPLIER = BUILDER
                .comment("潜行时开火击退的力度大小。默认值：0.005")
                .defineInRange("sneak_multiplier", 0.005, 0.0, 1.0);
        RECOIL_KNOCKBACK_SEMI_FACTOR = BUILDER
                .comment("半自动模式的开火击退力度倍率。默认值：4")
                .defineInRange("semi_factor", 4.0, 1.0, 10.0);
        BURST_BLOCK_ATTACHMENTS = BUILDER
                .comment("禁用连发模式的配件列表。",
                        "Example: [\"ccrp:ammo_mod_hap\"]")
                .defineList("burst_block_attachments", List.of("ccrp:ammo_mod_hap"), it -> it instanceof String);
        EXPLOSION_BULLET_ONLY = BUILDER
                .comment("爆炸击退是否仅对子弹生效。默认值：true")
                .define("explosion_bullet_only", false);
        PENETRATION_BLOCKED_ENTITIES = BUILDER
                .comment("子弹无法穿透的实体列表。",
                        "Example: [\"irons_spellbooks:shield\"]")
                .defineList("unpierceable_entities", List.of("irons_spellbooks:shield"), it -> it instanceof String);
        DAMAGE_REDUCTION_ENTITIES = BUILDER
                .comment("降低指定实体所受子弹伤害的列表。格式: \"entity_id,reduction\"",
                        "\"entity_id\"为其命名空间id，\"reduction\"为其降低伤害的比例。")
                .defineList("damage_reduction_entities", List.of("irons_spellbooks:shield,0.95"), it -> it instanceof String);
        BULLET_IGNORE_ENTITY_ENABLE = BUILDER
                .comment("子弹命中实体后，此子弹是否在一定时间内忽略此实体。默认值：true")
                .define("ignore_damaged_entity_enable", true);
        BULLET_IGNORE_ENTITY_COOLDOWN_MS = BUILDER
                .comment("子弹命中实体后，此子弹忽略此实体的时间。默认值：500")
                .defineInRange("ignore_damaged_entity_cooldown_ms", 500, 0, 600000);
        BUILDER.pop();
        SPECS.put("recoil_knockback", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("gun_light");
        GUN_LIGHT_MAX_LIGHTS = BUILDER
                .comment("枪械动态光照的最大同时存在光源数量。默认值：1024")
                .defineInRange("max_lights", 1024, 1, 16384);
        GUN_LIGHT_DISABLED_GUNS = BUILDER
                .comment("禁用动态光照的枪械列表（黑名单），优先级高于 data 与全局配置。",
                        "Example: [\"tacz:ak47\"]")
                .defineListAllowEmpty("blacklist", List.of(), value -> value instanceof String text && !text.isBlank());

        BUILDER.push("muzzle_adjust");
        GUN_LIGHT_MUZZLE_ADJUST = new GunLightTypeConfig(BUILDER, true);
        BUILDER.pop();

        for (String gunType : GUN_LIGHT_TYPE_NAMES) {
            BUILDER.push(gunType);
            GUN_LIGHT_TYPE_CONFIGS.put(gunType, new GunLightTypeConfig(BUILDER));
            BUILDER.pop();
        }

        BUILDER.pop();
        SPECS.put("gun_light", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("fire_noise");
        FIRE_NOISE_MAX = BUILDER
                .comment("开火噪音的最大值。默认值：2000")
                .defineInRange("max", 2000, 0, 1000000);
        FIRE_NOISE_FILTER_THRESHOLD = BUILDER
                .comment("噪音超过此值后开始受到低通滤波影响。默认值：1000")
                .defineInRange("filter_threshold", 1000, 0, 1000000);
        FIRE_NOISE_FILTER_STRENGTH = BUILDER
                .comment("噪音滤波的衰减倍率，设为 0 可关闭滤波。默认值：1.0")
                .defineInRange("filter_strength", 1.0, 0.0, 2.0);
        FIRE_NOISE_SOUND_PROOFING_FILTER_STRENGTH = BUILDER
                .comment("完全隔音时的低通滤波强度，设为 0 可关闭该滤波。默认值：1.0")
                .defineInRange("sound_proofing_filter_strength", 1.0, 0.0, 1.0);
        FIRE_NOISE_TINNITUS_THRESHOLD = BUILDER
                .comment("噪音超过此值后开始出现耳鸣。默认值：1500")
                .defineInRange("tinnitus_threshold", 1500, 0, 1000000);
        FIRE_NOISE_TINNITUS_STRENGTH = BUILDER
                .comment("噪音达到最大值时的耳鸣音量，设为 0 可关闭耳鸣。默认值：0.4")
                .defineInRange("tinnitus_strength", 0.40, 0.0, 1.0);
        FIRE_NOISE_DECAY_PER_TICK_SEVERE = BUILDER
                .comment("两个阈值都触发后，停火时每 tick 减少的噪音值。默认值：10")
                .defineInRange("decay_per_tick_severe", 10, 0, 1000000);
        FIRE_NOISE_DECAY_PER_TICK_MILD = BUILDER
                .comment("只有一个阈值触发后，停火时每 tick 减少的噪音值。默认值：30")
                .defineInRange("decay_per_tick_mild", 30, 0, 1000000);
        FIRE_NOISE_DECAY_PER_TICK_UNAFFECTED = BUILDER
                .comment("两个阈值都未触发时，停火时每 tick 减少的噪音值。默认值：100")
                .defineInRange("decay_per_tick_unaffected", 100, 0, 1000000);
        FIRE_NOISE_SUPPRESSOR_MULTIPLIER = BUILDER
                .comment("安装消音器后的开火噪音倍率。默认值：0.2")
                .defineInRange("suppressor_multiplier", 0.2, 0.0, 10.0);
        BUILDER.push("gun_types");
        var fireNoiseTypes = new java.util.LinkedHashMap<String, ForgeConfigSpec.IntValue>();
        fireNoiseTypes.put("pistol", BUILDER
                .comment("手枪每发开火增加的噪音值。默认值：35")
                .defineInRange("pistol", 35, 0, 1000000));
        fireNoiseTypes.put("sniper", BUILDER
                .comment("狙击枪每发开火增加的噪音值。默认值：320")
                .defineInRange("sniper", 320, 0, 1000000));
        fireNoiseTypes.put("rifle", BUILDER
                .comment("步枪每发开火增加的噪音值。默认值：50")
                .defineInRange("rifle", 50, 0, 1000000));
        fireNoiseTypes.put("shotgun", BUILDER
                .comment("霰弹枪每发开火增加的噪音值。默认值：100")
                .defineInRange("shotgun", 100, 0, 1000000));
        fireNoiseTypes.put("smg", BUILDER
                .comment("冲锋枪每发开火增加的噪音值。默认值：35")
                .defineInRange("smg", 35, 0, 1000000));
        fireNoiseTypes.put("rpg", BUILDER
                .comment("火箭筒每发开火增加的噪音值。默认值：800")
                .defineInRange("rpg", 800, 0, 1000000));
        fireNoiseTypes.put("mg", BUILDER
                .comment("机枪每发开火增加的噪音值。默认值：65")
                .defineInRange("mg", 65, 0, 1000000));
        fireNoiseTypes.put("dmr", BUILDER
                .comment("精确射手步枪每发开火增加的噪音值。默认值：120")
                .defineInRange("dmr", 120, 0, 1000000));
        fireNoiseTypes.put("other", BUILDER
                .comment("其它类型枪械每发开火增加的噪音值。默认值：100")
                .defineInRange("other", 100, 0, 1000000));
        FIRE_NOISE_TYPES = java.util.Collections.unmodifiableMap(fireNoiseTypes);
        BUILDER.pop();
        BUILDER.pop();
        SPECS.put("fire_noise", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("stepless_zoom");

        STEPLESS_ZOOM_ENABLED = BUILDER
                .comment("是否启用瞄具无极变倍功能。默认值：true")
                .define("enabled", true);
        STEPLESS_ZOOM_CTRL_MULTIPLIER = BUILDER
                .comment("按住 Ctrl 滚动滚轮时，倍率调整速度的倍率。默认值：4")
                .defineInRange("zoom_ctrl_multiplier", 4.0, 1.0, 10.0);
        STEPLESS_ZOOM_ALT_MULTIPLIER = BUILDER
                .comment("按住 Alt 滚动滚轮时，倍率调整速度的倍率。默认值：0.25")
                .defineInRange("zoom_alt_multiplier", 0.25, 0.1, 1.0);
        STEPLESS_ZOOM_GLOBAL_ENABLED = BUILDER
                .comment("是否开启全局无极变倍。默认值：false",
                        "开启后筒状瞄具默认启用无极变倍。")
                .define("global_enabled", false);
        STEPLESS_ZOOM_GLOBAL_SPEED = BUILDER
                .comment("全局无极变倍的倍率调整速度。默认值：0.5")
                .defineInRange("global_speed", 0.5, 0.01, 10.0);

        BUILDER.pop();
        BUILDER.push("dynamic_crosshair");
        DYNAMIC_CROSSHAIR_ENABLED = BUILDER
                .comment("是否启用动态准星。默认值：true")
                .define("enabled", true);
        DYNAMIC_CROSSHAIR_FACTOR = BUILDER
                .comment("动态准星扩散强度倍率。默认值：1.0")
                .defineInRange("factor", 1.0, 0.0, 5.0);
        DYNAMIC_CROSSHAIR_FIRE_EXPANSION = BUILDER
                .comment("开火瞬间准星扩散倍率。默认值：2.0")
                .defineInRange("fire_expansion", 2.0, 1.0, 10.0);
        DYNAMIC_CROSSHAIR_RECOVER_SECONDS = BUILDER
                .comment("准星扩散恢复时间。默认值：0.25")
                .defineInRange("recover_seconds", 0.25, 0.0, 2.0);
        DYNAMIC_CROSSHAIR_SPEED_STILL_FACTOR = BUILDER
                .comment("静止准星扩散倍率。默认值：0.75")
                .defineInRange("speed_still_factor", 0.75, 0.0, 5.0);
        DYNAMIC_CROSSHAIR_SPEED_MAX = BUILDER
                .comment("最大准星扩散所需速度。默认值：6.0")
                .defineInRange("speed_max", 6.0, 0.1, 50.0);
        DYNAMIC_CROSSHAIR_SPEED_MAX_FACTOR = BUILDER
                .comment("最大准星扩散倍率。默认值：1.25")
                .defineInRange("speed_max_factor", 1.25, 0.0, 5.0);
        BLOCKED_CROSSHAIR_ENABLED = BUILDER
                .comment("是否启用阻挡提示。默认值：true")
                .define("blocked_crosshair_enabled", true);
        BLOCKED_CROSSHAIR_SIZE = BUILDER
                .comment("阻挡提示的显示大小。默认值：10")
                .defineInRange("blocked_crosshair_size", 10, 4, 32);
        BUILDER.pop();
        SPECS.put("aiming", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("refit");

        REFIT_POS_ALTER_ENABLED = BUILDER
                .comment("是否对 grip、laser、scope、stock 和自定义配件槽启用配件定位调整。默认值：true")
                .define("pos_alter_enabled", true);
        REFIT_POS_ALTER_MAX = BUILDER
                .comment("配件定位调整的最大值。默认值：2.0")
                .defineInRange("pos_alter_max", 2.0, -10.0, 10.0);
        REFIT_POS_ALTER_MIN = BUILDER
                .comment("配件定位调整的最小值。默认值：-2.0")
                .defineInRange("pos_alter_min", -2.0, -10.0, 10.0);

        HIDE_UNAVAILABLE_DEFAULT_SLOTS = BUILDER
                .comment("是否隐藏不可用的默认配件槽。默认值：false")
                .define("hide_unavailable_default_slots", false);

        VIRTUAL_ATTACHMENTS = BUILDER
                .comment("是否开启虚拟配件。默认值：creative",
                        "开启后配件拆下不返还背包、安装不消耗, 改装界面候选栏显示所有可用配件。")
                .defineEnum("virtual_attachments", VirtualAttachmentsMode.CREATIVE);

        REFITSCREEN_SHOW_PRESET_BUTTONS = BUILDER
                .comment("是否显示\"保存改装方案\"和\"加载改装方案\"按钮。默认值：true")
                .define("show_preset_buttons", true);

        REFITSCREEN_SHOW_SEARCH_BOX = BUILDER
                .comment("是否显示改装界面的搜索框。默认值：true")
                .define("show_search_box", true);

        REFITSCREEN_ATTACHMENT_PROPERTY_PREVIEW = BUILDER
                .comment("鼠标悬停在候选配件上时，是否在图表中预览安装后的枪械属性。默认值：true")
                .define("attachment_property_preview", true);

        REFITSCREEN_SHOW_RECOLOR_BUTTON = BUILDER
                .comment("是否显示改装界面的调色按钮。默认值：true")
                .define("show_recolor_button", true);

        REFIT_SLOT_SIZE = BUILDER
                .comment("配件槽尺寸。默认值：1.0")
                .defineInRange("slot_size", 1.0, 0.5, 2.0);

        REFIT_TOAST_DURATION_MS = BUILDER
                .comment("改装界面提示文字的显示时长（毫秒）。默认值：1000")
                .defineInRange("toast_duration_ms", 1000, 100, 10000);

        REFIT_TOAST_FADE_MS = BUILDER
                .comment("改装界面提示文字开始淡出的时长（毫秒）。默认值：500")
                .defineInRange("toast_fade_ms", 500, 0, 5000);

        REFIT_VIEW_ZOOM_MIN = BUILDER
                .comment("改装视角模式下，滚轮缩放的最小倍率。默认值：0.5")
                .defineInRange("view_zoom_min", 0.5, 0.05, 1.0);

        REFIT_VIEW_ZOOM_MAX = BUILDER
                .comment("改装视角模式下，滚轮缩放的最大倍率。默认值：4")
                .defineInRange("view_zoom_max", 4.0, 1.0, 100.0);

        REFIT_BUTTON_OPACITY = BUILDER
                .comment("改装界面按钮背景的不透明度。0=全透明，1=不透明。默认值：0.45")
                .defineInRange("button_opacity", 0.45, 0.0, 1.0);

        REFIT_POINT_DEFAULT_CONSUME = BUILDER
                .comment("配件改装点数的全局默认消耗。默认值：0")
                .defineInRange("point_default_consume", 0, 0, 100);

        RECOLOR_HUE_WEIGHT = BUILDER
                .comment("调色分组的色相权重。默认值：2.0")
                .defineInRange("recolor_hue_weight", 2.0, 0.0, 20.0);
        RECOLOR_SATURATION_WEIGHT = BUILDER
                .comment("调色分组的饱和度权重。默认值：1.0")
                .defineInRange("recolor_saturation_weight", 1.0, 0.0, 20.0);
        RECOLOR_LIGHTNESS_WEIGHT = BUILDER
                .comment("调色分组的亮度权重。默认值：1.0")
                .defineInRange("recolor_lightness_weight", 1.0, 0.0, 20.0);

        BUILDER.pop();
        SPECS.put("refit", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("auto_craft");
        AUTO_CRAFT_ENABLED = BUILDER
                .comment("是否开启工作台自动合成功能。默认值：true")
                .define("enabled", true);
        AUTO_CRAFT_BASE_SECONDS = BUILDER
                .comment("每次自动合成的基础时长。默认值：0.1")
                .defineInRange("base_seconds", 0.1, 0.0, 60.0);
        AUTO_CRAFT_SECONDS_PER_TYPE = BUILDER
                .comment("配方中每种材料增加的时长。默认值：0.25")
                .defineInRange("seconds_per_type", 0.25, 0.0, 10.0);
        AUTO_CRAFT_SECONDS_PER_ITEM = BUILDER
                .comment("配方中每个材料增加的时长。默认值：0.05")
                .defineInRange("seconds_per_item", 0.05, 0.0, 10.0);
        AUTO_CRAFT_COOLDOWN_SECONDS = BUILDER
                .comment("每次完成合成后的冷却时长。默认值：0.1")
                .defineInRange("cooldown_seconds", 0.1, 0.0, 60.0);
        GUN_SMITH_TABLE_POWER_MAX = BUILDER
                .comment("枪械工作台容纳FE的上限。默认值：0")
                .defineInRange("power_capacity", 0, 0, Integer.MAX_VALUE);
        GUN_SMITH_TABLE_AUTO_CONSUMPTION = BUILDER
                .comment("枪械工作台自动合成消耗FE的速度。默认值：0")
                .defineInRange("auto_consumption", 0, 0, Integer.MAX_VALUE);
        BUILDER.pop();
        SPECS.put("auto_craft", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("blocking");
        BLOCKING_ENABLE = BUILDER
                .comment("是否启用方块阻挡开火。默认值：true")
                .define("enable", true);
        BLOCKING_ENTITY_ENABLE = BUILDER
                .comment("是否启用实体阻挡。默认值：false")
                .define("entity_enable", false);
        BLOCKING_DISTANCE_MAX = BUILDER
                .comment("前方多少格内有方块或实体时开始启用阻挡。默认值：0.6")
                .defineInRange("distance_max", 0.6, 0.0, 10.0);
        BLOCKING_DISTANCE_MIN = BUILDER
                .comment("与前方方块的距离小于等于此数值时，旋转角度/后退为最大值。默认值：0.3")
                .defineInRange("distance_min", 0.3, 0.0, 10.0);
        BLOCKING_ANGLE = BUILDER
                .comment("旋转角度最大值。默认值：75.0")
                .defineInRange("angle", 75.0, -360.0, 360.0);
        BLOCKING_BACK_OFF = BUILDER
                .comment("后退格数最大值。默认值：0.125")
                .defineInRange("back_off", 0.125, 0.0, 10.0);
        BLOCKING_OFFSET_YAW = BUILDER
                .comment("阻挡时模型水平移动格数(负数向左, 正数向右)。默认值：-0.25")
                .defineInRange("offset_yaw", -0.25, -10.0, 10.0);
        BLOCKING_DEFLECTION = BUILDER
                .comment("子弹发射位置偏移倍率。默认值：1.5")
                .defineInRange("deflection", 1.5, 0.0, 100.0);
        BLOCKING_DISABLE_FIRE = BUILDER
                .comment("到障碍距离小于此值时禁止开火。默认值：0.35")
                .defineInRange("disable_fire", 0.35, 0.0, 10.0);
        BLOCKING_DISABLE_AIMING = BUILDER
                .comment("当到前方方块的距离小于此值时禁止开镜。默认值：0.5")
                .defineInRange("disable_aiming", 0.5, 0.0, 10.0);
        BLOCKING_FACING = BUILDER
                .comment("非双持时非手枪的偏转方向。默认值：180")
                .defineInRange("facing", 180.0, -360.0, 360.0);
        BLOCKING_FACING_PISTOL = BUILDER
                .comment("非双持时手枪的偏转方向。默认值：90")
                .defineInRange("facing_pistol", 90.0, -360.0, 360.0);
        BLOCKING_FACING_DUAL_WIELD = BUILDER
                .comment("双持时的偏转方向。默认值：90")
                .defineInRange("facing_dual_wield", 90.0, -360.0, 360.0);
        BLOCKING_SHOT_MULTIPLIER_MAX = BUILDER
                .comment("子弹偏转角视觉补偿系数上限。默认值：2.50")
                .defineInRange("shot_multiplier_max", 2.50, 0.0, 10.0);
        BLOCKING_SHOT_MULTIPLIER_MIN = BUILDER
                .comment("子弹偏转角视觉补偿系数下限。默认值：1.67")
                .defineInRange("shot_multiplier_min", 1.67, 0.0, 10.0);
        PREVENT_SHOOTING_UNDERWATER = BUILDER
                .comment("是否阻止水下开火。默认值：true")
                .define("prevent_shooting_underwater", true);
        BUILDER.pop();
        SPECS.put("blocking", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("compat");
        CREATE_CONTRAPTION_BULLET_COLLISION = BUILDER
                .comment("是否让 TaCZ 子弹被机械动力动态结构阻挡。默认值：true",
                        "需要 Create 模组。")
                .define("create_contraption_bullet_collision", true);
        BULLET_PIERCE_GLASS = BUILDER
                .comment("是否允许子弹击碎玻璃后继续飞行。默认值：true")
                .define("bullet_pierce_glass", true);
        DISABLE_ARCANA_MAGNIFICATION_FOR_SIGHT = BUILDER
                .comment("是否在使用非筒状瞄具时禁用镜内放大。默认值：true",
                        "需要TaCZ: Arcana模组。")
                .define("disable_arcana_magnification_for_sight", true);
        PARCOOL_SLIDE_AS_MOVE_INACCURACY = BUILDER
                .comment("滑铲时，应用移动时而非爬行时的腰射散布。默认值：true",
                        "需要ParCool模组。")
                .define("parcool_slide_as_move_inaccuracy", true);
        DISABLE_PARCOOL_CHARGE_JUMP_ANIMATION = BUILDER
                .comment("手持枪械时，是否禁用ParCool蓄力跳跃动画。默认值：true")
                .define("disable_parcool_charge_jump_animation", true);
        DISABLE_TRACKING_AFTER_PENETRATION = BUILDER
                .comment("子弹穿透实体后是否失去追踪。默认值：true",
                        "需要GunsmithLib模组的追踪功能。")
                .define("disable_tracking_after_penetration", true);
        PEEK_HEADSHOT_HEIGHT = BUILDER
                .comment("玩家探头时，从碰撞箱顶部起视为头部的格数。默认值：0.6",
                        "需要GD656Peek模组。")
                .defineInRange("peek_headshot_height", 0.6, 0.0, 1.0);
        ADS_INTERRUPT_SPRINT = BUILDER
                .comment("开镜是否强制打断疾跑。默认值：true")
                .define("ads_interrupt_sprint", true);
        PREVENT_SPRINT_REENGAGE_WHEN_TILT = BUILDER
                .comment("持枪时是否阻止冲刺恢复（防止冲刺触发系列滑块颤抖）。默认值：true",
                        "需要TaCZ Tweaks模组。")
                .define("prevent_sprint_reengage_when_tilt", true);
        PIGLIN_BARTER_ENABLED = BUILDER
                .comment("是否启用猪灵交易TaCZ物品。默认值：true",
                        "false：猪灵不再把下界合金锭当作可交易物，原版行为。")
                .define("piglin_barter_enabled", true);
        AUTO_AIM_WHEN_PEEKING = BUILDER
                .comment("是否启用探头自动开镜。默认值：true",
                        "需要GD656Peek模组。")
                .define("auto_aim_when_peeking", false);
        DISABLE_HITBOXES = BUILDER
                .comment("禁用实体碰撞箱显示。默认值：false")
                .define("disable_hitboxes", false);
        METAL_IMPACT_EFFECTS_ENABLED = BUILDER
                .comment("子弹命中金属方块时播放音效和火星粒子。默认值：true")
                .define("metal_impact_effects", true);
        GUN_CHALLENGES_ENABLED = BUILDER
                .comment("启用枪械挑战的进度记录、挑战页面和完成播报。默认值：true")
                .define("gun_challenges", true);
        DISABLE_AR_GUI_ITEM_BATCHING = BUILDER
                .comment("禁用 Accelerated Rendering 的 GUI 物品批处理。默认值：true")
                .define("disable_ar_gui_item_batching", true);
        AUTO_GRIP_HAND = BUILDER
                .comment("握把缺少手部定位组时，根据配件模型自动推算手腕位置。默认值：true")
                .define("auto_grip_hand", true);
        GUN_TRANSLUCENT_RENDER = BUILDER
                .comment("允许枪械和配件使用半透明渲染。开启后可能影响渲染性能与透明排序。默认值：true")
                .define("gun_translucent_render", true);
        AMMO_EMC_BLACKLIST = BUILDER
                .comment("不计入枪械弹匣 EMC 的弹药 ID 列表。默认值：[\"ts:battery_us\"]")
                .defineListAllowEmpty("ammo_emc_blacklist", List.of("ts:battery_us"),
                        o -> o instanceof String);
        BUILDER.pop();

        BUILDER.push("third_person");  
        DISABLE_THIRD_PERSON = BUILDER
                .comment("禁用切换第三人称视角。默认值：false")
                .define("disable_third_person", false);
        SHOULDER_VIEW_ENABLED = BUILDER
                .comment("持枪时将第三人称背面视角切换为越肩视角。默认值：true")
                .define("shoulder_view", true);
        THIRD_PERSON_ADS_ENABLED = BUILDER
                .comment("在第三人称背面视角开镜时临时切换到第一人称。默认值：true")
                .define("third_person_ads", true);
        THIRD_PERSON_ANIMATION_TRACKING = BUILDER
                .comment("是否在第三人称中追踪枪械第一人称动画并应用到手臂和头部。默认值：true")
                .define("third_person_animation_tracking", true);
        THIRD_PERSON_ANIMATION_TRACKING_DISTANCE = BUILDER
                .comment("第三人称手持枪械启用动画追踪和高模渲染的最大距离（格）。设为 0 时始终优先使用低模。默认值：16")
                .defineInRange("third_person_animation_tracking_distance", 16, 0, Integer.MAX_VALUE);
        THIRD_PERSON_ANIMATION_TRACKING_BLACKLIST = BUILDER
                .comment("禁用第三人称动画追踪的枪械或 LRTactical 武器 ID。主副手分别判断。",
                        "示例：[\"tacz:ak47\", \"cibr:katana\"]")
                .defineListAllowEmpty("third_person_animation_tracking_blacklist", List.of(),
                        value -> value instanceof String text && !text.isBlank());
        BUILDER.pop();

        BUILDER.push("gun_pack");
        GUN_PACK_BUTTON_OFFSET_X = BUILDER
                .comment("主菜单/暂停界面枪包管理按钮的水平偏移（像素）。默认值：0")
                .defineInRange("button_offset_x", 0, -400, 400);
        GUN_PACK_BUTTON_OFFSET_Y = BUILDER
                .comment("主菜单/暂停界面枪包管理按钮的垂直偏移（像素）。默认值：0")
                .defineInRange("button_offset_y", 0, -400, 400);
        GUN_PACK_BUTTON_SIZE = BUILDER
                .comment("主菜单/暂停界面枪包管理按钮的尺寸（像素）。默认值：20")
                .defineInRange("button_size", 20, 8, 40);
        BUILDER.pop();

        BUILDER.push("gun_spell");
        GUN_SPELL_ENABLED = BUILDER
                .comment("是否允许通过奥术铁砧为枪械注入 Iron's Spells 'n Spellbooks 的法术。",
                        "需要 Iron's Spells 'n Spellbooks 模组。默认值：true")
                .define("enabled", true);
        GUN_SPELL_COUNT = BUILDER
                .comment("每把枪械可注入的法术数量。默认值：1")
                .defineInRange("count", 1, 1, 16);
        GUN_SPELL_COOLDOWN = BUILDER
                .comment("枪械发动法术后的最小触发冷却(秒); 冷却期间无法再次触发法术。默认值：0.5")
                .defineInRange("cooldown", 0.5, 0.0, 3600.0);
        GUN_SPELL_MANA_MULTIPLIER = BUILDER
                .comment("枪械注入法术的法力值消耗倍率。默认值：0.5")
                .defineInRange("mana_consume_multiplier", 0.5, 0.0, 100.0);
        GUN_SPELL_COOLDOWN_MULTIPLIER = BUILDER
                .comment("枪械注入法术的自身冷却时间倍率。默认值：0.5")
                .defineInRange("cooldown_multiplier", 0.5, 0.0, 100.0);
        BUILDER.pop();
        SPECS.put("compat", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("gun_enchantment");
        GUN_ENCHANTMENT_ENABLED = BUILDER
                .comment("是否启用枪械附魔。默认值：true")
                .define("enabled", true);
        GUN_ENCHANTMENT_VALUE = BUILDER
                .comment("枪械的附魔能力值。默认值：25")
                .defineInRange("enchantment_value", 25, 1, 100);
        GUN_ENCHANT_IGNORE_CONFLICT = BUILDER
                .comment("是否允许冲突附魔同时存在。",
                        "默认值：true")
                .define("ignore_conflicts", true);

        BUILDER.push("common");
        ENCH_POWER_BULLET_MULT = BUILDER
                .comment("力量：每级提升的子弹伤害倍率。默认值：0.1")
                .defineInRange("power_damage_multiplier_per_level", 0.1, 0.0, 10.0);
        ENCH_SMITE_BULLET_MULT = BUILDER
                .comment("亡灵杀手：每级提升的对亡灵生物的子弹伤害倍率。默认值：0.25")
                .defineInRange("smite_damage_multiplier_per_level", 0.25, 0.0, 10.0);
        ENCH_BANE_BULLET_MULT = BUILDER
                .comment("节肢杀手：每级提升的对节肢生物的子弹伤害倍率。默认值：0.25")
                .defineInRange("bane_of_arthropods_damage_multiplier_per_level", 0.25, 0.0, 10.0);
        ENCH_IMPALING_BULLET_MULT = BUILDER
                .comment("穿刺：每级提升的对水生生物的子弹伤害倍率。默认值：0.25")
                .defineInRange("impaling_damage_multiplier_per_level", 0.25, 0.0, 10.0);
        ENCH_FLAME_IGNITE_TICKS = BUILDER
                .comment("火矢：每级增加的燃烧时间。默认值：20")
                .defineInRange("flame_ignite_ticks_per_level", 20, 0, 1200);
        ENCH_PIERCE_PER_LEVEL = BUILDER
                .comment("穿透：每级增加的穿透实体数量。默认值：1")
                .defineInRange("pierce_per_level", 1, 0, 50);
        ENCH_UNBREAKING_NO_CONSUME_CHANCE = BUILDER
                .comment("耐久：每次开火时，每级不消耗子弹的概率。默认值：0.15")
                .defineInRange("unbreaking_no_consume_chance_per_level", 0.15, 0.0, 1.0);
        ENCH_MENDING_AMMO_PER_KILL = BUILDER
                .comment("经验修补：每次击杀后补充到弹匣的子弹数量。默认值：1")
                .defineInRange("mending_ammo_per_kill", 1, 0, 64);
        ENCH_SHARPNESS_MELEE_DAMAGE = BUILDER
                .comment("锋利：每级提升的近战伤害。默认值：2")
                .defineInRange("sharpness_melee_damage_per_level", 2.0, 0.0, 100.0);
        ENCH_SWEEPING_DISTANCE_MULT = BUILDER
                .comment("横扫之刃：每级提升的近战距离倍率。默认值：0.25")
                .defineInRange("sweeping_distance_multiplier_per_level", 0.25, 0.0, 10.0);
        ENCH_FIRE_ASPECT_MELEE_TICKS = BUILDER
                .comment("火焰附加：每级增加的近战攻击点燃实体时间。默认值：80")
                .defineInRange("fire_aspect_melee_ticks_per_level", 80, 0, 1200);
        ENCH_QUICK_CHARGE_TIME_REDUCTION = BUILDER
                .comment("快速装填：每级减少的换弹时间。默认值：0.1")
                .defineInRange("quick_charge_reload_time_reduction_per_level", 0.1, 0.0, 0.9);
        ENCH_FORTUNE_HEADSHOT_CHANCE_PERCENT_PER_LEVEL = BUILDER
                .comment("时运：每级必定爆头的概率。默认值：25")
                .defineInRange("fortune_headshot_chance_percent_per_level", 25.0, 0.0, 100.0);
        BUILDER.pop();

        BUILDER.push("punch");
        ENCH_PUNCH_BULLET_KNOCKBACK_MULT = BUILDER
                .comment("冲击：每级提升的子弹击退倍率。默认值：0.5")
                .defineInRange("punch_knockback_multiplier_per_level", 0.5, 0.0, 10.0);
        ENCH_PUNCH_BULLET_KNOCKBACK_FLAT = BUILDER
                .comment("冲击：每级增加的子弹击退力度。默认值：0.5")
                .defineInRange("punch_knockback_flat_per_level", 0.5, 0.0, 100.0);
        BUILDER.pop();

        BUILDER.push("knockback");
        ENCH_KNOCKBACK_MELEE_MULT = BUILDER
                .comment("击退：每级提升的近战击退倍率。默认值：0.5")
                .defineInRange("knockback_melee_multiplier_per_level", 0.5, 0.0, 10.0);
        ENCH_KNOCKBACK_MELEE_FLAT = BUILDER
                .comment("击退：每级增加的近战击退力度。默认值：2")
                .defineInRange("knockback_melee_flat_per_level", 2.0, 0.0, 100.0);
        BUILDER.pop();

        BUILDER.push("channeling");
        ENCH_STEAL_LIGHTNING_COOLDOWN_MS = BUILDER
                .comment("引雷：冷却时间。默认值：5000")
                .defineInRange("channeling_cooldown_ms", 5000, 0, 600000);
        ENCH_CHANNELING_TRIGGER_CHANCE = BUILDER
                .comment("引雷：触发概率。默认值：0.3")
                .defineInRange("channeling_trigger_chance", 0.3, 0.0, 1.0);
        ENCH_CHANNELING_ONLY_THUNDER = BUILDER
                .comment("引雷：是否仅在雷暴天气触发。默认值：false")
                .define("channeling_only_in_thunder", false);
        BUILDER.pop();

        BUILDER.push("loyalty");
        ENCH_LOYALTY_RANGE_PER_LEVEL = BUILDER
                .comment("忠诚：每级增加的自动锁定距离，需要GunsmithLib。默认值：80")
                .defineInRange("loyalty_aim_lock_range_per_level", 80, 0, 10000);
        ENCH_LOYALTY_ANGLE_PER_LEVEL = BUILDER
                .comment("忠诚：每级增加的自动锁定角度，需要GunsmithLib。默认值：5")
                .defineInRange("loyalty_aim_lock_angle_per_level", 5, 0, 1000);
        BUILDER.pop();

        BUILDER.push("multishot");
        ENCH_MULTISHOT_EXTRA_COUNT = BUILDER
                .comment("多重射击：每次触发额外发射的弹丸数量。默认值：2")
                .defineInRange("multishot_extra_projectiles", 2, 1, 10);
        ENCH_MULTISHOT_TRIGGER_CHANCE = BUILDER
                .comment("多重射击：每级触发概率。默认值：0.3")
                .defineInRange("multishot_trigger_chance_per_level", 0.3, 0.0, 1.0);
        ENCH_MULTISHOT_SPREAD_ANGLE = BUILDER
                .comment("多重射击：额外弹丸的偏转角度。默认值：10")
                .defineInRange("multishot_spread_angle", 10.0, 0.0, 45.0);
        ENCH_MULTISHOT_COOLDOWN_MS = BUILDER
                .comment("多重射击：冷却时间。默认值：200")
                .defineInRange("multishot_cooldown_ms", 200, 0, 600000);
        BUILDER.pop();

        BUILDER.push("riptide");
        ENCH_RIPTIDE_SPEED_MULT = BUILDER
                .comment("激流：每级提升的子弹飞行速度倍率。默认值：0.5")
                .defineInRange("riptide_speed_multiplier_per_level", 0.5, 0.0, 10.0);
        ENCH_RIPTIDE_DAMAGE_MULT = BUILDER
                .comment("激流：每级提升的子弹伤害倍率。默认值：0.25")
                .defineInRange("riptide_damage_multiplier_per_level", 0.25, 0.0, 10.0);
        BUILDER.pop();

        BUILDER.push("efficiency");
        ENCH_EFFICIENCY_FIRE_RATE_PERCENT_PER_LEVEL = BUILDER
                .comment("效率：每级提升的射速。默认值：3%")
                .defineInRange("efficiency_fire_rate_percent_per_level", 3.0, 0.0, 100.0);
        ENCH_EFFICIENCY_BOLT_TIME_REDUCTION_PERCENT_PER_LEVEL = BUILDER
                .comment("效率：每级缩减的栓动拉栓时长。默认值：3%")
                .defineInRange("efficiency_bolt_time_reduction_percent_per_level", 3.0, 0.0, 90.0);
        BUILDER.pop();

        BUILDER.push("overload");
        ENCH_OVERLOAD_DAMAGE_PERCENT = BUILDER
                .comment("过载：每级增加的伤害。默认值：50%")
                .defineInRange("overload_damage_percent", 50.0, 0.0, 1000.0);
        ENCH_OVERLOAD_MAX_LEVEL = BUILDER
                .comment("过载：附魔的最大等级。默认值：4")
                .defineInRange("overload_max_level", 4, 1, 10);
        ENCH_OVERLOAD_ANVIL_MULT = BUILDER
                .comment("过载：经验等级乘数。",
                        "默认值：4")
                .defineInRange("overload_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("annihilation");
        ENCH_ANNIHILATION_DAMAGE_PERCENT = BUILDER
                .comment("湮灭：每级额外造成的虚空伤害。默认值：10%")
                .defineInRange("annihilation_damage_percent_per_level", 10.0, 0.0, 1000.0);
        ENCH_ANNIHILATION_MAX_LEVEL = BUILDER
                .comment("湮灭：附魔的最大等级。默认值：3")
                .defineInRange("annihilation_max_level", 3, 1, 10);
        ENCH_ANNIHILATION_ANVIL_MULT = BUILDER
                .comment("湮灭：经验等级乘数。默认值：4")
                .defineInRange("annihilation_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("stability");
        ENCH_STABILITY_RECOIL_REDUCTION_PER_LEVEL = BUILDER
                .comment("稳定：每级降低的后坐力。默认值：15%")
                .defineInRange("stability_recoil_reduction_per_level", 15.0, 0.0, 100.0);
        ENCH_STABILITY_MAX_LEVEL = BUILDER
                .comment("稳定：附魔的最大等级。默认值：5")
                .defineInRange("stability_max_level", 5, 1, 10);
        ENCH_STABILITY_ANVIL_MULT = BUILDER
                .comment("稳定：经验等级乘数。默认值：1")
                .defineInRange("stability_cost_multiplier", 1, 1, 100);
        BUILDER.pop();

        BUILDER.push("anti_gravity");
        ENCH_ANTIGRAVITY_MAX_LEVEL = BUILDER
                .comment("反重力：附魔的最大等级。默认值：1")
                .defineInRange("anti_gravity_max_level", 1, 1, 10);
        ENCH_ANTIGRAVITY_ANVIL_MULT = BUILDER
                .comment("反重力：经验等级乘数。默认值：4")
                .defineInRange("anti_gravity_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("electromagnetic_coil");
        ENCH_COIL_SPEED_PERCENT = BUILDER
                .comment("电磁线圈：每级提升的子弹速度。默认值：50%")
                .defineInRange("electromagnetic_coil_speed_percent", 50.0, 0.0, 1000.0);
        ENCH_COIL_SPREAD_REDUCTION_PERCENT = BUILDER
                .comment("电磁线圈：每级降低的散布%。默认值：25%")
                .defineInRange("electromagnetic_coil_spread_reduction_percent", 25.0, 0.0, 100.0);
        ENCH_COIL_LIGHTNING_CHANCE_PERCENT = BUILDER
                .comment("电磁线圈：命中实体触发雷电伤害的概率。默认值：5%")
                .defineInRange("electromagnetic_coil_lightning_chance_percent", 5.0, 0.0, 100.0);
        ENCH_COIL_LIGHTNING_DAMAGE_PER_LEVEL = BUILDER
                .comment("电磁线圈：触发时每级造成的雷电伤害值。默认值：4")
                .defineInRange("electromagnetic_coil_lightning_damage_per_level", 4.0, 0.0, 1000.0);
        ENCH_COIL_MAX_LEVEL = BUILDER
                .comment("电磁线圈：附魔的最大等级。默认值：2")
                .defineInRange("electromagnetic_coil_max_level", 2, 1, 10);
        ENCH_COIL_ANVIL_MULT = BUILDER
                .comment("电磁线圈：经验等级乘数。默认值：2")
                .defineInRange("electromagnetic_coil_cost_multiplier", 2, 1, 100);
        BUILDER.pop();

        BUILDER.push("standard_ammo");
        ENCH_STANDARD_AMMO_MAX_LEVEL = BUILDER
                .comment("标准弹药：附魔的最大等级。默认值：1")
                .defineInRange("standard_ammo_max_level", 1, 1, 10);
        ENCH_STANDARD_AMMO_ANVIL_MULT = BUILDER
                .comment("标准弹药：经验等级乘数。默认值：4")
                .defineInRange("standard_ammo_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("neurotoxin");
        ENCH_NEUROTOXIN_MAX_LEVEL = BUILDER
                .comment("神经毒素：附魔的最大等级。默认值：2")
                .defineInRange("neurotoxin_max_level", 2, 1, 10);
        ENCH_NEUROTOXIN_TRIGGER_CHANCE_PERCENT_PER_LEVEL = BUILDER
                .comment("神经毒素：每级命中时施加缓慢/失明/中毒的概率。默认值：10%")
                .defineInRange("neurotoxin_trigger_chance_percent_per_level", 10.0, 0.0, 100.0);
        ENCH_NEUROTOXIN_DURATION_TICKS = BUILDER
                .comment("神经毒素：施加状态效果的时长。默认值：100tick")
                .defineInRange("neurotoxin_duration_ticks", 100, 1, 12000);
        ENCH_NEUROTOXIN_ANVIL_MULT = BUILDER
                .comment("神经毒素：经验等级乘数。默认值：4")
                .defineInRange("neurotoxin_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("chain_explosion");
        ENCH_CHAIN_EXPLOSION_MAX_LEVEL = BUILDER
                .comment("连锁爆破：附魔的最大等级。默认值：5")
                .defineInRange("chain_explosion_max_level", 5, 1, 10);
        ENCH_CHAIN_EXPLOSION_BASE_CHANCE_PERCENT = BUILDER
                .comment("连锁爆破：基础触发概率。默认值：10%")
                .defineInRange("chain_explosion_base_chance_percent", 10.0, 0.0, 100.0);
        ENCH_CHAIN_EXPLOSION_CHANCE_PERCENT_PER_LEVEL = BUILDER
                .comment("连锁爆破：每级增加的触发概率。默认值：4%")
                .defineInRange("chain_explosion_chance_percent_per_level", 4.0, 0.0, 100.0);
        ENCH_CHAIN_EXPLOSION_RADIUS_MIN = BUILDER
                .comment("连锁爆破：爆炸范围的最小值。默认值：0.5")
                .defineInRange("chain_explosion_radius_min", 0.5, 0.0, 100.0);
        ENCH_CHAIN_EXPLOSION_RADIUS_SCALE_PER_LEVEL = BUILDER
                .comment("连锁爆破：爆炸范围每级的最大值。默认值：1")
                .defineInRange("chain_explosion_radius_scale_per_level", 1.0, 0.0, 100.0);
        ENCH_CHAIN_EXPLOSION_DAMAGE_BASE = BUILDER
                .comment("连锁爆破：爆炸伤害的最小值。默认值：5")
                .defineInRange("chain_explosion_damage_base", 5.0, 0.0, 1000.0);
        ENCH_CHAIN_EXPLOSION_DAMAGE_SCALE_PER_LEVEL = BUILDER
                .comment("连锁爆破：爆炸伤害每级的最大值。默认值：10")
                .defineInRange("chain_explosion_damage_scale_per_level", 10.0, 0.0, 1000.0);
        ENCH_CHAIN_EXPLOSION_ANVIL_MULT = BUILDER
                .comment("连锁爆破：经验等级乘数。默认值：2")
                .defineInRange("chain_explosion_cost_multiplier", 2, 1, 100);
        BUILDER.pop();

        BUILDER.push("preemptive_strike");
        ENCH_PREEMPTIVE_STRIKE_MAX_LEVEL = BUILDER
                .comment("先发制人：附魔的最大等级。默认值：4")
                .defineInRange("preemptive_strike_max_level", 4, 1, 10);
        ENCH_PREEMPTIVE_STRIKE_DAMAGE_PERCENT_PER_LEVEL = BUILDER
                .comment("先发制人：每级提升的伤害。默认值：25%")
                .defineInRange("preemptive_strike_damage_percent_per_level", 25.0, 0.0, 1000.0);
        ENCH_PREEMPTIVE_STRIKE_ANVIL_MULT = BUILDER
                .comment("先发制人：经验等级乘数。默认值：2")
                .defineInRange("preemptive_strike_cost_multiplier", 2, 1, 100);
        BUILDER.pop();

        BUILDER.push("collector");
        ENCH_COLLECTOR_MAX_LEVEL = BUILDER
                .comment("收藏家：附魔的最大等级。默认值：3")
                .defineInRange("collector_max_level", 3, 1, 10);
        ENCH_COLLECTOR_DAMAGE_PERCENT_PER_LEVEL = BUILDER
                .comment("收藏家：每级每个其他附魔增加的子弹伤害。默认值：5%")
                .defineInRange("collector_damage_percent_per_level", 5.0, 0.0, 100.0);
        ENCH_COLLECTOR_ANVIL_MULT = BUILDER
                .comment("收藏家：经验等级乘数。默认值：4")
                .defineInRange("collector_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("explosion_expert");
        ENCH_EXPLOSION_EXPERT_MAX_LEVEL = BUILDER
                .comment("爆破专家：附魔的最大等级。默认值：3")
                .defineInRange("explosion_expert_max_level", 3, 1, 10);
        ENCH_EXPLOSION_EXPERT_ANVIL_MULT = BUILDER
                .comment("爆破专家：经验等级乘数。默认值：4")
                .defineInRange("explosion_expert_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("life_leech");
        ENCH_LIFE_LEECH_MAX_LEVEL = BUILDER
                .comment("生命汲取：附魔的最大等级。默认值：2")
                .defineInRange("life_leech_max_level", 2, 1, 10);
        ENCH_LIFE_LEECH_HEAL_PERCENT_PER_LEVEL = BUILDER
                .comment("生命汲取：击杀实体回复生命值的量。默认值：10%")
                .defineInRange("life_leech_heal_percent_per_level", 10.0, 0.0, 100.0);
        ENCH_LIFE_LEECH_ANVIL_MULT = BUILDER
                .comment("生命汲取：经验等级乘数。默认值：4")
                .defineInRange("life_leech_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("sniper_elite");
        ENCH_SNIPER_ELITE_MAX_LEVEL = BUILDER
                .comment("狙击精英：附魔的最大等级。默认值：4")
                .defineInRange("sniper_elite_max_level", 4, 1, 10);
        ENCH_SNIPER_ELITE_HEADSHOT_PERCENT_PER_LEVEL = BUILDER
                .comment("狙击精英：每级增加的爆头伤害。默认值：25%")
                .defineInRange("sniper_elite_headshot_percent_per_level", 25.0, 0.0, 1000.0);
        ENCH_SNIPER_ELITE_ANVIL_MULT = BUILDER
                .comment("狙击精英：经验等级乘数。默认值：2")
                .defineInRange("sniper_elite_cost_multiplier", 2, 1, 100);
        BUILDER.pop();

        BUILDER.push("pandora_paradox");
        ENCH_PANDORA_PARADOX_MAX_LEVEL = BUILDER
                .comment("潘多拉悖论：附魔的最大等级。默认值：1")
                .defineInRange("pandora_paradox_max_level", 1, 1, 10);
        ENCH_PANDORA_PARADOX_ANVIL_MULT = BUILDER
                .comment("潘多拉悖论：经验等级乘数。默认值：8")
                .defineInRange("pandora_paradox_cost_multiplier", 8, 1, 100);
        BUILDER.pop();

        BUILDER.push("smart_scope");
        ENCH_SMART_SCOPE_MAX_LEVEL = BUILDER
                .comment("智能瞄具：附魔的最大等级。默认值：1")
                .defineInRange("smart_scope_max_level", 1, 1, 10);
        ENCH_SMART_SCOPE_MAX_DISTANCE = BUILDER
                .comment("智能瞄具：准星射线检测实体的最大距离。默认值：200")
                .defineInRange("smart_scope_max_distance", 200.0, 1.0, 1000.0);
        ENCH_SMART_SCOPE_ANVIL_MULT = BUILDER
                .comment("智能瞄具：经验等级乘数。默认值：4")
                .defineInRange("smart_scope_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("deep_learning");
        ENCH_DEEP_LEARNING_MAX_LEVEL = BUILDER
                .comment("深度学习：附魔的最大等级。默认值：5")
                .defineInRange("deep_learning_max_level", 5, 1, 10);
        ENCH_DEEP_LEARNING_DAMAGE_PERCENT_PER_GUN_LEVEL_PER_LEVEL = BUILDER
                .comment("深度学习：枪械每有 1 级经验等级，每级附魔增加的子弹伤害。默认值：0.2%")
                .defineInRange("deep_learning_damage_percent_per_gun_level_per_level", 0.2, 0.0, 100.0);
        ENCH_DEEP_LEARNING_ANVIL_MULT = BUILDER
                .comment("深度学习：经验等级乘数。默认值：1")
                .defineInRange("deep_learning_cost_multiplier", 1, 1, 100);
        BUILDER.pop();

        BUILDER.push("equalizer");
        ENCH_EQUALIZER_MAX_LEVEL = BUILDER
                .comment("众生平等：附魔的最大等级。默认值：3")
                .defineInRange("equalizer_max_level", 3, 1, 10);
        ENCH_EQUALIZER_TRIGGER_CHANCE_PERCENT_PER_LEVEL = BUILDER
                .comment("众生平等：子弹命中实体时每级触发的概率。默认值：5%")
                .defineInRange("equalizer_trigger_chance_percent_per_level", 5.0, 0.0, 100.0);
        ENCH_EQUALIZER_ANVIL_MULT = BUILDER
                .comment("众生平等：经验等级乘数。默认值：4")
                .defineInRange("equalizer_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("random");
        ENCH_RANDOM_MAX_LEVEL = BUILDER
                .comment("随机：附魔的最大等级。默认值：4")
                .defineInRange("random_max_level", 4, 1, 10);
        ENCH_RANDOM_EFFECT_CHANCE_PERCENT_PER_LEVEL = BUILDER
                .comment("随机：子弹命中实体时每级施加随机原版状态效果的概率。默认值：7%")
                .defineInRange("random_effect_chance_percent_per_level", 7.0, 0.0, 100.0);
        ENCH_RANDOM_EFFECT_DURATION_TICKS = BUILDER
                .comment("随机：状态效果的持续时长。默认值：140tick")
                .defineInRange("random_effect_duration_ticks", 140, 1, 12000);
        ENCH_RANDOM_ANVIL_MULT = BUILDER
                .comment("随机：经验等级乘数。默认值：2")
                .defineInRange("random_cost_multiplier", 2, 1, 100);
        BUILDER.pop();

        BUILDER.push("decapitation");
        ENCH_DECAPITATION_MAX_LEVEL = BUILDER
                .comment("枭首：附魔的最大等级。默认值：2")
                .defineInRange("decapitation_max_level", 2, 1, 10);
        ENCH_DECAPITATION_HEADSHOT_BONUS_PERCENT_PER_LEVEL = BUILDER
                .comment("枭首：每级每次爆头累积的伤害加成。默认值：5%")
                .defineInRange("decapitation_headshot_bonus_percent_per_level", 5.0, 0.0, 100.0);
        ENCH_DECAPITATION_ANVIL_MULT = BUILDER
                .comment("枭首：经验等级乘数。默认值：2")
                .defineInRange("decapitation_cost_multiplier", 2, 1, 100);
        BUILDER.pop();

        BUILDER.push("charge");
        ENCH_CHARGE_MAX_LEVEL = BUILDER
                .comment("冲锋：附魔的最大等级。默认值：5")
                .defineInRange("charge_max_level", 5, 1, 10);
        ENCH_CHARGE_DAMAGE_PERCENT_PER_SPEED_PER_LEVEL = BUILDER
                .comment("冲锋：每级每有 1m/s 移动速度增加的子弹伤害。默认值：1%")
                .defineInRange("charge_damage_percent_per_speed_per_level", 1.0, 0.0, 1000.0);
        ENCH_CHARGE_ANVIL_MULT = BUILDER
                .comment("冲锋：经验等级乘数。默认值：1")
                .defineInRange("charge_cost_multiplier", 1, 1, 100);
        BUILDER.pop();

        BUILDER.push("abyss_gazer");
        ENCH_ABYSSGAZER_MAX_LEVEL = BUILDER
                .comment("凝渊者：附魔的最大等级。默认值：1")
                .defineInRange("abyss_gazer_max_level", 1, 1, 10);
        ENCH_ABYSSGAZER_ANVIL_MULT = BUILDER
                .comment("凝渊者：经验等级乘数。默认值：8")
                .defineInRange("abyss_gazer_cost_multiplier", 8, 1, 100);
        BUILDER.pop();

        BUILDER.push("double_shot");
        ENCH_DOUBLE_SHOT_MAX_LEVEL = BUILDER
                .comment("双发弹药：附魔的最大等级。默认值：5")
                .defineInRange("double_shot_max_level", 5, 1, 10);
        ENCH_DOUBLE_SHOT_CHANCE_PER_LEVEL = BUILDER
                .comment("双发弹药：每级触发额外子弹的概率。默认值：0.2")
                .defineInRange("double_shot_chance_per_level", 0.2, 0.0, 1.0);
        ENCH_DOUBLE_SHOT_ANVIL_MULT = BUILDER
                .comment("双发弹药：经验等级乘数。默认值：2")
                .defineInRange("double_shot_cost_multiplier", 2, 1, 100);
        BUILDER.pop();

        BUILDER.push("focused_ammo");
        ENCH_FOCUSED_AMMO_MAX_LEVEL = BUILDER
                .comment("聚能弹药：附魔的最大等级。默认值：4")
                .defineInRange("focused_ammo_max_level", 4, 1, 10);
        ENCH_FOCUSED_AMMO_DAMAGE_MULT_PER_LEVEL = BUILDER
                .comment("聚能弹药：每级每次穿透的伤害倍率增量。默认值：0.25")
                .defineInRange("focused_ammo_damage_mult_per_level", 0.25, 0.0, 10.0);
        ENCH_FOCUSED_AMMO_ANVIL_MULT = BUILDER
                .comment("聚能弹药：经验等级乘数。默认值：2")
                .defineInRange("focused_ammo_cost_multiplier", 2, 1, 100);
        BUILDER.pop();

        BUILDER.push("arcana_eden");
        ENCH_ARCANA_EDEN_MAX_LEVEL = BUILDER
                .comment("阿卡纳伊甸：附魔的最大等级。默认值：2")
                .defineInRange("arcana_eden_max_level", 2, 1, 10);
        ENCH_ARCANA_EDEN_ANVIL_MULT = BUILDER
                .comment("阿卡纳伊甸：经验等级乘数。默认值：4")
                .defineInRange("arcana_eden_cost_multiplier", 4, 1, 100);
        BUILDER.pop();

        BUILDER.push("patience");
        ENCH_PATIENCE_MAX_LEVEL = BUILDER
                .comment("耐心：附魔的最大等级。默认值：3")
                .defineInRange("patience_max_level", 3, 1, 10);
        ENCH_PATIENCE_DELAY_MS = BUILDER
                .comment("耐心：未开火多少毫秒后开始累积伤害加成。默认值：500")
                .defineInRange("patience_delay_ms", 500, 0, 100000);
        ENCH_PATIENCE_DAMAGE_PERCENT_PER_TICK_PER_LEVEL = BUILDER
                .comment("耐心：每级每 tick 增加的子弹伤害百分比。默认值：0.5%")
                .defineInRange("patience_damage_percent_per_tick_per_level", 0.5, 0.0, 100.0);
        ENCH_PATIENCE_ANVIL_MULT = BUILDER
                .comment("耐心：经验等级乘数。默认值：2")
                .defineInRange("patience_cost_multiplier", 2, 1, 100);
        ENCH_SCARLET_DEATH_MAX_LEVEL = BUILDER
                .comment("猩红终焉：等级上限。默认值：1")
                .defineInRange("scarlet_death_max_level", 1, 1, 10);
        ENCH_SCARLET_DEATH_ANVIL_MULT = BUILDER
                .comment("猩红终焉：经验等级乘数。默认值：8")
                .defineInRange("scarlet_death_cost_multiplier", 8, 1, 100);
        ENCH_TOKONAGI_MAX_LEVEL = BUILDER
                .comment("常凪：等级上限。默认值：2")
                .defineInRange("tokonagi_max_level", 2, 1, 10);
        ENCH_TOKONAGI_ANVIL_MULT = BUILDER
                .comment("常凪：经验等级乘数。默认值：8")
                .defineInRange("tokonagi_cost_multiplier", 8, 1, 100);
        ENCH_TOKONAGI_TICKS_PER_DAMAGE = BUILDER
                .comment("常凪：冻结 tick 数 = floor(子弹伤害) × 等级 × 此倍率。默认值：1.0")
                .defineInRange("tokonagi_ticks_per_damage", 1.0, 0.0, 10.0);
        ENCH_EMBER_MAX_LEVEL = BUILDER
                .comment("余烬：等级上限。默认值：3")
                .defineInRange("ember_max_level", 3, 1, 10);
        ENCH_EMBER_ANVIL_MULT = BUILDER
                .comment("余烬：经验等级乘数。默认值：2")
                .defineInRange("ember_cost_multiplier", 2, 1, 100);
        ENCH_POISED_MAX_LEVEL = BUILDER
                .comment("蓄势待发：等级上限。默认值：4")
                .defineInRange("poised_max_level", 4, 1, 10);
        ENCH_POISED_ANVIL_MULT = BUILDER
                .comment("蓄势待发：经验等级乘数。默认值：2")
                .defineInRange("poised_cost_multiplier", 2, 1, 100);
        ENCH_POISED_REDUCTION_PERCENT_PER_LEVEL = BUILDER
                .comment("蓄势待发：蓄力时每级减少的受伤百分比。默认值：15")
                .defineInRange("poised_damage_reduction_percent_per_level", 15.0, 0.0, 100.0);
        ENCH_SEAL_FLARE_MAX_LEVEL = BUILDER
                .comment("封焰时刻：等级上限。默认值：5")
                .defineInRange("seal_flare_max_level", 5, 1, 10);
        ENCH_SEAL_FLARE_ANVIL_MULT = BUILDER
                .comment("封焰时刻：经验等级乘数。默认值：2")
                .defineInRange("seal_flare_cost_multiplier", 2, 1, 100);
        ENCH_SEAL_FLARE_DAMAGE_PERCENT_PER_HEAT_PER_LEVEL = BUILDER
                .comment("封焰时刻：伤害加成 = 过热进度 × 等级 × 此百分比。默认值：21")
                .defineInRange("seal_flare_damage_percent_per_heat_per_level", 21.0, 0.0, 100.0);
        ENCH_SEAL_FLARE_HEAT_THRESHOLD_PERCENT = BUILDER
                .comment("封焰时刻：开始降低射速、点燃目标的过热进度阈值(百分比)。默认值：70")
                .defineInRange("seal_flare_heat_threshold_percent", 70.0, 0.0, 100.0);
        ENCH_SEAL_FLARE_MIN_FIRE_RATE_PERCENT = BUILDER
                .comment("封焰时刻：过热100%时的射速百分比。默认值：77.5")
                .defineInRange("seal_flare_min_fire_rate_percent", 77.5, 1.0, 100.0);
        ENCH_SEAL_FLARE_IGNITE_TICKS = BUILDER
                .comment("封焰时刻：过热阈值以上射击点燃目标的时长(tick)。默认值：80")
                .defineInRange("seal_flare_ignite_ticks", 80, 0, 1200);
        BUILDER.pop();
        BUILDER.pop();
        SPECS.put("enchantment", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("stamina");
        STAMINA_ENABLED = BUILDER
                .comment("是否启用耐力系统。默认值：false")
                .define("enabled", false);
        STAMINA_MAX = BUILDER
                .comment("耐力上限的默认值。默认值：100")
                .defineInRange("max_stamina", 100.0, 1.0, 100000.0);
        STAMINA_RECOVERY = BUILDER
                .comment("耐力恢复速度的默认值，每秒恢复。默认值：20")
                .defineInRange("recovery_per_second", 20.0, 0.0, 100000.0);
        STAMINA_CONSUMPTION_MULTIPLIER = BUILDER
                .comment("耐力消耗倍率(属性 stamina_consumption 的默认值)。默认值：1.0")
                .defineInRange("consumption_multiplier", 1.0, 0.0, 100000.0);
        STAMINA_RECOVERY_DELAY_MS = BUILDER
                .comment("持续多少毫秒没有消耗耐力后开始恢复。默认值：1000")
                .defineInRange("recovery_delay_ms", 1000, 0, 600000);
        STAMINA_WALK_RECOVERY_MULTIPLIER = BUILDER
                .comment("行走时耐力恢复速度的倍率。默认值：0.5")
                .defineInRange("walk_recovery_multiplier", 0.5, 0.0, 10.0);
        STAMINA_JUMP_COST = BUILDER
                .comment("每次原版跳跃消耗的耐力。默认值：2")
                .defineInRange("jump_cost", 2.0, 0.0, 100000.0);
        STAMINA_SPRINT_CONSUMPTION_PER_SECOND = BUILDER
                .comment("使用原版疾跑或游泳时每秒消耗的耐力。默认值：1")
                .defineInRange("sprint_consumption_per_second", 1.0, 0.0, 100000.0);
        STAMINA_WEIGHT_CONSUMPTION_PER_KG = BUILDER
                .comment("枪械每 1kg 重量增加的耐力消耗比例。默认值：0.03")
                .defineInRange("weight_consumption_per_kg", 0.03, 0.0, 10.0);
        STAMINA_PARCOOL_CONSUMPTION_MULTIPLIER = BUILDER
                .comment("ParCool 消耗耐力时，改为消耗本模组耐力的倍率。默认值：0.05")
                .defineInRange("parcool_consumption_multiplier", 0.05, 0.0, 1000.0);
        STAMINA_EXHAUSTION_END = BUILDER
                .comment("力竭状态结束所需的耐力值(耐力归零进入力竭, 恢复到该值后结束)。默认值：20")
                .defineInRange("exhaustion_end", 20.0, 0.0, 100000.0);
        STAMINA_EXHAUSTION_RECOVERY_MULTIPLIER = BUILDER
                .comment("力竭期间耐力恢复速度的倍率。默认值：2")
                .defineInRange("exhaustion_recovery_multiplier", 2.0, 0.0, 100.0);
        STAMINA_SLIDE_COST = BUILDER
                .comment("ParCool 滑铲开始时消耗的耐力。默认值：10")
                .defineInRange("slide_cost", 10.0, 0.0, 100000.0);
        STAMINA_BAR_MODE = BUILDER
                .comment("耐力条显示模式。默认值：smart")
                .defineEnum("bar_mode", AimingStaminaBarMode.SMART);
        BUILDER.pop();

        BUILDER.push("aiming_stamina");
        AIMING_STAMINA_ENABLED = BUILDER
                .comment("是否启用上肢耐力系统。默认值：true")
                .define("enabled", true);
        AIMING_STAMINA_MAX = BUILDER
                .comment("上肢耐力上限的默认值。默认值：100")
                .defineInRange("max_stamina", 100.0, 1.0, 100000.0);
        AIMING_STAMINA_CONSUMPTION = BUILDER
                .comment("上肢耐力消耗速度的默认值，每秒消耗。默认值：2")
                .defineInRange("consumption_per_second", 2.0, 0.0, 100000.0);
        AIMING_STAMINA_CONSUMPTION_MULTIPLIER = BUILDER
                .comment("上肢耐力消耗倍率的默认值。默认值：1.0")
                .defineInRange("consumption_multiplier", 1.0, 0.0, 100000.0);
        AIMING_STAMINA_RECOVERY = BUILDER
                .comment("上肢耐力恢复速度的默认值，每秒恢复。默认值：20")
                .defineInRange("recovery_per_second", 20.0, 0.0, 100000.0);
        AIMING_STAMINA_RECOVERY_DELAY_MS = BUILDER
                .comment("未开镜持续多少毫秒后开始恢复上肢耐力。默认值：1000")
                .defineInRange("recovery_delay_ms", 1000, 0, 600000);
        AIMING_STAMINA_MIN_TO_AIM = BUILDER
                .comment("上肢耐力低于此值时无法重新开镜。默认值：20")
                .defineInRange("min_stamina_to_aim", 20.0, 0.0, 100.0);
        AIMING_STAMINA_HOLD_BREATH_MULTIPLIER = BUILDER
                .comment("屏息时上肢耐力消耗速度的倍率。默认值：2.0")
                .defineInRange("hold_breath_consumption_multiplier", 2.0, 1.0, 100.0);
        AIMING_STAMINA_WEIGHT_PER_KG = BUILDER
                .comment("枪械每 1kg 重量增加的耐力消耗速度比例。默认值：0.03")
                .defineInRange("weight_consumption_per_kg", 0.03, 0.0, 10.0);
        AIMING_STAMINA_SWAY_AMPLITUDE = BUILDER
                .comment("开镜时准星晃动的基础幅度(角度)。默认值：0.35")
                .defineInRange("sway_amplitude", 0.35, 0.0, 30.0);
        AIMING_STAMINA_SWAY_SPEED = BUILDER
                .comment("开镜时准星晃动的基础速度(每tick相位增量)。默认值：0.06")
                .defineInRange("sway_speed", 0.06, 0.001, 10.0);
        AIMING_STAMINA_SWAY_LOW_MULTIPLIER = BUILDER
                .comment("耐力为 0 时准星晃动幅度与速度的倍率(耐力低于阈值时线性增大)。默认值：2.5")
                .defineInRange("sway_low_stamina_multiplier", 2.5, 1.0, 20.0);
        AIMING_STAMINA_SWAY_HOLD_BREATH_LOW_MULTIPLIER = BUILDER
                .comment("屏息时，低耐力附加晃动幅度的倍率。默认值：2.0")
                .defineInRange("sway_hold_breath_low_multiplier", 2.0, 1.0, 20.0);
        AIMING_STAMINA_SWAY_SNEAK_MULTIPLIER = BUILDER
                .comment("潜行时晃动幅度与速度的倍率。默认值：0.75")
                .defineInRange("sway_sneak_multiplier", 0.75, 0.0, 20.0);
        AIMING_STAMINA_SWAY_CRAWL_MULTIPLIER = BUILDER
                .comment("爬行时晃动幅度与速度的倍率。默认值：0.5")
                .defineInRange("sway_crawl_multiplier", 0.5, 0.0, 20.0);
        AIMING_STAMINA_MELEE_COST = BUILDER
                .comment("枪械近战消耗的上肢耐力。默认值：10")
                .defineInRange("melee_cost", 10.0, 0.0, 100000.0);
        AIMING_STAMINA_SHOOT_COST = BUILDER
                .comment("枪械每次开火消耗的上肢耐力。默认值：0")
                .defineInRange("shoot_cost", 0.0, 0.0, 100000.0);
        AIMING_STAMINA_LR_MELEE_LIGHT_COST = BUILDER
                .comment("lrtactical 近战武器轻击消耗的上肢耐力。默认值：6",
                        "需要LesRaisins Tactical Equipments模组。")
                .defineInRange("lr_melee_light_cost", 6.0, 0.0, 100000.0);
        AIMING_STAMINA_LR_MELEE_HEAVY_COST = BUILDER
                .comment("lrtactical 近战武器重击消耗的上肢耐力。默认值：12",
                        "需要LesRaisins Tactical Equipments模组。")
                .defineInRange("lr_melee_heavy_cost", 12.0, 0.0, 100000.0);
        AIMING_STAMINA_SWAY_CALM_MS = BUILDER
                .comment("按下屏息后，准星晃动完全平息所需的时间(毫秒)。默认值：1000")
                .defineInRange("sway_hold_breath_calm_ms", 1000, 0, 60000);
        AIMING_STAMINA_BAR_MODE = BUILDER
                .comment("上肢耐力条显示模式。默认值：smart")
                .defineEnum("bar_mode", AimingStaminaBarMode.SMART);
        BUILDER.pop();
        SPECS.put("stamina", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("dual_wield");
        DUAL_WIELD_ALLOW_OTHER_GUN_TYPES = BUILDER
                .comment("是否允许所有枪械双持。默认值：false")
                .define("allowOtherGunTypes", false);
        DUAL_WIELD_ALLOWED_TYPES = BUILDER
                .comment("允许双持的枪械类型列表。默认值：pistol, smg")
                .defineListAllowEmpty("allowedGunTypes", List.of("pistol", "smg"),
                        value -> value instanceof String text && !text.isBlank());
        DUAL_WIELD_ALLOWED_GUNS = BUILDER
                .comment("允许双持的枪械列表。")
                .defineListAllowEmpty("allowedGunIds", List.of(),
                        value -> value instanceof String text && !text.isBlank());
        DUAL_WIELD_DENIED_GUNS = BUILDER
                .comment("禁用双持的枪械列表。")
                .defineListAllowEmpty("deniedGunIds",
                        List.of("applied_armorer:niklas_pistol_double_win_win",
                                "eos:elp_13_t3x2", "eos:eos_m_57cw_t2x2", "sfms:inf_x",
                                "sfms:inf_xj", "emxarms:emx_tknife", "sfms:sword_life",
                                "sfms:trident_dea", "sfms:emergency_baton", "sfms:katana",
                                "sfms:tb23", "emx_re:re_kund50_x2", "emx_re:pulsex2",
                                "emx_re:re_umx32_x2", "fmic:shield_pm17"),
                        value -> value instanceof String text && !text.isBlank());
        DUAL_WIELD_RECOIL_MULTIPLIER = BUILDER
                .comment("双持时的后坐力倍率。默认值：2.0")
                .defineInRange("dualWieldRecoilMultiplier", 2.0, 0.0, 10.0);
        DUAL_WIELD_INACCURACY_MULTIPLIER = BUILDER
                .comment("双持时的散布倍率。默认值：1.5")
                .defineInRange("dualWieldInaccuracyMultiplier", 1.5, 0.0, 10.0);
        DUAL_WIELD_FOCUS_AIM_RECOIL_MULTIPLIER = BUILDER
                .comment("单手瞄准时的后坐力倍率。默认值：1.5")
                .defineInRange("focusAimRecoilMultiplier", 1.5, 0.0, 10.0);
        DUAL_WIELD_FOCUS_AIM_INACCURACY_MULTIPLIER = BUILDER
                .comment("单手瞄准时的散布倍率。默认值：1.25")
                .defineInRange("focusAimInaccuracyMultiplier", 1.25, 0.0, 10.0);
        DUAL_WIELD_LEFT_X_OFFSET = BUILDER
                .comment("左手枪械的坐标偏移。默认值：-0.55")
                .defineInRange("leftGunXOffset", -0.55, -2.0, 0.0);
        DUAL_WIELD_RIGHT_X_OFFSET = BUILDER
                .comment("右手枪械的坐标偏移。默认值：0.15")
                .defineInRange("rightGunXOffset", 0.15, 0.0, 2.0);
        DUAL_WIELD_FORWARD_OFFSET_PISTOL = BUILDER
                .comment("双持时手枪向前偏移的距离（格）。默认值：0.05")
                .defineInRange("forwardOffsetPistol", 0.05, -1.0, 1.0);
        DUAL_WIELD_FORWARD_OFFSET_OTHER = BUILDER
                .comment("双持时其它枪械向前偏移的距离（格）。默认值：0.15")
                .defineInRange("forwardOffsetOther", 0.15, -1.0, 1.0);
        DUAL_WIELD_MELEE_SWITCH_PERCENT = BUILDER
                .comment("一把枪的近战冷却进行到该比例后, 另一只手的枪就可以近战。默认值：0.7")
                .defineInRange("meleeSwitchPercent", 0.7, 0.0, 1.0);
        DUAL_WIELD_MOVEMENT_ANIMATION = BUILDER
                .comment("双持移动动画预设。默认值：DEFAULT_1",
                "DEFAULT_1 = 当前动画，DEFAULT_2 = left_movement_2 / right_movement_2。")
                .defineEnum("movement_animation", com.ssscript.taczfixes.common.config.DualMovementAnimation.DEFAULT_1);
        BUILDER.push("blind_fire");
        BLIND_FIRE_ENABLED = BUILDER
                .comment("是否允许使用盲射。关闭时对所有枪械生效。默认值：true")
                .define("enabled", true);
        BLIND_FIRE_BLACKLIST = BUILDER
                .comment("禁用盲射的枪械 ID 列表。")
                .defineListAllowEmpty("blacklist", List.of(), value -> value instanceof String text && !text.isBlank());
        BLIND_FIRE_BULLET_Y_OFFSET = BUILDER
                .comment("盲射时子弹生成位置的垂直偏移（格）。默认值：0.4")
                .defineInRange("bullet_y_offset", 0.4, -4.0, 4.0);
        BLIND_FIRE_SPREAD_MULTIPLIER = BUILDER
                .comment("盲射时的散布倍率。默认值：2.5")
                .defineInRange("spread_multiplier", 2.5, 0.0, 100.0);
        BLIND_FIRE_RECOIL_MULTIPLIER = BUILDER
                .comment("盲射时的后坐力倍率。默认值：2.5")
                .defineInRange("recoil_multiplier", 2.5, 0.0, 100.0);
        BLIND_FIRE_CONSUME_AIMING_STAMINA = BUILDER
                .comment("盲射时是否按照开镜规则消耗上肢耐力。默认值：true")
                .define("consume_aiming_stamina", true);
        BUILDER.pop();
        BUILDER.pop();
        SPECS.put("dual_wield", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        GUN_BARREL_HEAT = BUILDER
                .comment("是否启用枪管与枪口配件的红热效果。默认值：true")
                .define("gun_barrel_heat", true);
        GUN_BARREL_HEAT_PER_SHOT = BUILDER
                .comment("默认每发开火增加的枪管热量。默认值：20")
                .defineInRange("gun_barrel_heat_per_shot", 20, 0, Integer.MAX_VALUE);
        GUN_BARREL_HEAT_DECAY_PER_TICK = BUILDER
                .comment("判定停火后每刻减少的默认枪管热量。默认值：20")
                .defineInRange("gun_barrel_heat_decay_per_tick", 20, 0, Integer.MAX_VALUE);
        MUZZLE_AFTER_SMOKE = BUILDER
                .comment("是否渲染停火后的枪口余烟。需同时开启 TaCZ 的枪口烟雾。消音器与消焰器不影响本效果。默认值：true")
                .define("muzzle_after_smoke", true);
        MOVEMENT_ROLL_MAX_ANGLE = BUILDER
                .comment("左右移动时枪械桶滚的最大角度。默认值：15.0")
                .defineInRange("max_movement_roll_angle", 15.0, 0.0, 45.0);
        MOVEMENT_ROLL_FULL_SPEED = BUILDER
                .comment("达到最大桶滚角度所需的横向移动速度。默认值：3.0")
                .defineInRange("movement_roll_full_speed", 3.0, 0.0, 15.0);
        ROTATION_INERTIA_MAX_ANGLE = BUILDER
                .comment("视角旋转时枪械惯性的最大滞后角度。默认值：2.5")
                .defineInRange("rotation_inertia_max_angle", 2.5, 0.0, 15.0);
        ROTATION_INERTIA_FOLLOW_SPEED = BUILDER
                .comment("视角旋转后枪械惯性恢复速度。默认值：2.5")
                .defineInRange("rotation_inertia_follow_speed", 2.5, 0.0, 15.0);
        ROTATION_INERTIA_AIM_MULTIPLIER = BUILDER
                .comment("开镜时保留的旋转惯性比例。默认值：0.2")
                .defineInRange("rotation_inertia_aim_multiplier", 0.2, 0.0, 1.0);
        GUN_CAMO = BUILDER
                .comment("是否显示枪包动态涂装与武器挑战涂装。默认值：true")
                .define("camo", true);
        PBR_ENABLED = BUILDER
                .comment("是否启用枪械 PBR 环境反光、光源高光和雨水膜。默认值：true")
                .define("enabled", true);
        PBR_THIRD_PERSON = BUILDER
                .comment("是否为第三人称手持的枪械和配件启用 PBR 反光。默认值：false")
                .define("third_person_reflections", false);
        PBR_REFLECTION = BUILDER
                .comment("枪械材质反光强度。默认值：1.0")
                .defineInRange("reflection_strength", 1.0, 0.0, 4.0);
        PBR_GLARE_STRENGTH = BUILDER
                .comment("枪身高光的眩光强度。默认值：1.0")
                .defineInRange("glare_strength", 1.0, 0.0, 10.0);
        PBR_EMISSION = BUILDER
                .comment("枪械自发光强度。默认值：1.0")
                .defineInRange("emission_strength", 1.0, 0.0, 4.0);
        PBR_BLOOM = BUILDER
                .comment("是否启用枪械自发光区域的泛光效果。默认值：true")
                .define("bloom", true);
        PBR_BLOOM_STRENGTH = BUILDER
                .comment("枪械泛光强度。默认值：0.8")
                .defineInRange("bloom_strength", 0.8, 0.0, 2.0);
        PBR_BLOOM_RADIUS = BUILDER
                .comment("泛光半径，越大开销越高。默认值：10.0")
                .defineInRange("bloom_radius", 10.0, 1.0, 40.0);
        PBR_BLOOM_RESOLUTION = BUILDER
                .comment("泛光渲染分辨率倍率，越高效果越好，但开销更大。默认值：1.0")
                .defineInRange("bloom_resolution", 1.0, 0.25, 1.0);
        PBR_BLOOM_LASER = BUILDER
                .comment("是否开启镭射泛光。默认值：true")
                .define("bloom_laser", true);
        PBR_FALLBACK_MATERIAL = BUILDER
                .comment("没有PBR贴图的枪械是否按底色推导材质。默认值：true")
                .define("fallback_material", true);
        PBR_DEFAULT_ROUGHNESS = BUILDER
                .comment("无PBR贴图时的默认粗糙度，越大越哑光。默认值：0.45")
                .defineInRange("default_roughness", 0.45, 0.03, 1.0);
        PBR_DEFAULT_METAL = BUILDER
                .comment("无PBR贴图时按底色亮度推导的金属度上限，越大越像金属。默认值：0.55")
                .defineInRange("default_metal", 0.55, 0.0, 1.0);
        PBR_DEFAULT_REFLECTION = BUILDER
                .comment("无PBR贴图时的默认反光强度。默认值：0.35")
                .defineInRange("default_reflection", 0.35, 0.0, 4.0);
        PBR_ENV_STRENGTH = BUILDER
                .comment("天空环境反射强度，影响金属/光滑面反射天空与日落的明显程度。默认值：1.0")
                .defineInRange("env_strength", 1.0, 0.0, 4.0);
        PBR_ANISOTROPY = BUILDER
                .comment("各向异性反光强度，表现拉丝金属与枪管沿轴向的细长高光。默认值：0.5")
                .defineInRange("anisotropy", 0.5, 0.0, 1.0);
        PBR_METALNESS_BOOST = BUILDER
                .comment("金属度增幅。默认值：0.0")
                .defineInRange("metalness_boost", 0.0, -1.0, 1.0);
        PBR_ROUGHNESS_BOOST = BUILDER
                .comment("粗糙度增幅。默认值：0.0")
                .defineInRange("roughness_boost", 0.0, -1.0, 1.0);
        PBR_SSR = BUILDER
                .comment("是否启用屏幕空间反射，让枪械金属反射出场景中的方块与实体。默认值：true")
                .define("ssr", true);
        PBR_SSR_STRENGTH = BUILDER
                .comment("屏幕空间反射强度。默认值：1.0")
                .defineInRange("ssr_strength", 1.0, 0.0, 4.0);
        PBR_SSR_STEPS = BUILDER
                .comment("屏幕空间反射的射线步数。调低可降低反光开销，但会略少反射到远处物体。默认值：24")
                .defineInRange("ssr_steps", 24, 4, 64);
        PBR_SSR_MAX_DISTANCE = BUILDER
                .comment("屏幕空间反射的最大射线距离。默认值：24")
                .defineInRange("ssr_max_distance", 24.0, 4.0, 128.0);
        PBR_SSR_HIT_THICKNESS = BUILDER
                .comment("屏幕空间反射的深度命中厚度阈值。默认值：0.06")
                .defineInRange("ssr_hit_thickness", 0.06, 0.005, 0.25);
        PBR_WET_DETAIL = BUILDER
                .comment("是否启用雨水膜细节（波纹扰动、雨痕），需要枪械浸雨。默认值：true")
                .define("wet_detail", true);
        PBR_BLOOM_WIDE = BUILDER
                .comment("是否叠加一层更大半径的宽泛光，让光晕过渡更自然。默认值：true")
                .define("bloom_wide", true);
        PBR_BLOOM_UPDATE_INTERVAL = BUILDER
                .comment("泛光光晕的更新间隔（帧）。默认值：2")
                .defineInRange("bloom_update_interval", 2, 1, 8);
        PBR_BLOOM_WIDE_STRENGTH = BUILDER
                .comment("宽泛光层强度。默认值：0.25")
                .defineInRange("bloom_wide_strength", 0.25, 0.0, 2.0);
        GUN_ENCHANT_GLINT_STRENGTH = BUILDER
                .comment("附魔光效强度。默认值：1.0")
                .defineInRange("enchantment_glint_strength", 1.0, 0.0, 2.0);
        BUILDER.push("aim_blur");
        AIM_BLUR_ENABLED = BUILDER.comment("是否启用开镜景深。默认值：false").define("enabled", false);
        AIM_BLUR_STRENGTH = BUILDER.comment("景深强度（最大模糊半径）。默认值：2.0").defineInRange("strength", 2.0, 0.0, 20.0);
        AIM_BLUR_FOCUS_TRANSITION = BUILDER.comment("焦点过渡平滑时间（秒）。设为 0 可关闭平滑。默认值：0.1")
                .defineInRange("focus_transition", 0.1, 0.0, 2.0);
        BUILDER.pop();
        SPECS.put("visual_effect", BUILDER.build());

        BUILDER = new ForgeConfigSpec.Builder();
        BUILDER.push("suppression");
        SUPPRESSION_ENABLED = BUILDER
                .comment("是否启用压制效果（子弹从身边飞过时的屏幕、相机与听觉反馈）。默认值：true")
                .define("enabled", true);
        SUPPRESSION_CAMERA_SHAKE_ENABLED = BUILDER
                .comment("是否启用近失弹相机晃动。默认值：true")
                .define("camera_shake_enabled", true);
        SUPPRESSION_CAMERA_SHAKE_STRENGTH = BUILDER
                .comment("近失弹相机晃动强度倍率。默认值：1.0")
                .defineInRange("camera_shake_strength", 1.0, 0.0, 2.0);
        SUPPRESSION_CAMERA_SHAKE_DURATION_MS = BUILDER
                .comment("近失弹相机晃动时长。默认值：350")
                .defineInRange("camera_shake_duration_ms", 350, 0, 2000);
        SUPPRESSION_HEARING_ENABLED = BUILDER
                .comment("是否启用近失弹听觉影响。默认值：true")
                .define("hearing_enabled", true);
        SUPPRESSION_HEARING_FILTER_STRENGTH = BUILDER
                .comment("近失弹低通滤波强度。默认值：0.5")
                .defineInRange("hearing_filter_strength", 0.5, 0.0, 1.0);
        SUPPRESSION_HEARING_FILTER_DURATION_MS = BUILDER
                .comment("近失弹低通滤波时长。默认值：500")
                .defineInRange("hearing_filter_duration_ms", 500, 0, 5000);
        SUPPRESSION_HEARING_TINNITUS_STRENGTH = BUILDER
                .comment("近失弹耳鸣强度。默认值：0.1")
                .defineInRange("hearing_tinnitus_strength", 0.1, 0.0, 1.0);
        SUPPRESSION_HEARING_TINNITUS_DURATION_MS = BUILDER
                .comment("近失弹耳鸣时长。默认值：1000")
                .defineInRange("hearing_tinnitus_duration_ms", 1000, 0, 10000);
        SUPPRESSION_DETECTION_RANGE = BUILDER
                .comment("检测子弹范围。默认值：1.5")
                .defineInRange("detection_range", 1.5, 0.0, 16.0);
        SUPPRESSION_INCLUDE_OWN_BULLETS = BUILDER
                .comment("是否会压制自己。默认值：false")
                .define("include_own_bullets", false);
        SUPPRESSION_EXPOSURE_STRENGTH = BUILDER
                .comment("色散强度。默认值：16.0")
                .defineInRange("exposure_strength", 16.0, 0.0, 100.0);
        SUPPRESSION_EXPOSURE_DURATION_MS = BUILDER
                .comment("色散持续时长。默认值：450")
                .defineInRange("exposure_duration_ms", 450, 0, 10000);
        SUPPRESSION_BLUR_STRENGTH = BUILDER
                .comment("模糊强度。默认值：4.0")
                .defineInRange("blur_strength", 4.0, 0.0, 20.0);
        SUPPRESSION_BLUR_RANGE = BUILDER
                .comment("模糊范围。默认值：1.5")
                .defineInRange("blur_range", 1.5, 0.0, 2.0);
        SUPPRESSION_BLUR_DURATION_MS = BUILDER
                .comment("模糊持续时长。默认值：600")
                .defineInRange("blur_duration_ms", 600, 0, 10000);
        SUPPRESSION_DARKEN_STRENGTH = BUILDER
                .comment("屏幕边缘变暗强度。默认值：0.6")
                .defineInRange("darken_strength", 0.6, 0.0, 2.0);
        SUPPRESSION_DARKEN_RANGE = BUILDER
                .comment("变暗范围。默认值：1.0")
                .defineInRange("darken_range", 1.0, 0.0, 2.0);
        SUPPRESSION_DARKEN_DURATION_MS = BUILDER
                .comment("变暗持续时长。默认值：750")
                .defineInRange("darken_duration_ms", 750, 0, 10000);
        BUILDER.push("heavy_weapons");
        SUPPRESSION_SNIPER_RPG_EXPOSURE_STRENGTH_MULTIPLIER = BUILDER
                .comment("sniper/rpg 类型武器子弹的色散强度倍率。默认值：2.0")
                .defineInRange("sniper_rpg_exposure_strength_multiplier", 2.0, 0.0, 10.0);
        SUPPRESSION_SNIPER_RPG_EXPOSURE_MULTIPLIER = BUILDER
                .comment("sniper/rpg 类型武器子弹的色散持续时长倍率。默认值：2.0")
                .defineInRange("sniper_rpg_exposure_duration_multiplier", 2.0, 0.0, 10.0);
        SUPPRESSION_SNIPER_RPG_BLUR_STRENGTH_MULTIPLIER = BUILDER
                .comment("sniper/rpg 类型武器子弹的模糊强度倍率。默认值：1.65")
                .defineInRange("sniper_rpg_blur_strength_multiplier", 1.65, 0.0, 10.0);
        SUPPRESSION_SNIPER_RPG_BLUR_MULTIPLIER = BUILDER
                .comment("sniper/rpg 类型武器子弹的模糊持续时长倍率。默认值：1.65")
                .defineInRange("sniper_rpg_blur_duration_multiplier", 1.65, 0.0, 10.0);
        SUPPRESSION_SNIPER_RPG_DARKEN_STRENGTH_MULTIPLIER = BUILDER
                .comment("sniper/rpg 类型武器子弹的变暗强度倍率。默认值：1.44")
                .defineInRange("sniper_rpg_darken_strength_multiplier", 1.44, 0.0, 10.0);
        SUPPRESSION_SNIPER_RPG_DARKEN_DURATION_MULTIPLIER = BUILDER
                .comment("sniper/rpg 类型武器子弹的变暗持续时长倍率。默认值：1.44")
                .defineInRange("sniper_rpg_darken_duration_multiplier", 1.44, 0.0, 10.0);
        SUPPRESSION_SNIPER_RPG_RANGE_MULTIPLIER = BUILDER
                .comment("sniper/rpg 类型武器子弹的检测子弹范围倍率。默认值：2.0")
                .defineInRange("sniper_rpg_detection_range_multiplier", 2.0, 0.0, 10.0);
        BUILDER.pop();
        BUILDER.pop();
        SPECS.put("suppression", BUILDER.build());
    }

    /** 某种枪械类型的全局光照值(data 中未配置 light 的该类型枪械使用; time 为 0 表示该类不发光)。 */
    public static final class GunLightTypeConfig {
        public final ForgeConfigSpec.IntValue fireTime;
        public final ForgeConfigSpec.IntValue fireLevelMax;
        public final ForgeConfigSpec.IntValue fireLevelMin;
        public final ForgeConfigSpec.IntValue explosionTime;
        public final ForgeConfigSpec.IntValue explosionLevelMax;
        public final ForgeConfigSpec.IntValue explosionLevelMin;
        public final ForgeConfigSpec.IntValue bulletTime;
        public final ForgeConfigSpec.IntValue bulletLevelMax;
        public final ForgeConfigSpec.IntValue bulletLevelMin;

        GunLightTypeConfig(ForgeConfigSpec.Builder builder) {
            this(builder, false);
        }

        /** adjust=true 时为增量调整(可为负), false 时为该类型的绝对值。 */
        GunLightTypeConfig(ForgeConfigSpec.Builder builder, boolean adjust) {
            int timeMin = adjust ? -60000 : 0;
            int levelMin = adjust ? -15 : 0;
            this.fireTime = builder
                    .comment(adjust ? "开火光照时间增量。默认值：0"
                            : "开火光照持续时间。0 表示不发光。默认值：0")
                    .defineInRange("fire_time", 0, timeMin, 60000);
            this.fireLevelMax = builder
                    .comment(adjust ? "开火最大光照等级增量。默认值：0"
                            : "开火瞬间的光照等级。默认值：15")
                    .defineInRange("fire_level_max", adjust ? 0 : 15, levelMin, 15);
            this.fireLevelMin = builder
                    .comment(adjust ? "开火最小光照等级增量。默认值：0"
                            : "开火光照结束时的光照等级。默认值：0")
                    .defineInRange("fire_level_min", 0, levelMin, 15);
            this.explosionTime = builder
                    .comment(adjust ? "爆炸光照时间增量。默认值：0"
                            : "爆炸光照持续时间。0 表示不发光。默认值：0")
                    .defineInRange("explosion_time", 0, timeMin, 60000);
            this.explosionLevelMax = builder
                    .comment(adjust ? "爆炸最大光照等级增量。默认值：0"
                            : "爆炸瞬间的光照等级。默认值：15")
                    .defineInRange("explosion_level_max", adjust ? 0 : 15, levelMin, 15);
            this.explosionLevelMin = builder
                    .comment(adjust ? "爆炸最小光照等级增量。默认值：0"
                            : "爆炸光照结束时的光照等级。默认值：0")
                    .defineInRange("explosion_level_min", 0, levelMin, 15);
            this.bulletTime = builder
                    .comment(adjust ? "弹道光照时间增量。默认值：0"
                            : "弹道光照持续时间。0 表示不发光。默认值：0")
                    .defineInRange("bullet_time", 0, timeMin, 60000);
            this.bulletLevelMax = builder
                    .comment(adjust ? "弹道最大光照等级增量。默认值：0"
                            : "弹道光照初始等级。默认值：15")
                    .defineInRange("bullet_level_max", adjust ? 0 : 15, levelMin, 15);
            this.bulletLevelMin = builder
                    .comment(adjust ? "弹道最小光照等级增量。默认值：0"
                            : "弹道光照结束时的光照等级。默认值：0")
                    .defineInRange("bullet_level_min", 0, levelMin, 15);
        }
    }

    /** Finds the page file that owns a config value, including values in a nested section. */
    public static Map.Entry<String, ForgeConfigSpec> findSpec(ForgeConfigSpec.ConfigValue<?> value) {
        List<String> path = value.getPath();
        for (var entry : SPECS.entrySet()) {
            if (entry.getValue().getValues().get(path) == value) {
                return entry;
            }
        }
        return null;
    }

    /** Save all per-page config files. */
    public static void saveAll() {
        for (ForgeConfigSpec spec : SPECS.values()) {
            spec.save();
        }
    }
}
