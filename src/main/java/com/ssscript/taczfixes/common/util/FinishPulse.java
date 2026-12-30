package com.ssscript.taczfixes.common.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/** An event snapshot carried by the gun. Rendering never writes to the stack. */
public record FinishPulse(long tick, float start, float peak, int hold, int fade, float offset) {
    private static final String GRAVITY = "Accretion";
    private static final String LAVA = "Lava";
    private static final int RISE = 4;
    public static final FinishPulse NONE = new FinishPulse(-1, 0, 0, 0, 1, 0);

    public static FinishPulse gravity(CompoundTag archive) {
        return read(archive, GRAVITY, 60);
    }

    public static FinishPulse lava(CompoundTag archive) {
        return read(archive, LAVA, 32);
    }

    private static FinishPulse read(CompoundTag archive, String key, int fade) {
        if (!archive.contains(key, 10)) return NONE;
        CompoundTag data = archive.getCompound(key);
        return new FinishPulse(data.getLong("Tick"), data.getFloat("Start"), data.getFloat("Peak"),
                data.getInt("Hold"), fade, data.getFloat("Offset"));
    }

    static void accrete(CompoundTag archive, long now) {
        gravity(archive).advance(archive, GRAVITY, now, GunArchive.FINISH_STREAK_TICKS, 0.2f);
    }

    static void ignite(CompoundTag archive, long now) {
        lava(archive).advance(archive, LAVA, now, 12, 1);
    }

    static void fire(CompoundTag archive, long now, int delay) {
        FinishPulse previous = lava(archive);
        long gap = now - previous.tick;
        // Count sustained firing time, including slow guns, without counting multiple shots in one tick twice.
        float gain = previous.tick >= 0 && gap > 0 && gap <= previous.hold ? Math.min(gap, 6) / 32f : 0;
        previous.advance(archive, LAVA, now, Math.max(RISE, delay), gain);
    }

    private void advance(CompoundTag archive, String key, long now, int duration, float gain) {
        float current = strength(now);
        // Carry the target through overlapping attacks, even when several kills land on the same tick.
        float target = now >= tick && now - tick <= hold ? peak : current;
        CompoundTag data = new CompoundTag();
        data.putLong("Tick", now);
        data.putFloat("Start", current);
        data.putFloat("Peak", Math.min(1, target + gain));
        data.putInt("Hold", duration);
        if (LAVA.equals(key)) data.putFloat("Offset", flowOffset(now));
        archive.put(key, data);
    }

    public float strength(double now) {
        if (tick < 0 || now < tick - 5) return 0;
        float age = (float) Math.max(0, now - tick);
        float rise = Math.min(1, age / RISE);
        float decay = Mth.clamp((age - hold) / fade, 0f, 1f);
        return Mth.lerp(rise, start, peak) * (1 - decay * decay * (3 - 2 * decay));
    }

    // Integral of strength in ticks. Accelerating the flow must not reset its phase between shots.
    public float flowOffset(double now) {
        if (tick < 0 || now < tick - 5) return 0;
        float age = (float) Math.max(0, now - tick);
        float rise = Math.min(age, RISE);
        float area = rise * (start + (peak - start) * 0.5f * rise / RISE);
        area += peak * Math.max(0, Math.min(age, hold) - RISE);
        float t = Mth.clamp((age - hold) / fade, 0f, 1f);
        area += peak * fade * t * (1 - t * t * (1 - 0.5f * t));
        return (offset + area * 2.5f) % 200;
    }
}
