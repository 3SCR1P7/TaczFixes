package com.ssscript.taczfixes.common.data;

import java.util.List;
import java.util.Map;

public class GunTaczFixesData {
    /** 可选的父枪械 data ID。子 data 中填写的字段覆盖父 data，其余字段继承。 */
    public String inherit;
    public Integer refit_point;
    public Double limb_factor;
    public Boolean allow_animation_zoom;
    /** 是否允许水下开火: true 强制允许, false 强制禁止, 不填则跟随配置文件 prevent_shooting_underwater。 */
    public Boolean allow_shooting_underwater;
    /** 每发开火增加的噪音值，未配置时使用 fire_noise 配置页中的枪械类型默认值。 */
    public Double fire_noise;
    /** 方块穿透能力倍率；未配置时使用配置页中的枪械类型倍率。 */
    public Double bullet_penetration;
    /** 子弹风敏感度倍率，未填写时为 1.0。 */
    public Double wind_sensitivity;
    /** 穿透预算消耗导致的伤害衰减倍率；未配置时使用方块穿透配置。 */
    public Double pierce_damage_reduction;
    /** 无 _s 材质贴图时的逐枪 PBR 参数；填写字段覆盖全局兜底值。 */
    public PbrMaterialConfig pbr_material;
    public SmokeConfig smoke;
    /** 枪口热效应逐枪覆盖。有此对象时，缺省字段使用本模组的默认值。 */
    public MuzzleHeatConfig muzzle_heat;
    /** 自定义 HUD 页面(assets/<ns>/hud/<path>.html, ApricityUI); 填写后 tacz 原生 HUD 隐藏。未安装 ApricityUI 时无效。 */
    public String custom_hud;
    public Map<String, InaccuracyConfig> inaccuracy_multiplier;
    public Map<String, RecoilConfig> recoil_multiplier;
    @com.google.gson.annotations.JsonAdapter(AttachmentSlotsConfig.Adapter.class)
    public AttachmentSlotsConfig attachment_slots;
    public FireKnockbackConfig fire_knockback;
    public AimingStaminaConfig aiming_stamina;
    public BlindFireConfig blind_fire;
    public StaminaConfig stamina;
    public Integer bullet_in_barrel;
    public JumpInaccuracyConfig jump_inaccuracy;
    public ShieldConfig shield;
    public DamageByDistanceConfig damage_by_distance;
    public Map<String, CustomFireModeConfig> fire_mode;
    public RicochetConfig bullet_ricochet;
    public DualWieldConfig dual_wield;
    /** 配件位置微调范围: {槽位id: [min, max]}。*/
    public Map<String, java.util.List<Double>> pos_alter;
    /** 枪械电量(FE)配置。 */
    public ChargeConfig charge;
    /** 客户端动态光照配置(开火/爆炸/曳光弹)。 */
    public LightConfig light;
    /** 法术注入配置(Iron's Spellbooks); 字段存在时覆盖配置文件。 */
    public ImbuementConfig imbuement;
    /** 前方阻挡配置; 有该字段时启用。 */
    public BlockingConfig blocking;
    /** 枪械耐久配置; 有该字段时启用。 */
    public DurabilityConfig durability;
    /** 压制效果配置; 字段存在时逐项覆盖配置文件。 */
    public SuppressionConfig suppression;

    /** 枪口余烟逐枪覆盖，未配置的字段保留各档默认值。 */
    public static class SmokeConfig {
        public Integer spare_time;
        public SmokeTierConfig few;
        public SmokeTierConfig medium;
        public SmokeTierConfig heavy;
    }

    public static class SmokeTierConfig {
        public Integer duration;
        public Double density;
        public Integer trigger;
    }

    public static class MuzzleHeatConfig {
        public Integer max;
        public Integer per_shot;
        public Integer decrease;
    }

    public static class PbrMaterialConfig {
        /** 粗糙度，0.045 到 1.0。 */
        public Double roughness;
        /** 金属度，0 到 1。 */
        public Double metalness;
        /** 反光倍率，0 到 4。 */
        public Double reflection;
        /** 各向异性强度，0 到 1。 */
        public Double anisotropy;
    }

    /** 逐枪压制效果覆盖(子弹从身边飞过时的模糊/色散/变暗)。 */
    public static class SuppressionConfig {
        /** 是否启用; 不填默认启用。 */
        public Boolean enable;
        /** 检测子弹范围(格)。 */
        public Double detection_range;
        public SuppressionExposureConfig exposure;
        public SuppressionBlurConfig blur;
        public SuppressionDarkenConfig darken;
    }

    public static class SuppressionExposureConfig {
        /** 色散强度(像素)。 */
        public Double strength;
        /** 色散持续时长(毫秒)。 */
        public Integer duration;
    }

    public static class SuppressionBlurConfig {
        /** 模糊强度。 */
        public Double strength;
        /** 模糊持续时长(毫秒)。 */
        public Integer duration;
        /** 模糊范围(自屏幕边缘向内的覆盖面)。 */
        public Double range;
    }

    public static class SuppressionDarkenConfig {
        /** 变暗强度。 */
        public Double strength;
        /** 变暗持续时长(毫秒)。 */
        public Integer duration;
        /** 变暗范围。 */
        public Double range;
    }

    /** 枪械耐久: 开火消耗耐久, 归零后按 damage_action 处理; 支持铁砧修复/合并。 */
    public static class DurabilityConfig {
        /** 耐久值上限。 */
        public Integer durability;
        /** 开火时消耗的耐久值。 */
        public Integer fire_consumption;
        /** 无耐久时的动作, 可选 remove(直接消失)、disable(无法开火)、none(无); 未填默认 disable。 */
        public String damage_action;
        /** 铁砧修复支持的材料(物品 id 或 #标签); 为空则无法在铁砧修复。 */
        public java.util.List<String> repair_material;
        /** 铁砧中每个材料修复的耐久值。 */
        public Integer repair_value;
        /** 是否允许在铁砧/工作台/砂轮中合并相同枪械以修复耐久(同原版工具规则)。 */
        public Boolean allow_merge;
        /** 是否以原版耐久条显示耐久; 否则仅 F3+H 可见。 */
        public Boolean durability_bar;
    }

    /** 枪械 data 中 taczfixes.imbuement: 逐枪覆盖法术注入配置, 优先级高于 config。 */
    public static class ImbuementConfig {
        /** 是否允许通过奥术铁砧注入法术。 */
        public Boolean enable;
        /** 可注入的法术数量。 */
        public Integer count;
        /** 发动法术后的最小触发冷却(秒)。 */
        public Double cooldown;
        /** 法术法力值消耗倍率。 */
        public Double mana_consume_multiplier;
        /** 法术自身冷却时间倍率(不影响最小触发冷却)。 */
        public Double cooldown_multiplier;
    }

    /** 客户端动态光照: 各事件按 time(ms) 从 level_max 线性衰减到 level_min。 */
    public static class LightConfig {
        public LightEntry fire;
        public LightEntry explosion;
        public LightEntry bullet;
    }

    public static class LightEntry {
        public Integer time;
        public Integer level_max;
        public Integer level_min;
        /** 枪械指定的光照颜色（#RRGGBB）；未填写时为 null，使用原版光照。 */
        public String color;
    }

    /** 枪械 data 的 charge: 有该字段的枪械可在充电站等位置充能。 */
    public static class ChargeConfig {
        /** 电量上限(FE)。 */
        public Integer power_max;
        /** 每次开火消耗的电量(FE)。 */
        public Integer fire_consumption;
        /** 是否将弹药显示替换为电量百分比显示。 */
        public Boolean replace_ammo_hud;
        /** 电量不足时是否阻拦开火(并播放 dry_fire 音效)。 */
        public Boolean blocking_fire;
        /** 是否用耐久栏显示剩余电量。 */
        public Boolean durability_bar;
        /** 是否用过热条显示剩余电量。 */
        public Boolean overheat_bar;
    }

    public static class BlindFireConfig {
        public Boolean enable;
        public Double bullet_y_offset;
        public Double recoil_multiplier;
        public Double spread_multiplier;
        public Boolean consume_aiming_stamina;
    }

    /** 枪械 data 中的上肢耐力覆盖配置; 未填写的字段使用配置文件中的值。 */
    public static class AimingStaminaConfig {
        public Double consumption_multiplier;
        public Double recovery_multiplier;
        public Integer recovery_delay;
        public Double min_stamina_to_aim;
        public Double hold_breath_consumption_multiplier;
        public Double weight_consumption;
        public Double sway_amplitude;
        public Double sway_speed;
        public Double sway_low_stamina_multiplier;
        public Double sway_hold_breath_low_multiplier;
        public Double sway_sneak_multiplier;
        public Double sway_crawl_multiplier;
        public Double melee_cost;
        public Double shoot_cost;
        public Integer sway_hold_breath_calm;
    }

    /** 枪械 data 中的耐力倍率配置; 未填写的字段使用 1.0。 */
    public static class StaminaConfig {
        public Double consumption_multiplier;
        public Double recovery_multiplier;
    }

    /** 前方阻挡配置: 前方 distance_max 格内有方块/实体时, 模型按距离线性旋转并后退。 */
    public static class BlockingConfig {
        /** 是否启用; 不填则跟随全局配置。默认 false。 */
        public Boolean enable;
        /** 玩家前方多少格内有方块或实体时开始启用阻挡。 */
        public Double distance_max;
        /** 到障碍距离达到此值(及更近)时达到完整角度/后退; 从 distance_max 到 distance_min 线性插值。 */
        public Double distance_min;
        /** 到障碍距离为 distance_min 时的旋转角度(度)。 */
        public Double angle;
        /** 到障碍距离为 distance_min 时的后退格数。 */
        public Double back_off;
        /** 模型水平移动格数(负数向左, 正数向右)。未配置时手枪用全局手枪配置, 其它用全局配置。 */
        public Double offset_yaw;
        /** 子弹发射位置偏移倍率: 偏移 = 距离 * deflection * tan(角度)。 */
        public Double deflection;
        /** 到障碍距离小于此值时无法开火(只播放 dry_fire)。 */
        public Double disable_fire;
        /** 当到前方方块的距离小于此值时禁用开镜。 */
        public Double disable_aiming;
        /** 非双持时的偏转方向(度): 0=右, 90=上, 180=左, -90=下。默认 180。 */
        public Double facing;
        /** 双持时的偏转方向(度): 0=右, 90=上, 180=左, -90=下。默认 90。 */
        public Double facing_dual_wield;
    }

    public static class InaccuracyConfig {
        public Integer cooldown_delay;
        public Double cooldown_speed;
        public Integer max_stack;
        public Double shot_percent;
        public Double shot_addend;
    }

    public static class RecoilConfig {
        public Double pitch_multiplier;
        public Double yaw_multiplier;
        public Integer window;
        /** 新格式: 按顺序匹配 count, 后匹配的条目覆盖前面的倍率。transient 由 RecoilConfigJsonParser 手动解析。 */
        public transient List<RecoilModifierConfig> modifiers;
    }

    public static class RecoilModifierConfig {
        public Integer count;
        public Integer count_start;
        public Integer count_end;
        public Integer count_step;
        public Double pitch_multiplier;
        public Double yaw_multiplier;
    }

    public static class FireKnockbackConfig {
        public Double power;
        public Double power_sneak;
        public Double multiplier_semi;
        public Double multiplier_burst;
    }

    public static class JumpInaccuracyConfig {
        public Double multiplier;
        public Double speed;
    }

    /** 枪盾 taczfixes 配置。resistance 未填默认 1.0；cooldown 未填默认 5s；durability 未填不进入冷却。 */
    public static class ShieldConfig {        public Double resistance;
        public Integer durability;
        public Double cooldown;
    }

    /** 距离-伤害倍率函数。y=倍率, x=飞行距离-effective_range；function 为 lua 表达式。 */
    public static class DamageByDistanceConfig {
        public Double effective_range;
        public String function;
    }

    /** 枪械 data 子弹跳弹配置。各字段与配置文件 bullet_ricochet 部分一致。
     * 未填写的字段回退到配置文件值；字段存在时覆盖配置文件(含 enable)。 */
    public static class RicochetConfig {
        public Boolean enable;
        public Double min_angle;
        public Double max_angle;
        public Double chance_min;
        public Double chance_max;
        public java.util.List<String> block_tags;
        public Double reflect_angle_ratio_min;
        public Double reflect_angle_ratio_max;
        public Boolean top_bottom_enable;
    }

    /** 枪械附魔能力: 覆盖配置文件中的 enchantment_value。 */
    public Integer enchantment_ability;

    /** 枪械 data 中 taczfixes.dual_wield: 逐枪覆盖双持模组配置, 优先级高于其 config 文件。 */
    public static class DualWieldConfig {
        public Boolean enable;
        public Double recoil_multiplier;
        public Double inaccuracy_multiplier;
        public Double focus_aim_recoil_multiplier;
        public Double focus_aim_inaccuracy_multiplier;
        public Double left_offset;
        public Double right_offset;
        public Double forward_offset;
        /** 双持换弹是否直接使用枪械自身的换弹动画(不使用收枪-等待-掏枪路径)。默认 false。 */
        public Boolean reload_animation;
        /** 双持移动动画预设: default_1 / default_2 / custom; 留空跟随全局配置。 */
        public String movement_animation;
        public HandPosConfig hand_pos;
    }

    /** 第一人称手臂锚点来源配置。on_left 用于左手枪, on_right 用于右手枪。 */
    public static class HandPosConfig {
        public HandPosEntry on_left;
        public HandPosEntry on_right;

        public static class HandPosEntry {
            /** 手臂锚点来源, 可选 left、right、none。*/
            public String pos;
            /** 是否镜像锚点位姿。*/
            public Boolean mirror;
            /** 手臂定位组的 xyz 偏移, 数组 [x,y,z], 单位为 1/16 格。*/
            public java.util.List<Double> offset;
        }
    }

    /** 自定义开火模式。</summary> */
    public static class CustomFireModeConfig {
        /** 可选 auto、semi、burst、brainy。brainy 在按下和松开开火键时各射击一次。 */
        public String type;
        public BurstConfig burst_data;
        public Map<String, Double> adjust;
        public String icon;

        public static class BurstConfig {
            /** 兼容写法: fire_mode.<id>.burst_data.burst_data 直接使用 TACZ 原生结构, 优先级最高。 */
            public com.tacz.guns.resource.pojo.data.gun.BurstData burst_data;
            /** 平铺写法: fire_mode.<id>.burst_data 下的字段。 */
            public Boolean continuous_shoot;
            public Integer count;
            public Integer bpm;
            public Double min_interval;

            /** 解析出实际生效的 BurstData: 优先嵌套的原生结构, 否则由平铺字段构造。 */
            public com.tacz.guns.resource.pojo.data.gun.BurstData resolve(com.tacz.guns.resource.pojo.data.gun.BurstData fallback) {
                if (burst_data != null) {
                    return burst_data;
                }
                return fallback;
            }
        }
    }
}
