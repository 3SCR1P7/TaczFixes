package com.ssscript.taczfixes.client.util.recolor;

import com.ssscript.taczfixes.client.util.GunRecolorManager;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class RecolorHsv {
    private final RecolorSlider hue, saturation, value;
    private final IntConsumer change;

    public RecolorHsv(int x, int y, int width, int height, Consumer<AbstractWidget> add,
                      IntConsumer change, Runnable commit) {
        this.change = change;
        int row = height / 3;
        hue = new RecolorSlider(x, y, width, row, 0, caption("hue"),
                v -> Math.round(v * 360) + "°", v -> apply(), commit);
        saturation = new RecolorSlider(x, y + row, width, row, 0, caption("saturation"),
                v -> Math.round(v * 100) + "%", v -> apply(), commit);
        value = new RecolorSlider(x, y + 2 * row, width, row, 0, caption("value"),
                v -> Math.round(v * 100) + "%", v -> apply(), commit);
        hue.gradient(6, i -> GunRecolorManager.hsvToRgb(i / 6f, 1, 1));
        saturation.gradient(1, i -> GunRecolorManager.hsvToRgb(hue(), i, (float) value.value()));
        value.gradient(1, i -> GunRecolorManager.hsvToRgb(hue(), (float) saturation.value(), i));
        add.accept(hue);
        add.accept(saturation);
        add.accept(value);
    }

    private static Component caption(String key) {
        return Component.translatable("gui.taczfixes.recolor.effects." + key);
    }

    float hue() {
        return (float) hue.value();
    }

    private void apply() {
        change.accept(GunRecolorManager.hsvToRgb(hue(), (float) saturation.value(), (float) value.value()));
    }

    public void setColor(int rgb) {
        hue.active = saturation.active = value.active = rgb >= 0;
        if (rgb < 0) return;
        float[] hsv = GunRecolorManager.rgbToHsv((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
        hue.setSilently(hsv[0]);
        saturation.setSilently(hsv[1]);
        value.setSilently(hsv[2]);
    }
}
