package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.data.InaccuracyParams;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.lang.ref.WeakReference;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 连发扩散累积状态(服务端命中的散布坡道)。
 *
 * <p>双持时主手与副手各有一份状态: 否则同型号两把枪会共用一个 stack, 副手连射会把主手
 * 的扩散惩罚一起抬高(反之亦然)。手维度由开火上下文判定。</p>
 */
public class SpreadState {
    private record Key(UUID playerId, boolean offhand) {
    }

    private static final Map<Key, Map<ResourceLocation, Entry>> STATES = new ConcurrentHashMap<>();

    private static class Entry {
        final WeakReference<LivingEntity> shooter;
        int stacks = 0;
        long lastShotTime = 0;
        InaccuracyParams params = null;

        Entry(LivingEntity shooter) {
            this.shooter = new WeakReference<>(shooter);
        }
    }

    private SpreadState() {
    }

    public static void onShot(LivingEntity shooter, boolean offhand, ResourceLocation gunId, InaccuracyParams params) {
        if (shooter == null || gunId == null || params == null) return;
        Entry entry = STATES.computeIfAbsent(new Key(shooter.getUUID(), offhand), k -> new ConcurrentHashMap<>())
                .computeIfAbsent(gunId, k -> new Entry(shooter));
        synchronized (entry) {
            long now = System.currentTimeMillis();
            decay(entry, now, params);
            entry.stacks = Math.min(entry.stacks + 1, Math.max(0, params.maxStack));
            entry.lastShotTime = now;
            entry.params = params;
        }
    }

    public static float modifyInaccuracy(LivingEntity shooter, boolean offhand, ResourceLocation gunId, InaccuracyParams params, float baseInaccuracy) {
        if (shooter == null || gunId == null) return baseInaccuracy;
        Map<ResourceLocation, Entry> perGun = STATES.get(new Key(shooter.getUUID(), offhand));
        Entry entry = perGun == null ? null : perGun.get(gunId);
        int currentStacks = 0;
        if (entry != null) {
            synchronized (entry) {
                decay(entry, System.currentTimeMillis(), params);
                currentStacks = Math.max(0, entry.stacks - 1);
            }
        }
        return applyPenalty(baseInaccuracy, currentStacks, params);
    }

    public static void recordLatestFire(LivingEntity shooter, boolean offhand, ResourceLocation gunId) {
        Map<ResourceLocation, Entry> perGun = STATES.get(new Key(shooter.getUUID(), offhand));
        Entry entry = perGun == null ? null : perGun.get(gunId);
        if (entry != null) {
            synchronized (entry) {
                entry.lastShotTime = System.currentTimeMillis();
            }
        }
    }

    public static float applyPenalty(float baseInaccuracy, int appliedStacks, InaccuracyParams params) {
        int stacks = Math.max(0, appliedStacks);
        double shotPercent = params != null ? params.shotPercent : Config.SPREAD_RAMP_INCREMENT.get();
        double shotAddend = params != null ? params.shotAddend : Config.SPREAD_RAMP_FLAT_INCREMENT.get();
        float percMultiplier = 1.0f + (float) (stacks * shotPercent);
        float flatAdd = (float) (stacks * shotAddend);
        return baseInaccuracy * percMultiplier + flatAdd;
    }

    private static void decay(Entry entry, long now, InaccuracyParams params) {
        if (entry.stacks <= 0 || params == null) return;
        long delay = Math.max(0L, params.cooldownDelay);
        if (now - entry.lastShotTime < delay) return;
        int stacksToRemove;
        if (params.shotPercent <= 0.0D) {
            stacksToRemove = 1;
        } else {
            stacksToRemove = (int) Math.ceil(Math.max(0.0D, params.cooldownSpeed) / params.shotPercent);
            stacksToRemove = Math.max(1, stacksToRemove);
        }
        entry.stacks = Math.max(0, entry.stacks - stacksToRemove);
        entry.lastShotTime = now;
    }

    public static void clear(UUID playerId) {
        if (playerId != null) {
            STATES.keySet().removeIf(key -> key.playerId().equals(playerId));
        }
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Key, Map<ResourceLocation, Entry>>> players = STATES.entrySet().iterator();
        while (players.hasNext()) {
            Map<ResourceLocation, Entry> perGun = players.next().getValue();
            Iterator<Map.Entry<ResourceLocation, Entry>> guns = perGun.entrySet().iterator();
            while (guns.hasNext()) {
                Entry entry = guns.next().getValue();
                LivingEntity shooter = entry.shooter.get();
                if (shooter == null || !shooter.isAlive()) {
                    guns.remove();
                    continue;
                }
                InaccuracyParams params = entry.params;
                if (params == null) continue;
                synchronized (entry) {
                    decay(entry, now, params);
                }
            }
            if (perGun.isEmpty()) {
                players.remove();
            }
        }
    }
}
