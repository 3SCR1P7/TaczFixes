package com.ssscript.taczfixes.client.util;

import com.tacz.guns.compat.oculus.OculusCompat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Use TaCZ's guarded Iris/Oculus calls and detect the optional OptiFine renderer once. */
public final class IrisShaderCompat {
    private static final Method OPTIFINE_SHADERS;
    private static final Field OPTIFINE_SHADOW_PASS;

    static {
        Method shaders = null;
        Field shadow = null;
        ClassLoader loader = IrisShaderCompat.class.getClassLoader();
        try {
            shaders = Class.forName("net.optifine.Config", false, loader).getMethod("isShaders");
            shadow = Class.forName("net.optifine.shaders.Shaders", false, loader).getField("isShadowPass");
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // OptiFine is optional. Some versions expose only the pack toggle.
        }
        OPTIFINE_SHADERS = shaders;
        OPTIFINE_SHADOW_PASS = shadow;
    }

    private IrisShaderCompat() {}

    public static boolean isShaderPackInUse() {
        if (OculusCompat.isUsingRenderPack()) return true;
        if (OPTIFINE_SHADERS == null) return false;
        try {
            return (boolean) OPTIFINE_SHADERS.invoke(null);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    public static boolean isShadowPass() {
        if (OculusCompat.isRenderShadow()) return true;
        if (OPTIFINE_SHADOW_PASS == null) return false;
        try {
            return OPTIFINE_SHADOW_PASS.getBoolean(null);
        } catch (IllegalAccessException | LinkageError ignored) {
            return false;
        }
    }
}
