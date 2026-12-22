package com.ssscript.taczfixes.client.util.dual;

import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class DualWieldAnimatorContext {
    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<Boolean> DUAL_WIELDING = new ThreadLocal<>();

    public record Action(LivingEntity player, BedrockGunModel model) {}
    private static final ThreadLocal<Action> ACTION = new ThreadLocal<>();

    private DualWieldAnimatorContext() {
    }

    public static void begin(boolean dualWielding) {
        int depth = DEPTH.get();
        if (depth == 0) {
            if (dualWielding) {
                DUAL_WIELDING.set(Boolean.TRUE);
            } else {
                DUAL_WIELDING.remove();
            }
        }
        DEPTH.set(depth + 1);
    }

    public static void end() {
        int depth = DEPTH.get() - 1;
        if (depth <= 0) {
            DEPTH.remove();
            DUAL_WIELDING.remove();
        } else {
            DEPTH.set(depth);
        }
    }

    public static void withAction(LivingEntity player, BedrockGunModel model, Runnable install) {
        Action previous = ACTION.get();
        ACTION.set(new Action(player, model));
        try {
            install.run();
        } finally {
            if (previous == null) ACTION.remove();
            else ACTION.set(previous);
        }
    }

    public static Action action() {
        return ACTION.get();
    }

    public static boolean isDualWielding() {
        return Boolean.TRUE.equals(DUAL_WIELDING.get());
    }
}
