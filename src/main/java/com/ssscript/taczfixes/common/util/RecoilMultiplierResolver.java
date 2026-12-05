package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.data.GunTaczFixesData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RecoilMultiplierResolver {
    /**
     * 倍率通道所属的手。
     *
     * <p>主手与副手必须分开计数: 双持两把枪可能共用同一份枪械/配件 data 里的
     * {@code recoil_multiplier} 配置对象, 若共用一个通道, 每次 {@link #advance} 的
     * {@code retainAll} 都会把另一只手的计数清掉, 连发倍率就永远停在第一发。</p>
     */
    public enum Scope {
        MAIN_HAND,
        OFF_HAND
    }

    private static final Map<ChannelKey, Channel> CHANNELS = new HashMap<>();

    private static class Channel {
        int shotCount;
        long lastShotTime;
    }

    private record ChannelKey(Scope scope, GunTaczFixesData.RecoilConfig config) {
    }

    private RecoilMultiplierResolver() {
    }

    public static boolean isActive(GunTaczFixesData.RecoilConfig config) {
        return config != null
                && ((config.modifiers != null && !config.modifiers.isEmpty())
                || config.pitch_multiplier != null || config.yaw_multiplier != null);
    }

    public static float[] advance(List<GunTaczFixesData.RecoilConfig> configs, long now, long defaultWindow) {
        return advance(Scope.MAIN_HAND, configs, now, defaultWindow);
    }

    /**
     * 线程安全: 双持毫秒补射会在调度线程调用 {@link #peek}(主手击退), 而 {@code advance}
     * 在主线程(客户端 GunFireEvent / 副手开火)执行, 两者会并发访问通道表。
     */
    public static synchronized float[] advance(Scope scope, List<GunTaczFixesData.RecoilConfig> configs, long now, long defaultWindow) {
        if (configs == null || configs.isEmpty()) {
            CHANNELS.keySet().removeIf(key -> key.scope() == scope);
            return new float[]{1.0f, 1.0f};
        }
        CHANNELS.keySet().removeIf(key -> key.scope() == scope && !configs.contains(key.config()));
        float pitch = 1.0f;
        float yaw = 1.0f;
        for (GunTaczFixesData.RecoilConfig config : configs) {
            if (!isActive(config)) continue;
            Channel channel = CHANNELS.computeIfAbsent(new ChannelKey(scope, config), k -> new Channel());
            long window = config.window != null ? config.window : defaultWindow;
            long elapsed = now - channel.lastShotTime;
            channel.shotCount = (elapsed < 0 || elapsed >= window) ? 1 : channel.shotCount + 1;
            channel.lastShotTime = now;
            float[] multipliers = resolveMultipliers(config, channel.shotCount);
            pitch *= multipliers[0];
            yaw *= multipliers[1];
        }
        return new float[]{pitch, yaw};
    }

    public static float[] peek(List<GunTaczFixesData.RecoilConfig> configs, long now, long defaultWindow) {
        return peek(Scope.MAIN_HAND, configs, now, defaultWindow);
    }

    public static synchronized float[] peek(Scope scope, List<GunTaczFixesData.RecoilConfig> configs, long now, long defaultWindow) {
        if (configs == null || configs.isEmpty()) {
            return new float[]{1.0f, 1.0f};
        }
        float pitch = 1.0f;
        float yaw = 1.0f;
        for (GunTaczFixesData.RecoilConfig config : configs) {
            if (!isActive(config)) continue;
            Channel channel = CHANNELS.get(new ChannelKey(scope, config));
            long window = config.window != null ? config.window : defaultWindow;
            long elapsed = now - (channel == null ? 0 : channel.lastShotTime);
            int count = (channel == null || elapsed < 0 || elapsed >= window) ? 1 : channel.shotCount + 1;
            float[] multipliers = resolveMultipliers(config, count);
            pitch *= multipliers[0];
            yaw *= multipliers[1];
        }
        return new float[]{pitch, yaw};
    }

    private static float[] resolveMultipliers(GunTaczFixesData.RecoilConfig config, int count) {
        Double pitch = null;
        Double yaw = null;
        if (config.modifiers != null && !config.modifiers.isEmpty()) {
            for (GunTaczFixesData.RecoilModifierConfig mod : config.modifiers) {
                if (mod != null && shotInRange(mod, count)) {
                    // 新格式: 后面的条目覆盖前面的条目, 便于用步长条目覆盖区间条目。
                    if (mod.pitch_multiplier != null) pitch = mod.pitch_multiplier;
                    if (mod.yaw_multiplier != null) yaw = mod.yaw_multiplier;
                }
            }
        } else if (count == 1) {
            pitch = config.pitch_multiplier;
            yaw = config.yaw_multiplier;
        }
        return new float[]{
                pitch != null ? pitch.floatValue() : 1.0f,
                yaw != null ? yaw.floatValue() : 1.0f
        };
    }

    private static boolean shotInRange(GunTaczFixesData.RecoilModifierConfig mod, int count) {
        if (mod.count != null) {
            return mod.count == count;
        }
        if (mod.count_start != null) {
            if (count < mod.count_start) return false;
            if (mod.count_end != null && count > mod.count_end) return false;
            int step = mod.count_step != null ? mod.count_step : 1;
            return step <= 1 || (count - mod.count_start) % step == 0;
        }
        return false;
    }
}
