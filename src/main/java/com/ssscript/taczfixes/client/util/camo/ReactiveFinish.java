package com.ssscript.taczfixes.client.util.camo;

import com.ssscript.taczfixes.client.util.dual.OffhandDisplayManager;
import com.ssscript.taczfixes.common.util.DualWieldStackId;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.GunArchive.Challenge;
import com.ssscript.taczfixes.common.util.GunColorStorage;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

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
    CONQUEROR(Challenge.TWILIGHT_OF_KINGS, 0xEDE5CC, 0.64f);

    private static final ReactiveFinish[] ALL = values();
    private static final Map<LivingEntity, EnumMap<InteractionHand, Action>> ACTIONS = new WeakHashMap<>();
    private final ResourceLocation id;
    private final String nameKey;
    private final int base;
    private final float emission;

    ReactiveFinish(Challenge challenge, int base, float emission) {
        this.id = ResourceLocation.tryParse(challenge.camoId());
        this.nameKey = challenge.rewardKey();
        this.base = base;
        this.emission = emission;
    }

    static void appendTo(List<CamoDefinition> definitions, String source) {
        for (ReactiveFinish finish : ALL) {
            int rgb = finish.base;
            float[][] params = {{(rgb >> 16) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, 1},
                    {finish.ordinal(), 0, 0, 0}};
            definitions.add(new CamoDefinition(finish.id, finish.nameKey, null,
                    source, 0.88f, finish.emission, params));
        }
    }

    public static ReactiveFinish find(ResourceLocation id) {
        for (ReactiveFinish finish : ALL) if (finish.id.equals(id)) return finish;
        return null;
    }

    private record Action(ResourceLocation gun, UUID stackId, int slot, boolean inspect, long tick) {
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
        action(player, hand, held, "reload".equals(input), "inspect".equals(input), false);
    }

    private static InteractionHand heldHand(LivingEntity holder, ItemStack stack) {
        if (stack == holder.getMainHandItem()) return InteractionHand.MAIN_HAND;
        if (stack == holder.getOffhandItem()) return InteractionHand.OFF_HAND;
        if (DualWieldStackId.matches(holder.getOffhandItem(), stack)
                && !DualWieldStackId.matches(holder.getMainHandItem(), stack)) return InteractionHand.OFF_HAND;
        return InteractionHand.MAIN_HAND;
    }

    public static void action(LivingEntity holder, InteractionHand hand, ItemStack stack,
                              boolean reload, boolean inspect, boolean remote) {
        var hands = ACTIONS.get(holder);
        if (!reload && !inspect) {
            if (hands != null) hands.remove(hand);
            return;
        }
        if (!GunColorStorage.getCamo(stack).startsWith(GunArchive.REACTIVE_PREFIX)) return;
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return;
        if (hands == null) {
            hands = new EnumMap<>(InteractionHand.class);
            ACTIONS.put(holder, hands);
        }
        Action previous = hands.get(hand);
        long now = holder.level().getGameTime();
        if (previous != null && previous.inspect == inspect && previous.matches(holder, hand, stack)
                && (remote || previous.tick == now)) return;
        hands.put(hand, new Action(gun.getGunId(stack), DualWieldStackId.get(stack), slotOf(holder, hand), inspect, now));
    }

    // Only transition timestamps enter the RenderType cache. Interpolate at draw time, including replays.
    public record Motion(ReactiveFinish finish, long kill, long reload, long inspect) {
        public float killPhase(double tick) { return phase(tick, kill, 32); }
        public float reloadPhase(double tick) { return phase(tick, reload, 42); }
        public float inspectPhase(double tick) { return phase(tick, inspect, 70); }

        private static float phase(double tick, long start, int duration) {
            if (start < 0 || start > tick + 5) return 0;
            return Mth.clamp((float) (tick - start) / duration, 0f, 1f);
        }
    }

    public Motion motion(ItemStack stack, LivingEntity holder) {
        long kill = GunArchive.lastFinishKill(stack);
        if (holder == null) {
            var player = Minecraft.getInstance().player;
            if (player != null && (player.getMainHandItem() == stack || player.getOffhandItem() == stack)) holder = player;
        }
        var hands = ACTIONS.get(holder);
        if (hands != null) {
            InteractionHand hand = heldHand(holder, stack);
            Action action = hands.get(hand);
            if (action != null && action.matches(holder, hand, stack)) {
                return new Motion(this, kill, action.inspect ? -1 : action.tick, action.inspect ? action.tick : -1);
            }
        }
        return new Motion(this, kill, -1, -1);
    }
}
