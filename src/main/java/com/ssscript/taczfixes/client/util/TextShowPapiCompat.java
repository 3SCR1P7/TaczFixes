package com.ssscript.taczfixes.client.util;

import com.ssscript.taczfixes.common.util.DimensionWind;
import net.minecraft.client.Minecraft;
import com.ssscript.taczfixes.client.util.refit.ScopeSwitchState;
import com.ssscript.taczfixes.common.util.TextShowStorage;
import com.tacz.guns.client.model.papi.PapiManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 把 textShow 设置的占位符注册到 TACZ 的 PapiManager。 */
@OnlyIn(Dist.CLIENT)
public final class TextShowPapiCompat {
    private static final Set<String> REGISTERED = ConcurrentHashMap.newKeySet();

    private TextShowPapiCompat() {
    }

    public static void register(String name) {
        if (name == null || name.isEmpty() || !REGISTERED.add(name)) {
            return;
        }
        try {
            PapiManager.addPapi(name, stack -> TextShowStorage.get(stack, name));
        } catch (Throwable ignored) {
        }
    }

    /** 注册枪包可选的归零文本占位符。枪包需自行在瞄具模型中添加 text_show 节点。 */
    public static void registerWind() {
        PapiManager.addPapi("taczfixes:wind_speed", stack -> threeDigits(
                (int) Math.round(DimensionWind.sample(Minecraft.getInstance().level).speed())));
        PapiManager.addPapi("taczfixes:wind_direction", stack -> threeDigits(
                (int) Math.round(DimensionWind.sample(Minecraft.getInstance().level).direction()) % 360));
    }

    private static String threeDigits(int value) {
        return (value < 10 ? "00" : value < 100 ? "0" : "") + value;
    }

    public static void registerZeroing() {
        final String name = "taczfixes:zeroing";
        if (!REGISTERED.add(name)) return;
        PapiManager.addPapi(name, stack -> ClientZeroingData.displayText(stack, ScopeSwitchState.getActiveSlot(stack)));
    }
}
