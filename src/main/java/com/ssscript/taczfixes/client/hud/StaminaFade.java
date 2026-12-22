package com.ssscript.taczfixes.client.hud;

import com.ssscript.taczfixes.common.config.AimingStaminaBarMode;

final class StaminaFade {
    private static final long SMART_HIDE_DELAY_MS = 500L;
    private static final float FADE_PER_SECOND = 2f;
    private float alpha = 1f;
    private long fullSinceMs = -1L;

    float update(AimingStaminaBarMode mode, float stamina, float max, long now, float delta) {
        if (mode == AimingStaminaBarMode.ALWAYS) {
            alpha = 1f;
            return alpha;
        }
        boolean full = stamina >= max - 0.001f;
        if (full) {
            if (fullSinceMs < 0L) fullSinceMs = now;
        } else {
            fullSinceMs = -1L;
        }
        float target = full && now - fullSinceMs >= SMART_HIDE_DELAY_MS ? 0f : 1f;
        if (alpha < target) {
            alpha = Math.min(target, alpha + FADE_PER_SECOND * delta);
        } else if (alpha > target) {
            alpha = Math.max(target, alpha - FADE_PER_SECOND * delta);
        }
        return alpha;
    }
}
