package com.ssscript.taczfixes.client.util;

import com.tacz.guns.compat.iris.IrisCompat;

/** TaCZ queries the live Iris/Oculus API and guards both calls when the shader mod is absent. */
public final class IrisShaderCompat {
    private IrisShaderCompat() {}

    public static boolean isShaderPackInUse() {
        return IrisCompat.isUsingRenderPack();
    }

    public static boolean isShadowPass() {
        return IrisCompat.isRenderShadow();
    }
}
