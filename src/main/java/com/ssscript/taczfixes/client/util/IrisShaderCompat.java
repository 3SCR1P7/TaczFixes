package com.ssscript.taczfixes.client.util;

import com.tacz.guns.compat.oculus.OculusCompat;

/** TaCZ queries the live Iris/Oculus API and guards both calls when the shader mod is absent. */
public final class IrisShaderCompat {
    private IrisShaderCompat() {}

    public static boolean isShaderPackInUse() {
        return OculusCompat.isUsingRenderPack();
    }

    public static boolean isShadowPass() {
        return OculusCompat.isRenderShadow();
    }
}
