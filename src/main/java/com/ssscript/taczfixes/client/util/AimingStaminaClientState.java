package com.ssscript.taczfixes.client.util;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import net.minecraft.world.item.ItemStack;

/** 客户端缓存的当前上肢耐力(-1 表示尚未同步)。 */
public final class AimingStaminaClientState {

    private static float stamina = -1f;
    private static float max = -1f;

    private AimingStaminaClientState() {
    }

    public static void set(float stamina, float max) {
        AimingStaminaClientState.stamina = stamina;
        AimingStaminaClientState.max = max;
    }

    public static float getStamina() {
        return stamina;
    }

    public static float getMax() {
        return max;
    }

    public static boolean isKnown() {
        return stamina >= 0f;
    }

    public static boolean hasStaminaToAim(ItemStack stack) {
        if (!Config.AIMING_STAMINA_ENABLED.get() || !isKnown()) return true;
        float threshold = AttachmentTaczFixesManager.resolveAimingStamina(stack).min_stamina_to_aim.floatValue();
        return stamina > 0f && stamina >= threshold;
    }

    /** 是否不足以支付该消耗。功能禁用时永不不足, 客户端不拦截近战/开火。 */
    public static boolean isInsufficient(float cost) {
        if (!Config.AIMING_STAMINA_ENABLED.get()) return false;
        return isKnown() && cost > 0f && stamina < cost;
    }

    public static void reset() {
        stamina = -1f;
        max = -1f;
    }
}
