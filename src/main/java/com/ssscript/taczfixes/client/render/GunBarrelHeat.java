package com.ssscript.taczfixes.client.render;

import com.ssscript.taczfixes.client.mixin.model.attachment.MixinBedrockAttachmentModelScopeSuppress;
import com.ssscript.taczfixes.client.util.ClientCeaseFireTiming;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.ssscript.taczfixes.common.data.CustomSlotManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.ssscript.taczfixes.common.util.CustomSlotStorage;
import com.ssscript.taczfixes.common.util.DualWieldStackId;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.model.BedrockAttachmentModel;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.particle.ThirdPersonMuzzleParticleManager;
import com.tacz.guns.resource.pojo.data.gun.GunHeatData;
import com.tacz.guns.util.time.GunTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class GunBarrelHeat {
    private static final int DEFAULT_MAX_HEAT = 1000;
    private static final long HEAT_BLEND_MILLISECONDS = 80L;
    private static final long COOLING_BLEND_MILLISECONDS = 50L;
    private static final long NATIVE_HEAT_CACHE_MILLISECONDS = 1000L;
    private static final float GLOW_START = 0.28f;
    private static final float NATIVE_FULL_GLOW_HEAT = 0.95f;
    private static final int MAX_HEAT_LEVEL = 127;
    // UV2.x bits 1–3 and UV2.y bits 0–3 carry heat. UV2.x bit 0 still marks emissive bones.
    public static final int LIGHT_MASK = 0x000F000E;
    private static final Map<ItemStack, Warmth> EXACT_WARMTH = new WeakHashMap<>();
    private static final Map<Object, Warmth> TRACKED_WARMTH = new HashMap<>();
    private static final Map<Object, NativeWarmth> NATIVE_WARMTH = new HashMap<>();
    private static final Deque<Draw> DRAWS = new ArrayDeque<>();
    private static final Draw COLD = new Draw(0, false);
    private static long frameTime;
    private static LivingEntity renderHolder;

    private GunBarrelHeat() {
    }

    public static void onShoot(LivingEntity shooter, ItemStack stack) {
        if (!Config.GUN_BARREL_HEAT.get()) return;
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return;
        ResourceLocation gunId = gun.getGunId(stack);
        GunTaczFixesData.MuzzleHeatConfig config = TaczFixesDataManager.getMuzzleHeat(gunId);
        if (config == null && nativeHeatData(gunId) != null) return;

        ItemStack main = shooter.getMainHandItem();
        ItemStack offhand = shooter.getOffhandItem();
        UUID firedId = DualWieldStackId.get(stack);
        boolean sharedId = firedId != null && sharesId(shooter, firedId);
        if (stack != main && stack != offhand) {
            if (sharedId) return;
            ItemStack held = findHeldStack(stack, firedId, main, offhand);
            if (held != null) stack = held;
            else if (firedId == null) return;
        }
        InteractionHand hand = stack == offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        UUID id = firedId == null ? DualWieldStackId.get(stack) : firedId;
        Object key = heatKey(stack, shooter, gunId, id);
        Warmth warmth = findWarmth(stack, key);
        if (warmth == null) {
            warmth = new Warmth(shooter, hand);
        } else if (warmth.key != null && !key.equals(warmth.key)) {
            TRACKED_WARMTH.remove(warmth.key, warmth);
        }
        long now = GunTime.nowMillis();
        long stopAt = now + ClientCeaseFireTiming.delay(shooter, hand, stack, gun);
        warmth.recordShot(HeatRule.resolve(config), stopAt, now);
        warmth.key = key;
        TRACKED_WARMTH.put(key, warmth);
        EXACT_WARMTH.put(stack, warmth);
    }

    private static ItemStack findHeldStack(ItemStack fired, UUID firedId, ItemStack main, ItemStack offhand) {
        UUID mainId = DualWieldStackId.get(main);
        UUID offhandId = DualWieldStackId.get(offhand);
        if (firedId != null) {
            if (firedId.equals(mainId)) return main;
            if (firedId.equals(offhandId)) return offhand;
        }
        boolean matchesMain = (firedId == null || mainId == null) && DualWieldStackId.matches(main, fired);
        boolean matchesOffhand = (firedId == null || offhandId == null) && DualWieldStackId.matches(offhand, fired);
        if (matchesMain && matchesOffhand) {
            matchesMain = ItemStack.isSameItemSameComponents(main, fired);
            matchesOffhand = ItemStack.isSameItemSameComponents(offhand, fired);
        }
        return matchesMain == matchesOffhand ? null : matchesMain ? main : offhand;
    }

    private static Warmth findWarmth(ItemStack stack, Object key) {
        Warmth warmth = TRACKED_WARMTH.get(key);
        return warmth != null ? warmth : EXACT_WARMTH.get(stack);
    }

    private static boolean sharesId(LivingEntity shooter, UUID id) {
        return id.equals(DualWieldStackId.get(shooter.getMainHandItem()))
                && id.equals(DualWieldStackId.get(shooter.getOffhandItem()));
    }

    public static void beginFrame() {
        DRAWS.clear();
        long now = GunTime.nowMillis();
        frameTime = now;
        NATIVE_WARMTH.values().removeIf(warmth -> now - warmth.lastSeen > NATIVE_HEAT_CACHE_MILLISECONDS);
    }

    public static void tick() {
        if (TRACKED_WARMTH.isEmpty() || Minecraft.getInstance().isPaused() || !GunTime.shouldTick()) return;
        long now = GunTime.nowMillis();
        TRACKED_WARMTH.values().removeIf(warmth -> warmth.tick(now));
    }

    public static void clear() {
        EXACT_WARMTH.clear();
        TRACKED_WARMTH.clear();
        NATIVE_WARMTH.clear();
        DRAWS.clear();
    }

    public static LivingEntity setRenderHolder(LivingEntity holder) {
        LivingEntity previous = renderHolder;
        renderHolder = holder;
        return previous;
    }

    public static boolean beginModel(BedrockModel model, ItemDisplayContext context) {
        Draw draw = COLD;
        if ((PbrRenderer.enabled() || ShaderPackGunEffects.collectingHeat())
                && Config.GUN_BARREL_HEAT.get() && (context.firstPerson()
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.GROUND || context == ItemDisplayContext.FIXED)) {
            if (model instanceof BedrockGunModel gun) {
                draw = resolve(gun.getCurrentGunItem(), null, false, context);
            } else if (model instanceof BedrockAttachmentModel attachment) {
                var accessor = (MixinBedrockAttachmentModelScopeSuppress) attachment;
                draw = resolve(accessor.taczfixes$currentGunItem(), accessor.taczfixes$attachmentItem(), true, context);
            }
        }
        DRAWS.push(draw);
        return draw.level() != 0;
    }

    public static void endModel() {
        DRAWS.pop();
    }

    public static int packedLight(BedrockPart part, int light) {
        Draw draw = DRAWS.peek();
        if (draw == null || draw.level() == 0) return light;
        if (draw.attachment()) return encodeHeat(light, draw.level());
        for (BedrockPart node = part; node != null; node = node.getParent()) {
            if ("muzzle_default".equals(node.name)) return encodeHeat(light, draw.level());
        }
        return light;
    }

    private static int encodeHeat(int light, int level) {
        return (light & ~LIGHT_MASK) | ((level & 7) << 1) | ((level >> 3) << 16);
    }

    private static Draw resolve(ItemStack stack, ItemStack attachmentStack, boolean attachmentModel,
                                ItemDisplayContext context) {
        if (stack == null || stack.isEmpty()) return COLD;
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return COLD;
        ResourceLocation renderedMuzzle = null;
        if (attachmentModel) {
            if (attachmentStack == null || attachmentStack.isEmpty()) return COLD;
            renderedMuzzle = muzzleAttachmentId(attachmentStack);
            if (renderedMuzzle == null) return COLD;
        }
        ResourceLocation gunId = gun.getGunId(stack);
        Object key = heatKey(stack, findRenderHolder(context), gunId, DualWieldStackId.get(stack));
        GunTaczFixesData.MuzzleHeatConfig config = TaczFixesDataManager.getMuzzleHeat(gunId);
        GunHeatData nativeData = config == null ? nativeHeatData(gunId) : null;
        int level;
        if (nativeData != null) {
            float ratio = gun.getHeatAmount(stack) / nativeData.getHeatMax();
            if (!Float.isFinite(ratio) || nativeData.getHeatMax() <= 0.0f) return COLD;
            float target = Mth.clamp(ratio, 0.0f, 1.0f);
            NativeWarmth warmth = NATIVE_WARMTH.computeIfAbsent(key,
                    ignored -> new NativeWarmth(target, frameTime));
            float heat = warmth.update(target, frameTime);
            level = Math.round(glow(heat, NATIVE_FULL_GLOW_HEAT) * MAX_HEAT_LEVEL);
        } else {
            Warmth warmth = findWarmth(stack, key);
            if (warmth == null) return COLD;
            level = (int) (glow(warmth.displayedAt(frameTime), 1.0f) * MAX_HEAT_LEVEL);
        }
        if (level == 0) return COLD;

        ResourceLocation muzzle = AttachmentTaczFixesManager.muzzleId(stack, gun);
        if (muzzle == null) {
            for (String slot : CustomSlotManager.getEntries(stack).keySet()) {
                muzzle = muzzleAttachmentId(CustomSlotStorage.get(stack, slot));
                if (muzzle != null) break;
            }
        }
        if (attachmentModel) {
            if (!renderedMuzzle.equals(muzzle)) return COLD;
        } else if (muzzle != null) {
            return COLD;
        }
        return new Draw(level, attachmentModel);
    }

    private static GunHeatData nativeHeatData(ResourceLocation gunId) {
        return TimelessAPI.getClientGunIndex(gunId).map(index -> index.getGunData().getHeatData()).orElse(null);
    }

    public static LivingEntity findRenderHolder(ItemDisplayContext context) {
        if (context.firstPerson()) {
            return Minecraft.getInstance().player;
        }
        if (context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            return renderHolder != null ? renderHolder : ThirdPersonMuzzleParticleManager.currentEntity;
        }
        return null;
    }

    private static Object heatKey(ItemStack stack, LivingEntity holder, ResourceLocation gunId, UUID id) {
        if (id != null) return holder == null || !sharesId(holder, id) ? id : stack;
        // Server inventory updates can replace an untagged held stack between shots.
        if (holder != null && holder.getMainHandItem() == stack) {
            int slot = holder instanceof Player player ? player.getInventory().selected : -1;
            return new HeldGun(holder.getId(), slot, gunId);
        }
        if (holder != null && holder.getOffhandItem() == stack) {
            return new HeldGun(holder.getId(), -2, gunId);
        }
        return stack;
    }

    private static ResourceLocation muzzleAttachmentId(ItemStack stack) {
        IAttachment attachment = IAttachment.getIAttachmentOrNull(stack);
        return attachment != null && attachment.getType(stack) == AttachmentType.MUZZLE
                ? attachment.getAttachmentId(stack) : null;
    }

    private record Draw(int level, boolean attachment) {
    }

    private static float glow(float heat, float fullHeat) {
        return Mth.clamp((heat - GLOW_START) / (fullHeat - GLOW_START), 0.0f, 1.0f);
    }

    private static float blendHeat(float from, float to, long elapsed, long duration) {
        if (elapsed >= duration) return to;
        return Mth.lerp(Math.max(0L, elapsed) / (float) duration, from, to);
    }

    private record HeatRule(int max, int perShot, int decrease) {
        static HeatRule resolve(GunTaczFixesData.MuzzleHeatConfig config) {
            int max = config != null && config.max != null ? Math.max(1, config.max) : DEFAULT_MAX_HEAT;
            int perShot = config != null && config.per_shot != null
                    ? Math.max(0, config.per_shot) : Config.GUN_BARREL_HEAT_PER_SHOT.get();
            int decrease = config != null && config.decrease != null
                    ? Math.max(0, config.decrease) : Config.GUN_BARREL_HEAT_DECAY_PER_TICK.get();
            return new HeatRule(max, perShot, decrease);
        }
    }

    private static final class Warmth {
        private final WeakReference<LivingEntity> shooter;
        private final InteractionHand hand;
        private Object key;
        private HeatRule rule;
        private int amount;
        private long stopAt;
        private float from;
        private float target;
        private long changedAt;
        private long blendDuration = HEAT_BLEND_MILLISECONDS;

        private Warmth(LivingEntity shooter, InteractionHand hand) {
            this.shooter = new WeakReference<>(shooter);
            this.hand = hand;
        }

        private void recordShot(HeatRule rule, long stopAt, long now) {
            this.rule = rule;
            this.stopAt = stopAt;
            setAmount((int) Math.min(rule.max(), (long) amount + rule.perShot()), now, HEAT_BLEND_MILLISECONDS);
        }

        private boolean tick(long now) {
            if (amount > 0 && now > stopAt && !hasPendingShot(now)) {
                setAmount(Math.max(0, amount - rule.decrease()), now, COOLING_BLEND_MILLISECONDS);
            }
            if (amount > 0 || displayedAt(now) > 0.0f) return false;
            key = null;
            return true;
        }

        private void setAmount(int amount, long now, long duration) {
            this.amount = amount;
            float target = amount / (float) rule.max();
            if (target != this.target) {
                this.from = displayedAt(now);
                this.target = target;
                this.changedAt = now;
                this.blendDuration = duration;
            }
        }

        private float displayedAt(long now) {
            return blendHeat(from, target, now - changedAt, blendDuration);
        }

        private boolean hasPendingShot(long now) {
            return shooter.get() instanceof LocalPlayer player && player.isAlive()
                    && hasPendingShot(player, hand, now);
        }

        private boolean hasPendingShot(LocalPlayer player, InteractionHand hand, long now) {
            ItemStack held = player.getItemInHand(hand);
            IGun gun = IGun.getIGunOrNull(held);
            return gun != null && ClientCeaseFireTiming.hasPendingShot(player, hand, now, stopAt)
                    && findWarmth(held, heatKey(held, player, gun.getGunId(held), DualWieldStackId.get(held))) == this;
        }
    }

    private record HeldGun(int entityId, int slot, ResourceLocation gunId) {
    }

    private static final class NativeWarmth {
        private float from;
        private float target;
        private long changedAt;
        private long lastSeen;

        private NativeWarmth(float target, long now) {
            this.from = this.target = target;
            this.changedAt = this.lastSeen = now;
        }

        private float update(float target, long now) {
            float displayed = blendHeat(this.from, this.target, now - this.changedAt, HEAT_BLEND_MILLISECONDS);
            if (target != this.target) {
                this.from = displayed;
                this.target = target;
                this.changedAt = now;
            }
            this.lastSeen = now;
            return displayed;
        }
    }
}
