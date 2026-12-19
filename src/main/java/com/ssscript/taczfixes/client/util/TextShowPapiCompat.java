package com.ssscript.taczfixes.client.util;

import com.ssscript.taczfixes.common.util.DimensionWind;
import net.minecraft.client.Minecraft;
import com.ssscript.taczfixes.common.util.TextShowStorage;
import com.ssscript.taczfixes.client.util.refit.ScopeSwitchState;
import com.tacz.guns.client.model.papi.PapiManager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraft.world.item.ItemStack;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** 把 textShow 设置的占位符注册到 TACZ 的 PapiManager。 */
@OnlyIn(Dist.CLIENT)
public final class TextShowPapiCompat {
    private static final Set<String> REGISTERED = ConcurrentHashMap.newKeySet();

    private TextShowPapiCompat() {
    }

    public static void register(String name) {
        registerDynamic(name, stack -> TextShowStorage.get(stack, name));
    }

    public static void registerDynamic(String name, Function<ItemStack, String> value) {
        if (name == null || name.isEmpty() || !REGISTERED.add(name)) {
            return;
        }
        try {
            PapiManager.addPapi(name, value);
        } catch (Throwable ignored) {
        }
    }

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
        registerDynamic("taczfixes:zeroing", stack -> {
            String slot = ScopeSwitchState.getActiveSlot(stack);
            return ClientZeroingData.displayText(stack, slot);
        });
    }
}
