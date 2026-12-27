package com.ssscript.taczfixes.common.util;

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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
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
    private static final String GRANTED = "GrantedChallenges";
    private static final String RESTARTED = "RestartedChallenges";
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
    private static final String BEST_SHOT = "MostKillsPerShot";
    public static final String REACTIVE_PREFIX = "taczfixes:reactive/";
    private static final String LAST_FINISH_KILL = "LastFinishKill";
    public static final String REWARD_PREFIX = "taczfixes:mastery/";
    private static final String LAST_USER = "LastUser";

    private GunArchive() {}

    public enum Challenge {
        ROOKIE("rookie", null, 20),
        EXPERT("expert", null, 50),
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
        STARGAZER("stargazer", NIGHT_HEADSHOTS, 20, "stars"),
        RIFT_SHOT("rift_shot", WALL_HEADSHOTS, 15, "dimensional_fracture"),
        ENCORE("encore", BEST_RUSH, 8, "neon_stage"),
        TWILIGHT_OF_KINGS("twilight_of_kings", "BossHunt", 3, "world_vanquisher",
            DRAGONS, WITHERS, WARDENS, ELDER_GUARDIANS),
        POLAR_OPPOSITES("polar_opposites", "IceAndFire", 25, "frostfire", STRAYS, BLAZES),
        DRAGON_SLAYER("dragon_slayer", DRAGONS, 1),
        WITHER_HUNTER("wither_hunter", WITHERS, 1),
        DEEP_DARK("deep_dark", WARDENS, 1),
        POSEIDON("poseidon", ELDER_GUARDIANS, 3),
        LEGEND("legend", null, 0);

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

        private int targetCount(CompoundTag data, String target) {
            long count = data.getLong(target);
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
                for (String target : targets) baseline.putLong(target, data.getLong(target));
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
            if (this == LEGEND) {
                int completed = 0;
                for (Challenge other : CHALLENGES) {
                    if (other != LEGEND && other.progress(data, level) == other.goal) completed++;
                }
                return completed;
            }
            return stat == null ? Math.min(goal, level) : (int) Math.min(goal, data.getDouble(stat));
        }
    }

    public enum KillEffect {
        NONE("none", null),
        BLACK_HOLE("black_hole", Challenge.DRAGON_SLAYER),
        INFERNO("inferno", Challenge.WITHER_HUNTER),
        SCULK("sculk", Challenge.DEEP_DARK),
        OCEAN("ocean", Challenge.POSEIDON),
        CHAMPION("champion", Challenge.LEGEND);

        private final String id;
        public final Challenge requirement;

        KillEffect(String id, Challenge requirement) {
            this.id = id;
            this.requirement = requirement;
        }

        public Component title() {
            return Component.translatable("gui.taczfixes.kill_effect." + id);
        }

        public boolean unlocked(ItemStack stack) {
            return requirement == null || requirement.progress(get(stack), level(stack)) == requirement.goal;
        }
    }

    public static KillEffect selectedEffect(ItemStack stack) {
        String id = get(stack).getString(KILL_EFFECT);
        if (!id.isEmpty()) {
            for (KillEffect effect : KillEffect.values()) {
                if (effect.id.equals(id) && effect.unlocked(stack)) return effect;
            }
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

    public static void selectEffect(ItemStack stack, KillEffect effect, int size, Set<EntityType<?>> targets) {
        if (size < MIN_EFFECT_SIZE || size > MAX_EFFECT_SIZE) return;
        if (IGun.getIGunOrNull(stack) == null || !effect.unlocked(stack)) return;
        update(stack, data -> {
            if (effect == KillEffect.NONE) data.remove(KILL_EFFECT);
            else data.putString(KILL_EFFECT, effect.id);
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
            if (!canUseCamo(gun, GunColorStorage.storedCamo(gun))) GunColorStorage.setCamo(gun, "");
            if (data.contains(KILL_EFFECT) && selectedEffect(gun) == KillEffect.NONE) {
                update(gun, archive -> archive.remove(KILL_EFFECT));
            }
        }
        return true;
    }

    public static int level(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? 0 : GunLevelFormula.levelForXp(gun.getExp(stack));
    }

    public static boolean canUseCamo(ItemStack gun, String id) {
        if (id == null || id.isEmpty()) return true;
        Challenge required = CAMO_REQUIREMENTS.get(id);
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
        });
    }

    public static void levelChanged(ItemStack gun, ServerPlayer player, int before, int after) {
        if (after <= before) return;
        CompoundTag data = get(gun);
        List<Challenge> completed = new ArrayList<>();
        for (Challenge challenge : CHALLENGES) {
            if (challenge.stat == null && challenge.progress(data, before) < challenge.goal) completed.add(challenge);
        }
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

    private static void record(ItemStack gun, ServerPlayer player, Consumer<CompoundTag> change) {
        int level = level(gun);
        List<Challenge> completed = new ArrayList<>();
        update(gun, data -> {
            for (Challenge challenge : CHALLENGES) {
                if (challenge.progress(data, level) < challenge.goal) completed.add(challenge);
            }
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
        record(gun, player, data -> {
            increment(data, MELEE_KILLS);
            recordAirborneKill(data, player);
            recordTarget(data, gun, target);
        });
        playEffect(gun, player, target);
    }

    private static void recordAirborneKill(CompoundTag data, ServerPlayer player) {
        if (player.isFallFlying()) {
            increment(data, ELYTRA_KILLS);
        } else if (!player.onGround() && !player.isPassenger() && !player.getAbilities().flying
                && !player.isInWaterOrBubble() && !player.isInLava() && player.fallDistance > 0
                && GunEnchantmentHandler.downwardSpeed(player) >= 1.0) {
            increment(data, FALLING_KILLS);
        }
    }

    public static void legDamage(ItemStack gun, ServerPlayer player, float amount) {
        if (gun.isEmpty() || !Float.isFinite(amount) || amount <= 0) return;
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
        if (total >= Challenge.LEG_MASTER.goal) record(gun, player, add);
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
        CompoundTag data = get(gun);
        return data.contains(LAST_FINISH_KILL) ? data.getLong(LAST_FINISH_KILL) : -1;
    }

    // The inventory/equipment sync carries this cue to the shooter and nearby observers.
    private static void recordTarget(CompoundTag data, ItemStack gun, LivingEntity target) {
        if (GunColorStorage.getCamo(gun).startsWith(REACTIVE_PREFIX)) {
            data.putLong(LAST_FINISH_KILL, target.level().getGameTime());
        }
        String stat = specialTarget(target);
        if (stat != null) increment(data, stat);
    }

    private static void playEffect(ItemStack gun, ServerPlayer player, LivingEntity target) {
        CompoundTag data = get(gun);
        if (!data.contains(KILL_EFFECT)) return;
        EntityType<?> type = target instanceof ServerPlayer ? EntityType.PLAYER : target.getType();
        boolean allowed = data.contains(KILL_EFFECT_TARGETS, 10)
                ? data.getCompound(KILL_EFFECT_TARGETS).getBoolean(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString())
                : DEFAULT_EFFECT_TARGETS.contains(type);
        if (!allowed) return;
        KillEffect effect = selectedEffect(gun);
        if (effect != KillEffect.NONE) ServerMessageKillEffect.broadcast(player, target, effect, effectSize(gun) / 100f);
    }

    public static void hit(ItemStack gun, ServerPlayer player, ShotOrigin shot) {
        if (shot.focused()) record(gun, player, data -> recordHit(data, shot));
        else update(gun, data -> increment(data, HITS));
    }

    private static void recordHit(CompoundTag data, ShotOrigin shot) {
        increment(data, HITS);
        if (shot.focused()) increment(data, FOCUSED_HITS);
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
        record(gun, player, data -> {
            if (shot.markHit()) recordHit(data, shot);
            if (shot.lastRound()) increment(data, LAST_ROUND_KILLS);
            if (shot.wasFullHealth(target)) increment(data, ONE_HIT_KILLS);
            increment(data, KILLS);
            recordAirborneKill(data, player);
            recordMaximum(data, BEST_SHOT, killsThisShot);
            recordTarget(data, gun, target);
            if (headshot) increment(data, HEADSHOTS);
            if (throughWall) increment(data, PENETRATIONS);
            if (ricochet) increment(data, RICOCHETS);
            boolean monster = target.getType().getCategory() == MobCategory.MONSTER;
            if (monster) {
                recordRush(data, target.level().getGameTime());
                if (throughWall && headshot) increment(data, WALL_HEADSHOTS);
            }
            if (start != null) {
                double distance = start.distanceTo(target.getBoundingBox().getCenter());
                recordMaximum(data, DISTANCE, distance);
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
