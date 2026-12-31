package com.ssscript.taczfixes;

import com.mojang.serialization.MapCodec;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.item.FinishBlueprintItem;
import com.ssscript.taczfixes.common.util.BlueprintLootModifier;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import com.ssscript.taczfixes.common.data.TaczFixesDataHandler;
import com.ssscript.taczfixes.common.util.GunEnchantments;
import com.ssscript.taczfixes.common.handler.GunAnvilHandler;
import com.ssscript.taczfixes.common.handler.BlindFireHandler;
import com.ssscript.taczfixes.common.handler.GunArchiveHandler;
import com.ssscript.taczfixes.common.handler.GunLevelHandler;
import com.ssscript.taczfixes.common.handler.JumpInaccuracyHandler;
import com.ssscript.taczfixes.common.handler.LimbDamageHandler;
import com.ssscript.taczfixes.common.handler.SpreadRampHandler;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(TaczFixesMod.MOD_ID)
public class TaczFixesMod {
    public static final String MOD_ID = "taczfixes";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, MOD_ID);
    public static final DeferredHolder<Item, FinishBlueprintItem> FINISH_BLUEPRINT =
            ITEMS.register("finish_blueprint", FinishBlueprintItem::new);
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MOD_ID);

    public static final DeferredRegister<net.minecraft.world.level.storage.loot.functions.LootItemFunctionType<?>> LOOT_FUNCTION_TYPES =
            DeferredRegister.create(net.minecraft.core.registries.Registries.LOOT_FUNCTION_TYPE, MOD_ID);
    public static final DeferredHolder<net.minecraft.world.level.storage.loot.functions.LootItemFunctionType<?>,
            net.minecraft.world.level.storage.loot.functions.LootItemFunctionType<com.ssscript.taczfixes.common.util.BarterPickFunction>> BARTER_PICK_FUNCTION =
            LOOT_FUNCTION_TYPES.register("barter_pick",
                    () -> new net.minecraft.world.level.storage.loot.functions.LootItemFunctionType<>(
                            com.ssscript.taczfixes.common.util.BarterPickFunction.CODEC));

    private static final DeferredRegister<net.minecraft.world.entity.ai.attributes.Attribute> ATTRIBUTES =
            DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE, MOD_ID);
    private static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE, MOD_ID);
    public static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>,
            net.minecraft.core.particles.SimpleParticleType> METAL_SPARK_PARTICLE =
            PARTICLE_TYPES.register("metal_spark", () -> new net.minecraft.core.particles.SimpleParticleType(false));
    private static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, MOD_ID);
    public static final DeferredHolder<SoundEvent, SoundEvent> BULLET_HIT_METAL =
            SOUND_EVENTS.register("bullet_hit_metal", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.Attribute> AIMING_STAMINA_ATTRIBUTE =
            ATTRIBUTES.register("aiming_stamina",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.aiming_stamina", 100.0, 0.0, 100000.0).setSyncable(true));
    public static final DeferredHolder<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.Attribute> AIMING_STAMINA_CONSUMPTION_ATTRIBUTE =
            ATTRIBUTES.register("aiming_stamina_consumption",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.aiming_stamina_consumption", 1.0, 0.0, 100000.0).setSyncable(true));
    public static final DeferredHolder<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.Attribute> AIMING_STAMINA_RECOVERY_ATTRIBUTE =
            ATTRIBUTES.register("aiming_stamina_recovery",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.aiming_stamina_recovery", 20.0, 0.0, 100000.0).setSyncable(true));
    public static final DeferredHolder<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.Attribute> STAMINA_ATTRIBUTE =
            ATTRIBUTES.register("stamina",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.stamina", 100.0, 0.0, 100000.0).setSyncable(true));
    public static final DeferredHolder<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.Attribute> STAMINA_RECOVERY_ATTRIBUTE =
            ATTRIBUTES.register("stamina_recovery",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.stamina_recovery", 5.0, 0.0, 100000.0).setSyncable(true));
    public static final DeferredHolder<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.Attribute> STAMINA_CONSUMPTION_ATTRIBUTE =
            ATTRIBUTES.register("stamina_consumption",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.stamina_consumption", 1.0, 0.0, 100000.0).setSyncable(true));
    public static final DeferredHolder<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.Attribute> SOUND_PROOFING_ATTRIBUTE =
            ATTRIBUTES.register("sound_proofing",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.sound_proofing", 0.0, 0.0, 1.0).setSyncable(true));

    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def OVERLOAD_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.OVERLOAD;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def ANNIHILATION_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.ANNIHILATION;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def STABILITY_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.STABILITY;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def ANTI_GRAVITY_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.ANTI_GRAVITY;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def ELECTROMAGNETIC_COIL_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.ELECTROMAGNETIC_COIL;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def STANDARD_AMMO_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.STANDARD_AMMO;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def NEUROTOXIN_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.NEUROTOXIN;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def CHAIN_EXPLOSION_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.CHAIN_EXPLOSION;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def PREEMPTIVE_STRIKE_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.PREEMPTIVE_STRIKE;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def COLLECTOR_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.COLLECTOR;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def EXPLOSION_EXPERT_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.EXPLOSION_EXPERT;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def LIFE_LEECH_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.LIFE_LEECH;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def SNIPER_ELITE_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.SNIPER_ELITE;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def PANDORA_PARADOX_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.PANDORA_PARADOX;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def SMART_SCOPE_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.SMART_SCOPE;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def DEEP_LEARNING_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.DEEP_LEARNING;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def EQUALIZER_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.EQUALIZER;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def RANDOM_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.RANDOM;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def DECAPITATION_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.DECAPITATION;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def CHARGE_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.CHARGE;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def ABYSS_GAZER_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.ABYSS_GAZER;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def DOUBLE_SHOT_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.DOUBLE_SHOT;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def FOCUSED_AMMO_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.FOCUSED_AMMO;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def ARCANA_EDEN_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.ARCANA_EDEN;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def PATIENCE_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.PATIENCE;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def SCARLET_DEATH_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.SCARLET_DEATH;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def TOKONAGI_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.TOKONAGI;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def EMBER_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.EMBER;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def POISED_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.POISED;
    public static final com.ssscript.taczfixes.common.util.GunEnchantments.Def SEAL_FLARE_ENCHANTMENT = com.ssscript.taczfixes.common.util.GunEnchantments.SEAL_FLARE;

    public TaczFixesMod(IEventBus modBus, ModContainer modContainer) {
        for (java.util.Map.Entry<String, net.neoforged.neoforge.common.ModConfigSpec> entry : Config.SPECS.entrySet()) {
            modContainer.registerConfig(ModConfig.Type.COMMON, entry.getValue(),
                    "taczfixes/" + entry.getKey() + ".toml");
        }
        NeoForge.EVENT_BUS.register(new LimbDamageHandler());
        NeoForge.EVENT_BUS.register(new SpreadRampHandler());
        NeoForge.EVENT_BUS.register(new JumpInaccuracyHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.CustomSlotOrphanHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.ShieldHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.GunDamageReductionHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.InputStateCleanHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.GunDataOverrideReloadHandler());
        NeoForge.EVENT_BUS.register(new TaczFixesDataHandler());
        NeoForge.EVENT_BUS.register(new GunLevelHandler());
        NeoForge.EVENT_BUS.register(new GunArchiveHandler());
        NeoForge.EVENT_BUS.register(new BlindFireHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.PlayerStateCleanupHandler());
        NeoForge.EVENT_BUS.register(new GunAnvilHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.GunDurabilityHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.AimingStaminaHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.StaminaHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.compat.arcana.ArcanaSkillBridge());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.CompatCommand());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.GunEnchantmentHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.BlockPenetrationHandler());
        NeoForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.WindHandler());
        if (net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks")) {
            try {
                NeoForge.EVENT_BUS.register(Class.forName("com.ssscript.taczfixes.common.handler.GunSpellHandler")
                        .getDeclaredConstructor().newInstance());
            } catch (Throwable ignored) {
            }
        }
        NetworkHandler.init();
        // 通信通道必须在客户端与服务端两侧都注册，否则专用服务端缺少 taczfixes:main，
        // 客户端在配置阶段的通道协商会失败并被服务端踢出。
        modBus.addListener(NetworkHandler::register);
        com.ssscript.taczfixes.common.util.DualWieldOverrides.setProvider(gunId -> {
            com.ssscript.taczfixes.common.data.GunTaczFixesData.DualWieldConfig cfg =
                    com.ssscript.taczfixes.common.data.TaczFixesDataManager.resolveDualWield(gunId);
            return cfg == null ? null : new com.ssscript.taczfixes.common.util.DualWieldOverrides.Value(
                    cfg.enable, cfg.recoil_multiplier, cfg.inaccuracy_multiplier,
                    cfg.focus_aim_recoil_multiplier, cfg.focus_aim_inaccuracy_multiplier,
                    cfg.left_offset, cfg.right_offset,
                    cfg.forward_offset,
                    com.ssscript.taczfixes.common.util.DualWieldOverrides.parseHandPos(
                            cfg.hand_pos == null ? null : cfg.hand_pos.on_left,
                            com.ssscript.taczfixes.common.util.DualWieldOverrides.DEFAULT_ON_LEFT),
                    com.ssscript.taczfixes.common.util.DualWieldOverrides.parseHandPos(
                            cfg.hand_pos == null ? null : cfg.hand_pos.on_right,
                            com.ssscript.taczfixes.common.util.DualWieldOverrides.DEFAULT_ON_RIGHT));
        });
        modBus.register(new com.ssscript.taczfixes.common.handler.ChargeCapabilityHandler());
        modBus.register(new com.ssscript.taczfixes.common.handler.GunSmithTableEnergyHandler());
        ITEMS.register(modBus);
        LOOT_MODIFIERS.register("finish_blueprint", () -> BlueprintLootModifier.CODEC);
        LOOT_MODIFIERS.register(modBus);
        LOOT_FUNCTION_TYPES.register(modBus);
        ATTRIBUTES.register(modBus);
        PARTICLE_TYPES.register(modBus);
        SOUND_EVENTS.register(modBus);
        modBus.addListener(this::onEntityAttributeModification);
        if (net.neoforged.fml.loading.FMLLoader.getDist().isClient()) {
            try {
                Class.forName("com.ssscript.taczfixes.client.ClientModEvents")
                        .getMethod("init", IEventBus.class, ModContainer.class)
                        .invoke(null, modBus, modContainer);
            } catch (Throwable t) {
                LOGGER.error("Failed to initialize client events", t);
            }
        }
    }

    private void onEntityAttributeModification(net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent event) {
        event.add(net.minecraft.world.entity.EntityType.PLAYER, AIMING_STAMINA_ATTRIBUTE);
        event.add(net.minecraft.world.entity.EntityType.PLAYER, AIMING_STAMINA_CONSUMPTION_ATTRIBUTE);
        event.add(net.minecraft.world.entity.EntityType.PLAYER, AIMING_STAMINA_RECOVERY_ATTRIBUTE);
        event.add(net.minecraft.world.entity.EntityType.PLAYER, STAMINA_ATTRIBUTE);
        event.add(net.minecraft.world.entity.EntityType.PLAYER, STAMINA_RECOVERY_ATTRIBUTE);
        event.add(net.minecraft.world.entity.EntityType.PLAYER, STAMINA_CONSUMPTION_ATTRIBUTE);
        event.add(net.minecraft.world.entity.EntityType.PLAYER, SOUND_PROOFING_ATTRIBUTE);
    }

}
