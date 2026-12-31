package com.ssscript.taczfixes;

import com.mojang.serialization.Codec;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.item.FinishBlueprintItem;
import com.ssscript.taczfixes.common.util.BlueprintLootModifier;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.loot.IGlobalLootModifier;

import com.ssscript.taczfixes.common.data.TaczFixesDataHandler;
import com.ssscript.taczfixes.common.util.BarterPickFunction;
import com.ssscript.taczfixes.common.util.GunEnchantments;
import com.ssscript.taczfixes.common.handler.GunAnvilHandler;
import com.ssscript.taczfixes.common.handler.BlindFireHandler;
import com.ssscript.taczfixes.common.handler.GunArchiveHandler;
import com.ssscript.taczfixes.common.handler.GunLevelHandler;
import com.ssscript.taczfixes.common.handler.JumpInaccuracyHandler;
import com.ssscript.taczfixes.common.handler.LimbDamageHandler;
import com.ssscript.taczfixes.common.handler.SpreadRampHandler;
import com.ssscript.taczfixes.client.handler.SteplessZoomHandler;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(TaczFixesMod.MOD_ID)
public class TaczFixesMod {
    public static final String MOD_ID = "taczfixes";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final RegistryObject<FinishBlueprintItem> FINISH_BLUEPRINT =
            ITEMS.register("finish_blueprint", FinishBlueprintItem::new);
    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MOD_ID);

    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, MOD_ID);
    /** 自定义战利品函数类型(下界合金锭以物易物)。 */
    public static final DeferredRegister<LootItemFunctionType> LOOT_FUNCTION_TYPES =
            DeferredRegister.create(net.minecraft.core.registries.Registries.LOOT_FUNCTION_TYPE, MOD_ID);
    public static final RegistryObject<LootItemFunctionType> BARTER_PICK_FUNCTION =
            LOOT_FUNCTION_TYPES.register("barter_pick",
                    () -> new LootItemFunctionType(new BarterPickFunction.Serializer()));
    public static final DeferredRegister<net.minecraft.world.entity.ai.attributes.Attribute> ATTRIBUTES =
            DeferredRegister.create(ForgeRegistries.ATTRIBUTES, MOD_ID);
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, MOD_ID);
    public static final RegistryObject<net.minecraft.core.particles.SimpleParticleType> METAL_SPARK_PARTICLE =
            PARTICLE_TYPES.register("metal_spark", () -> new net.minecraft.core.particles.SimpleParticleType(false));
    private static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MOD_ID);
    public static final RegistryObject<SoundEvent> BULLET_HIT_METAL =
            SOUND_EVENTS.register("bullet_hit_metal",
                    () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MOD_ID, "bullet_hit_metal")));
    public static final RegistryObject<net.minecraft.world.entity.ai.attributes.Attribute> AIMING_STAMINA_ATTRIBUTE =
            ATTRIBUTES.register("aiming_stamina",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.aiming_stamina", 100.0, 0.0, 100000.0).setSyncable(true));
    public static final RegistryObject<net.minecraft.world.entity.ai.attributes.Attribute> AIMING_STAMINA_CONSUMPTION_ATTRIBUTE =
            ATTRIBUTES.register("aiming_stamina_consumption",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.aiming_stamina_consumption", 1.0, 0.0, 100000.0).setSyncable(true));
    public static final RegistryObject<net.minecraft.world.entity.ai.attributes.Attribute> AIMING_STAMINA_RECOVERY_ATTRIBUTE =
            ATTRIBUTES.register("aiming_stamina_recovery",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.aiming_stamina_recovery", 20.0, 0.0, 100000.0).setSyncable(true));
    public static final RegistryObject<net.minecraft.world.entity.ai.attributes.Attribute> STAMINA_ATTRIBUTE =
            ATTRIBUTES.register("stamina",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.stamina", 100.0, 0.0, 100000.0).setSyncable(true));
    public static final RegistryObject<net.minecraft.world.entity.ai.attributes.Attribute> STAMINA_RECOVERY_ATTRIBUTE =
            ATTRIBUTES.register("stamina_recovery",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.stamina_recovery", 5.0, 0.0, 100000.0).setSyncable(true));
    public static final RegistryObject<net.minecraft.world.entity.ai.attributes.Attribute> STAMINA_CONSUMPTION_ATTRIBUTE =
            ATTRIBUTES.register("stamina_consumption",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.stamina_consumption", 1.0, 0.0, 100000.0).setSyncable(true));
    public static final RegistryObject<net.minecraft.world.entity.ai.attributes.Attribute> SOUND_PROOFING_ATTRIBUTE =
            ATTRIBUTES.register("sound_proofing",
                    () -> new net.minecraft.world.entity.ai.attributes.RangedAttribute(
                            "attribute.name.taczfixes.sound_proofing", 0.0, 0.0, 1.0).setSyncable(true));
    public static final RegistryObject<Enchantment> OVERLOAD_ENCHANTMENT =
            ENCHANTMENTS.register("overload", GunEnchantments.Overload::new);
    public static final RegistryObject<Enchantment> ANNIHILATION_ENCHANTMENT =
            ENCHANTMENTS.register("annihilation", GunEnchantments.Annihilation::new);
    public static final RegistryObject<Enchantment> STABILITY_ENCHANTMENT =
            ENCHANTMENTS.register("stability", GunEnchantments.Stability::new);
    public static final RegistryObject<Enchantment> ANTI_GRAVITY_ENCHANTMENT =
            ENCHANTMENTS.register("anti_gravity", GunEnchantments.AntiGravity::new);
    public static final RegistryObject<Enchantment> ELECTROMAGNETIC_COIL_ENCHANTMENT =
            ENCHANTMENTS.register("electromagnetic_coil", GunEnchantments.ElectromagneticCoil::new);
    public static final RegistryObject<Enchantment> STANDARD_AMMO_ENCHANTMENT =
            ENCHANTMENTS.register("standard_ammo", GunEnchantments.StandardAmmo::new);
    public static final RegistryObject<Enchantment> NEUROTOXIN_ENCHANTMENT =
            ENCHANTMENTS.register("neurotoxin", GunEnchantments.Neurotoxin::new);
    public static final RegistryObject<Enchantment> CHAIN_EXPLOSION_ENCHANTMENT =
            ENCHANTMENTS.register("chain_explosion", GunEnchantments.ChainExplosion::new);
    public static final RegistryObject<Enchantment> PREEMPTIVE_STRIKE_ENCHANTMENT =
            ENCHANTMENTS.register("preemptive_strike", GunEnchantments.PreemptiveStrike::new);
    public static final RegistryObject<Enchantment> COLLECTOR_ENCHANTMENT =
            ENCHANTMENTS.register("collector", GunEnchantments.Collector::new);
    public static final RegistryObject<Enchantment> EXPLOSION_EXPERT_ENCHANTMENT =
            ENCHANTMENTS.register("explosion_expert", GunEnchantments.ExplosionExpert::new);
    public static final RegistryObject<Enchantment> LIFE_LEECH_ENCHANTMENT =
            ENCHANTMENTS.register("life_leech", GunEnchantments.LifeLeech::new);
    public static final RegistryObject<Enchantment> SNIPER_ELITE_ENCHANTMENT =
            ENCHANTMENTS.register("sniper_elite", GunEnchantments.SniperElite::new);
    public static final RegistryObject<Enchantment> PANDORA_PARADOX_ENCHANTMENT =
            ENCHANTMENTS.register("pandora_paradox", GunEnchantments.PandoraParadox::new);
    public static final RegistryObject<Enchantment> SMART_SCOPE_ENCHANTMENT =
            ENCHANTMENTS.register("smart_scope", GunEnchantments.SmartScope::new);
    public static final RegistryObject<Enchantment> DEEP_LEARNING_ENCHANTMENT =
            ENCHANTMENTS.register("deep_learning", GunEnchantments.DeepLearning::new);
    public static final RegistryObject<Enchantment> EQUALIZER_ENCHANTMENT =
            ENCHANTMENTS.register("equalizer", GunEnchantments.Equalizer::new);
    public static final RegistryObject<Enchantment> RANDOM_ENCHANTMENT =
            ENCHANTMENTS.register("random", GunEnchantments.Random::new);
    public static final RegistryObject<Enchantment> DECAPITATION_ENCHANTMENT =
            ENCHANTMENTS.register("decapitation", GunEnchantments.Decapitation::new);
    public static final RegistryObject<Enchantment> CHARGE_ENCHANTMENT =
            ENCHANTMENTS.register("charge", GunEnchantments.Charge::new);
    public static final RegistryObject<Enchantment> ABYSS_GAZER_ENCHANTMENT =
            ENCHANTMENTS.register("abyssgazer", GunEnchantments.AbyssGazer::new);
    public static final RegistryObject<Enchantment> DOUBLE_SHOT_ENCHANTMENT =
            ENCHANTMENTS.register("double_shot", GunEnchantments.DoubleShot::new);
    public static final RegistryObject<Enchantment> FOCUSED_AMMO_ENCHANTMENT =
            ENCHANTMENTS.register("focused_ammo", GunEnchantments.FocusedAmmo::new);
    public static final RegistryObject<Enchantment> ARCANA_EDEN_ENCHANTMENT =
            ENCHANTMENTS.register("arcana_eden", GunEnchantments.ArcanaEden::new);
    public static final RegistryObject<Enchantment> PATIENCE_ENCHANTMENT =
            ENCHANTMENTS.register("patience", GunEnchantments.Patience::new);
    public static final RegistryObject<Enchantment> SCARLET_DEATH_ENCHANTMENT =
            ENCHANTMENTS.register("scarlet_death", GunEnchantments.ScarletDeath::new);
    public static final RegistryObject<Enchantment> TOKONAGI_ENCHANTMENT =
            ENCHANTMENTS.register("tokonagi", GunEnchantments.Tokonagi::new);
    public static final RegistryObject<Enchantment> EMBER_ENCHANTMENT =
            ENCHANTMENTS.register("ember", GunEnchantments.Ember::new);
    public static final RegistryObject<Enchantment> POISED_ENCHANTMENT =
            ENCHANTMENTS.register("poised", GunEnchantments.Poised::new);
    public static final RegistryObject<Enchantment> SEAL_FLARE_ENCHANTMENT =
            ENCHANTMENTS.register("seal_flare", GunEnchantments.SealFlare::new);

    @SuppressWarnings("removal")
    public TaczFixesMod() {
        for (var entry : Config.SPECS.entrySet()) {
            ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, entry.getValue(),
                    "taczfixes/" + entry.getKey() + ".toml");
        }
        MinecraftForge.EVENT_BUS.register(new LimbDamageHandler());
        MinecraftForge.EVENT_BUS.register(new SpreadRampHandler());
        MinecraftForge.EVENT_BUS.register(new JumpInaccuracyHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.CustomSlotOrphanHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.ShieldHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.GunDamageReductionHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.InputStateCleanHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.GunDataOverrideReloadHandler());
        MinecraftForge.EVENT_BUS.register(new TaczFixesDataHandler());
        MinecraftForge.EVENT_BUS.register(new GunLevelHandler());
        MinecraftForge.EVENT_BUS.register(new GunArchiveHandler());
        MinecraftForge.EVENT_BUS.register(new BlindFireHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.PlayerStateCleanupHandler());
        MinecraftForge.EVENT_BUS.register(new GunAnvilHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.GunDurabilityHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.AimingStaminaHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.StaminaHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.ChargeCapabilityHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.GunSmithTableEnergyHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.compat.arcana.ArcanaSkillBridge());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.CompatCommand());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.GunEnchantmentHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.BlockPenetrationHandler());
        MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.common.handler.WindHandler());
        if (net.minecraftforge.fml.ModList.get().isLoaded("irons_spellbooks")) {
            try {
                MinecraftForge.EVENT_BUS.register(Class.forName("com.ssscript.taczfixes.common.handler.GunSpellHandler")
                        .getDeclaredConstructor().newInstance());
            } catch (Throwable ignored) {
            }
        }
        NetworkHandler.init();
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
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ENCHANTMENTS.register(modBus);
        ITEMS.register(modBus);
        LOOT_MODIFIERS.register("finish_blueprint", () -> BlueprintLootModifier.CODEC);
        LOOT_MODIFIERS.register(modBus);
        LOOT_FUNCTION_TYPES.register(modBus);
        ATTRIBUTES.register(modBus);
        PARTICLE_TYPES.register(modBus);
        SOUND_EVENTS.register(modBus);
        modBus.addListener(this::onEntityAttributeModification);
        if (net.minecraftforge.fml.loading.FMLLoader.getDist().isClient()) {
            ModLoadingContext.get().registerExtensionPoint(
                    net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory(
                            (mc, parent) -> com.ssscript.taczfixes.client.screen.ConfigScreen.create(parent)));
            com.ssscript.taczfixes.client.render.LightManager.injectShaders();
            modBus.addListener(this::onClientSetup);
            modBus.addListener(this::onRegisterKeyMappings);
            modBus.addListener(this::onRegisterClientReloadListeners);
            modBus.addListener(this::onRegisterGuiOverlays);
            modBus.addListener(com.ssscript.taczfixes.client.particle.MetalSparkParticle::registerProviders);
        }
    }

    private void onRegisterGuiOverlays(net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("aiming_stamina", new com.ssscript.taczfixes.client.hud.AimingStaminaOverlay());
        event.registerAboveAll("stamina", new com.ssscript.taczfixes.client.hud.StaminaOverlay());
    }

    private void onEntityAttributeModification(net.minecraftforge.event.entity.EntityAttributeModificationEvent event) {
        event.add(net.minecraft.world.entity.EntityType.PLAYER, AIMING_STAMINA_ATTRIBUTE.get());
        event.add(net.minecraft.world.entity.EntityType.PLAYER, AIMING_STAMINA_CONSUMPTION_ATTRIBUTE.get());
        event.add(net.minecraft.world.entity.EntityType.PLAYER, AIMING_STAMINA_RECOVERY_ATTRIBUTE.get());
        event.add(net.minecraft.world.entity.EntityType.PLAYER, STAMINA_ATTRIBUTE.get());
        event.add(net.minecraft.world.entity.EntityType.PLAYER, STAMINA_RECOVERY_ATTRIBUTE.get());
        event.add(net.minecraft.world.entity.EntityType.PLAYER, STAMINA_CONSUMPTION_ATTRIBUTE.get());
        event.add(net.minecraft.world.entity.EntityType.PLAYER, SOUND_PROOFING_ATTRIBUTE.get());
    }

    private void onRegisterClientReloadListeners(net.minecraftforge.client.event.RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new com.ssscript.taczfixes.client.util.ClientDisplayDataReloadListener());
        event.registerReloadListener(new com.ssscript.taczfixes.client.util.attachment.AttachmentAnimationReloadListener());
        event.registerReloadListener(new com.ssscript.taczfixes.common.data.AdapterNativeDataReloadListener());
        event.registerReloadListener((barrier, resourceManager, preparationsProfiler, reloadProfiler, backgroundExecutor, gameExecutor) ->
                java.util.concurrent.CompletableFuture.completedFuture(null).thenCompose(barrier::wait)
                        .thenRunAsync(com.ssscript.taczfixes.client.util.crosshair.CrosshairPartLayout::clear, gameExecutor)
                        // 圆形准星动态贴图缓存也要在资源重载后失效并释放, 否则旧贴图残留且无限增长。
                        .thenRunAsync(com.ssscript.taczfixes.client.util.crosshair.ExpandedCircleCrosshair::clear, gameExecutor));
    }

    private void onRegisterKeyMappings(net.minecraftforge.client.event.RegisterKeyMappingsEvent event) {
        event.register(com.ssscript.taczfixes.client.handler.ScopeSwitchHandler.SWITCH_SCOPE_KEY);
        event.register(com.ssscript.taczfixes.client.handler.ZeroingHandler.CYCLE_ZEROING_KEY);
        event.register(com.ssscript.taczfixes.client.handler.ZeroingHandler.AUTO_ZEROING_KEY);
        event.register(com.ssscript.taczfixes.client.handler.ConfigKeyHandler.OPEN_CONFIG_KEY);
        event.register(com.ssscript.taczfixes.client.handler.EditDataKeyHandler.EDIT_DATA_KEY);
        event.register(com.ssscript.taczfixes.client.handler.HoldBreathKeyHandler.HOLD_BREATH_KEY);
        event.register(com.ssscript.taczfixes.client.handler.GunPackKeyHandler.GUN_PACK_KEY);
        event.register(com.ssscript.taczfixes.client.handler.GunArchiveInput.OPEN);
        event.register(com.ssscript.taczfixes.client.handler.BlindFireClient.KEY);
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            com.ssscript.taczfixes.client.util.TextShowPapiCompat.registerZeroing();
            com.ssscript.taczfixes.client.util.TextShowPapiCompat.registerWind();
            // 世界渲染结束(AFTER_LEVEL, 手部渲染之前)复制场景颜色/深度, 供 PBR 屏幕空间反射采样。
            MinecraftForge.EVENT_BUS.addListener(
                    com.ssscript.taczfixes.client.render.PbrRenderer::onRenderLevelStage);
            MinecraftForge.EVENT_BUS.addListener(
                    com.ssscript.taczfixes.client.render.KillEffectRenderer::onRenderLevelStage);
            // 迷彩切换后让渲染侧按物品实例的缓存失效, 改装界面里立即看到效果
            com.ssscript.taczfixes.common.util.GunColorStorage.setCamoChangeListener(com.ssscript.taczfixes.client.util.camo.DynamicCamo::invalidate);
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.util.attachment.AttachmentAnimationCameraHandler());
            MinecraftForge.EVENT_BUS.register(new SteplessZoomHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.ScopeSwitchHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.ZeroingHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.ConfigKeyHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.SmartScopeHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.FreezeInputHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.EditDataKeyHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.GunDataMessageHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.InputSyncHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.HoldBreathKeyHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.AimSwayHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.ScopeStencilHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.StaminaClientHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.ScopeFovTransitionHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.ArcanaOffhandKeyHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.CrawlHitboxDebugHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.DynamicCrosshairHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.GunDurabilityTooltipHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.GunArchiveInput());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.BlindFireClient());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.GunEnchantmentTooltipHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.GunPackKeyHandler());
            MinecraftForge.EVENT_BUS.register(new com.ssscript.taczfixes.client.handler.GunPackMenuButtonHandler());
            MinecraftForge.EVENT_BUS.register(com.ssscript.taczfixes.client.hud.aui.CustomHudController.instance());
            // 启动后后台检查已安装枪包更新; 有更新时在枪包管理界面显示红点
            com.ssscript.taczfixes.client.util.curseforge.GunPackUpdateChecker.checkOnStartupAsync();
        });
    }
}
