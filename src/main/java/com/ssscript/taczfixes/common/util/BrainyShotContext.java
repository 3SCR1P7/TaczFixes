package com.ssscript.taczfixes.common.util;

public final class BrainyShotContext {
    private static final ThreadLocal<Boolean> RELEASE_SHOT = new ThreadLocal<>();
    private static final int SIGN_BIT = 0x80000000;

    private BrainyShotContext() {
    }

    public static void beginReleaseShot() {
        RELEASE_SHOT.set(Boolean.TRUE);
    }

    public static boolean isReleaseShot() {
        return Boolean.TRUE.equals(RELEASE_SHOT.get());
    }

    public static void clear() {
        RELEASE_SHOT.remove();
    }

    // Preserve charge progress in TACZ's existing packet while marking release-triggered shots.
    public static float markChargeProgress(float chargeProgress) {
        return Float.intBitsToFloat(Float.floatToRawIntBits(chargeProgress) | SIGN_BIT);
    }

    public static boolean isMarkedChargeProgress(float chargeProgress) {
        return Float.isFinite(chargeProgress)
                && (Float.floatToRawIntBits(chargeProgress) & SIGN_BIT) != 0;
    }

    public static float unmarkChargeProgress(float chargeProgress) {
        return Float.intBitsToFloat(Float.floatToRawIntBits(chargeProgress) & ~SIGN_BIT);
    }
}
