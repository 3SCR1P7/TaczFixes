package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.handler.GunEnchantmentHandler;
import com.ssscript.taczfixes.common.network.ServerMessageKillEffect;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** 战绩随枪保存。指令授予和重新挑战单独记录，避免改写累计战绩。 */
public final class GunArchive {
    private static final String KEY = "TaczFixesGunArchive";
    private static final String BLUEPRINTS = "UnlockedFinishes";
    private static final String GRANTED = "GrantedChallenges";
    private static final String RESTARTED = "RestartedChallenges";
    private static final String CHALLENGE_STATS = "ChallengeStats";
    private static final String PAUSED_LEVEL = "PausedChallengeLevel";
    public static final String SHOTS = "Shots";
    public static final String HITS = "Hits";
    public static final String KILLS = "Kills";
    public static final String HEADSHOTS = "HeadshotKills";
    public static final String PENETRATIONS = "WallKills";
    public static final String RICOCHETS = "RicochetKills";
    public static final String DISTANCE = "LongestKill";
    public static final String PLAYER_KILLS = "PlayerKills";
    public static final String DRAGONS = "Dragons";
    public static final String WITHERS = "Withers";
    public static final String WARDENS = "Wardens";
    public static final String ELDER_GUARDIANS = "ElderGuardians";
    private static final String KILL_EFFECT = "KillEffect";
    private static final String KILL_EFFECT_SIZE = "KillEffectSize";
    private static final String KILL_EFFECT_TARGETS = "KillEffectTargets";
    public static final Set<EntityType<?>> DEFAULT_EFFECT_TARGETS = Set.of(EntityType.PLAYER, EntityType.ENDER_DRAGON,
            EntityType.WITHER, EntityType.ELDER_GUARDIAN, EntityType.WARDEN);
    public static final int MIN_EFFECT_SIZE = 25;
    public static final int MAX_EFFECT_SIZE = 200;
    public static final int DEFAULT_EFFECT_SIZE = 100;
    public static final String MAKER = "Maker";
    public static final String MADE_DAY = "ManufacturedDay";
    public static final String TRANSFERS = "Transfers";
    private static final String CLOSE_KILLS = "CloseKills";
    private static final String DISTANT_HEADSHOTS = "HeadshotsAt100";
    private static final String HIP_KILLS = "HipKillsAt50";
    private static final String MELEE_KILLS = "MeleeKills";
    private static final String LAST_ROUND_KILLS = "LastRoundKills";
    private static final String FOCUSED_HITS = "FocusedHits";
    private static final String ONE_HIT_KILLS = "OneHitKills";
    private static final String STORM_KILLS = "ThunderKillsAt100";
    private static final String SNOW_KILLS = "SnowyBiomeKills";
    private static final String ELYTRA_KILLS = "ElytraKills";
    private static final String FALLING_KILLS = "FastFallKills";
    private static final String LEG_DAMAGE = "LegDamage";
    private static final String NIGHT_HEADSHOTS = "NightHeadshotsAt80";
    private static final String WALL_HEADSHOTS = "WallHeadshots";
    private static final String BEST_RUSH = "BestMonsterRush";
    private static final String RECENT_KILLS = "RecentMonsterKills";
    private static final int RUSH_SECONDS = 6;
    private static final String STRAYS = "Strays";
    private static final String BLAZES = "Blazes";
    private static final String FUSE_KILLS = "FusingCreeperKills";
    private static final String SPEED_KILLS = "RelativeSpeedKills";
    private static final String OLD_BANK_KILLS = "MonsterRicochetKills";
    private static final double SPEED_THRESHOLD = 50.0 / 20.0; // blocks per tick
    private static final java.util.WeakHashMap<ServerPlayer, Motion> PLAYER_MOTION = new java.util.WeakHashMap<>();
    private static final String VOID_KILLS = "VoidKills";
    private static final String BLIND_KILLS = "BlindMonsterKills";
    private static final String HIGH_GROUND_KILLS = "HighGroundMonsterKills";
    private static final String SUBMERGED_KILLS = "SubmergedMonsterKills";
    private static final String INVISIBLE_KILLS = "InvisibleMonsterKills";
    private static final String GHAST_KILLS = "GhastGunKills";
    private static final String LAST_STAND_HEADSHOTS = "LowHealthMonsterHeadshots";
    private static final String BEST_SHOT = "MostKillsPerShot";
    public static final String REACTIVE_PREFIX = "taczfixes:reactive/";
    public static final String ORBITAL_VERDICT = REACTIVE_PREFIX + "orbital_verdict";
    public static final String CHERRY_SODA = REACTIVE_PREFIX + "cherry_soda";
    public static final String STARRY_NIGHT = REACTIVE_PREFIX + "starry_night";
    public static final String ICE_AGE = REACTIVE_PREFIX + "ice_age";
    public static final String BLACK_OBSIDIAN_STARS = REACTIVE_PREFIX + "obsidian_stars";
    public static final String DAWN_FLEET = REACTIVE_PREFIX + "dawn_fleet";
    public static final List<String> LEGEND_FINISHES = List.of(ORBITAL_VERDICT, CHERRY_SODA, STARRY_NIGHT, ICE_AGE,
            BLACK_OBSIDIAN_STARS, DAWN_FLEET);
    private static final String LAST_FINISH_KILL = "LastFinishKill";
    private static final String FINISH_STREAK = "FinishStreak";
    public static final int FINISH_STREAK_TICKS = 80;
    public static final String REWARD_PREFIX = "taczfixes:mastery/";
    private static final String LAST_USER = "LastUser";
    private static final List<String> SHARED_CHALLENGE_STATS = List.of(KILLS, HEADSHOTS, PENETRATIONS, RICOCHETS,
            DISTANCE, DRAGONS, WITHERS, WARDENS, ELDER_GUARDIANS);

    private GunArchive() {}

    public enum Challenge {
        ROOKIE("rookie", null, 25),
        EXPERT("expert", null, 50),
        BATTLE_HARDENED("battle_hardened", null, 75),
        TIMELESS("timeless", null, 100),
        MARKSMAN("marksman", HEADSHOTS, 10),
        LONG_SHOT("long_shot", DISTANCE, 200),
        THROUGH_WALLS("through_walls", PENETRATIONS, 5),
        BANK_SHOT("bank_shot", RICOCHETS, 1),
        CLOSE_QUARTERS("close_quarters", CLOSE_KILLS, 15),
        SHARPSHOOTER("sharpshooter", DISTANT_HEADSHOTS, 3),
        DOUBLE_KILL("double_kill", BEST_SHOT, 2),
        WAGER("wager", HIP_KILLS, 1),
        ELBOW("elbow", MELEE_KILLS, 10),
        LAST_ROUND("last_round", LAST_ROUND_KILLS, 1),
        FOCUS("focus", FOCUSED_HITS, 1),
        ONE_HIT("one_hit", ONE_HIT_KILLS, 5),
        STORM_SHOT("storm_shot", STORM_KILLS, 1),
        SKY_HUNTER("sky_hunter", ELYTRA_KILLS, 3),
        JUDGMENT_DAY("judgment_day", FALLING_KILLS, 1),
        LEG_MASTER("leg_master", LEG_DAMAGE, 1000),
        VETERAN("veteran", KILLS, 100),
        WINTER_OFFENSIVE("winter_offensive", SNOW_KILLS, 100),
        BLIND_SPOT("blind_spot", BLIND_KILLS, 8),
        HIGH_GROUND("high_ground", HIGH_GROUND_KILLS, 10),
        BELOW_THE_SURFACE("below_the_surface", SUBMERGED_KILLS, 12),
        VANISHING_ACT("vanishing_act", INVISIBLE_KILLS, 8),
        SILENT_NETHER("silent_nether", GHAST_KILLS, 5),
        STARGAZER("stargazer", NIGHT_HEADSHOTS, 20, "stars"),
        RIFT_SHOT("rift_shot", WALL_HEADSHOTS, 15, "dimensional_fracture"),
        ENCORE("encore", BEST_RUSH, 8, "neon_stage"),
        TWILIGHT_OF_KINGS("twilight_of_kings", "BossHunt", 3, "world_vanquisher",
            DRAGONS, WITHERS, WARDENS, ELDER_GUARDIANS),
        POLAR_OPPOSITES("polar_opposites", "IceAndFire", 25, "frostfire", STRAYS, BLAZES),
        BEAT_THE_FUSE("beat_the_fuse", FUSE_KILLS, 10, "midnight_clock"),
        BANK_ARTIST("bank_artist", SPEED_KILLS, 1, "storm_breaker"),
        VOID_WALK("void_walk", VOID_KILLS, 1, "entrance_chaos"),
        LAST_STAND("last_stand", LAST_STAND_HEADSHOTS, 15, "molten_fission"),
        DRAGON_SLAYER("dragon_slayer", DRAGONS, 1),
        WITHER_HUNTER("wither_hunter", WITHERS, 1),
        DEEP_DARK("deep_dark", WARDENS, 1),
        POSEIDON("poseidon", ELDER_GUARDIANS, 3),
        LEGEND("legend", null, 0, "sakura_moon");

        private final String id;
        private final String stat;
        private final String finish;
        private final String[] targets;
        private final int quota;
        public final int goal;

        Challenge(String id, String stat, int goal) {
            this(id, stat, goal, null);
        }

        Challenge(String id, String stat, int quota, String finish, String... targets) {
            this.id = id;
            this.stat = stat;
            this.finish = finish;
            this.targets = targets;
            this.quota = quota == 0 ? ordinal() : quota;
            // 传奇枪械排在最后。多目标挑战按每种目标的上限分别计数。
            this.goal = this.quota * Math.max(1, targets.length);
        }

        public String camoId() {
            // Keep Gilded's original ID on saved guns and in refit codes.
            if (this == BATTLE_HARDENED) return REWARD_PREFIX + "legend";
            return finish == null ? REWARD_PREFIX + id : REACTIVE_PREFIX + finish;
        }

        public ResourceLocation commandId() {
            return ResourceLocation.fromNamespaceAndPath("taczfixes", id);
        }

        public String rewardKey() {
            if (finish != null) return "gui.taczfixes.finish." + finish;
            return "gui.taczfixes.archive." + id + ".reward";
        }

        public Component reward() {
            var skin = Component.translatable(rewardKey());
            for (KillEffect effect : KillEffect.values()) {
                if (effect.requirement == this) {
                    return skin.append(" + ").append(Component.translatable("gui.taczfixes.archive.kill_effect", effect.title()));
                }
            }
            return skin;
        }

        public Component title() {
            return Component.translatable("gui.taczfixes.archive." + id);
        }

        public Component description() {
            String key = "gui.taczfixes.archive." + id + ".objective";
            return this == ENCORE ? Component.translatable(key, goal, RUSH_SECONDS) : Component.translatable(key, quota);
        }

        public Component objective(CompoundTag data) {
            if (targets.length == 0 || granted(data)) return description();
            Object[] counts = new Object[targets.length];
            for (int i = 0; i < targets.length; i++) {
                counts[i] = targetCount(data, targets[i]) + "/" + quota;
            }
            return Component.translatable("gui.taczfixes.archive." + id + ".progress", counts);
        }

        private boolean granted(CompoundTag data) {
            return data.contains(GRANTED) && data.getCompound(GRANTED).getBoolean(id);
        }

        // Keep Chaos Gate unlocked for guns that completed the former High Seas challenge.
        private static boolean completedSeaHunt(CompoundTag data) {
            if (data.contains(GRANTED) && data.getCompound(GRANTED).getBoolean("high_seas")) return true;
            long drowned = data.getLong("Drowned");
            long guardians = data.getLong("Guardians");
            if (drowned < 20 || guardians < 20) return false;
            if (!data.contains(RESTARTED)) return true;
            CompoundTag restarted = data.getCompound(RESTARTED);
            if (!restarted.contains("SeaHunt")) return true;
            CompoundTag baseline = restarted.getCompound("SeaHunt");
            return drowned - baseline.getLong("Drowned") >= 20 && guardians - baseline.getLong("Guardians") >= 20;
        }

        private int targetCount(CompoundTag data, String target) {
            long count = challengeStat(data, target).getLong(target);
            if (data.contains(RESTARTED)) {
                CompoundTag restarted = data.getCompound(RESTARTED);
                if (restarted.contains(stat)) count -= restarted.getCompound(stat).getLong(target);
            }
            return (int) Math.max(0, Math.min(quota, count));
        }

        private void restart(CompoundTag data, CompoundTag restarted) {
            if (targets.length > 0) {
                // Take a baseline for this challenge only. Boss totals also drive individual rewards.
                CompoundTag baseline = new CompoundTag();
                for (String target : targets) baseline.putLong(target, challengeStat(data, target).getLong(target));
                restarted.put(stat, baseline);
            } else if (stat == null) {
                restarted.putBoolean(id, true);
            } else {
                restarted.putLong(stat, 0);
            }
        }

        public int progress(CompoundTag data, int level) {
            if (granted(data)) return goal;
            if (targets.length > 0) {
                int total = 0;
                for (String target : targets) total += targetCount(data, target);
                return total;
            }
            if (data.contains(RESTARTED)) {
                CompoundTag restarted = data.getCompound(RESTARTED);
                if (stat != null && restarted.contains(stat)) return (int) Math.min(goal, restarted.getDouble(stat));
                if (stat == null && restarted.contains(id)) return 0;
            }
            if (this == BANK_ARTIST && data.getLong(OLD_BANK_KILLS) >= 12) {
                CompoundTag retry = data.getCompound(RESTARTED);
                if (!retry.contains(OLD_BANK_KILLS) || retry.getLong(OLD_BANK_KILLS) >= 12) return goal;
            }
            if (this == VOID_WALK && completedSeaHunt(data)) return goal;
            if (this == LEGEND) {
                int completed = 0;
                for (Challenge other : CHALLENGES) {
                    if (other != LEGEND && other.progress(data, level) == other.goal) completed++;
                }
                return completed;
            }
            if (stat != null) return (int) Math.min(goal, challengeStat(data, stat).getDouble(stat));
            int challengeLevel = !Config.GUN_CHALLENGES_ENABLED.get() && data.contains(PAUSED_LEVEL)
                    ? data.getInt(PAUSED_LEVEL) : level;
            return Math.min(goal, challengeLevel);
        }
    }

    public enum KillEffect {
        NONE("none", null),
        BLACK_HOLE("black_hole", Challenge.DRAGON_SLAYER),
        INFERNO("inferno", Challenge.WITHER_HUNTER),
        SCULK("sculk", Challenge.DEEP_DARK),
        OCEAN("ocean", Challenge.POSEIDON),
        CHAMPION("champion", Challenge.LEGEND),
        ORBITAL_VERDICT("orbital_verdict", null),
        CHERRY_SODA("cherry_soda", null),
        STARRY_NIGHT("starry_night", null),
        ICE_AGE("ice_age", null),
        BLACK_OBSIDIAN_STARS("black_obsidian_stars", null),
        DAWN_FLEET("dawn_fleet", null);

        private final String id;
        public final Challenge requirement;

        KillEffect(String id, Challenge requirement) {
            this.id = id;
            this.requirement = requirement;
        }

        public Component title() {
            String prefix = followsFinish() ? "gui.taczfixes.finish." : "gui.taczfixes.kill_effect.";
            return Component.translatable(prefix + id);
        }

        public boolean followsFinish() {
            return this == ORBITAL_VERDICT || this == CHERRY_SODA || this == STARRY_NIGHT || this == ICE_AGE
                    || this == BLACK_OBSIDIAN_STARS || this == DAWN_FLEET;
        }

        // The original finish extension reads an enum ending at ICE_AGE.
        public boolean usesExtendedId() {
            return ordinal() > ICE_AGE.ordinal();
        }

        public static KillEffect forFinish(ItemStack stack, Player player) {
            String finish = GunColorStorage.getCamo(stack);
            if (player == null || !canSelectCamo(stack, finish, player)) return NONE;
            return switch (finish) {
                case GunArchive.ORBITAL_VERDICT -> ORBITAL_VERDICT;
                case GunArchive.CHERRY_SODA -> CHERRY_SODA;
                case GunArchive.STARRY_NIGHT -> STARRY_NIGHT;
                case GunArchive.ICE_AGE -> ICE_AGE;
                case GunArchive.BLACK_OBSIDIAN_STARS -> BLACK_OBSIDIAN_STARS;
                case GunArchive.DAWN_FLEET -> DAWN_FLEET;
                default -> NONE;
            };
        }

        public boolean canSelect(ItemStack stack, Player player) {
            if (followsFinish()) return this == forFinish(stack, player);
            return requirement == null || (player != null && player.isCreative())
                    || requirement.progress(get(stack), level(stack)) == requirement.goal;
        }
    }

    public static KillEffect selectedEffect(ItemStack stack, Player player) {
        String id = get(stack).getString(KILL_EFFECT);
        if (id.isEmpty()) return KillEffect.forFinish(stack, player);
        for (KillEffect effect : KillEffect.values()) {
            if (effect.id.equals(id) && effect.canSelect(stack, player)) return effect;
        }
        return KillEffect.NONE;
    }

    public static int effectSize(ItemStack stack) {
        int size = get(stack).getInt(KILL_EFFECT_SIZE);
        return size >= MIN_EFFECT_SIZE && size <= MAX_EFFECT_SIZE ? size : DEFAULT_EFFECT_SIZE;
    }

    public static Set<EntityType<?>> effectTargets(ItemStack gun) {
        CompoundTag data = get(gun);
        if (!data.contains(KILL_EFFECT_TARGETS, 10)) return DEFAULT_EFFECT_TARGETS;
        Set<EntityType<?>> targets = new HashSet<>();
        for (String name : data.getCompound(KILL_EFFECT_TARGETS).getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(name);
            if (id != null) BuiltInRegistries.ENTITY_TYPE.getOptional(id).ifPresent(targets::add);
        }
        return Set.copyOf(targets);
    }

    public static void selectEffect(Player player, ItemStack stack, KillEffect effect, int size, Set<EntityType<?>> targets) {
        if (size < MIN_EFFECT_SIZE || size > MAX_EFFECT_SIZE) return;
        if (IGun.getIGunOrNull(stack) == null || !effect.canSelect(stack, player)) return;
        update(stack, data -> {
            // An absent override follows the current finish. Keep an explicit opt-out on creative finishes.
            if (effect.followsFinish()) data.remove(KILL_EFFECT);
            else if (effect != KillEffect.NONE || data.contains(KILL_EFFECT) || KillEffect.forFinish(stack, player) != KillEffect.NONE) {
                data.putString(KILL_EFFECT, effect.id);
            }
            if (size == DEFAULT_EFFECT_SIZE) data.remove(KILL_EFFECT_SIZE);
            else data.putInt(KILL_EFFECT_SIZE, size);
            // Omitted means keep the existing list. An explicit empty list disables all targets.
            if (targets == null) return;
            if (DEFAULT_EFFECT_TARGETS.equals(targets)) {
                data.remove(KILL_EFFECT_TARGETS);
            } else {
                CompoundTag allowed = new CompoundTag();
                for (EntityType<?> type : targets) {
                    allowed.putBoolean(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(), true);
                }
                data.put(KILL_EFFECT_TARGETS, allowed);
            }
        });
    }

    private static final Challenge[] CHALLENGES = Challenge.values();
    private static final Map<String, Challenge> CAMO_REQUIREMENTS = Arrays.stream(CHALLENGES)
            .collect(Collectors.toUnmodifiableMap(Challenge::camoId, challenge -> challenge));

    /** A null selection means everything. Evaluate LEGEND last, after its prerequisites. */
    public static boolean changeChallenges(ItemStack gun, Challenge only, boolean grant) {
        int level = level(gun);
        CompoundTag data = get(gun).copy();
        CompoundTag granted = data.getCompound(GRANTED);
        CompoundTag restarted = data.getCompound(RESTARTED);
        data.put(GRANTED, granted);
        data.put(RESTARTED, restarted);
        boolean changed = false;
        for (Challenge challenge : CHALLENGES) {
            if (only != null && only != challenge) continue;
            boolean complete = challenge.progress(data, level) == challenge.goal;
            if (complete == grant) continue;
            changed = true;
            if (grant) {
                restarted.remove(challenge.id);
                if (challenge.progress(data, level) < challenge.goal) granted.putBoolean(challenge.id, true);
            } else {
                granted.remove(challenge.id);
                // Removing a command grant first restores any unfinished natural progress.
                if (challenge.progress(data, level) == challenge.goal) {
                    challenge.restart(data, restarted);
                }
                if (challenge != Challenge.LEGEND) restarted.remove(Challenge.LEGEND.id);
            }
        }
        if (!changed) return false;
        update(gun, archive -> {
            if (granted.isEmpty()) archive.remove(GRANTED);
            else archive.put(GRANTED, granted);
            if (restarted.isEmpty()) archive.remove(RESTARTED);
            else archive.put(RESTARTED, restarted);
        });
        if (!grant) {
            String camo = GunColorStorage.storedCamo(gun);
            if (!isCreativeFinish(camo) && !canUseCamo(gun, camo)) GunColorStorage.setCamo(gun, "");
            if (data.contains(KILL_EFFECT) && !KillEffect.NONE.id.equals(data.getString(KILL_EFFECT))
                    && selectedEffect(gun, null) == KillEffect.NONE) {
                update(gun, archive -> archive.remove(KILL_EFFECT));
            }
        }
        return true;
    }

    public static int level(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? 0 : GunLevelFormula.levelForXp(gun.getExp(stack));
    }

    public static Challenge camoRequirement(String id) {
        return CAMO_REQUIREMENTS.get(id);
    }

    public static boolean isCreativeFinish(String id) {
        return id != null && LEGEND_FINISHES.contains(id);
    }

    public static boolean unlockFinish(ItemStack gun, String id) {
        if (!isCreativeFinish(id) || IGun.getIGunOrNull(gun) == null || canUseCamo(gun, id)) return false;
        update(gun, data -> {
            CompoundTag finishes = data.getCompound(BLUEPRINTS);
            finishes.putBoolean(id, true);
            data.put(BLUEPRINTS, finishes);
        });
        return true;
    }

    public static boolean canSelectCamo(ItemStack gun, String id, Player player) {
        return canUseCamo(gun, id) || (player != null && player.isCreative()
                && (isCreativeFinish(id) || camoRequirement(id) != null));
    }

    public static boolean canUseCamo(ItemStack gun, String id) {
        if (id == null || id.isEmpty()) return true;
        if (isCreativeFinish(id)) {
            return gun != null && !gun.isEmpty() && get(gun).getCompound(BLUEPRINTS).getBoolean(id);
        }
        Challenge required = camoRequirement(id);
        if (required == null) return !id.startsWith(REWARD_PREFIX);
        if (gun == null || gun.isEmpty()) return false;
        return required.progress(get(gun), required.stat == null ? level(gun) : 0) == required.goal;
    }

    public static CompoundTag get(ItemStack stack) {
        CompoundTag root = ItemNbt.get(stack);
        return root == null ? new CompoundTag() : root.getCompound(KEY);
    }

    private static void update(ItemStack stack, Consumer<CompoundTag> change) {
        ItemNbt.mutate(stack, root -> {
            CompoundTag data = root.getCompound(KEY);
            change.accept(data);
            root.put(KEY, data);
        });
    }

    // Use legacy archive totals until the first pause. Keep subsequent archive and challenge totals separate.
    private static CompoundTag challengeStat(CompoundTag data, String stat) {
        if (!data.contains(CHALLENGE_STATS)) return data;
        CompoundTag tracked = data.getCompound(CHALLENGE_STATS);
        return tracked.contains(stat) ? tracked : data;
    }

    private static void pauseChallenges(CompoundTag data, int level) {
        if (!data.contains(PAUSED_LEVEL)) {
            data.putInt(PAUSED_LEVEL, level);
            data.remove(RECENT_KILLS);
        }
        if (data.contains(CHALLENGE_STATS)) return;
        CompoundTag tracked = new CompoundTag();
        for (String stat : SHARED_CHALLENGE_STATS) {
            if (DISTANCE.equals(stat)) tracked.putDouble(stat, data.getDouble(stat));
            else tracked.putLong(stat, data.getLong(stat));
        }
        data.put(CHALLENGE_STATS, tracked);
    }

    private static void incrementArchiveStat(CompoundTag data, String stat, boolean challenges) {
        if (!challenges) {
            incrementCounter(data, stat);
            return;
        }
        CompoundTag tracked = challengeStat(data, stat);
        if (tracked != data) incrementCounter(tracked, stat);
        increment(data, stat);
    }

    private static void increment(CompoundTag data, String stat) {
        incrementCounter(data, stat);
        if (data.contains(RESTARTED)) {
            CompoundTag restarted = data.getCompound(RESTARTED);
            if (restarted.contains(stat)) incrementCounter(restarted, stat);
        }
    }

    private static void incrementCounter(CompoundTag data, String stat) {
        long value = data.getLong(stat);
        if (value < Long.MAX_VALUE) data.putLong(stat, value + 1);
    }

    private static void recordMaximum(CompoundTag data, String stat, double value) {
        if (value > data.getDouble(stat)) {
            if (BEST_SHOT.equals(stat)) data.putInt(stat, (int) value);
            else data.putDouble(stat, value);
        }
        if (data.contains(RESTARTED)) {
            CompoundTag restarted = data.getCompound(RESTARTED);
            if (restarted.contains(stat) && value > restarted.getDouble(stat)) restarted.putDouble(stat, value);
        }
    }

    public static void manufacture(ItemStack result, ServerPlayer maker) {
        if (IGun.getIGunOrNull(result) == null || get(result).contains(MAKER)) return;
        update(result, data -> {
            data.putString(MAKER, maker.getGameProfile().getName());
            data.putLong(MADE_DAY, maker.serverLevel().getServer().overworld().getDayTime() / 24000L + 1);
        });
    }

    public static void fire(ItemStack gun, ServerPlayer player) {
        update(gun, data -> {
            if (!data.hasUUID(LAST_USER) || !player.getUUID().equals(data.getUUID(LAST_USER))) {
                if (data.hasUUID(LAST_USER)) increment(data, TRANSFERS);
                data.putUUID(LAST_USER, player.getUUID());
            }
            increment(data, SHOTS);
            if (Challenge.LAST_STAND.camoId().equals(GunColorStorage.storedCamo(gun)) && gun.getItem() instanceof IGun item) {
                long delay = CeaseFireTiming.delay(player, gun, item, player.getMainHandItem() == gun);
                FinishPulse.fire(data, player.level().getGameTime(), (int) ((delay + 49) / 50));
            }
        });
    }

    public static void levelChanged(ItemStack gun, ServerPlayer player, int before, int after) {
        if (after <= before) return;
        if (!Config.GUN_CHALLENGES_ENABLED.get()) {
            if (!get(gun).contains(PAUSED_LEVEL)) update(gun, data -> pauseChallenges(data, before));
            return;
        }
        CompoundTag data = get(gun);
        List<Challenge> completed = new ArrayList<>();
        for (Challenge challenge : CHALLENGES) {
            if (challenge.stat == null && challenge.progress(data, before) < challenge.goal) completed.add(challenge);
        }
        if (data.contains(PAUSED_LEVEL)) update(gun, archive -> archive.remove(PAUSED_LEVEL));
        // An already levelled gun can earn a revoked level challenge again on its next level-up.
        if (data.contains(RESTARTED)) {
            update(gun, archive -> {
                CompoundTag restarted = archive.getCompound(RESTARTED);
                for (Challenge challenge : completed) {
                    if (challenge != Challenge.LEGEND) restarted.remove(challenge.id);
                }
                if (restarted.isEmpty()) archive.remove(RESTARTED);
            });
        }
        CompoundTag current = get(gun);
        completed.removeIf(challenge -> challenge.progress(current, after) < challenge.goal);
        if (!completed.isEmpty()) announce(player, gun, completed);
    }

    private static void record(ItemStack gun, ServerPlayer player, boolean challenges, Consumer<CompoundTag> change) {
        int level = level(gun);
        if (!challenges) {
            update(gun, data -> {
                pauseChallenges(data, level);
                change.accept(data);
            });
            return;
        }
        List<Challenge> completed = new ArrayList<>();
        update(gun, data -> {
            for (Challenge challenge : CHALLENGES) {
                if (challenge.progress(data, level) < challenge.goal) completed.add(challenge);
            }
            data.remove(PAUSED_LEVEL);
            change.accept(data);
            completed.removeIf(challenge -> challenge.progress(data, level) < challenge.goal);
        });
        if (!completed.isEmpty()) announce(player, gun, completed);
    }

    public static boolean defeated(LivingEntity target) {
        return target.isDeadOrDying() || target instanceof EnderDragon dragon
                && dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.DYING;
    }

    public static void meleeKill(ItemStack gun, ServerPlayer player, LivingEntity target) {
        if (IGun.getIGunOrNull(gun) == null) return;
        boolean challenges = Config.GUN_CHALLENGES_ENABLED.get();
        record(gun, player, challenges, data -> {
            if (challenges) {
                increment(data, MELEE_KILLS);
                recordKillPosition(data, player);
            }
            recordTarget(data, gun, player, target, challenges);
        });
        playEffect(gun, player, target);
    }

    private static void recordKillPosition(CompoundTag data, ServerPlayer player) {
        if (player.level().dimension() == Level.END && player.getY() <= 0.0) increment(data, VOID_KILLS);
        if (player.isFallFlying()) {
            increment(data, ELYTRA_KILLS);
        } else if (!player.onGround() && !player.isPassenger() && !player.getAbilities().flying
                && !player.isInWaterOrBubble() && !player.isInLava() && player.fallDistance > 0
                && GunEnchantmentHandler.downwardSpeed(player) >= 1.0) {
            increment(data, FALLING_KILLS);
        }
    }

    public static void legDamage(ItemStack gun, ServerPlayer player, float amount) {
        if (!Config.GUN_CHALLENGES_ENABLED.get() || gun.isEmpty() || !Float.isFinite(amount) || amount <= 0) return;
        // Keep fractional damage between pellets. Only the hit crossing the goal needs a full challenge check.
        CompoundTag data = get(gun);
        boolean retry = data.contains(RESTARTED) && data.getCompound(RESTARTED).contains(LEG_DAMAGE);
        double previous = (retry ? data.getCompound(RESTARTED) : data).getDouble(LEG_DAMAGE);
        if (previous >= Challenge.LEG_MASTER.goal) return;
        double total = Math.min(Challenge.LEG_MASTER.goal, previous + amount);
        Consumer<CompoundTag> add = archive -> {
            CompoundTag progress = retry ? archive.getCompound(RESTARTED) : archive;
            progress.putDouble(LEG_DAMAGE, total);
        };
        if (total >= Challenge.LEG_MASTER.goal) record(gun, player, true, add);
        else update(gun, add);
    }

    private static String specialTarget(LivingEntity target) {
        if (target instanceof ServerPlayer) return PLAYER_KILLS;
        if (target.getType() == EntityType.ENDER_DRAGON) return DRAGONS;
        if (target.getType() == EntityType.WITHER) return WITHERS;
        if (target.getType() == EntityType.ELDER_GUARDIAN) return ELDER_GUARDIANS;
        if (target.getType() == EntityType.WARDEN) return WARDENS;
        if (target.getType() == EntityType.STRAY) return STRAYS;
        if (target.getType() == EntityType.BLAZE) return BLAZES;
        return null;
    }

    public static long lastFinishKill(ItemStack gun) {
        return lastFinishKill(get(gun));
    }

    public static long lastFinishKill(CompoundTag data) {
        return data.contains(LAST_FINISH_KILL) ? data.getLong(LAST_FINISH_KILL) : -1;
    }

    public static int finishStreak(CompoundTag data) {
        return data.getInt(FINISH_STREAK);
    }

    private record Motion(Vec3 position, Vec3 velocity, int tick, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {}

    // Movement packets update player positions without setting horizontal delta movement.
    public static void sampleMotion(ServerPlayer player) {
        if (!Config.GUN_CHALLENGES_ENABLED.get()) return;
        Motion last = PLAYER_MOTION.get(player);
        Vec3 position = player.position();
        var dimension = player.level().dimension();
        Vec3 velocity = last != null && last.tick + 1 == player.tickCount && last.dimension == dimension
                ? position.subtract(last.position) : Vec3.ZERO;
        PLAYER_MOTION.put(player, new Motion(position, velocity, player.tickCount, dimension));
    }

    private static Vec3 velocity(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            Motion motion = PLAYER_MOTION.get(player);
            if (motion != null && motion.dimension == player.level().dimension()) return motion.velocity;
        }
        return entity.position().subtract(entity.xo, entity.yo, entity.zo);
    }

    private static void recordTarget(CompoundTag data, ItemStack gun, ServerPlayer player, LivingEntity target,
                                     boolean challenges) {
        if (challenges) {
            var position = target.blockPosition();
            if (target.level().getBiome(position).value().getPrecipitationAt(position) == Biome.Precipitation.SNOW) {
                increment(data, SNOW_KILLS);
            }
            if (velocity(player).distanceToSqr(velocity(target)) >= SPEED_THRESHOLD * SPEED_THRESHOLD) {
                increment(data, SPEED_KILLS);
            }
        }

        String finish = GunColorStorage.getCamo(gun);
        // Pack shaders are client resources. Keep the kill snapshot on the actual gun for every observer.
        if (!finish.isEmpty() && !finish.startsWith(REWARD_PREFIX)) {
            long now = target.level().getGameTime();
            long last = lastFinishKill(data);
            int previous = last >= 0 && last <= now && now - last <= FINISH_STREAK_TICKS ? finishStreak(data) : 0;
            data.putInt(FINISH_STREAK, previous + 1);
            data.putLong(LAST_FINISH_KILL, now);
            if (Challenge.VOID_WALK.camoId().equals(finish)) FinishPulse.accrete(data, now);
            if (Challenge.LAST_STAND.camoId().equals(finish)) FinishPulse.ignite(data, now);
        }
        String stat = specialTarget(target);
        if (stat == null) return;
        if (STRAYS.equals(stat) || BLAZES.equals(stat)) {
            if (challenges) increment(data, stat);
        } else {
            incrementArchiveStat(data, stat, challenges);
        }
    }

    private static void playEffect(ItemStack gun, ServerPlayer player, LivingEntity target) {
        CompoundTag data = get(gun);
        if (!data.contains(KILL_EFFECT) && !data.contains(BLUEPRINTS) && !player.isCreative()) return;
        EntityType<?> type = target instanceof ServerPlayer ? EntityType.PLAYER : target.getType();
        boolean allowed = data.contains(KILL_EFFECT_TARGETS, 10)
                ? data.getCompound(KILL_EFFECT_TARGETS).getBoolean(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString())
                : DEFAULT_EFFECT_TARGETS.contains(type);
        if (!allowed) return;
        KillEffect effect = selectedEffect(gun, player);
        if (effect != KillEffect.NONE) ServerMessageKillEffect.broadcast(player, target, effect, effectSize(gun) / 100f);
    }

    public static void hit(ItemStack gun, ServerPlayer player, ShotOrigin shot) {
        if (Config.GUN_CHALLENGES_ENABLED.get() && shot.focused()) {
            record(gun, player, true, data -> recordHit(data, shot, true));
        } else {
            update(gun, data -> increment(data, HITS));
        }
    }

    private static void recordHit(CompoundTag data, ShotOrigin shot, boolean challenges) {
        increment(data, HITS);
        if (challenges && shot.focused()) increment(data, FOCUSED_HITS);
    }

    private static void recordRush(CompoundTag data, long now) {
        if (Challenge.ENCORE.progress(data, 0) == Challenge.ENCORE.goal) return;
        // Keep only the active six-second window. Unrelated kills never reset the streak.
        long[] times = data.getLongArray(RECENT_KILLS);
        int first = 0;
        if (times.length >= Challenge.ENCORE.goal || times.length > 0 && times[times.length - 1] > now) {
            first = times.length;
        }
        while (first < times.length && times[first] < now - RUSH_SECONDS * 20L) first++;
        int count = times.length - first + 1;
        recordMaximum(data, BEST_RUSH, count);
        if (count >= Challenge.ENCORE.goal) {
            data.remove(RECENT_KILLS);
        } else {
            long[] window = Arrays.copyOfRange(times, first, times.length + 1);
            window[count - 1] = now;
            data.putLongArray(RECENT_KILLS, window);
        }
    }

    public static void kill(ItemStack gun, ServerPlayer player, LivingEntity target, Vec3 start,
                            ShotOrigin shot, boolean headshot, boolean throughWall, boolean ricochet) {
        int killsThisShot = shot.recordKill(target.getUUID());
        if (killsThisShot == 0) return;
        boolean challenges = Config.GUN_CHALLENGES_ENABLED.get();
        record(gun, player, challenges, data -> {
            if (shot.markHit()) recordHit(data, shot, challenges);
            incrementArchiveStat(data, KILLS, challenges);
            recordTarget(data, gun, player, target, challenges);
            if (headshot) incrementArchiveStat(data, HEADSHOTS, challenges);
            if (throughWall) incrementArchiveStat(data, PENETRATIONS, challenges);
            if (ricochet) incrementArchiveStat(data, RICOCHETS, challenges);
            double distance = start == null ? 0.0 : start.distanceTo(target.getBoundingBox().getCenter());
            if (challenges) {
                CompoundTag tracked = challengeStat(data, DISTANCE);
                if (tracked != data) recordMaximum(tracked, DISTANCE, distance);
                recordMaximum(data, DISTANCE, distance);
            } else {
                if (distance > data.getDouble(DISTANCE)) data.putDouble(DISTANCE, distance);
                return;
            }
            if (shot.lastRound()) increment(data, LAST_ROUND_KILLS);
            if (shot.wasFullHealth(target)) increment(data, ONE_HIT_KILLS);
            recordKillPosition(data, player);
            recordMaximum(data, BEST_SHOT, killsThisShot);
            boolean monster = target.getType().getCategory() == MobCategory.MONSTER;
            if (monster) {
                recordRush(data, target.level().getGameTime());
                if (shot.blindFire()) increment(data, BLIND_KILLS);
                if (shot.shooterY() - target.getY() >= 20.0) increment(data, HIGH_GROUND_KILLS);
                if (target.isEyeInFluid(FluidTags.WATER)) increment(data, SUBMERGED_KILLS);
                if (shot.invisible()) increment(data, INVISIBLE_KILLS);
                if (target.getType() == EntityType.GHAST) increment(data, GHAST_KILLS);
                if (throughWall && headshot) increment(data, WALL_HEADSHOTS);
                if (headshot && shot.lowHealth()) increment(data, LAST_STAND_HEADSHOTS);
                if (target instanceof Creeper creeper && (creeper.getSwellDir() > 0 || creeper.isIgnited())) {
                    increment(data, FUSE_KILLS);
                }
            }
            if (start != null) {
                if (distance <= 5) increment(data, CLOSE_KILLS);
                if (!shot.aimed() && distance >= 50) increment(data, HIP_KILLS);
                if (headshot && distance >= 100) increment(data, DISTANT_HEADSHOTS);
                if (monster && headshot && distance >= 80 && target.level().dimension() == Level.OVERWORLD) {
                    long time = target.level().getDayTime() % 24000L;
                    if (time >= 13000 && time < 23000) increment(data, NIGHT_HEADSHOTS);
                }
                if (distance >= 100 && player.serverLevel().isThundering()) increment(data, STORM_KILLS);
            }
        });
        playEffect(gun, player, target);
    }

    private static Component gunName(ItemStack gun) {
        IGun item = IGun.getIGunOrNull(gun);
        if (item == null || gun.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) return gun.getHoverName();
        return TimelessAPI.getCommonGunIndex(item.getGunId(gun))
                .map(index -> index.getPojo().getName())
                .filter(key -> !key.isBlank())
                .<Component>map(Component::translatable)
                .orElseGet(gun::getHoverName);
    }

    private static void announce(ServerPlayer player, ItemStack gun, List<Challenge> completed) {
        var players = player.serverLevel().getServer().getPlayerList();
        Component name = gunName(gun);
        for (Challenge challenge : completed) {
            Component details = challenge.title().copy().withStyle(ChatFormatting.DARK_PURPLE)
                    .append(Component.literal("\n").append(name).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal("\n").append(challenge.description()).withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("\n").append(Component.translatable("gui.taczfixes.archive.unlock",
                            challenge.reward())).withStyle(ChatFormatting.GOLD));
            Component link = ComponentUtils.wrapInSquareBrackets(challenge.title()).withStyle(style -> style
                    .withColor(ChatFormatting.DARK_PURPLE)
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, details)));
            players.broadcastSystemMessage(Component.translatable("chat.taczfixes.archive.challenge",
                    player.getDisplayName(), name, link), false);
        }
        for (ServerPlayer listener : players.getPlayers()) {
            listener.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 0.65f, 1.0f);
        }
    }
}
