package com.ssscript.taczfixes.client.util.camo;

import com.ssscript.taczfixes.client.render.IceAgeEffects;
import com.ssscript.taczfixes.client.render.LegendMotion;
import com.ssscript.taczfixes.client.util.dual.OffhandDisplayManager;
import com.ssscript.taczfixes.common.util.DualWieldStackId;
import com.ssscript.taczfixes.common.util.FinishPulse;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.GunArchive.Challenge;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Keep shader indices stable when reordering the challenges that unlock these finishes. */
public enum ReactiveFinish {
    STARS(Challenge.STARGAZER, 0x070F36, 0.57f),
    FRACTURE(Challenge.RIFT_SHOT, 0x041F50, 0.51f),
    NEON(Challenge.ENCORE, 0x260C46, 0.57f),
    FROSTFIRE(Challenge.POLAR_OPPOSITES, 0x37243C, 0.49f),
    CONQUEROR(Challenge.TWILIGHT_OF_KINGS, 0xEDE5CC, 0.64f),
    SAKURA_MOON(Challenge.LEGEND, 0x421530, 0.56f),
    MIDNIGHT_CLOCK(Challenge.BEAT_THE_FUSE, 0x182040, 0.55f),
    STORM_BREAKER(Challenge.BANK_ARTIST, 0x10264A, 0.61f),
    CHAOS_GATE(Challenge.VOID_WALK, 0x200D42, 0.68f),
    MOLTEN_CORE(Challenge.LAST_STAND, 0x271C24, 0.66f),
    ORBITAL_VERDICT(GunArchive.ORBITAL_VERDICT, 0xC9D6DF, 0.76f),
    CHERRY_SODA(GunArchive.CHERRY_SODA, 0xF487DB, 0.65f),
    STARRY_NIGHT(GunArchive.STARRY_NIGHT, 0x214894, 0.78f),
    ICE_AGE(GunArchive.ICE_AGE, 0x82BAD5, 0.56f),
    BLACK_OBSIDIAN_STARS(GunArchive.BLACK_OBSIDIAN_STARS, 0x15131D, 0.88f,
            "gui.taczfixes.finish.black_obsidian_stars"),
    DAWN_FLEET(GunArchive.DAWN_FLEET, 0x182C53, 0.72f);

    private static final ReactiveFinish[] ALL = values();
    private static final Map<LivingEntity, EnumMap<InteractionHand, Action>> ACTIONS = new WeakHashMap<>();
    private final ResourceLocation id;
    private final String nameKey;
    private final int base;
    private final float emission;
    private final boolean legendary;

    ReactiveFinish(Challenge challenge, int base, float emission) {
        this(challenge.camoId(), base, emission);
    }

    ReactiveFinish(String camoId, int base, float emission) {
        this(camoId, base, emission, "gui.taczfixes.finish."
                + camoId.substring(GunArchive.REACTIVE_PREFIX.length()));
    }

    ReactiveFinish(String camoId, int base, float emission, String nameKey) {
        this.id = ResourceLocation.tryParse(camoId);
        this.nameKey = nameKey;
        this.base = base;
        this.emission = emission;
        this.legendary = GunArchive.isCreativeFinish(camoId);
    }

    public boolean hasModel() {
        return this == BLACK_OBSIDIAN_STARS || this == DAWN_FLEET;
    }

    public boolean legendary() {
        return legendary;
    }

    static void appendTo(List<CamoDefinition> definitions, String source) {
        for (ReactiveFinish finish : ALL) {
            int rgb = finish.base;
            float[][] params = {{(rgb >> 16) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, 1},
                    {finish.ordinal(), 0, 0, 0}};
            definitions.add(new CamoDefinition(finish.id, finish.nameKey, null,
                    source, finish.legendary() ? 0.98f : 0.88f, finish.emission, params, DynamicCamo.Projection.REWARD,
                    finish.legendary() ? DynamicCamo.Rarity.LEGEND : DynamicCamo.Rarity.EPIC, -1, -1));
        }
    }

    public static ReactiveFinish find(ResourceLocation id) {
        for (ReactiveFinish finish : ALL) if (finish.id.equals(id)) return finish;
        return null;
    }

    private static final class Action {
        final ResourceLocation gun;
        final UUID stackId;
        final int slot;
        long fire = -1, reload = -1, inspect = -1;
        float charge;
        IceAgeEffects ice;
        LegendMotion model;
        int shotNumber;

        Action(ResourceLocation gun, UUID stackId, int slot) {
            this.gun = gun;
            this.stackId = stackId;
            this.slot = slot;
        }

        boolean matches(LivingEntity holder, InteractionHand hand, ItemStack stack) {
            IGun item = IGun.getIGunOrNull(stack);
            return item != null && gun.equals(item.getGunId(stack)) && slot == slotOf(holder, hand)
                    && (stackId == null || stackId.equals(DualWieldStackId.get(stack)));
        }
    }

    private static int slotOf(LivingEntity holder, InteractionHand hand) {
        if (hand == InteractionHand.OFF_HAND) return -1;
        return holder == Minecraft.getInstance().player ? Minecraft.getInstance().player.getInventory().selected : 0;
    }

    public static void input(AnimationStateMachine<?> machine, ItemStack stack, String input) {
        var client = Minecraft.getInstance();
        if (!client.isSameThread()) {
            client.execute(() -> input(machine, stack, input));
            return;
        }
        var player = client.player;
        if (player == null || stack == null || stack.isEmpty()) return;
        // The state context can hold a copy, including when both guns have the same gun ID.
        var offhand = OffhandDisplayManager.getActiveFor(player.getOffhandItem());
        InteractionHand hand = offhand != null && offhand.getAnimationStateMachine() == machine
                ? InteractionHand.OFF_HAND : heldHand(player, stack);
        ItemStack held = player.getItemInHand(hand);
        if (held != stack && !DualWieldStackId.matches(held, stack)) return;
        if ("draw".equals(input)) {
            var entry = DynamicCamo.appliedOn(held);
            ReactiveFinish finish = entry == null ? null : find(entry.id());
            if (finish != null && finish.hasModel()) {
                Action action = track(player, hand, held);
                if (action != null) {
                    action.model = new LegendMotion(player.level().getGameTime());
                    action.reload = action.inspect = -1;
                }
            } else if (finish == ICE_AGE) {
                Action action = track(player, hand, held);
                if (action != null) action.ice = new IceAgeEffects(player.level().getGameTime());
            }
            return;
        }
        action(player, hand, held, "reload".equals(input), "inspect".equals(input), false);
    }

    private static InteractionHand heldHand(LivingEntity holder, ItemStack stack) {
        if (stack == holder.getMainHandItem()) return InteractionHand.MAIN_HAND;
        if (stack == holder.getOffhandItem()) return InteractionHand.OFF_HAND;
        if (DualWieldStackId.matches(holder.getOffhandItem(), stack)
                && !DualWieldStackId.matches(holder.getMainHandItem(), stack)) return InteractionHand.OFF_HAND;
        return InteractionHand.MAIN_HAND;
    }

    private static Action track(LivingEntity holder, InteractionHand hand, ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return null;
        var hands = ACTIONS.computeIfAbsent(holder, ignored -> new EnumMap<>(InteractionHand.class));
        Action action = hands.get(hand);
        if (action == null || !action.matches(holder, hand, stack)) {
            action = new Action(gun.getGunId(stack), DualWieldStackId.get(stack), slotOf(holder, hand));
            hands.put(hand, action);
        }
        return action;
    }

    // This hook also sees predicted offhand shots and remote shots, independently of muzzle FX settings.
    public static void onShoot(LivingEntity holder, ItemStack stack) {
        var client = Minecraft.getInstance();
        if (!client.isSameThread()) {
            client.execute(() -> onShoot(holder, stack));
            return;
        }
        InteractionHand hand = heldHand(holder, stack);
        ItemStack held = holder.getItemInHand(hand);
        if (held != stack && !DualWieldStackId.matches(held, stack)) return;
        DynamicCamo.Entry entry = DynamicCamo.appliedOn(held);
        if (entry == null) return;
        ReactiveFinish finish = find(entry.id());
        if (!entry.usesEvents() && (finish == null || !finish.legendary())) return;
        Action action = track(holder, hand, held);
        if (action == null) return;
        long now = holder.level().getGameTime();
        if (finish != null && finish.legendary()) {
            if (finish.hasModel()) action.shotNumber++;
            action.charge = Math.min(1, action.charge * retainedCharge(action.fire, now) + 0.14f);
        }
        action.fire = now;
    }

    public static void action(LivingEntity holder, InteractionHand hand, ItemStack stack,
                              boolean reload, boolean inspect, boolean remote) {
        if (!reload && !inspect) {
            var hands = ACTIONS.get(holder);
            Action action = hands == null ? null : hands.get(hand);
            if (action != null) action.reload = action.inspect = -1;
            return;
        }
        DynamicCamo.Entry entry = DynamicCamo.appliedOn(stack);
        if (entry == null || !entry.usesEvents() && find(entry.id()) == null) return;
        Action action = track(holder, hand, stack);
        if (action == null) return;
        long now = holder.level().getGameTime();
        if (remote && (inspect ? action.inspect : action.reload) >= 0) return;
        action.reload = reload ? now : -1;
        action.inspect = inspect ? now : -1;
    }

    private static float retainedCharge(long shot, double tick) {
        if (shot < 0 || tick < shot - 5) return 0;
        return 1 - smooth((float) (tick - shot - 4) / 24);
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // Reuse the same sample across both hands, attachments and deferred shader-pack draws.
    // The value never holds a reference back to its weak key.
    private static final Map<LivingEntity, Exposure> EXPOSURES = new WeakHashMap<>();

    private static final class Exposure {
        private long tick = -1;
        private float previous, current;

        void sample(LivingEntity holder) {
            long now = holder.level().getGameTime();
            if (now == tick) return;
            // Use the client's live light-map sky factor, including night and weather.
            var level = Minecraft.getInstance().level;
            if (level == null) return;
            BlockPos pos = BlockPos.containing(holder.getEyePosition());
            float sky = level.getBrightness(LightLayer.SKY, pos) * level.getSkyDarken(1f);
            float light = Math.max(sky, level.getBrightness(LightLayer.BLOCK, pos));
            float target = Mth.clamp((light - 5) / 7f, 0, 1);
            long elapsed = now - tick;
            if (tick < 0 || elapsed < 0 || elapsed > 20) {
                previous = current = target;
            } else {
                previous = current;
                current = Mth.lerp(1 - (float) Math.exp(-elapsed / 3.5), current, target);
                if (Math.abs(current - target) < 0.001f) current = target;
            }
            tick = now;
        }

        float at(double frame) {
            return Mth.lerp(Mth.clamp((float) (frame - tick), 0, 1), previous, current);
        }
    }

    // Interpolate at draw time, including replays.
    public record Motion(ReactiveFinish finish, long kill, long reload, long inspect, FinishPulse pulse,
                         long fire, int streak, float charge, Exposure exposure, IceAgeEffects ice,
                         LegendMotion model, int shotNumber) {
        public float daylight(double tick) { return exposure == null ? 1 : exposure.at(tick); }
        public float killPhase(double tick) { return phase(tick, kill, 32); }
        public float reloadPhase(double tick) { return phase(tick, reload, 42); }
        public float inspectPhase(double tick) { return phase(tick, inspect, 70); }

        public float streakAt(double tick) {
            return kill >= 0 && kill <= tick + 5 && tick - kill <= GunArchive.FINISH_STREAK_TICKS ? streak : 0;
        }

        public float chargeAt(double tick) { return charge * retainedCharge(fire, tick); }

        // The same 1 / 3 / 5 milestones drive both the projected paint and the floating parts.
        public float evolution(double tick) {
            if (kill < 0 || streak <= 0 || kill > tick + 5) return 0;
            float age = (float) (tick - kill);
            float level = Math.min(5, streak - 1 + smooth(age / 7));
            return level * (1 - smooth((age - GunArchive.FINISH_STREAK_TICKS) / 36));
        }

        public float killSignal(double tick) { return signal(tick, kill, 32); }
        public float fireSignal(double tick) { return signal(tick, fire, 6); }
        public float reloadSignal(double tick) { return signal(tick, reload, 42); }
        public float inspectSignal(double tick) { return signal(tick, inspect, 70); }

        private static float signal(double tick, long start, int duration) {
            if (start < 0 || start > tick + 5) return 0;
            return Mth.clamp(1f - (float) (tick - start) / duration, 0f, 1f);
        }

        private static float phase(double tick, long start, int duration) {
            if (start < 0 || start > tick + 5) return 0;
            return Mth.clamp((float) (tick - start) / duration, 0f, 1f);
        }
    }

    public static Motion motion(ReactiveFinish finish, ItemStack stack, LivingEntity holder) {
        var archive = GunArchive.get(stack);
        long kill = GunArchive.lastFinishKill(archive);
        FinishPulse pulse = FinishPulse.NONE;
        if (finish == CHAOS_GATE) pulse = FinishPulse.gravity(archive);
        if (finish == MOLTEN_CORE) pulse = FinishPulse.lava(archive);
        if (holder == null) {
            var player = Minecraft.getInstance().player;
            if (player != null && (player.getMainHandItem() == stack || player.getOffhandItem() == stack)) holder = player;
        }
        var hands = ACTIONS.get(holder);
        InteractionHand hand = hands == null ? null : heldHand(holder, stack);
        Action action = hands == null ? null : hands.get(hand);
        if (action != null && !action.matches(holder, hand, stack)) action = null;
        IceAgeEffects ice = null;
        if (finish == ICE_AGE && holder != null) {
            // Third-person models may never receive a local draw input.
            if (action == null) action = track(holder, heldHand(holder, stack), stack);
            if (action != null) {
                if (action.ice == null) action.ice = new IceAgeEffects(holder.level().getGameTime());
                ice = action.ice;
            }
        }
        if (finish != null && finish.hasModel() && holder != null) {
            if (action == null) action = track(holder, heldHand(holder, stack), stack);
            if (action != null && action.model == null) {
                action.model = new LegendMotion(holder.level().getGameTime());
            }
        }
        Exposure exposure = null;
        if (finish == STARRY_NIGHT || finish == ICE_AGE) {
            LivingEntity viewer = holder != null ? holder : Minecraft.getInstance().player;
            if (viewer != null) {
                exposure = EXPOSURES.computeIfAbsent(viewer, ignored -> new Exposure());
                exposure.sample(viewer);
            }
        }
        return new Motion(finish, kill, action == null ? -1 : action.reload, action == null ? -1 : action.inspect,
                pulse, action == null ? -1 : action.fire, GunArchive.finishStreak(archive),
                action == null ? 0 : action.charge, exposure, ice,
                action == null ? null : action.model, action == null ? 0 : action.shotNumber);
    }
}
